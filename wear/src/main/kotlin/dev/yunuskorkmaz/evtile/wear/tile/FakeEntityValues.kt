package dev.yunuskorkmaz.evtile.wear.tile

import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.tile.EntityValue
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue

// 5. adım: gerçek değerler 6. adımdaki template çağrısıyla gelene kadar
// config'teki entity'ler için sahte, entity id'sine göre sabit değerler.
object FakeEntityValues {

    fun forConfig(config: TileConfig): Map<String, EntityValue> = buildMap {
        for (item in config.header) {
            val tenths = item.entityId.hashCode().absoluteValue % 400
            put(item.entityId, EntityValue(state = (tenths / 10.0).toString()))
        }
        config.buttons.forEachIndexed { index, item ->
            put(item.entityId, EntityValue(state = if (index % 2 == 0) "on" else "off"))
        }
        config.footer?.let { footer ->
            val changed = OffsetDateTime.now().minusMinutes(FOOTER_MINUTES_AGO)
            put(footer.entityId, EntityValue(state = "off", lastChanged = changed.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)))
        }
    }

    private const val FOOTER_MINUTES_AGO = 12L
}
