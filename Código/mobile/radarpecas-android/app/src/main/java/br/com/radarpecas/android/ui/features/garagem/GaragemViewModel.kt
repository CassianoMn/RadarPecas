package br.com.radarpecas.android.ui.features.garagem

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.radarpecas.android.core.data.AuthRepository
import br.com.radarpecas.android.core.data.GaragemRepository
import br.com.radarpecas.android.core.network.AddGaragemMotoRequest
import br.com.radarpecas.android.core.network.ApiResult
import br.com.radarpecas.android.core.network.CreateModeloMotoRequest
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.core.network.ModeloMotoDto
import br.com.radarpecas.android.core.network.UpdateGaragemMotoRequest
import br.com.radarpecas.android.core.storage.ActiveMotoStorage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GaragemUiState(
    val isAuthenticated: Boolean = false,
    val motos: List<GaragemItemDto> = emptyList(),
    val activeMoto: GaragemItemDto? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val deletingId: String? = null,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
    val marcas: List<String> = emptyList(),
    val modelos: List<ModeloMotoDto> = emptyList(),
    val isLoadingModelos: Boolean = false,
    val formError: String? = null,
)

class GaragemViewModel(
    private val garagemRepository: GaragemRepository,
    private val authRepository: AuthRepository,
    private val activeMotoStore: ActiveMotoStorage,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        GaragemUiState(
            isAuthenticated = authRepository.session.value != null,
            activeMoto = activeMotoStore.activeMoto.value.takeIf { authRepository.session.value != null },
            isLoading = authRepository.session.value != null,
        ),
    )
    val uiState = _uiState.asStateFlow()

    private var userId = authRepository.session.value?.userId
    private var garagemJob: Job? = null
    private var mutationJob: Job? = null
    private var marcasJob: Job? = null
    private var modelosJob: Job? = null

    init {
        viewModelScope.launch {
            authRepository.session.map { it?.userId }.distinctUntilChanged().collect { id ->
                if (userId != id) {
                    garagemJob?.cancel()
                    mutationJob?.cancel()
                    marcasJob?.cancel()
                    modelosJob?.cancel()
                    userId = id
                    _uiState.value = GaragemUiState(
                        isAuthenticated = id != null,
                        activeMoto = activeMotoStore.activeMoto.value.takeIf { id != null },
                        isLoading = id != null,
                    )
                }
                if (id != null) carregarGaragem()
            }
        }
        viewModelScope.launch {
            activeMotoStore.activeMoto.collect { moto ->
                _uiState.update { it.copy(activeMoto = moto.takeIf { contaAtual() != null }) }
            }
        }
    }

    private fun contaAtual(): String? = userId?.takeIf { it == authRepository.session.value?.userId }

    fun carregarGaragem() {
        val id = contaAtual() ?: return
        if (garagemJob?.isActive == true || mutationJob?.isActive == true) return
        garagemJob = viewModelScope.launch { recarregarGaragem(id) }
    }

    private suspend fun recarregarGaragem(id: String) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        val result = garagemRepository.listarGaragem()
        if (contaAtual() != id) return
        when (result) {
            is ApiResult.Success -> {
                val ativa = activeMotoStore.activeMoto.value
                val atualizada = result.data.firstOrNull { it.id == ativa?.id }
                if (atualizada != ativa) activeMotoStore.setActiveMoto(atualizada)
                _uiState.update { it.copy(motos = result.data, activeMoto = atualizada, isLoading = false) }
            }
            is ApiResult.Error -> _uiState.update {
                it.copy(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun selecionarMotoAtiva(moto: GaragemItemDto) {
        if (contaAtual() == null) return
        val atual = obterMotoLocal(moto.id) ?: return
        if (_uiState.value.deletingId == atual.id) return
        activeMotoStore.setActiveMoto(atual)
        _uiState.update { it.copy(activeMoto = atual, feedbackMessage = "Moto ativa atualizada.") }
    }

    fun removerMoto(id: String) {
        val conta = contaAtual() ?: return
        if (mutationJob?.isActive == true) return
        garagemJob?.cancel()
        _uiState.update { it.copy(deletingId = id, isLoading = false, errorMessage = null) }
        mutationJob = viewModelScope.launch {
            val result = garagemRepository.removerMoto(id)
            if (contaAtual() != conta) return@launch
            when (result) {
                is ApiResult.Success -> {
                    if (activeMotoStore.activeMoto.value?.id == id) activeMotoStore.clear()
                    _uiState.update {
                        it.copy(
                            motos = it.motos.filterNot { moto -> moto.id == id },
                            activeMoto = activeMotoStore.activeMoto.value,
                            deletingId = null,
                            feedbackMessage = "Moto removida da garagem.",
                        )
                    }
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(deletingId = null, errorMessage = result.message)
                }
            }
        }
    }

    fun carregarMarcas() {
        if (marcasJob?.isActive == true) return
        marcasJob = viewModelScope.launch {
            val marcas = when (val result = garagemRepository.listarMarcas()) {
                is ApiResult.Success -> result.data.filter(String::isNotBlank).distinct()
                is ApiResult.Error -> emptyList()
            }
            _uiState.update { it.copy(marcas = marcas.ifEmpty { marcasPadrao }) }
        }
    }

    fun carregarModelos(marca: String) {
        modelosJob?.cancel()
        _uiState.update {
            it.copy(modelos = emptyList(), isLoadingModelos = marca.isNotBlank(), formError = null)
        }
        if (marca.isBlank()) return
        modelosJob = viewModelScope.launch {
            when (val result = garagemRepository.listarModelos(marca = marca)) {
                is ApiResult.Success -> _uiState.update { it.copy(modelos = result.data, isLoadingModelos = false) }
                is ApiResult.Error -> _uiState.update { it.copy(isLoadingModelos = false, formError = result.message) }
            }
        }
    }

    fun salvarNovaMoto(
        marcaSelecionada: String,
        novaMarca: String,
        modeloIdSelecionado: Int?,
        novoModelo: String,
        anoFabricacao: Int,
        apelido: String?,
        fotoDataUri: String?,
        onSuccess: () -> Unit,
    ) = salvarMoto(nova = true, onSuccess = onSuccess) {
        val modeloId = modeloIdSelecionado ?: when (
            val result = garagemRepository.criarModelo(
                CreateModeloMotoRequest(
                    marca = novaMarca.trim().ifBlank { marcaSelecionada.trim() },
                    modelo = novoModelo.trim(),
                    anoInicio = anoFabricacao,
                    anoFim = anoFabricacao,
                ),
            )
        ) {
            is ApiResult.Success -> result.data.id
            is ApiResult.Error -> return@salvarMoto result
        }
        garagemRepository.adicionarMoto(
            AddGaragemMotoRequest(
                modeloMotoId = modeloId,
                anoFabricacao = anoFabricacao,
                apelido = apelido?.trim()?.takeIf(String::isNotBlank),
                fotoMotoUrl = fotoDataUri,
            ),
        )
    }

    fun atualizarMotoExistente(
        id: String,
        anoFabricacao: Int,
        apelido: String?,
        fotoDataUri: String?,
        onSuccess: () -> Unit,
    ) = salvarMoto(nova = false, onSuccess = onSuccess) {
        garagemRepository.atualizarMoto(
            id,
            UpdateGaragemMotoRequest(
                anoFabricacao = anoFabricacao,
                apelido = apelido?.trim()?.takeIf(String::isNotBlank),
                fotoMotoUrl = fotoDataUri,
            ),
        )
    }

    private fun salvarMoto(
        nova: Boolean,
        onSuccess: () -> Unit,
        salvar: suspend () -> ApiResult<GaragemItemDto>,
    ) {
        val conta = contaAtual() ?: return
        if (mutationJob?.isActive == true) return
        garagemJob?.cancel()
        _uiState.update { it.copy(isSaving = true, isLoading = false, formError = null) }
        mutationJob = viewModelScope.launch {
            val result = salvar()
            if (contaAtual() != conta) return@launch
            when (result) {
                is ApiResult.Success -> {
                    val moto = result.data
                    if (nova || activeMotoStore.activeMoto.value?.id == moto.id) {
                        activeMotoStore.setActiveMoto(moto)
                    }
                    _uiState.update {
                        val motos = if (nova) {
                            listOf(moto) + it.motos.filterNot { item -> item.id == moto.id }
                        } else {
                            it.motos.map { item -> if (item.id == moto.id) moto else item }
                        }
                        it.copy(
                            motos = motos,
                            activeMoto = activeMotoStore.activeMoto.value,
                            feedbackMessage = if (nova) "Moto adicionada e selecionada como ativa." else "Moto atualizada.",
                        )
                    }
                    if (nova) recarregarGaragem(conta)
                    if (contaAtual() != conta) return@launch
                    _uiState.update { it.copy(isSaving = false) }
                    onSuccess()
                }
                is ApiResult.Error -> _uiState.update { it.copy(isSaving = false, formError = result.message) }
            }
        }
    }

    fun obterMotoLocal(id: String): GaragemItemDto? = _uiState.value.motos.firstOrNull { it.id == id }

    fun limparErroFormulario() {
        _uiState.update { it.copy(formError = null) }
    }

    fun consumirFeedback(mensagem: String) {
        _uiState.update { if (it.feedbackMessage == mensagem) it.copy(feedbackMessage = null) else it }
    }

    companion object {
        private val marcasPadrao = listOf(
            "Honda", "Yamaha", "Suzuki", "Kawasaki", "Shineray", "Haojue", "Dafra",
            "Royal Enfield", "BMW", "Triumph", "Bajaj", "Ducati",
        )

        fun factory(
            garagemRepository: GaragemRepository,
            authRepository: AuthRepository,
            activeMotoStore: ActiveMotoStorage,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { GaragemViewModel(garagemRepository, authRepository, activeMotoStore) }
        }
    }
}
