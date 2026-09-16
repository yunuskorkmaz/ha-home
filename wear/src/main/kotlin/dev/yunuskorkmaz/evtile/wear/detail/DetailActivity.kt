package dev.yunuskorkmaz.evtile.wear.detail

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.entityIds
import dev.yunuskorkmaz.evtile.shared.detail.DetailScreen
import dev.yunuskorkmaz.evtile.shared.detail.EXTRA_TILE_INDEX
import dev.yunuskorkmaz.evtile.shared.ha.ServiceMapping
import dev.yunuskorkmaz.evtile.shared.tile.ActiveState
import dev.yunuskorkmaz.evtile.shared.tile.OptimisticState
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.wear.action.ServiceCallWorker
import dev.yunuskorkmaz.evtile.wear.config.ConfigRepository
import dev.yunuskorkmaz.evtile.wear.state.StateRules
import dev.yunuskorkmaz.evtile.wear.state.TileStateStore
import dev.yunuskorkmaz.evtile.wear.state.ValuesRefresher
import kotlinx.coroutines.launch

// Tile'a dokununca açılan kaydırmalı ekran. Tile'ın aksine kısa ömürlü değil:
// açıkken değerleri kendi yeniler ve dokunuşu optimistik olarak hemen gösterir.
class DetailActivity : ComponentActivity() {

    private val tileIndex by lazy { intent.getIntExtra(EXTRA_TILE_INDEX, 0) }
    private val store by lazy { TileStateStore(this) }

    private var tile: TileConfig? = null
    private var content by mutableStateOf(TileContent(emptyList(), null))

    // Dokunulmuş ama sonucu gelmemiş düğmeler; ekran açıkken yerelde tutulur.
    private var overrides: Map<String, Boolean> = emptyMap()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DetailScreen(content = content, onButtonClick = ::onButtonClick) }
        load()
    }

    override fun onResume() {
        super.onResume()
        if (tile != null) load()
    }

    private fun load() = lifecycleScope.launch {
        val config = ConfigRepository(this@DetailActivity).load(includeToken = true) ?: return@launch
        val current = config.tile(tileIndex)?.asDetailTile() ?: return@launch
        tile = current
        overrides = store.activeOverrides()
        render()
        // Değerler bayatsa yenile; tile'ın 3 sn bütçesi burada yok, ekran açık kalıyor.
        if (!StateRules.isFresh(store.cachedValues(), current.entityIds, System.currentTimeMillis())) {
            ValuesRefresher(store).refresh(config.connection, current)
            render()
        }
    }

    private suspend fun render() {
        val current = tile ?: return
        val cached = store.cachedValues()
        content = TileContent.from(current, cached?.values.orEmpty(), overrides)
            .copy(stale = StateRules.isStale(cached, current.entityIds, System.currentTimeMillis()))
    }

    private fun onButtonClick(clickableId: String) {
        val current = tile ?: return
        val (rowIndex, buttonIndex) = TileContent.buttonPositionOf(clickableId) ?: return
        val item = (current.rows.getOrNull(rowIndex) as? ButtonRow)?.buttons?.getOrNull(buttonIndex) ?: return
        val call = ServiceMapping.resolve(item.entityId, item.action) ?: return
        lifecycleScope.launch {
            val active = overrides[item.entityId]
                ?: ActiveState.isActive(item.entityId, store.cachedValues()?.values?.get(item.entityId)?.state)
            val expected = OptimisticState.expectedActive(call, active)
            overrides = overrides + (item.entityId to expected)
            render()
            store.setOverride(item.entityId, expected)
            ServiceCallWorker.enqueue(this@DetailActivity, call, tileIndex)
            Log.d(TAG, "detay dokunuş ${call.domain}.${call.service} ${call.entityId}")
        }
    }

    private companion object {
        const val TAG = "EvTileDetail"
    }
}
