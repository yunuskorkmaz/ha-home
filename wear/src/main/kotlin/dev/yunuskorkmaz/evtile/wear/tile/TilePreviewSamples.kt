package dev.yunuskorkmaz.evtile.wear.tile

import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.config.FooterItem
import dev.yunuskorkmaz.evtile.shared.config.FooterMode
import dev.yunuskorkmaz.evtile.shared.config.HeaderItem
import dev.yunuskorkmaz.evtile.shared.config.TileConfig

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
}
