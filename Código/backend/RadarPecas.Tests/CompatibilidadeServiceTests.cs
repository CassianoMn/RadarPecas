using Moq;
using RadarPecas.Application.Interfaces;
using RadarPecas.Application.Services;
using RadarPecas.Domain.Entities;
using RadarPecas.Infrastructure.Data;
using Xunit;

namespace RadarPecas.Tests;

public class CompatibilidadeServiceTests
{
    private readonly CompatibilidadeService _service;

    public CompatibilidadeServiceTests()
    {
        var mockContext = new Mock<IApplicationDbContext>();
        _service = new CompatibilidadeService(mockContext.Object);
    }

    [Theory]
    [InlineData(2018, 2016, 2022, true)]  // Dentro da faixa
    [InlineData(2016, 2016, 2022, true)]  // No limite inicial
    [InlineData(2022, 2016, 2022, true)]  // No limite final
    [InlineData(2011, 2016, 2022, true)]  // Margem de tolerância anterior (-5 anos)
    [InlineData(2027, 2016, 2022, true)]  // Margem de tolerância posterior (+5 anos)
    [InlineData(2010, 2016, 2022, false)] // Fora da margem anterior
    [InlineData(2028, 2016, 2022, false)] // Fora da margem posterior
    [InlineData(2020, 2016, null, true)]  // Sem limite final
    [InlineData(2010, null, 2015, true)]  // Sem limite inicial
    [InlineData(2020, null, null, true)]  // Sem limites
    public void ValidarAnoModelo_DeveRetornarResultadoEsperado(int anoFabricacao, int? anoInicio, int? anoFim, bool esperado)
    {
        // Act
        var resultado = _service.ValidarAnoModelo(anoFabricacao, anoInicio, anoFim);

        // Assert
        Assert.Equal(esperado, resultado);
    }

    [Theory]
    [InlineData(null, true)]
    [InlineData(2011, true)]
    [InlineData(2010, false)]
    [InlineData(2028, false)]
    public async Task IsPecaCompativelComModeloAsync_ExigeVinculoEAnoDentroDaMargem(
        int? ano, bool compativel)
    {
        await using var banco = BancoEmMemoria.Criar();
        await PopularCompatibilidadesAsync(banco);
        var servico = new CompatibilidadeService(banco);

        Assert.Equal(compativel, await servico.IsPecaCompativelComModeloAsync(1, 1, ano));
        Assert.False(await servico.IsPecaCompativelComModeloAsync(3, 1, ano));
    }

    [Fact]
    public async Task ObterIdsPecasCompativeisAsync_FiltraPorModeloEVerificaMargemDeAno()
    {
        await using var banco = BancoEmMemoria.Criar();
        await PopularCompatibilidadesAsync(banco);
        var servico = new CompatibilidadeService(banco);

        var comAnoNaMargem = await servico.ObterIdsPecasCompativeisAsync(1, 2027);
        var foraDaMargem = await servico.ObterIdsPecasCompativeisAsync(1, 2028);
        var semAno = await servico.ObterIdsPecasCompativeisAsync(2);

        Assert.Equal(new[] { 1, 2 }, comAnoNaMargem.OrderBy(id => id));
        Assert.Empty(foraDaMargem);
        Assert.Equal(3, Assert.Single(semAno));
    }

    private static async Task PopularCompatibilidadesAsync(RadarPecasDbContext banco)
    {
        banco.ModelosMoto.AddRange(
            new ModeloMoto { Id = 1, Marca = "Honda", Modelo = "Modelo A", AnoInicio = 2016, AnoFim = 2022 },
            new ModeloMoto { Id = 2, Marca = "Yamaha", Modelo = "Modelo B" });
        banco.Pecas.AddRange(
            new Peca { Id = 1, Nome = "Pastilha", Categoria = "Freios" },
            new Peca { Id = 2, Nome = "Lona", Categoria = "Freios" },
            new Peca { Id = 3, Nome = "Filtro", Categoria = "Filtros" });
        banco.CompatibilidadesPecaMoto.AddRange(
            new CompatibilidadePecaMoto { PecaId = 1, ModeloMotoId = 1 },
            new CompatibilidadePecaMoto { PecaId = 2, ModeloMotoId = 1 },
            new CompatibilidadePecaMoto { PecaId = 3, ModeloMotoId = 2 });
        await banco.SaveChangesAsync();
    }
}
