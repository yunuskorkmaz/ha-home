package dev.yunuskorkmaz.evtile.wear.config

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.yunuskorkmaz.evtile.shared.config.ConfigJson
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.secure.SecretStore
import kotlinx.coroutines.flow.first
import java.io.IOException

private val Context.configDataStore by preferencesDataStore(name = "tile_config")

// Saattaki yapılandırma. DataStore'daki kopya token taşımaz; token
// SecretStore'dadır ve load() ikisini birleştirir.
class ConfigRepository(context: Context) {

    private val appContext = context.applicationContext
    private val secretStore = SecretStore(appContext)

    // Çizim token'a ihtiyaç duymaz; includeToken=false Keystore erişimini atlar.
    suspend fun load(includeToken: Boolean = true): TileConfig? {
        val json = try {
            appContext.configDataStore.data.first()[CONFIG_JSON]
        } catch (_: IOException) {
            null
        } ?: return null
        val config = ConfigJson.decode(json) ?: return null
        if (!includeToken) return config
        val token = secretStore.readToken().orEmpty()
        return config.copy(connection = config.connection.copy(token = token))
    }

    suspend fun save(config: TileConfig): Boolean {
        if (!secretStore.writeToken(config.connection.token)) return false
        return try {
            appContext.configDataStore.edit {
                it[CONFIG_JSON] = ConfigJson.encode(config.withoutToken())
            }
            true
        } catch (_: IOException) {
            false
        }
    }

    private companion object {
        val CONFIG_JSON = stringPreferencesKey("config_json")
    }
}
