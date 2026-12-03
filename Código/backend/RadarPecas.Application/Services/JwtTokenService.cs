using System.Globalization;
using System.IdentityModel.Tokens.Jwt;
using System.Security.Claims;
using System.Text;
using Microsoft.Extensions.Configuration;
using Microsoft.IdentityModel.Tokens;
using RadarPecas.Application.Interfaces;
using RadarPecas.Domain.Entities;

namespace RadarPecas.Application.Services;

public class JwtTokenService : IJwtTokenService
{
    public const string TokenTypeClaim = "token_type";
    public const string AccessTokenType = "access";
    public const string RefreshTokenType = "refresh";

    private readonly string _issuer;
    private readonly string _audience;
    private readonly double _accessExpirationHours;
    private readonly double _refreshExpirationDays;
    private readonly SigningCredentials _signingCredentials;
    private readonly TokenValidationParameters _refreshValidationParameters;
    private readonly JwtSecurityTokenHandler _tokenHandler = new();

    public JwtTokenService(IConfiguration configuration)
    {
        var secretKey = configuration["Jwt:Secret"];
        if (string.IsNullOrWhiteSpace(secretKey) || secretKey.Length < 32)
            throw new InvalidOperationException("Jwt:Secret não configurado (mínimo 32 caracteres).");

        _issuer = configuration["Jwt:Issuer"] ?? "RadarPecasAPI";
        _audience = configuration["Jwt:Audience"] ?? "RadarPecasApp";
        _accessExpirationHours = ParsePositiveDouble(configuration["Jwt:ExpirationHours"], 24);
        _refreshExpirationDays = ParsePositiveDouble(configuration["Jwt:RefreshExpirationDays"], 30);

        var key = new SymmetricSecurityKey(Encoding.UTF8.GetBytes(secretKey));
        _signingCredentials = new SigningCredentials(key, SecurityAlgorithms.HmacSha256);
        _refreshValidationParameters = new TokenValidationParameters
        {
            ValidateIssuerSigningKey = true,
            IssuerSigningKey = key,
            ValidateIssuer = true,
            ValidIssuer = _issuer,
            ValidateAudience = true,
            ValidAudience = _audience,
            ValidateLifetime = true,
            ClockSkew = TimeSpan.Zero
        };
    }

    private static double ParsePositiveDouble(string? raw, double fallback) =>
        double.TryParse(raw, NumberStyles.Any, CultureInfo.InvariantCulture, out var val) && val > 0 ? val : fallback;

    public DateTime GetAccessTokenExpirationUtc() => DateTime.UtcNow.AddHours(_accessExpirationHours);

    public DateTime GetRefreshTokenExpirationUtc() => DateTime.UtcNow.AddDays(_refreshExpirationDays);

    public string GenerateToken(Usuario usuario, Loja? loja = null)
    {
        var tipo = usuario.TipoUsuario.ToString();
        var claims = new List<Claim>(loja != null ? 8 : 6)
        {
            new(ClaimTypes.NameIdentifier, usuario.Id.ToString()),
            new(ClaimTypes.Email, usuario.Email),
            new(ClaimTypes.Name, usuario.Nome),
            new(ClaimTypes.Role, tipo),
            new("tipo_usuario", tipo),
            new(TokenTypeClaim, AccessTokenType)
        };

        if (loja != null)
        {
            claims.Add(new Claim("loja_id", loja.Id.ToString()));
            claims.Add(new Claim("nome_loja", loja.NomeFantasia));
        }

        return WriteToken(claims, GetAccessTokenExpirationUtc());
    }

    public string GenerateRefreshToken(Usuario usuario) =>
        WriteToken(
        [
            new(ClaimTypes.NameIdentifier, usuario.Id.ToString()),
            new(TokenTypeClaim, RefreshTokenType),
            new(JwtRegisteredClaimNames.Jti, Guid.NewGuid().ToString())
        ], GetRefreshTokenExpirationUtc());

    private string WriteToken(IEnumerable<Claim> claims, DateTime expires)
    {
        var token = _tokenHandler.CreateToken(new SecurityTokenDescriptor
        {
            Subject = new ClaimsIdentity(claims),
            Expires = expires,
            Issuer = _issuer,
            Audience = _audience,
            SigningCredentials = _signingCredentials
        });
        return _tokenHandler.WriteToken(token);
    }

    public Guid? ValidateRefreshToken(string refreshToken)
    {
        if (string.IsNullOrWhiteSpace(refreshToken)) return null;

        try
        {
            var principal = _tokenHandler.ValidateToken(refreshToken, _refreshValidationParameters, out var validatedToken);
            if (validatedToken is not JwtSecurityToken jwtToken ||
                !jwtToken.Header.Alg.Equals(SecurityAlgorithms.HmacSha256, StringComparison.OrdinalIgnoreCase))
                return null;

            if (!string.Equals(principal.FindFirst(TokenTypeClaim)?.Value, RefreshTokenType, StringComparison.Ordinal))
                return null;

            return Guid.TryParse(principal.FindFirst(ClaimTypes.NameIdentifier)?.Value, out var userId) ? userId : null;
        }
        catch (Exception ex) when (ex is SecurityTokenException or ArgumentException)
        {
            return null;
        }
    }
}
