package dev.yunuskorkmaz.evtile.wear.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.wear.tiles.TileService
import dev.yunuskorkmaz.evtile.wear.config.ConfigRepository
import dev.yunuskorkmaz.evtile.wear.tile.HomeTileService
import dev.yunuskorkmaz.evtile.wear.tile.TilePreviewSamples
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Yalnızca debug derlemede. Emülatörde Data Layer olmadığı için düzen
// denemelerinde örnek config'i adb ile yazar. Mevcut bağlantı (ve token)
// korunur, yalnızca düzen değişir.
//
// adb shell am broadcast -n dev.yunuskorkmaz.evtile/dev.yunuskorkmaz.evtile.wear.debug.DebugConfigReceiver \
//   --ei header 2 --ei buttons 6 --ez footer true
class DebugConfigReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = ConfigRepository(appContext)
                val existing = repository.load()
                val sample = TilePreviewSamples.config(
                    header = intent.getIntExtra("header", 2),
                    buttons = intent.getIntExtra("buttons", 6),
                    footer = intent.getBooleanExtra("footer", true),
                )
                val config = existing?.let { sample.copy(connection = it.connection) } ?: sample
                val saved = repository.save(config)
                Log.i(TAG, "Örnek config yazıldı=$saved header=${config.header.size} buttons=${config.buttons.size}")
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
