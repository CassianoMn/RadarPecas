package br.com.radarpecas.android.core.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class AuthSession(
    val accessToken: String,
    val refreshToken: String?,
    val userId: String,
    val nome: String,
    val email: String,
    val tipoUsuario: String,
    val lojaId: String? = null,
    val nomeLoja: String? = null,
) {
    val isLojista: Boolean
        get() = tipoUsuario.equals("LOJISTA", ignoreCase = true)
}

/**
 * Armazena tokens JWT (access + refresh) cifrados via Android Keystore (AES-256-GCM)
 * sem dependências alpha ou texto puro em SharedPreferences.
 */
class SecureSessionStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun saveSession(session: AuthSession) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, encrypt(session.accessToken))
            .putString(KEY_REFRESH_TOKEN, session.refreshToken?.let(::encrypt))
            .putString(KEY_USER_ID, session.userId)
            .putString(KEY_NOME, session.nome)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_TIPO, session.tipoUsuario)
            .putString(KEY_LOJA_ID, session.lojaId)
            .putString(KEY_NOME_LOJA, session.nomeLoja)
            .apply()
    }

    @Synchronized
    fun getAccessToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)?.let(::decryptOrNull)

    @Synchronized
    fun getRefreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)?.let(::decryptOrNull)

    @Synchronized
    fun getSession(): AuthSession? {
        val accessToken = getAccessToken() ?: return null
        val userId = prefs.getString(KEY_USER_ID, null) ?: return null
        return AuthSession(
            accessToken = accessToken,
            refreshToken = getRefreshToken(),
            userId = userId,
            nome = prefs.getString(KEY_NOME, "").orEmpty(),
            email = prefs.getString(KEY_EMAIL, "").orEmpty(),
            tipoUsuario = prefs.getString(KEY_TIPO, "MOTOCICLISTA").orEmpty(),
            lojaId = prefs.getString(KEY_LOJA_ID, null),
            nomeLoja = prefs.getString(KEY_NOME_LOJA, null),
        )
    }

    @Synchronized
    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + cipherBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptOrNull(encoded: String): String? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size <= GCM_IV_LENGTH) return null
        val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
        val cipherBytes = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }.getOrNull()

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "radarpecas_session_aes_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_BITS = 128

        const val PREFS_NAME = "radarpecas_secure_session"
        const val KEY_ACCESS_TOKEN = "access_token_enc"
        const val KEY_REFRESH_TOKEN = "refresh_token_enc"
        const val KEY_USER_ID = "user_id"
        const val KEY_NOME = "nome"
        const val KEY_EMAIL = "email"
        const val KEY_TIPO = "tipo_usuario"
        const val KEY_LOJA_ID = "loja_id"
        const val KEY_NOME_LOJA = "nome_loja"
    }
}
