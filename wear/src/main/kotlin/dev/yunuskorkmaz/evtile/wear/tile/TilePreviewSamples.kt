package dev.yunuskorkmaz.evtile.wear.tile

import dev.yunuskorkmaz.evtile.shared.config.BigValueRow
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.TextMode
import dev.yunuskorkmaz.evtile.shared.config.TextRow
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.TitleRow
import dev.yunuskorkmaz.evtile.shared.config.ValueItem
import dev.yunuskorkmaz.evtile.shared.config.ValueRow
import dev.yunuskorkmaz.evtile.shared.config.entityIds
import dev.yunuskorkmaz.evtile.shared.tile.EntityValue
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue

// Yalnızca önizleme ve debug için örnek düzenler. Uygulama akışı entity id'lerini
// her zaman telefondan gelen config'ten alır.
object TilePreviewSamples {

    val climateAndButtons = TileConfig(
        rows = listOf(
            ValueRow("Salon", listOf(ValueItem("sensor.living_temperature"), ValueItem("sensor.living_humidity", 0))),
            ValueRow("Yatak", listOf(ValueItem("sensor.bedroom_temperature"), ValueItem("sensor.bedroom_humidity", 0))),
            ButtonRow(listOf(ButtonItem("light.kitchen", "Mutfak"), ButtonItem("light.floor", "Lambader"), ButtonItem("scene.movie", "Film"))),
            TextRow("binary_sensor.front_door", TextMode.LAST_CHANGED, "Kapı "),
        ),
    )

    val lights = TileConfig(
        rows = listOf(
            TitleRow("Işıklar"),
            ButtonRow(listOf(ButtonItem("light.kitchen", "Mutfak"), ButtonItem("light.floor", "Lambader"), ButtonItem("light.hall", "Hol"))),
            ButtonRow(listOf(ButtonItem("light.bedroom", "Yatak"), ButtonItem("light.study", "Çalışma"), ButtonItem("switch.coffee", "Kahve"))),
        ),
    )

    val outdoor = TileConfig(
        rows = listOf(
            TitleRow("Dışarısı"),
            BigValueRow("Sıcaklık", ValueItem("sensor.outdoor_temperature")),
            ValueRow("", listOf(ValueItem("sensor.outdoor_humidity", 0), ValueItem("sensor.wind_speed", 0))),
            TextRow("sensor.weather_condition", TextMode.STATE),
        ),
    )

    // Entity id'sine göre sabit sahte değerler.
    fun values(tile: TileConfig): Map<String, EntityValue> = tile.entityIds.associateWith { id ->
        val seed = id.hashCode().absoluteValue
        when {
            id.contains("temperature") -> EntityValue(((seed % 150) / 10.0 + 15).toString(), "°C")
            id.contains("humidity") -> EntityValue((seed % 60 + 30).toString(), "%")
            id.contains("wind") -> EntityValue((seed % 30).toString(), "km/h")
            id.contains("condition") -> EntityValue("Parçalı bulutlu")
            id.startsWith("binary_sensor.") -> EntityValue(
                "off",
                lastChanged = OffsetDateTime.now().minusMinutes(12).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            )
            else -> EntityValue(if (seed % 2 == 0) "on" else "off")
        }
    }
}
