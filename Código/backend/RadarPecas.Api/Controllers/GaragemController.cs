using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarPecas.Application.DTOs.Garagem;
using RadarPecas.Application.Interfaces;

namespace RadarPecas.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
[Authorize]
public class GaragemController(IGaragemService garagemService) : ControllerBase
{
    [HttpGet]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public async Task<IActionResult> ListarMotos(CancellationToken ct) =>
        Ok(await garagemService.GetMotosDoUsuarioAsync(this.GetUserId(), ct));

    [HttpGet("{id:guid}")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterMoto(Guid id, CancellationToken ct) =>
        this.FromResult(await garagemService.GetMotoPorIdAsync(this.GetUserId(), id, ct));

    [HttpPost]
    [ProducesResponseType(StatusCodes.Status201Created)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> AdicionarMoto([FromBody] AddGaragemMotoRequest request, CancellationToken ct) =>
        this.FromCreatedResult(await garagemService.AdicionarMotoAsync(this.GetUserId(), request, ct), nameof(ObterMoto), d => new { id = d.Id });

    [HttpPut("{id:guid}")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> AtualizarMoto(Guid id, [FromBody] UpdateGaragemMotoRequest request, CancellationToken ct) =>
        this.FromResult(await garagemService.AtualizarMotoAsync(this.GetUserId(), id, request, ct));

    [HttpDelete("{id:guid}")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> RemoverMoto(Guid id, CancellationToken ct) =>
        this.FromResult(await garagemService.RemoverMotoAsync(this.GetUserId(), id, ct));
}
