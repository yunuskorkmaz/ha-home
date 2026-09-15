package dev.yunuskorkmaz.evtile.wear.tile

import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.tiles.RequestBuilders.ResourcesRequest
import androidx.wear.tiles.RequestBuilders.TileRequest
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import dev.yunuskorkmaz.evtile.shared.tile.TileIcons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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

    // Düğme simgeleri: hepsi tek seferde tanımlanır (küçük vektörler), sürüm değişince yenilenir.
    override fun onTileResourcesRequest(requestParams: ResourcesRequest): ListenableFuture<Resources> =
        serviceScope.future {
            val resources = Resources.Builder().setVersion(RESOURCES_VERSION)
            for (icon in TileIcons.selectable) {
                val drawable = TileIcons.drawable(icon) ?: continue
                resources.addIdToImageMapping(
                    TileIcons.resourceId(icon),
                    ResourceBuilders.ImageResource.Builder()
                        .setAndroidResourceByResId(
                            ResourceBuilders.AndroidImageResourceByResId.Builder().setResourceId(drawable).build(),
                        )
                        .build(),
                )
            }
            resources.build()
        }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private companion object {
        const val RESOURCES_VERSION = "2"
    }
}

class HomeTileService : BaseHomeTileService(0)

class HomeTile2Service : BaseHomeTileService(1)

class HomeTile3Service : BaseHomeTileService(2)

object HomeTileServices {
    // AppConfig.MAX_TILES ile aynı sayıda; manifestte de üçü tanımlı.
    val all = listOf(HomeTileService::class.java, HomeTile2Service::class.java, HomeTile3Service::class.java)
}
