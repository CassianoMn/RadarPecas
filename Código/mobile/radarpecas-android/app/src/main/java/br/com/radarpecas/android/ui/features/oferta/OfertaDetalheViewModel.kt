package br.com.radarpecas.android.ui.features.oferta

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.radarpecas.android.core.data.OfertaRepository
import br.com.radarpecas.android.core.location.LocationStateHolder
import br.com.radarpecas.android.core.network.ApiResult
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.core.network.OfertaDetalheDto
import br.com.radarpecas.android.core.storage.ActiveMotoStorage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OfertaDetalheUiState(
    val oferta: OfertaDetalheDto? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val activeMoto: GaragemItemDto? = null,
    val compativelComMotoAtiva: Boolean = false,
    val feedbackMessage: String? = null,
)

class OfertaDetalheViewModel(
    private val estoqueId: String,
    private val ofertaRepository: OfertaRepository,
    activeMotoStore: ActiveMotoStorage,
    private val locationState: LocationStateHolder,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        OfertaDetalheUiState(activeMoto = activeMotoStore.activeMoto.value),
    )
    val uiState = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            activeMotoStore.activeMoto.collect { moto ->
                _uiState.update { state ->
                    state.copy(
                        activeMoto = moto,
                        compativelComMotoAtiva = state.oferta.compativelCom(moto),
                    )
                }
            }
        }
        carregarOferta()
    }

    fun carregarOferta() {
        if (loadJob?.isActive == true) return

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        loadJob = viewModelScope.launch {
            val point = locationState.currentPoint
            when (val result = ofertaRepository.obterDetalheOferta(estoqueId, point.latitude, point.longitude)) {
                is ApiResult.Success -> {
                    val oferta = result.data
                    _uiState.update { state ->
                        state.copy(
                            oferta = oferta,
                            isLoading = false,
                            compativelComMotoAtiva = oferta.compativelCom(state.activeMoto),
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun registrarCliqueAssincrono() {
        viewModelScope.launch { ofertaRepository.registrarClique(estoqueId) }
    }

    fun mostrarFeedback(message: String) {
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    fun consumirFeedback(message: String) {
        _uiState.update { state ->
            if (state.feedbackMessage == message) state.copy(feedbackMessage = null) else state
        }
    }

    companion object {
        fun factory(
            estoqueId: String,
            ofertaRepository: OfertaRepository,
            activeMotoStore: ActiveMotoStorage,
            locationState: LocationStateHolder,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { OfertaDetalheViewModel(estoqueId, ofertaRepository, activeMotoStore, locationState) }
        }
    }
}

private fun OfertaDetalheDto?.compativelCom(moto: GaragemItemDto?): Boolean {
    if (this == null || moto == null) return false
    return compatibilidades.any { c ->
        c.id == moto.modeloMotoId &&
            (c.anoInicio == null || moto.anoFabricacao >= c.anoInicio) &&
            (c.anoFim == null || moto.anoFabricacao <= c.anoFim)
    }
}
