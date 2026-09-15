package dev.yunuskorkmaz.evtile.wear.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.wear.tiles.TileService
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.config.HeaderItem
import dev.yunuskorkmaz.evtile.wear.config.ConfigRepository
import dev.yunuskorkmaz.evtile.wear.state.TileStateStore
import dev.yunuskorkmaz.evtile.wear.tile.HomeTileService
import dev.yunuskorkmaz.evtile.wear.tile.TilePreviewSamples
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Yalnızca debug derlemede. Emülatörde Data Layer olmadığı için config'i adb ile
// yazar. Varsayılan: örnek düzen, mevcut bağlantı (ve token) korunur.
//
// Örnek düzen:
//   adb shell am broadcast -n dev.yunuskorkmaz.evtile/.wear.debug.DebugConfigReceiver \
//     --ei header 2 --ei buttons 6 --ez footer true
// Gerçek entity'lerle (etiket = object id, ya da buttonLabels):
//   ... --esa headerIds sensor.a,sensor.b --esa buttonIds light.x,switch.y --esa buttonLabels Mutfak,Kahve
// Sahte bir test sunucusuna bağlanmak için (gerçek token buraya yazılmaz):
//   ... --es internalUrl http://10.0.2.2:18123 --es token test-token
class DebugConfigReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = ConfigRepository(appContext)
                val existing = repository.load()
                var config = TilePreviewSamples.config(
                    header = intent.getIntExtra("header", 2),
                    buttons = intent.getIntExtra("buttons", 6),
                    footer = intent.getBooleanExtra("footer", true),
                )
                intent.getStringArrayExtra("headerIds")?.let { ids ->
                    config = config.copy(header = ids.map { HeaderItem(it, it.substringAfter('.')) })
                }
                intent.getStringArrayExtra("buttonIds")?.let { ids ->
                    val labels = intent.getStringArrayExtra("buttonLabels")
                    config = config.copy(
                        buttons = ids.mapIndexed { i, id -> ButtonItem(id, labels?.getOrNull(i) ?: id.substringAfter('.')) },
                    )
                }
                val connection = intent.getStringExtra("token")?.let { token ->
                    Connection(
                        internalUrl = intent.getStringExtra("internalUrl").orEmpty(),
                        externalUrl = intent.getStringExtra("externalUrl").orEmpty(),
                        token = token,
                    )
                } ?: existing?.connection
                if (connection != null) config = config.copy(connection = connection)

                val saved = repository.save(config)
                TileStateStore(appContext).invalidateValues()
                Log.i(TAG, "Config yazıldı=$saved header=${config.header.size} buttons=${config.buttons.size}")
                TileService.getUpdater(appContext).requestUpdate(HomeTileService::class.java)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "EvTileDebug"
    }
}
