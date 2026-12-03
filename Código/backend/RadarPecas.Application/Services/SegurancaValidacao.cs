using System.Buffers;
using System.Net.Mail;
using System.Text.RegularExpressions;

namespace RadarPecas.Application.Services;

/// <summary>
/// Regras de segurança para credenciais, documentos, coordenadas e URLs de imagem.
/// </summary>
public static partial class SegurancaValidacao
{
    public const int SenhaTamanhoMinimo = 8;
    public const int FotoDataUrlTamanhoMaximo = 7_000_000;

    [GeneratedRegex(@"^/seed/(?!\.{1,2}(?:$|\?))[a-zA-Z0-9._-]+(\?[a-zA-Z0-9=&._-]+)?$")]
    private static partial Regex SeedPathRegex();

    private static readonly string[] PrefixosDataUrlPermitidos =
    [
        "data:image/png;base64,",
        "data:image/jpeg;base64,",
        "data:image/jpg;base64,",
        "data:image/webp;base64,"
    ];

    public static bool EmailValido(string? email)
    {
        if (string.IsNullOrWhiteSpace(email) || email.Any(char.IsControl)) return false;
        var trimmed = email.Trim();
        try
        {
            var addr = new MailAddress(trimmed);
            if (!string.Equals(addr.Address, trimmed, StringComparison.Ordinal)) return false;

            var host = addr.Host;
            if (host.Length < 3 || host.StartsWith('.') || host.EndsWith('.') || host.Contains("..", StringComparison.Ordinal))
                return false;

            var labels = host.Split('.');
            if (labels.Length < 2) return false;
            foreach (var label in labels)
            {
                if (label.Length == 0 || label.StartsWith('-') || label.EndsWith('-'))
                    return false;
            }
            return labels[^1].Length >= 2;
        }
        catch
        {
            return false;
        }
    }

    public static bool SenhaForte(string? senha)
    {
        if (string.IsNullOrEmpty(senha) || senha.Length < SenhaTamanhoMinimo) return false;
        var temLetra = false;
        var temDigito = false;
        foreach (var ch in senha)
        {
            if (char.IsLetter(ch)) temLetra = true;
            else if (char.IsDigit(ch)) temDigito = true;
            if (temLetra && temDigito) return true;
        }
        return false;
    }

    public static string ApenasDigitos(string? valor)
    {
        if (string.IsNullOrEmpty(valor)) return string.Empty;
        Span<char> buffer = valor.Length <= 64 ? stackalloc char[valor.Length] : new char[valor.Length];
        var count = 0;
        foreach (var c in valor)
        {
            if ((uint)(c - '0') <= 9) buffer[count++] = c;
        }
        return new string(buffer[..count]);
    }

    public static string FormatarCnpj(string digitos14) =>
        digitos14.Length == 14
            ? $"{digitos14[..2]}.{digitos14[2..5]}.{digitos14[5..8]}/{digitos14[8..12]}-{digitos14[12..14]}"
            : digitos14;

    public static bool CnpjValido(string? cnpj)
    {
        if (string.IsNullOrWhiteSpace(cnpj)) return false;

        Span<int> digitos = stackalloc int[14];
        var len = 0;
        foreach (var c in cnpj)
        {
            var d = c - '0';
            if ((uint)d <= 9)
            {
                if (len == 14) return false;
                digitos[len++] = d;
            }
        }
        if (len != 14) return false;

        var todosIguais = true;
        for (var i = 1; i < 14; i++)
        {
            if (digitos[i] != digitos[0])
            {
                todosIguais = false;
                break;
            }
        }
        if (todosIguais) return false;

        ReadOnlySpan<int> mult1 = [5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2];
        var soma = 0;
        for (var i = 0; i < 12; i++) soma += digitos[i] * mult1[i];
        var resto = soma % 11;
        var dv1 = resto < 2 ? 0 : 11 - resto;
        if (digitos[12] != dv1) return false;

        ReadOnlySpan<int> mult2 = [6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2];
        soma = 0;
        for (var i = 0; i < 13; i++) soma += digitos[i] * mult2[i];
        resto = soma % 11;
        var dv2 = resto < 2 ? 0 : 11 - resto;

        return digitos[13] == dv2;
    }

    public static bool CoordenadasValidas(decimal latitude, decimal longitude) =>
        (latitude != 0m || longitude != 0m) &&
        latitude is >= -90m and <= 90m &&
        longitude is >= -180m and <= 180m;

    public static bool FotoUrlValida(string? url)
    {
        if (string.IsNullOrWhiteSpace(url)) return true;

        var trimmed = url.Trim();
        if (trimmed.Length > FotoDataUrlTamanhoMaximo) return false;

        if (trimmed.StartsWith('/'))
            return SeedPathRegex().IsMatch(trimmed) && !trimmed.Contains("..", StringComparison.Ordinal);

        if (trimmed.StartsWith("data:", StringComparison.OrdinalIgnoreCase))
        {
            foreach (var prefixo in PrefixosDataUrlPermitidos)
            {
                if (!trimmed.StartsWith(prefixo, StringComparison.OrdinalIgnoreCase)) continue;

                var payload = trimmed.AsSpan(prefixo.Length);
                if (payload.IsEmpty || payload.Length % 4 != 0) return false;

                var maxBytes = (payload.Length / 4) * 3;
                var buffer = ArrayPool<byte>.Shared.Rent(maxBytes);
                try
                {
                    return Convert.TryFromBase64Chars(payload, buffer, out var bytesWritten) && bytesWritten > 0;
                }
                finally
                {
                    ArrayPool<byte>.Shared.Return(buffer);
                }
            }
            return false;
        }

        return Uri.TryCreate(trimmed, UriKind.Absolute, out var uri)
            && (uri.Scheme == Uri.UriSchemeHttp || uri.Scheme == Uri.UriSchemeHttps);
    }
}
