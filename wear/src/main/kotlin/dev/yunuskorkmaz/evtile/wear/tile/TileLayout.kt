package dev.yunuskorkmaz.evtile.wear.tile

import android.content.Context
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.Box
import androidx.wear.protolayout.LayoutElementBuilders.Column
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.LayoutElementBuilders.Row
import androidx.wear.protolayout.LayoutElementBuilders.Spacer
import androidx.wear.protolayout.LayoutElementBuilders.Text
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.types.layoutString
import dev.yunuskorkmaz.evtile.shared.tile.ButtonCell
import dev.yunuskorkmaz.evtile.shared.tile.HeaderCell
import dev.yunuskorkmaz.evtile.shared.tile.ScreenShape
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.shared.tile.TileDimens
import dev.yunuskorkmaz.evtile.shared.tile.TileGeometryFitter
import dev.yunuskorkmaz.evtile.shared.tile.TileTheme
import dev.yunuskorkmaz.evtile.wear.R

private const val MESSAGE_MAX_LINES = 3

// Yapılandırma henüz gelmemişken gösterilen tile.
fun notConfiguredLayout(context: Context, deviceParameters: DeviceParameters): LayoutElement =
    messageLayout(context, deviceParameters, context.getString(R.string.tile_not_configured))

// Config var ama header, düğme ve footer'ın hiçbiri seçilmemiş.
fun emptyLayout(context: Context, deviceParameters: DeviceParameters): LayoutElement =
    messageLayout(context, deviceParameters, context.getString(R.string.tile_empty_layout))

private fun messageLayout(context: Context, deviceParameters: DeviceParameters, message: String): LayoutElement =
    materialScope(context, deviceParameters) {
        primaryLayout(mainSlot = { text(message.layoutString, maxLines = MESSAGE_MAX_LINES) })
    }

fun tileLayout(deviceParameters: DeviceParameters, content: TileContent): LayoutElement {
    val geometry = TileGeometryFitter.fit(
        screen = ScreenShape(
            widthDp = deviceParameters.screenWidthDp.toFloat(),
            heightDp = deviceParameters.screenHeightDp.toFloat(),
            isRound = deviceParameters.screenShape == DeviceParametersBuilders.SCREEN_SHAPE_ROUND,
        ),
        headerCount = content.header.size,
        buttonRows = content.buttonRows,
        hasFooter = content.footer != null,
    )
    val accent = content.accentColor ?: TileTheme.DEFAULT_ACCENT

    val sections = buildList {
        if (geometry.showHeader) add(headerRow(content.header, geometry.headerWidth))
        if (content.buttons.isNotEmpty()) add(buttonGrid(content, geometry.buttonSize, accent))
        if (geometry.showFooter && content.footer != null) add(footerRow(content.footer!!, geometry.footerWidth))
    }

    val column = Column.Builder()
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
    sections.forEachIndexed { index, section ->
        if (index > 0) column.addContent(verticalSpace(TileDimens.SECTION_GAP))
        column.addContent(section)
    }

    // Üst boşluk 2×kayma: ortalanmış içerik merkezden kayma kadar aşağı iner.
    return Box.Builder()
        .setWidth(expand())
        .setHeight(expand())
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
        .setModifiers(
            ModifiersBuilders.Modifiers.Builder()
                .setPadding(ModifiersBuilders.Padding.Builder().setTop(dp(2 * geometry.verticalOffset)).build())
                .build(),
        )
        .addContent(column.build())
        .build()
}

private fun headerRow(cells: List<HeaderCell>, width: Float): LayoutElement {
    val cellWidth = width / cells.size
    val row = Row.Builder()
        .setWidth(dp(width))
        .setHeight(dp(TileDimens.HEADER_HEIGHT))
        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
    for (cell in cells) {
        row.addContent(
            Column.Builder()
                .setWidth(dp(cellWidth))
                .setModifiers(
                    ModifiersBuilders.Modifiers.Builder()
                        .setPadding(
                            ModifiersBuilders.Padding.Builder()
                                .setStart(dp(TileDimens.HEADER_CELL_PADDING))
                                .setEnd(dp(TileDimens.HEADER_CELL_PADDING))
                                .build(),
                        )
                        .build(),
                )
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .addContent(singleLineText(cell.value, TileDimens.HEADER_VALUE_TEXT, TileTheme.HEADER_VALUE, bold = true))
                .addContent(singleLineText(cell.label, TileDimens.HEADER_LABEL_TEXT, TileTheme.SECONDARY_TEXT))
                .build(),
        )
    }
    return row.build()
}

private fun buttonGrid(content: TileContent, size: Float, accent: Int): LayoutElement {
    val grid = Column.Builder().setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
    var index = 0
    content.buttonRows.forEachIndexed { rowIndex, count ->
        if (rowIndex > 0) grid.addContent(verticalSpace(TileDimens.BUTTON_GAP))
        val row = Row.Builder().setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
        repeat(count) { column ->
            if (column > 0) row.addContent(horizontalSpace(TileDimens.BUTTON_GAP))
            row.addContent(button(content.buttons[index++], size, accent))
        }
        grid.addContent(row.build())
    }
    return grid.build()
}

private fun button(cell: ButtonCell, size: Float, accent: Int): LayoutElement {
    val background = ModifiersBuilders.Background.Builder()
        .setColor(argb(if (cell.active) accent else TileTheme.BUTTON_INACTIVE_FILL))
        .setCorner(ModifiersBuilders.Corner.Builder().setRadius(dp(TileDimens.BUTTON_CORNER)).build())
        .build()
    val modifiers = ModifiersBuilders.Modifiers.Builder()
        .setBackground(background)
        .setSemantics(ModifiersBuilders.Semantics.Builder().setContentDescription(cell.label).build())
    if (!cell.active) {
        modifiers.setBorder(
            ModifiersBuilders.Border.Builder()
                .setWidth(dp(TileDimens.BUTTON_BORDER))
                .setColor(argb(TileTheme.BUTTON_INACTIVE_BORDER))
                .build(),
        )
    }
    // Dokunma işleme 6. adımda; LoadAction yeni bir tile isteği tetikler ve
    // lastClickableId bu id olur.
    if (cell.actionable) {
        modifiers.setClickable(
            ModifiersBuilders.Clickable.Builder()
                .setId(cell.clickableId)
                .setOnClick(ActionBuilders.LoadAction.Builder().build())
                .build(),
        )
    }
    val labelColor = when {
        !cell.actionable -> TileTheme.BUTTON_PASSIVE_LABEL
        cell.active -> TileTheme.BUTTON_ACTIVE_LABEL
        else -> TileTheme.BUTTON_INACTIVE_LABEL
    }
    return Box.Builder()
        .setWidth(dp(size))
        .setHeight(dp(size))
        .setModifiers(modifiers.build())
        .addContent(
            Box.Builder()
                .setWidth(dp(size - 2 * TileDimens.BUTTON_LABEL_PADDING))
                .addContent(
                    text(cell.label, TileDimens.BUTTON_LABEL_TEXT, labelColor, maxLines = TileDimens.BUTTON_LABEL_MAX_LINES),
                )
                .build(),
        )
        .build()
}

private fun footerRow(text: String, width: Float): LayoutElement =
    Box.Builder()
        .setWidth(dp(width))
        .setHeight(dp(TileDimens.FOOTER_HEIGHT))
        .addContent(singleLineText(text, TileDimens.FOOTER_TEXT, TileTheme.SECONDARY_TEXT))
        .build()

private fun singleLineText(value: String, sizeSp: Float, color: Int, bold: Boolean = false): LayoutElement =
    text(value, sizeSp, color, maxLines = 1, bold = bold)

private fun text(value: String, sizeSp: Float, color: Int, maxLines: Int, bold: Boolean = false): LayoutElement =
    Text.Builder()
        .setText(value)
        .setMaxLines(maxLines)
        .setMultilineAlignment(LayoutElementBuilders.TEXT_ALIGN_CENTER)
        .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE)
        .setFontStyle(
            LayoutElementBuilders.FontStyle.Builder()
                .setSize(sp(sizeSp))
                .setColor(argb(color))
                .setWeight(
                    if (bold) LayoutElementBuilders.FONT_WEIGHT_BOLD else LayoutElementBuilders.FONT_WEIGHT_NORMAL,
                )
                .build(),
        )
        .build()

private fun verticalSpace(height: Float): LayoutElement = Spacer.Builder().setHeight(dp(height)).build()

private fun horizontalSpace(width: Float): LayoutElement = Spacer.Builder().setWidth(dp(width)).build()
