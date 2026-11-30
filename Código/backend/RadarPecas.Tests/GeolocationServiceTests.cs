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

    [Fact]
    public void RemoverBairroDoEndereco_DeveRemoverApenasTrechoDeBairro()
    {
        var entrada = "Avenida 28 de Agosto, 1724 - Marianga, Itabaiana - SE";

        var resultado = NominatimGeocodingService.RemoverBairroDoEndereco(entrada);

        Assert.Equal("Avenida 28 de Agosto, 1724, Itabaiana - SE", resultado);
    }
}
