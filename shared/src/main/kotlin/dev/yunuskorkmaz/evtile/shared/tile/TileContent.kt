package dev.yunuskorkmaz.evtile.shared.tile

import dev.yunuskorkmaz.evtile.shared.config.BigValueRow
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.TextMode
import dev.yunuskorkmaz.evtile.shared.config.TextRow
import dev.yunuskorkmaz.evtile.shared.config.TileIcon
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.TitleRow
import dev.yunuskorkmaz.evtile.shared.config.ValueRow
import dev.yunuskorkmaz.evtile.shared.ha.ServiceMapping

// Tile düzeni + anlık değerlerden çizime hazır içerik. Saatteki ProtoLayout ve
// telefondaki önizleme aynı içerikten çizilir; ikisi ayrı hesaplamasın.
data class TileContent(
    val rows: List<RowContent>,
    // Geçersizse null; çizen taraf varsayılan vurgu rengini kullanır.
    val accentColor: Int?,
    // Değerler uzun süredir güncellenemedi (HA'ya ulaşılamıyor); değerler soluk çizilir.
    val stale: Boolean = false,
    val metrics: TileMetrics = TileMetrics(),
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

            val rows = tile.rows.mapIndexedNotNull { rowIndex, row ->
                when (row) {
                    is ValueRow -> row.values
                        .filter { filled(it.entityId) }
                        .take(TileConfig.MAX_ROW_ITEMS)
                        .map {
                            if (it.entityId.isEmpty()) placeholder!! else formatter.value(values[it.entityId], it.decimals, it.unit)
                        }
                        .takeIf { it.isNotEmpty() }
                        ?.let { RowContent.Values(rowIndex, row.label, it) }

                    is BigValueRow -> row.value.takeIf { filled(it.entityId) }?.let {
                        val text = if (it.entityId.isEmpty()) placeholder!! else formatter.value(values[it.entityId], it.decimals, it.unit)
                        RowContent.BigValue(rowIndex, row.label, text)
                    }

                    is TitleRow -> (row.text.trim().takeIf { it.isNotEmpty() } ?: placeholder)?.let { RowContent.Title(rowIndex, it) }

                    is ButtonRow -> row.buttons
                        .withIndex()
                        .filter { filled(it.value.entityId) }
                        .take(TileConfig.MAX_ROW_ITEMS)
                        .map { (buttonIndex, item) ->
                            ButtonCell(
                                clickableId = buttonClickableId(rowIndex, buttonIndex),
                                label = item.label.ifEmpty { placeholder.orEmpty() },
                                active = activeOverrides[item.entityId]
                                    ?: ActiveState.isActive(item.entityId, values[item.entityId]?.state),
                                actionable = ServiceMapping.resolve(item.entityId, item.action) != null,
                                // Aç/kapa durumu olan domain: erişilebilirlikte "anahtar, açık/kapalı" okunur.
                                toggleable = ActiveState.hasOnOffState(item.entityId),
                                icon = TileIcons.resolve(item.icon, item.entityId),
                            )
                        }
                        .takeIf { it.isNotEmpty() }
                        ?.let { RowContent.Buttons(rowIndex, it) }

                    is TextRow -> row.entityId.takeIf { filled(it) }?.let { entityId ->
                        val text = when {
                            entityId.isEmpty() -> placeholder!!
                            row.mode == TextMode.LAST_CHANGED -> formatter.lastChanged(values[entityId])
                            else -> formatter.stateText(values[entityId])
                        }
                        RowContent.Text(rowIndex, row.prefix + text)
                    }
                }
            }
            return TileContent(rows, ColorHex.parse(tile.accentColor), metrics = TileMetrics(tile.textSize.scale))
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

    data class Values(override val sourceRow: Int, val label: String, val values: List<String>) : RowContent
    data class Buttons(override val sourceRow: Int, val buttons: List<ButtonCell>) : RowContent
    data class Text(override val sourceRow: Int, val text: String) : RowContent
    data class BigValue(override val sourceRow: Int, val label: String, val value: String) : RowContent
    data class Title(override val sourceRow: Int, val text: String) : RowContent
}

data class ButtonCell(
    val clickableId: String,
    val label: String,
    val active: Boolean,
    // false: domain aksiyon almıyor; düğme dokunulamaz çizilir.
    val actionable: Boolean,
    val toggleable: Boolean = false,
    // Çözülmüş simge (AUTO değil); NONE ise simgesiz, etiket iki satır.
    val icon: TileIcon = TileIcon.NONE,
)
