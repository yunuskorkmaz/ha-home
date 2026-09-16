package dev.yunuskorkmaz.evtile.wear.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dev.yunuskorkmaz.evtile.shared.config.ConfigJson
import dev.yunuskorkmaz.evtile.wear.config.ConfigRepository
import dev.yunuskorkmaz.evtile.wear.tile.TileUpdates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

// Yalnızca debug derlemede. Telefon eşleşmesi olmayan emülatörde yapılandırmayı
// doğrudan yazar; Data Layer yolunu atlar.
//
//   adb shell "run-as dev.yunuskorkmaz.evtile sh -c 'cat > files/config.json'" < config.json
//   adb shell am broadcast -n dev.yunuskorkmaz.evtile/dev.yunuskorkmaz.evtile.wear.debug.DebugConfigReceiver \
//     --es file config.json
class DebugConfigReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        val name = intent.getStringExtra("file") ?: "config.json"
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val config = ConfigJson.decode(File(app.filesDir, name).readText())
                if (config == null) {
                    Log.w(TAG, "Yapılandırma çözülemedi: $name")
                    return@launch
                }
                // Dosyadaki bağlantı yok sayılır; saatte kayıtlı bağlantı (ve token) korunur.
                val repository = ConfigRepository(app)
                val existing = repository.load()
                val merged = if (config.connection.token.isEmpty() && existing != null) {
                    config.copy(connection = existing.connection)
                } else {
                    config
                }
                val ok = repository.save(merged)
                Log.i(TAG, "Yapılandırma yazıldı=$ok: tile=${merged.tiles.size} detay=${merged.tiles.map { it.detail.size }}")
                TileUpdates.requestAll(app)
            } catch (e: Exception) {
                Log.w(TAG, "Yazılamadı", e)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "EvTileDebug"
    }
}
