package dev.yunuskorkmaz.evtile.mobile.editor

import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.tiles.renderer.TileRenderer
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.shared.tile.TileResources
import dev.yunuskorkmaz.evtile.shared.tile.emptyLayout
import dev.yunuskorkmaz.evtile.shared.tile.selectedRowOf
import dev.yunuskorkmaz.evtile.shared.tile.tileLayout

// Önizleme, saatteki çizimin taklidi değil: aynı ProtoLayout layout'u saatin çizicisiyle
// (tiles-renderer) telefonda çizilir. Layout 226dp'lik sanal ekrana çizilir, sonra
// önizleme kutusuna ölçeklenir. Satıra dokunmak editörde o satırı seçer.
@Composable
fun DeviceTilePreview(
    content: TileContent,
    selectedRow: Int?,
    onRowClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = Dimens.previewSize,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val currentOnRowClick by rememberUpdatedState(onRowClick)

    val device = remember(density) {
        DeviceParametersBuilders.DeviceParameters.Builder()
            .setScreenWidthDp(Dimens.PREVIEW_WATCH_DIAMETER_DP.toInt())
            .setScreenHeightDp(Dimens.PREVIEW_WATCH_DIAMETER_DP.toInt())
            .setScreenDensity(density)
            .setScreenShape(DeviceParametersBuilders.SCREEN_SHAPE_ROUND)
            .setDevicePlatform(DeviceParametersBuilders.DEVICE_PLATFORM_WEAR_OS)
            .build()
    }
    val layout = remember(content, selectedRow, device) {
        LayoutElementBuilders.Layout.fromLayoutElement(
            if (content.isEmpty) {
                emptyLayout(context, device)
            } else {
                tileLayout(context, device, content, selectableRows = true, selectedRow = selectedRow)
            },
        )
    }
    val resources = remember { TileResources.build() }
    val scale = size.value / Dimens.PREVIEW_WATCH_DIAMETER_DP

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier
                .requiredSize(Dimens.PREVIEW_WATCH_DIAMETER_DP.dp)
                .graphicsLayer(scaleX = scale, scaleY = scale),
            factory = { FrameLayout(it) },
            update = { frame ->
                val executor = ContextCompat.getMainExecutor(frame.context)
                val renderer = TileRenderer(frame.context, executor) { state ->
                    selectedRowOf(state.lastClickableId)?.let(currentOnRowClick)
                }
                val inflated = renderer.inflateAsync(layout, resources, frame)
                inflated.addListener(
                    {
                        // Yeni çizim eklendi; önceki çizimi kaldır.
                        while (frame.childCount > 1) frame.removeViewAt(0)
                    },
                    executor,
                )
            },
        )
    }
}
