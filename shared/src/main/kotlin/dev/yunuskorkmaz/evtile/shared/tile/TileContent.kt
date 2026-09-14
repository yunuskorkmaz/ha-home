package dev.yunuskorkmaz.evtile.shared.tile

import dev.yunuskorkmaz.evtile.shared.config.FooterMode
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.ha.ServiceMapping

// Config + anlık değerlerden çizime hazır içerik. Saatteki ProtoLayout ve
// telefondaki önizleme aynı içerikten çizilir; ikisi ayrı hesaplamasın.
data class TileContent(
    val header: List<HeaderCell>,
    val buttons: List<ButtonCell>,
    val footer: String?,
    // Geçersizse null; çizen taraf varsayılan vurgu rengini kullanır.
    val accentColor: Int?,
) {
    // Satır başına düğme sayısı: 1-3 tek satır, 4 → 2+2, 5-6 → 3+2 / 3+3.
    val buttonRows: List<Int>
        get() = rowsFor(buttons.size)

    val isEmpty: Boolean
        get() = header.isEmpty() && buttons.isEmpty() && footer == null

    companion object {

        fun from(
            config: TileConfig,
            values: Map<String, EntityValue>,
            // Dokunulmuş, sonucu henüz gelmemiş düğmeler: entity id → beklenen açık durumu.
            activeOverrides: Map<String, Boolean> = emptyMap(),
            formatter: ValueFormatter = ValueFormatter(),
        ): TileContent = TileContent(
            header = config.header.take(TileConfig.MAX_HEADER_ITEMS).map { item ->
                HeaderCell(
                    label = item.label,
                    value = formatter.headerValue(values[item.entityId], item.decimals, item.showUnit),
                )
            },
            buttons = config.buttons.take(TileConfig.MAX_BUTTONS).mapIndexed { index, item ->
                ButtonCell(
                    clickableId = buttonClickableId(index),
                    label = item.label,
                    active = activeOverrides[item.entityId]
                        ?: ActiveState.isActive(item.entityId, values[item.entityId]?.state),
                    actionable = ServiceMapping.resolve(item.entityId, item.action) != null,
                )
            },
            footer = config.footer?.let { footer ->
                val value = values[footer.entityId]
                val text = when (footer.mode) {
                    FooterMode.LAST_CHANGED -> formatter.lastChanged(value)
                    FooterMode.STATE -> formatter.stateText(value)
                }
                footer.prefix + text
            },
            accentColor = ColorHex.parse(config.accentColor),
        )

        fun rowsFor(count: Int): List<Int> = when {
            count <= 0 -> emptyList()
            count <= 3 -> listOf(count)
            count == 4 -> listOf(2, 2)
            else -> listOf(3, count.coerceAtMost(TileConfig.MAX_BUTTONS) - 3)
        }

        private const val BUTTON_ID_PREFIX = "button:"

        fun buttonClickableId(index: Int): String = "$BUTTON_ID_PREFIX$index"

        // Dokunuşta lastClickableId'den düğme sırasına dönüş.
        fun buttonIndexOf(clickableId: String): Int? =
            clickableId.removePrefix(BUTTON_ID_PREFIX)
                .takeIf { clickableId.startsWith(BUTTON_ID_PREFIX) }
                ?.toIntOrNull()
    }
}

data class HeaderCell(val label: String, val value: String)

data class ButtonCell(
    val clickableId: String,
    val label: String,
    val active: Boolean,
    // false: domain aksiyon almıyor; düğme dokunulamaz çizilir.
    val actionable: Boolean,
)
