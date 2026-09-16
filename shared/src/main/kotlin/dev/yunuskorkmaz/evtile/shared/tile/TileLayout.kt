package dev.yunuskorkmaz.evtile.shared.tile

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
import dev.yunuskorkmaz.evtile.shared.config.ButtonStyle
import dev.yunuskorkmaz.evtile.shared.config.IconPosition
import dev.yunuskorkmaz.evtile.shared.config.TileIcon
import dev.yunuskorkmaz.evtile.shared.R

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

// selectableRows: editör önizlemesi. Her satır tıklanabilir olur (id: "sel:<satır>")
// ve seçili satır çerçevelenir; saatte kullanılmaz.
fun tileLayout(
    context: Context,
    deviceParameters: DeviceParameters,
    content: TileContent,
    selectableRows: Boolean = false,
    selectedRow: Int? = null,
    accentOverride: Int? = null,
    // "Detayı aç" aksiyonlu düğmelere bağlanır; yoksa o düğmeler pasif çizilir.
    detailClickable: ModifiersBuilders.Clickable? = null,
): LayoutElement {
    val screen = ScreenShape(
        widthDp = deviceParameters.screenWidthDp.toFloat(),
        heightDp = deviceParameters.screenHeightDp.toFloat(),
        isRound = deviceParameters.screenShape == DeviceParametersBuilders.SCREEN_SHAPE_ROUND,
    )
    val geometry = TileGeometryFitter.fit(screen, content.rows)
    val accent = content.accentColor ?: TileTheme.DEFAULT_ACCENT
    val valueColor = if (content.stale) TileTheme.SECONDARY_TEXT else TileTheme.HEADER_VALUE
    val stateLabels = StateLabels(context.getString(R.string.a11y_on), context.getString(R.string.a11y_off))
    val visible = content.rows.take(geometry.visibleRows)

    val column = Column.Builder().setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
    visible.forEachIndexed { index, row ->
        val gap = TileGeometryFitter.gapBefore(visible, index)
        if (gap > 0) column.addContent(Spacer.Builder().setHeight(dp(gap)).build())
        val width = geometry.rowWidths[index]
        val element = (
            when (row) {
                is RowContent.Values -> valueRow(row, width, valueColor)
                is RowContent.BigValue -> bigValueRow(row, width, valueColor)
                is RowContent.Title -> TileMetrics(row.scale).let {
                    textBox(row.text, width, it.titleRowHeight, it.titleText, TileTheme.HEADER_VALUE, bold = true)
                }
                is RowContent.Text -> TileMetrics(row.scale).let {
                    textBox(row.text, width, it.textRowHeight, it.textRowText, TileTheme.SECONDARY_TEXT)
                }
                is RowContent.Buttons -> buttonRow(row, geometry.buttonSize, width, accent, stateLabels, detailClickable)
            }
            )
        column.addContent(
            if (selectableRows) selectable(element, row.sourceRow, row.sourceRow == selectedRow, accentOverride ?: accent) else element,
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

// "Salon  25.4°  36%": değerler önce yerleşir (her biri kendi yazı boyutuyla), etiket
// kalan alana sığar ("…" ile kesilir). Kart açıksa yuvarlatılmış arka plan.
private fun valueRow(row: RowContent.Values, width: Float, valueColor: Int): LayoutElement {
    val labelWidth = TileGeometryFitter.valueLabelWidth(row, width)
    val line = Row.Builder().setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
    if (labelWidth > 0) {
        line.addContent(
            Box.Builder()
                .setWidth(dp(labelWidth))
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_END)
                .addContent(text(row.label, TileDimens.VALUE_LABEL_TEXT * row.labelScale, TileTheme.SECONDARY_TEXT, maxLines = 1))
                .build(),
        )
        line.addContent(Spacer.Builder().setWidth(dp(TileDimens.VALUE_GAP)).build())
    }
    row.values.forEachIndexed { index, value ->
        if (index > 0) line.addContent(Spacer.Builder().setWidth(dp(TileDimens.VALUE_GAP)).build())
        line.addContent(text(value, TileDimens.VALUE_TEXT * row.valueScale(index), valueColor, maxLines = 1, bold = true))
    }
    val description = listOf(row.label, row.values.joinToString(", ")).filter { it.isNotEmpty() }.joinToString(": ")
    val modifiers = ModifiersBuilders.Modifiers.Builder()
        .setSemantics(ModifiersBuilders.Semantics.Builder().setContentDescription(description).build())
    if (row.card) {
        modifiers.setBackground(
            ModifiersBuilders.Background.Builder()
                .setColor(argb(TileTheme.VALUE_CARD))
                .setCorner(
                    ModifiersBuilders.Corner.Builder()
                        .setRadius(dp(TileGeometryFitter.rowHeight(row, 0f) / 2))
                        .build(),
                )
                .build(),
        )
    }
    return Box.Builder()
        .setWidth(dp(width))
        .setHeight(dp(TileGeometryFitter.rowHeight(row, 0f)))
        .setModifiers(modifiers.build())
        .addContent(line.build())
        .build()
}

private fun bigValueRow(row: RowContent.BigValue, width: Float, valueColor: Int): LayoutElement {
    val metrics = TileMetrics(row.scale)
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

private const val ROW_SELECT_PREFIX = "sel:"

// Editör önizlemesinde satır seçimi: tıklama kimliğinden satır sırası.
fun selectedRowOf(clickableId: String): Int? =
    clickableId.removePrefix(ROW_SELECT_PREFIX).toIntOrNull()?.takeIf { clickableId.startsWith(ROW_SELECT_PREFIX) }

private fun selectable(element: LayoutElement, rowIndex: Int, selected: Boolean, accent: Int): LayoutElement {
    val modifiers = ModifiersBuilders.Modifiers.Builder()
        .setClickable(
            ModifiersBuilders.Clickable.Builder()
                .setId("$ROW_SELECT_PREFIX$rowIndex")
                .setOnClick(ActionBuilders.LoadAction.Builder().build())
                .build(),
        )
    if (selected) {
        modifiers.setBorder(
            ModifiersBuilders.Border.Builder()
                .setWidth(dp(TileDimens.SELECTION_BORDER))
                .setColor(argb(accent))
                .build(),
        )
        modifiers.setBackground(
            ModifiersBuilders.Background.Builder()
                .setCorner(ModifiersBuilders.Corner.Builder().setRadius(dp(TileDimens.SELECTION_CORNER)).build())
                .build(),
        )
    }
    return Box.Builder()
        .setModifiers(modifiers.build())
        .addContent(element)
        .build()
}

private data class StateLabels(val on: String, val off: String)

private fun semantics(description: String) =
    ModifiersBuilders.Modifiers.Builder()
        .setSemantics(ModifiersBuilders.Semantics.Builder().setContentDescription(description).build())
        .build()

// pillWidth: hap satırında tek hapın genişliği (kare satırda kullanılmaz).
private fun buttonRow(
    row: RowContent.Buttons,
    squareSize: Float,
    pillWidth: Float,
    accent: Int,
    stateLabels: StateLabels,
    detailClickable: ModifiersBuilders.Clickable?,
): LayoutElement {
    val builder = Row.Builder().setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
    row.buttons.forEachIndexed { index, cell ->
        if (index > 0) builder.addContent(Spacer.Builder().setWidth(dp(TileDimens.BUTTON_GAP)).build())
        builder.addContent(
            if (row.style == ButtonStyle.PILL) {
                button(cell, pillWidth, TileDimens.PILL_HEIGHT, TileDimens.PILL_HEIGHT / 2, accent, stateLabels, true, row.iconPosition, detailClickable)
            } else {
                button(cell, squareSize, squareSize, TileDimens.BUTTON_CORNER, accent, stateLabels, false, row.iconPosition, detailClickable)
            },
        )
    }
    return builder.build()
}

private fun button(
    cell: ButtonCell,
    width: Float,
    height: Float,
    corner: Float,
    accent: Int,
    stateLabels: StateLabels,
    pill: Boolean,
    position: IconPosition,
    detailClickable: ModifiersBuilders.Clickable?,
): LayoutElement {
    val metrics = TileMetrics(cell.scale)
    val fill = when {
        cell.active -> accent
        !cell.actionable -> TileTheme.BUTTON_PASSIVE_FILL
        else -> TileTheme.BUTTON_INACTIVE_FILL
    }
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
        .setBackground(
            ModifiersBuilders.Background.Builder()
                .setColor(argb(fill))
                .setCorner(ModifiersBuilders.Corner.Builder().setRadius(dp(corner)).build())
                .build(),
        )
        .setSemantics(semantics.build())
    // "Detayı aç" düğmesi LaunchAction taşır; diğerleri LoadAction ile yeni bir tile
    // isteği tetikler, o istekte lastClickableId bu id olur.
    if (cell.opensDetail) {
        if (detailClickable != null) modifiers.setClickable(detailClickable)
    } else if (cell.actionable) {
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
    val hasIcon = cell.icon != TileIcon.NONE
    val content = when {
        // Sadece simge: dar hapta etiket okunmuyor, simge ortalanır (etiket
        // erişilebilirlik açıklamasında kalır).
        hasIcon && position == IconPosition.ONLY ->
            iconImage(cell.icon, metrics.buttonIconSize, labelColor)

        // Simge üstte, etiket altında. Kare düğmenin varsayılanı; hapta da seçilebilir.
        position == IconPosition.TOP || !pill && position != IconPosition.START -> {
            val inner = Column.Builder()
                .setWidth(dp(width - 2 * TileDimens.BUTTON_LABEL_PADDING))
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            if (hasIcon) {
                inner.addContent(iconImage(cell.icon, metrics.buttonIconSize, labelColor))
                inner.addContent(Spacer.Builder().setHeight(dp(TileDimens.BUTTON_ICON_GAP)).build())
            }
            inner.addContent(
                text(cell.label, metrics.buttonLabelText, labelColor, maxLines = if (hasIcon) 1 else TileDimens.BUTTON_LABEL_MAX_LINES),
            )
            inner.build()
        }

        // Simge solda, etiket yanında iki satıra kadar.
        else -> {
            val labelWidth = if (pill) {
                TileGeometryFitter.pillLabelWidth(cell, width)
            } else {
                width - 2 * TileDimens.BUTTON_LABEL_PADDING -
                    if (hasIcon) metrics.buttonIconSize + TileDimens.BUTTON_ICON_GAP else 0f
            }
            val line = Row.Builder().setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            if (hasIcon) {
                line.addContent(iconImage(cell.icon, metrics.buttonIconSize, labelColor))
                line.addContent(Spacer.Builder().setWidth(dp(if (pill) TileDimens.PILL_ICON_GAP else TileDimens.BUTTON_ICON_GAP)).build())
            }
            line.addContent(
                Box.Builder()
                    .setWidth(dp(labelWidth))
                    .setHorizontalAlignment(if (hasIcon) LayoutElementBuilders.HORIZONTAL_ALIGN_START else LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                    .addContent(
                        text(
                            cell.label,
                            metrics.buttonLabelText,
                            labelColor,
                            maxLines = TileDimens.BUTTON_LABEL_MAX_LINES,
                            align = if (hasIcon) LayoutElementBuilders.TEXT_ALIGN_START else LayoutElementBuilders.TEXT_ALIGN_CENTER,
                        ),
                    )
                    .build(),
            )
            line.build()
        }
    }
    return Box.Builder()
        .setWidth(dp(width))
        .setHeight(dp(height))
        .setModifiers(modifiers.build())
        .addContent(content)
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

private fun text(
    value: String,
    sizeSp: Float,
    color: Int,
    maxLines: Int,
    bold: Boolean = false,
    align: Int = LayoutElementBuilders.TEXT_ALIGN_CENTER,
): LayoutElement =
    Text.Builder()
        .setText(value)
        .setMaxLines(maxLines)
        .setMultilineAlignment(align)
        .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE)
        .setFontStyle(fontStyle(sizeSp, color, bold))
        .build()
