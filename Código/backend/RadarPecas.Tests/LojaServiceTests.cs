using System.Text.Json;
using Microsoft.EntityFrameworkCore;
using Moq;
using RadarPecas.Application.DTOs.Lojas;
using RadarPecas.Application.Interfaces;
using RadarPecas.Application.Services;
using RadarPecas.Domain.Entities;
using RadarPecas.Infrastructure.Data;

namespace RadarPecas.Tests;

public class LojaServiceTests
{
    private const string Horario = "Segunda a sexta: 08:00 às 18:00";

    [Fact]
    public async Task AtualizarLojaAsync_PersisteHorarioEPermiteSubstituirERemoverFoto()
    {
        const string fotoNova = "https://example.test/oficina.jpg";
        await using var banco = BancoEmMemoria.Criar();
        var loja = await CadastrarLojaAsync(banco);
        var servico = CriarServico(banco);
        var request = new UpdateLojaRequest
        {
            NomeFantasia = loja.NomeFantasia,
            EnderecoCompleto = loja.EnderecoCompleto,
            HorariosFuncionamento = Horario,
            FotoPerfilUrl = $"  {fotoNova}  "
        };

        var atualizada = await servico.AtualizarLojaAsync(loja.Id, request, loja.UsuarioId);

        Assert.True(atualizada.Success, atualizada.Message);
        Assert.Equal(fotoNova, Assert.IsType<LojaResponse>(atualizada.Data).FotoPerfilUrl);
        var perfilSalvo = await banco.Lojas.AsNoTracking().SingleAsync();
        Assert.Equal(fotoNova, perfilSalvo.FotoPerfilUrl);
        Assert.Equal(Horario, JsonSerializer.Deserialize<string>(perfilSalvo.HorariosFuncionamento!));

        request.FotoPerfilUrl = null;
        var semFoto = await servico.AtualizarLojaAsync(loja.Id, request, loja.UsuarioId);

        Assert.True(semFoto.Success, semFoto.Message);
        Assert.Null(Assert.IsType<LojaResponse>(semFoto.Data).FotoPerfilUrl);
        Assert.Null((await banco.Lojas.AsNoTracking().SingleAsync()).FotoPerfilUrl);
    }

    [Theory]
    [InlineData(91, -37)]
    [InlineData(-10, 181)]
    [InlineData(0, 0)]
    public async Task AtualizarLojaAsync_RecusaCoordenadasInvalidasSemMoverALoja(int latitude, int longitude)
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = await CadastrarLojaAsync(banco);

        var resultado = await CriarServico(banco).AtualizarLojaAsync(loja.Id, new UpdateLojaRequest
        {
            NomeFantasia = "Nome alterado",
            EnderecoCompleto = loja.EnderecoCompleto,
            Latitude = latitude,
            Longitude = longitude,
        }, loja.UsuarioId);

        Assert.False(resultado.Success);
        Assert.Contains("Coordenadas geográficas inválidas", resultado.Message);
        var salvo = await banco.Lojas.AsNoTracking().SingleAsync();
        Assert.Equal("Oficina do bairro", salvo.NomeFantasia);
        Assert.Equal(-10.68m, salvo.Latitude);
        Assert.Equal(-37.42m, salvo.Longitude);
    }

    [Fact]
    public async Task AtualizarLojaAsync_BloqueiaOutroLojista()
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = await CadastrarLojaAsync(banco);

        var resultado = await CriarServico(banco).AtualizarLojaAsync(loja.Id, new UpdateLojaRequest
        {
            NomeFantasia = "Nome alterado",
            EnderecoCompleto = loja.EnderecoCompleto,
            FotoPerfilUrl = null
        }, Guid.NewGuid());

        Assert.False(resultado.Success);
        Assert.Contains("pertence a outro lojista", resultado.Message);
        var salvo = await banco.Lojas.AsNoTracking().SingleAsync();
        Assert.Equal("Oficina do bairro", salvo.NomeFantasia);
        Assert.Equal("https://example.test/foto-original.jpg", salvo.FotoPerfilUrl);
    }

    [Fact]
    public async Task AtualizarLojaAsync_PersisteAdicaoERemocaoDeFotosDaGaleria()
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = await CadastrarLojaAsync(banco);
        var servico = CriarServico(banco);

        var request = new UpdateLojaRequest
        {
            NomeFantasia = loja.NomeFantasia,
            EnderecoCompleto = loja.EnderecoCompleto,
            GaleriaFotosUrls =
            [
                "  https://example.test/fachada.jpg  ",
                "",
                "/seed/balcao.webp",
                "data:image/webp;base64,UklGRh4AAABXRUJQVlA4"
            ]
        };

        var adicionada = await servico.AtualizarLojaAsync(loja.Id, request, loja.UsuarioId);

        Assert.True(adicionada.Success, adicionada.Message);
        var esperada = new[]
        {
            "https://example.test/fachada.jpg",
            "/seed/balcao.webp",
            "data:image/webp;base64,UklGRh4AAABXRUJQVlA4"
        };
        Assert.Equal(esperada, Assert.IsType<LojaResponse>(adicionada.Data).GaleriaFotosUrls);
        Assert.Equal(esperada, (await banco.Lojas.AsNoTracking().SingleAsync()).GaleriaFotosUrls);

        request.GaleriaFotosUrls = ["/seed/balcao.webp"];
        var parcial = await servico.AtualizarLojaAsync(loja.Id, request, loja.UsuarioId);
        Assert.True(parcial.Success, parcial.Message);
        Assert.Equal(new[] { "/seed/balcao.webp" }, Assert.IsType<LojaResponse>(parcial.Data).GaleriaFotosUrls);

        request.GaleriaFotosUrls = [];
        var vazia = await servico.AtualizarLojaAsync(loja.Id, request, loja.UsuarioId);
        Assert.True(vazia.Success, vazia.Message);
        Assert.Empty(Assert.IsType<LojaResponse>(vazia.Data).GaleriaFotosUrls!);
        Assert.Empty((await banco.Lojas.AsNoTracking().SingleAsync()).GaleriaFotosUrls!);
    }

    [Theory]
    [InlineData("javascript:alert(1)")]
    [InlineData("data:image/svg+xml;base64,PHN2Zy8+")]
    public async Task AtualizarLojaAsync_RecusaGaleriaComUrlInvalida(string urlInvalida)
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = await CadastrarLojaAsync(banco);
        loja.GaleriaFotosUrls = ["https://example.test/existente.jpg"];
        await banco.SaveChangesAsync();

        var resultado = await CriarServico(banco).AtualizarLojaAsync(loja.Id, new UpdateLojaRequest
        {
            NomeFantasia = loja.NomeFantasia,
            EnderecoCompleto = loja.EnderecoCompleto,
            GaleriaFotosUrls = [urlInvalida]
        }, loja.UsuarioId);

        Assert.False(resultado.Success);
        Assert.Contains("imagens da galeria são inválidas", resultado.Message);
        var salvo = await banco.Lojas.AsNoTracking().SingleAsync();
        Assert.Equal(new[] { "https://example.test/existente.jpg" }, salvo.GaleriaFotosUrls);
    }

    [Fact]
    public async Task AtualizarLojaAsync_RecusaGaleriaAcimaDoLimite()
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = await CadastrarLojaAsync(banco);

        var trezeFotos = Enumerable.Range(1, 13)
            .Select(i => $"https://example.test/foto-{i}.jpg")
            .ToArray();

        var resultado = await CriarServico(banco).AtualizarLojaAsync(loja.Id, new UpdateLojaRequest
        {
            NomeFantasia = loja.NomeFantasia,
            EnderecoCompleto = loja.EnderecoCompleto,
            GaleriaFotosUrls = trezeFotos
        }, loja.UsuarioId);

        Assert.False(resultado.Success);
        Assert.Contains("não pode exceder 12 fotos", resultado.Message);
        Assert.Null((await banco.Lojas.AsNoTracking().SingleAsync()).GaleriaFotosUrls);
    }

    [Fact]
    public async Task AtualizarLojaAsync_RecusaFotoPerfilInvalida()
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = await CadastrarLojaAsync(banco);

        var resultado = await CriarServico(banco).AtualizarLojaAsync(loja.Id, new UpdateLojaRequest
        {
            NomeFantasia = loja.NomeFantasia,
            EnderecoCompleto = loja.EnderecoCompleto,
            FotoPerfilUrl = "javascript:alert(1)"
        }, loja.UsuarioId);

        Assert.False(resultado.Success);
        Assert.Contains("foto de perfil informada é inválida", resultado.Message);
        Assert.Equal("https://example.test/foto-original.jpg", (await banco.Lojas.AsNoTracking().SingleAsync()).FotoPerfilUrl);
    }

    private static LojaService CriarServico(RadarPecasDbContext banco) =>
        new(banco, new GeolocationService(), new Mock<INominatimGeocodingService>(MockBehavior.Strict).Object);

    private static async Task<Loja> CadastrarLojaAsync(RadarPecasDbContext banco)
    {
        var loja = new Loja
        {
            UsuarioId = Guid.NewGuid(),
            NomeFantasia = "Oficina do bairro",
            EnderecoCompleto = "Rua da Oficina, 10 - Itabaiana, SE",
            Latitude = -10.68m,
            Longitude = -37.42m,
            FotoPerfilUrl = "https://example.test/foto-original.jpg"
        };
        banco.Lojas.Add(loja);
        await banco.SaveChangesAsync();
        return loja;
    }
}
