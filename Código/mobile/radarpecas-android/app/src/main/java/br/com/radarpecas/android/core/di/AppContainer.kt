package br.com.radarpecas.android.core.di

import android.content.Context
import br.com.radarpecas.android.core.auth.SecureSessionStore
import br.com.radarpecas.android.core.data.AuthRepository
import br.com.radarpecas.android.core.data.GaragemRepository
import br.com.radarpecas.android.core.data.LojaRepository
import br.com.radarpecas.android.core.data.LojistaRepository
import br.com.radarpecas.android.core.data.OfertaRepository
import br.com.radarpecas.android.core.location.LocationProvider
import br.com.radarpecas.android.core.location.LocationStateHolder
import br.com.radarpecas.android.core.network.NetworkModule
import br.com.radarpecas.android.core.network.RadarPecasApi
import br.com.radarpecas.android.core.storage.ActiveMotoStore
import br.com.radarpecas.android.core.storage.OnboardingStore

/**
 * Contêiner leve de dependências do aplicativo (sem overhead de codegen DI).
 */
class AppContainer(context: Context) {
    val sessionStore: SecureSessionStore = SecureSessionStore(context)
    val activeMotoStore: ActiveMotoStore = ActiveMotoStore(context)
    val onboardingStore: OnboardingStore = OnboardingStore(context)
    val locationProvider: LocationProvider = LocationProvider(context)
    val locationState: LocationStateHolder = LocationStateHolder(locationProvider)

    private var onSessionExpiredCallback: () -> Unit = {}

    val api: RadarPecasApi = NetworkModule.createApi(
        sessionStore = sessionStore,
        onSessionCleared = { onSessionExpiredCallback() },
    )

    val authRepository: AuthRepository = AuthRepository(
        api = api,
        sessionStore = sessionStore,
        activeMotoStore = activeMotoStore,
    ).also { repo ->
        onSessionExpiredCallback = { repo.logout() }
    }

    val lojaRepository: LojaRepository = LojaRepository(api)
    val lojistaRepository: LojistaRepository = LojistaRepository(api)
    val ofertaRepository: OfertaRepository = OfertaRepository(api)
    val garagemRepository: GaragemRepository = GaragemRepository(api)
}
