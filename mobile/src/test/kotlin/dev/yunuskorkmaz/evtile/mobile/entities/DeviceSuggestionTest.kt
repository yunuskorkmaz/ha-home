package dev.yunuskorkmaz.evtile.mobile.entities

import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.ValueItem
import dev.yunuskorkmaz.evtile.shared.config.ValueRow
import dev.yunuskorkmaz.evtile.shared.ha.Device
import dev.yunuskorkmaz.evtile.shared.ha.DeviceEntity
import dev.yunuskorkmaz.evtile.shared.ha.EntityState
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceSuggestionTest {

    private fun entity(id: String, state: String, name: String, deviceClass: String? = null, unit: String? = null) = DeviceEntity(
        EntityState(id, state, buildJsonObject {
            put("friendly_name", name)
            if (unit != null) put("unit_of_measurement", unit)
        }),
        deviceClass,
    )

    private val sensor = Device(
        id = "d1",
        name = "Ekranlı Sıcaklık Sensörü",
        area = "Salon",
        entities = listOf(
            entity("sensor.pil", "95", "Ekranlı Sıcaklık Sensörü Pil", "battery", "%"),
            entity("sensor.rssi", "-60", "Ekranlı Sıcaklık Sensörü Sinyal", "signal_strength", "dBm"),
            entity("sensor.nem", "36.5", "Ekranlı Sıcaklık Sensörü Nem", "humidity", "%"),
            entity("sensor.sicaklik", "25.4", "Ekranlı Sıcaklık Sensörü Sıcaklık", "temperature", "°C"),
        ),
    )

    private val lamp = Device(
        id = "d2",
        name = "Çalışma odası lamba",
        area = null,
        entities = listOf(
            entity("switch.auto_update", "on", "Çalışma odası lamba Otomatik güncelleme"),
            entity("light.study", "off", "Çalışma odası lamba"),
            entity("sensor.study_rssi", "-70", "Çalışma odası lamba Sinyal seviyesi", "signal_strength"),
            entity("number.transition", "0", "Çalışma odası lamba Pürüzsüz açık"),
        ),
    )

    @Test
    fun `climate sensor suggests temperature and humidity under area label`() {
        val c = DeviceSuggestion.candidates(sensor)

        assertEquals("Salon", c.label)
        assertEquals(listOf("sensor.sicaklik", "sensor.nem"), c.defaultValues)
        assertEquals(listOf("sensor.sicaklik", "sensor.nem", "sensor.pil", "sensor.rssi"), c.values.map { it.state.entityId })
        assertEquals(emptyList<String>(), c.defaultButtons)
    }

    @Test
    fun `lamp suggests its main light, not config switches`() {
        val c = DeviceSuggestion.candidates(lamp)

        assertEquals(listOf("light.study"), c.defaultButtons)
        // Aç/kapa cihazında ayar değerleri ön seçili gelmez; sensör number'dan önce listelenir
        assertEquals(emptyList<String>(), c.defaultValues)
        assertEquals(listOf("sensor.study_rssi", "number.transition"), c.values.map { it.state.entityId })
        assertEquals(listOf("light.study", "switch.auto_update"), c.buttons.map { it.state.entityId })
        // Alan yok, cihaz adı 9 karakteri aşıyor → ilk kelime
        assertEquals("Çalışma", c.label)
    }

    @Test
    fun `unknown sensor device falls back to its first sensor`() {
        val meter = Device("d3", "Sayaç", "Mutfak", listOf(entity("number.x", "5", "Sayaç Ayar"), entity("sensor.flow", "1.2", "Sayaç Akış")))
        assertEquals(listOf("sensor.flow"), DeviceSuggestion.candidates(meter).defaultValues)
    }

    @Test
    fun `rows are built from selection`() {
        val rows = DeviceSuggestion.rows(sensor, "Salon", listOf("sensor.sicaklik", "sensor.nem"), emptyList())
        assertEquals(listOf(ValueRow("Salon", listOf(ValueItem("sensor.sicaklik", 1), ValueItem("sensor.nem", 0)))), rows)

        val lampRows = DeviceSuggestion.rows(lamp, "Çalışma", emptyList(), listOf("light.study"))
        assertEquals(listOf(ButtonRow(listOf(ButtonItem("light.study", "Çalışma odası")))), lampRows)
    }

    @Test
    fun `entity names drop the device prefix`() {
        assertEquals("Nem", DeviceSuggestion.shortName(sensor.entities[2].state, sensor))
        assertEquals("Çalışma odası lamba", DeviceSuggestion.shortName(lamp.entities[1].state, lamp))
    }
}
