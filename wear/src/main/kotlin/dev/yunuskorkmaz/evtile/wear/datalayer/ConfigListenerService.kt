package dev.yunuskorkmaz.evtile.wear.datalayer

import android.util.Log
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import dev.yunuskorkmaz.evtile.shared.config.ConfigJson
import dev.yunuskorkmaz.evtile.shared.datalayer.DataLayerProtocol
import dev.yunuskorkmaz.evtile.wear.config.ConfigRepository
import dev.yunuskorkmaz.evtile.wear.state.TileStateStore
import dev.yunuskorkmaz.evtile.wear.tile.TileUpdates
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

// Telefondan gelen /config item'ını alır: kaydeder, onay gönderir, tile'ı
// yeniler. onDataChanged arka plan thread'inde çağrılır ve dönünce servis
// kapatılabilir; bu yüzden iş dönmeden önce bitirilir.
class ConfigListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        // Buffer bu metot dönünce geçersiz olur; ihtiyaç duyulan veri önce kopyalanır.
        val received = dataEvents
            .filter { it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path == DataLayerProtocol.CONFIG_PATH }
            .map { event ->
                val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                ReceivedConfig(
                    sourceNodeId = event.dataItem.uri.host.orEmpty(),
                    json = dataMap.getString(DataLayerProtocol.KEY_CONFIG_JSON).orEmpty(),
                    sentAt = dataMap.getLong(DataLayerProtocol.KEY_SENT_AT),
                )
            }
            .lastOrNull() ?: return

        runBlocking {
            withTimeoutOrNull(HANDLE_TIMEOUT) { handle(received) }
                ?: Log.w(TAG, "Config işleme zaman aşımına uğradı (sentAt=${received.sentAt})")
        }
    }

    private suspend fun handle(received: ReceivedConfig) {
        val config = ConfigJson.decode(received.json)
        if (config == null) {
            Log.w(TAG, "Config çözülemedi (sentAt=${received.sentAt})")
            return
        }
        if (!ConfigRepository(this).save(config)) {
            Log.w(TAG, "Config kaydedilemedi (sentAt=${received.sentAt})")
            return
        }
        // Entity listesi değişmiş olabilir; eski önbellek yeni config için taze sayılmasın.
        TileStateStore(this).apply {
            invalidateValues()
            // Yeni config yeni token getirmiş olabilir; eski red kararı yeniden denensin.
            setAuthRejected(false)
        }
        // Config nesnesi loglanmaz, yalnızca sayılar; token hiçbir biçimde loga girmez.
        Log.i(
            TAG,
            "Config alındı ve kaydedildi: sentAt=${received.sentAt}, " +
                "tile=${config.tiles.size}, satır=${config.tiles.map { it.rows.size }}",
        )

        if (received.sourceNodeId.isNotEmpty()) {
            try {
                Wearable.getMessageClient(this)
                    .sendMessage(
                        received.sourceNodeId,
                        DataLayerProtocol.CONFIG_ACK_PATH,
                        DataLayerProtocol.encodeAck(received.sentAt),
                    )
                    .await()
            } catch (e: Exception) {
                // Onay gitmezse telefon "saat bağlanınca uygulanacak" gösterir; config yine de kayıtlı.
                Log.w(TAG, "Onay gönderilemedi: ${e.javaClass.simpleName}")
            }
        }

        TileUpdates.requestAll(this)
    }

    private data class ReceivedConfig(val sourceNodeId: String, val json: String, val sentAt: Long)

    private companion object {
        const val TAG = "EvTileConfig"
        val HANDLE_TIMEOUT = 10.seconds
    }
}
