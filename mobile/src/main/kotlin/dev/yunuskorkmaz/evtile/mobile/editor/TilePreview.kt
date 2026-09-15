package dev.yunuskorkmaz.evtile.mobile.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.shared.tile.ButtonCell
import dev.yunuskorkmaz.evtile.shared.tile.ScreenShape
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.shared.tile.TileDimens
import dev.yunuskorkmaz.evtile.shared.tile.TileGeometryFitter
import dev.yunuskorkmaz.evtile.shared.tile.TileTheme

// Saatteki tile'ın telefondaki yuvarlak taklidi. ProtoLayout değil; saatle aynı
// içerik (TileContent), yerleşim hesabı ve ölçüler, önizleme boyutuna ölçeklenmiş.
@Composable
fun TilePreview(content: TileContent, modifier: Modifier = Modifier) {
    val geometry = remember(content) {
        TileGeometryFitter.fit(
            screen = ScreenShape(Dimens.PREVIEW_WATCH_DIAMETER_DP, Dimens.PREVIEW_WATCH_DIAMETER_DP, isRound = true),
            headerCount = content.header.size,
            buttonRows = content.buttonRows,
            hasFooter = content.footer != null,
        )
    }
    val accent = Color(content.accentColor ?: TileTheme.DEFAULT_ACCENT)

    BoxWithConstraints(
        modifier = modifier
            .size(Dimens.previewSize)
            .clip(CircleShape)
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        val scale = maxWidth.value / Dimens.PREVIEW_WATCH_DIAMETER_DP
        val density = LocalDensity.current
        val d: (Float) -> Dp = { (it * scale).dp }
        // Yazı telefonun yazı boyutu ayarından bağımsız, saatle orantılı kalsın.
        val s: (Float) -> TextUnit = { with(density) { (it * scale).dp.toSp() } }

        if (content.isEmpty) {
            Text(stringResource(R.string.editor_preview_empty), color = Color(TileTheme.SECONDARY_TEXT), fontSize = s(TileDimens.FOOTER_TEXT))
            return@BoxWithConstraints
        }

        Column(
            modifier = Modifier.offset(y = d(geometry.verticalOffset)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(d(TileDimens.SECTION_GAP)),
        ) {
            if (geometry.showHeader) {
                Row(Modifier.width(d(geometry.headerWidth)).height(d(TileDimens.HEADER_HEIGHT))) {
                    for (cell in content.header) {
                        Column(
                            modifier = Modifier.weight(1f).padding(horizontal = d(TileDimens.HEADER_CELL_PADDING)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            SingleLine(cell.value, s(TileDimens.HEADER_VALUE_TEXT), Color(TileTheme.HEADER_VALUE), bold = true)
                            SingleLine(cell.label, s(TileDimens.HEADER_LABEL_TEXT), Color(TileTheme.SECONDARY_TEXT))
                        }
                    }
                }
            }
            if (content.buttons.isNotEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(d(TileDimens.BUTTON_GAP)),
                ) {
                    var index = 0
                    for (count in content.buttonRows) {
                        Row(horizontalArrangement = Arrangement.spacedBy(d(TileDimens.BUTTON_GAP))) {
                            repeat(count) {
                                PreviewButton(content.buttons[index++], geometry.buttonSize, accent, d, s)
                            }
                        }
                    }
                }
            }
            if (geometry.showFooter && content.footer != null) {
                Box(Modifier.width(d(geometry.footerWidth)), contentAlignment = Alignment.Center) {
                    SingleLine(content.footer!!, s(TileDimens.FOOTER_TEXT), Color(TileTheme.SECONDARY_TEXT))
                }
            }
        }
    }
}

@Composable
private fun PreviewButton(cell: ButtonCell, size: Float, accent: Color, d: (Float) -> Dp, s: (Float) -> TextUnit) {
    val shape = RoundedCornerShape(d(TileDimens.BUTTON_CORNER))
    val fill = if (cell.active) accent else Color(TileTheme.BUTTON_INACTIVE_FILL)
    var modifier = Modifier.size(d(size)).background(fill, shape)
    if (!cell.active) {
        modifier = modifier.border(d(TileDimens.BUTTON_BORDER), Color(TileTheme.BUTTON_INACTIVE_BORDER), shape)
    }
    val labelColor = when {
        !cell.actionable -> TileTheme.BUTTON_PASSIVE_LABEL
        cell.active -> TileTheme.BUTTON_ACTIVE_LABEL
        else -> TileTheme.BUTTON_INACTIVE_LABEL
    }
    Box(modifier.padding(horizontal = d(TileDimens.BUTTON_LABEL_PADDING)), contentAlignment = Alignment.Center) {
        SingleLine(cell.label, s(TileDimens.BUTTON_LABEL_TEXT), Color(labelColor), maxLines = TileDimens.BUTTON_LABEL_MAX_LINES)
    }
}

@Composable
private fun SingleLine(text: String, size: TextUnit, color: Color, bold: Boolean = false, maxLines: Int = 1) {
    Text(
        text = text,
        fontSize = size,
        color = color,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        lineHeight = size,
    )
}
