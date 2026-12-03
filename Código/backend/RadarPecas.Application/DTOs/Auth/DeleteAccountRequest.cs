using System.ComponentModel.DataAnnotations;

namespace RadarPecas.Application.DTOs.Auth;

public class DeleteAccountRequest
{
    [Required(ErrorMessage = "Informe sua senha atual para confirmar a exclusão da conta.")]
    public string SenhaAtual { get; set; } = string.Empty;
}
