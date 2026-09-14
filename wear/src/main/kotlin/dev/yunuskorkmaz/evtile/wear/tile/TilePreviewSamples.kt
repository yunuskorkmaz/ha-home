package dev.yunuskorkmaz.evtile.wear.tile

import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.config.FooterItem
import dev.yunuskorkmaz.evtile.shared.config.FooterMode
import dev.yunuskorkmaz.evtile.shared.config.HeaderItem
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.tile.EntityValue
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue

// Yalnızca önizleme ve debug için örnek config. Uygulama akışı entity id'lerini
// her zaman telefondan gelen config'ten alır.
object TilePreviewSamples {

    private val headerItems = listOf(
        HeaderItem("sensor.living_room_temperature", "Salon"),
        HeaderItem("sensor.living_room_humidity", "Nem", decimals = 0),
    )

    private val buttonItems = listOf(
        ButtonItem("light.kitchen", "Mutfak"),
        ButtonItem("light.living_room", "Salon"),
        ButtonItem("switch.coffee", "Kahve"),
        ButtonItem("cover.garage", "Garaj"),
        ButtonItem("scene.movie", "Film"),
        ButtonItem("sensor.power", "Güç"),
    )

    fun config(
        header: Int = 2,
        buttons: Int = 6,
        footer: Boolean = true,
        connection: Connection = Connection("", "", ""),
    ): TileConfig = TileConfig(
        connection = connection,
        header = headerItems.take(header),
        buttons = buttonItems.take(buttons),
        footer = if (footer) FooterItem("binary_sensor.front_door", FooterMode.LAST_CHANGED, "Kapı ") else null,
    )

    // Önizleme için entity id'sine göre sabit sahte değerler.
    fun values(config: TileConfig): Map<String, EntityValue> = buildMap {
        for (item in config.header) {
            val tenths = item.entityId.hashCode().absoluteValue % 400
            put(item.entityId, EntityValue(state = (tenths / 10.0).toString()))
        }
        config.buttons.forEachIndexed { index, item ->
            put(item.entityId, EntityValue(state = if (index % 2 == 0) "on" else "off"))
        }
        config.footer?.let { footer ->
            val changed = OffsetDateTime.now().minusMinutes(FOOTER_MINUTES_AGO)
            put(footer.entityId, EntityValue("off", lastChanged = changed.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)))
        }
    }

    private const val FOOTER_MINUTES_AGO = 12L
}
