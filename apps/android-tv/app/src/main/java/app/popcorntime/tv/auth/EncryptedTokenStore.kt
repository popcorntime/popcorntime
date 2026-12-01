package app.popcorntime.tv.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "auth")

/**
 * Tokens as JSON, encrypted with an AES-GCM key that never leaves the Android Keystore,
 * saved in DataStore. Replaces the deprecated EncryptedSharedPreferences.
 */
class EncryptedTokenStore(context: Context) : TokenStore {
    private val dataStore = context.applicationContext.authDataStore
    private val state = MutableStateFlow<Session?>(null)
    override val session: StateFlow<Session?> = state

    override suspend fun load() {
        if (state.value != null) return
        val stored = dataStore.data.first()[KEY_TOKENS]
        val tokens = stored?.let {
            try {
                Json.decodeFromString(Tokens.serializer(), decrypt(it))
            } catch (e: Exception) {
                // Key was wiped (backup restore, OS reset). Start signed out.
                Log.w(TAG, "Stored tokens unreadable; signing out", e)
                dataStore.edit { prefs -> prefs.remove(KEY_TOKENS) }
                null
            }
        }
        state.value = tokens.toSession()
    }

    override suspend fun save(tokens: Tokens?) {
        state.value = tokens.toSession()
        dataStore.edit { prefs ->
            if (tokens == null) {
                prefs.remove(KEY_TOKENS)
            } else {
                prefs[KEY_TOKENS] = encrypt(Json.encodeToString(Tokens.serializer(), tokens))
            }
        }
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val iv = cipher.iv
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(byteArrayOf(iv.size.toByte()) + iv + body, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        val ivSize = bytes[0].toInt()
        val iv = bytes.copyOfRange(1, 1 + ivSize)
        val body = bytes.copyOfRange(1 + ivSize, bytes.size)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        }
        return String(cipher.doFinal(body), Charsets.UTF_8)
    }

    private companion object {
        const val TAG = "EncryptedTokenStore"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "popcorntime_tokens"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        val KEY_TOKENS = stringPreferencesKey("tokens")
    }
}
