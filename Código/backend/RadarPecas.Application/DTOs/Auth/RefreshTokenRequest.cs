using System.ComponentModel.DataAnnotations;

namespace RadarPecas.Application.DTOs.Auth;

public class RefreshTokenRequest
{
    [Required(ErrorMessage = "O refresh token é obrigatório.")]
    public string RefreshToken { get; set; } = string.Empty;
}
