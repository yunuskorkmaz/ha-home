package dev.yunuskorkmaz.evtile.mobile.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dev.yunuskorkmaz.evtile.mobile.EvTileApp
import dev.yunuskorkmaz.evtile.mobile.datalayer.DataLayerConfigSender
import dev.yunuskorkmaz.evtile.mobile.editor.LayoutRepository
import dev.yunuskorkmaz.evtile.shared.config.ConfigJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

// Yalnızca debug derlemede. Düzeni adb ile yazar; isteğe bağlı olarak saate gönderir.
// Dosyadaki bağlantı yok sayılır, telefondaki kayıtlı bağlantı kullanılır.
//
//   adb shell "run-as dev.yunuskorkmaz.evtile sh -c 'cat > files/layout.json'" < layout.json
//   adb shell am broadcast -n dev.yunuskorkmaz.evtile/.mobile.debug.DebugLayoutReceiver \
//     --es file layout.json --ez send true
class DebugLayoutReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as EvTileApp
        val name = intent.getStringExtra("file") ?: "layout.json"
        val send = intent.getBooleanExtra("send", false)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val text = File(app.filesDir, name).readText()
                val config = ConfigJson.decode(text)
                if (config == null) {
                    Log.w(TAG, "Düzen çözülemedi: $name")
                    return@launch
                }
                LayoutRepository(app).save(config)
                Log.i(TAG, "Düzen yazıldı: tile=${config.tiles.size} satır=${config.tiles.map { it.rows.size }}")
                if (send) {
                    val connection = app.connectionRepository.load()
                    val result = DataLayerConfigSender(app).send(config.copy(connection = connection))
                    Log.i(TAG, "Saate gönderim: $result")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Düzen yazılamadı: ${e.javaClass.simpleName}: ${e.message}")
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "EvTileDebug"
    }
}
