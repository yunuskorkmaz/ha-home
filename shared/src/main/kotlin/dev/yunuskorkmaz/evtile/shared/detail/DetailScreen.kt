package dev.yunuskorkmaz.evtile.shared.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text as WearText
import dev.yunuskorkmaz.evtile.shared.config.ButtonStyle
import dev.yunuskorkmaz.evtile.shared.config.IconPosition
import dev.yunuskorkmaz.evtile.shared.tile.ButtonCell
import dev.yunuskorkmaz.evtile.shared.tile.RowContent
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.shared.tile.TileDimens
import dev.yunuskorkmaz.evtile.shared.tile.TileIcons
import dev.yunuskorkmaz.evtile.shared.tile.TileTheme

// Tile'a dokununca açılan kaydırmalı ekran. Tile ile aynı TileContent'ten çizilir;
// fark yalnızca sığma sınırının olmaması ve satırların ekran genişliğini kaplaması.
// Saatteki DetailActivity ve telefondaki önizleme bu tek composable'ı kullanır.
@Composable
fun DetailScreen(
    content: TileContent,
    onButtonClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    listState: ScalingLazyListState = rememberScalingLazyListState(),
    // Editör önizlemesi: seçili satır çerçevelenir, satıra dokunmak onu seçer.
    selectableRows: Boolean = false,
    selectedRow: Int? = null,
    onRowClick: (Int) -> Unit = {},
) {
    val accent = Color(content.accentColor ?: TileTheme.DEFAULT_ACCENT)
    val valueColor = Color(if (content.stale) TileTheme.SECONDARY_TEXT else TileTheme.HEADER_VALUE)
    MaterialTheme {
        Box(modifier.fillMaxSize().background(Color.Black)) {
            ScalingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items(content.rows) { row ->
                    val rowModifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SIDE_PADDING)
                        .let { if (selectableRows) it.clickable { onRowClick(row.sourceRow) } else it }
                        .let {
                            if (selectableRows && row.sourceRow == selectedRow) {
                                it.border(TileDimens.SELECTION_BORDER.dp, accent, RoundedCornerShape(CARD_CORNER))
                            } else {
                                it
                            }
                        }
                    when (row) {
                        is RowContent.Values -> ValuesRow(row, valueColor, rowModifier)
                        is RowContent.BigValue -> BigValueRow(row, valueColor, rowModifier)
                        is RowContent.Title -> TitleRow(row, rowModifier)
                        is RowContent.Text -> TextRow(row, rowModifier)
                        is RowContent.Buttons -> ButtonsRow(row, accent, onButtonClick, rowModifier)
                    }
                }
            }
        }
    }
}

@Composable
private fun ValuesRow(row: RowContent.Values, valueColor: Color, modifier: Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(CARD_CORNER))
            .background(if (row.card) Color(TileTheme.VALUE_CARD) else Color.Transparent)
            .padding(horizontal = CARD_PADDING, vertical = CARD_PADDING_V),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TileDimens.VALUE_GAP.dp),
    ) {
        if (row.label.isNotEmpty()) {
            WearText(
                row.label,
                color = Color(TileTheme.SECONDARY_TEXT),
                fontSize = (TileDimens.VALUE_LABEL_TEXT * row.labelScale).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        row.values.forEachIndexed { index, value ->
            WearText(
                value,
                color = valueColor,
                fontSize = (TileDimens.VALUE_TEXT * row.valueScale(index)).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BigValueRow(row: RowContent.BigValue, valueColor: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        WearText(
            row.value,
            color = valueColor,
            fontSize = (TileDimens.BIG_VALUE_TEXT * row.scale).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        if (row.label.isNotEmpty()) {
            WearText(
                row.label,
                color = Color(TileTheme.SECONDARY_TEXT),
                fontSize = (TileDimens.BIG_VALUE_LABEL_TEXT * row.scale).sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TitleRow(row: RowContent.Title, modifier: Modifier) {
    WearText(
        row.text,
        color = Color(TileTheme.HEADER_VALUE),
        fontSize = (TileDimens.TITLE_TEXT * row.scale).sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

@Composable
private fun TextRow(row: RowContent.Text, modifier: Modifier) {
    WearText(
        row.text,
        color = Color(TileTheme.SECONDARY_TEXT),
        fontSize = (TileDimens.TEXT_ROW_TEXT * row.scale).sp,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

// Tile'da düğmeler satır genişliğini paylaşır; burada da öyle, ama kaydırmalı
// ekranda yer bol olduğu için hap düğmeler tam genişlik kaplar.
@Composable
private fun ButtonsRow(row: RowContent.Buttons, accent: Color, onClick: (String) -> Unit, modifier: Modifier) {
    if (row.style == ButtonStyle.PILL) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(TileDimens.BUTTON_GAP.dp)) {
            row.buttons.forEach { PillButton(it, row.iconPosition, accent, onClick, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(TileDimens.BUTTON_GAP.dp)) {
            row.buttons.forEach { SquareButton(it, row.iconPosition, accent, onClick, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun PillButton(cell: ButtonCell, position: IconPosition, accent: Color, onClick: (String) -> Unit, modifier: Modifier) {
    val shell = modifier
        .height(TileDimens.PILL_HEIGHT.dp)
        .clip(RoundedCornerShape(percent = PILL_CORNER_PERCENT))
        .background(fillOf(cell, accent))
        .let { if (cell.actionable) it.clickable { onClick(cell.clickableId) } else it }
        .padding(horizontal = TileDimens.PILL_PADDING.dp)
    when (position) {
        IconPosition.ONLY -> Box(shell, contentAlignment = Alignment.Center) { ButtonIcon(cell, labelOf(cell)) }
        IconPosition.TOP -> Column(
            shell,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ButtonIcon(cell, labelOf(cell))
            PillLabel(cell)
        }
        IconPosition.START -> Row(
            shell,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TileDimens.PILL_ICON_GAP.dp, Alignment.CenterHorizontally),
        ) {
            ButtonIcon(cell, labelOf(cell))
            PillLabel(cell)
        }
    }
}

@Composable
private fun PillLabel(cell: ButtonCell) = WearText(
    cell.label,
    color = labelOf(cell),
    fontSize = (TileDimens.BUTTON_LABEL_TEXT * cell.scale).sp,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun SquareButton(cell: ButtonCell, position: IconPosition, accent: Color, onClick: (String) -> Unit, modifier: Modifier) {
    Column(
        modifier = modifier
            .height(TileDimens.BUTTON_MAX_SIZE.dp)
            .clip(RoundedCornerShape(TileDimens.BUTTON_CORNER.dp))
            .background(fillOf(cell, accent))
            .let { if (cell.actionable) it.clickable { onClick(cell.clickableId) } else it }
            .padding(TileDimens.BUTTON_LABEL_PADDING.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ButtonIcon(cell, labelOf(cell))
        if (position != IconPosition.ONLY) {
            WearText(
                cell.label,
                color = labelOf(cell),
                fontSize = (TileDimens.BUTTON_LABEL_TEXT * cell.scale).sp,
                maxLines = TileDimens.BUTTON_LABEL_MAX_LINES,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ButtonIcon(cell: ButtonCell, tint: Color) {
    val drawable = TileIcons.drawable(cell.icon) ?: return
    androidx.compose.foundation.Image(
        painter = painterResource(drawable),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = Modifier.size((TileDimens.BUTTON_ICON_SIZE * cell.scale).dp),
    )
}

private fun fillOf(cell: ButtonCell, accent: Color): Color = when {
    !cell.actionable -> Color(TileTheme.BUTTON_PASSIVE_FILL)
    cell.active -> accent
    else -> Color(TileTheme.BUTTON_INACTIVE_FILL)
}

private fun labelOf(cell: ButtonCell): Color = when {
    !cell.actionable -> Color(TileTheme.BUTTON_PASSIVE_LABEL)
    cell.active -> Color(TileTheme.BUTTON_ACTIVE_LABEL)
    else -> Color(TileTheme.BUTTON_INACTIVE_LABEL)
}

private val SIDE_PADDING = 8.dp
private val CARD_CORNER = TileDimens.VALUE_CARD_CORNER.dp
private val CARD_PADDING = TileDimens.VALUE_CARD_PADDING.dp
private val CARD_PADDING_V = 6.dp
private const val PILL_CORNER_PERCENT = 50

// Tile'a dokununca detay ekranı açılır; hangi tile olduğunu activity'ye bu extra taşır.
const val EXTRA_TILE_INDEX = "tileIndex"

// Detay ekranını açan tıklama, tile'ın kök öğesine bu id ile bağlanır.
const val DETAIL_CLICKABLE_ID = "detail"
