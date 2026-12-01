package br.com.radarpecas.android.ui.features.mapa

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import br.com.radarpecas.android.core.data.LojaRepository
import br.com.radarpecas.android.core.location.ActiveLocationState
import br.com.radarpecas.android.core.location.GeoPoint
import br.com.radarpecas.android.core.location.LocationStateHolder
import br.com.radarpecas.android.core.network.ApiResult
import br.com.radarpecas.android.core.network.LocalizacaoSugestaoDto
import br.com.radarpecas.android.core.network.LojaDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MapaViewMode {
    MAPA,
    LISTA,
}

data class MapaUiState(
    val lojas: List<LojaDto> = emptyList(),
    val lojasFiltradas: List<LojaDto> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val buscaTexto: String = "",
    val raioKm: Double? = 30.0,
    val selectedLoja: LojaDto? = null,
    val viewMode: MapaViewMode = MapaViewMode.MAPA,
    val location: ActiveLocationState = ActiveLocationState(),
    val enderecoDialogAberto: Boolean = false,
    val enderecoQuery: String = "",
    val sugestoes: List<LocalizacaoSugestaoDto> = emptyList(),
    val carregandoSugestoes: Boolean = false,
    val erroSugestoes: String? = null,
)

class MapaViewModel(
    private val lojaRepository: LojaRepository,
    private val locationState: LocationStateHolder,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MapaUiState(location = locationState.state.value))
    val uiState: StateFlow<MapaUiState> = _uiState.asStateFlow()

    private var geocodeJob: Job? = null
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            var lastPoint: GeoPoint? = null
            locationState.state.collect { locState ->
                _uiState.update { it.copy(location = locState) }
                if (lastPoint == null || lastPoint != locState.point) {
                    lastPoint = locState.point
                    carregarLojas()
                }
            }
        }
    }

    fun carregarLojas() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val point = locationState.currentPoint
            val raio = _uiState.value.raioKm
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            when (val result = lojaRepository.listarLojas(point.latitude, point.longitude, raio)) {
                is ApiResult.Success -> {
                    val ordenadas = result.data.sortedBy { it.distanciaKm ?: Double.MAX_VALUE }
                    _uiState.update { current ->
                        val filtradas = filtrarLocalmente(ordenadas, current.buscaTexto)
                        val selectedStillPresent = current.selectedLoja?.let { sel ->
                            filtradas.firstOrNull { it.id == sel.id }
                        }
                        current.copy(
                            lojas = ordenadas,
                            lojasFiltradas = filtradas,
                            selectedLoja = selectedStillPresent,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun onBuscaTextoChange(texto: String) {
        _uiState.update { current ->
            val filtradas = filtrarLocalmente(current.lojas, texto)
            current.copy(
                buscaTexto = texto,
                lojasFiltradas = filtradas,
            )
        }
    }

    fun onRaioSelected(raioKm: Double?) {
        if (_uiState.value.raioKm == raioKm) return
        _uiState.update { it.copy(raioKm = raioKm, selectedLoja = null) }
        carregarLojas()
    }

    fun onViewModeChange(mode: MapaViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun onSelectLojaById(lojaId: String) {
        val loja = _uiState.value.lojasFiltradas.firstOrNull { it.id == lojaId }
            ?: _uiState.value.lojas.firstOrNull { it.id == lojaId }
        _uiState.update { it.copy(selectedLoja = loja) }
    }

    fun onDismissLojaSheet() {
        _uiState.update { it.copy(selectedLoja = null) }
    }

    fun usarGpsAtual() {
        viewModelScope.launch {
            locationState.refreshGps()
        }
    }

    fun abrirSeletorEndereco() {
        _uiState.update {
            it.copy(
                enderecoDialogAberto = true,
                enderecoQuery = "",
                sugestoes = emptyList(),
                erroSugestoes = null,
            )
        }
    }

    fun fecharSeletorEndereco() {
        geocodeJob?.cancel()
        _uiState.update { it.copy(enderecoDialogAberto = false) }
    }

    fun onEnderecoQueryChange(query: String) {
        _uiState.update { it.copy(enderecoQuery = query, erroSugestoes = null) }
        geocodeJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _uiState.update { it.copy(sugestoes = emptyList(), carregandoSugestoes = false) }
            return
        }
        geocodeJob = viewModelScope.launch {
            delay(350)
            _uiState.update { it.copy(carregandoSugestoes = true, erroSugestoes = null) }
            when (val result = lojaRepository.sugerirEnderecos(trimmed, limite = 8)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(sugestoes = result.data, carregandoSugestoes = false, erroSugestoes = null)
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(sugestoes = emptyList(), carregandoSugestoes = false, erroSugestoes = result.message)
                    }
                }
            }
        }
    }

    fun selecionarSugestao(sugestao: LocalizacaoSugestaoDto) {
        val label = sugestao.nomeFormatadoPadrao?.takeIf(String::isNotBlank)
            ?: sugestao.titulo.takeIf(String::isNotBlank)
            ?: sugestao.displayName
        locationState.selectManualLocation(
            latitude = sugestao.latitude,
            longitude = sugestao.longitude,
            label = label,
        )
        fecharSeletorEndereco()
    }

    fun resetarLocalizacaoPadrao() {
        locationState.resetToDefault()
        fecharSeletorEndereco()
    }

    private fun filtrarLocalmente(lojas: List<LojaDto>, query: String): List<LojaDto> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return lojas
        return lojas.filter { loja ->
            loja.nomeFantasia.lowercase().contains(q) ||
                loja.enderecoCompleto.lowercase().contains(q)
        }
    }

    companion object {
        val RAIO_OPCOES: List<Pair<String, Double?>> = listOf(
            "5 km" to 5.0,
            "15 km" to 15.0,
            "30 km" to 30.0,
            "50 km" to 50.0,
            "Todos" to null,
        )

        fun factory(
            lojaRepository: LojaRepository,
            locationState: LocationStateHolder,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MapaViewModel(lojaRepository, locationState) as T
        }
    }
}
