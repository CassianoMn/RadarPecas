using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Avaliacoes;
using RadarPecas.Application.Services;
using RadarPecas.Domain.Entities;

namespace RadarPecas.Tests;

public class AvaliacaoServiceTests
{
    [Theory]
    [InlineData(0)]
    [InlineData(6)]
    public async Task AvaliarLojaAsync_RejeitaNotaForaDaFaixa(int nota)
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = new Loja { NomeFantasia = "Oficina de teste" };
        banco.Lojas.Add(loja);
        await banco.SaveChangesAsync();

        var resultado = await new AvaliacaoService(banco).AvaliarLojaAsync(
            Guid.NewGuid(), loja.Id, new CriarAvaliacaoRequest { Nota = nota });

        Assert.False(resultado.Success);
        Assert.Contains("entre 1 e 5 estrelas", resultado.Message);
        Assert.Empty(await banco.AvaliacoesLoja.ToListAsync());
    }

    [Fact]
    public async Task AvaliarLojaAsync_RejeitaLojaInexistente()
    {
        await using var banco = BancoEmMemoria.Criar();
        var servico = new AvaliacaoService(banco);

        var resultado = await servico.AvaliarLojaAsync(
            Guid.NewGuid(), Guid.NewGuid(), new CriarAvaliacaoRequest { Nota = 5, Recomenda = true });

        Assert.False(resultado.Success);
        Assert.Equal("Loja não encontrada.", resultado.Message);
        Assert.Empty(await banco.AvaliacoesLoja.ToListAsync());
    }

    [Fact]
    public async Task ReavaliarLoja_AtualizaMesmoRegistroERecalculaResumo()
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = new Loja { NomeFantasia = "Oficina de teste" };
        var outraLoja = new Loja { NomeFantasia = "Outra oficina" };
        var ana = CriarUsuario("Ana");
        var bia = CriarUsuario("Bia");
        var caio = CriarUsuario("Caio");
        banco.AddRange(loja, outraLoja, ana, bia, caio);
        banco.AvaliacoesLoja.AddRange(
            new AvaliacaoLoja { UsuarioId = bia.Id, LojaId = loja.Id, Nota = 4, Recomenda = true },
            new AvaliacaoLoja { UsuarioId = caio.Id, LojaId = loja.Id, Nota = 2, Recomenda = false },
            new AvaliacaoLoja { UsuarioId = ana.Id, LojaId = outraLoja.Id, Nota = 5, Recomenda = true });
        await banco.SaveChangesAsync();
        var servico = new AvaliacaoService(banco);
        var criada = await servico.AvaliarLojaAsync(
            ana.Id, loja.Id, new CriarAvaliacaoRequest { Nota = 5, Recomenda = true });
        Assert.True(criada.Success, criada.Message);
        var idOriginal = Assert.IsType<AvaliacaoResponse>(criada.Data).Id;

        var revisada = await servico.AvaliarLojaAsync(ana.Id, loja.Id, new CriarAvaliacaoRequest
        {
            Nota = 1, Comentario = "  A peça estava indisponível.  ", Recomenda = false
        });
        var resultado = await servico.ObterAvaliacoesLojaAsync(loja.Id);

        Assert.True(revisada.Success, revisada.Message);
        Assert.Equal(idOriginal, Assert.IsType<AvaliacaoResponse>(revisada.Data).Id);
        Assert.True(resultado.Success, resultado.Message);
        var resumo = Assert.IsType<AvaliacoesResumoResponse>(resultado.Data);
        Assert.Equal(3, resumo.TotalAvaliacoes);
        Assert.Equal(2.3, resumo.MediaNotas);
        Assert.Equal(33.3, resumo.PercentualRecomendacao);
        var avaliacao = Assert.Single(resumo.Avaliacoes, a => a.UsuarioId == ana.Id);
        Assert.Equal(idOriginal, avaliacao.Id);
        Assert.Equal("Ana", avaliacao.NomeUsuario);
        Assert.Equal("A peça estava indisponível.", avaliacao.Comentario);
        Assert.False(avaliacao.Recomenda);
        Assert.Equal(1, avaliacao.Nota);
        var outraAvaliacao = await banco.AvaliacoesLoja.AsNoTracking()
            .SingleAsync(a => a.UsuarioId == ana.Id && a.LojaId == outraLoja.Id);
        Assert.Equal(5, outraAvaliacao.Nota);
    }

    private static Usuario CriarUsuario(string nome) => new()
    {
        Nome = nome, Email = $"{nome.ToLowerInvariant()}@example.test", SenhaHash = "hash"
    };
}
