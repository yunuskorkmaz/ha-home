package dev.yunuskorkmaz.evtile.wear.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dev.yunuskorkmaz.evtile.shared.config.AppConfig
import dev.yunuskorkmaz.evtile.shared.config.ConfigJson
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.wear.config.ConfigRepository
import dev.yunuskorkmaz.evtile.wear.state.TileStateStore
import dev.yunuskorkmaz.evtile.wear.tile.TilePreviewSamples
import dev.yunuskorkmaz.evtile.wear.tile.TileUpdates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

// Yalnızca debug derlemede. Emülatörde Data Layer olmadığı için config'i adb ile
// yazar. Token/bağlantı verilmezse mevcut bağlantı korunur.
//
// Örnek düzenler (3 tile):
//   adb shell am broadcast -n dev.yunuskorkmaz.evtile/.wear.debug.DebugConfigReceiver
// Dosyadan AppConfig JSON'u (uygulamanın files/ dizinine run-as ile yazılır):
//   adb shell "run-as dev.yunuskorkmaz.evtile sh -c 'cat > files/debug.json'" < config.json
//   adb shell am broadcast -n ... --es file debug.json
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
                val fromFile = intent.getStringExtra("file")?.let { name ->
                    ConfigJson.decode(File(appContext.filesDir, name).readText())
                }
                var config = fromFile ?: AppConfig(
                    connection = Connection("", "", ""),
                    tiles = listOf(TilePreviewSamples.climateAndButtons, TilePreviewSamples.lights, TilePreviewSamples.outdoor),
                )
                val connection = intent.getStringExtra("token")?.let { token ->
                    Connection(
                        internalUrl = intent.getStringExtra("internalUrl").orEmpty(),
                        externalUrl = intent.getStringExtra("externalUrl").orEmpty(),
                        token = token,
                    )
                } ?: existing?.connection?.takeIf { fromFile == null || fromFile.connection.token.isEmpty() }
                if (connection != null) config = config.copy(connection = connection)

                val saved = repository.save(config)
                TileStateStore(appContext).apply {
                    invalidateValues()
                    setAuthRejected(false)
                }
                Log.i(TAG, "Config yazıldı=$saved tile=${config.tiles.size} satır=${config.tiles.map { it.rows.size }}")
                TileUpdates.requestAll(appContext)
            } catch (e: Exception) {
                Log.w(TAG, "Debug config yazılamadı: ${e.javaClass.simpleName}: ${e.message}")
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "EvTileDebug"
    }
}
