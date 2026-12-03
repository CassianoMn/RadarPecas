using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Busca;
using RadarPecas.Application.DTOs.Common;
using RadarPecas.Application.Interfaces;

namespace RadarPecas.Application.Services;

public class BuscaRecomendacaoService : IBuscaRecomendacaoService
{
    private readonly IApplicationDbContext _context;
    private readonly IGeolocationService _geolocationService;
    private readonly ICompatibilidadeService _compatibilidadeService;

    public BuscaRecomendacaoService(
        IApplicationDbContext context,
        IGeolocationService geoService,
        ICompatibilidadeService compService)
    {
        _context = context;
        _geolocationService = geoService;
        _compatibilidadeService = compService;
    }

    public Task<ApiResponse<BuscaResultadoResponse>> BuscarOfertasAsync(
        BuscaFiltrosRequest filtros,
        CancellationToken cancellationToken = default) =>
        BuscarOfertasInternoAsync(filtros, solicitanteUsuarioId: null, exigirDonoGaragem: false, cancellationToken);

    public Task<ApiResponse<BuscaResultadoResponse>> BuscarOfertasAsync(
        BuscaFiltrosRequest filtros,
        Guid? solicitanteUsuarioId,
        CancellationToken cancellationToken = default) =>
        BuscarOfertasInternoAsync(filtros, solicitanteUsuarioId, exigirDonoGaragem: true, cancellationToken);

    private async Task<ApiResponse<BuscaResultadoResponse>> BuscarOfertasInternoAsync(
        BuscaFiltrosRequest filtros,
        Guid? solicitanteUsuarioId,
        bool exigirDonoGaragem,
        CancellationToken cancellationToken)
    {
        (filtros.Page, filtros.PageSize) = DomainHelpers.NormalizarPaginacao(filtros.Page, filtros.PageSize, 10);

        var modeloMotoId = filtros.ModeloMotoId;
        var anoFabricacao = filtros.AnoFabricacao;
        string? motoDescricao = null;

        if (filtros.GaragemVirtualId.HasValue && (!exigirDonoGaragem || solicitanteUsuarioId.HasValue))
        {
            var garagemQuery = _context.GaragemVirtual
                .AsNoTracking()
                .Include(g => g.ModeloMoto)
                .Where(g => g.Id == filtros.GaragemVirtualId.Value);

            if (exigirDonoGaragem)
                garagemQuery = garagemQuery.Where(g => g.UsuarioId == solicitanteUsuarioId!.Value);

            var motoGaragem = await garagemQuery.FirstOrDefaultAsync(cancellationToken);
            if (motoGaragem != null)
            {
                modeloMotoId = motoGaragem.ModeloMotoId;
                anoFabricacao = motoGaragem.AnoFabricacao;
                motoDescricao = motoGaragem.ModeloMoto != null
                    ? $"{motoGaragem.ModeloMoto.Marca} {motoGaragem.ModeloMoto.Modelo} ({motoGaragem.AnoFabricacao})"
                    : $"Ano {motoGaragem.AnoFabricacao}";
            }
        }
        else if (modeloMotoId.HasValue)
        {
            var modelo = await _context.ModelosMoto
                .AsNoTracking()
                .FirstOrDefaultAsync(m => m.Id == modeloMotoId.Value, cancellationToken);

            if (modelo != null)
            {
                motoDescricao = anoFabricacao.HasValue
                    ? $"{modelo.Marca} {modelo.Modelo} ({anoFabricacao.Value})"
                    : $"{modelo.Marca} {modelo.Modelo}";
            }
        }

        var query = _context.EstoqueLojas
            .AsNoTracking()
            .Where(e => e.Loja != null && e.Loja.Ativa && e.Peca != null);

        if (filtros.ApenasEmEstoque)
            query = query.Where(e => e.QuantidadeEstoque > 0);

        if (!string.IsNullOrWhiteSpace(filtros.Termo))
        {
            query = _context.FiltrarPorTexto(
                query,
                filtros.Termo,
                e => e.Peca!.Nome,
                e => e.Peca!.Descricao,
                e => e.Peca!.Sku,
                e => e.Peca!.CodigoEan,
                e => e.Peca!.Categoria,
                e => e.Loja!.NomeFantasia);
        }

        if (!string.IsNullOrWhiteSpace(filtros.Categoria))
        {
            var catLower = filtros.Categoria.Trim().ToLower();
            query = query.Where(e => e.Peca!.Categoria.ToLower() == catLower);
        }

        var hoje = DateOnly.FromDateTime(DateTime.UtcNow);
        if (filtros.ApenasPromocoes)
        {
            query = query.Where(e => e.EmPromocao &&
                e.PrecoPromocional.HasValue &&
                (!e.DataInicioPromocao.HasValue || e.DataInicioPromocao.Value <= hoje) &&
                (!e.DataFimPromocao.HasValue || e.DataFimPromocao.Value >= hoje));
        }

        if (filtros.PrecoMaximo.HasValue)
        {
            var max = filtros.PrecoMaximo.Value;
            query = query.Where(e =>
                ((e.EmPromocao && e.PrecoPromocional.HasValue &&
                  (!e.DataInicioPromocao.HasValue || e.DataInicioPromocao.Value <= hoje) &&
                  (!e.DataFimPromocao.HasValue || e.DataFimPromocao.Value >= hoje))
                    ? e.PrecoPromocional!.Value
                    : e.PrecoVenda) <= max);
        }

        if (!string.IsNullOrWhiteSpace(filtros.Marca))
        {
            var marcas = filtros.Marca
                .Split(',', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries)
                .Take(20)
                .ToArray();
            if (marcas.Length > 0)
            {
                query = _context.FiltrarPorTermosQualquer(
                    query,
                    marcas,
                    e => e.Peca!.Nome,
                    e => e.Peca!.Descricao,
                    e => e.Peca!.Sku);
            }
        }

        var ordenacao = (filtros.Ordenacao ?? "recomendados").ToLowerInvariant();
        var filtroCompatibilidadeAtivo = modeloMotoId.HasValue;
        if (filtroCompatibilidadeAtivo)
        {
            var idsCompativeis = await _compatibilidadeService.ObterIdsPecasCompativeisAsync(modeloMotoId!.Value, anoFabricacao, cancellationToken);
            if (idsCompativeis.Count == 0)
                return BuildEmptyResponse(filtros, modeloMotoId, motoDescricao, true, ordenacao);

            query = query.Where(e => idsCompativeis.Contains(e.PecaId));
        }

        var hasUserCoords = filtros.UserLatitude.HasValue && filtros.UserLongitude.HasValue
            && filtros.UserLatitude.Value is >= -90m and <= 90m
            && filtros.UserLongitude.Value is >= -180m and <= 180m;

        var temRaio = hasUserCoords && filtros.RaioKm.HasValue && filtros.RaioKm.Value > 0;
        if (temRaio)
        {
            var (minLat, maxLat, minLon, maxLon) = _geolocationService.CalcularBoundingBox(
                filtros.UserLatitude!.Value,
                filtros.UserLongitude!.Value,
                filtros.RaioKm!.Value);

            query = query.Where(e =>
                e.Loja!.Latitude >= minLat && e.Loja.Latitude <= maxLat &&
                e.Loja.Longitude >= minLon && e.Loja.Longitude <= maxLon);
        }

        const double degToRad = Math.PI / 180.0;
        var uLatRad = hasUserCoords ? (double)filtros.UserLatitude!.Value * degToRad : 0.0;
        var uLonRad = hasUserCoords ? (double)filtros.UserLongitude!.Value * degToRad : 0.0;
        var cosULat = hasUserCoords ? Math.Cos(uLatRad) : 1.0;

        // Consulta leve de agregação (evita subqueries correlacionadas de Avaliacoes na contagem/min/max)
        var baseStats = query.Select(e => new
        {
            PrecoEfetivo = (e.EmPromocao &&
                e.PrecoPromocional.HasValue &&
                (!e.DataInicioPromocao.HasValue || e.DataInicioPromocao.Value <= hoje) &&
                (!e.DataFimPromocao.HasValue || e.DataFimPromocao.Value >= hoje))
                ? e.PrecoPromocional!.Value
                : e.PrecoVenda,
            DistanciaDouble = hasUserCoords
                ? 2.0 * 6371.0 * Math.Asin(Math.Min(1.0, Math.Sqrt(
                    Math.Pow(Math.Sin(((double)e.Loja!.Latitude * degToRad - uLatRad) / 2.0), 2.0) +
                    cosULat * Math.Cos((double)e.Loja.Latitude * degToRad) *
                    Math.Pow(Math.Sin(((double)e.Loja.Longitude * degToRad - uLonRad) / 2.0), 2.0))))
                : (double?)null
        });

        if (temRaio)
        {
            var raioMax = (double)filtros.RaioKm!.Value;
            baseStats = baseStats.Where(x => x.DistanciaDouble <= raioMax);
        }

        var stats = await baseStats
            .GroupBy(_ => 1)
            .Select(g => new
            {
                Total = g.Count(),
                MenorPreco = g.Min(x => x.PrecoEfetivo),
                MaiorPreco = g.Max(x => x.PrecoEfetivo),
                MaiorDistancia = g.Max(x => x.DistanciaDouble)
            })
            .FirstOrDefaultAsync(cancellationToken);

        if (stats == null || stats.Total == 0)
            return BuildEmptyResponse(filtros, modeloMotoId, motoDescricao, filtroCompatibilidadeAtivo, ordenacao);

        var projetada = query.Select(e => new
        {
            EstoqueId = e.Id,
            PecaId = e.Peca!.Id,
            NomePeca = e.Peca.Nome,
            Categoria = e.Peca.Categoria,
            FotoPecaUrl = e.Peca.FotoPecaUrl,
            Sku = e.Peca.Sku,
            CodigoEan = e.Peca.CodigoEan,
            Especificacoes = e.Peca.Especificacoes,
            LojaId = e.Loja!.Id,
            NomeLoja = e.Loja.NomeFantasia,
            EnderecoCompleto = e.Loja.EnderecoCompleto,
            TelefoneContato = e.Loja.TelefoneContato,
            Latitude = e.Loja.Latitude,
            Longitude = e.Loja.Longitude,
            TotalAvaliacoes = e.Loja.Avaliacoes.Count(),
            MediaAvaliacao = e.Loja.Avaliacoes.Average(a => (double?)a.Nota) ?? 5.0,
            e.PrecoVenda,
            e.EmPromocao,
            e.PrecoPromocional,
            PromocaoAtiva = e.EmPromocao &&
                e.PrecoPromocional.HasValue &&
                (!e.DataInicioPromocao.HasValue || e.DataInicioPromocao.Value <= hoje) &&
                (!e.DataFimPromocao.HasValue || e.DataFimPromocao.Value >= hoje),
            PrecoEfetivo = (e.EmPromocao &&
                e.PrecoPromocional.HasValue &&
                (!e.DataInicioPromocao.HasValue || e.DataInicioPromocao.Value <= hoje) &&
                (!e.DataFimPromocao.HasValue || e.DataFimPromocao.Value >= hoje))
                ? e.PrecoPromocional!.Value
                : e.PrecoVenda,
            e.QuantidadeEstoque,
            DistanciaDouble = hasUserCoords
                ? 2.0 * 6371.0 * Math.Asin(Math.Min(1.0, Math.Sqrt(
                    Math.Pow(Math.Sin(((double)e.Loja.Latitude * degToRad - uLatRad) / 2.0), 2.0) +
                    cosULat * Math.Cos((double)e.Loja.Latitude * degToRad) *
                    Math.Pow(Math.Sin(((double)e.Loja.Longitude * degToRad - uLonRad) / 2.0), 2.0))))
                : (double?)null
        });

        if (temRaio)
        {
            var raioMax = (double)filtros.RaioKm!.Value;
            projetada = projetada.Where(x => x.DistanciaDouble <= raioMax);
        }

        var menorPreco = stats.MenorPreco;
        var maiorPreco = stats.MaiorPreco;
        var maiorDistanciaDec = stats.MaiorDistancia.HasValue
            ? Math.Round((decimal)stats.MaiorDistancia.Value, 2)
            : (decimal?)null;

        var precoDiff = maiorPreco > menorPreco ? (maiorPreco - menorPreco) : 0m;
        var maxDistVal = maiorDistanciaDec.HasValue && maiorDistanciaDec.Value > 0m
            ? (double)maiorDistanciaDec.Value
            : 0.0;
        var usarDistNoScore = hasUserCoords && maxDistVal > 0.0;

        var ordenada = ordenacao switch
        {
            "menor_preco" => projetada.OrderBy(x => x.PrecoEfetivo).ThenBy(x => x.DistanciaDouble ?? double.MaxValue).ThenBy(x => x.EstoqueId),
            "maior_preco" => projetada.OrderByDescending(x => x.PrecoEfetivo).ThenBy(x => x.DistanciaDouble ?? double.MaxValue).ThenBy(x => x.EstoqueId),
            "menor_distancia" => projetada.OrderBy(x => x.DistanciaDouble ?? double.MaxValue).ThenBy(x => x.PrecoEfetivo).ThenBy(x => x.EstoqueId),
            "melhor_avaliacao" => projetada.OrderByDescending(x => x.MediaAvaliacao).ThenBy(x => x.PrecoEfetivo).ThenBy(x => x.EstoqueId),
            _ => projetada.OrderByDescending(x =>
                0.35 * (precoDiff > 0m ? 1.0 - (double)(x.PrecoEfetivo - menorPreco) / (double)precoDiff : 1.0) +
                0.30 * (usarDistNoScore && x.DistanciaDouble.HasValue ? Math.Max(0.0, 1.0 - x.DistanciaDouble.Value / maxDistVal) : 0.5) +
                0.20 * (Math.Min(5.0, Math.Max(0.0, x.MediaAvaliacao)) / 5.0) +
                0.15 * (x.PromocaoAtiva ? 1.0 : 0.0))
                .ThenBy(x => x.EstoqueId)
        };

        var pagina = await ordenada
            .Skip((filtros.Page - 1) * filtros.PageSize)
            .Take(filtros.PageSize)
            .ToListAsync(cancellationToken);

        var paginados = pagina.Select(x =>
        {
            var distanciaKm = x.DistanciaDouble.HasValue
                ? Math.Round((decimal)x.DistanciaDouble.Value, 2)
                : (decimal?)null;
            var mediaArredondada = Math.Round(x.MediaAvaliacao, 1);

            return new OfertaBuscaItemResponse
            {
                EstoqueId = x.EstoqueId,
                PecaId = x.PecaId,
                NomePeca = x.NomePeca,
                Categoria = x.Categoria,
                FotoPecaUrl = x.FotoPecaUrl,
                Sku = x.Sku,
                CodigoEan = x.CodigoEan,
                Especificacoes = x.Especificacoes,
                LojaId = x.LojaId,
                NomeLoja = x.NomeLoja,
                EnderecoCompleto = x.EnderecoCompleto,
                TelefoneContato = x.TelefoneContato,
                Latitude = x.Latitude,
                Longitude = x.Longitude,
                MediaAvaliacaoLoja = mediaArredondada,
                TotalAvaliacoesLoja = x.TotalAvaliacoes,
                PrecoVenda = x.PrecoVenda,
                EmPromocao = x.EmPromocao,
                PrecoPromocional = x.PrecoPromocional,
                PrecoEfetivo = x.PrecoEfetivo,
                PromocaoAtiva = x.PromocaoAtiva,
                QuantidadeEstoque = x.QuantidadeEstoque,
                DistanciaKm = distanciaKm,
                Compativel = true,
                ScoreRecomendacao = CalcularScoreRecomendacao(
                    x.PrecoEfetivo,
                    menorPreco,
                    maiorPreco,
                    distanciaKm,
                    maiorDistanciaDec,
                    mediaArredondada,
                    x.PromocaoAtiva)
            };
        }).ToList();

        return ApiResponse<BuscaResultadoResponse>.Ok(new BuscaResultadoResponse
        {
            Ofertas = new PagedResult<OfertaBuscaItemResponse>(paginados, stats.Total, filtros.Page, filtros.PageSize),
            MotoFiltroModeloId = modeloMotoId,
            MotoFiltroDescricao = motoDescricao,
            FiltroCompatibilidadeAtivo = filtroCompatibilidadeAtivo,
            RaioKmAplicado = filtros.RaioKm,
            OrdenacaoAplicada = ordenacao
        });
    }

    private static ApiResponse<BuscaResultadoResponse> BuildEmptyResponse(
        BuscaFiltrosRequest filtros,
        int? modeloMotoId,
        string? motoDescricao,
        bool filtroCompatibilidadeAtivo,
        string ordenacao) =>
        ApiResponse<BuscaResultadoResponse>.Ok(new BuscaResultadoResponse
        {
            Ofertas = new PagedResult<OfertaBuscaItemResponse>([], 0, filtros.Page, filtros.PageSize),
            MotoFiltroModeloId = modeloMotoId,
            MotoFiltroDescricao = motoDescricao,
            FiltroCompatibilidadeAtivo = filtroCompatibilidadeAtivo,
            RaioKmAplicado = filtros.RaioKm,
            OrdenacaoAplicada = ordenacao
        });

    public double CalcularScoreRecomendacao(
        decimal preco,
        decimal menorPreco,
        decimal maiorPreco,
        decimal? distanciaKm,
        decimal? maiorDistancia,
        double mediaAvaliacaoLoja,
        bool promocaoAtiva)
    {
        var scorePreco = maiorPreco > menorPreco
            ? Math.Clamp(1.0 - (double)((preco - menorPreco) / (maiorPreco - menorPreco)), 0.0, 1.0)
            : 1.0;

        var scoreDistancia = distanciaKm.HasValue && maiorDistancia.HasValue && maiorDistancia.Value > 0m
            ? Math.Clamp(1.0 - (double)(distanciaKm.Value / maiorDistancia.Value), 0.0, 1.0)
            : 0.5;

        var scoreAvaliacao = Math.Clamp(mediaAvaliacaoLoja / 5.0, 0.0, 1.0);
        var bonusPromocao = promocaoAtiva ? 1.0 : 0.0;

        var scoreFinal = (0.35 * scorePreco) + (0.30 * scoreDistancia) + (0.20 * scoreAvaliacao) + (0.15 * bonusPromocao);
        return Math.Round(Math.Clamp(scoreFinal, 0.0, 1.0), 3);
    }
}
