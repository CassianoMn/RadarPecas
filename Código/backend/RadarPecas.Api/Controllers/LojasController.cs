using System.Security.Claims;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;
using RadarPecas.Application.DTOs.Avaliacoes;
using RadarPecas.Application.DTOs.Lojas;
using RadarPecas.Application.Interfaces;

namespace RadarPecas.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
public class LojasController : ControllerBase
{
    private readonly ILojaService _lojaService;
    private readonly IEstoqueService _estoqueService;
    private readonly IAvaliacaoService _avaliacaoService;

    public LojasController(
        ILojaService lojaService,
        IEstoqueService estoqueService,
        IAvaliacaoService avaliacaoService)
    {
        _lojaService = lojaService;
        _estoqueService = estoqueService;
        _avaliacaoService = avaliacaoService;
    }

    private Guid GetUserId()
    {
        var idStr = User.FindFirst(ClaimTypes.NameIdentifier)?.Value;
        return Guid.TryParse(idStr, out var id) ? id : Guid.Empty;
    }

    [HttpGet]
    [EnableRateLimiting("busca")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public async Task<IActionResult> Listar(
        [FromQuery] decimal? userLat,
        [FromQuery] decimal? userLon,
        [FromQuery] decimal? raioKm)
    {
        var result = await _lojaService.ListarLojasAsync(userLat, userLon, raioKm);
        return Ok(result);
    }

    [HttpGet("paginadas")]
    [EnableRateLimiting("busca")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    public async Task<IActionResult> ListarPaginadas(
        [FromQuery] decimal? userLat,
        [FromQuery] decimal? userLon,
        [FromQuery] decimal? raioKm,
        [FromQuery] string? ordenacao = "proximas",
        [FromQuery] int page = 1,
        [FromQuery] int pageSize = 12)
    {
        var result = await _lojaService.ListarLojasPaginadoAsync(userLat, userLon, raioKm, ordenacao, page, pageSize);
        return Ok(result);
    }

    [HttpGet("{id:guid}")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterPorId(
        Guid id,
        [FromQuery] decimal? userLat,
        [FromQuery] decimal? userLon)
    {
        var result = await _lojaService.ObterLojaPorIdAsync(id, userLat, userLon);
        if (!result.Success)
        {
            return NotFound(result);
        }
        return Ok(result);
    }

    [HttpGet("minha-loja")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterMinhaLoja()
    {
        var userId = GetUserId();
        var result = await _lojaService.ObterLojaPorUsuarioIdAsync(userId);
        if (!result.Success)
        {
            return NotFound(result);
        }
        return Ok(result);
    }

    [HttpPost]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status201Created)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> CriarLoja([FromBody] CreateLojaRequest request)
    {
        var userId = GetUserId();
        var result = await _lojaService.CriarLojaAsync(userId, request);
        if (!result.Success)
        {
            return this.ToFailureResult(result);
        }
        return CreatedAtAction(nameof(ObterPorId), new { id = result.Data!.Id }, result);
    }

    [HttpPut("{id:guid}")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> AtualizarLoja(Guid id, [FromBody] UpdateLojaRequest request)
    {
        var result = await _lojaService.AtualizarLojaAsync(id, request, GetUserId());
        if (!result.Success)
        {
            return this.ToFailureResult(result);
        }
        return Ok(result);
    }

    [HttpPatch("{id:guid}/desativar")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> DesativarLoja(Guid id)
    {
        var result = await _lojaService.DesativarLojaAsync(id, GetUserId());
        if (!result.Success)
        {
            return this.ToFailureResult(result);
        }
        return Ok(result);
    }

    [HttpPatch("{id:guid}/reativar")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ReativarLoja(Guid id)
    {
        var result = await _lojaService.ReativarLojaAsync(id, GetUserId());
        if (!result.Success)
        {
            return this.ToFailureResult(result);
        }
        return Ok(result);
    }

    [HttpDelete("{id:guid}")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status401Unauthorized)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ExcluirLoja(Guid id)
    {
        var result = await _lojaService.ExcluirLojaAsync(id, GetUserId());
        if (!result.Success)
        {
            return this.ToFailureResult(result);
        }
        return Ok(result);
    }

    [HttpGet("{id:guid}/estoque")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ListarEstoque(
        Guid id,
        [FromQuery] string? busca,
        [FromQuery] bool? apenasPromocao,
        [FromQuery] int page = 1,
        [FromQuery] int pageSize = 10)
    {
        var userId = GetUserId();
        Guid? solicitanteId = userId == Guid.Empty ? null : userId;
        var result = await _estoqueService.ListarEstoqueLojaAsync(id, busca, apenasPromocao, page, pageSize, solicitanteId);
        if (!result.Success)
        {
            return this.ToFailureResult(result);
        }
        return Ok(result);
    }

    [HttpGet("{id:guid}/avaliacoes")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterAvaliacoes(Guid id)
    {
        var userId = GetUserId();
        Guid? solicitanteId = userId == Guid.Empty ? null : userId;
        var result = await _avaliacaoService.ObterAvaliacoesLojaAsync(id, solicitanteId);
        if (!result.Success)
        {
            return this.ToFailureResult(result);
        }
        return Ok(result);
    }

    [HttpPost("{id:guid}/avaliacoes")]
    [Authorize]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status400BadRequest)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    [ProducesResponseType(StatusCodes.Status422UnprocessableEntity)]
    public async Task<IActionResult> AvaliarLoja(Guid id, [FromBody] CriarAvaliacaoRequest request)
    {
        var userId = GetUserId();
        var result = await _avaliacaoService.AvaliarLojaAsync(userId, id, request);
        if (!result.Success)
        {
            return this.ToFailureResult(result);
        }
        return Ok(result);
    }

    [HttpGet("{id:guid}/dashboard")]
    [Authorize(Roles = "LOJISTA")]
    [ProducesResponseType(StatusCodes.Status200OK)]
    [ProducesResponseType(StatusCodes.Status403Forbidden)]
    [ProducesResponseType(StatusCodes.Status404NotFound)]
    public async Task<IActionResult> ObterDashboard(Guid id)
    {
        var result = await _lojaService.ObterDashboardLojistaAsync(id, GetUserId());
        if (!result.Success)
        {
            return this.ToFailureResult(result);
        }
        return Ok(result);
    }
}
