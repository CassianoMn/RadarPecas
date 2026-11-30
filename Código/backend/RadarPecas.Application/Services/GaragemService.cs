using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Common;
using RadarPecas.Application.DTOs.Garagem;
using RadarPecas.Application.Interfaces;
using RadarPecas.Domain.Entities;

namespace RadarPecas.Application.Services;

public class GaragemService : IGaragemService
{
    private const int AnoMinimoGlobal = 1950;
    private const int MargemAnosAnterior = 15;
    private const int MargemAnosPosterior = 5;

    private readonly IApplicationDbContext _context;

    public GaragemService(IApplicationDbContext context)
    {
        _context = context;
    }

    private static (int MinAno, int MaxAno) ObterLimitesAnoPermitidos(ModeloMoto? modelo)
    {
        var anoMaximoGlobal = DateTime.UtcNow.Year + 2;
        var minAno = modelo?.AnoInicio.HasValue == true
            ? Math.Max(AnoMinimoGlobal, modelo.AnoInicio.Value - MargemAnosAnterior)
            : AnoMinimoGlobal;
        var maxAno = modelo?.AnoFim.HasValue == true
            ? Math.Min(anoMaximoGlobal, modelo.AnoFim.Value + MargemAnosPosterior)
            : anoMaximoGlobal;

        if (minAno > maxAno)
        {
            minAno = AnoMinimoGlobal;
        }

        return (minAno, maxAno);
    }

    private static string? ValidarAnoFabricacao(int anoFabricacao, ModeloMoto? modelo)
    {
        var anoMaximoGlobal = DateTime.UtcNow.Year + 2;
        if (anoFabricacao < AnoMinimoGlobal || anoFabricacao > anoMaximoGlobal)
        {
            return $"Ano de fabricação deve estar entre {AnoMinimoGlobal} e {anoMaximoGlobal}.";
        }

        if (modelo != null)
        {
            var (minAno, maxAno) = ObterLimitesAnoPermitidos(modelo);
            if (anoFabricacao < minAno)
            {
                return $"O ano informado para o modelo {modelo.Modelo} deve ser a partir de {minAno}.";
            }

            if (anoFabricacao > maxAno)
            {
                return $"O ano informado para o modelo {modelo.Modelo} deve ser até {maxAno}.";
            }
        }

        return null;
    }

    public async Task<ApiResponse<List<GaragemItemResponse>>> GetMotosDoUsuarioAsync(Guid usuarioId, CancellationToken cancellationToken = default)
    {
        var motos = await _context.GaragemVirtual
            .AsNoTracking()
            .Include(g => g.ModeloMoto)
            .Where(g => g.UsuarioId == usuarioId)
            .OrderByDescending(g => g.AnoFabricacao)
            .Select(g => new GaragemItemResponse
            {
                Id = g.Id,
                UsuarioId = g.UsuarioId,
                ModeloMotoId = g.ModeloMotoId,
                Marca = g.ModeloMoto != null ? g.ModeloMoto.Marca : string.Empty,
                Modelo = g.ModeloMoto != null ? g.ModeloMoto.Modelo : string.Empty,
                AnoInicio = g.ModeloMoto != null ? g.ModeloMoto.AnoInicio : null,
                AnoFim = g.ModeloMoto != null ? g.ModeloMoto.AnoFim : null,
                AnoFabricacao = g.AnoFabricacao,
                Apelido = g.Apelido,
                FotoMotoUrl = g.FotoMotoUrl
            })
            .ToListAsync(cancellationToken);

        return ApiResponse<List<GaragemItemResponse>>.Ok(motos);
    }

    public async Task<ApiResponse<GaragemItemResponse>> GetMotoPorIdAsync(Guid usuarioId, Guid garagemId, CancellationToken cancellationToken = default)
    {
        var g = await _context.GaragemVirtual
            .AsNoTracking()
            .Include(g => g.ModeloMoto)
            .FirstOrDefaultAsync(g => g.Id == garagemId && g.UsuarioId == usuarioId, cancellationToken);

        if (g == null)
        {
            return ApiResponse<GaragemItemResponse>.Fail("Motocicleta não encontrada na sua garagem.");
        }

        var response = new GaragemItemResponse
        {
            Id = g.Id,
            UsuarioId = g.UsuarioId,
            ModeloMotoId = g.ModeloMotoId,
            Marca = g.ModeloMoto != null ? g.ModeloMoto.Marca : string.Empty,
            Modelo = g.ModeloMoto != null ? g.ModeloMoto.Modelo : string.Empty,
            AnoInicio = g.ModeloMoto != null ? g.ModeloMoto.AnoInicio : null,
            AnoFim = g.ModeloMoto != null ? g.ModeloMoto.AnoFim : null,
            AnoFabricacao = g.AnoFabricacao,
            Apelido = g.Apelido,
            FotoMotoUrl = g.FotoMotoUrl
        };

        return ApiResponse<GaragemItemResponse>.Ok(response);
    }

    public async Task<ApiResponse<GaragemItemResponse>> AdicionarMotoAsync(Guid usuarioId, AddGaragemMotoRequest request, CancellationToken cancellationToken = default)
    {
        var modelo = await _context.ModelosMoto.FirstOrDefaultAsync(m => m.Id == request.ModeloMotoId, cancellationToken);
        if (modelo == null)
        {
            return ApiResponse<GaragemItemResponse>.Fail("Modelo de motocicleta selecionado não existe.");
        }

        var erroAno = ValidarAnoFabricacao(request.AnoFabricacao, modelo);
        if (erroAno != null)
        {
            return ApiResponse<GaragemItemResponse>.Fail(erroAno);
        }

        var garagemItem = new GaragemVirtual
        {
            UsuarioId = usuarioId,
            ModeloMotoId = request.ModeloMotoId,
            AnoFabricacao = request.AnoFabricacao,
            Apelido = request.Apelido?.Trim(),
            FotoMotoUrl = request.FotoMotoUrl
        };

        await _context.GaragemVirtual.AddAsync(garagemItem, cancellationToken);
        await _context.SaveChangesAsync(cancellationToken);

        var response = new GaragemItemResponse
        {
            Id = garagemItem.Id,
            UsuarioId = garagemItem.UsuarioId,
            ModeloMotoId = modelo.Id,
            Marca = modelo.Marca,
            Modelo = modelo.Modelo,
            AnoInicio = modelo.AnoInicio,
            AnoFim = modelo.AnoFim,
            AnoFabricacao = garagemItem.AnoFabricacao,
            Apelido = garagemItem.Apelido,
            FotoMotoUrl = garagemItem.FotoMotoUrl
        };

        return ApiResponse<GaragemItemResponse>.Ok(response, "Motocicleta adicionada à sua Garagem Virtual.");
    }

    public async Task<ApiResponse<GaragemItemResponse>> AtualizarMotoAsync(Guid usuarioId, Guid garagemId, UpdateGaragemMotoRequest request, CancellationToken cancellationToken = default)
    {
        var item = await _context.GaragemVirtual
            .Include(g => g.ModeloMoto)
            .FirstOrDefaultAsync(g => g.Id == garagemId && g.UsuarioId == usuarioId, cancellationToken);

        if (item == null)
        {
            return ApiResponse<GaragemItemResponse>.Fail("Motocicleta não encontrada na sua garagem.");
        }

        var erroAno = ValidarAnoFabricacao(request.AnoFabricacao, item.ModeloMoto);
        if (erroAno != null)
        {
            return ApiResponse<GaragemItemResponse>.Fail(erroAno);
        }

        item.AnoFabricacao = request.AnoFabricacao;
        item.Apelido = request.Apelido?.Trim();
        item.FotoMotoUrl = request.FotoMotoUrl;

        await _context.SaveChangesAsync(cancellationToken);

        var response = new GaragemItemResponse
        {
            Id = item.Id,
            UsuarioId = item.UsuarioId,
            ModeloMotoId = item.ModeloMotoId,
            Marca = item.ModeloMoto?.Marca ?? string.Empty,
            Modelo = item.ModeloMoto?.Modelo ?? string.Empty,
            AnoInicio = item.ModeloMoto?.AnoInicio,
            AnoFim = item.ModeloMoto?.AnoFim,
            AnoFabricacao = item.AnoFabricacao,
            Apelido = item.Apelido,
            FotoMotoUrl = item.FotoMotoUrl
        };

        return ApiResponse<GaragemItemResponse>.Ok(response, "Motocicleta atualizada com sucesso.");
    }

    public async Task<ApiResponse<bool>> RemoverMotoAsync(Guid usuarioId, Guid garagemId, CancellationToken cancellationToken = default)
    {
        var item = await _context.GaragemVirtual
            .FirstOrDefaultAsync(g => g.Id == garagemId && g.UsuarioId == usuarioId, cancellationToken);

        if (item == null)
        {
            return ApiResponse<bool>.Fail("Motocicleta não encontrada na sua garagem.");
        }

        _context.GaragemVirtual.Remove(item);
        await _context.SaveChangesAsync(cancellationToken);

        return ApiResponse<bool>.Ok(true, "Motocicleta removida da Garagem Virtual.");
    }
}
