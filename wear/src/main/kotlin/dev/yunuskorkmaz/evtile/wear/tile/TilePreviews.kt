package dev.yunuskorkmaz.evtile.wear.tile

import android.content.Context
import androidx.wear.tiles.tooling.preview.Preview
import androidx.wear.tiles.tooling.preview.TilePreviewData
import androidx.wear.tiles.tooling.preview.TilePreviewHelper
import androidx.wear.tooling.preview.devices.WearDevices
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.tile.TileContent

// Android Studio'da tile önizlemeleri. Her ekran boyutunda en kalabalık ve
// en sade düzen; yerleşim hesabının küçülttüğü/gizlediği durumlar burada görünür.

private fun preview(config: TileConfig) = TilePreviewData { request ->
    TilePreviewHelper.singleTimelineEntryTileBuilder(
        tileLayout(request.deviceConfiguration, TileContent.from(config, FakeEntityValues.forConfig(config))),
    ).build()
}

@Preview(device = WearDevices.SMALL_ROUND, name = "Tam: header + 6 düğme + footer (küçük)")
@Preview(device = WearDevices.LARGE_ROUND, name = "Tam: header + 6 düğme + footer (büyük)")
@Preview(device = WearDevices.SQUARE, name = "Tam: header + 6 düğme + footer (kare)")
internal fun fullTilePreview(context: Context) = preview(TilePreviewSamples.config())

@Preview(device = WearDevices.SMALL_ROUND, name = "4 düğme (küçük)")
@Preview(device = WearDevices.LARGE_ROUND, name = "4 düğme (büyük)")
internal fun fourButtonsPreview(context: Context) = preview(TilePreviewSamples.config(buttons = 4))

@Preview(device = WearDevices.SMALL_ROUND, name = "3 düğme, tek header (küçük)")
@Preview(device = WearDevices.LARGE_ROUND, name = "3 düğme, tek header (büyük)")
internal fun threeButtonsPreview(context: Context) = preview(TilePreviewSamples.config(header = 1, buttons = 3))

@Preview(device = WearDevices.LARGE_ROUND, name = "Düğmesiz")
internal fun headerOnlyPreview(context: Context) = preview(TilePreviewSamples.config(buttons = 0))
