using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Avaliacoes;
using RadarPecas.Application.DTOs.Common;
using RadarPecas.Application.Interfaces;
using RadarPecas.Domain.Entities;

namespace RadarPecas.Application.Services;

public class AvaliacaoService : IAvaliacaoService
{
    private readonly IApplicationDbContext _context;

    public AvaliacaoService(IApplicationDbContext context)
    {
        _context = context;
    }

    public async Task<ApiResponse<AvaliacoesResumoResponse>> ObterAvaliacoesLojaAsync(
        Guid lojaId,
        Guid? solicitanteUsuarioId = null,
        CancellationToken cancellationToken = default)
    {
        var lojaVisivel = await _context.Lojas
            .AsNoTracking()
            .AnyAsync(
                l => l.Id == lojaId && (l.Ativa || (solicitanteUsuarioId.HasValue && l.UsuarioId == solicitanteUsuarioId.Value)),
                cancellationToken);

        if (!lojaVisivel) return ApiResponse<AvaliacoesResumoResponse>.Fail("Loja não encontrada.");

        // Projeção leve: busca apenas Usuario.Nome sem carregar SenhaHash
        var lista = await _context.AvaliacoesLoja
            .AsNoTracking()
            .Where(a => a.LojaId == lojaId)
            .OrderByDescending(a => a.DataAvaliacao)
            .Select(a => new AvaliacaoResponse
            {
                Id = a.Id,
                LojaId = a.LojaId,
                UsuarioId = a.UsuarioId,
                NomeUsuario = a.Usuario != null ? a.Usuario.Nome : "Cliente",
                Nota = a.Nota,
                Comentario = a.Comentario,
                Recomenda = a.Recomenda,
                DataAvaliacao = a.DataAvaliacao
            })
            .ToListAsync(cancellationToken);

        var total = lista.Count;
        var media = total > 0 ? Math.Round(lista.Average(a => a.Nota), 1) : 5.0;
        var percentualRecomenda = total > 0 ? Math.Round((double)lista.Count(a => a.Recomenda) / total * 100, 1) : 100.0;

        return ApiResponse<AvaliacoesResumoResponse>.Ok(new AvaliacoesResumoResponse
        {
            LojaId = lojaId,
            MediaNotas = media,
            TotalAvaliacoes = total,
            PercentualRecomendacao = percentualRecomenda,
            Avaliacoes = lista
        });
    }

    public async Task<ApiResponse<AvaliacaoResponse>> AvaliarLojaAsync(
        Guid usuarioId,
        Guid lojaId,
        CriarAvaliacaoRequest request,
        CancellationToken cancellationToken = default)
    {
        if (request.Nota < 1 || request.Nota > 5)
            return ApiResponse<AvaliacaoResponse>.Fail("A nota da avaliação deve estar entre 1 e 5 estrelas.");

        var lojaOwner = await _context.Lojas
            .AsNoTracking()
            .Where(l => l.Id == lojaId && l.Ativa)
            .Select(l => (Guid?)l.UsuarioId)
            .FirstOrDefaultAsync(cancellationToken);

        if (!lojaOwner.HasValue)
            return ApiResponse<AvaliacaoResponse>.Fail("Loja não encontrada.");

        if (lojaOwner.Value == usuarioId)
            return ApiResponse<AvaliacaoResponse>.Fail("Você não pode avaliar a própria loja.");

        var avaliacao = await _context.AvaliacoesLoja
            .FirstOrDefaultAsync(a => a.LojaId == lojaId && a.UsuarioId == usuarioId, cancellationToken);

        var atualizacao = avaliacao != null;
        if (atualizacao)
        {
            avaliacao!.Nota = request.Nota;
            avaliacao.Comentario = DomainHelpers.NullIfWhiteSpace(request.Comentario);
            avaliacao.Recomenda = request.Recomenda;
            avaliacao.DataAvaliacao = DateTime.UtcNow;
        }
        else
        {
            avaliacao = new AvaliacaoLoja
            {
                LojaId = lojaId,
                UsuarioId = usuarioId,
                Nota = request.Nota,
                Comentario = DomainHelpers.NullIfWhiteSpace(request.Comentario),
                Recomenda = request.Recomenda,
                DataAvaliacao = DateTime.UtcNow
            };
            await _context.AvaliacoesLoja.AddAsync(avaliacao, cancellationToken);
        }

        await _context.SaveChangesAsync(cancellationToken);

        var nomeUsuario = await _context.Usuarios
            .AsNoTracking()
            .Where(u => u.Id == usuarioId)
            .Select(u => u.Nome)
            .FirstOrDefaultAsync(cancellationToken) ?? "Cliente";

        return ApiResponse<AvaliacaoResponse>.Ok(new AvaliacaoResponse
        {
            Id = avaliacao.Id,
            LojaId = avaliacao.LojaId,
            UsuarioId = avaliacao.UsuarioId,
            NomeUsuario = nomeUsuario,
            Nota = avaliacao.Nota,
            Comentario = avaliacao.Comentario,
            Recomenda = avaliacao.Recomenda,
            DataAvaliacao = avaliacao.DataAvaliacao
        }, atualizacao ? "Sua avaliação foi atualizada com sucesso." : "Avaliação registrada com sucesso.");
    }
}
