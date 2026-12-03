package br.com.radarpecas.android.core.data

import br.com.radarpecas.android.core.auth.AuthSession
import br.com.radarpecas.android.core.auth.SecureSessionStore
import br.com.radarpecas.android.core.network.ApiResponse
import br.com.radarpecas.android.core.network.ApiResult
import br.com.radarpecas.android.core.network.DeleteAccountRequest
import br.com.radarpecas.android.core.network.LoginRequest
import br.com.radarpecas.android.core.network.LoginResponse
import br.com.radarpecas.android.core.network.RadarPecasApi
import br.com.radarpecas.android.core.network.RegisterLojistaRequest
import br.com.radarpecas.android.core.network.RegisterMotociclistaRequest
import br.com.radarpecas.android.core.network.UpdateProfileRequest
import br.com.radarpecas.android.core.network.UserProfileDto
import br.com.radarpecas.android.core.network.safeApiCall
import br.com.radarpecas.android.core.storage.ActiveMotoStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface SessionHolder {
    fun getSession(): AuthSession?
    fun saveSession(session: AuthSession)
    fun clear()
}

class AuthRepository private constructor(
    private val api: RadarPecasApi,
    private val sessions: SessionHolder,
    private val activeMotoStore: ActiveMotoStorage,
    private val sessionLock: Any,
) {
    constructor(api: RadarPecasApi, sessions: SessionHolder, activeMotoStore: ActiveMotoStorage) :
        this(api, sessions, activeMotoStore, sessions)

    constructor(api: RadarPecasApi, sessionStore: SecureSessionStore, activeMotoStore: ActiveMotoStorage) :
        this(api, SecureSessionHolder(sessionStore), activeMotoStore, sessionStore)

    private val mutableSession = MutableStateFlow(sessions.getSession())
    val session: StateFlow<AuthSession?> = mutableSession.asStateFlow()
    private var sessionVersion = 0L

    suspend fun login(request: LoginRequest): ApiResult<AuthSession> = authenticate { api.login(request) }

    suspend fun registerMotociclista(request: RegisterMotociclistaRequest): ApiResult<AuthSession> =
        authenticate { api.registerMotociclista(request) }

    suspend fun registerLojista(request: RegisterLojistaRequest): ApiResult<AuthSession> =
        authenticate { api.registerLojista(request) }

    suspend fun getProfile(): ApiResult<UserProfileDto> = loadProfile { api.getProfile() }

    suspend fun updateProfile(request: UpdateProfileRequest): ApiResult<UserProfileDto> =
        loadProfile { api.updateProfile(request) }

    suspend fun deleteAccount(senhaAtual: String): ApiResult<Boolean> {
        val version = synchronized(sessionLock) { sessionVersion }
        val result = safeApiCall { api.deleteAccount(DeleteAccountRequest(senhaAtual)) }
        if (result is ApiResult.Success) {
            synchronized(sessionLock) {
                if (version == sessionVersion) {
                    sessionVersion++
                    sessions.clear()
                    activeMotoStore.clear()
                    mutableSession.value = null
                }
            }
        }
        return result
    }

    fun logout() {
        synchronized(sessionLock) {
            sessionVersion++
            sessions.clear()
            activeMotoStore.clear()
            mutableSession.value = null
        }
    }

    private suspend fun authenticate(block: suspend () -> ApiResponse<LoginResponse>): ApiResult<AuthSession> {
        val version = synchronized(sessionLock) { sessionVersion }
        return when (val result = safeApiCall(block)) {
            is ApiResult.Error -> result
            is ApiResult.Success -> {
                val data = result.data
                if (data.token.isBlank() || data.userId.isBlank()) {
                    return ApiResult.Error("O servidor retornou uma sessão inválida.")
                }
                val authenticated = AuthSession(
                    accessToken = data.token,
                    refreshToken = data.refreshToken,
                    userId = data.userId,
                    nome = data.nome,
                    email = data.email,
                    tipoUsuario = data.tipoUsuario,
                    lojaId = data.lojaId,
                    nomeLoja = data.nomeLoja,
                )
                synchronized(sessionLock) {
                    if (version != sessionVersion) {
                        return ApiResult.Error("A sessão mudou. Tente novamente.")
                    }
                    if (sessions.getSession()?.userId != authenticated.userId) {
                        activeMotoStore.clear()
                    }
                    sessions.saveSession(authenticated)
                    sessionVersion++
                    mutableSession.value = authenticated
                    ApiResult.Success(authenticated, result.message)
                }
            }
        }
    }

    private suspend fun loadProfile(block: suspend () -> ApiResponse<UserProfileDto>): ApiResult<UserProfileDto> {
        val version = synchronized(sessionLock) { sessionVersion }
        val result = safeApiCall(block)
        synchronized(sessionLock) {
            if (version != sessionVersion) {
                return ApiResult.Error("A sessão mudou. Tente novamente.")
            }
            // O autenticador pode ter renovado ou removido a sessão durante a requisição.
            val current = sessions.getSession()
            val profile = (result as? ApiResult.Success)?.data
            if (current != null && profile?.id == current.userId) {
                val updated = current.copy(
                    nome = profile.nome,
                    email = profile.email,
                    tipoUsuario = profile.tipoUsuario,
                    lojaId = profile.lojaId,
                    nomeLoja = profile.nomeLoja,
                )
                if (updated != current) sessions.saveSession(updated)
                mutableSession.value = updated
            } else {
                if (current == null && mutableSession.value != null) {
                    activeMotoStore.clear()
                }
                mutableSession.value = current
            }
        }
        return result
    }
}

private class SecureSessionHolder(private val store: SecureSessionStore) : SessionHolder {
    override fun getSession(): AuthSession? = store.getSession()
    override fun saveSession(session: AuthSession) = store.saveSession(session)
    override fun clear() = store.clear()
}
