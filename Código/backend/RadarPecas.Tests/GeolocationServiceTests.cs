using System.Diagnostics;
using System.Net;
using Microsoft.Extensions.Logging.Abstractions;
using Moq;
using Moq.Protected;
using RadarPecas.Application.Services;
using RadarPecas.Infrastructure.Services;
using Xunit;

namespace RadarPecas.Tests;

public class GeolocationServiceTests
{
    private readonly GeolocationService _service;

    public GeolocationServiceTests()
    {
        _service = new GeolocationService();
    }

    [Fact]
    public void MesmasCoordenadas_DeveRetornarDistanciaZero()
    {
        var lat = -10.9167m;
        var lon = -37.0500m;

        var distancia = _service.CalcularDistanciaKm(lat, lon, lat, lon);

        Assert.Equal(0m, distancia);
    }

    [Fact]
    public void DistanciaAracajuSaoCristovao_DeveEstarEntre15e25Km()
    {
        // Centro de Aracaju
        var latAju = -10.9167m;
        var lonAju = -37.0500m;

        // Centro Histórico de São Cristóvão
        var latSC = -11.0144m;
        var lonSC = -37.2064m;

        var distancia = _service.CalcularDistanciaKm(latAju, lonAju, latSC, lonSC);

        // A distância linear (em linha reta) fica em torno de 20 km
        Assert.InRange(distancia, 18m, 22m);
    }

    [Fact]
    public void EstaDentroDoRaio_DeveRetornarTrueQuandoMenorOuIgualAoRaio()
    {
        var lat1 = -10.9167m;
        var lon1 = -37.0500m;
        var lat2 = -11.0144m;
        var lon2 = -37.2064m;

        var dentroRaio30Km = _service.EstaDentroDoRaio(lat1, lon1, lat2, lon2, 30m);
        var dentroRaio10Km = _service.EstaDentroDoRaio(lat1, lon1, lat2, lon2, 10m);

        Assert.True(dentroRaio30Km);
        Assert.False(dentroRaio10Km);
    }

    [Fact]
    public void CalcularBoundingBox_DeveConterPontosDentroDoRaio()
    {
        var latCentro = -10.6850m;
        var lonCentro = -37.4252m;

        var (minLat, maxLat, minLon, maxLon) = _service.CalcularBoundingBox(latCentro, lonCentro, 15m);

        Assert.True(minLat < latCentro && latCentro < maxLat);
        Assert.True(minLon < lonCentro && lonCentro < maxLon);
    }

    [Theory]
    [InlineData("Av. Dr. Luiz Magalhães, 1597 - Marianga, Itabaiana - SE", "Avenida Doutor Luiz Magalhães, 1597 - Marianga, Itabaiana - SE")]
    [InlineData("R. Nova Brasília, s/n - Centro, Malhador - SE", "Rua Nova Brasília - Centro, Malhador - SE")]
    [InlineData("Rod. João Paulo II, 117 - Centro, Campo do Brito - SE", "Rodovia João Paulo II, 117 - Centro, Campo do Brito - SE")]
    public void NormalizarEnderecoParaGeocodificacao_DeveExpandirAbreviacoesERemoverSemNumero(string entrada, string esperado)
    {
        var resultado = NominatimGeocodingService.NormalizarEnderecoParaGeocodificacao(entrada);

        Assert.Equal(esperado, resultado);
    }

    [Theory]
    [InlineData("Avenida 28 de Agosto, 1724 - Marianga, Itabaiana - SE", "Avenida 28 de Agosto, 1724, Itabaiana - SE")]
    [InlineData("Avenida 28 de Agosto - Marianga, Itabaiana - SE, Brasil", "Avenida 28 de Agosto, Itabaiana - SE, Brasil")]
    [InlineData("Avenida 28 de Agosto, Itabaiana - SE, Brasil", null)]
    public void RemoverBairroDoEndereco_DevePreservarMunicipioEUf(string entrada, string? esperado)
    {
        Assert.Equal(esperado, NominatimGeocodingService.RemoverBairroDoEndereco(entrada));
    }

    [Fact]
    public async Task GeocodeAddressAsync_UsaPhotonParaBuscarLogradouroBrasileiroSemBairro()
    {
        const string endereco = "Av. 28 de Agosto - Marianga, Itabaiana - SE, Brasil";
        var chamadas = new List<Uri>();
        var handler = new Mock<HttpMessageHandler>();
        handler.Protected()
            .Setup<Task<HttpResponseMessage>>("SendAsync",
                ItExpr.IsAny<HttpRequestMessage>(), ItExpr.IsAny<CancellationToken>())
            .ReturnsAsync((HttpRequestMessage request, CancellationToken _) =>
            {
                chamadas.Add(request.RequestUri!);
                var resposta = chamadas.Count switch
                {
                    1 => "[]",
                    2 => """{"features":[]}""",
                    _ => """{"features":[{"properties":{"name":"Avenida 28 de Agosto","type":"street","countrycode":"BR"},"geometry":{"coordinates":[-37.42,-10.69]}}]}"""
                };
                return new HttpResponseMessage(HttpStatusCode.OK) { Content = new StringContent(resposta) };
            });
        using var client = new HttpClient(handler.Object);
        var service = new NominatimGeocodingService(client, NullLogger<NominatimGeocodingService>.Instance);

        var resultado = await service.GeocodeAddressAsync(endereco);

        Assert.Equal((-10.69m, -37.42m), resultado);
        Assert.Collection(chamadas,
            url =>
            {
                Assert.Equal("nominatim.openstreetmap.org", url.Host);
                Assert.Contains("countrycodes=br", url.Query);
            },
            url => Assert.Contains("Marianga", url.Query),
            url =>
            {
                Assert.Equal("photon.komoot.io", url.Host);
                Assert.Contains("countrycode=BR&layer=house&layer=street", url.Query);
                Assert.Contains("Itabaiana - SE, Brasil", Uri.UnescapeDataString(url.Query));
                Assert.DoesNotContain("Marianga", url.Query);
            });
    }

    [Fact]
    public async Task BuscarSugestoesAsync_QuandoPhotonTrava_DeveRecorrerAoNominatimAposTimeoutCurto()
    {
        var chamadas = new List<Uri>();
        using var handler = new HandlerRoteado(async (request, ct) =>
        {
            chamadas.Add(request.RequestUri!);
            if (request.RequestUri!.Host == "photon.komoot.io")
            {
                // Simula provedor travado: só encerra ao ser cancelado pelo timeout.
                await Task.Delay(TimeSpan.FromSeconds(30), ct);
            }

            return new HttpResponseMessage(HttpStatusCode.OK)
            {
                Content = new StringContent("""[{"lat":"-10.6856197","lon":"-37.4270517","name":"Itabaiana","display_name":"Itabaiana, Sergipe, Brasil","address":{"municipality":"Itabaiana","state":"Sergipe","country":"Brazil"}}]""")
            };
        });
        using var client = new HttpClient(handler);
        var service = new NominatimGeocodingService(client, NullLogger<NominatimGeocodingService>.Instance);

        var cronometro = Stopwatch.StartNew();
        var resultado = await service.BuscarSugestoesAsync("Itabaiana", 5);
        cronometro.Stop();

        var sugestao = Assert.Single(resultado);
        Assert.Equal("Itabaiana", sugestao.Titulo);
        Assert.Equal(-10.6856197m, sugestao.Latitude);
        Assert.Equal(-37.4270517m, sugestao.Longitude);
        Assert.Collection(chamadas,
            url => Assert.Equal("photon.komoot.io", url.Host),
            url => Assert.Equal("nominatim.openstreetmap.org", url.Host));
        Assert.True(cronometro.Elapsed < TimeSpan.FromSeconds(10),
            $"Fallback demorou {cronometro.Elapsed}; o timeout do Photon deveria ser curto.");
    }

    [Fact]
    public async Task BuscarSugestoesAsync_QuandoPhotonResponde_DeveRetornarSugestoesSemChamarNominatim()
    {
        var chamadas = new List<Uri>();
        using var handler = new HandlerRoteado((request, _) =>
        {
            chamadas.Add(request.RequestUri!);
            return Task.FromResult(new HttpResponseMessage(HttpStatusCode.OK)
            {
                Content = new StringContent("""{"features":[{"geometry":{"coordinates":[-37.4270517,-10.6856197]},"properties":{"name":"Itabaiana","type":"city","city":"Itabaiana","state":"Sergipe","country":"Brasil"}}]}""")
            });
        });
        using var client = new HttpClient(handler);
        var service = new NominatimGeocodingService(client, NullLogger<NominatimGeocodingService>.Instance);

        var resultado = await service.BuscarSugestoesAsync("Itabaiana", 5);

        var sugestao = Assert.Single(resultado);
        Assert.Equal("Itabaiana", sugestao.Titulo);
        Assert.Equal(-10.6856197m, sugestao.Latitude);
        Assert.Equal(-37.4270517m, sugestao.Longitude);
        var chamada = Assert.Single(chamadas);
        Assert.Equal("photon.komoot.io", chamada.Host);
        Assert.Contains("countrycode=BR", chamada.Query);
    }

    private sealed class HandlerRoteado(
        Func<HttpRequestMessage, CancellationToken, Task<HttpResponseMessage>> responder) : HttpMessageHandler
    {
        protected override Task<HttpResponseMessage> SendAsync(
            HttpRequestMessage request, CancellationToken cancellationToken) =>
            responder(request, cancellationToken);
    }
}
