using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;
using RadarPecas.Application.DTOs.Avaliacoes;
using RadarPecas.Application.DTOs.Lojas;
using RadarPecas.Application.Interfaces;

namespace RadarPecas.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
public class LojasController(
    ILojaService lojaService,
    IEstoqueService estoqueService,
    IAvaliacaoService avaliacaoService) : ControllerBase
{
    [HttpGet]
    [EnableRateLimiting("busca")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public async Task<IActionResult> Listar(
        [FromQuery] decimal? userLat, [FromQuery] decimal? userLon, [FromQuery] decimal? raioKm, CancellationToken ct) =>
        Ok(await lojaService.ListarLojasAsync(userLat, userLon, raioKm, ct));

    [HttpGet("paginadas")]
    [EnableRateLimiting("busca")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public async Task<IActionResult> ListarPaginadas(
        [FromQuery] decimal? userLat, [FromQuery] decimal? userLon, [FromQuery] decimal? raioKm,
        [FromQuery] string? ordenacao = "proximas", [FromQuery] int page = 1, [FromQuery] int pageSize = 12,
        CancellationToken ct = default) =>
        Ok(await lojaService.ListarLojasPaginadoAsync(userLat, userLon, raioKm, ordenacao, page, pageSize, ct));

    [HttpGet("{id:guid}")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterPorId(Guid id, [FromQuery] decimal? userLat, [FromQuery] decimal? userLon, CancellationToken ct) =>
        this.FromResult(await lojaService.ObterLojaPorIdAsync(id, userLat, userLon, ct));

    [HttpGet("minha-loja")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterMinhaLoja(CancellationToken ct) =>
        this.FromResult(await lojaService.ObterLojaPorUsuarioIdAsync(this.GetUserId(), ct));

    [HttpPost]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status201Created)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> CriarLoja([FromBody] CreateLojaRequest request, CancellationToken ct) =>
        this.FromCreatedResult(await lojaService.CriarLojaAsync(this.GetUserId(), request, ct), nameof(ObterPorId), d => new { id = d.Id });

    [HttpPut("{id:guid}")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> AtualizarLoja(Guid id, [FromBody] UpdateLojaRequest request, CancellationToken ct) =>
        this.FromResult(await lojaService.AtualizarLojaAsync(id, request, this.GetUserId(), ct));

    [HttpPatch("{id:guid}/desativar")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> DesativarLoja(Guid id, CancellationToken ct) =>
        this.FromResult(await lojaService.DesativarLojaAsync(id, this.GetUserId(), ct));

    [HttpPatch("{id:guid}/reativar")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ReativarLoja(Guid id, CancellationToken ct) =>
        this.FromResult(await lojaService.ReativarLojaAsync(id, this.GetUserId(), ct));

    [HttpDelete("{id:guid}")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ExcluirLoja(Guid id, CancellationToken ct) =>
        this.FromResult(await lojaService.ExcluirLojaAsync(id, this.GetUserId(), ct));

    [HttpGet("{id:guid}/estoque")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ListarEstoque(
        Guid id, [FromQuery] string? busca, [FromQuery] bool? apenasPromocao,
        [FromQuery] int page = 1, [FromQuery] int pageSize = 10, CancellationToken ct = default) =>
        this.FromResult(await estoqueService.ListarEstoqueLojaAsync(id, busca, apenasPromocao, page, pageSize, this.GetUserIdOrNull(), ct));

    [HttpGet("{id:guid}/avaliacoes")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterAvaliacoes(Guid id, CancellationToken ct) =>
        this.FromResult(await avaliacaoService.ObterAvaliacoesLojaAsync(id, this.GetUserIdOrNull(), ct));

    [HttpPost("{id:guid}/avaliacoes")]
    [Authorize]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> AvaliarLoja(Guid id, [FromBody] CriarAvaliacaoRequest request, CancellationToken ct) =>
        this.FromResult(await avaliacaoService.AvaliarLojaAsync(this.GetUserId(), id, request, ct));

    [HttpGet("{id:guid}/dashboard")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterDashboard(Guid id, CancellationToken ct) =>
        this.FromResult(await lojaService.ObterDashboardLojistaAsync(id, this.GetUserId(), ct));
}
