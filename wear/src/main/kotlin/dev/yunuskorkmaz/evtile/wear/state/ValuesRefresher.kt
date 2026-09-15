package dev.yunuskorkmaz.evtile.wear.state

import android.util.Log
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.ha.HaClient
import dev.yunuskorkmaz.evtile.shared.ha.HaError
import dev.yunuskorkmaz.evtile.shared.ha.HaResult
import dev.yunuskorkmaz.evtile.shared.tile.EntityValue
import dev.yunuskorkmaz.evtile.shared.tile.StateTemplate
import dev.yunuskorkmaz.evtile.wear.net.WearHttp

// Config'teki entity'leri tek template çağrısıyla okur ve önbelleğe yazar.
class ValuesRefresher(private val store: TileStateStore) {

    // connection token'lı olmalı. Başarısızsa null; önbellek değişmez.
    suspend fun refresh(connection: Connection, tile: TileConfig): Map<String, EntityValue>? {
        val ids = StateTemplate.entityIds(tile)
        if (ids.isEmpty() || connection.token.isEmpty()) return null

        val client = HaClient(connection, store.addressPreference, WearHttp.client)
        return when (val result = client.renderTemplate(StateTemplate.build(ids))) {
            is HaResult.Failure -> {
                Log.w(TAG, "Değerler okunamadı: ${result.error}")
                if (result.error == HaError.Unauthorized) store.setAuthRejected(true)
                null
            }
            is HaResult.Success -> {
                store.setAuthRejected(false)
                val values = StateTemplate.parse(result.value)
                if (values == null) {
                    Log.w(TAG, "Template yanıtı çözülemedi (${result.value.take(LOG_PREVIEW)})")
                } else {
                    store.saveValues(values)
                }
                values
            }
        }
    }

    private companion object {
        const val TAG = "EvTileValues"
        const val LOG_PREVIEW = 120
    }
}
