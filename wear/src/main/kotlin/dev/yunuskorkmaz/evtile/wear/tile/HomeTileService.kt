package dev.yunuskorkmaz.evtile.wear.tile

import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.tiles.RequestBuilders.ResourcesRequest
import androidx.wear.tiles.RequestBuilders.TileRequest
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.wear.config.ConfigRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.future

// Yalnızca tile yaşam döngüsü. Layout TileLayout.kt'te.
// Scope servisin ömrüne bağlı; istekler arası state burada tutulmaz.
class HomeTileService : TileService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onTileRequest(requestParams: TileRequest): ListenableFuture<Tile> =
        serviceScope.future {
            val device = requestParams.deviceConfiguration
            val config = ConfigRepository(this@HomeTileService).load(includeToken = false)
            val layout = if (config == null) {
                notConfiguredLayout(this@HomeTileService, device)
            } else {
                // Gerçek değerler 6. adımda; şimdilik sahte değerler.
                val content = TileContent.from(config, FakeEntityValues.forConfig(config))
                if (content.isEmpty) emptyLayout(this@HomeTileService, device) else tileLayout(device, content)
            }
            Tile.Builder()
                .setResourcesVersion(RESOURCES_VERSION)
                .setTileTimeline(Timeline.fromLayoutElement(layout))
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
