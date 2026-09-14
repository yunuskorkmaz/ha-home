package dev.yunuskorkmaz.evtile.wear.tile

import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.tiles.RequestBuilders.ResourcesRequest
import androidx.wear.tiles.RequestBuilders.TileRequest
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.future

// Yalnızca tile yaşam döngüsü. İstek işi TileRequestHandler'da, layout TileLayout.kt'te.
// Scope servisin ömrüne bağlı; istekler arası state burada tutulmaz.
class HomeTileService : TileService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onTileRequest(requestParams: TileRequest): ListenableFuture<Tile> =
        serviceScope.future {
            val response = TileRequestHandler(this@HomeTileService).handle(
                device = requestParams.deviceConfiguration,
                lastClickableId = requestParams.currentState.lastClickableId,
            )
            Tile.Builder()
                .setResourcesVersion(RESOURCES_VERSION)
                .setFreshnessIntervalMillis(response.freshnessMillis)
                .setTileTimeline(Timeline.fromLayoutElement(response.layout))
                .build()
        }

    override fun onTileResourcesRequest(requestParams: ResourcesRequest): ListenableFuture<Resources> =
        serviceScope.future {
            Resources.Builder()
                .setVersion(RESOURCES_VERSION)
                .build()
        }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private companion object {
        const val RESOURCES_VERSION = "1"
    }
}
