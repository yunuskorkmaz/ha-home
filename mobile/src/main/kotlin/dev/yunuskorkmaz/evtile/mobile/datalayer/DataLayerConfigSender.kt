package dev.yunuskorkmaz.evtile.mobile.datalayer

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import dev.yunuskorkmaz.evtile.shared.config.ConfigJson
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.datalayer.DataLayerProtocol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

// Config'i /config DataItem'ı olarak yazar ve saatten /config-ack bekler.
// putDataItem'in başarılı dönmesi yalnızca yerel yazmadır; teslimi onay gösterir.
class DataLayerConfigSender(context: Context) : ConfigSender {

    private val appContext = context.applicationContext

    override suspend fun send(config: TileConfig): SendResult {
        val sentAt = System.currentTimeMillis()
        val ack = CompletableDeferred<Unit>()
        val listener = MessageClient.OnMessageReceivedListener { event ->
            if (event.path == DataLayerProtocol.CONFIG_ACK_PATH &&
                DataLayerProtocol.decodeAck(event.data) == sentAt
            ) {
                ack.complete(Unit)
            }
        }
        val messageClient = Wearable.getMessageClient(appContext)

        return try {
            // Dinleyici yazmadan önce kurulur; hızlı gelen onay kaçmasın.
            messageClient.addListener(listener).await()

            val request = PutDataMapRequest.create(DataLayerProtocol.CONFIG_PATH).apply {
                dataMap.putString(DataLayerProtocol.KEY_CONFIG_JSON, ConfigJson.encode(config))
                dataMap.putLong(DataLayerProtocol.KEY_SENT_AT, sentAt)
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(appContext).putDataItem(request).await()

            val nodes = Wearable.getNodeClient(appContext).connectedNodes.await()
            when {
                nodes.isEmpty() -> SendResult.QUEUED
                withTimeoutOrNull(ACK_TIMEOUT) { ack.await() } != null -> SendResult.DELIVERED
                else -> SendResult.QUEUED
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Config gönderilemedi: ${e.javaClass.simpleName}: ${e.message}")
            SendResult.FAILED
        } finally {
            messageClient.removeListener(listener)
        }
    }

    private companion object {
        const val TAG = "EvTileSend"
        val ACK_TIMEOUT = 10.seconds
    }
}
