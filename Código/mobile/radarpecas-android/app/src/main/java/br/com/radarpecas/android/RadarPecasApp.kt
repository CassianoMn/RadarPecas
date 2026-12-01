package br.com.radarpecas.android

import android.app.Application
import br.com.radarpecas.android.core.di.AppContainer
import org.maplibre.android.MapLibre

class RadarPecasApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        container = AppContainer(this)
    }
}
