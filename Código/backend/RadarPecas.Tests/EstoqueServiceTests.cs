using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Estoque;
using RadarPecas.Application.Services;
using RadarPecas.Domain.Entities;
using RadarPecas.Infrastructure.Data;

namespace RadarPecas.Tests;

public class EstoqueServiceTests
{
    [Fact]
    public async Task AdicionarEAtualizarEstoque_RejeitamQuantidadeNegativaEAceitamZero()
    {
        await using var banco = BancoEmMemoria.Criar();
        var (loja, peca) = await CadastrarCatalogoAsync(banco);
        var servico = new EstoqueService(banco, new GeolocationService());
        var criacao = new CreateEstoqueRequest
        {
            LojaId = loja.Id, PecaId = peca.Id, PrecoVenda = 100m, QuantidadeEstoque = -1
        };

        var invalido = await servico.AdicionarEstoqueAsync(criacao, loja.UsuarioId);

        Assert.False(invalido.Success);
        Assert.Contains("não pode ser negativa", invalido.Message);
        Assert.Empty(await banco.EstoqueLojas.ToListAsync());

        var estoque = await CadastrarEstoqueAsync(banco, loja, peca);
        var alteracao = new UpdateEstoqueRequest { PrecoVenda = 90m, QuantidadeEstoque = -1 };
        var atualizacaoInvalida = await servico.AtualizarEstoqueAsync(estoque.Id, alteracao, loja.UsuarioId);

        Assert.False(atualizacaoInvalida.Success);
        Assert.Contains("não pode ser negativa", atualizacaoInvalida.Message);
        var aposRecusa = await banco.EstoqueLojas.AsNoTracking().SingleAsync();
        Assert.Equal(5, aposRecusa.QuantidadeEstoque);
        Assert.Equal(100m, aposRecusa.PrecoVenda);

        alteracao.QuantidadeEstoque = 0;
        var atualizado = await servico.AtualizarEstoqueAsync(estoque.Id, alteracao, loja.UsuarioId);

        Assert.True(atualizado.Success, atualizado.Message);
        var salvo = await banco.EstoqueLojas.AsNoTracking().SingleAsync();
        Assert.Equal(0, salvo.QuantidadeEstoque);
        Assert.Equal(90m, salvo.PrecoVenda);
    }

    [Theory]
    [InlineData(100, false, "preço promocional deve ser menor")]
    [InlineData(110, false, "preço promocional deve ser menor")]
    [InlineData(80, true, "data final da promoção não pode ser anterior")]
    public async Task AdicionarEstoqueEAtualizarPromocao_RejeitamPromocaoInvalida(
        int precoPromocional, bool periodoInvertido, string motivo)
    {
        await using var banco = BancoEmMemoria.Criar();
        var (loja, peca) = await CadastrarCatalogoAsync(banco);
        var servico = new EstoqueService(banco, new GeolocationService());
        var inicio = new DateOnly(2026, 6, 10);
        var fim = inicio.AddDays(periodoInvertido ? -1 : 1);

        var criacao = await servico.AdicionarEstoqueAsync(new CreateEstoqueRequest
        {
            LojaId = loja.Id,
            PecaId = peca.Id,
            PrecoVenda = 100m,
            QuantidadeEstoque = 5,
            EmPromocao = true,
            PrecoPromocional = precoPromocional,
            DataInicioPromocao = inicio,
            DataFimPromocao = fim
        }, loja.UsuarioId);

        Assert.False(criacao.Success);
        Assert.Contains(motivo, criacao.Message, StringComparison.OrdinalIgnoreCase);
        Assert.Empty(await banco.EstoqueLojas.ToListAsync());

        var estoque = await CadastrarEstoqueAsync(banco, loja, peca);
        var alteracao = await servico.AtualizarPromocaoAsync(estoque.Id, new AtualizarPromocaoRequest
        {
            EmPromocao = true,
            PrecoPromocional = precoPromocional,
            DataInicioPromocao = inicio,
            DataFimPromocao = fim
        }, loja.UsuarioId);

        Assert.False(alteracao.Success);
        Assert.Contains(motivo, alteracao.Message, StringComparison.OrdinalIgnoreCase);
        var salvo = await banco.EstoqueLojas.AsNoTracking().SingleAsync();
        Assert.False(salvo.EmPromocao);
        Assert.Null(salvo.PrecoPromocional);
        Assert.Null(salvo.DataInicioPromocao);
        Assert.Null(salvo.DataFimPromocao);
    }

    [Fact]
    public async Task EstoqueEPromocao_BloqueiamAlteracoesDeOutroLojista()
    {
        await using var banco = BancoEmMemoria.Criar();
        var (loja, peca) = await CadastrarCatalogoAsync(banco);
        var servico = new EstoqueService(banco, new GeolocationService());
        var outroLojista = Guid.NewGuid();

        var criacao = await servico.AdicionarEstoqueAsync(new CreateEstoqueRequest
        {
            LojaId = loja.Id, PecaId = peca.Id, PrecoVenda = 100m, QuantidadeEstoque = 5
        }, outroLojista);
        Assert.False(criacao.Success);
        Assert.Contains("Acesso negado", criacao.Message);
        Assert.Empty(await banco.EstoqueLojas.ToListAsync());

        var estoque = await CadastrarEstoqueAsync(banco, loja, peca);
        var edicao = await servico.AtualizarEstoqueAsync(estoque.Id, new UpdateEstoqueRequest
        {
            PrecoVenda = 90m, QuantidadeEstoque = 7
        }, outroLojista);
        var promocao = await servico.AtualizarPromocaoAsync(estoque.Id, new AtualizarPromocaoRequest
        {
            EmPromocao = true, PrecoPromocional = 80m
        }, outroLojista);

        Assert.False(edicao.Success);
        Assert.Contains("Acesso negado", edicao.Message);
        Assert.False(promocao.Success);
        Assert.Contains("Acesso negado", promocao.Message);
        var salvo = await banco.EstoqueLojas.AsNoTracking().SingleAsync();
        Assert.Equal(5, salvo.QuantidadeEstoque);
        Assert.Equal(100m, salvo.PrecoVenda);
        Assert.False(salvo.EmPromocao);
    }

    [Fact]
    public async Task AtualizarPromocaoAsync_LimpaPrecoEVigenciaAoDesativar()
    {
        await using var banco = BancoEmMemoria.Criar();
        var (loja, peca) = await CadastrarCatalogoAsync(banco);
        var estoque = await CadastrarEstoqueAsync(banco, loja, peca);
        var servico = new EstoqueService(banco, new GeolocationService());
        var hoje = DateOnly.FromDateTime(DateTime.UtcNow);
        var ativa = await servico.AtualizarPromocaoAsync(estoque.Id, new AtualizarPromocaoRequest
        {
            EmPromocao = true,
            PrecoPromocional = 80m,
            DataInicioPromocao = hoje.AddDays(-1),
            DataFimPromocao = hoje.AddDays(2)
        }, loja.UsuarioId);
        Assert.True(ativa.Success, ativa.Message);
        Assert.Equal(80m, Assert.IsType<EstoqueItemResponse>(ativa.Data).PrecoEfetivo);

        var desativada = await servico.AtualizarPromocaoAsync(estoque.Id,
            new AtualizarPromocaoRequest { EmPromocao = false }, loja.UsuarioId);

        Assert.True(desativada.Success, desativada.Message);
        Assert.Equal(100m, Assert.IsType<EstoqueItemResponse>(desativada.Data).PrecoEfetivo);
        var salvo = await banco.EstoqueLojas.AsNoTracking().SingleAsync();
        Assert.False(salvo.EmPromocao);
        Assert.Null(salvo.PrecoPromocional);
        Assert.Null(salvo.DataInicioPromocao);
        Assert.Null(salvo.DataFimPromocao);
    }

    private static async Task<(Loja Loja, Peca Peca)> CadastrarCatalogoAsync(RadarPecasDbContext banco)
    {
        var loja = new Loja { UsuarioId = Guid.NewGuid(), NomeFantasia = "Oficina de teste" };
        var peca = new Peca { Nome = "Pastilha dianteira", Categoria = "Freios" };
        banco.AddRange(loja, peca);
        await banco.SaveChangesAsync();
        return (loja, peca);
    }

    private static async Task<EstoqueLoja> CadastrarEstoqueAsync(RadarPecasDbContext banco, Loja loja, Peca peca)
    {
        var estoque = new EstoqueLoja
        {
            LojaId = loja.Id, PecaId = peca.Id, PrecoVenda = 100m, QuantidadeEstoque = 5
        };
        banco.EstoqueLojas.Add(estoque);
        await banco.SaveChangesAsync();
        return estoque;
    }
}
