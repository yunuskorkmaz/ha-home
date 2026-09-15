package dev.yunuskorkmaz.evtile.wear.action

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.yunuskorkmaz.evtile.shared.ha.HaClient
import dev.yunuskorkmaz.evtile.shared.ha.HaError
import dev.yunuskorkmaz.evtile.shared.ha.HaResult
import dev.yunuskorkmaz.evtile.shared.ha.ServiceCall
import dev.yunuskorkmaz.evtile.wear.config.ConfigRepository
import dev.yunuskorkmaz.evtile.wear.net.WearHttp
import dev.yunuskorkmaz.evtile.wear.state.TileStateStore
import dev.yunuskorkmaz.evtile.wear.state.ValuesRefresher
import dev.yunuskorkmaz.evtile.wear.tile.TileUpdates
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

// Dokunuştan sonraki ağ işi. TileService layout'u döndürdükten sonra her an
// kapatılabildiği için servis çağrısı ve gecikmeli yenileme burada yapılır.
class ServiceCallWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val call = ServiceCall(
            domain = inputData.getString(KEY_DOMAIN) ?: return Result.failure(),
            service = inputData.getString(KEY_SERVICE) ?: return Result.failure(),
            entityId = inputData.getString(KEY_ENTITY_ID) ?: return Result.failure(),
        )
        val tileIndex = inputData.getInt(KEY_TILE_INDEX, 0)
        val store = TileStateStore(applicationContext)
        try {
            val config = ConfigRepository(applicationContext).load()
            if (config == null || config.connection.token.isEmpty()) {
                Log.w(TAG, "Bağlantı yok, ${call.domain}.${call.service} gönderilmedi")
                return Result.success()
            }
            when (val result = HaClient(config.connection, store.addressPreference, WearHttp.client).callService(call)) {
                is HaResult.Success -> Log.i(TAG, "${call.domain}.${call.service} ${call.entityId} (${result.address})")
                is HaResult.Failure -> {
                    Log.w(TAG, "${call.domain}.${call.service} ${call.entityId} başarısız: ${result.error}")
                    if (result.error == HaError.Unauthorized) store.setAuthRejected(true)
                }
            }
            // HA durumu güncellesin diye kısa bekleme, sonra gerçek değerler.
            delay(REFRESH_DELAY)
            val tile = config.tile(tileIndex)
            val refreshed = tile?.let { ValuesRefresher(store).refresh(config.connection, it) }
            if (refreshed == null) store.invalidateValues()
        } finally {
            // Başarısız çağrıda da optimistik görünüm kalkar; tile gerçek duruma döner.
            withContext(NonCancellable) { store.clearOverride(call.entityId) }
            TileUpdates.requestAll(applicationContext)
        }
        return Result.success()
    }

    companion object {
        private const val TAG = "EvTileAction"
        private const val KEY_DOMAIN = "domain"
        private const val KEY_SERVICE = "service"
        private const val KEY_ENTITY_ID = "entityId"
        private const val KEY_TILE_INDEX = "tileIndex"
        private val REFRESH_DELAY = 1500.milliseconds

        // tileIndex: dokunulan tile; iş sonunda o tile'ın değerleri yeniden okunur.
        fun enqueue(context: Context, call: ServiceCall, tileIndex: Int) {
            val request = OneTimeWorkRequestBuilder<ServiceCallWorker>()
                .setInputData(
                    workDataOf(
                        KEY_DOMAIN to call.domain,
                        KEY_SERVICE to call.service,
                        KEY_ENTITY_ID to call.entityId,
                        KEY_TILE_INDEX to tileIndex,
                    ),
                )
                .apply {
                    // API 30'da expedited iş bildirimli ön plan servisi ister; orada normal iş.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    }
                }
                .build()
            // Aynı entity'ye art arda dokunuşlar sırayla gider.
            WorkManager.getInstance(context)
                .enqueueUniqueWork("service-${call.entityId}", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}
