using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;
using RadarPecas.Application.DTOs.Busca;
using RadarPecas.Application.Interfaces;

namespace RadarPecas.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
public class BuscaController(IBuscaRecomendacaoService buscaService) : ControllerBase
{
    [HttpGet]
    [EnableRateLimiting("busca")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public async Task<IActionResult> Buscar([FromQuery] BuscaFiltrosRequest filtros, CancellationToken ct) =>
        Ok(await buscaService.BuscarOfertasAsync(filtros, this.GetUserIdOrNull(), ct));
}
