using System.Globalization;
using System.Text.Json;
using System.Text.RegularExpressions;
using Microsoft.Extensions.Caching.Memory;
using Microsoft.Extensions.Logging;
using RadarPecas.Application.DTOs.Geocoding;
using RadarPecas.Application.Interfaces;

namespace RadarPecas.Infrastructure.Services;

public partial class NominatimGeocodingService : INominatimGeocodingService
{
    private static readonly TimeSpan SugestoesCacheTtl = TimeSpan.FromMinutes(10);
    private static readonly TimeSpan GeocodeCacheTtl = TimeSpan.FromMinutes(60);

    // Timeout curto por provedor nas sugestões: se o Photon travar, o fallback
    // para o Nominatim ocorre em ~3s em vez de esperar o timeout global do
    // HttpClient (8s), que deixava a barra de busca de cidade sem resposta.
    private static readonly TimeSpan PhotonTimeout = TimeSpan.FromSeconds(3);
    private static readonly TimeSpan NominatimTimeout = TimeSpan.FromSeconds(6);

    private readonly HttpClient _httpClient;
    private readonly ILogger<NominatimGeocodingService> _logger;
    private readonly IMemoryCache _cache;

    public NominatimGeocodingService(
        HttpClient httpClient,
        ILogger<NominatimGeocodingService> logger,
        IMemoryCache? cache = null)
    {
        _httpClient = httpClient;
        _logger = logger;
        _cache = cache ?? new MemoryCache(new MemoryCacheOptions { SizeLimit = 256 });

        if (!_httpClient.DefaultRequestHeaders.Contains("User-Agent"))
            _httpClient.DefaultRequestHeaders.Add("User-Agent", "RadarPecas-Backend/1.0 (contato@radarpecas.ufs.br)");
    }

    [GeneratedRegex(@"(?:^|(?<=[\s,]))(Av|R|Rod|Tv|Al|Est|Dr|Prof)\.(?=\s|,|$)", RegexOptions.IgnoreCase)]
    private static partial Regex AbreviacaoLogradouroRegex();

    [GeneratedRegex(@",?\s*\bs/n\b", RegexOptions.IgnoreCase)]
    private static partial Regex SemNumeroRegex();

    [GeneratedRegex(@"\s+")]
    private static partial Regex MultiplosEspacosRegex();

    [GeneratedRegex(@"\s+,")]
    private static partial Regex EspacoAntesVirgulaRegex();

    [GeneratedRegex(@"\s+-\s+(?![A-Z]{2}\s*,)[^,]+(?=,)")]
    private static partial Regex BairroComHifenRegex();

    private static readonly Dictionary<string, string> Abreviacoes = new(StringComparer.OrdinalIgnoreCase)
    {
        ["Av"] = "Avenida",
        ["R"] = "Rua",
        ["Rod"] = "Rodovia",
        ["Tv"] = "Travessa",
        ["Al"] = "Alameda",
        ["Est"] = "Estrada",
        ["Dr"] = "Doutor",
        ["Prof"] = "Professor"
    };

    private static readonly string[] PrefixosLogradouro =
    [
        "rua", "avenida", "av.", "rodovia", "rod.", "alameda",
        "al.", "travessa", "tv.", "estrada", "est.", "praça", "praca", "via", "viela"
    ];

    private static readonly Dictionary<string, string> EstadosUf = new(StringComparer.OrdinalIgnoreCase)
    {
        ["Acre"] = "AC", ["Alagoas"] = "AL", ["Amapá"] = "AP", ["Amapa"] = "AP",
        ["Amazonas"] = "AM", ["Bahia"] = "BA", ["Ceará"] = "CE", ["Ceara"] = "CE",
        ["Distrito Federal"] = "DF", ["Espírito Santo"] = "ES", ["Espirito Santo"] = "ES",
        ["Goiás"] = "GO", ["Goias"] = "GO", ["Maranhão"] = "MA", ["Maranhao"] = "MA",
        ["Mato Grosso"] = "MT", ["Mato Grosso do Sul"] = "MS", ["Minas Gerais"] = "MG",
        ["Pará"] = "PA", ["Para"] = "PA", ["Paraíba"] = "PB", ["Paraiba"] = "PB",
        ["Paraná"] = "PR", ["Parana"] = "PR", ["Pernambuco"] = "PE", ["Piauí"] = "PI", ["Piaui"] = "PI",
        ["Rio de Janeiro"] = "RJ", ["Rio Grande do Norte"] = "RN", ["Rio Grande do Sul"] = "RS",
        ["Rondônia"] = "RO", ["Rondonia"] = "RO", ["Roraima"] = "RR", ["Santa Catarina"] = "SC",
        ["São Paulo"] = "SP", ["Sao Paulo"] = "SP", ["Sergipe"] = "SE", ["Tocantins"] = "TO"
    };

    public async Task<(decimal Latitude, decimal Longitude)?> GeocodeAddressAsync(string address, CancellationToken cancellationToken = default)
    {
        if (string.IsNullOrWhiteSpace(address)) return null;

        var enderecoNormalizado = NormalizarEnderecoParaGeocodificacao(address);
        if (string.IsNullOrWhiteSpace(enderecoNormalizado)) return null;

        var cacheKey = $"geo:{enderecoNormalizado.ToLowerInvariant()}";
        if (_cache.TryGetValue<(decimal Latitude, decimal Longitude)>(cacheKey, out var cachedCoords))
            return cachedCoords;

        var coords = await ConsultarNominatimAsync(enderecoNormalizado, cancellationToken);
        if (!coords.HasValue)
        {
            var candidatos = new List<string>(2) { enderecoNormalizado };
            var semBairro = RemoverBairroDoEndereco(enderecoNormalizado);
            if (!string.IsNullOrWhiteSpace(semBairro) && !string.Equals(semBairro, enderecoNormalizado, StringComparison.OrdinalIgnoreCase))
                candidatos.Add(semBairro);

            foreach (var candidato in candidatos)
            {
                var sugestoes = await BuscarViaPhotonComTimeoutAsync(candidato, 1, cancellationToken, somenteEnderecosBrasil: true);
                if (sugestoes.Count > 0)
                {
                    coords = (sugestoes[0].Latitude, sugestoes[0].Longitude);
                    break;
                }
            }
        }

        if (coords.HasValue)
            _cache.Set(cacheKey, coords.Value, new MemoryCacheEntryOptions { AbsoluteExpirationRelativeToNow = GeocodeCacheTtl, Size = 1 });

        return coords;
    }

    public static string NormalizarEnderecoParaGeocodificacao(string address)
    {
        if (string.IsNullOrWhiteSpace(address)) return string.Empty;

        var result = SemNumeroRegex().Replace(address.Trim(), string.Empty);
        result = AbreviacaoLogradouroRegex().Replace(result, m => Abreviacoes[m.Groups[1].Value]);
        result = MultiplosEspacosRegex().Replace(result, " ").Trim();
        result = EspacoAntesVirgulaRegex().Replace(result, ",");
        return result.Trim(',', ' ');
    }

    public static string? RemoverBairroDoEndereco(string address)
    {
        if (string.IsNullOrWhiteSpace(address)) return null;

        var semBairro = BairroComHifenRegex().Replace(address, string.Empty, 1);
        semBairro = MultiplosEspacosRegex().Replace(semBairro, " ").Trim();
        return string.Equals(semBairro, address.Trim(), StringComparison.OrdinalIgnoreCase) ? null : semBairro;
    }

    private async Task<(decimal Latitude, decimal Longitude)?> ConsultarNominatimAsync(string address, CancellationToken cancellationToken)
    {
        try
        {
            var url = $"https://nominatim.openstreetmap.org/search?q={Uri.EscapeDataString(address)}&countrycodes=br&format=json&limit=1";
            using var response = await _httpClient.GetAsync(url, cancellationToken);
            if (!response.IsSuccessStatusCode)
            {
                _logger.LogWarning("Geocodificação via Nominatim retornou status {StatusCode}", response.StatusCode);
                return null;
            }

            await using var stream = await response.Content.ReadAsStreamAsync(cancellationToken);
            using var doc = await JsonDocument.ParseAsync(stream, cancellationToken: cancellationToken);

            if (doc.RootElement.ValueKind == JsonValueKind.Array && doc.RootElement.GetArrayLength() > 0)
            {
                var first = doc.RootElement[0];
                if (TryReadCoord(first, out var lat, out var lon))
                    return (lat, lon);
            }
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Falha ao consultar serviço de geocodificação Nominatim");
        }

        return null;
    }

    public async Task<List<LocalizacaoSugestaoResponse>> BuscarSugestoesAsync(string query, int limite = 15, CancellationToken cancellationToken = default)
    {
        if (string.IsNullOrWhiteSpace(query) || query.Trim().Length < 2)
            return [];

        var normalizedQuery = query.Trim();
        limite = Math.Clamp(limite, 1, 15);
        var cacheKey = $"sug:{normalizedQuery.ToLowerInvariant()}:{limite}";

        if (_cache.TryGetValue<List<LocalizacaoSugestaoResponse>>(cacheKey, out var cached) && cached != null)
            return cached;

        var sugestoes = await BuscarViaPhotonComTimeoutAsync(normalizedQuery, limite, cancellationToken);
        if (sugestoes.Count == 0)
            sugestoes = await BuscarViaNominatimComTimeoutAsync(normalizedQuery, limite, cancellationToken);

        if (sugestoes.Count > 0)
            _cache.Set(cacheKey, sugestoes, new MemoryCacheEntryOptions { AbsoluteExpirationRelativeToNow = SugestoesCacheTtl, Size = 1 });

        return sugestoes;
    }

    // Executa a consulta ao Photon com timeout curto próprio: se o provedor
    // demorar (ou o timeout global do HttpClient disparar), retorna lista
    // vazia para o chamador cair no fallback sem esperar a requisição inteira.
    // O cancelamento externo (token do chamador) continua propagando.
    private async Task<List<LocalizacaoSugestaoResponse>> BuscarViaPhotonComTimeoutAsync(
        string query, int limite, CancellationToken cancellationToken, bool somenteEnderecosBrasil = false)
    {
        using var timeoutCts = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
        timeoutCts.CancelAfter(PhotonTimeout);
        try
        {
            return await BuscarViaPhotonAsync(query, limite, timeoutCts.Token, somenteEnderecosBrasil);
        }
        catch (OperationCanceledException) when (!cancellationToken.IsCancellationRequested)
        {
            _logger.LogWarning("Photon não respondeu em {Timeout}s para '{Query}'; usando fallback", PhotonTimeout.TotalSeconds, query);
            return [];
        }
    }

    private async Task<List<LocalizacaoSugestaoResponse>> BuscarViaNominatimComTimeoutAsync(
        string query, int limite, CancellationToken cancellationToken)
    {
        using var timeoutCts = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
        timeoutCts.CancelAfter(NominatimTimeout);
        try
        {
            return await BuscarViaNominatimAsync(query, limite, timeoutCts.Token);
        }
        catch (OperationCanceledException) when (!cancellationToken.IsCancellationRequested)
        {
            _logger.LogWarning("Nominatim não respondeu em {Timeout}s para '{Query}'", NominatimTimeout.TotalSeconds, query);
            return [];
        }
    }

    private async Task<List<LocalizacaoSugestaoResponse>> BuscarViaPhotonAsync(
        string query, int limite, CancellationToken cancellationToken, bool somenteEnderecosBrasil = false)
    {
        var sugestoes = new List<LocalizacaoSugestaoResponse>(Math.Min(limite, 15));
        try
        {
            var filtroEndereco = somenteEnderecosBrasil ? "&countrycode=BR&layer=house&layer=street" : "&countrycode=BR";
            var url = $"https://photon.komoot.io/api/?q={Uri.EscapeDataString(query)}&limit={limite}&lang=default{filtroEndereco}";
            using var response = await _httpClient.GetAsync(url, cancellationToken);
            if (!response.IsSuccessStatusCode) return sugestoes;

            await using var stream = await response.Content.ReadAsStreamAsync(cancellationToken);
            using var doc = await JsonDocument.ParseAsync(stream, cancellationToken: cancellationToken);

            if (!doc.RootElement.TryGetProperty("features", out var features) || features.ValueKind != JsonValueKind.Array)
                return sugestoes;

            foreach (var feature in features.EnumerateArray())
            {
                if (!feature.TryGetProperty("geometry", out var geom) ||
                    !geom.TryGetProperty("coordinates", out var coords) ||
                    coords.ValueKind != JsonValueKind.Array || coords.GetArrayLength() < 2 ||
                    !feature.TryGetProperty("properties", out var props))
                    continue;

                var lon = coords[0].GetDecimal();
                var lat = coords[1].GetDecimal();
                var name = GetStringProp(props, "name");
                var type = GetStringProp(props, "type");
                var rua = ResolverRua(GetStringProp(props, "street"), name);
                var cidade = ResolverCidade(GetStringProp(props, "city"), GetStringProp(props, "district"), name, type, aceitarDistritoNoTipo: true);
                var estado = GetStringProp(props, "state");
                var pais = GetStringProp(props, "country");

                sugestoes.Add(CriarSugestao(rua, name, cidade, estado, pais, type, lat, lon, displayNameFallback: null));
                if (sugestoes.Count >= limite) break;
            }
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "Falha ao consultar Photon");
        }

        return sugestoes;
    }

    private async Task<List<LocalizacaoSugestaoResponse>> BuscarViaNominatimAsync(string query, int limite, CancellationToken cancellationToken)
    {
        var sugestoes = new List<LocalizacaoSugestaoResponse>(Math.Min(limite, 15));
        try
        {
            var url = $"https://nominatim.openstreetmap.org/search?q={Uri.EscapeDataString(query)}&format=json&limit={limite}&countrycodes=br&addressdetails=1";
            using var response = await _httpClient.GetAsync(url, cancellationToken);
            if (!response.IsSuccessStatusCode)
            {
                _logger.LogWarning("Nominatim retornou status {StatusCode} para busca de sugestões: {Query}", response.StatusCode, query);
                return sugestoes;
            }

            await using var stream = await response.Content.ReadAsStreamAsync(cancellationToken);
            using var doc = await JsonDocument.ParseAsync(stream, cancellationToken: cancellationToken);
            if (doc.RootElement.ValueKind != JsonValueKind.Array) return sugestoes;

            foreach (var item in doc.RootElement.EnumerateArray())
            {
                if (!TryReadCoord(item, out var lat, out var lon)) continue;

                var displayName = GetStringProp(item, "display_name") ?? string.Empty;
                var name = GetStringProp(item, "name");
                var type = GetStringProp(item, "type");
                string? rua = null, cidade = null, estado = null, pais = null;

                if (item.TryGetProperty("address", out var addr) && addr.ValueKind == JsonValueKind.Object)
                {
                    rua = ResolverRua(GetStringProp(addr, "road"), name);
                    var cityVal = GetStringProp(addr, "city") ?? GetStringProp(addr, "town") ?? GetStringProp(addr, "municipality");
                    cidade = ResolverCidade(cityVal, GetStringProp(addr, "suburb"), name, type, aceitarDistritoNoTipo: false);
                    estado = GetStringProp(addr, "state");
                    pais = GetStringProp(addr, "country");
                }
                else
                {
                    rua = ResolverRua(null, name);
                }

                sugestoes.Add(CriarSugestao(rua, name, cidade, estado, pais, type, lat, lon, displayName));
                if (sugestoes.Count >= limite) break;
            }
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Erro ao buscar sugestões no Nominatim para '{Query}'", query);
        }

        return sugestoes;
    }

    private static LocalizacaoSugestaoResponse CriarSugestao(
        string? rua, string? name, string? cidade, string? estado, string? pais,
        string? tipo, decimal lat, decimal lon, string? displayNameFallback)
    {
        var titulo = rua ?? name ?? cidade ?? estado
            ?? (displayNameFallback != null ? displayNameFallback.Split(',')[0].Trim() : "Localização");

        var parts = new List<string>(3);
        if (!string.IsNullOrWhiteSpace(cidade) && cidade != titulo) parts.Add(cidade);
        if (!string.IsNullOrWhiteSpace(estado) && estado != titulo) parts.Add(estado);
        if (!string.IsNullOrWhiteSpace(pais) && pais != titulo) parts.Add(pais);

        var subtitulo = parts.Count > 0 ? string.Join(", ", parts) : (displayNameFallback ?? string.Empty);
        var displayName = displayNameFallback ?? (string.IsNullOrWhiteSpace(subtitulo) ? titulo : $"{titulo}, {subtitulo}");

        return new LocalizacaoSugestaoResponse
        {
            DisplayName = displayName,
            Titulo = titulo,
            Subtitulo = string.IsNullOrWhiteSpace(subtitulo) ? null : subtitulo,
            Rua = rua,
            Cidade = cidade,
            Estado = estado,
            Pais = pais,
            NomeFormatadoPadrao = FormatarNomePadrao(rua, cidade, estado, titulo),
            Latitude = lat,
            Longitude = lon,
            Tipo = tipo
        };
    }

    private static string? GetStringProp(JsonElement element, string name)
    {
        if (!element.TryGetProperty(name, out var prop) || prop.ValueKind != JsonValueKind.String) return null;
        var val = prop.GetString();
        return string.IsNullOrWhiteSpace(val) ? null : val.Trim();
    }

    private static bool TryReadCoord(JsonElement item, out decimal lat, out decimal lon)
    {
        lat = 0m;
        lon = 0m;
        return item.TryGetProperty("lat", out var latProp) &&
               item.TryGetProperty("lon", out var lonProp) &&
               decimal.TryParse(latProp.GetString(), NumberStyles.Any, CultureInfo.InvariantCulture, out lat) &&
               decimal.TryParse(lonProp.GetString(), NumberStyles.Any, CultureInfo.InvariantCulture, out lon);
    }

    private static string? ResolverRua(string? street, string? name) =>
        street ?? (name != null && EhPrefixoLogradouro(name) ? name : null);

    private static string? ResolverCidade(string? city, string? districtOrSuburb, string? name, string? type, bool aceitarDistritoNoTipo) =>
        city ?? districtOrSuburb ?? ((type == "city" || (aceitarDistritoNoTipo && type == "district")) ? name : null);

    private static string? ObterUfOuEstado(string? estado)
    {
        if (string.IsNullOrWhiteSpace(estado)) return null;
        var trimmed = estado.Trim();
        if (trimmed.Length == 2) return trimmed.ToUpperInvariant();
        return EstadosUf.TryGetValue(trimmed, out var uf) ? uf : trimmed;
    }

    private static string FormatarNomePadrao(string? rua, string? cidade, string? estado, string? tituloFallback)
    {
        var uf = ObterUfOuEstado(estado);
        if (!string.IsNullOrWhiteSpace(rua))
        {
            var parts = new List<string>(3) { rua.Trim() };
            if (!string.IsNullOrWhiteSpace(cidade)) parts.Add(cidade.Trim());
            if (!string.IsNullOrWhiteSpace(uf) && uf != cidade) parts.Add(uf);
            return string.Join(", ", parts);
        }

        var local = !string.IsNullOrWhiteSpace(cidade) ? cidade.Trim() : tituloFallback?.Trim();
        if (!string.IsNullOrWhiteSpace(local))
            return !string.IsNullOrWhiteSpace(uf) && uf != local ? $"{local}, {uf}" : local;

        return tituloFallback ?? "Localização selecionada";
    }

    private static bool EhPrefixoLogradouro(string texto)
    {
        var t = texto.AsSpan().Trim();
        if (t.IsEmpty) return false;
        foreach (var prefixo in PrefixosLogradouro)
        {
            if (t.StartsWith(prefixo, StringComparison.OrdinalIgnoreCase))
                return true;
        }
        return false;
    }
}
