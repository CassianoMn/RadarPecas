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

    private readonly IConfiguration _configuration;

    public JwtTokenService(IConfiguration configuration)
    {
        _configuration = configuration;
    }

    private (string SecretKey, string Issuer, string Audience) GetJwtSettings()
    {
        var secretKey = _configuration["Jwt:Secret"];
        var issuer = _configuration["Jwt:Issuer"] ?? "RadarPecasAPI";
        var audience = _configuration["Jwt:Audience"] ?? "RadarPecasApp";

        if (string.IsNullOrWhiteSpace(secretKey) || secretKey.Length < 32)
        {
            throw new InvalidOperationException("Jwt:Secret não configurado (mínimo 32 caracteres).");
        }

        return (secretKey, issuer, audience);
    }

    private double GetAccessExpirationHours()
    {
        var expirationHoursStr = _configuration["Jwt:ExpirationHours"] ?? "24";
        return double.TryParse(expirationHoursStr, System.Globalization.NumberStyles.Any, System.Globalization.CultureInfo.InvariantCulture, out var hours) && hours > 0
            ? hours
            : 24;
    }

    private double GetRefreshExpirationDays()
    {
        var expirationDaysStr = _configuration["Jwt:RefreshExpirationDays"] ?? "30";
        return double.TryParse(expirationDaysStr, System.Globalization.NumberStyles.Any, System.Globalization.CultureInfo.InvariantCulture, out var days) && days > 0
            ? days
            : 30;
    }

    public DateTime GetAccessTokenExpirationUtc() => DateTime.UtcNow.AddHours(GetAccessExpirationHours());

    public DateTime GetRefreshTokenExpirationUtc() => DateTime.UtcNow.AddDays(GetRefreshExpirationDays());

    public string GenerateToken(Usuario usuario, Loja? loja = null)
    {
        var (secretKey, issuer, audience) = GetJwtSettings();
        var key = new SymmetricSecurityKey(Encoding.UTF8.GetBytes(secretKey));
        var credentials = new SigningCredentials(key, SecurityAlgorithms.HmacSha256);

        var claims = new List<Claim>
        {
            new(ClaimTypes.NameIdentifier, usuario.Id.ToString()),
            new(ClaimTypes.Email, usuario.Email),
            new(ClaimTypes.Name, usuario.Nome),
            new(ClaimTypes.Role, usuario.TipoUsuario.ToString()),
            new("tipo_usuario", usuario.TipoUsuario.ToString()),
            new(TokenTypeClaim, AccessTokenType)
        };

        if (loja != null)
        {
            claims.Add(new Claim("loja_id", loja.Id.ToString()));
            claims.Add(new Claim("nome_loja", loja.NomeFantasia));
        }

        var tokenDescriptor = new SecurityTokenDescriptor
        {
            Subject = new ClaimsIdentity(claims),
            Expires = GetAccessTokenExpirationUtc(),
            Issuer = issuer,
            Audience = audience,
            SigningCredentials = credentials
        };

        var tokenHandler = new JwtSecurityTokenHandler();
        var token = tokenHandler.CreateToken(tokenDescriptor);

        return tokenHandler.WriteToken(token);
    }

    public string GenerateRefreshToken(Usuario usuario)
    {
        var (secretKey, issuer, audience) = GetJwtSettings();
        var key = new SymmetricSecurityKey(Encoding.UTF8.GetBytes(secretKey));
        var credentials = new SigningCredentials(key, SecurityAlgorithms.HmacSha256);

        var claims = new List<Claim>
        {
            new(ClaimTypes.NameIdentifier, usuario.Id.ToString()),
            new(TokenTypeClaim, RefreshTokenType),
            new(JwtRegisteredClaimNames.Jti, Guid.NewGuid().ToString())
        };

        var tokenDescriptor = new SecurityTokenDescriptor
        {
            Subject = new ClaimsIdentity(claims),
            Expires = GetRefreshTokenExpirationUtc(),
            Issuer = issuer,
            Audience = audience,
            SigningCredentials = credentials
        };

        var tokenHandler = new JwtSecurityTokenHandler();
        var token = tokenHandler.CreateToken(tokenDescriptor);

        return tokenHandler.WriteToken(token);
    }

    public Guid? ValidateRefreshToken(string refreshToken)
    {
        if (string.IsNullOrWhiteSpace(refreshToken))
        {
            return null;
        }

        var (secretKey, issuer, audience) = GetJwtSettings();
        var tokenHandler = new JwtSecurityTokenHandler();
        var validationParameters = new TokenValidationParameters
        {
            ValidateIssuerSigningKey = true,
            IssuerSigningKey = new SymmetricSecurityKey(Encoding.UTF8.GetBytes(secretKey)),
            ValidateIssuer = true,
            ValidIssuer = issuer,
            ValidateAudience = true,
            ValidAudience = audience,
            ValidateLifetime = true,
            ClockSkew = TimeSpan.Zero
        };

        try
        {
            var principal = tokenHandler.ValidateToken(refreshToken, validationParameters, out var validatedToken);
            if (validatedToken is not JwtSecurityToken jwtToken ||
                !jwtToken.Header.Alg.Equals(SecurityAlgorithms.HmacSha256, StringComparison.OrdinalIgnoreCase))
            {
                return null;
            }

            var tokenType = principal.FindFirst(TokenTypeClaim)?.Value;
            if (!string.Equals(tokenType, RefreshTokenType, StringComparison.Ordinal))
            {
                return null;
            }

            var userIdStr = principal.FindFirst(ClaimTypes.NameIdentifier)?.Value;
            return Guid.TryParse(userIdStr, out var userId) ? userId : null;
        }
        catch (SecurityTokenException)
        {
            return null;
        }
        catch (ArgumentException)
        {
            return null;
        }
    }
}
