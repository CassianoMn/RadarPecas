package br.com.radarpecas.android.ui.features.loja

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import br.com.radarpecas.android.core.data.AuthRepository
import br.com.radarpecas.android.core.data.LojaRepository
import br.com.radarpecas.android.core.location.LocationStateHolder
import br.com.radarpecas.android.core.network.ApiResult
import br.com.radarpecas.android.core.network.AvaliacoesResumoDto
import br.com.radarpecas.android.core.network.EstoqueItemDto
import br.com.radarpecas.android.core.network.LojaDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LojaDetalheUiState(
    val loja: LojaDto? = null,
    val isLoadingLoja: Boolean = true,
    val errorMessage: String? = null,
    val estoque: List<EstoqueItemDto> = emptyList(),
    val isLoadingEstoque: Boolean = false,
    val isLoadingMaisEstoque: Boolean = false,
    val estoquePage: Int = 1,
    val hasNextEstoquePage: Boolean = false,
    val totalEstoque: Int = 0,
    val buscaEstoque: String = "",
    val apenasPromocao: Boolean = false,
    val avaliacoesResumo: AvaliacoesResumoDto? = null,
    val isLoadingAvaliacoes: Boolean = false,
    val isAuthenticated: Boolean = false,
    val avaliacaoDialogAberto: Boolean = false,
    val enviandoAvaliacao: Boolean = false,
    val erroAvaliacao: String? = null,
    val feedbackMensagem: String? = null,
)

class LojaDetalheViewModel(
    private val lojaId: String,
    private val lojaRepository: LojaRepository,
    private val authRepository: AuthRepository,
    private val locationState: LocationStateHolder,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LojaDetalheUiState(isAuthenticated = authRepository.session.value != null),
    )
    val uiState: StateFlow<LojaDetalheUiState> = _uiState.asStateFlow()

    private var estoqueSearchJob: Job? = null

    init {
        viewModelScope.launch {
            authRepository.session.collect { session ->
                _uiState.update { it.copy(isAuthenticated = session != null) }
            }
        }
        carregarTudo()
    }

    fun carregarTudo() {
        carregarLoja()
        carregarEstoque(reset = true)
        carregarAvaliacoes()
    }

    private fun carregarLoja() {
        viewModelScope.launch {
            val point = locationState.currentPoint
            _uiState.update { it.copy(isLoadingLoja = true, errorMessage = null) }
            when (val result = lojaRepository.obterLoja(lojaId, point.latitude, point.longitude)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(loja = result.data, isLoadingLoja = false, errorMessage = null) }
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isLoadingLoja = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun onBuscaEstoqueChange(texto: String) {
        _uiState.update { it.copy(buscaEstoque = texto) }
        estoqueSearchJob?.cancel()
        estoqueSearchJob = viewModelScope.launch {
            delay(350)
            carregarEstoque(reset = true)
        }
    }

    fun onToggleApenasPromocao() {
        _uiState.update { it.copy(apenasPromocao = !it.apenasPromocao) }
        carregarEstoque(reset = true)
    }

    fun carregarEstoque(reset: Boolean) {
        val current = _uiState.value
        val nextPage = if (reset) 1 else current.estoquePage + 1
        if (!reset && (current.isLoadingMaisEstoque || !current.hasNextEstoquePage)) return

        viewModelScope.launch {
            _uiState.update {
                if (reset) it.copy(isLoadingEstoque = true) else it.copy(isLoadingMaisEstoque = true)
            }
            val result = lojaRepository.listarEstoqueLoja(
                lojaId = lojaId,
                busca = _uiState.value.buscaEstoque.trim().takeIf(String::isNotBlank),
                apenasPromocao = if (_uiState.value.apenasPromocao) true else null,
                page = nextPage,
                pageSize = 12,
            )
            when (result) {
                is ApiResult.Success -> {
                    val paged = result.data
                    _uiState.update { state ->
                        state.copy(
                            estoque = if (reset) paged.items else state.estoque + paged.items,
                            estoquePage = paged.page,
                            hasNextEstoquePage = paged.hasNextPage,
                            totalEstoque = paged.totalCount,
                            isLoadingEstoque = false,
                            isLoadingMaisEstoque = false,
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingEstoque = false,
                            isLoadingMaisEstoque = false,
                            feedbackMensagem = result.message,
                        )
                    }
                }
            }
        }
    }

    fun carregarAvaliacoes() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAvaliacoes = true) }
            when (val result = lojaRepository.obterAvaliacoes(lojaId)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(avaliacoesResumo = result.data, isLoadingAvaliacoes = false) }
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isLoadingAvaliacoes = false) }
                }
            }
        }
    }

    fun abrirDialogAvaliacao() {
        _uiState.update { it.copy(avaliacaoDialogAberto = true, erroAvaliacao = null) }
    }

    fun fecharDialogAvaliacao() {
        _uiState.update { it.copy(avaliacaoDialogAberto = false, erroAvaliacao = null) }
    }

    fun enviarAvaliacao(nota: Int, comentario: String?, recomenda: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(enviandoAvaliacao = true, erroAvaliacao = null) }
            when (val result = lojaRepository.avaliarLoja(lojaId, nota, comentario, recomenda)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            enviandoAvaliacao = false,
                            avaliacaoDialogAberto = false,
                            feedbackMensagem = "Avaliação registrada com sucesso!",
                        )
                    }
                    carregarLoja()
                    carregarAvaliacoes()
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(enviandoAvaliacao = false, erroAvaliacao = result.message) }
                }
            }
        }
    }

    fun consumirFeedback() {
        _uiState.update { it.copy(feedbackMensagem = null) }
    }

    companion object {
        fun factory(
            lojaId: String,
            lojaRepository: LojaRepository,
            authRepository: AuthRepository,
            locationState: LocationStateHolder,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                LojaDetalheViewModel(lojaId, lojaRepository, authRepository, locationState) as T
        }
    }
}
