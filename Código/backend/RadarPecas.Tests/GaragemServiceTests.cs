using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Garagem;
using RadarPecas.Application.Services;
using RadarPecas.Domain.Entities;
using RadarPecas.Infrastructure.Data;

namespace RadarPecas.Tests;

public class GaragemServiceTests
{
    [Theory]
    [InlineData(2001, true)]
    [InlineData(2025, true)]
    [InlineData(2000, false)]
    [InlineData(2026, false)]
    [InlineData(1949, false)]
    public async Task AdicionarMotoAsync_ValidaMargemDeAnosEVinculaAoUsuario(int anoFabricacao, bool aceito)
    {
        await using var banco = BancoEmMemoria.Criar();
        var (usuario, modelo) = await CadastrarUsuarioEModeloAsync(banco);

        var resultado = await new GaragemService(banco).AdicionarMotoAsync(usuario.Id, new AddGaragemMotoRequest
        {
            ModeloMotoId = modelo.Id, AnoFabricacao = anoFabricacao, Apelido = "  Moto de rua  "
        });

        Assert.Equal(aceito, resultado.Success);
        var motos = await banco.GaragemVirtual.AsNoTracking().ToListAsync();
        if (!aceito)
        {
            Assert.Empty(motos);
            return;
        }

        var salva = Assert.Single(motos);
        Assert.Equal(usuario.Id, salva.UsuarioId);
        Assert.Equal(modelo.Id, salva.ModeloMotoId);
        Assert.Equal(anoFabricacao, salva.AnoFabricacao);
        Assert.Equal("Moto de rua", salva.Apelido);
    }

    [Fact]
    public async Task AtualizarMotoAsync_RecusaAnoAcimaDaMargemEMantemDadosSalvos()
    {
        await using var banco = BancoEmMemoria.Criar();
        var (usuario, modelo) = await CadastrarUsuarioEModeloAsync(banco);
        var moto = await CadastrarMotoAsync(banco, usuario, modelo);
        var servico = new GaragemService(banco);
        var request = new UpdateGaragemMotoRequest { AnoFabricacao = 2026, Apelido = "Apelido novo" };

        var invalido = await servico.AtualizarMotoAsync(usuario.Id, moto.Id, request);

        Assert.False(invalido.Success);
        Assert.Contains("até 2025", invalido.Message);
        var aposRecusa = await banco.GaragemVirtual.AsNoTracking().SingleAsync();
        Assert.Equal(2019, aposRecusa.AnoFabricacao);
        Assert.Equal("Original", aposRecusa.Apelido);

        request.AnoFabricacao = 2025;
        var valido = await servico.AtualizarMotoAsync(usuario.Id, moto.Id, request);

        Assert.True(valido.Success, valido.Message);
        var salvo = await banco.GaragemVirtual.AsNoTracking().SingleAsync();
        Assert.Equal(2025, salvo.AnoFabricacao);
        Assert.Equal("Apelido novo", salvo.Apelido);
    }

    [Fact]
    public async Task MotoDaGaragem_VisivelEEditavelSomentePeloDono()
    {
        await using var banco = BancoEmMemoria.Criar();
        var (usuario, modelo) = await CadastrarUsuarioEModeloAsync(banco);
        var moto = await CadastrarMotoAsync(banco, usuario, modelo);
        var outroUsuario = Guid.NewGuid();
        var servico = new GaragemService(banco);

        var listaAlheia = await servico.GetMotosDoUsuarioAsync(outroUsuario);
        var leitura = await servico.GetMotoPorIdAsync(outroUsuario, moto.Id);
        var edicao = await servico.AtualizarMotoAsync(outroUsuario, moto.Id, new UpdateGaragemMotoRequest
        {
            AnoFabricacao = 2018, Apelido = "Outro apelido"
        });
        var remocaoAlheia = await servico.RemoverMotoAsync(outroUsuario, moto.Id);

        Assert.True(listaAlheia.Success);
        Assert.Empty(Assert.IsType<List<GaragemItemResponse>>(listaAlheia.Data));
        Assert.False(leitura.Success);
        Assert.False(edicao.Success);
        Assert.False(remocaoAlheia.Success);
        var salva = await banco.GaragemVirtual.AsNoTracking().SingleAsync();
        Assert.Equal(usuario.Id, salva.UsuarioId);
        Assert.Equal("Original", salva.Apelido);

        var removida = await servico.RemoverMotoAsync(usuario.Id, moto.Id);
        Assert.True(removida.Success, removida.Message);
        Assert.Empty(await banco.GaragemVirtual.AsNoTracking().ToListAsync());
    }

    private static async Task<(Usuario Usuario, ModeloMoto Modelo)> CadastrarUsuarioEModeloAsync(RadarPecasDbContext banco)
    {
        var usuario = new Usuario { Nome = "Cliente", Email = "moto@example.test", SenhaHash = "hash" };
        var modelo = new ModeloMoto { Marca = "Honda", Modelo = "Moto de teste", AnoInicio = 2016, AnoFim = 2020 };
        banco.AddRange(usuario, modelo);
        await banco.SaveChangesAsync();
        return (usuario, modelo);
    }

    private static async Task<GaragemVirtual> CadastrarMotoAsync(RadarPecasDbContext banco, Usuario usuario, ModeloMoto modelo)
    {
        var moto = new GaragemVirtual
        {
            UsuarioId = usuario.Id, ModeloMotoId = modelo.Id, AnoFabricacao = 2019, Apelido = "Original"
        };
        banco.GaragemVirtual.Add(moto);
        await banco.SaveChangesAsync();
        return moto;
    }
}
