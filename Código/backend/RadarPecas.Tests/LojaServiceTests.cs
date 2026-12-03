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

    [Fact]
    public async Task DesativarEReativarLojaAsync_AlternaVisibilidadePublicaPreservandoEstoqueEAvaliacoes()
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = await CadastrarLojaAsync(banco);
        var peca = new Peca { Id = 1, Nome = "Kit Relação", Categoria = "Transmissão" };
        var estoque = new EstoqueLoja { LojaId = loja.Id, PecaId = peca.Id, PrecoVenda = 120m, QuantidadeEstoque = 4 };
        var avaliador = new Usuario { Nome = "Avaliador", Email = "av@example.test", SenhaHash = "hash" };
        var avaliacao = new AvaliacaoLoja { LojaId = loja.Id, UsuarioId = avaliador.Id, Nota = 5, Recomenda = true };
        banco.AddRange(peca, estoque, avaliador, avaliacao);
        await banco.SaveChangesAsync();

        var servico = CriarServico(banco);

        var desativada = await servico.DesativarLojaAsync(loja.Id, loja.UsuarioId);
        Assert.True(desativada.Success, desativada.Message);
        Assert.False(Assert.IsType<LojaResponse>(desativada.Data).Ativa);

        var publicaDesativada = await servico.ObterLojaPorIdAsync(loja.Id);
        Assert.False(publicaDesativada.Success);
        var listaPublica = await servico.ListarLojasAsync();
        Assert.Empty(listaPublica.Data!);
        var minhaLoja = await servico.ObterLojaPorUsuarioIdAsync(loja.UsuarioId);
        Assert.True(minhaLoja.Success);
        Assert.False(minhaLoja.Data!.Ativa);

        var reativada = await servico.ReativarLojaAsync(loja.Id, loja.UsuarioId);
        Assert.True(reativada.Success, reativada.Message);
        Assert.True(Assert.IsType<LojaResponse>(reativada.Data).Ativa);

        var publicaReativada = await servico.ObterLojaPorIdAsync(loja.Id);
        Assert.True(publicaReativada.Success);
        Assert.Single((await servico.ListarLojasAsync()).Data!);
        Assert.Single(await banco.EstoqueLojas.ToListAsync());
        Assert.Single(await banco.AvaliacoesLoja.ToListAsync());
    }

    [Fact]
    public async Task DesativarEExcluirLojaAsync_BloqueiamOutroLojista()
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = await CadastrarLojaAsync(banco);
        var servico = CriarServico(banco);
        var outroUsuario = Guid.NewGuid();

        var resDesativar = await servico.DesativarLojaAsync(loja.Id, outroUsuario);
        Assert.False(resDesativar.Success);
        Assert.Contains("pertence a outro lojista", resDesativar.Message);

        var resReativar = await servico.ReativarLojaAsync(loja.Id, outroUsuario);
        Assert.False(resReativar.Success);
        Assert.Contains("pertence a outro lojista", resReativar.Message);

        var resExcluir = await servico.ExcluirLojaAsync(loja.Id, outroUsuario);
        Assert.False(resExcluir.Success);
        Assert.Contains("pertence a outro lojista", resExcluir.Message);

        Assert.Single(await banco.Lojas.ToListAsync());
    }

    [Fact]
    public async Task ExcluirLojaAsync_RemoveLojaEstoqueEstatisticasEAvaliacoesPreservandoCatalogoPecas()
    {
        await using var banco = BancoEmMemoria.Criar();
        var loja = await CadastrarLojaAsync(banco);
        var peca = new Peca { Id = 1, Nome = "Velas NGK", Categoria = "Ignição" };
        var estoque = new EstoqueLoja { LojaId = loja.Id, PecaId = peca.Id, PrecoVenda = 45m, QuantidadeEstoque = 10 };
        var stats = new EstatisticaOferta { EstoqueLojaId = estoque.Id, Visualizacoes = 5, Cliques = 1 };
        var avaliador = new Usuario { Nome = "Cliente", Email = "cli@example.test", SenhaHash = "hash" };
        var avaliacao = new AvaliacaoLoja { LojaId = loja.Id, UsuarioId = avaliador.Id, Nota = 4, Recomenda = true };
        banco.AddRange(peca, estoque, stats, avaliador, avaliacao);
        await banco.SaveChangesAsync();

        var resultado = await CriarServico(banco).ExcluirLojaAsync(loja.Id, loja.UsuarioId);

        Assert.True(resultado.Success, resultado.Message);
        Assert.True(resultado.Data);
        Assert.Empty(await banco.Lojas.ToListAsync());
        Assert.Empty(await banco.EstoqueLojas.ToListAsync());
        Assert.Empty(await banco.EstatisticasOferta.ToListAsync());
        Assert.Empty(await banco.AvaliacoesLoja.ToListAsync());
        Assert.Single(await banco.Pecas.ToListAsync());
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
