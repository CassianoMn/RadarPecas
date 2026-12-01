package br.com.radarpecas.android.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val label: String = "Itabaiana - SE",
)

/**
 * Abstração de geolocalização nativa via FusedLocationProviderClient.
 * Coordenadas permanecem apenas em memória/requisição ativa (em conformidade com docs/lgpd.md).
 */
class LocationProvider(private val context: Context) {

    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(context) }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocationOrNull(): GeoPoint? {
        if (!hasLocationPermission()) return null

        val last = runCatching { fusedClient.lastLocation.await() }.getOrNull()
        if (last != null) {
            return GeoPoint(last.latitude, last.longitude, "Minha localização")
        }

        val tokenSource = CancellationTokenSource()
        val current = runCatching {
            fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, tokenSource.token).await()
        }.getOrNull()

        return current?.let { GeoPoint(it.latitude, it.longitude, "Minha localização") }
    }

    companion object {
        // Polo regional padrão do RadarPeças (Itabaiana/SE)
        val ITABAIANA_SE = GeoPoint(
            latitude = -10.6850,
            longitude = -37.4252,
            label = "Itabaiana - SE",
        )
    }
}
