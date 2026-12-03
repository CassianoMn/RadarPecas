using System.Security.Claims;
using Microsoft.AspNetCore.Mvc;
using RadarPecas.Application.DTOs.Common;

namespace RadarPecas.Api.Controllers;

internal static class ApiControllerResultExtensions
{
    public static Guid GetUserId(this ControllerBase controller) =>
        Guid.TryParse(controller.User.FindFirst(ClaimTypes.NameIdentifier)?.Value, out var id) ? id : Guid.Empty;

    public static Guid? GetUserIdOrNull(this ControllerBase controller)
    {
        var id = controller.GetUserId();
        return id == Guid.Empty ? null : id;
    }

    public static IActionResult FromResult<T>(this ControllerBase controller, ApiResponse<T> result, bool allowUnauthorized = false) =>
        result.Success ? controller.Ok(result) : controller.ToFailureResult(result, allowUnauthorized);

    public static IActionResult FromCreatedResult<T>(
        this ControllerBase controller,
        ApiResponse<T> result,
        string actionName,
        Func<T, object> routeValuesFactory) =>
        result.Success
            ? controller.CreatedAtAction(actionName, routeValuesFactory(result.Data!), result)
            : controller.ToFailureResult(result);

    public static IActionResult ToFailureResult<T>(
        this ControllerBase controller,
        ApiResponse<T> result,
        bool allowUnauthorized = false)
    {
        var message = result.Message ?? string.Empty;

        if (allowUnauthorized && IsUnauthorizedMessage(message))
            return controller.Unauthorized(result);

        if (IsForbiddenMessage(message))
            return controller.StatusCode(StatusCodes.Status403Forbidden, result);

        if (IsNotFoundMessage(message))
            return controller.NotFound(result);

        if (IsUnprocessableDomainMessage(message))
            return controller.UnprocessableEntity(result);

        return controller.BadRequest(result);
    }

    private static bool IsUnauthorizedMessage(string message) =>
        message.Contains("Credenciais inválidas", StringComparison.OrdinalIgnoreCase);

    private static bool IsForbiddenMessage(string message) =>
        message.Contains("Acesso negado", StringComparison.OrdinalIgnoreCase)
        || message.Contains("não tem permissão", StringComparison.OrdinalIgnoreCase)
        || message.Contains("pertence a outro", StringComparison.OrdinalIgnoreCase)
        || message.Contains("pertence a outra", StringComparison.OrdinalIgnoreCase);

    private static bool IsNotFoundMessage(string message) =>
        message.Contains("não encontrad", StringComparison.OrdinalIgnoreCase)
        || message.Contains("Nenhuma loja vinculada", StringComparison.OrdinalIgnoreCase);

    private static bool IsUnprocessableDomainMessage(string message) =>
        message.Contains("já está cadastrad", StringComparison.OrdinalIgnoreCase)
        || message.Contains("já existe", StringComparison.OrdinalIgnoreCase)
        || message.Contains("inválid", StringComparison.OrdinalIgnoreCase)
        || message.Contains("não pode", StringComparison.OrdinalIgnoreCase)
        || message.Contains("não é possível", StringComparison.OrdinalIgnoreCase)
        || message.Contains("deve ", StringComparison.OrdinalIgnoreCase)
        || message.Contains("incorreta", StringComparison.OrdinalIgnoreCase)
        || message.Contains("Não foi possível localizar", StringComparison.OrdinalIgnoreCase);
}
