using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarPecas.Application.DTOs.Pecas;
using RadarPecas.Application.Interfaces;

namespace RadarPecas.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
public class PecasController(IPecaService pecaService) : ControllerBase
{
    [HttpGet]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public async Task<IActionResult> Listar(
        [FromQuery] string? termo, [FromQuery] string? categoria, [FromQuery] int? modeloMotoId,
        [FromQuery] int page = 1, [FromQuery] int pageSize = 10, CancellationToken ct = default) =>
        Ok(await pecaService.ListarPecasAsync(termo, categoria, modeloMotoId, page, pageSize, ct));

    [HttpGet("categorias")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public async Task<IActionResult> ListarCategorias(
        [FromQuery] int? modeloMotoId = null, [FromQuery] int? anoFabricacao = null, CancellationToken ct = default) =>
        Ok(await pecaService.ListarCategoriasAsync(modeloMotoId, anoFabricacao, ct));

    [HttpGet("{id:int}")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterPorId(int id, CancellationToken ct) =>
        this.FromResult(await pecaService.ObterPorIdAsync(id, ct));

    [HttpPost]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status201Created)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> Criar([FromBody] CreatePecaRequest request, CancellationToken ct) =>
        this.FromCreatedResult(await pecaService.CriarPecaAsync(request, ct), nameof(ObterPorId), d => new { id = d.Id });

    [HttpPut("{id:int}")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> Atualizar(int id, [FromBody] UpdatePecaRequest request, CancellationToken ct) =>
        this.FromResult(await pecaService.AtualizarPecaAsync(id, request, ct));

    [HttpPatch("{id:int}/foto")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> AtualizarFoto(int id, [FromBody] UpdatePecaFotoRequest request, CancellationToken ct) =>
        this.FromResult(await pecaService.AtualizarFotoPecaAsync(id, request, ct));

    [HttpDelete("{id:int}")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> Deletar(int id, CancellationToken ct) =>
        this.FromResult(await pecaService.DeletarPecaAsync(id, ct));

    [HttpPost("{id:int}/compatibilidades")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> AdicionarCompatibilidade(int id, [FromBody] CompatibilidadeRequest request, CancellationToken ct) =>
        this.FromResult(await pecaService.AdicionarCompatibilidadeAsync(id, request.ModeloMotoId, ct));

    [HttpDelete("{id:int}/compatibilidades/{modeloMotoId:int}")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    public async Task<IActionResult> RemoverCompatibilidade(int id, int modeloMotoId, CancellationToken ct) =>
        this.FromResult(await pecaService.RemoverCompatibilidadeAsync(id, modeloMotoId, ct));
}
