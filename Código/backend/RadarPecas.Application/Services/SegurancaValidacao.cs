using System.Buffers;
using System.Net.Mail;
using System.Text.RegularExpressions;

namespace RadarPecas.Application.Services;

/// <summary>
/// Regras de segurança para credenciais (e-mail e senha), compartilhadas pelos
/// fluxos de registro e troca de senha. Política de senha: mínimo 8 caracteres,
/// com ao menos 1 letra e 1 número.
/// </summary>
public static class SegurancaValidacao
{
    public const int SenhaTamanhoMinimo = 8;

    public static bool EmailValido(string? email)
    {
        if (string.IsNullOrWhiteSpace(email)) return false;
        try
        {
            var addr = new MailAddress(email.Trim());
            // Exige TLD (ex.: "sem@dominio" é tecnicamente válido, mas inútil p/ cadastro).
            return addr.Address == email.Trim() && addr.Host.Contains('.');
        }
        catch
        {
            return false;
        }
    }

    public static bool SenhaForte(string? senha)
    {
        if (string.IsNullOrEmpty(senha) || senha.Length < SenhaTamanhoMinimo) return false;
        var temLetra = senha.Any(char.IsLetter);
        var temDigito = senha.Any(char.IsDigit);
        return temLetra && temDigito;
    }

    public static bool CnpjValido(string? cnpj)
    {
        if (string.IsNullOrWhiteSpace(cnpj)) return false;

        var digitos = new string(cnpj.Where(char.IsDigit).ToArray());
        if (digitos.Length != 14) return false;

        // Rejeita sequências repetidas (ex.: 00000000000000, 11111111111111)
        if (digitos.All(c => c == digitos[0])) return false;

        int[] mult1 = [5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2];
        int[] mult2 = [6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2];

        var soma = 0;
        for (var i = 0; i < 12; i++)
        {
            soma += (digitos[i] - '0') * mult1[i];
        }
        var resto = soma % 11;
        var dv1 = resto < 2 ? 0 : 11 - resto;

        if ((digitos[12] - '0') != dv1) return false;

        soma = 0;
        for (var i = 0; i < 13; i++)
        {
            soma += (digitos[i] - '0') * mult2[i];
        }
        resto = soma % 11;
        var dv2 = resto < 2 ? 0 : 11 - resto;

        return (digitos[13] - '0') == dv2;
    }

    public static bool CoordenadasValidas(decimal latitude, decimal longitude)
    {
        if (latitude == 0m && longitude == 0m) return false;
        return latitude >= -90m && latitude <= 90m && longitude >= -180m && longitude <= 180m;
    }

    public const int FotoDataUrlTamanhoMaximo = 7_000_000;

    private static readonly Regex SeedPathRegex = new(
        @"^/seed/[a-zA-Z0-9._-]+(\?[a-zA-Z0-9=&._-]+)?$",
        RegexOptions.Compiled);

    private static readonly string[] PrefixosDataUrlPermitidos =
    [
        "data:image/png;base64,",
        "data:image/jpeg;base64,",
        "data:image/jpg;base64,",
        "data:image/webp;base64,"
    ];

    public static bool FotoUrlValida(string? url)
    {
        if (string.IsNullOrWhiteSpace(url)) return true;

        var trimmed = url.Trim();
        if (trimmed.Length > FotoDataUrlTamanhoMaximo) return false;

        if (trimmed.StartsWith('/'))
        {
            return SeedPathRegex.IsMatch(trimmed) && !trimmed.Contains("..", StringComparison.Ordinal);
        }

        if (trimmed.StartsWith("data:", StringComparison.OrdinalIgnoreCase))
        {
            foreach (var prefixo in PrefixosDataUrlPermitidos)
            {
                if (trimmed.StartsWith(prefixo, StringComparison.OrdinalIgnoreCase))
                {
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
            }

            return false;
        }

        return Uri.TryCreate(trimmed, UriKind.Absolute, out var uri)
            && (uri.Scheme == Uri.UriSchemeHttp || uri.Scheme == Uri.UriSchemeHttps);
    }
}
