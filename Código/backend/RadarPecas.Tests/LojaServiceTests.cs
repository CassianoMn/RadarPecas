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
