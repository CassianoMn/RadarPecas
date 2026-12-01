package br.com.radarpecas.android.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.ResponseBody
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T, val message: String = "") : ApiResult<T>

    data class Error(
        val message: String,
        val httpCode: Int? = null,
        val errors: List<String> = emptyList(),
    ) : ApiResult<Nothing>
}

suspend fun <T> safeApiCall(block: suspend () -> ApiResponse<T>): ApiResult<T> = handleApiCall {
    val response = block()
    val data = response.data
    if (response.success && data != null) {
        ApiResult.Success(data, response.message)
    } else {
        val errors = response.errors.orEmpty().filter(String::isNotBlank)
        ApiResult.Error(
            message = response.message.takeIf(String::isNotBlank)
                ?: errors.firstOrNull()
                ?: "Não foi possível concluir a solicitação.",
            errors = errors,
        )
    }
}

suspend fun <T> safeRawApiCall(block: suspend () -> T): ApiResult<T> = handleApiCall {
    ApiResult.Success(block())
}

private suspend fun <T> handleApiCall(block: suspend () -> ApiResult<T>): ApiResult<T> = try {
    block()
} catch (exception: CancellationException) {
    throw exception
} catch (exception: HttpException) {
    val code = exception.code()
    val body = exception.response()?.errorBody()?.readErrorBody()
    body?.decodeHttpError(code) ?: ApiResult.Error(httpErrorMessage(code), httpCode = code)
} catch (_: SocketTimeoutException) {
    ApiResult.Error("O servidor está acordando ou demorou para responder. Tente novamente em instantes.")
} catch (_: IOException) {
    ApiResult.Error("Sem conexão com a internet. Verifique sua rede.")
} catch (_: SerializationException) {
    ApiResult.Error("Não foi possível interpretar a resposta do servidor.")
}

private fun ResponseBody.readErrorBody(): String? = try {
    use { it.string() }
} catch (_: IOException) {
    null
}

private fun String.decodeHttpError(code: Int): ApiResult.Error? {
    val envelope = try {
        NetworkModule.json.decodeFromString<ApiResponse<JsonElement>>(this)
    } catch (_: SerializationException) {
        null
    }

    val problem = try {
        NetworkModule.json.parseToJsonElement(this) as? JsonObject
    } catch (_: SerializationException) {
        null
    } ?: return null

    val errors = (envelope?.errors.orEmpty() + problem["errors"].validationMessages())
        .filter(String::isNotBlank)
        .distinct()
    val message = envelope?.message?.takeIf(String::isNotBlank)
        ?: problem["message"].text()
        ?: problem["detail"].text()
        ?: errors.firstOrNull()
        ?: problem["title"].text()?.takeIf { code !in 500..599 && it != defaultProblemTitle(code) }
        ?: httpErrorMessage(code)
    return ApiResult.Error(message, code, errors)
}

private fun JsonElement?.text(): String? =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf(String::isNotBlank)

private fun JsonElement?.validationMessages(): List<String> = when (this) {
    is JsonObject -> values.flatMap { it.validationMessages() }
    is JsonArray -> mapNotNull { it.text() }
    else -> listOfNotNull(text())
}

private fun defaultProblemTitle(code: Int): String? = when (code) {
    400 -> "Bad Request"
    401 -> "Unauthorized"
    403 -> "Forbidden"
    404 -> "Not Found"
    422 -> "Unprocessable Entity"
    429 -> "Too Many Requests"
    else -> null
}

private fun httpErrorMessage(code: Int): String = when (code) {
    400, 422 -> "Confira os dados informados e tente novamente."
    401 -> "Faça login para continuar."
    403 -> "Você não tem permissão para realizar esta ação."
    404 -> "O conteúdo solicitado não foi encontrado."
    429 -> "Muitas solicitações. Aguarde um instante e tente novamente."
    in 500..599 -> "O servidor está indisponível no momento. Tente novamente em instantes."
    else -> "Não foi possível concluir a solicitação. Tente novamente."
}
