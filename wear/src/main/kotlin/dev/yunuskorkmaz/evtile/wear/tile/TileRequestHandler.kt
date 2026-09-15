package dev.yunuskorkmaz.evtile.wear.tile

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.entityIds
import dev.yunuskorkmaz.evtile.shared.ha.ServiceCall
import dev.yunuskorkmaz.evtile.shared.ha.ServiceMapping
import dev.yunuskorkmaz.evtile.shared.tile.ActiveState
import dev.yunuskorkmaz.evtile.shared.tile.OptimisticState
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.wear.action.ServiceCallWorker
import dev.yunuskorkmaz.evtile.wear.config.ConfigRepository
import dev.yunuskorkmaz.evtile.wear.state.CachedValues
import dev.yunuskorkmaz.evtile.wear.state.StateRules
import dev.yunuskorkmaz.evtile.wear.state.TileStateStore
import dev.yunuskorkmaz.evtile.wear.state.ValuesRefresher
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

data class TileResponse(val layout: LayoutElement, val freshnessMillis: Long)

// Tek bir tile isteğinin işi: dokunuşu işle, değerleri önbellekten ya da
// ağdan al, layout üret. Dokunuş isteğinde ağa çıkılmaz; layout hemen döner.
class TileRequestHandler(private val context: Context, private val tileIndex: Int) {

    private val configRepository = ConfigRepository(context)
    private val store = TileStateStore(context)

    suspend fun handle(device: DeviceParameters, lastClickableId: String): TileResponse {
        val startedAt = SystemClock.elapsedRealtime()
        val config = configRepository.load(includeToken = false)
        val tile = config?.tile(tileIndex)
            ?: return TileResponse(notConfiguredLayout(context, device), 0)

        var cached = store.cachedValues()
        val overrides = store.activeOverrides()
        val clicked = TileContent.buttonPositionOf(lastClickableId)
        val click = clicked?.let { (row, button) -> resolveClick(tile, row, button, cached, overrides) }
        if (click != null) {
            // Yanıt dönmeden önce kaydedilir: dönüşten sonra servis her an kapanabilir.
            store.setOverride(click.call.entityId, click.expectedActive)
            ServiceCallWorker.enqueue(context, click.call, tileIndex)
        } else if (clicked == null && !StateRules.isFresh(cached, tile.entityIds, System.currentTimeMillis())) {
            cached = refreshWithinBudget() ?: cached
        }

        val effectiveOverrides = click?.let { overrides + (it.call.entityId to it.expectedActive) } ?: overrides
        val content = TileContent.from(tile, cached?.values.orEmpty(), effectiveOverrides)
        val layout = if (content.isEmpty) emptyLayout(context, device) else tileLayout(device, content)
        // Dokunuşta layout'un ne kadar sürede döndüğü (kabul kriteri: renk 100 ms içinde).
        Log.d(TAG, "tile=$tileIndex istek ${SystemClock.elapsedRealtime() - startedAt} ms, dokunuş=${clicked != null}")
        return TileResponse(layout, config.refreshMinutes * MILLIS_PER_MINUTE)
    }

    private data class Click(val call: ServiceCall, val expectedActive: Boolean)

    private fun resolveClick(
        tile: TileConfig,
        rowIndex: Int,
        buttonIndex: Int,
        cached: CachedValues?,
        overrides: Map<String, Boolean>,
    ): Click? {
        val item = (tile.rows.getOrNull(rowIndex) as? ButtonRow)?.buttons?.getOrNull(buttonIndex) ?: return null
        val call = ServiceMapping.resolve(item.entityId, item.action) ?: return null
        val currentlyActive = overrides[item.entityId]
            ?: ActiveState.isActive(item.entityId, cached?.values?.get(item.entityId)?.state)
        return Click(call, OptimisticState.expectedActive(call, currentlyActive))
    }

    // Ağ yavaşsa tile beklemez; son bilinen değerlerle çizilir.
    private suspend fun refreshWithinBudget(): CachedValues? {
        val config = configRepository.load(includeToken = true) ?: return null
        val tile = config.tile(tileIndex) ?: return null
        return withTimeoutOrNull(FETCH_BUDGET) {
            ValuesRefresher(store).refresh(config.connection, tile)
        }?.let { store.cachedValues() }
    }

    private companion object {
        const val TAG = "EvTileRequest"
        const val MILLIS_PER_MINUTE = 60_000L
        val FETCH_BUDGET = 3.seconds
    }
}
