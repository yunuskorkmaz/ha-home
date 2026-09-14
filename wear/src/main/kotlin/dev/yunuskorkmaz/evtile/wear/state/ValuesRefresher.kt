package dev.yunuskorkmaz.evtile.wear.state

import android.util.Log
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.ha.HaClient
import dev.yunuskorkmaz.evtile.shared.ha.HaResult
import dev.yunuskorkmaz.evtile.shared.tile.EntityValue
import dev.yunuskorkmaz.evtile.shared.tile.StateTemplate
import dev.yunuskorkmaz.evtile.wear.net.WearHttp

// Config'teki entity'leri tek template çağrısıyla okur ve önbelleğe yazar.
class ValuesRefresher(private val store: TileStateStore) {

    // config token'lı olmalı. Başarısızsa null; önbellek değişmez.
    suspend fun refresh(config: TileConfig): Map<String, EntityValue>? {
        val ids = StateTemplate.entityIds(config)
        if (ids.isEmpty() || config.connection.token.isEmpty()) return null

        val client = HaClient(config.connection, store.addressPreference, WearHttp.client)
        return when (val result = client.renderTemplate(StateTemplate.build(ids))) {
            is HaResult.Failure -> {
                Log.w(TAG, "Değerler okunamadı: ${result.error}")
                null
            }
            is HaResult.Success -> {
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
