using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Pecas;
using RadarPecas.Application.Services;
using RadarPecas.Domain.Entities;
using RadarPecas.Domain.Enums;

namespace RadarPecas.Tests;

public class PecaServiceTests
{
    [Fact]
    public async Task ListarCategoriasAsync_ComModeloMotoEAno_RetornaSomenteCategoriasCompativeisComEstoqueAtivo()
    {
        await using var ctx = BancoEmMemoria.Criar();

        var lojista = new Usuario
        {
            Id = Guid.NewGuid(),
            Nome = "Lojista",
            Email = "lojista@teste.com",
            SenhaHash = "hash",
            TipoUsuario = TipoUsuario.LOJISTA
        };
        ctx.Usuarios.Add(lojista);

        var lojaAtiva = new Loja
        {
            Id = Guid.NewGuid(),
            UsuarioId = lojista.Id,
            NomeFantasia = "Loja Ativa",
            EnderecoCompleto = "Rua A, 10 - Itabaiana/SE",
            Latitude = -10.6850m,
            Longitude = -37.4252m,
            Ativa = true
        };
        var lojaInativa = new Loja
        {
            Id = Guid.NewGuid(),
            UsuarioId = lojista.Id,
            NomeFantasia = "Loja Inativa",
            EnderecoCompleto = "Rua B, 20 - Itabaiana/SE",
            Latitude = -10.6850m,
            Longitude = -37.4252m,
            Ativa = false
        };
        ctx.Lojas.AddRange(lojaAtiva, lojaInativa);

        var cg160 = new ModeloMoto { Id = 1, Marca = "Honda", Modelo = "CG 160 Titan", AnoInicio = 2016, AnoFim = 2026 };
        var nmax = new ModeloMoto { Id = 2, Marca = "Yamaha", Modelo = "NMAX 160", AnoInicio = 2016, AnoFim = 2026 };
        ctx.ModelosMoto.AddRange(cg160, nmax);

        var oleo = new Peca { Id = 1, Nome = "Óleo Mobil 10W-30", Categoria = "Lubrificantes" };
        var pastilha = new Peca { Id = 2, Nome = "Pastilha Sem Estoque", Categoria = "Freios" };
        var correia = new Peca { Id = 3, Nome = "Correia NMAX", Categoria = "Transmissão" };
        var filtro = new Peca { Id = 4, Nome = "Filtro Loja Inativa", Categoria = "Filtros" };
        ctx.Pecas.AddRange(oleo, pastilha, correia, filtro);

        ctx.CompatibilidadesPecaMoto.AddRange(
            new CompatibilidadePecaMoto { PecaId = 1, ModeloMotoId = 1 },
            new CompatibilidadePecaMoto { PecaId = 2, ModeloMotoId = 1 },
            new CompatibilidadePecaMoto { PecaId = 3, ModeloMotoId = 2 },
            new CompatibilidadePecaMoto { PecaId = 4, ModeloMotoId = 1 }
        );

        ctx.EstoqueLojas.AddRange(
            new EstoqueLoja { Id = Guid.NewGuid(), LojaId = lojaAtiva.Id, PecaId = 1, QuantidadeEstoque = 5, PrecoVenda = 38m },
            new EstoqueLoja { Id = Guid.NewGuid(), LojaId = lojaAtiva.Id, PecaId = 2, QuantidadeEstoque = 0, PrecoVenda = 48m },
            new EstoqueLoja { Id = Guid.NewGuid(), LojaId = lojaAtiva.Id, PecaId = 3, QuantidadeEstoque = 4, PrecoVenda = 150m },
            new EstoqueLoja { Id = Guid.NewGuid(), LojaId = lojaInativa.Id, PecaId = 4, QuantidadeEstoque = 9, PrecoVenda = 30m }
        );

        await ctx.SaveChangesAsync();

        var service = new PecaService(ctx, new CompatibilidadeService(ctx));

        var resFiltrado = await service.ListarCategoriasAsync(modeloMotoId: 1, anoFabricacao: 2022);
        Assert.True(resFiltrado.Success);
        var categoria = Assert.Single(resFiltrado.Data!);
        Assert.Equal("Lubrificantes", categoria);

        var resGlobal = await service.ListarCategoriasAsync();
        Assert.True(resGlobal.Success);
        Assert.Equal(new[] { "Filtros", "Freios", "Lubrificantes", "Transmissão" }, resGlobal.Data);
    }

    [Theory]
    [InlineData("/seed/vela-ignicao.webp")]
    [InlineData("https://cdn.example.com/peca.png")]
    [InlineData("data:image/webp;base64,UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA=")]
    public async Task CriarPecaAsync_ComFotoValida_PersisteFotoUrl(string fotoUrl)
    {
        await using var ctx = BancoEmMemoria.Criar();
        var service = new PecaService(ctx, new CompatibilidadeService(ctx));

        var res = await service.CriarPecaAsync(new CreatePecaRequest
        {
            Nome = "Vela NGK",
            Categoria = "Ignição",
            FotoPecaUrl = $"  {fotoUrl}  "
        });

        Assert.True(res.Success, res.Message);
        Assert.Equal(fotoUrl, res.Data!.FotoPecaUrl);
        var salva = await ctx.Pecas.AsNoTracking().SingleAsync();
        Assert.Equal(fotoUrl, salva.FotoPecaUrl);
    }

    [Theory]
    [InlineData("javascript:alert(1)")]
    [InlineData("data:image/svg+xml;base64,PHN2Zz48L3N2Zz4=")]
    [InlineData("data:image/png;base64,!!!NOT_BASE64!!!")]
    [InlineData("//cdn.example.com/peca.png")]
    [InlineData("/\\evil.com/x.png")]
    [InlineData("/api/auth/me")]
    public async Task CriarPecaAsync_ComFotoInvalida_RejeitaComErro(string fotoUrl)
    {
        await using var ctx = BancoEmMemoria.Criar();
        var service = new PecaService(ctx, new CompatibilidadeService(ctx));

        var res = await service.CriarPecaAsync(new CreatePecaRequest
        {
            Nome = "Peça Inválida",
            Categoria = "Freios",
            FotoPecaUrl = fotoUrl
        });

        Assert.False(res.Success);
        Assert.Contains("inválido", res.Message, StringComparison.OrdinalIgnoreCase);
        Assert.Empty(ctx.Pecas);
    }

    [Fact]
    public async Task AtualizarFotoPecaAsync_AtualizaSomenteFotoSemPerderOutrosCampos()
    {
        await using var ctx = BancoEmMemoria.Criar();
        var peca = new Peca
        {
            Id = 10,
            Sku = "OLEO-10W30",
            CodigoEan = "7896541230987",
            Nome = "Óleo Mobil 4T 10W-30",
            Descricao = "Lubrificante semissintético 1L",
            Categoria = "Lubrificantes",
            FotoPecaUrl = "/seed/oleo-mobil-4t.webp",
            Especificacoes = "{\"viscosidade\":\"10W-30\"}"
        };
        ctx.Pecas.Add(peca);
        await ctx.SaveChangesAsync();

        var service = new PecaService(ctx, new CompatibilidadeService(ctx));

        var resAtualizada = await service.AtualizarFotoPecaAsync(10, new UpdatePecaFotoRequest
        {
            FotoPecaUrl = "https://cdn.example.com/oleo-novo.webp"
        });

        Assert.True(resAtualizada.Success, resAtualizada.Message);
        Assert.Equal("https://cdn.example.com/oleo-novo.webp", resAtualizada.Data!.FotoPecaUrl);
        Assert.Equal("Óleo Mobil 4T 10W-30", resAtualizada.Data.Nome);
        Assert.Equal("Lubrificantes", resAtualizada.Data.Categoria);
        Assert.Equal("OLEO-10W30", resAtualizada.Data.Sku);
        Assert.Equal("Lubrificante semissintético 1L", resAtualizada.Data.Descricao);
        Assert.Equal("{\"viscosidade\":\"10W-30\"}", resAtualizada.Data.Especificacoes);

        var resRemovida = await service.AtualizarFotoPecaAsync(10, new UpdatePecaFotoRequest
        {
            FotoPecaUrl = "   "
        });

        Assert.True(resRemovida.Success, resRemovida.Message);
        Assert.Null(resRemovida.Data!.FotoPecaUrl);

        var resInexistente = await service.AtualizarFotoPecaAsync(999, new UpdatePecaFotoRequest
        {
            FotoPecaUrl = "/seed/oleo-mobil-4t.webp"
        });
        Assert.False(resInexistente.Success);
        Assert.Contains("não encontrada", resInexistente.Message);

        var resInvalida = await service.AtualizarFotoPecaAsync(10, new UpdatePecaFotoRequest
        {
            FotoPecaUrl = "data:image/svg+xml;base64,abc"
        });
        Assert.False(resInvalida.Success);
        Assert.Contains("inválido", resInvalida.Message, StringComparison.OrdinalIgnoreCase);
    }

    [Fact]
    public async Task CriarPecaAsync_NormalizaEspecificacoesTextoLivreParaJsonValido()
    {
        await using var ctx = BancoEmMemoria.Criar();
        var service = new PecaService(ctx, new CompatibilidadeService(ctx));

        var resPlain = await service.CriarPecaAsync(new CreatePecaRequest
        {
            Nome = "Óleo 10W30",
            Categoria = "Lubrificantes",
            Especificacoes = "10W-30 Semissintético 1L"
        });
        Assert.True(resPlain.Success, resPlain.Message);
        Assert.Equal("{\"detalhes\":\"10W-30 Semissint\\u00E9tico 1L\"}", resPlain.Data!.Especificacoes);

        var resJson = await service.CriarPecaAsync(new CreatePecaRequest
        {
            Nome = "Vela Iridium",
            Categoria = "Ignição",
            Especificacoes = " {\"rosca\":\"10mm\"} "
        });
        Assert.True(resJson.Success, resJson.Message);
        Assert.Equal("{\"rosca\":\"10mm\"}", resJson.Data!.Especificacoes);
    }
}
