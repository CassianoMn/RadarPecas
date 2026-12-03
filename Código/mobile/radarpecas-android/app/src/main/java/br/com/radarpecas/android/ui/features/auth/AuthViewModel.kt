package br.com.radarpecas.android.ui.features.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.radarpecas.android.core.auth.AuthSession
import br.com.radarpecas.android.core.data.AuthRepository
import br.com.radarpecas.android.core.network.ApiResult
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.core.network.LoginRequest
import br.com.radarpecas.android.core.network.RegisterLojistaRequest
import br.com.radarpecas.android.core.network.RegisterMotociclistaRequest
import br.com.radarpecas.android.core.network.UpdateProfileRequest
import br.com.radarpecas.android.core.network.UserProfileDto
import br.com.radarpecas.android.core.storage.ActiveMotoStorage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val session: AuthSession? = null,
    val profile: UserProfileDto? = null,
    val isLoadingProfile: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
    val activeMoto: GaragemItemDto? = null,
)

class AuthViewModel(
    private val authRepository: AuthRepository,
    activeMotoStore: ActiveMotoStorage,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        AuthUiState(
            session = authRepository.session.value,
            isLoadingProfile = authRepository.session.value != null,
            activeMoto = activeMotoStore.activeMoto.value.takeIf { authRepository.session.value != null },
        ),
    )
    val uiState = _uiState.asStateFlow()

    private var profileJob: Job? = null
    private var submitJob: Job? = null

    init {
        viewModelScope.launch {
            combine(authRepository.session, activeMotoStore.activeMoto) { session, moto -> session to moto }
                .collect { (session, moto) ->
                    _uiState.update {
                        it.copy(
                            session = session,
                            profile = it.profile?.takeIf { profile -> profile.id == session?.userId },
                            activeMoto = moto.takeIf { session != null },
                        )
                    }
                }
        }
        viewModelScope.launch {
            authRepository.session.map { it?.userId }.distinctUntilChanged().collect { id ->
                if (id == null) {
                    profileJob?.cancel()
                    _uiState.update { it.copy(profile = null, isLoadingProfile = false) }
                } else {
                    carregarPerfil()
                }
            }
        }
    }

    fun login(email: String, senha: String, onSuccess: () -> Unit) =
        autenticar(onSuccess) { authRepository.login(LoginRequest(email.trim(), senha)) }

    fun registerMotociclista(nome: String, email: String, senha: String, onSuccess: () -> Unit) =
        autenticar(onSuccess) {
            authRepository.registerMotociclista(RegisterMotociclistaRequest(nome.trim(), email.trim(), senha))
        }

    fun registerLojista(request: RegisterLojistaRequest, onSuccess: () -> Unit) =
        autenticar(onSuccess) { authRepository.registerLojista(request) }

    private fun autenticar(onSuccess: () -> Unit, request: suspend () -> ApiResult<AuthSession>) {
        if (_uiState.value.isSubmitting) return
        iniciarEnvio()
        submitJob = viewModelScope.launch {
            when (val result = request()) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, session = authRepository.session.value) }
                    onSuccess()
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = result.message)
                }
            }
        }
    }

    fun carregarPerfil() {
        val userId = authRepository.session.value?.userId ?: return
        profileJob?.cancel()
        _uiState.update { it.copy(isLoadingProfile = true, errorMessage = null) }
        profileJob = viewModelScope.launch {
            val result = authRepository.getProfile()
            if (authRepository.session.value?.userId != userId) return@launch
            when (result) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(profile = result.data, isLoadingProfile = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoadingProfile = false, errorMessage = result.message)
                }
            }
        }
    }

    fun atualizarPerfil(
        nome: String,
        email: String?,
        senhaAtual: String?,
        novaSenha: String?,
        onSuccess: () -> Unit,
    ) {
        val userId = authRepository.session.value?.userId ?: return
        if (_uiState.value.isSubmitting || _uiState.value.isLoadingProfile) return
        iniciarEnvio()
        val request = UpdateProfileRequest(
            nome = nome.trim(),
            email = email?.trim()?.takeIf(String::isNotBlank),
            senhaAtual = senhaAtual?.takeIf(String::isNotBlank),
            novaSenha = novaSenha?.takeIf(String::isNotBlank),
        )
        submitJob = viewModelScope.launch {
            val result = authRepository.updateProfile(request)
            if (authRepository.session.value?.userId != userId) {
                _uiState.update { it.copy(isSubmitting = false) }
                return@launch
            }
            when (result) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            session = authRepository.session.value,
                            profile = result.data,
                            isSubmitting = false,
                            feedbackMessage = "Perfil atualizado com sucesso.",
                        )
                    }
                    onSuccess()
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = result.message)
                }
            }
        }
    }

    fun excluirConta(senhaAtual: String, onSuccess: () -> Unit = {}) {
        val userId = authRepository.session.value?.userId ?: return
        if (_uiState.value.isSubmitting) return
        profileJob?.cancel()
        _uiState.update { it.copy(isLoadingProfile = false) }
        iniciarEnvio()
        submitJob = viewModelScope.launch {
            when (val result = authRepository.deleteAccount(senhaAtual)) {
                is ApiResult.Success -> {
                    profileJob?.cancel()
                    _uiState.value = AuthUiState(feedbackMessage = "Conta excluída com sucesso.")
                    onSuccess()
                }
                is ApiResult.Error -> {
                    if (authRepository.session.value?.userId != userId) {
                        _uiState.update { it.copy(isSubmitting = false) }
                    } else {
                        _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                    }
                }
            }
        }
    }

    fun logout() {
        submitJob?.cancel()
        profileJob?.cancel()
        authRepository.logout()
        _uiState.value = AuthUiState()
    }

    fun limparMensagens() {
        _uiState.update { it.copy(errorMessage = null, feedbackMessage = null) }
    }

    private fun iniciarEnvio() {
        _uiState.update { it.copy(isSubmitting = true, errorMessage = null, feedbackMessage = null) }
    }

    companion object {
        fun factory(authRepository: AuthRepository, activeMotoStore: ActiveMotoStorage): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { AuthViewModel(authRepository, activeMotoStore) }
            }
    }
}
