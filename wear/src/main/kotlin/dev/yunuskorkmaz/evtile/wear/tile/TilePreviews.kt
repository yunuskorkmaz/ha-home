package dev.yunuskorkmaz.evtile.wear.tile

import android.content.Context
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.tiles.tooling.preview.Preview
import androidx.wear.tiles.tooling.preview.TilePreviewData
import androidx.wear.tiles.tooling.preview.TilePreviewHelper
import androidx.wear.tooling.preview.devices.WearDevices
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.shared.tile.TileIcons

// Android Studio'da tile önizlemeleri; yerleşim hesabının küçük ekranda
// satır gizlediği durumlar burada görünür.

private fun preview(context: Context, tile: TileConfig) = TilePreviewData(
    onTileResourceRequest = { _ ->
        val resources = ResourceBuilders.Resources.Builder()
        TileIcons.selectable.forEach { icon ->
            TileIcons.drawable(icon)?.let { drawable ->
                resources.addIdToImageMapping(
                    TileIcons.resourceId(icon),
                    ResourceBuilders.ImageResource.Builder()
                        .setAndroidResourceByResId(ResourceBuilders.AndroidImageResourceByResId.Builder().setResourceId(drawable).build())
                        .build(),
                )
            }
        }
        resources.build()
    },
) { request ->
    TilePreviewHelper.singleTimelineEntryTileBuilder(
        tileLayout(context, request.deviceConfiguration, TileContent.from(tile, TilePreviewSamples.values(tile))),
    ).build()
}

@Preview(device = WearDevices.SMALL_ROUND, name = "İklim + düğmeler (küçük)")
@Preview(device = WearDevices.LARGE_ROUND, name = "İklim + düğmeler (büyük)")
internal fun climatePreview(context: Context) = preview(context, TilePreviewSamples.climateAndButtons)

@Preview(device = WearDevices.SMALL_ROUND, name = "Işıklar (küçük)")
@Preview(device = WearDevices.LARGE_ROUND, name = "Işıklar (büyük)")
internal fun lightsPreview(context: Context) = preview(context, TilePreviewSamples.lights)

@Preview(device = WearDevices.LARGE_ROUND, name = "Dışarısı")
internal fun outdoorPreview(context: Context) = preview(context, TilePreviewSamples.outdoor)
