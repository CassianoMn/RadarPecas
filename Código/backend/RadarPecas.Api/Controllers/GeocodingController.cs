using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;
using RadarPecas.Application.DTOs.Common;
using RadarPecas.Application.DTOs.Geocoding;
using RadarPecas.Application.Interfaces;

namespace RadarPecas.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
public class GeocodingController(INominatimGeocodingService geocodingService) : ControllerBase
{
    [HttpGet("sugestoes")]
    [EnableRateLimiting("busca")]
    [ProducesResponseType(typeof(ApiResponse<List<LocalizacaoSugestaoResponse>>), StatusCodes.Status200OK)]
    public async Task<IActionResult> BuscarSugestoes(
        [FromQuery] string? query,
        [FromQuery] string? q = null,
        [FromQuery] int limite = 15,
        CancellationToken cancellationToken = default)
    {
        var termo = string.IsNullOrWhiteSpace(query) ? q : query;
        if (string.IsNullOrWhiteSpace(termo) || termo.Trim().Length < 2)
            return Ok(ApiResponse<List<LocalizacaoSugestaoResponse>>.Ok([]));

        var sugestoes = await geocodingService.BuscarSugestoesAsync(termo, Math.Clamp(limite, 1, 15), cancellationToken);
        return Ok(ApiResponse<List<LocalizacaoSugestaoResponse>>.Ok(sugestoes));
    }
}
