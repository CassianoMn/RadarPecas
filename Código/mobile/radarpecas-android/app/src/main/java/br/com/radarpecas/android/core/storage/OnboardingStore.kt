package br.com.radarpecas.android.core.storage

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface OnboardingStorage {
    val hasSeenWelcome: StateFlow<Boolean>
    fun markWelcomeSeen()
    fun resetWelcome()
}

/**
 * Persiste localmente se o usuário já passou pela tela inicial de boas-vindas.
 */
class OnboardingStore(context: Context) : OnboardingStorage {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutableSeen = MutableStateFlow(prefs.getBoolean(KEY_WELCOME_SEEN, false))
    override val hasSeenWelcome: StateFlow<Boolean> = mutableSeen.asStateFlow()

    @Synchronized
    override fun markWelcomeSeen() {
        prefs.edit().putBoolean(KEY_WELCOME_SEEN, true).apply()
        mutableSeen.value = true
    }

    @Synchronized
    override fun resetWelcome() {
        prefs.edit().putBoolean(KEY_WELCOME_SEEN, false).apply()
        mutableSeen.value = false
    }

    private companion object {
        const val PREFS_NAME = "radarpecas_onboarding"
        const val KEY_WELCOME_SEEN = "welcome_seen"
    }
}
