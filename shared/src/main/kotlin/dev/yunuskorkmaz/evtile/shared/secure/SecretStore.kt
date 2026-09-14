package dev.yunuskorkmaz.evtile.shared.secure

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.GeneralSecurityException
import java.util.Base64

// DataStore aynı dosya için süreçte tek örnek olmalı; delegate bunu sağlar.
private val Context.secretDataStore by preferencesDataStore(name = "secrets")

// Token'ı Tink AEAD ile şifreleyip DataStore'da tutar. Tink anahtar seti
// Android Keystore'daki ana anahtarla sarılıdır. Hatalar exception değil
// null/false olarak döner: Keystore sıfırlanırsa token kaybolur, kullanıcı
// yeniden girer; uygulama çökmez.
class SecretStore(context: Context) {

    private val appContext = context.applicationContext

    // Keystore erişimi ilk kullanımda yapılır; yavaş olabildiği için IO'da.
    private val aead: Aead? by lazy { createAead(appContext) }

    suspend fun readToken(): String? = withContext(Dispatchers.IO) {
        val encoded = try {
            appContext.secretDataStore.data.first()[TOKEN_KEY]
        } catch (_: IOException) {
            null
        } ?: return@withContext null

        val cipher = aead ?: return@withContext null
        try {
            val plain = cipher.decrypt(Base64.getDecoder().decode(encoded), TOKEN_ASSOCIATED_DATA)
            String(plain, Charsets.UTF_8)
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    suspend fun writeToken(token: String): Boolean = withContext(Dispatchers.IO) {
        val cipher = aead ?: return@withContext false
        try {
            val encrypted = cipher.encrypt(token.toByteArray(Charsets.UTF_8), TOKEN_ASSOCIATED_DATA)
            val encoded = Base64.getEncoder().encodeToString(encrypted)
            appContext.secretDataStore.edit { it[TOKEN_KEY] = encoded }
            true
        } catch (_: GeneralSecurityException) {
            false
        } catch (_: IOException) {
            false
        }
    }

    suspend fun clearToken(): Boolean = withContext(Dispatchers.IO) {
        try {
            appContext.secretDataStore.edit { it.remove(TOKEN_KEY) }
            true
        } catch (_: IOException) {
            false
        }
    }

    private companion object {
        val TOKEN_KEY = stringPreferencesKey("token")

        // Şifreli değer başka bir alana kopyalanırsa çözülmesin.
        val TOKEN_ASSOCIATED_DATA = "ev_tile.token".toByteArray(Charsets.UTF_8)

        const val KEYSET_NAME = "ev_tile_keyset"
        const val KEYSET_PREF_FILE = "ev_tile_keyset_prefs"
        const val MASTER_KEY_URI = "android-keystore://ev_tile_master_key"

        fun createAead(context: Context): Aead? =
            try {
                AeadConfig.register()
                AndroidKeysetManager.Builder()
                    .withSharedPref(context, KEYSET_NAME, KEYSET_PREF_FILE)
                    .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
                    .withMasterKeyUri(MASTER_KEY_URI)
                    .build()
                    .keysetHandle
                    .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
            } catch (_: GeneralSecurityException) {
                null
            } catch (_: IOException) {
                null
            }
    }
}
