package br.com.radarpecas.android

import android.app.Application
import br.com.radarpecas.android.core.auth.SecureSessionStore
import br.com.radarpecas.android.core.location.LocationProvider
import br.com.radarpecas.android.core.network.NetworkModule
import br.com.radarpecas.android.core.network.RadarPecasApi
import org.maplibre.android.MapLibre

class RadarPecasApp : Application() {

    lateinit var sessionStore: SecureSessionStore
        private set

    lateinit var api: RadarPecasApi
        private set

    lateinit var locationProvider: LocationProvider
        private set

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        sessionStore = SecureSessionStore(this)
        api = NetworkModule.createApi(sessionStore)
        locationProvider = LocationProvider(this)
    }
}
