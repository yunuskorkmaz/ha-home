package dev.yunuskorkmaz.evtile.shared.config

import kotlinx.serialization.Serializable

// Düzen v1 (header / düğmeler / footer). Yalnızca eski kayıtları okuyup v2'ye
// çevirmek için; yeni kod bu tipleri kullanmaz.
@Serializable
internal data class LegacyConfigV1(
    val connection: Connection,
    val header: List<LegacyHeaderItem> = emptyList(),
    val buttons: List<ButtonItem> = emptyList(),
    val footer: LegacyFooterItem? = null,
    val accentColor: String = TileConfig.DEFAULT_ACCENT,
    val refreshMinutes: Int = 15,
) {
    fun toAppConfig(): AppConfig {
        val rows = buildList<TileRow> {
            header.forEach { add(ValueRow(it.label, listOf(ValueItem(it.entityId, it.decimals, if (it.showUnit) UnitStyle.FULL else UnitStyle.NONE)))) }
            legacyButtonRows(buttons.size).fold(0) { start, count ->
                add(ButtonRow(buttons.subList(start, start + count)))
                start + count
            }
            footer?.let { add(TextRow(it.entityId, it.mode, it.prefix)) }
        }
        return AppConfig(
            connection = connection,
            tiles = listOf(TileConfig(rows, accentColor)),
            refreshMinutes = refreshMinutes,
        )
    }

    // v1 ızgara kuralı: 1-3 tek satır, 4 → 2+2, 5-6 → 3+kalan.
    private fun legacyButtonRows(count: Int): List<Int> = when {
        count <= 0 -> emptyList()
        count <= 3 -> listOf(count)
        count == 4 -> listOf(2, 2)
        else -> listOf(3, count.coerceAtMost(6) - 3)
    }
}

@Serializable
internal data class LegacyHeaderItem(
    val entityId: String,
    val label: String,
    val decimals: Int = 1,
    val showUnit: Boolean = true,
)

@Serializable
internal data class LegacyFooterItem(
    val entityId: String,
    val mode: TextMode,
    val prefix: String = "",
)
