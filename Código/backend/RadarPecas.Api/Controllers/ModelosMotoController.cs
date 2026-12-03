using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarPecas.Application.DTOs.Garagem;
using RadarPecas.Application.Interfaces;

namespace RadarPecas.Api.Controllers;

[ApiController]
[Route("api/modelos-moto")]
public class ModelosMotoController(IModeloMotoService modeloMotoService) : ControllerBase
{
    [HttpGet]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public async Task<IActionResult> Listar([FromQuery] string? marca, [FromQuery] string? busca, CancellationToken ct) =>
        Ok(await modeloMotoService.ListarModelosAsync(marca, busca, ct));

    [HttpGet("marcas")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public async Task<IActionResult> ListarMarcas(CancellationToken ct) =>
        Ok(await modeloMotoService.ListarMarcasAsync(ct));

    [HttpGet("{id:int}")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterPorId(int id, CancellationToken ct) =>
        this.FromResult(await modeloMotoService.ObterPorIdAsync(id, ct));

    [HttpPost]
    [Authorize]
    [ProducesResponseType(StatusCodes.Status201Created)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> Criar([FromBody] CreateModeloMotoRequest request, CancellationToken ct) =>
        this.FromCreatedResult(await modeloMotoService.CriarModeloAsync(request, ct), nameof(ObterPorId), d => new { id = d.Id });
}
