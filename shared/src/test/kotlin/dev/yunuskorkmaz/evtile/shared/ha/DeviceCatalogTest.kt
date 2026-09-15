package dev.yunuskorkmaz.evtile.shared.ha

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCatalogTest {

    private fun state(id: String, value: String = "1", name: String? = null) = EntityState(
        id,
        value,
        kotlinx.serialization.json.buildJsonObject { if (name != null) put("friendly_name", kotlinx.serialization.json.JsonPrimitive(name)) },
    )

    @Test
    fun `machine device names fall back to common entity name prefix`() {
        val entities = listOf(
            DeviceEntity(state("sensor.t", name = "Ekranlı Sıcaklık Sensörü Sıcaklık"), "temperature"),
            DeviceEntity(state("sensor.h", name = "Ekranlı Sıcaklık Sensörü Nem"), "humidity"),
        )
        assertEquals("Ekranlı Sıcaklık Sensörü", DeviceCatalog.readableName("0x14c19ffffee60354", "d1", entities))
        assertEquals("Lambader", DeviceCatalog.readableName("Lambader", "d1", entities))
        assertEquals("d9", DeviceCatalog.readableName(null, "d9", emptyList()))
    }

    @Test
    fun `areas are sorted with Turkish collation`() {
        val links = listOf(
            DeviceCatalog.EntityLink("light.a", "d1", "A", "Yatak odası"),
            DeviceCatalog.EntityLink("light.b", "d2", "B", "Çalışma odası"),
            DeviceCatalog.EntityLink("light.c", "d3", "C", "Salon"),
        )
        val areas = DeviceCatalog.devices(links, listOf(state("light.a"), state("light.b"), state("light.c"))).map { it.area }
        assertEquals(listOf("Çalışma odası", "Salon", "Yatak odası"), areas)
    }

    @Test
    fun `template uses device and area functions`() {
        val template = DeviceCatalog.TEMPLATE
        assertTrue(template.contains("device_id(s.entity_id)"))
        assertTrue(template.contains("area_name(s.entity_id)"))
        assertTrue(template.contains("| tojson"))
    }

    @Test
    fun `rendered list is parsed with nulls`() {
        val rendered = """[{"e":"sensor.t","d":"abc","n":"Ekranlı Sensör","a":"Salon","c":"temperature"},
            {"e":"sensor.b","d":"abc","n":"Ekranlı Sensör","a":null,"c":null}]"""
        val links = DeviceCatalog.parse(rendered)!!
        assertEquals(2, links.size)
        assertEquals("temperature", links[0].deviceClass)
        assertNull(links[1].areaName)
    }

    @Test
    fun `malformed rendering is null`() {
        assertNull(DeviceCatalog.parse("TemplateError"))
        assertNull(DeviceCatalog.parse("""{"e":"x"}"""))
    }

    @Test
    fun `links are grouped per device, unknown entities dropped, sorted by area`() {
        val links = listOf(
            DeviceCatalog.EntityLink("sensor.t", "d1", "Ekranlı Sensör", "Salon", "temperature"),
            DeviceCatalog.EntityLink("sensor.h", "d1", "Ekranlı Sensör", "Salon", "humidity"),
            DeviceCatalog.EntityLink("light.x", "d2", "Lambader", "Oturma", null),
            DeviceCatalog.EntityLink("switch.y", "d3", "Priz", null, null),
            DeviceCatalog.EntityLink("sensor.gone", "d1", "Ekranlı Sensör", "Salon", "battery"),
        )
        val devices = DeviceCatalog.devices(links, listOf(state("sensor.t"), state("sensor.h"), state("light.x"), state("switch.y")))

        assertEquals(listOf("Lambader", "Ekranlı Sensör", "Priz"), devices.map { it.name })
        assertEquals(listOf("sensor.t", "sensor.h"), devices[1].entities.map { it.state.entityId })
        assertNull(devices[2].area)
    }
}
