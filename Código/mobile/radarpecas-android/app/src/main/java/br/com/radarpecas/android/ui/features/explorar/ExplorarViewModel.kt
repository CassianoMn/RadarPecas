package br.com.radarpecas.android.ui.features.explorar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.radarpecas.android.core.data.OfertaRepository
import br.com.radarpecas.android.core.location.GeoPoint
import br.com.radarpecas.android.core.location.LocationStateHolder
import br.com.radarpecas.android.core.network.ApiResult
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.core.network.OfertaBuscaItemDto
import br.com.radarpecas.android.core.storage.ActiveMotoStorage
import br.com.radarpecas.android.core.util.parseDecimalInput
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val PAGE_SIZE = 12
private const val DEBOUNCE_MS = 350L
private const val ORDENACAO_PADRAO = "recomendados"

data class ExplorarUiState(
    val ofertas: List<OfertaBuscaItemDto> = emptyList(),
    val totalCount: Int = 0,
    val page: Int = 1,
    val hasNextPage: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val termo: String = "",
    val categoriaSelecionada: String? = null,
    val categorias: List<String> = emptyList(),
    val apenasPromocoes: Boolean = false,
    val precoMaximoTexto: String = "",
    val ordenacao: String = ORDENACAO_PADRAO,
    val raioKm: Double? = null,
    val activeMoto: GaragemItemDto? = null,
    val filtrarPorMotoAtiva: Boolean = activeMoto != null,
    val locationLabel: String = "",
)

class ExplorarViewModel(
    private val ofertaRepository: OfertaRepository,
    activeMotoStore: ActiveMotoStorage,
    locationState: LocationStateHolder,
) : ViewModel() {
    private var pontoBusca = locationState.currentPoint
    private val _uiState = MutableStateFlow(
        ExplorarUiState(
            activeMoto = activeMotoStore.activeMoto.value,
            locationLabel = pontoBusca.label,
        ),
    )
    val uiState = _uiState.asStateFlow()

    private var buscaJob: Job? = null

    init {
        viewModelScope.launch {
            val pontos = locationState.state.map { it.point }.distinctUntilChanged()
            combine(activeMotoStore.activeMoto, pontos) { moto, ponto -> moto to ponto }
                .collect { (moto, ponto) ->
                    pontoBusca = ponto
                    _uiState.update { state ->
                        state.copy(
                            activeMoto = moto,
                            filtrarPorMotoAtiva = when {
                                moto == null -> false
                                moto.id != state.activeMoto?.id -> true
                                else -> state.filtrarPorMotoAtiva
                            },
                            locationLabel = ponto.label,
                        )
                    }
                    buscarPrimeiraPagina()
                }
        }
        viewModelScope.launch {
            val result = ofertaRepository.listarCategorias()
            if (result is ApiResult.Success) {
                val categorias = result.data.filter(String::isNotBlank).distinct()
                _uiState.update { it.copy(categorias = categorias) }
            }
        }
    }

    fun onTermoChange(termo: String) {
        _uiState.update { it.copy(termo = termo) }
        buscarPrimeiraPagina(atrasoMs = DEBOUNCE_MS)
    }

    fun onPrecoMaximoChange(texto: String) {
        _uiState.update { it.copy(precoMaximoTexto = texto) }
        buscarPrimeiraPagina(atrasoMs = DEBOUNCE_MS)
    }

    fun onCategoriaClick(categoria: String) {
        _uiState.update { state ->
            state.copy(categoriaSelecionada = categoria.takeUnless { it == state.categoriaSelecionada })
        }
        buscarPrimeiraPagina()
    }

    fun onPromocoesClick() {
        _uiState.update { it.copy(apenasPromocoes = !it.apenasPromocoes) }
        buscarPrimeiraPagina()
    }

    fun onOrdenacaoSelected(ordenacao: String) {
        if (_uiState.value.ordenacao == ordenacao) return
        _uiState.update { it.copy(ordenacao = ordenacao) }
        buscarPrimeiraPagina()
    }

    fun onRaioSelected(raioKm: Double?) {
        if (_uiState.value.raioKm == raioKm) return
        _uiState.update { it.copy(raioKm = raioKm) }
        buscarPrimeiraPagina()
    }

    fun onFiltroMotoClick() {
        if (_uiState.value.activeMoto == null) return
        _uiState.update { it.copy(filtrarPorMotoAtiva = !it.filtrarPorMotoAtiva) }
        buscarPrimeiraPagina()
    }

    fun limparFiltros() {
        _uiState.update {
            it.copy(
                termo = "",
                categoriaSelecionada = null,
                apenasPromocoes = false,
                precoMaximoTexto = "",
                ordenacao = ORDENACAO_PADRAO,
                raioKm = null,
                filtrarPorMotoAtiva = false,
            )
        }
        buscarPrimeiraPagina()
    }

    fun recarregar() = buscarPrimeiraPagina()

    fun carregarMais() {
        val state = _uiState.value
        if (!state.hasNextPage || state.isLoading || state.isLoadingMore) return

        _uiState.update { it.copy(isLoadingMore = true, errorMessage = null) }
        buscaJob = viewModelScope.launch {
            buscarPagina(state, pontoBusca, page = state.page + 1)
        }
    }

    private fun buscarPrimeiraPagina(atrasoMs: Long = 0) {
        buscaJob?.cancel()
        _uiState.update {
            it.copy(
                ofertas = emptyList(),
                totalCount = 0,
                page = 1,
                hasNextPage = false,
                isLoading = true,
                isLoadingMore = false,
                errorMessage = null,
            )
        }
        buscaJob = viewModelScope.launch {
            if (atrasoMs > 0) delay(atrasoMs)
            buscarPagina(_uiState.value, pontoBusca, page = 1)
        }
    }

    private suspend fun buscarPagina(filtros: ExplorarUiState, location: GeoPoint, page: Int) {
        val moto = filtros.activeMoto.takeIf { filtros.filtrarPorMotoAtiva }
        val result = ofertaRepository.buscarOfertas(
            termo = filtros.termo.trim().takeIf(String::isNotBlank),
            categoria = filtros.categoriaSelecionada,
            apenasPromocoes = filtros.apenasPromocoes,
            apenasEmEstoque = true,
            precoMaximo = parsePrecoMaximo(filtros.precoMaximoTexto),
            garagemVirtualId = moto?.id,
            modeloMotoId = moto?.modeloMotoId,
            anoFabricacao = moto?.anoFabricacao,
            userLatitude = location.latitude,
            userLongitude = location.longitude,
            raioKm = filtros.raioKm,
            ordenacao = filtros.ordenacao,
            page = page,
            pageSize = PAGE_SIZE,
        )
        currentCoroutineContext().ensureActive()
        when (result) {
            is ApiResult.Success -> {
                val pagina = result.data.ofertas
                _uiState.update { state ->
                    state.copy(
                        ofertas = (state.ofertas + pagina.items).distinctBy { it.estoqueId },
                        totalCount = pagina.totalCount,
                        page = pagina.page,
                        hasNextPage = pagina.hasNextPage,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
            }
            is ApiResult.Error -> {
                _uiState.update {
                    it.copy(isLoading = false, isLoadingMore = false, errorMessage = result.message)
                }
            }
        }
    }

    companion object {
        fun factory(
            ofertaRepository: OfertaRepository,
            activeMotoStore: ActiveMotoStorage,
            locationState: LocationStateHolder,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ExplorarViewModel(ofertaRepository, activeMotoStore, locationState) }
        }
    }
}

internal fun parsePrecoMaximo(texto: String): Double? =
    parseDecimalInput(texto)?.takeIf { it in 0.0..9_999_999.0 }
