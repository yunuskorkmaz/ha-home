package dev.yunuskorkmaz.evtile.shared.tile

import dev.yunuskorkmaz.evtile.shared.config.ActionType
import dev.yunuskorkmaz.evtile.shared.config.BigValueRow
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.ButtonStyle
import dev.yunuskorkmaz.evtile.shared.config.IconPosition
import dev.yunuskorkmaz.evtile.shared.config.TextMode
import dev.yunuskorkmaz.evtile.shared.config.TextRow
import dev.yunuskorkmaz.evtile.shared.config.TextSize
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.TileIcon
import dev.yunuskorkmaz.evtile.shared.config.TitleRow
import dev.yunuskorkmaz.evtile.shared.config.ValueRow
import dev.yunuskorkmaz.evtile.shared.ha.ServiceMapping

// Tile düzeni + anlık değerlerden çizime hazır içerik. Saatteki ProtoLayout ve
// telefondaki önizleme aynı içerikten çizilir; ikisi ayrı hesaplamasın.
// Yazı ölçekleri burada çözülür (öğe → satır → tile).
data class TileContent(
    val rows: List<RowContent>,
    // Geçersizse null; çizen taraf varsayılan vurgu rengini kullanır.
    val accentColor: Int?,
    // Değerler uzun süredir güncellenemedi (HA'ya ulaşılamıyor); değerler soluk çizilir.
    val stale: Boolean = false,
) {
    val isEmpty: Boolean
        get() = rows.isEmpty()

    companion object {

        fun from(
            tile: TileConfig,
            values: Map<String, EntityValue>,
            // Dokunulmuş, sonucu henüz gelmemiş düğmeler: entity id → beklenen açık durumu.
            activeOverrides: Map<String, Boolean> = emptyMap(),
            formatter: ValueFormatter = ValueFormatter(),
            // Editör önizlemesi: null değilse seçilmemiş (boş) yerler atlanmaz, bu metinle çizilir.
            placeholder: String? = null,
        ): TileContent {
            fun filled(entityId: String) = entityId.isNotEmpty() || placeholder != null
            fun scale(vararg sizes: TextSize?) = (sizes.firstOrNull { it != null } ?: tile.textSize).scale

            val rows = tile.rows.mapIndexedNotNull { rowIndex, row ->
                when (row) {
                    is ValueRow -> row.values
                        .filter { filled(it.entityId) }
                        .take(TileConfig.MAX_ROW_ITEMS)
                        .takeIf { it.isNotEmpty() }
                        ?.let { items ->
                            RowContent.Values(
                                sourceRow = rowIndex,
                                label = row.label,
                                values = items.map {
                                    if (it.entityId.isEmpty()) placeholder!! else formatter.value(values[it.entityId], it.decimals, it.unit)
                                },
                                labelScale = scale(row.textSize),
                                valueScales = items.map { scale(it.textSize, row.textSize) },
                                card = row.card,
                            )
                        }

                    is BigValueRow -> row.value.takeIf { filled(it.entityId) }?.let {
                        val text = if (it.entityId.isEmpty()) placeholder!! else formatter.value(values[it.entityId], it.decimals, it.unit)
                        RowContent.BigValue(rowIndex, row.label, text, scale(it.textSize, row.textSize))
                    }

                    is TitleRow -> (row.text.trim().takeIf { it.isNotEmpty() } ?: placeholder)?.let {
                        RowContent.Title(rowIndex, it, scale(row.textSize))
                    }

                    is ButtonRow -> row.buttons
                        .withIndex()
                        .filter { filled(it.value.entityId) || it.value.action == ActionType.OPEN_DETAIL }
                        .take(TileConfig.MAX_ROW_ITEMS)
                        .map { (buttonIndex, item) ->
                            ButtonCell(
                                clickableId = buttonClickableId(rowIndex, buttonIndex),
                                label = item.label.ifEmpty { placeholder.orEmpty() },
                                active = activeOverrides[item.entityId]
                                    ?: ActiveState.isActive(item.entityId, values[item.entityId]?.state),
                                actionable = item.action == ActionType.OPEN_DETAIL ||
                                    ServiceMapping.resolve(item.entityId, item.action) != null,
                                opensDetail = item.action == ActionType.OPEN_DETAIL,
                                // Aç/kapa durumu olan domain: erişilebilirlikte "anahtar, açık/kapalı" okunur.
                                toggleable = ActiveState.hasOnOffState(item.entityId),
                                icon = TileIcons.resolve(item.icon, item.entityId),
                                scale = scale(item.textSize, row.textSize),
                            )
                        }
                        .takeIf { it.isNotEmpty() }
                        ?.let { RowContent.Buttons(rowIndex, it, row.style, row.effectiveIconPosition) }

                    is TextRow -> row.entityId.takeIf { filled(it) }?.let { entityId ->
                        val text = when {
                            entityId.isEmpty() -> placeholder!!
                            row.mode == TextMode.LAST_CHANGED -> formatter.lastChanged(values[entityId])
                            else -> formatter.stateText(values[entityId])
                        }
                        RowContent.Text(rowIndex, row.prefix + text, scale(row.textSize))
                    }
                }
            }
            return TileContent(rows, ColorHex.parse(tile.accentColor))
        }

        // Değer satırında değerler arası ayraç; yerleşim tahmini VALUE_GAP ile aynı genişlikte sayar.
        const val VALUE_SEPARATOR = "  "

        private const val ROW_ID_PREFIX = "row:"

        fun buttonClickableId(rowIndex: Int, buttonIndex: Int): String = "$ROW_ID_PREFIX$rowIndex:$buttonIndex"

        // Dokunuşta lastClickableId'den (satır, düğme) sırasına dönüş.
        fun buttonPositionOf(clickableId: String): Pair<Int, Int>? {
            if (!clickableId.startsWith(ROW_ID_PREFIX)) return null
            val parts = clickableId.removePrefix(ROW_ID_PREFIX).split(':')
            if (parts.size != 2) return null
            val row = parts[0].toIntOrNull() ?: return null
            val button = parts[1].toIntOrNull() ?: return null
            return row to button
        }
    }
}

sealed interface RowContent {
    // Config'teki satır sırası; editörde önizlemeden satır seçmek için.
    val sourceRow: Int

    data class Values(
        override val sourceRow: Int,
        val label: String,
        val values: List<String>,
        val labelScale: Float = 1f,
        // values ile aynı sırada; eksikse 1.
        val valueScales: List<Float> = emptyList(),
        val card: Boolean = true,
    ) : RowContent {
        fun valueScale(index: Int): Float = valueScales.getOrElse(index) { 1f }
    }

    data class Buttons(
        override val sourceRow: Int,
        val buttons: List<ButtonCell>,
        val style: ButtonStyle = ButtonStyle.SQUARE,
        val iconPosition: IconPosition = IconPosition.TOP,
    ) : RowContent

    data class Text(override val sourceRow: Int, val text: String, val scale: Float = 1f) : RowContent
    data class BigValue(override val sourceRow: Int, val label: String, val value: String, val scale: Float = 1f) : RowContent
    data class Title(override val sourceRow: Int, val text: String, val scale: Float = 1f) : RowContent
}

data class ButtonCell(
    val clickableId: String,
    val label: String,
    val active: Boolean,
    // false: domain aksiyon almıyor; düğme dokunulamaz çizilir.
    val actionable: Boolean,
    val toggleable: Boolean = false,
    // Servis çağırmaz; kaydırmalı detay ekranını açar.
    val opensDetail: Boolean = false,
    // Çözülmüş simge (AUTO değil); NONE ise simgesiz.
    val icon: TileIcon = TileIcon.NONE,
    // Etiket ve simge ölçeği (düğme boyutu değil).
    val scale: Float = 1f,
)
