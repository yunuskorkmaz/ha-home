package dev.yunuskorkmaz.evtile.mobile.editor

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.yunuskorkmaz.evtile.shared.config.ConfigJson
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import kotlinx.coroutines.flow.first
import java.io.IOException

interface LayoutStore {
    suspend fun load(): TileConfig
    suspend fun save(layout: TileConfig)
}

private val Context.layoutDataStore by preferencesDataStore(name = "layout")

// Telefonda düzenlenen düzen. Bağlantı burada tutulmaz (ConnectionRepository);
// saklanan config'in connection alanı hep boştur, gönderirken birleştirilir.
class LayoutRepository(context: Context) : LayoutStore {

    private val appContext = context.applicationContext

    override suspend fun load(): TileConfig {
        val json = try {
            appContext.layoutDataStore.data.first()[LAYOUT_JSON]
        } catch (_: IOException) {
            null
        }
        return json?.let { ConfigJson.decode(it) }?.copy(connection = EMPTY_CONNECTION) ?: emptyLayout()
    }

    override suspend fun save(layout: TileConfig) {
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

        fun emptyLayout() = TileConfig(connection = EMPTY_CONNECTION)
    }
}
