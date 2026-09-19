package dev.yunuskorkmaz.evtile.wear.tile

import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.tiles.EventBuilders.TileEnterEvent
import androidx.wear.tiles.RequestBuilders.ResourcesRequest
import androidx.wear.tiles.RequestBuilders.TileRequest
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import dev.yunuskorkmaz.evtile.shared.tile.TileResources
import dev.yunuskorkmaz.evtile.wear.state.TileStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.guava.future

// Yalnızca tile yaşam döngüsü. İstek işi TileRequestHandler'da, layout TileLayout.kt'te.
// Her tile ayrı servis sınıfıdır (tile listesinde "Ev", "Ev 2", "Ev 3");
// hangi düzeni çizeceğini tileIndex belirler.
abstract class BaseHomeTileService(private val tileIndex: Int) : TileService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onTileRequest(requestParams: TileRequest): ListenableFuture<Tile> =
        serviceScope.future {
            val response = TileRequestHandler(this@BaseHomeTileService, tileIndex).handle(
                device = requestParams.deviceConfiguration,
                lastClickableId = requestParams.currentState.lastClickableId,
            )
            Tile.Builder()
                .setResourcesVersion(RESOURCES_VERSION)
                .setFreshnessIntervalMillis(response.freshnessMillis)
                .setTileTimeline(Timeline.fromLayoutElement(response.layout))
                .build()
        }

    // Tile göz önüne geldiğinde yenileme istenir: tazelik aralığı (refreshMinutes)
    // dolmadan bakıldığında sistem önbellekteki tile'ı çizer ve entity durumu
    // dakikalarca eski kalır.
    //
    // Önbellek de geçersiz kılınır, yani VALUES_TTL_MS'e bakılmaksızın her
    // bakışta HA okunur: entity saat dışından (fiziksel anahtar, otomasyon,
    // başka uygulama) değişmiş olabilir ve bakarken gördüğün değer güncel
    // olmalı. invalidateValues son bilinen değerleri silmez, yalnızca bayat
    // işaretler; tile yine anında çizilir, cevap gelince tazelenir.
    override fun onTileEnterEvent(requestParams: TileEnterEvent) {
        val service = this
        serviceScope.launch {
            // Servis yanıt döndükten sonra her an kapanabilir; yarım kalmasın.
            withContext(NonCancellable) {
                TileStateStore(service).invalidateValues()
                getUpdater(service).requestUpdate(service.javaClass)
            }
        }
    }

    // Simgeler :shared'da tanımlı; telefon önizlemesi de aynı listeyi kullanır.
    override fun onTileResourcesRequest(requestParams: ResourcesRequest): ListenableFuture<Resources> =
        serviceScope.future { TileResources.build() }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private companion object {
        const val RESOURCES_VERSION = TileResources.VERSION
    }
}

class HomeTileService : BaseHomeTileService(0)

class HomeTile2Service : BaseHomeTileService(1)

class HomeTile3Service : BaseHomeTileService(2)

object HomeTileServices {
    // AppConfig.MAX_TILES ile aynı sayıda; manifestte de üçü tanımlı.
    val all = listOf(HomeTileService::class.java, HomeTile2Service::class.java, HomeTile3Service::class.java)
}
