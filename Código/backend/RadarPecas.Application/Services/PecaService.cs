using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Common;
using RadarPecas.Application.DTOs.Garagem;
using RadarPecas.Application.DTOs.Pecas;
using RadarPecas.Application.Interfaces;
using RadarPecas.Domain.Entities;

namespace RadarPecas.Application.Services;

public class PecaService : IPecaService
{
    private const string MensagemFotoInvalida =
        "URL ou formato de imagem inválido. Utilize PNG, JPG, WEBP ou uma URL HTTP(S) válida.";

    private readonly IApplicationDbContext _context;
    private readonly ICompatibilidadeService _compatibilidadeService;

    public PecaService(IApplicationDbContext context, ICompatibilidadeService compatibilidadeService)
    {
        _context = context;
        _compatibilidadeService = compatibilidadeService;
    }

    public async Task<ApiResponse<PagedResult<PecaResponse>>> ListarPecasAsync(
        string? termo = null,
        string? categoria = null,
        int? modeloMotoId = null,
        int page = 1,
        int pageSize = 10,
        CancellationToken cancellationToken = default)
    {
        (page, pageSize) = DomainHelpers.NormalizarPaginacao(page, pageSize, 10);
        var query = _context.Pecas.AsNoTracking().AsQueryable();

        if (!string.IsNullOrWhiteSpace(termo))
            query = _context.FiltrarPorTexto(query, termo, p => p.Nome, p => p.Descricao, p => p.Sku, p => p.CodigoEan);

        if (!string.IsNullOrWhiteSpace(categoria))
        {
            var catLower = categoria.Trim().ToLower();
            query = query.Where(p => p.Categoria.ToLower() == catLower);
        }

        if (modeloMotoId.HasValue)
            query = query.Where(p => p.Compatibilidades.Any(c => c.ModeloMotoId == modeloMotoId.Value));

        var totalCount = await query.CountAsync(cancellationToken);
        if (totalCount == 0)
            return ApiResponse<PagedResult<PecaResponse>>.Ok(new PagedResult<PecaResponse>([], 0, page, pageSize));

        var pecas = await query
            .OrderBy(p => p.Nome)
            .ThenBy(p => p.Id)
            .Skip((page - 1) * pageSize)
            .Take(pageSize)
            .ToListAsync(cancellationToken);

        var items = pecas.Select(DomainHelpers.MapearPeca).ToList();

        return ApiResponse<PagedResult<PecaResponse>>.Ok(new PagedResult<PecaResponse>(items, totalCount, page, pageSize));
    }

    public async Task<ApiResponse<PecaDetalheResponse>> ObterPorIdAsync(int id, CancellationToken cancellationToken = default)
    {
        var peca = await _context.Pecas
            .AsNoTracking()
            .Include(p => p.Compatibilidades)
                .ThenInclude(c => c.ModeloMoto)
            .FirstOrDefaultAsync(p => p.Id == id, cancellationToken);

        if (peca == null) return ApiResponse<PecaDetalheResponse>.Fail("Peça não encontrada.");

        return ApiResponse<PecaDetalheResponse>.Ok(new PecaDetalheResponse
        {
            Id = peca.Id,
            Sku = peca.Sku,
            CodigoEan = peca.CodigoEan,
            Nome = peca.Nome,
            Descricao = peca.Descricao,
            Categoria = peca.Categoria,
            FotoPecaUrl = peca.FotoPecaUrl,
            Especificacoes = peca.Especificacoes,
            Compatibilidades = peca.Compatibilidades
                .Where(c => c.ModeloMoto != null)
                .Select(c => DomainHelpers.MapearModeloMoto(c.ModeloMoto!))
                .ToList()
        });
    }

    public async Task<ApiResponse<PecaResponse>> CriarPecaAsync(CreatePecaRequest request, CancellationToken cancellationToken = default)
    {
        if (string.IsNullOrWhiteSpace(request.Nome) || string.IsNullOrWhiteSpace(request.Categoria))
            return ApiResponse<PecaResponse>.Fail("Nome e categoria da peça são obrigatórios.");

        var sku = DomainHelpers.NullIfWhiteSpace(request.Sku);
        if (sku != null && await _context.Pecas.AsNoTracking().AnyAsync(p => p.Sku == sku, cancellationToken))
            return ApiResponse<PecaResponse>.Fail("Já existe uma peça cadastrada com este SKU.");

        var ean = DomainHelpers.NullIfWhiteSpace(request.CodigoEan);
        if (ean != null && await _context.Pecas.AsNoTracking().AnyAsync(p => p.CodigoEan == ean, cancellationToken))
            return ApiResponse<PecaResponse>.Fail("Já existe uma peça cadastrada com este Código EAN.");

        if (!SegurancaValidacao.FotoUrlValida(request.FotoPecaUrl))
            return ApiResponse<PecaResponse>.Fail(MensagemFotoInvalida);

        var modeloIds = request.ModelosMotoIds?.Distinct().ToList() ?? [];
        if (modeloIds.Count > 0)
        {
            var existentes = await _context.ModelosMoto
                .AsNoTracking()
                .CountAsync(m => modeloIds.Contains(m.Id), cancellationToken);
            if (existentes != modeloIds.Count)
                return ApiResponse<PecaResponse>.Fail("Um ou mais modelos de motocicleta informados não foram encontrados.");
        }

        var peca = new Peca
        {
            Nome = request.Nome.Trim(),
            Descricao = DomainHelpers.NullIfWhiteSpace(request.Descricao),
            Categoria = request.Categoria.Trim(),
            Sku = sku,
            CodigoEan = ean,
            FotoPecaUrl = DomainHelpers.NullIfWhiteSpace(request.FotoPecaUrl),
            Especificacoes = DomainHelpers.NormalizarEspecificacoesJson(request.Especificacoes)
        };

        await _context.ExecuteInTransactionAsync(async ct =>
        {
            await _context.Pecas.AddAsync(peca, ct);
            await _context.SaveChangesAsync(ct);

            if (modeloIds.Count > 0)
            {
                var comps = modeloIds.Select(mId => new CompatibilidadePecaMoto { PecaId = peca.Id, ModeloMotoId = mId });
                await _context.CompatibilidadesPecaMoto.AddRangeAsync(comps, ct);
                await _context.SaveChangesAsync(ct);
            }
        }, cancellationToken);

        return ApiResponse<PecaResponse>.Ok(DomainHelpers.MapearPeca(peca), "Peça cadastrada com sucesso no catálogo.");
    }

    public async Task<ApiResponse<PecaResponse>> AtualizarPecaAsync(int id, UpdatePecaRequest request, CancellationToken cancellationToken = default)
    {
        var peca = await _context.Pecas.FirstOrDefaultAsync(p => p.Id == id, cancellationToken);
        if (peca == null) return ApiResponse<PecaResponse>.Fail("Peça não encontrada.");
        if (string.IsNullOrWhiteSpace(request.Nome) || string.IsNullOrWhiteSpace(request.Categoria))
            return ApiResponse<PecaResponse>.Fail("Nome e categoria são obrigatórios.");

        var sku = DomainHelpers.NullIfWhiteSpace(request.Sku);
        if (sku != null && sku != peca.Sku && await _context.Pecas.AsNoTracking().AnyAsync(p => p.Sku == sku && p.Id != id, cancellationToken))
            return ApiResponse<PecaResponse>.Fail("Já existe uma outra peça cadastrada com este SKU.");

        var ean = DomainHelpers.NullIfWhiteSpace(request.CodigoEan);
        if (ean != null && ean != peca.CodigoEan && await _context.Pecas.AsNoTracking().AnyAsync(p => p.CodigoEan == ean && p.Id != id, cancellationToken))
            return ApiResponse<PecaResponse>.Fail("Já existe uma outra peça cadastrada com este Código EAN.");

        if (!SegurancaValidacao.FotoUrlValida(request.FotoPecaUrl))
            return ApiResponse<PecaResponse>.Fail(MensagemFotoInvalida);

        peca.Nome = request.Nome.Trim();
        peca.Descricao = DomainHelpers.NullIfWhiteSpace(request.Descricao);
        peca.Categoria = request.Categoria.Trim();
        peca.Sku = sku;
        peca.CodigoEan = ean;
        peca.FotoPecaUrl = DomainHelpers.NullIfWhiteSpace(request.FotoPecaUrl);
        peca.Especificacoes = DomainHelpers.NormalizarEspecificacoesJson(request.Especificacoes);

        await _context.SaveChangesAsync(cancellationToken);
        return ApiResponse<PecaResponse>.Ok(DomainHelpers.MapearPeca(peca), "Peça atualizada com sucesso.");
    }

    public async Task<ApiResponse<PecaResponse>> AtualizarFotoPecaAsync(int id, UpdatePecaFotoRequest request, CancellationToken cancellationToken = default)
    {
        var peca = await _context.Pecas.FirstOrDefaultAsync(p => p.Id == id, cancellationToken);
        if (peca == null) return ApiResponse<PecaResponse>.Fail("Peça não encontrada.");
        if (!SegurancaValidacao.FotoUrlValida(request.FotoPecaUrl))
            return ApiResponse<PecaResponse>.Fail(MensagemFotoInvalida);

        peca.FotoPecaUrl = DomainHelpers.NullIfWhiteSpace(request.FotoPecaUrl);
        await _context.SaveChangesAsync(cancellationToken);
        return ApiResponse<PecaResponse>.Ok(DomainHelpers.MapearPeca(peca), "Foto da peça atualizada com sucesso.");
    }

    public async Task<ApiResponse<bool>> DeletarPecaAsync(int id, CancellationToken cancellationToken = default)
    {
        var peca = await _context.Pecas.FirstOrDefaultAsync(p => p.Id == id, cancellationToken);
        if (peca == null) return ApiResponse<bool>.Fail("Peça não encontrada.");
        if (await _context.EstoqueLojas.AsNoTracking().AnyAsync(e => e.PecaId == id, cancellationToken))
            return ApiResponse<bool>.Fail("Não é possível excluir esta peça pois existem ofertas/estoques vinculados a ela.");

        _context.Pecas.Remove(peca);
        await _context.SaveChangesAsync(cancellationToken);
        return ApiResponse<bool>.Ok(true, "Peça removida com sucesso do catálogo.");
    }

    public async Task<ApiResponse<List<string>>> ListarCategoriasAsync(int? modeloMotoId = null, int? anoFabricacao = null, CancellationToken cancellationToken = default)
    {
        IQueryable<Peca> query = _context.Pecas.AsNoTracking();

        if (modeloMotoId.HasValue)
        {
            var idsCompativeis = await _compatibilidadeService.ObterIdsPecasCompativeisAsync(modeloMotoId.Value, anoFabricacao, cancellationToken);
            if (idsCompativeis.Count == 0) return ApiResponse<List<string>>.Ok([]);

            query = query.Where(p =>
                idsCompativeis.Contains(p.Id) &&
                p.Estoques.Any(e => e.QuantidadeEstoque > 0 && e.Loja != null && e.Loja.Ativa));
        }

        var categorias = await query
            .Select(p => p.Categoria)
            .Distinct()
            .OrderBy(c => c)
            .ToListAsync(cancellationToken);

        return ApiResponse<List<string>>.Ok(categorias);
    }

    public async Task<ApiResponse<bool>> AdicionarCompatibilidadeAsync(int pecaId, int modeloMotoId, CancellationToken cancellationToken = default)
    {
        if (!await _context.Pecas.AsNoTracking().AnyAsync(p => p.Id == pecaId, cancellationToken))
            return ApiResponse<bool>.Fail("Peça não encontrada.");
        if (!await _context.ModelosMoto.AsNoTracking().AnyAsync(m => m.Id == modeloMotoId, cancellationToken))
            return ApiResponse<bool>.Fail("Modelo de moto não encontrado.");
        if (await _context.CompatibilidadesPecaMoto.AsNoTracking().AnyAsync(c => c.PecaId == pecaId && c.ModeloMotoId == modeloMotoId, cancellationToken))
            return ApiResponse<bool>.Fail("Esta compatibilidade já está cadastrada.");

        await _context.CompatibilidadesPecaMoto.AddAsync(new CompatibilidadePecaMoto { PecaId = pecaId, ModeloMotoId = modeloMotoId }, cancellationToken);
        await _context.SaveChangesAsync(cancellationToken);
        return ApiResponse<bool>.Ok(true, "Compatibilidade adicionada com sucesso.");
    }

    public async Task<ApiResponse<bool>> RemoverCompatibilidadeAsync(int pecaId, int modeloMotoId, CancellationToken cancellationToken = default)
    {
        var comp = await _context.CompatibilidadesPecaMoto
            .FirstOrDefaultAsync(c => c.PecaId == pecaId && c.ModeloMotoId == modeloMotoId, cancellationToken);

        if (comp == null) return ApiResponse<bool>.Fail("Compatibilidade não encontrada.");

        _context.CompatibilidadesPecaMoto.Remove(comp);
        await _context.SaveChangesAsync(cancellationToken);
        return ApiResponse<bool>.Ok(true, "Compatibilidade removida com sucesso.");
    }
}
