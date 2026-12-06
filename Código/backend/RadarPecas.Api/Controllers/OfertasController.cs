using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;
using RadarPecas.Application.Interfaces;

namespace RadarPecas.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
public class OfertasController(IEstoqueService estoqueService, IEstatisticaService estatisticaService) : ControllerBase
{
    [HttpGet("{id:guid}")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterDetalhes(
        Guid id, [FromQuery] decimal? userLat, [FromQuery] decimal? userLon, CancellationToken ct)
    {
        var result = await estoqueService.ObterDetalhesOfertaAsync(id, userLat, userLon, ct);
        if (!result.Success) return NotFound(result);

        await estatisticaService.RegistrarVisualizacaoAsync(id, ct);
        return Ok(result);
    }

    [HttpPost("{id:guid}/visualizacao")]
    [EnableRateLimiting("metricas")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public async Task<IActionResult> RegistrarVisualizacao(Guid id, CancellationToken ct)
    {
        await estatisticaService.RegistrarVisualizacaoAsync(id, ct);
        return Ok(new { success = true });
    }

    [HttpPost("{id:guid}/clique")]
    [EnableRateLimiting("metricas")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public async Task<IActionResult> RegistrarClique(Guid id, CancellationToken ct)
    {
        await estatisticaService.RegistrarCliqueAsync(id, ct);
        return Ok(new { success = true });
    }
}
