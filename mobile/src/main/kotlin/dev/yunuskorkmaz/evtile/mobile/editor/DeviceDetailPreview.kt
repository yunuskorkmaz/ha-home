package dev.yunuskorkmaz.evtile.mobile.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.shared.detail.DetailScreen
import dev.yunuskorkmaz.evtile.shared.tile.TileContent

// Detay ekranı önizlemesi. Tile önizlemesindeki mantığın aynısı: saatte çalışan
// composable'ın ta kendisi 226dp'lik sanal ekrana çizilip kutuya ölçekleniyor,
// böylece telefonda görünen ile saatte görünen aynı oluyor. Kaydırma da çalışır.
@Composable
fun DeviceDetailPreview(
    content: TileContent,
    selectedRow: Int?,
    onRowClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = Dimens.previewSize,
) {
    val scale = size.value / Dimens.PREVIEW_WATCH_DIAMETER_DP
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        DetailScreen(
            content = content,
            onButtonClick = {},
            modifier = Modifier
                .requiredSize(Dimens.PREVIEW_WATCH_DIAMETER_DP.dp)
                .graphicsLayer(scaleX = scale, scaleY = scale),
            selectableRows = true,
            selectedRow = selectedRow,
            onRowClick = onRowClick,
        )
    }
}
