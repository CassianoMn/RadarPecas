using System.Text.Json;
using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Garagem;
using RadarPecas.Application.DTOs.Lojas;
using RadarPecas.Application.DTOs.Pecas;
using RadarPecas.Application.Interfaces;
using RadarPecas.Domain.Entities;

namespace RadarPecas.Application.Services;

internal static class DomainHelpers
{
    public const string HorariosPadrao =
        "Segunda a Sexta: 08:00 às 18:00 | Sábado: 08:00 às 13:00 | Domingo: Fechado";

    public static (int Page, int PageSize) NormalizarPaginacao(int page, int pageSize, int defaultSize = 10) =>
        (page < 1 ? 1 : page, pageSize < 1 ? defaultSize : Math.Min(pageSize, 100));

    public static string? NullIfWhiteSpace(string? value) =>
        string.IsNullOrWhiteSpace(value) ? null : value.Trim();

    public static bool PromocaoEstaAtiva(
        bool emPromocao,
        decimal? precoPromocional,
        DateOnly? dataInicio,
        DateOnly? dataFim,
        DateOnly hoje) =>
        emPromocao &&
        precoPromocional.HasValue &&
        (!dataInicio.HasValue || dataInicio.Value <= hoje) &&
        (!dataFim.HasValue || dataFim.Value >= hoje);

    public static string? ValidarPromocao(
        bool emPromocao,
        decimal? precoPromocional,
        decimal precoVenda,
        DateOnly? inicio,
        DateOnly? fim,
        string msgPrecoInvalido = "Para ofertas em promoção, informe um preço promocional válido.",
        string msgPrecoMaior = "O preço promocional deve ser menor que o preço de venda padrão.")
    {
        if (!emPromocao) return null;
        if (!precoPromocional.HasValue || precoPromocional.Value <= 0) return msgPrecoInvalido;
        if (precoPromocional.Value >= precoVenda) return msgPrecoMaior;
        if (inicio.HasValue && fim.HasValue && inicio > fim)
            return "A data final da promoção não pode ser anterior à data inicial.";
        return null;
    }

    public static string NormalizarHorariosJson(string? raw, bool usarPadraoQuandoVazio = true)
    {
        var texto = string.IsNullOrWhiteSpace(raw)
            ? (usarPadraoQuandoVazio ? HorariosPadrao : string.Empty)
            : raw.Trim();

        if (texto.Length == 0) return string.Empty;

        if (texto[0] is '{' or '[' or '"')
        {
            try
            {
                using var _ = JsonDocument.Parse(texto);
                return texto;
            }
            catch (JsonException)
            {
                // JSON malformado: encapsula como string JSON válida para coluna JSONB.
            }
        }

        return JsonSerializer.Serialize(texto);
    }

    public static string? NormalizarEspecificacoesJson(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return null;
        var trimmed = raw.Trim();
        try
        {
            using var _ = JsonDocument.Parse(trimmed);
            return trimmed;
        }
        catch (JsonException)
        {
            return JsonSerializer.Serialize(new Dictionary<string, string> { ["detalhes"] = trimmed });
        }
    }

    public static async Task<bool> CnpjJaCadastradoAsync(
        IApplicationDbContext context,
        string cnpj,
        Guid? ignorarLojaId,
        CancellationToken ct)
    {
        var digitosAlvo = SegurancaValidacao.ApenasDigitos(cnpj);
        if (digitosAlvo.Length != 14) return false;

        var formatado = SegurancaValidacao.FormatarCnpj(digitosAlvo);
        var trimmed = cnpj.Trim();

        var query = context.Lojas.AsNoTracking().Where(l => l.Cnpj != null);
        if (ignorarLojaId.HasValue)
            query = query.Where(l => l.Id != ignorarLojaId.Value);

        if (await query.AnyAsync(l => l.Cnpj == trimmed || l.Cnpj == digitosAlvo || l.Cnpj == formatado, ct))
            return true;

        // Fallback seguro para formatos com pontuação não-padrão (ex.: espaços/barras diferentes)
        var existentes = await query.Select(l => l.Cnpj!).ToListAsync(ct);
        return existentes.Any(c => SegurancaValidacao.ApenasDigitos(c) == digitosAlvo);
    }

    public static PecaResponse MapearPeca(Peca p) => new()
    {
        Id = p.Id,
        Sku = p.Sku,
        CodigoEan = p.CodigoEan,
        Nome = p.Nome,
        Descricao = p.Descricao,
        Categoria = p.Categoria,
        FotoPecaUrl = p.FotoPecaUrl,
        Especificacoes = p.Especificacoes
    };

    public static ModeloMotoResponse MapearModeloMoto(ModeloMoto m) => new()
    {
        Id = m.Id,
        Marca = m.Marca,
        Modelo = m.Modelo,
        AnoInicio = m.AnoInicio,
        AnoFim = m.AnoFim
    };

    public static GaragemItemResponse MapearGaragem(GaragemVirtual g, ModeloMoto? modelo = null)
    {
        var m = modelo ?? g.ModeloMoto;
        return new GaragemItemResponse
        {
            Id = g.Id,
            UsuarioId = g.UsuarioId,
            ModeloMotoId = g.ModeloMotoId,
            Marca = m?.Marca ?? string.Empty,
            Modelo = m?.Modelo ?? string.Empty,
            AnoInicio = m?.AnoInicio,
            AnoFim = m?.AnoFim,
            AnoFabricacao = g.AnoFabricacao,
            Apelido = g.Apelido,
            FotoMotoUrl = g.FotoMotoUrl
        };
    }

    public static LojaResponse MapearLoja(Loja l, double mediaAvaliacao, int totalAvaliacoes, decimal? distanciaKm = null) => new()
    {
        Id = l.Id,
        UsuarioId = l.UsuarioId,
        NomeFantasia = l.NomeFantasia,
        Cnpj = l.Cnpj,
        EnderecoCompleto = l.EnderecoCompleto,
        Latitude = l.Latitude,
        Longitude = l.Longitude,
        TelefoneContato = l.TelefoneContato,
        EmailContato = l.EmailContato,
        HorariosFuncionamento = l.HorariosFuncionamento,
        FotoPerfilUrl = l.FotoPerfilUrl,
        GaleriaFotosUrls = l.GaleriaFotosUrls,
        Ativa = l.Ativa,
        MediaAvaliacao = Math.Round(mediaAvaliacao, 1),
        TotalAvaliacoes = totalAvaliacoes,
        DistanciaKm = distanciaKm
    };

    public static async Task RemoverDependenciasLojasEmMemoriaAsync(
        IApplicationDbContext context,
        IReadOnlyCollection<Guid> lojaIds,
        CancellationToken ct)
    {
        if (lojaIds.Count == 0) return;

        var estoques = await context.EstoqueLojas.Where(e => lojaIds.Contains(e.LojaId)).ToListAsync(ct);
        if (estoques.Count > 0)
        {
            var estoqueIds = estoques.Select(e => e.Id).ToList();
            var estatisticas = await context.EstatisticasOferta.Where(s => estoqueIds.Contains(s.EstoqueLojaId)).ToListAsync(ct);
            if (estatisticas.Count > 0) context.EstatisticasOferta.RemoveRange(estatisticas);
            context.EstoqueLojas.RemoveRange(estoques);
        }

        var avaliacoes = await context.AvaliacoesLoja.Where(a => lojaIds.Contains(a.LojaId)).ToListAsync(ct);
        if (avaliacoes.Count > 0) context.AvaliacoesLoja.RemoveRange(avaliacoes);
    }
}
