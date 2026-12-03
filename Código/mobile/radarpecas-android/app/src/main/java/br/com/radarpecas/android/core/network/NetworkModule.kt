package br.com.radarpecas.android.core.network

import br.com.radarpecas.android.BuildConfig
import br.com.radarpecas.android.core.auth.AuthSession
import br.com.radarpecas.android.core.auth.SecureSessionStore
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

object NetworkModule {
    /**
     * Timeouts dimensionados para suportar cold start do tier gratuito no Render (~20–45s).
     */
    private const val TIMEOUT_SECONDS = 50L

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun createApi(
        sessionStore: SecureSessionStore,
        baseUrl: String = BuildConfig.API_BASE_URL,
        onSessionCleared: () -> Unit = {},
    ): RadarPecasApi {
        val mediaType = "application/json; charset=utf-8".toMediaType()

        // Cliente auxiliar sem Authenticator para renovar o token sem loop recursivo
        val refreshClient = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()

        val refreshApi = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(refreshClient)
            .addConverterFactory(json.asConverterFactory(mediaType))
            .build()
            .create(RadarPecasApi::class.java)

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val token = sessionStore.getAccessToken()
            val request = if (!token.isNullOrBlank() && original.header("Authorization") == null) {
                original.newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            } else {
                original
            }
            chain.proceed(request)
        }

        val tokenRefreshAuthenticator = TokenRefreshAuthenticator(
            sessionStore = sessionStore,
            refreshApi = refreshApi,
            onSessionCleared = onSessionCleared,
        )

        val clientBuilder = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .authenticator(tokenRefreshAuthenticator)

        if (BuildConfig.DEBUG) {
            // Apenas BASIC para nunca vazar cabeçalho Authorization ou senhas no Logcat
            clientBuilder.addInterceptor(
                HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC },
            )
        }

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(clientBuilder.build())
            .addConverterFactory(json.asConverterFactory(mediaType))
            .build()
            .create(RadarPecasApi::class.java)
    }
}

private class TokenRefreshAuthenticator(
    private val sessionStore: SecureSessionStore,
    private val refreshApi: RadarPecasApi,
    private val onSessionCleared: () -> Unit,
) : Authenticator {

    private val lock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (responseCount(response) >= 2) return null
        if (response.request.url.encodedPath.endsWith("/auth/refresh")) return null

        synchronized(lock) {
            val requestToken = response.request.header("Authorization")?.removePrefix("Bearer ")?.trim()
            val versionBeforeRefresh = sessionStore.getVersion()
            val latestToken = sessionStore.getAccessToken()

            // Outra requisição concorrente já renovou o token
            if (!latestToken.isNullOrBlank() && latestToken != requestToken) {
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $latestToken")
                    .build()
            }

            val refreshToken = sessionStore.getRefreshToken()
            if (refreshToken.isNullOrBlank()) {
                if (sessionStore.clearIfVersionMatches(versionBeforeRefresh)) {
                    onSessionCleared()
                }
                return null
            }

            val refreshResp = try {
                refreshApi.refreshSync(RefreshTokenRequest(refreshToken)).execute()
            } catch (_: IOException) {
                // Erro transitório de rede/timeout: preserva a sessão local
                return null
            } catch (_: Exception) {
                return null
            }

            val body = refreshResp.body()
            val data = body?.data
            if (refreshResp.isSuccessful && body?.success == true && data != null && data.token.isNotBlank()) {
                val saved = sessionStore.saveSessionIfVersionMatches(
                    expectedVersion = versionBeforeRefresh,
                    session = AuthSession(
                        accessToken = data.token,
                        refreshToken = data.refreshToken ?: refreshToken,
                        userId = data.userId,
                        nome = data.nome,
                        email = data.email,
                        tipoUsuario = data.tipoUsuario,
                        lojaId = data.lojaId,
                        nomeLoja = data.nomeLoja,
                    ),
                )
                if (!saved) return null
                return response.request.newBuilder()
                    .header("Authorization", "Bearer ${data.token}")
                    .build()
            }

            // Só limpa a sessão quando o servidor rejeita explicitamente a credencial (401/403 ou success=false)
            if (refreshResp.code() == 401 || refreshResp.code() == 403 || body?.success == false) {
                if (sessionStore.clearIfVersionMatches(versionBeforeRefresh)) {
                    onSessionCleared()
                }
            }
            return null
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
