using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Common;
using RadarPecas.Application.DTOs.Estoque;
using RadarPecas.Application.DTOs.Lojas;
using RadarPecas.Application.Interfaces;
using RadarPecas.Domain.Entities;

namespace RadarPecas.Application.Services;

public class LojaService : ILojaService
{
    private const int GaleriaLimiteMaximo = 12;
    private const int GaleriaTamanhoTotalMaximo = 15_000_000;

    private readonly IApplicationDbContext _context;
    private readonly IGeolocationService _geolocationService;
    private readonly INominatimGeocodingService _geocodingService;

    public LojaService(
        IApplicationDbContext context,
        IGeolocationService geolocationService,
        INominatimGeocodingService geocodingService)
    {
        _context = context;
        _geolocationService = geolocationService;
        _geocodingService = geocodingService;
    }

    public async Task<ApiResponse<List<LojaResponse>>> ListarLojasAsync(
        decimal? userLat = null,
        decimal? userLon = null,
        decimal? raioKm = null,
        CancellationToken cancellationToken = default)
    {
        var ordenacao = (userLat.HasValue && userLon.HasValue) ? "proximas" : "nome";
        var rows = await ConstruirConsultaLojas(userLat, userLon, raioKm, ordenacao).ToListAsync(cancellationToken);
        return ApiResponse<List<LojaResponse>>.Ok(rows.Select(MapearRow).ToList());
    }

    public async Task<ApiResponse<PagedResult<LojaResponse>>> ListarLojasPaginadoAsync(
        decimal? userLat = null,
        decimal? userLon = null,
        decimal? raioKm = null,
        string? ordenacao = "proximas",
        int page = 1,
        int pageSize = 12,
        CancellationToken cancellationToken = default)
    {
        (page, pageSize) = DomainHelpers.NormalizarPaginacao(page, pageSize, 12);

        var query = ConstruirConsultaLojas(userLat, userLon, raioKm, ordenacao);
        var totalCount = await query.CountAsync(cancellationToken);
        if (totalCount == 0)
            return ApiResponse<PagedResult<LojaResponse>>.Ok(new PagedResult<LojaResponse>([], 0, page, pageSize));

        var rows = await query
            .Skip((page - 1) * pageSize)
            .Take(pageSize)
            .ToListAsync(cancellationToken);

        return ApiResponse<PagedResult<LojaResponse>>.Ok(
            new PagedResult<LojaResponse>(rows.Select(MapearRow).ToList(), totalCount, page, pageSize));
    }

    private sealed class LojaProjetadaRow
    {
        public Loja Loja { get; init; } = null!;
        public int TotalAvaliacoes { get; init; }
        public double MediaAvaliacao { get; init; }
        public double? DistanciaDouble { get; init; }
    }

    private IQueryable<LojaProjetadaRow> ConstruirConsultaLojas(
        decimal? userLat,
        decimal? userLon,
        decimal? raioKm,
        string? ordenacao)
    {
        var query = _context.Lojas.AsNoTracking().Where(l => l.Ativa);

        var hasUserCoords = userLat.HasValue && userLon.HasValue
            && userLat.Value is >= -90m and <= 90m
            && userLon.Value is >= -180m and <= 180m;

        var temRaio = hasUserCoords && raioKm.HasValue && raioKm.Value > 0;
        if (temRaio)
        {
            var (minLat, maxLat, minLon, maxLon) = _geolocationService.CalcularBoundingBox(
                userLat!.Value, userLon!.Value, raioKm!.Value);
            query = query.Where(l =>
                l.Latitude >= minLat && l.Latitude <= maxLat &&
                l.Longitude >= minLon && l.Longitude <= maxLon);
        }

        const double degToRad = Math.PI / 180.0;
        var uLatRad = hasUserCoords ? (double)userLat!.Value * degToRad : 0.0;
        var uLonRad = hasUserCoords ? (double)userLon!.Value * degToRad : 0.0;
        var cosULat = hasUserCoords ? Math.Cos(uLatRad) : 1.0;

        var projetada = query.Select(l => new LojaProjetadaRow
        {
            Loja = l,
            TotalAvaliacoes = l.Avaliacoes.Count(),
            MediaAvaliacao = l.Avaliacoes.Average(a => (double?)a.Nota) ?? 5.0,
            DistanciaDouble = hasUserCoords
                ? 2.0 * 6371.0 * Math.Asin(Math.Min(1.0, Math.Sqrt(
                    Math.Pow(Math.Sin(((double)l.Latitude * degToRad - uLatRad) / 2.0), 2.0) +
                    cosULat * Math.Cos((double)l.Latitude * degToRad) *
                    Math.Pow(Math.Sin(((double)l.Longitude * degToRad - uLonRad) / 2.0), 2.0))))
                : (double?)null
        });

        if (temRaio)
        {
            var raioMax = (double)raioKm!.Value;
            projetada = projetada.Where(x => x.DistanciaDouble <= raioMax);
        }

        var ord = (ordenacao ?? "proximas").ToLowerInvariant();
        return ord switch
        {
            "melhor_avaliacao" or "avaliacao" => projetada
                .OrderByDescending(x => x.MediaAvaliacao)
                .ThenBy(x => x.DistanciaDouble ?? double.MaxValue)
                .ThenBy(x => x.Loja.NomeFantasia)
                .ThenBy(x => x.Loja.Id),
            "nome" => projetada.OrderBy(x => x.Loja.NomeFantasia).ThenBy(x => x.Loja.Id),
            _ => hasUserCoords
                ? projetada.OrderBy(x => x.DistanciaDouble ?? double.MaxValue).ThenBy(x => x.Loja.NomeFantasia).ThenBy(x => x.Loja.Id)
                : projetada.OrderBy(x => x.Loja.NomeFantasia).ThenBy(x => x.Loja.Id)
        };
    }

    private static LojaResponse MapearRow(LojaProjetadaRow row) => DomainHelpers.MapearLoja(
        row.Loja,
        row.MediaAvaliacao,
        row.TotalAvaliacoes,
        row.DistanciaDouble.HasValue ? Math.Round((decimal)row.DistanciaDouble.Value, 2) : null);

    public Task<ApiResponse<LojaResponse>> ObterLojaPorIdAsync(
        Guid id,
        decimal? userLat = null,
        decimal? userLon = null,
        CancellationToken cancellationToken = default) =>
        ObterLojaResponsePorIdAsync(id, userLat, userLon, incluirInativas: false, cancellationToken);

    private async Task<ApiResponse<LojaResponse>> ObterLojaResponsePorIdAsync(
        Guid id,
        decimal? userLat,
        decimal? userLon,
        bool incluirInativas,
        CancellationToken cancellationToken)
    {
        var row = await _context.Lojas
            .AsNoTracking()
            .Where(x => x.Id == id && (incluirInativas || x.Ativa))
            .Select(x => new
            {
                Loja = x,
                TotalAvaliacoes = x.Avaliacoes.Count(),
                MediaAvaliacao = x.Avaliacoes.Average(a => (double?)a.Nota) ?? 5.0
            })
            .FirstOrDefaultAsync(cancellationToken);

        if (row == null) return ApiResponse<LojaResponse>.Fail("Loja não encontrada.");

        decimal? distancia = null;
        if (userLat.HasValue && userLon.HasValue && userLat.Value is >= -90m and <= 90m && userLon.Value is >= -180m and <= 180m)
            distancia = _geolocationService.CalcularDistanciaKm(userLat.Value, userLon.Value, row.Loja.Latitude, row.Loja.Longitude);

        return ApiResponse<LojaResponse>.Ok(DomainHelpers.MapearLoja(row.Loja, row.MediaAvaliacao, row.TotalAvaliacoes, distancia));
    }

    public async Task<ApiResponse<LojaResponse>> ObterLojaPorUsuarioIdAsync(Guid usuarioId, CancellationToken cancellationToken = default)
    {
        var row = await _context.Lojas
            .AsNoTracking()
            .Where(x => x.UsuarioId == usuarioId)
            .OrderByDescending(x => x.Ativa)
            .ThenBy(x => x.Id)
            .Select(x => new
            {
                Loja = x,
                TotalAvaliacoes = x.Avaliacoes.Count(),
                MediaAvaliacao = x.Avaliacoes.Average(a => (double?)a.Nota) ?? 5.0
            })
            .FirstOrDefaultAsync(cancellationToken);

        return row == null
            ? ApiResponse<LojaResponse>.Fail("Nenhuma loja vinculada a este usuário.")
            : ApiResponse<LojaResponse>.Ok(DomainHelpers.MapearLoja(row.Loja, row.MediaAvaliacao, row.TotalAvaliacoes));
    }

    public async Task<ApiResponse<LojaResponse>> CriarLojaAsync(Guid usuarioId, CreateLojaRequest request, CancellationToken cancellationToken = default)
    {
        var erroComum = ValidarCamposComunsLoja(
            request.NomeFantasia, request.EnderecoCompleto, request.EmailContato,
            request.FotoPerfilUrl, request.GaleriaFotosUrls, out var galeriaNormalizada);
        if (erroComum != null) return ApiResponse<LojaResponse>.Fail(erroComum);

        var cnpjNormalizado = DomainHelpers.NullIfWhiteSpace(request.Cnpj);
        if (cnpjNormalizado != null)
        {
            if (!SegurancaValidacao.CnpjValido(cnpjNormalizado))
                return ApiResponse<LojaResponse>.Fail("CNPJ inválido. Verifique os dígitos informados.");
            if (await DomainHelpers.CnpjJaCadastradoAsync(_context, cnpjNormalizado, null, cancellationToken))
                return ApiResponse<LojaResponse>.Fail("Já existe uma loja cadastrada com este CNPJ.");
        }

        var lat = request.Latitude ?? 0m;
        var lon = request.Longitude ?? 0m;
        if (!SegurancaValidacao.CoordenadasValidas(lat, lon))
        {
            var coords = await _geocodingService.GeocodeAddressAsync(request.EnderecoCompleto, cancellationToken);
            if (!coords.HasValue || !SegurancaValidacao.CoordenadasValidas(coords.Value.Latitude, coords.Value.Longitude))
            {
                return ApiResponse<LojaResponse>.Fail(
                    "Não foi possível localizar as coordenadas do endereço informado. Informe rua, número, cidade e UF completos.");
            }
            (lat, lon) = coords.Value;
        }

        var loja = new Loja
        {
            UsuarioId = usuarioId,
            NomeFantasia = request.NomeFantasia.Trim(),
            Cnpj = cnpjNormalizado,
            EnderecoCompleto = request.EnderecoCompleto.Trim(),
            Latitude = lat,
            Longitude = lon,
            TelefoneContato = DomainHelpers.NullIfWhiteSpace(request.TelefoneContato),
            EmailContato = DomainHelpers.NullIfWhiteSpace(request.EmailContato),
            HorariosFuncionamento = DomainHelpers.NormalizarHorariosJson(request.HorariosFuncionamento),
            FotoPerfilUrl = DomainHelpers.NullIfWhiteSpace(request.FotoPerfilUrl),
            GaleriaFotosUrls = galeriaNormalizada,
            Ativa = true
        };

        await _context.Lojas.AddAsync(loja, cancellationToken);
        await _context.SaveChangesAsync(cancellationToken);

        return await ObterLojaResponsePorIdAsync(loja.Id, null, null, incluirInativas: true, cancellationToken);
    }

    public async Task<ApiResponse<LojaResponse>> AtualizarLojaAsync(Guid id, UpdateLojaRequest request, Guid usuarioId, CancellationToken cancellationToken = default)
    {
        var (loja, erroPosse) = await ObterLojaDoUsuarioAsync(id, usuarioId, cancellationToken);
        if (erroPosse != null) return ApiResponse<LojaResponse>.Fail(erroPosse);

        var erroComum = ValidarCamposComunsLoja(
            request.NomeFantasia, request.EnderecoCompleto, request.EmailContato,
            request.FotoPerfilUrl, request.GaleriaFotosUrls, out var galeriaNormalizada);
        if (erroComum != null) return ApiResponse<LojaResponse>.Fail(erroComum);

        var cnpjNormalizado = DomainHelpers.NullIfWhiteSpace(request.Cnpj);
        if (cnpjNormalizado != null && cnpjNormalizado != loja!.Cnpj)
        {
            if (!SegurancaValidacao.CnpjValido(cnpjNormalizado))
                return ApiResponse<LojaResponse>.Fail("CNPJ inválido. Verifique os dígitos informados.");
            if (await DomainHelpers.CnpjJaCadastradoAsync(_context, cnpjNormalizado, id, cancellationToken))
                return ApiResponse<LojaResponse>.Fail("Já existe uma outra loja com este CNPJ.");
        }

        var enderecoNovo = request.EnderecoCompleto.Trim();
        var semCoordsValidasNoRequest = !request.Latitude.HasValue || !request.Longitude.HasValue
            || (request.Latitude.Value == 0m && request.Longitude.Value == 0m);

        if (enderecoNovo != loja!.EnderecoCompleto && semCoordsValidasNoRequest)
        {
            var coords = await _geocodingService.GeocodeAddressAsync(enderecoNovo, cancellationToken);
            if (!coords.HasValue || !SegurancaValidacao.CoordenadasValidas(coords.Value.Latitude, coords.Value.Longitude))
            {
                return ApiResponse<LojaResponse>.Fail(
                    "Não foi possível localizar as coordenadas do novo endereço. Informe rua, número, cidade e UF completos.");
            }
            loja.Latitude = coords.Value.Latitude;
            loja.Longitude = coords.Value.Longitude;
        }
        else if (request.Latitude.HasValue || request.Longitude.HasValue)
        {
            var newLat = request.Latitude ?? loja.Latitude;
            var newLon = request.Longitude ?? loja.Longitude;
            if (!SegurancaValidacao.CoordenadasValidas(newLat, newLon))
                return ApiResponse<LojaResponse>.Fail("Coordenadas geográficas inválidas.");
            loja.Latitude = newLat;
            loja.Longitude = newLon;
        }

        loja.NomeFantasia = request.NomeFantasia.Trim();
        loja.Cnpj = cnpjNormalizado;
        loja.EnderecoCompleto = enderecoNovo;
        loja.TelefoneContato = DomainHelpers.NullIfWhiteSpace(request.TelefoneContato);
        loja.EmailContato = DomainHelpers.NullIfWhiteSpace(request.EmailContato);
        if (!string.IsNullOrWhiteSpace(request.HorariosFuncionamento))
            loja.HorariosFuncionamento = DomainHelpers.NormalizarHorariosJson(request.HorariosFuncionamento, usarPadraoQuandoVazio: false);
        loja.FotoPerfilUrl = DomainHelpers.NullIfWhiteSpace(request.FotoPerfilUrl);
        loja.GaleriaFotosUrls = galeriaNormalizada;
        if (request.Ativa.HasValue) loja.Ativa = request.Ativa.Value;

        await _context.SaveChangesAsync(cancellationToken);
        return await ObterLojaResponsePorIdAsync(loja.Id, null, null, incluirInativas: true, cancellationToken);
    }

    public Task<ApiResponse<LojaResponse>> DesativarLojaAsync(Guid id, Guid usuarioId, CancellationToken cancellationToken = default) =>
        AlterarStatusLojaAsync(id, usuarioId, ativa: false, "Loja desativada com sucesso. Ela não será mais exibida nas buscas públicas.", cancellationToken);

    public Task<ApiResponse<LojaResponse>> ReativarLojaAsync(Guid id, Guid usuarioId, CancellationToken cancellationToken = default) =>
        AlterarStatusLojaAsync(id, usuarioId, ativa: true, "Loja reativada com sucesso.", cancellationToken);

    private async Task<ApiResponse<LojaResponse>> AlterarStatusLojaAsync(
        Guid id,
        Guid usuarioId,
        bool ativa,
        string mensagemSucesso,
        CancellationToken cancellationToken)
    {
        var (loja, erroPosse) = await ObterLojaDoUsuarioAsync(id, usuarioId, cancellationToken);
        if (erroPosse != null) return ApiResponse<LojaResponse>.Fail(erroPosse);

        loja!.Ativa = ativa;
        await _context.SaveChangesAsync(cancellationToken);

        var atualizado = await ObterLojaResponsePorIdAsync(loja.Id, null, null, incluirInativas: true, cancellationToken);
        return atualizado.Success && atualizado.Data != null
            ? ApiResponse<LojaResponse>.Ok(atualizado.Data, mensagemSucesso)
            : atualizado;
    }

    public async Task<ApiResponse<bool>> ExcluirLojaAsync(Guid id, Guid usuarioId, CancellationToken cancellationToken = default)
    {
        var (loja, erroPosse) = await ObterLojaDoUsuarioAsync(id, usuarioId, cancellationToken);
        if (erroPosse != null) return ApiResponse<bool>.Fail(erroPosse);

        await _context.ExecuteInTransactionAsync(async ct =>
        {
            if (!_context.IsRelationalDatabase)
                await DomainHelpers.RemoverDependenciasLojasEmMemoriaAsync(_context, [id], ct);

            _context.Lojas.Remove(loja!);
            await _context.SaveChangesAsync(ct);
        }, cancellationToken);

        return ApiResponse<bool>.Ok(true, "Loja excluída permanentemente com sucesso.");
    }

    public async Task<ApiResponse<DashboardLojistaResponse>> ObterDashboardLojistaAsync(Guid lojaId, Guid usuarioId, CancellationToken cancellationToken = default)
    {
        var lojaInfo = await _context.Lojas
            .AsNoTracking()
            .Where(l => l.Id == lojaId)
            .Select(l => new
            {
                l.Id,
                l.UsuarioId,
                l.NomeFantasia,
                TotalAvaliacoes = l.Avaliacoes.Count(),
                MediaAvaliacao = l.Avaliacoes.Average(a => (double?)a.Nota) ?? 5.0
            })
            .FirstOrDefaultAsync(cancellationToken);

        if (lojaInfo == null) return ApiResponse<DashboardLojistaResponse>.Fail("Loja não encontrada.");
        if (lojaInfo.UsuarioId != usuarioId) return ApiResponse<DashboardLojistaResponse>.Fail("Acesso negado: esta loja pertence a outro lojista.");

        var hoje = DateOnly.FromDateTime(DateTime.UtcNow);
        var limite24h = hoje.AddDays(-1);
        var anoAtual = DateTime.UtcNow.Year;

        // Consulta única de itens da loja com suas métricas agregadas (substitui 3 varreduras separadas em EstoqueLojas)
        var estoqueLojaRows = await _context.EstoqueLojas
            .AsNoTracking()
            .Where(e => e.LojaId == lojaId)
            .Select(e => new
            {
                e.Id,
                e.LojaId,
                e.PecaId,
                NomePeca = e.Peca != null ? e.Peca.Nome : string.Empty,
                CategoriaPeca = e.Peca != null ? e.Peca.Categoria : string.Empty,
                FotoPecaUrl = e.Peca != null ? e.Peca.FotoPecaUrl : null,
                Sku = e.Peca != null ? e.Peca.Sku : null,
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

        var resumoStats = await _context.EstatisticasOferta
            .AsNoTracking()
            .Where(s => s.EstoqueLoja != null && s.EstoqueLoja.LojaId == lojaId)
            .GroupBy(_ => 1)
            .Select(g => new
            {
                TotalViews = g.Sum(s => s.Visualizacoes),
                TotalCliques = g.Sum(s => s.Cliques),
                Buscas24h = g.Where(s => s.DataRegistro >= limite24h).Sum(s => s.Visualizacoes + s.Cliques)
            })
            .FirstOrDefaultAsync(cancellationToken);

        var totalVisualizacoes = resumoStats?.TotalViews ?? 0;
        var totalCliques = resumoStats?.TotalCliques ?? 0;
        var buscas24h = resumoStats?.Buscas24h ?? 0;
        if (buscas24h == 0) buscas24h = totalVisualizacoes + totalCliques;

        var totalOfertasAtivas = 0;
        var criticos = new List<EstoqueItemResponse>();
        var estoquePorPeca = new Dictionary<int, (Guid Id, int QuantidadeEstoque, decimal PrecoEfetivo)>();

        foreach (var e in estoqueLojaRows)
        {
            var promoAtiva = DomainHelpers.PromocaoEstaAtiva(e.EmPromocao, e.PrecoPromocional, e.DataInicioPromocao, e.DataFimPromocao, hoje);
            var precoEfetivo = promoAtiva ? e.PrecoPromocional!.Value : e.PrecoVenda;
            if (promoAtiva) totalOfertasAtivas++;

            estoquePorPeca.TryAdd(e.PecaId, (e.Id, e.QuantidadeEstoque, precoEfetivo));

            if (e.QuantidadeEstoque <= e.AlertaEstoqueMinimo)
            {
                criticos.Add(new EstoqueItemResponse
                {
                    Id = e.Id,
                    LojaId = e.LojaId,
                    NomeLoja = lojaInfo.NomeFantasia,
                    PecaId = e.PecaId,
                    NomePeca = e.NomePeca,
                    CategoriaPeca = e.CategoriaPeca,
                    FotoPecaUrl = e.FotoPecaUrl,
                    Sku = e.Sku,
                    QuantidadeEstoque = e.QuantidadeEstoque,
                    AlertaEstoqueMinimo = e.AlertaEstoqueMinimo,
                    PrecoVenda = e.PrecoVenda,
                    EmPromocao = e.EmPromocao,
                    PrecoPromocional = e.PrecoPromocional,
                    PrecoEfetivo = precoEfetivo,
                    PromocaoAtiva = promoAtiva,
                    Visualizacoes = e.Visualizacoes,
                    Cliques = e.Cliques,
                    DataAtualizacao = e.DataAtualizacao
                });
            }
        }
        criticos.Sort((a, b) => a.QuantidadeEstoque.CompareTo(b.QuantidadeEstoque));

        var maisAcessadas = estoqueLojaRows
            .OrderByDescending(e => e.Cliques + e.Visualizacoes)
            .ThenBy(e => e.NomePeca)
            .Take(5)
            .Select(e =>
            {
                var promoAtiva = DomainHelpers.PromocaoEstaAtiva(e.EmPromocao, e.PrecoPromocional, e.DataInicioPromocao, e.DataFimPromocao, hoje);
                return new OfertaMaisAcessadaItem
                {
                    EstoqueId = e.Id,
                    NomePeca = e.NomePeca,
                    Preco = promoAtiva ? e.PrecoPromocional!.Value : e.PrecoVenda,
                    Visualizacoes = e.Visualizacoes,
                    Cliques = e.Cliques
                };
            })
            .ToList();

        var topPecas = await _context.Pecas
            .AsNoTracking()
            .Select(p => new
            {
                p.Id,
                p.Nome,
                p.Categoria,
                p.FotoPecaUrl,
                ViewsGlobais = p.Estoques.Where(e => e.Loja != null && e.Loja.Ativa).SelectMany(e => e.Estatisticas).Sum(s => (int?)s.Visualizacoes) ?? 0,
                CliquesGlobais = p.Estoques.Where(e => e.Loja != null && e.Loja.Ativa).SelectMany(e => e.Estatisticas).Sum(s => (int?)s.Cliques) ?? 0
            })
            .OrderByDescending(x => x.ViewsGlobais + x.CliquesGlobais)
            .ThenBy(x => x.Nome)
            .Take(12)
            .ToListAsync(cancellationToken);

        var topPecaIds = topPecas.Select(p => p.Id).ToList();
        var compsPorPeca = topPecaIds.Count == 0
            ? new Dictionary<int, List<string>>()
            : (await _context.CompatibilidadesPecaMoto
                .AsNoTracking()
                .Where(c => topPecaIds.Contains(c.PecaId) && c.ModeloMoto != null)
                .Select(c => new { c.PecaId, c.ModeloMoto!.Marca, c.ModeloMoto.Modelo, c.ModeloMoto.AnoInicio, c.ModeloMoto.AnoFim })
                .ToListAsync(cancellationToken))
                .GroupBy(x => x.PecaId)
                .ToDictionary(g => g.Key, g => g.Select(x =>
                {
                    var nome = $"{x.Marca} {x.Modelo}";
                    if (!x.AnoInicio.HasValue && !x.AnoFim.HasValue) return nome;
                    var inicio = x.AnoInicio?.ToString() ?? "...";
                    var fim = (x.AnoFim ?? anoAtual).ToString();
                    return $"{nome} ({inicio}-{fim})";
                }).Distinct().ToList());

        var maisProcuradosRegiao = topPecas.Select(p =>
        {
            compsPorPeca.TryGetValue(p.Id, out var comps);
            var temEstoque = estoquePorPeca.TryGetValue(p.Id, out var estLoja);
            var crescimento = p.ViewsGlobais > 0
                ? Math.Min(100, (int)Math.Round((double)p.CliquesGlobais / p.ViewsGlobais * 100))
                : 0;

            return new ItemMaisProcuradoRegiao
            {
                PecaId = p.Id,
                NomePeca = p.Nome,
                Categoria = p.Categoria,
                FotoPecaUrl = p.FotoPecaUrl,
                CompatibilidadeResumo = comps is { Count: > 0 } ? string.Join(", ", comps) : "Universal",
                TotalBuscas7d = p.ViewsGlobais + p.CliquesGlobais,
                CrescimentoPercentual = crescimento,
                QuantidadeEstoqueLoja = temEstoque ? estLoja.QuantidadeEstoque : 0,
                EstoqueIdLoja = temEstoque ? estLoja.Id : null,
                PrecoVendaLoja = temEstoque ? estLoja.PrecoEfetivo : null
            };
        }).ToList();

        return ApiResponse<DashboardLojistaResponse>.Ok(new DashboardLojistaResponse
        {
            LojaId = lojaInfo.Id,
            NomeLoja = lojaInfo.NomeFantasia,
            TotalProdutosCadastrados = estoqueLojaRows.Count,
            TotalItensEstoqueBaixo = criticos.Count,
            TotalOfertasAtivas = totalOfertasAtivas,
            BuscasRadar24h = buscas24h,
            TotalVisualizacoesOfertas = totalVisualizacoes,
            TotalCliquesOfertas = totalCliques,
            MediaAvaliacaoLoja = Math.Round(lojaInfo.MediaAvaliacao, 1),
            TotalAvaliacoes = lojaInfo.TotalAvaliacoes,
            ItensEstoqueCritico = criticos,
            OfertasMaisAcessadas = maisAcessadas,
            MaisProcuradosRegiao = maisProcuradosRegiao
        });
    }

    private async Task<(Loja? Loja, string? Erro)> ObterLojaDoUsuarioAsync(Guid id, Guid usuarioId, CancellationToken ct)
    {
        var loja = await _context.Lojas.FirstOrDefaultAsync(l => l.Id == id, ct);
        if (loja == null) return (null, "Loja não encontrada.");
        if (loja.UsuarioId != usuarioId) return (null, "Acesso negado: esta loja pertence a outro lojista.");
        return (loja, null);
    }

    private static string? ValidarCamposComunsLoja(
        string? nomeFantasia,
        string? enderecoCompleto,
        string? emailContato,
        string? fotoPerfilUrl,
        string[]? galeriaUrls,
        out string[]? galeriaNormalizada)
    {
        galeriaNormalizada = null;
        if (string.IsNullOrWhiteSpace(nomeFantasia) || string.IsNullOrWhiteSpace(enderecoCompleto))
            return "Nome fantasia e endereço completo são obrigatórios.";
        if (!string.IsNullOrWhiteSpace(emailContato) && !SegurancaValidacao.EmailValido(emailContato))
            return "Informe um e-mail de contato válido.";
        if (!SegurancaValidacao.FotoUrlValida(fotoPerfilUrl))
            return "A foto de perfil informada é inválida. Utilize PNG, JPG, WEBP ou uma URL HTTP(S) válida.";

        return ValidarFotosLoja(galeriaUrls, out galeriaNormalizada);
    }

    private static string? ValidarFotosLoja(string[]? urls, out string[]? normalizadas)
    {
        if (urls == null)
        {
            normalizadas = null;
            return null;
        }

        normalizadas = urls
            .Where(u => !string.IsNullOrWhiteSpace(u))
            .Select(u => u.Trim())
            .ToArray();

        if (normalizadas.Length > GaleriaLimiteMaximo)
        {
            normalizadas = null;
            return $"A galeria da loja não pode exceder {GaleriaLimiteMaximo} fotos.";
        }
        if (normalizadas.Any(u => !SegurancaValidacao.FotoUrlValida(u)))
        {
            normalizadas = null;
            return "Uma ou mais imagens da galeria são inválidas. Utilize PNG, JPG, WEBP ou uma URL HTTP(S) válida.";
        }
        if (normalizadas.Sum(u => u.Length) > GaleriaTamanhoTotalMaximo)
        {
            normalizadas = null;
            return "O tamanho total das imagens da galeria não pode exceder o limite permitido.";
        }

        return null;
    }
}
