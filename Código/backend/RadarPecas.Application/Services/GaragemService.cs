using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Common;
using RadarPecas.Application.DTOs.Garagem;
using RadarPecas.Application.Interfaces;
using RadarPecas.Domain.Entities;

namespace RadarPecas.Application.Services;

public class GaragemService : IGaragemService
{
    public const int AnoMinimoGlobal = 1950;
    private const int MargemAnosAnterior = 15;
    private const int MargemAnosPosterior = 5;

    private readonly IApplicationDbContext _context;

    public GaragemService(IApplicationDbContext context)
    {
        _context = context;
    }

    public static (int MinAno, int MaxAno) ObterLimitesAnoPermitidos(ModeloMoto? modelo, int? anoUtcAtual = null)
    {
        var anoMaximoGlobal = (anoUtcAtual ?? DateTime.UtcNow.Year) + 2;
        var maxAno = modelo?.AnoFim.HasValue == true
            ? Math.Clamp(modelo.AnoFim.Value + MargemAnosPosterior, AnoMinimoGlobal, anoMaximoGlobal)
            : anoMaximoGlobal;
        var minAno = modelo?.AnoInicio.HasValue == true
            ? Math.Max(AnoMinimoGlobal, modelo.AnoInicio.Value - MargemAnosAnterior)
            : AnoMinimoGlobal;

        if (minAno > maxAno)
            minAno = AnoMinimoGlobal;

        return (minAno, maxAno);
    }

    private static string? ValidarAnoFabricacao(int anoFabricacao, ModeloMoto? modelo)
    {
        var anoMaximoGlobal = DateTime.UtcNow.Year + 2;
        if (anoFabricacao < AnoMinimoGlobal || anoFabricacao > anoMaximoGlobal)
            return $"Ano de fabricação deve estar entre {AnoMinimoGlobal} e {anoMaximoGlobal}.";

        if (modelo != null)
        {
            var (minAno, maxAno) = ObterLimitesAnoPermitidos(modelo);
            if (anoFabricacao < minAno)
                return $"O ano informado para o modelo {modelo.Modelo} deve ser a partir de {minAno}.";
            if (anoFabricacao > maxAno)
                return $"O ano informado para o modelo {modelo.Modelo} deve ser até {maxAno}.";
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
            .ThenBy(g => g.Id)
            .ToListAsync(cancellationToken);

        return ApiResponse<List<GaragemItemResponse>>.Ok(motos.Select(g => DomainHelpers.MapearGaragem(g)).ToList());
    }

    public async Task<ApiResponse<GaragemItemResponse>> GetMotoPorIdAsync(Guid usuarioId, Guid garagemId, CancellationToken cancellationToken = default)
    {
        var g = await _context.GaragemVirtual
            .AsNoTracking()
            .Include(x => x.ModeloMoto)
            .FirstOrDefaultAsync(x => x.Id == garagemId && x.UsuarioId == usuarioId, cancellationToken);

        return g == null
            ? ApiResponse<GaragemItemResponse>.Fail("Motocicleta não encontrada na sua garagem.")
            : ApiResponse<GaragemItemResponse>.Ok(DomainHelpers.MapearGaragem(g));
    }

    public async Task<ApiResponse<GaragemItemResponse>> AdicionarMotoAsync(Guid usuarioId, AddGaragemMotoRequest request, CancellationToken cancellationToken = default)
    {
        var modelo = await _context.ModelosMoto
            .AsNoTracking()
            .FirstOrDefaultAsync(m => m.Id == request.ModeloMotoId, cancellationToken);
        if (modelo == null)
            return ApiResponse<GaragemItemResponse>.Fail("Modelo de motocicleta selecionado não encontrado.");

        var erroAno = ValidarAnoFabricacao(request.AnoFabricacao, modelo);
        if (erroAno != null) return ApiResponse<GaragemItemResponse>.Fail(erroAno);

        if (!SegurancaValidacao.FotoUrlValida(request.FotoMotoUrl))
            return ApiResponse<GaragemItemResponse>.Fail("A foto da motocicleta informada é inválida. Utilize PNG, JPG, WEBP ou uma URL HTTP(S) válida.");

        var item = new GaragemVirtual
        {
            UsuarioId = usuarioId,
            ModeloMotoId = request.ModeloMotoId,
            AnoFabricacao = request.AnoFabricacao,
            Apelido = DomainHelpers.NullIfWhiteSpace(request.Apelido),
            FotoMotoUrl = DomainHelpers.NullIfWhiteSpace(request.FotoMotoUrl)
        };

        await _context.GaragemVirtual.AddAsync(item, cancellationToken);
        await _context.SaveChangesAsync(cancellationToken);

        return ApiResponse<GaragemItemResponse>.Ok(DomainHelpers.MapearGaragem(item, modelo), "Motocicleta adicionada à sua Garagem Virtual.");
    }

    public async Task<ApiResponse<GaragemItemResponse>> AtualizarMotoAsync(Guid usuarioId, Guid garagemId, UpdateGaragemMotoRequest request, CancellationToken cancellationToken = default)
    {
        var item = await _context.GaragemVirtual
            .Include(g => g.ModeloMoto)
            .FirstOrDefaultAsync(g => g.Id == garagemId && g.UsuarioId == usuarioId, cancellationToken);

        if (item == null)
            return ApiResponse<GaragemItemResponse>.Fail("Motocicleta não encontrada na sua garagem.");

        var erroAno = ValidarAnoFabricacao(request.AnoFabricacao, item.ModeloMoto);
        if (erroAno != null) return ApiResponse<GaragemItemResponse>.Fail(erroAno);

        if (!SegurancaValidacao.FotoUrlValida(request.FotoMotoUrl))
            return ApiResponse<GaragemItemResponse>.Fail("A foto da motocicleta informada é inválida. Utilize PNG, JPG, WEBP ou uma URL HTTP(S) válida.");

        item.AnoFabricacao = request.AnoFabricacao;
        item.Apelido = DomainHelpers.NullIfWhiteSpace(request.Apelido);
        item.FotoMotoUrl = DomainHelpers.NullIfWhiteSpace(request.FotoMotoUrl);

        await _context.SaveChangesAsync(cancellationToken);
        return ApiResponse<GaragemItemResponse>.Ok(DomainHelpers.MapearGaragem(item), "Motocicleta atualizada com sucesso.");
    }

    public async Task<ApiResponse<bool>> RemoverMotoAsync(Guid usuarioId, Guid garagemId, CancellationToken cancellationToken = default)
    {
        var item = await _context.GaragemVirtual
            .FirstOrDefaultAsync(g => g.Id == garagemId && g.UsuarioId == usuarioId, cancellationToken);

        if (item == null)
            return ApiResponse<bool>.Fail("Motocicleta não encontrada na sua garagem.");

        _context.GaragemVirtual.Remove(item);
        await _context.SaveChangesAsync(cancellationToken);
        return ApiResponse<bool>.Ok(true, "Motocicleta removida da Garagem Virtual.");
    }
}
