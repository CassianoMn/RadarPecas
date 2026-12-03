using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Common;
using RadarPecas.Application.DTOs.Estoque;
using RadarPecas.Application.DTOs.Garagem;
using RadarPecas.Application.DTOs.Lojas;
using RadarPecas.Application.DTOs.Pecas;
using RadarPecas.Application.Interfaces;
using RadarPecas.Domain.Entities;

namespace RadarPecas.Application.Services;

public class EstoqueService : IEstoqueService
{
    private readonly IApplicationDbContext _context;
    private readonly IGeolocationService _geolocationService;

    public EstoqueService(IApplicationDbContext context, IGeolocationService geolocationService)
    {
        _context = context;
        _geolocationService = geolocationService;
    }

    public async Task<ApiResponse<PagedResult<EstoqueItemResponse>>> ListarEstoqueLojaAsync(
        Guid lojaId,
        string? busca = null,
        bool? apenasPromocao = null,
        int page = 1,
        int pageSize = 10,
        Guid? solicitanteUsuarioId = null,
        CancellationToken cancellationToken = default)
    {
        (page, pageSize) = DomainHelpers.NormalizarPaginacao(page, pageSize, 10);

        var lojaVisivel = await _context.Lojas
            .AsNoTracking()
            .AnyAsync(
                l => l.Id == lojaId && (l.Ativa || (solicitanteUsuarioId.HasValue && l.UsuarioId == solicitanteUsuarioId.Value)),
                cancellationToken);

        if (!lojaVisivel)
            return ApiResponse<PagedResult<EstoqueItemResponse>>.Fail("Loja não encontrada.");

        var query = _context.EstoqueLojas.AsNoTracking().Where(e => e.LojaId == lojaId);

        if (!string.IsNullOrWhiteSpace(busca))
        {
            query = _context.FiltrarPorTexto(
                query,
                busca,
                e => e.Peca!.Nome,
                e => e.Peca!.Categoria,
                e => e.Peca!.Sku,
                e => e.Peca!.CodigoEan);
        }

        var hoje = DateOnly.FromDateTime(DateTime.UtcNow);
        if (apenasPromocao == true)
        {
            query = query.Where(e => e.EmPromocao &&
                e.PrecoPromocional.HasValue &&
                (!e.DataInicioPromocao.HasValue || e.DataInicioPromocao.Value <= hoje) &&
                (!e.DataFimPromocao.HasValue || e.DataFimPromocao.Value >= hoje));
        }

        var totalCount = await query.CountAsync(cancellationToken);
        if (totalCount == 0)
            return ApiResponse<PagedResult<EstoqueItemResponse>>.Ok(new PagedResult<EstoqueItemResponse>([], 0, page, pageSize));

        var estoques = await query
            .OrderBy(e => e.Peca != null ? e.Peca.Nome : "")
            .ThenBy(e => e.Id)
            .Skip((page - 1) * pageSize)
            .Take(pageSize)
            .Select(e => new
            {
                e.Id,
                e.LojaId,
                NomeLoja = e.Loja != null ? e.Loja.NomeFantasia : string.Empty,
                e.PecaId,
                NomePeca = e.Peca != null ? e.Peca.Nome : string.Empty,
                CategoriaPeca = e.Peca != null ? e.Peca.Categoria : string.Empty,
                FotoPecaUrl = e.Peca != null ? e.Peca.FotoPecaUrl : null,
                Sku = e.Peca != null ? e.Peca.Sku : null,
                CodigoEan = e.Peca != null ? e.Peca.CodigoEan : null,
                e.QuantidadeEstoque,
                e.AlertaEstoqueMinimo,
                e.PrecoVenda,
                e.EmPromocao,
                e.PrecoPromocional,
                e.DataInicioPromocao,
                e.DataFimPromocao,
                e.DataAtualizacao,
                Visualizacoes = e.Estatisticas.Sum(s => (int?)s.Visualizacoes) ?? 0,
                Cliques = e.Estatisticas.Sum(s => (int?)s.Cliques) ?? 0
            })
            .ToListAsync(cancellationToken);

        var pecaIds = estoques.Select(e => e.PecaId).Distinct().ToList();
        var compatsPorPeca = (await _context.CompatibilidadesPecaMoto
                .AsNoTracking()
                .Where(c => pecaIds.Contains(c.PecaId) && c.ModeloMoto != null)
                .Select(c => new { c.PecaId, Descricao = c.ModeloMoto!.Marca + " " + c.ModeloMoto.Modelo })
                .Distinct()
                .ToListAsync(cancellationToken))
            .GroupBy(x => x.PecaId)
            .ToDictionary(g => g.Key, g => g.Select(x => x.Descricao).ToList());

        var items = estoques.Select(e =>
        {
            var promoAtiva = DomainHelpers.PromocaoEstaAtiva(e.EmPromocao, e.PrecoPromocional, e.DataInicioPromocao, e.DataFimPromocao, hoje);
            var compats = compatsPorPeca.GetValueOrDefault(e.PecaId);
            return new EstoqueItemResponse
            {
                Id = e.Id,
                LojaId = e.LojaId,
                NomeLoja = e.NomeLoja,
                PecaId = e.PecaId,
                NomePeca = e.NomePeca,
                CategoriaPeca = e.CategoriaPeca,
                FotoPecaUrl = e.FotoPecaUrl,
                Sku = e.Sku,
                CodigoEan = e.CodigoEan,
                QuantidadeEstoque = e.QuantidadeEstoque,
                AlertaEstoqueMinimo = e.AlertaEstoqueMinimo,
                PrecoVenda = e.PrecoVenda,
                EmPromocao = e.EmPromocao,
                PrecoPromocional = e.PrecoPromocional,
                PrecoEfetivo = promoAtiva ? e.PrecoPromocional!.Value : e.PrecoVenda,
                DataInicioPromocao = e.DataInicioPromocao,
                DataFimPromocao = e.DataFimPromocao,
                PromocaoAtiva = promoAtiva,
                Visualizacoes = e.Visualizacoes,
                Cliques = e.Cliques,
                DescricaoCompatibilidade = compats is { Count: > 0 } ? string.Join(", ", compats) : "Universal",
                DataAtualizacao = e.DataAtualizacao
            };
        }).ToList();

        return ApiResponse<PagedResult<EstoqueItemResponse>>.Ok(new PagedResult<EstoqueItemResponse>(items, totalCount, page, pageSize));
    }

    public Task<ApiResponse<EstoqueItemResponse>> ObterPorIdAsync(Guid id, CancellationToken cancellationToken = default) =>
        ObterPorIdAsync(id, solicitanteUsuarioId: null, cancellationToken);

    public async Task<ApiResponse<EstoqueItemResponse>> ObterPorIdAsync(
        Guid id,
        Guid? solicitanteUsuarioId,
        CancellationToken cancellationToken = default)
    {
        // Projeção SQL sem explosão cartesiana (sem Include de coleções Estatisticas x Compatibilidades)
        var row = await _context.EstoqueLojas
            .AsNoTracking()
            .Where(x => x.Id == id)
            .Select(x => new
            {
                x.Id,
                x.LojaId,
                LojaAtiva = x.Loja != null && x.Loja.Ativa,
                LojaUsuarioId = x.Loja != null ? x.Loja.UsuarioId : Guid.Empty,
                NomeLoja = x.Loja != null ? x.Loja.NomeFantasia : string.Empty,
                x.PecaId,
                NomePeca = x.Peca != null ? x.Peca.Nome : string.Empty,
                CategoriaPeca = x.Peca != null ? x.Peca.Categoria : string.Empty,
                FotoPecaUrl = x.Peca != null ? x.Peca.FotoPecaUrl : null,
                Sku = x.Peca != null ? x.Peca.Sku : null,
                CodigoEan = x.Peca != null ? x.Peca.CodigoEan : null,
                x.QuantidadeEstoque,
                x.AlertaEstoqueMinimo,
                x.PrecoVenda,
                x.EmPromocao,
                x.PrecoPromocional,
                x.DataInicioPromocao,
                x.DataFimPromocao,
                x.DataAtualizacao,
                Visualizacoes = x.Estatisticas.Sum(s => (int?)s.Visualizacoes) ?? 0,
                Cliques = x.Estatisticas.Sum(s => (int?)s.Cliques) ?? 0
            })
            .FirstOrDefaultAsync(cancellationToken);

        if (row == null || (!row.LojaAtiva && (!solicitanteUsuarioId.HasValue || row.LojaUsuarioId != solicitanteUsuarioId.Value)))
            return ApiResponse<EstoqueItemResponse>.Fail("Oferta/Estoque não encontrado.");

        var comps = await _context.CompatibilidadesPecaMoto
            .AsNoTracking()
            .Where(c => c.PecaId == row.PecaId && c.ModeloMoto != null)
            .Select(c => c.ModeloMoto!.Marca + " " + c.ModeloMoto.Modelo)
            .Distinct()
            .ToListAsync(cancellationToken);

        var hoje = DateOnly.FromDateTime(DateTime.UtcNow);
        var promoAtiva = DomainHelpers.PromocaoEstaAtiva(row.EmPromocao, row.PrecoPromocional, row.DataInicioPromocao, row.DataFimPromocao, hoje);

        return ApiResponse<EstoqueItemResponse>.Ok(new EstoqueItemResponse
        {
            Id = row.Id,
            LojaId = row.LojaId,
            NomeLoja = row.NomeLoja,
            PecaId = row.PecaId,
            NomePeca = row.NomePeca,
            CategoriaPeca = row.CategoriaPeca,
            FotoPecaUrl = row.FotoPecaUrl,
            Sku = row.Sku,
            CodigoEan = row.CodigoEan,
            QuantidadeEstoque = row.QuantidadeEstoque,
            AlertaEstoqueMinimo = row.AlertaEstoqueMinimo,
            PrecoVenda = row.PrecoVenda,
            EmPromocao = row.EmPromocao,
            PrecoPromocional = row.PrecoPromocional,
            PrecoEfetivo = promoAtiva ? row.PrecoPromocional!.Value : row.PrecoVenda,
            DataInicioPromocao = row.DataInicioPromocao,
            DataFimPromocao = row.DataFimPromocao,
            PromocaoAtiva = promoAtiva,
            Visualizacoes = row.Visualizacoes,
            Cliques = row.Cliques,
            DescricaoCompatibilidade = comps.Count > 0 ? string.Join(", ", comps) : "Universal",
            DataAtualizacao = row.DataAtualizacao
        });
    }

    public async Task<ApiResponse<OfertaDetalheResponse>> ObterDetalhesOfertaAsync(
        Guid estoqueId,
        decimal? userLat = null,
        decimal? userLon = null,
        CancellationToken cancellationToken = default)
    {
        // Projeção SQL eliminando explosão cartesiana 3-way (Compatibilidades x Avaliacoes x Estatisticas)
        var row = await _context.EstoqueLojas
            .AsNoTracking()
            .Where(x => x.Id == estoqueId && x.Peca != null && x.Loja != null && x.Loja.Ativa)
            .Select(x => new
            {
                x.Id,
                x.QuantidadeEstoque,
                x.PrecoVenda,
                x.EmPromocao,
                x.PrecoPromocional,
                x.DataInicioPromocao,
                x.DataFimPromocao,
                Peca = x.Peca!,
                Loja = x.Loja!,
                TotalAvaliacoes = x.Loja!.Avaliacoes.Count(),
                MediaAvaliacao = x.Loja.Avaliacoes.Average(a => (double?)a.Nota) ?? 5.0,
                Visualizacoes = x.Estatisticas.Sum(s => (int?)s.Visualizacoes) ?? 0,
                Cliques = x.Estatisticas.Sum(s => (int?)s.Cliques) ?? 0
            })
            .FirstOrDefaultAsync(cancellationToken);

        if (row == null)
            return ApiResponse<OfertaDetalheResponse>.Fail("Oferta não encontrada.");

        var compatibilidades = await _context.CompatibilidadesPecaMoto
            .AsNoTracking()
            .Where(c => c.PecaId == row.Peca.Id && c.ModeloMoto != null)
            .Select(c => new ModeloMotoResponse
            {
                Id = c.ModeloMoto!.Id,
                Marca = c.ModeloMoto.Marca,
                Modelo = c.ModeloMoto.Modelo,
                AnoInicio = c.ModeloMoto.AnoInicio,
                AnoFim = c.ModeloMoto.AnoFim
            })
            .ToListAsync(cancellationToken);

        decimal? distancia = null;
        if (userLat.HasValue && userLon.HasValue && userLat.Value is >= -90m and <= 90m && userLon.Value is >= -180m and <= 180m)
            distancia = _geolocationService.CalcularDistanciaKm(userLat.Value, userLon.Value, row.Loja.Latitude, row.Loja.Longitude);

        var hoje = DateOnly.FromDateTime(DateTime.UtcNow);
        var promoAtiva = DomainHelpers.PromocaoEstaAtiva(row.EmPromocao, row.PrecoPromocional, row.DataInicioPromocao, row.DataFimPromocao, hoje);

        return ApiResponse<OfertaDetalheResponse>.Ok(new OfertaDetalheResponse
        {
            EstoqueId = row.Id,
            Peca = DomainHelpers.MapearPeca(row.Peca),
            Loja = DomainHelpers.MapearLoja(row.Loja, row.MediaAvaliacao, row.TotalAvaliacoes, distancia),
            Compatibilidades = compatibilidades,
            QuantidadeEstoque = row.QuantidadeEstoque,
            PrecoVenda = row.PrecoVenda,
            EmPromocao = row.EmPromocao,
            PrecoPromocional = row.PrecoPromocional,
            PrecoEfetivo = promoAtiva ? row.PrecoPromocional!.Value : row.PrecoVenda,
            PromocaoAtiva = promoAtiva,
            DataInicioPromocao = row.DataInicioPromocao,
            DataFimPromocao = row.DataFimPromocao,
            DistanciaKm = distancia,
            Visualizacoes = row.Visualizacoes,
            Cliques = row.Cliques
        });
    }

    public async Task<ApiResponse<EstoqueItemResponse>> AdicionarEstoqueAsync(CreateEstoqueRequest request, Guid usuarioId, CancellationToken cancellationToken = default)
    {
        var lojaOwner = await _context.Lojas
            .AsNoTracking()
            .Where(l => l.Id == request.LojaId)
            .Select(l => (Guid?)l.UsuarioId)
            .FirstOrDefaultAsync(cancellationToken);

        if (!lojaOwner.HasValue)
            return ApiResponse<EstoqueItemResponse>.Fail("Loja não encontrada.");
        if (lojaOwner.Value != usuarioId)
            return ApiResponse<EstoqueItemResponse>.Fail("Acesso negado: esta loja pertence a outro lojista.");
        if (!await _context.Pecas.AsNoTracking().AnyAsync(p => p.Id == request.PecaId, cancellationToken))
            return ApiResponse<EstoqueItemResponse>.Fail("Peça não encontrada.");
        if (await _context.EstoqueLojas.AsNoTracking().AnyAsync(e => e.LojaId == request.LojaId && e.PecaId == request.PecaId, cancellationToken))
            return ApiResponse<EstoqueItemResponse>.Fail("Esta peça já está cadastrada no estoque desta loja. Atualize a quantidade existente.");
        if (request.PrecoVenda <= 0)
            return ApiResponse<EstoqueItemResponse>.Fail("O preço de venda deve ser maior que zero.");
        if (request.QuantidadeEstoque < 0)
            return ApiResponse<EstoqueItemResponse>.Fail("A quantidade em estoque não pode ser negativa.");
        if (request.AlertaEstoqueMinimo < 0)
            return ApiResponse<EstoqueItemResponse>.Fail("O alerta de estoque mínimo não pode ser negativo.");

        var erroPromo = DomainHelpers.ValidarPromocao(
            request.EmPromocao, request.PrecoPromocional, request.PrecoVenda,
            request.DataInicioPromocao, request.DataFimPromocao);
        if (erroPromo != null)
            return ApiResponse<EstoqueItemResponse>.Fail(erroPromo);

        var estoque = new EstoqueLoja
        {
            LojaId = request.LojaId,
            PecaId = request.PecaId,
            QuantidadeEstoque = request.QuantidadeEstoque,
            AlertaEstoqueMinimo = request.AlertaEstoqueMinimo,
            PrecoVenda = request.PrecoVenda,
            EmPromocao = request.EmPromocao,
            PrecoPromocional = request.EmPromocao ? request.PrecoPromocional : null,
            DataInicioPromocao = request.EmPromocao ? request.DataInicioPromocao : null,
            DataFimPromocao = request.EmPromocao ? request.DataFimPromocao : null,
            DataAtualizacao = DateTime.UtcNow
        };

        await _context.EstoqueLojas.AddAsync(estoque, cancellationToken);
        await _context.SaveChangesAsync(cancellationToken);

        return await ObterPorIdAsync(estoque.Id, usuarioId, cancellationToken);
    }

    public async Task<ApiResponse<EstoqueItemResponse>> AtualizarEstoqueAsync(Guid id, UpdateEstoqueRequest request, Guid usuarioId, CancellationToken cancellationToken = default)
    {
        var (estoque, erro) = await CarregarEstoqueComPosseAsync(id, usuarioId, cancellationToken);
        if (erro != null) return ApiResponse<EstoqueItemResponse>.Fail(erro);

        if (request.QuantidadeEstoque < 0)
            return ApiResponse<EstoqueItemResponse>.Fail("A quantidade em estoque não pode ser negativa.");
        if (request.AlertaEstoqueMinimo < 0)
            return ApiResponse<EstoqueItemResponse>.Fail("O alerta de estoque mínimo não pode ser negativo.");
        if (request.PrecoVenda <= 0)
            return ApiResponse<EstoqueItemResponse>.Fail("O preço de venda deve ser maior que zero.");
        if (estoque!.EmPromocao && estoque.PrecoPromocional.HasValue && request.PrecoVenda <= estoque.PrecoPromocional.Value)
            return ApiResponse<EstoqueItemResponse>.Fail("O preço de venda deve ser maior que o preço promocional ativo.");

        estoque.QuantidadeEstoque = request.QuantidadeEstoque;
        estoque.AlertaEstoqueMinimo = request.AlertaEstoqueMinimo;
        estoque.PrecoVenda = request.PrecoVenda;
        estoque.DataAtualizacao = DateTime.UtcNow;

        await _context.SaveChangesAsync(cancellationToken);
        return await ObterPorIdAsync(estoque.Id, usuarioId, cancellationToken);
    }

    public async Task<ApiResponse<EstoqueItemResponse>> AtualizarPromocaoAsync(Guid id, AtualizarPromocaoRequest request, Guid usuarioId, CancellationToken cancellationToken = default)
    {
        var (estoque, erro) = await CarregarEstoqueComPosseAsync(id, usuarioId, cancellationToken);
        if (erro != null) return ApiResponse<EstoqueItemResponse>.Fail(erro);

        var erroPromo = DomainHelpers.ValidarPromocao(
            request.EmPromocao, request.PrecoPromocional, estoque!.PrecoVenda,
            request.DataInicioPromocao, request.DataFimPromocao,
            msgPrecoInvalido: "Informe um preço promocional válido.",
            msgPrecoMaior: "O preço promocional deve ser menor que o preço de venda atual.");
        if (erroPromo != null)
            return ApiResponse<EstoqueItemResponse>.Fail(erroPromo);

        estoque.EmPromocao = request.EmPromocao;
        estoque.PrecoPromocional = request.EmPromocao ? request.PrecoPromocional : null;
        estoque.DataInicioPromocao = request.EmPromocao ? request.DataInicioPromocao : null;
        estoque.DataFimPromocao = request.EmPromocao ? request.DataFimPromocao : null;
        estoque.DataAtualizacao = DateTime.UtcNow;

        await _context.SaveChangesAsync(cancellationToken);
        return await ObterPorIdAsync(estoque.Id, usuarioId, cancellationToken);
    }

    public async Task<ApiResponse<bool>> RemoverEstoqueAsync(Guid id, Guid usuarioId, CancellationToken cancellationToken = default)
    {
        var (estoque, erro) = await CarregarEstoqueComPosseAsync(id, usuarioId, cancellationToken);
        if (erro != null) return ApiResponse<bool>.Fail(erro);

        _context.EstoqueLojas.Remove(estoque!);
        await _context.SaveChangesAsync(cancellationToken);
        return ApiResponse<bool>.Ok(true, "Item removido do estoque com sucesso.");
    }

    private async Task<(EstoqueLoja? Estoque, string? Erro)> CarregarEstoqueComPosseAsync(
        Guid id,
        Guid usuarioId,
        CancellationToken cancellationToken)
    {
        var estoque = await _context.EstoqueLojas
            .Include(e => e.Loja)
            .FirstOrDefaultAsync(e => e.Id == id, cancellationToken);

        if (estoque == null)
            return (null, "Item de estoque não encontrado.");

        var donoId = estoque.Loja?.UsuarioId ?? await _context.Lojas
            .AsNoTracking()
            .Where(l => l.Id == estoque.LojaId)
            .Select(l => (Guid?)l.UsuarioId)
            .FirstOrDefaultAsync(cancellationToken);

        if (donoId != usuarioId)
            return (null, "Acesso negado: este item pertence a outra loja.");

        return (estoque, null);
    }
}
