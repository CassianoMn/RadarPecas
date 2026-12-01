package br.com.radarpecas.android.core.storage

import android.content.Context
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.core.network.NetworkModule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException

interface ActiveMotoStorage {
    val activeMoto: StateFlow<GaragemItemDto?>
    fun setActiveMoto(moto: GaragemItemDto?)
    fun clear() = setActiveMoto(null)
}

class ActiveMotoStore(context: Context) : ActiveMotoStorage {
    private val prefs = context.getSharedPreferences("radarpecas_garagem", Context.MODE_PRIVATE)
    private val mutableActiveMoto = MutableStateFlow(loadActiveMoto())
    override val activeMoto: StateFlow<GaragemItemDto?> = mutableActiveMoto.asStateFlow()

    @Synchronized
    override fun setActiveMoto(moto: GaragemItemDto?) {
        val editor = prefs.edit()
        if (moto == null) {
            editor.remove(KEY_ACTIVE_MOTO)
        } else {
            editor.putString(KEY_ACTIVE_MOTO, NetworkModule.json.encodeToString(moto))
        }
        editor.apply()
        mutableActiveMoto.value = moto
    }

    private fun loadActiveMoto(): GaragemItemDto? {
        val saved = prefs.getString(KEY_ACTIVE_MOTO, null) ?: return null
        return try {
            NetworkModule.json.decodeFromString<GaragemItemDto>(saved)
        } catch (_: SerializationException) {
            prefs.edit().remove(KEY_ACTIVE_MOTO).apply()
            null
        }
    }

    private companion object {
        const val KEY_ACTIVE_MOTO = "active_moto"
    }
}
