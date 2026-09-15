package dev.yunuskorkmaz.evtile.mobile.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.shared.tile.ButtonCell
import dev.yunuskorkmaz.evtile.shared.tile.RowContent
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.shared.tile.TileDimens
import dev.yunuskorkmaz.evtile.shared.tile.TileGeometry
import dev.yunuskorkmaz.evtile.shared.tile.TileGeometryFitter
import dev.yunuskorkmaz.evtile.shared.tile.TileIcons
import dev.yunuskorkmaz.evtile.shared.tile.TileMetrics
import dev.yunuskorkmaz.evtile.shared.tile.TileTheme

// Saatteki tile'ın telefondaki yuvarlak taklidi. ProtoLayout değil; saatle aynı
// içerik (TileContent), yerleşim hesabı ve ölçüler, önizleme boyutuna ölçeklenmiş.
// Satıra dokunulunca onRowClick config'teki satır sırasıyla çağrılır.
@Composable
fun TilePreview(
    content: TileContent,
    geometry: TileGeometry,
    selectedRow: Int?,
    onRowClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = Color(content.accentColor ?: TileTheme.DEFAULT_ACCENT)
    val highlight = MaterialTheme.colorScheme.primary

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
            Text(stringResource(R.string.editor_preview_empty), color = Color(TileTheme.SECONDARY_TEXT), fontSize = s(TileDimens.TEXT_ROW_TEXT))
            return@BoxWithConstraints
        }

        val visible = content.rows.take(geometry.visibleRows)
        val metrics = content.metrics
        val valueColor = Color(if (content.stale) TileTheme.SECONDARY_TEXT else TileTheme.HEADER_VALUE)
        Column(
            modifier = Modifier.offset(y = d(geometry.verticalOffset)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            visible.forEachIndexed { index, row ->
                val gap = TileGeometryFitter.gapBefore(visible, index)
                if (gap > 0) Spacer(Modifier.height(d(gap)))
                val selected = row.sourceRow == selectedRow
                val description = stringResource(R.string.a11y_preview_row, row.sourceRow + 1, rowDescription(row))
                val selectedLabel = stringResource(R.string.editor_selected)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(d(SELECTION_CORNER)))
                        .then(if (selected) Modifier.border(d(SELECTION_BORDER), highlight, RoundedCornerShape(d(SELECTION_CORNER))) else Modifier)
                        .clickable(role = Role.Button) { onRowClick(row.sourceRow) }
                        .clearAndSetSemantics {
                            contentDescription = description
                            if (selected) stateDescription = selectedLabel
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val rowWidth = geometry.rowWidths[index]
                    val width = d(rowWidth)
                    when (row) {
                        is RowContent.Values -> Box(
                            Modifier
                                .width(width)
                                .height(d(metrics.valueRowHeight))
                                .background(Color(TileTheme.VALUE_CARD), RoundedCornerShape(d(TileDimens.VALUE_CARD_CORNER * metrics.scale))),
                            contentAlignment = Alignment.Center,
                        ) {
                            // Saatteki gibi: değerler önce, etiket kalan alana.
                            val labelWidth = TileGeometryFitter.valueLabelWidth(row, rowWidth, metrics)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (labelWidth > 0) {
                                    Box(Modifier.width(d(labelWidth)), contentAlignment = Alignment.CenterEnd) {
                                        Line(row.label, s(metrics.valueLabelText), Color(TileTheme.SECONDARY_TEXT))
                                    }
                                    Spacer(Modifier.width(d(TileDimens.VALUE_GAP)))
                                }
                                Line(row.values.joinToString(TileContent.VALUE_SEPARATOR), s(metrics.valueText), valueColor, bold = true)
                            }
                        }
                        is RowContent.BigValue -> Column(
                            modifier = Modifier.width(width).height(d(metrics.bigValueRowHeight)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Line(row.value, s(metrics.bigValueText), valueColor, bold = true)
                            if (row.label.isNotEmpty()) Line(row.label, s(metrics.bigValueLabelText), Color(TileTheme.SECONDARY_TEXT))
                        }
                        is RowContent.Title -> Box(Modifier.width(width).height(d(metrics.titleRowHeight)), contentAlignment = Alignment.Center) {
                            Line(row.text, s(metrics.titleText), Color(TileTheme.HEADER_VALUE), bold = true)
                        }
                        is RowContent.Text -> Box(Modifier.width(width).height(d(metrics.textRowHeight)), contentAlignment = Alignment.Center) {
                            Line(row.text, s(metrics.textRowText), Color(TileTheme.SECONDARY_TEXT))
                        }
                        is RowContent.Buttons -> Row(horizontalArrangement = Arrangement.spacedBy(d(TileDimens.BUTTON_GAP))) {
                            row.buttons.forEach { PreviewButton(it, geometry.buttonSize, accent, metrics, d, s) }
                        }
                    }
                }
            }
        }
    }
}

private fun rowDescription(row: RowContent): String = when (row) {
    is RowContent.Values -> listOf(row.label, row.values.joinToString(", ")).filter { it.isNotEmpty() }.joinToString(": ")
    is RowContent.BigValue -> listOf(row.label, row.value).filter { it.isNotEmpty() }.joinToString(": ")
    is RowContent.Title -> row.text
    is RowContent.Text -> row.text
    is RowContent.Buttons -> row.buttons.joinToString(", ") { it.label }
}

@Composable
private fun PreviewButton(cell: ButtonCell, size: Float, accent: Color, metrics: TileMetrics, d: (Float) -> Dp, s: (Float) -> TextUnit) {
    val shape = RoundedCornerShape(d(TileDimens.BUTTON_CORNER))
    val fill = when {
        cell.active -> accent
        !cell.actionable -> Color(TileTheme.BUTTON_PASSIVE_FILL)
        else -> Color(TileTheme.BUTTON_INACTIVE_FILL)
    }
    val labelColor = Color(
        when {
            !cell.actionable -> TileTheme.BUTTON_PASSIVE_LABEL
            cell.active -> TileTheme.BUTTON_ACTIVE_LABEL
            else -> TileTheme.BUTTON_INACTIVE_LABEL
        },
    )
    val icon = TileIcons.drawable(cell.icon)
    Column(
        modifier = Modifier.size(d(size)).background(fill, shape).padding(horizontal = d(TileDimens.BUTTON_LABEL_PADDING)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = labelColor, modifier = Modifier.size(d(metrics.buttonIconSize)))
            Spacer(Modifier.height(d(TileDimens.BUTTON_ICON_GAP)))
        }
        Line(cell.label, s(metrics.buttonLabelText), labelColor, maxLines = if (icon != null) 1 else TileDimens.BUTTON_LABEL_MAX_LINES)
    }
}

@Composable
private fun Line(text: String, size: TextUnit, color: Color, bold: Boolean = false, maxLines: Int = 1) {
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

private const val SELECTION_CORNER = 8f
private const val SELECTION_BORDER = 1.5f
