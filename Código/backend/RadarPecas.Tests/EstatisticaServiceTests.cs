using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.Services;
using RadarPecas.Domain.Entities;

namespace RadarPecas.Tests;

public class EstatisticaServiceTests
{
    [Fact]
    public async Task RegistrarVisualizacaoAsync_IncrementaPorDiaSemAlterarHistorico()
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = new Loja { NomeFantasia = "Oficina Ativa", Ativa = true };
        var estoque = new EstoqueLoja { LojaId = loja.Id, PrecoVenda = 100m };
        var dataAnterior = DateOnly.FromDateTime(DateTime.UtcNow).AddDays(-2);
        var historico = new EstatisticaOferta
        {
            EstoqueLojaId = estoque.Id, DataRegistro = dataAnterior, Visualizacoes = 5, Cliques = 2
        };
        banco.AddRange(loja, estoque, historico);
        await banco.SaveChangesAsync();
        var servico = new EstatisticaService(banco);

        var diaInicial = DateOnly.FromDateTime(DateTime.UtcNow);
        await servico.RegistrarVisualizacaoAsync(estoque.Id);
        await servico.RegistrarVisualizacaoAsync(estoque.Id);
        var diaFinal = DateOnly.FromDateTime(DateTime.UtcNow);

        var dados = await banco.EstatisticasOferta.AsNoTracking().ToListAsync();
        var registroAnterior = Assert.Single(dados, e => e.DataRegistro == dataAnterior);
        Assert.Equal(5, registroAnterior.Visualizacoes);
        Assert.Equal(2, registroAnterior.Cliques);
        var novos = dados.Where(e => e.DataRegistro != dataAnterior).ToList();
        Assert.Equal(2, novos.Sum(e => e.Visualizacoes));
        Assert.Equal(novos.Count, novos.Select(e => e.DataRegistro).Distinct().Count());
        Assert.All(novos, registro =>
        {
            Assert.Equal(estoque.Id, registro.EstoqueLojaId);
            Assert.InRange(registro.DataRegistro, diaInicial, diaFinal);
            Assert.Equal(0, registro.Cliques);
        });
    }

    [Fact]
    public async Task RegistrarCliqueAsync_IncrementaCliquesEContaApenasUmaVisualizacaoPorDia()
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = new Loja { NomeFantasia = "Oficina Ativa", Ativa = true };
        var estoque = new EstoqueLoja { LojaId = loja.Id, PrecoVenda = 100m };
        banco.AddRange(loja, estoque);
        await banco.SaveChangesAsync();
        var servico = new EstatisticaService(banco);

        var diaInicial = DateOnly.FromDateTime(DateTime.UtcNow);
        await servico.RegistrarCliqueAsync(estoque.Id);
        await servico.RegistrarCliqueAsync(estoque.Id);
        var diaFinal = DateOnly.FromDateTime(DateTime.UtcNow);

        var registros = await banco.EstatisticasOferta.AsNoTracking().ToListAsync();
        Assert.Equal(2, registros.Sum(e => e.Cliques));
        Assert.Equal(registros.Count, registros.Select(e => e.DataRegistro).Distinct().Count());
        Assert.All(registros, registro =>
        {
            Assert.Equal(estoque.Id, registro.EstoqueLojaId);
            Assert.InRange(registro.DataRegistro, diaInicial, diaFinal);
            Assert.Equal(1, registro.Visualizacoes);
        });
    }

    [Fact]
    public async Task OfertaInexistente_NaoGeraRegistroDeVisualizacaoOuClique()
    {
        await using var banco = BancoEmMemoria.Criar();
        var servico = new EstatisticaService(banco);
        var idInexistente = Guid.NewGuid();

        await servico.RegistrarVisualizacaoAsync(idInexistente);
        await servico.RegistrarCliqueAsync(idInexistente);

        Assert.Empty(await banco.EstatisticasOferta.ToListAsync());
    }

    [Fact]
    public async Task OfertaDeLojaDesativada_NaoGeraRegistroDeVisualizacaoOuClique()
    {
        await using var banco = BancoEmMemoria.Criar();
        var lojaInativa = new Loja { NomeFantasia = "Oficina Pausada", Ativa = false };
        var estoque = new EstoqueLoja { LojaId = lojaInativa.Id, PrecoVenda = 100m };
        banco.AddRange(lojaInativa, estoque);
        await banco.SaveChangesAsync();
        var servico = new EstatisticaService(banco);

        await servico.RegistrarVisualizacaoAsync(estoque.Id);
        await servico.RegistrarCliqueAsync(estoque.Id);

        Assert.Empty(await banco.EstatisticasOferta.ToListAsync());
    }
}
