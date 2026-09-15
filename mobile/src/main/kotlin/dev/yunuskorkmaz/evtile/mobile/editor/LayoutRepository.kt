package dev.yunuskorkmaz.evtile.mobile.editor

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.yunuskorkmaz.evtile.shared.config.AppConfig
import dev.yunuskorkmaz.evtile.shared.config.ConfigJson
import dev.yunuskorkmaz.evtile.shared.config.Connection
import kotlinx.coroutines.flow.first
import java.io.IOException

interface LayoutStore {
    suspend fun load(): AppConfig
    suspend fun save(layout: AppConfig)
}

private val Context.layoutDataStore by preferencesDataStore(name = "layout")

// Telefonda düzenlenen tile düzenleri. Bağlantı burada tutulmaz (ConnectionRepository);
// saklanan config'in connection alanı hep boştur, gönderirken birleştirilir.
// v1 kayıtları ConfigJson okurken v2'ye çevrilir.
class LayoutRepository(context: Context) : LayoutStore {

    private val appContext = context.applicationContext

    override suspend fun load(): AppConfig {
        val json = try {
            appContext.layoutDataStore.data.first()[LAYOUT_JSON]
        } catch (_: IOException) {
            null
        }
        return json?.let { ConfigJson.decode(it) }?.copy(connection = EMPTY_CONNECTION) ?: emptyLayout()
    }

    override suspend fun save(layout: AppConfig) {
        try {
            appContext.layoutDataStore.edit {
                it[LAYOUT_JSON] = ConfigJson.encode(layout.copy(connection = EMPTY_CONNECTION))
            }
        } catch (_: IOException) {
            // Kaydedilemezse düzen bu oturumda bellekte kalır; bir sonraki değişiklikte yeniden denenir.
        }
    }

    companion object {
        private val LAYOUT_JSON = stringPreferencesKey("layout_json")
        val EMPTY_CONNECTION = Connection("", "", "")

        fun emptyLayout() = AppConfig(connection = EMPTY_CONNECTION)
    }
}
