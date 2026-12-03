using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarPecas.Application.DTOs.Estoque;
using RadarPecas.Application.Interfaces;

namespace RadarPecas.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
public class EstoqueController(IEstoqueService estoqueService) : ControllerBase
{
    [HttpGet("{id:guid}")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterPorId(Guid id, CancellationToken ct) =>
        this.FromResult(await estoqueService.ObterPorIdAsync(id, this.GetUserIdOrNull(), ct));

    [HttpPost]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status201Created)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> AdicionarEstoque([FromBody] CreateEstoqueRequest request, CancellationToken ct) =>
        this.FromCreatedResult(await estoqueService.AdicionarEstoqueAsync(request, this.GetUserId(), ct), nameof(ObterPorId), d => new { id = d.Id });

    [HttpPut("{id:guid}")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> AtualizarEstoque(Guid id, [FromBody] UpdateEstoqueRequest request, CancellationToken ct) =>
        this.FromResult(await estoqueService.AtualizarEstoqueAsync(id, request, this.GetUserId(), ct));

    [HttpPut("{id:guid}/promocao")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> AtualizarPromocao(Guid id, [FromBody] AtualizarPromocaoRequest request, CancellationToken ct) =>
        this.FromResult(await estoqueService.AtualizarPromocaoAsync(id, request, this.GetUserId(), ct));

    [HttpDelete("{id:guid}")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> RemoverEstoque(Guid id, CancellationToken ct) =>
        this.FromResult(await estoqueService.RemoverEstoqueAsync(id, this.GetUserId(), ct));
}
