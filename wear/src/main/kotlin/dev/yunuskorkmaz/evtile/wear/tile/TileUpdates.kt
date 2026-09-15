package dev.yunuskorkmaz.evtile.wear.tile

import android.content.Context
import androidx.wear.tiles.TileService

// Aynı entity birden fazla tile'da olabilir; değişiklikte hepsi yenilenir.
object TileUpdates {
    fun requestAll(context: Context) {
        val updater = TileService.getUpdater(context)
        HomeTileServices.all.forEach { updater.requestUpdate(it) }
    }
}
