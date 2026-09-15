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
import androidx.wear.protolayout.TypeBuilders
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.types.layoutString
import dev.yunuskorkmaz.evtile.shared.tile.ButtonCell
import dev.yunuskorkmaz.evtile.shared.tile.RowContent
import dev.yunuskorkmaz.evtile.shared.tile.ScreenShape
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.shared.tile.TileDimens
import dev.yunuskorkmaz.evtile.shared.config.TileIcon
import dev.yunuskorkmaz.evtile.shared.tile.TileGeometryFitter
import dev.yunuskorkmaz.evtile.shared.tile.TileIcons
import dev.yunuskorkmaz.evtile.shared.tile.TileMetrics
import dev.yunuskorkmaz.evtile.shared.tile.TileTheme
import dev.yunuskorkmaz.evtile.wear.R

private const val MESSAGE_MAX_LINES = 3

// Yapılandırma henüz gelmemişken gösterilen tile.
fun notConfiguredLayout(context: Context, deviceParameters: DeviceParameters): LayoutElement =
    messageLayout(context, deviceParameters, context.getString(R.string.tile_not_configured))

// HA token'ı reddetti; düğmeler işe yaramayacağı için yalnızca yönlendirme.
fun unauthorizedLayout(context: Context, deviceParameters: DeviceParameters): LayoutElement =
    messageLayout(context, deviceParameters, context.getString(R.string.tile_unauthorized))

fun errorLayout(context: Context, deviceParameters: DeviceParameters): LayoutElement =
    messageLayout(context, deviceParameters, context.getString(R.string.tile_error))

// Config var ama bu tile'da çizilecek satır yok.
fun emptyLayout(context: Context, deviceParameters: DeviceParameters): LayoutElement =
    messageLayout(context, deviceParameters, context.getString(R.string.tile_empty_layout))

private fun messageLayout(context: Context, deviceParameters: DeviceParameters, message: String): LayoutElement =
    materialScope(context, deviceParameters) {
        primaryLayout(mainSlot = { text(message.layoutString, maxLines = MESSAGE_MAX_LINES) })
    }

fun tileLayout(context: Context, deviceParameters: DeviceParameters, content: TileContent): LayoutElement {
    val screen = ScreenShape(
        widthDp = deviceParameters.screenWidthDp.toFloat(),
        heightDp = deviceParameters.screenHeightDp.toFloat(),
        isRound = deviceParameters.screenShape == DeviceParametersBuilders.SCREEN_SHAPE_ROUND,
    )
    val metrics = content.metrics
    val geometry = TileGeometryFitter.fit(screen, content.rows, metrics)
    val accent = content.accentColor ?: TileTheme.DEFAULT_ACCENT
    val valueColor = if (content.stale) TileTheme.SECONDARY_TEXT else TileTheme.HEADER_VALUE
    val stateLabels = StateLabels(context.getString(R.string.a11y_on), context.getString(R.string.a11y_off))
    val visible = content.rows.take(geometry.visibleRows)

    val column = Column.Builder().setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
    visible.forEachIndexed { index, row ->
        val gap = TileGeometryFitter.gapBefore(visible, index)
        if (gap > 0) column.addContent(Spacer.Builder().setHeight(dp(gap)).build())
        val width = geometry.rowWidths[index]
        column.addContent(
            when (row) {
                is RowContent.Values -> valueRow(row, width, valueColor, metrics)
                is RowContent.BigValue -> bigValueRow(row, width, valueColor, metrics)
                is RowContent.Title -> textBox(row.text, width, metrics.titleRowHeight, metrics.titleText, TileTheme.HEADER_VALUE, bold = true)
                is RowContent.Text -> textBox(row.text, width, metrics.textRowHeight, metrics.textRowText, TileTheme.SECONDARY_TEXT)
                is RowContent.Buttons -> buttonRow(row, geometry.buttonSize, accent, stateLabels, metrics)
            },
        )
    }

    // Kayma için boşluk 2×kayma: ortalanmış içerik merkezden kayma kadar iner/çıkar.
    val shift = geometry.verticalOffset
    val padding = ModifiersBuilders.Padding.Builder()
    if (shift > 0) padding.setTop(dp(2 * shift)) else if (shift < 0) padding.setBottom(dp(-2 * shift))
    return Box.Builder()
        .setWidth(expand())
        .setHeight(expand())
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
        .setModifiers(ModifiersBuilders.Modifiers.Builder().setPadding(padding.build()).build())
        .addContent(column.build())
        .build()
}

// "Salon  25.4°  36%" yuvarlatılmış kart içinde: değerler önce yerleşir, etiket
// kalan alana sığar ("…" ile kesilir).
private fun valueRow(row: RowContent.Values, width: Float, valueColor: Int, metrics: TileMetrics): LayoutElement {
    val labelWidth = TileGeometryFitter.valueLabelWidth(row, width, metrics)
    val line = Row.Builder().setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
    if (labelWidth > 0) {
        line.addContent(
            Box.Builder()
                .setWidth(dp(labelWidth))
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_END)
                .addContent(text(row.label, metrics.valueLabelText, TileTheme.SECONDARY_TEXT, maxLines = 1))
                .build(),
        )
        line.addContent(Spacer.Builder().setWidth(dp(TileDimens.VALUE_GAP)).build())
    }
    line.addContent(text(row.values.joinToString(TileContent.VALUE_SEPARATOR), metrics.valueText, valueColor, maxLines = 1, bold = true))
    val description = listOf(row.label, row.values.joinToString(", ")).filter { it.isNotEmpty() }.joinToString(": ")
    return Box.Builder()
        .setWidth(dp(width))
        .setHeight(dp(metrics.valueRowHeight))
        .setModifiers(
            ModifiersBuilders.Modifiers.Builder()
                .setBackground(
                    ModifiersBuilders.Background.Builder()
                        .setColor(argb(TileTheme.VALUE_CARD))
                        .setCorner(ModifiersBuilders.Corner.Builder().setRadius(dp(TileDimens.VALUE_CARD_CORNER * metrics.scale)).build())
                        .build(),
                )
                .setSemantics(ModifiersBuilders.Semantics.Builder().setContentDescription(description).build())
                .build(),
        )
        .addContent(line.build())
        .build()
}

private fun bigValueRow(row: RowContent.BigValue, width: Float, valueColor: Int, metrics: TileMetrics): LayoutElement {
    val column = Column.Builder()
        .setWidth(dp(width))
        .setHeight(dp(metrics.bigValueRowHeight))
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
        .setModifiers(semantics(listOf(row.label, row.value).filter { it.isNotEmpty() }.joinToString(": ")))
        .addContent(text(row.value, metrics.bigValueText, valueColor, maxLines = 1, bold = true))
    if (row.label.isNotEmpty()) {
        column.addContent(text(row.label, metrics.bigValueLabelText, TileTheme.SECONDARY_TEXT, maxLines = 1))
    }
    return column.build()
}

private fun textBox(value: String, width: Float, height: Float, sizeSp: Float, color: Int, bold: Boolean = false): LayoutElement =
    Box.Builder()
        .setWidth(dp(width))
        .setHeight(dp(height))
        .addContent(text(value, sizeSp, color, maxLines = 1, bold = bold))
        .build()

private data class StateLabels(val on: String, val off: String)

private fun semantics(description: String) =
    ModifiersBuilders.Modifiers.Builder()
        .setSemantics(ModifiersBuilders.Semantics.Builder().setContentDescription(description).build())
        .build()

private fun buttonRow(row: RowContent.Buttons, size: Float, accent: Int, stateLabels: StateLabels, metrics: TileMetrics): LayoutElement {
    val builder = Row.Builder().setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
    row.buttons.forEachIndexed { index, cell ->
        if (index > 0) builder.addContent(Spacer.Builder().setWidth(dp(TileDimens.BUTTON_GAP)).build())
        builder.addContent(button(cell, size, accent, stateLabels, metrics))
    }
    return builder.build()
}

private fun button(cell: ButtonCell, size: Float, accent: Int, stateLabels: StateLabels, metrics: TileMetrics): LayoutElement {
    val fill = when {
        cell.active -> accent
        !cell.actionable -> TileTheme.BUTTON_PASSIVE_FILL
        else -> TileTheme.BUTTON_INACTIVE_FILL
    }
    val background = ModifiersBuilders.Background.Builder()
        .setColor(argb(fill))
        .setCorner(ModifiersBuilders.Corner.Builder().setRadius(dp(TileDimens.BUTTON_CORNER)).build())
        .build()
    // Erişilebilirlik: aç/kapa entity'si "anahtar, açık/kapalı", sahne/buton "düğme".
    val semantics = ModifiersBuilders.Semantics.Builder().setContentDescription(cell.label)
    if (cell.actionable) {
        if (cell.toggleable) {
            semantics.setRole(ModifiersBuilders.SEMANTICS_ROLE_SWITCH)
                .setStateDescription(TypeBuilders.StringProp.Builder(if (cell.active) stateLabels.on else stateLabels.off).build())
        } else {
            semantics.setRole(ModifiersBuilders.SEMANTICS_ROLE_BUTTON)
        }
    }
    val modifiers = ModifiersBuilders.Modifiers.Builder()
        .setBackground(background)
        .setSemantics(semantics.build())
    // LoadAction yeni bir tile isteği tetikler; o istekte lastClickableId bu id olur.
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
    // Simge varsa üstte simge, altta tek satır etiket; yoksa etiket iki satıra kadar.
    val inner = Column.Builder()
        .setWidth(dp(size - 2 * TileDimens.BUTTON_LABEL_PADDING))
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
    val hasIcon = cell.icon != TileIcon.NONE
    if (hasIcon) {
        inner.addContent(iconImage(cell.icon, metrics.buttonIconSize, labelColor))
        inner.addContent(Spacer.Builder().setHeight(dp(TileDimens.BUTTON_ICON_GAP)).build())
    }
    inner.addContent(
        text(cell.label, metrics.buttonLabelText, labelColor, maxLines = if (hasIcon) 1 else TileDimens.BUTTON_LABEL_MAX_LINES),
    )
    return Box.Builder()
        .setWidth(dp(size))
        .setHeight(dp(size))
        .setModifiers(modifiers.build())
        .addContent(inner.build())
        .build()
}

// Simge, onTileResourcesRequest'te kimliğiyle tanımlanan resource'a bağlanır. ProtoLayout
// 1.4'teki ProtoLayoutScope ile satır içi resource API'si tile kaynak akışının tamamen
// taşınmasını gerektirdiği için şimdilik kimlik tabanlı (deprecated) API kullanılıyor.
@Suppress("DEPRECATION")
private fun iconImage(icon: TileIcon, size: Float, tint: Int): LayoutElement =
    LayoutElementBuilders.Image.Builder()
        .setResourceId(TileIcons.resourceId(icon))
        .setWidth(dp(size))
        .setHeight(dp(size))
        .setColorFilter(LayoutElementBuilders.ColorFilter.Builder().setTint(argb(tint)).build())
        .build()

private fun fontStyle(sizeSp: Float, color: Int, bold: Boolean) =
    LayoutElementBuilders.FontStyle.Builder()
        .setSize(sp(sizeSp))
        .setColor(argb(color))
        .setWeight(if (bold) LayoutElementBuilders.FONT_WEIGHT_BOLD else LayoutElementBuilders.FONT_WEIGHT_NORMAL)
        .build()

private fun text(value: String, sizeSp: Float, color: Int, maxLines: Int, bold: Boolean = false): LayoutElement =
    Text.Builder()
        .setText(value)
        .setMaxLines(maxLines)
        .setMultilineAlignment(LayoutElementBuilders.TEXT_ALIGN_CENTER)
        .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE)
        .setFontStyle(fontStyle(sizeSp, color, bold))
        .build()
