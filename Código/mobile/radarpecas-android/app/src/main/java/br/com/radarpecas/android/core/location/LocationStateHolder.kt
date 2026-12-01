package br.com.radarpecas.android.core.location

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Estado reativo de localização compartilhado entre Mapa, Explorar e Detalhes.
 * Em conformidade com docs/lgpd.md, coordenadas do GPS ficam somente em memória.
 */
data class ActiveLocationState(
    val point: GeoPoint = LocationProvider.ITABAIANA_SE,
    val isGps: Boolean = false,
    val isLocating: Boolean = false,
    val statusMessage: String? = null,
)

class LocationStateHolder(
    private val locationProvider: LocationProvider? = null,
) {
    private val mutableState = MutableStateFlow(ActiveLocationState())
    val state: StateFlow<ActiveLocationState> = mutableState.asStateFlow()

    val currentPoint: GeoPoint
        get() = mutableState.value.point

    fun hasLocationPermission(): Boolean = locationProvider?.hasLocationPermission() == true

    suspend fun refreshGps(): Boolean {
        val provider = locationProvider ?: return false
        mutableState.value = mutableState.value.copy(isLocating = true, statusMessage = null)
        val detected = provider.getCurrentLocationOrNull()
        return if (detected != null) {
            mutableState.value = ActiveLocationState(
                point = detected,
                isGps = true,
                isLocating = false,
                statusMessage = null,
            )
            true
        } else {
            mutableState.value = mutableState.value.copy(
                isLocating = false,
                statusMessage = "GPS indisponível no momento. Usando ${mutableState.value.point.label}.",
            )
            false
        }
    }

    fun selectManualLocation(latitude: Double, longitude: Double, label: String) {
        mutableState.value = ActiveLocationState(
            point = GeoPoint(latitude = latitude, longitude = longitude, label = label),
            isGps = false,
            isLocating = false,
            statusMessage = null,
        )
    }

    fun resetToDefault() {
        mutableState.value = ActiveLocationState(
            point = LocationProvider.ITABAIANA_SE,
            isGps = false,
            isLocating = false,
            statusMessage = null,
        )
    }

    fun clearStatusMessage() {
        mutableState.value = mutableState.value.copy(statusMessage = null)
    }
}
