package dev.yunuskorkmaz.evtile.mobile.entities

import dev.yunuskorkmaz.evtile.shared.ha.EntityState
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

class EntitySearchTest {

    private fun entity(id: String, state: String, name: String? = null) = EntityState(
        entityId = id,
        state = state,
        attributes = buildJsonObject { if (name != null) put("friendly_name", name) },
    )

    private val all = listOf(
        entity("sensor.power_status", "ok", "Güç durumu"),
        entity("sensor.living_temp", "21.5", "Salon sıcaklık"),
        entity("light.study", "on", "Çalışma odası lamba"),
        entity("binary_sensor.door", "off", "Kapı"),
        entity("scene.movie", "2026-09-15T07:00:00+00:00", "Film"),
        entity("lock.front", "locked", "Kapı kilidi"),
        entity("light.floor", "off", "Lambader"),
        entity("person.yunus", "home"),
    )

    @Test
    fun `search matches id and friendly name ignoring Turkish characters`() {
        val ids = EntitySearch.groups(all, "calisma", EntitySlot.BUTTON).flatMap { it.entities }.map { it.entityId }
        assertEquals(listOf("light.study"), ids)

        val byId = EntitySearch.groups(all, "LIGHT floor", EntitySlot.BUTTON).flatMap { it.entities }.map { it.entityId }
        assertEquals(listOf("light.floor"), byId)

        val kapi = EntitySearch.groups(all, "KAPI", EntitySlot.FOOTER).flatMap { it.entities }.map { it.entityId }.toSet()
        assertEquals(setOf("binary_sensor.door", "lock.front"), kapi)
    }

    @Test
    fun `header slot puts sensors first and numeric sensors on top`() {
        val groups = EntitySearch.groups(all, "", EntitySlot.HEADER)
        assertEquals("sensor", groups.first().domain)
        assertEquals(listOf("sensor.living_temp", "sensor.power_status"), groups.first().entities.map { it.entityId })
    }

    @Test
    fun `button slot puts actionable domains first`() {
        val domains = EntitySearch.groups(all, "", EntitySlot.BUTTON).map { it.domain }
        assertEquals(listOf("light", "scene"), domains.take(2))
        // Aksiyon almayan domain'ler gizlenmez, sona gider
        assertEquals(setOf("binary_sensor", "lock", "person", "sensor"), domains.drop(2).toSet())
    }

    @Test
    fun `entities within a group are sorted by display name`() {
        val lights = EntitySearch.groups(all, "", EntitySlot.BUTTON).first { it.domain == "light" }
        assertEquals(listOf("Çalışma odası lamba", "Lambader"), lights.entities.map { EntitySearch.displayName(it) })
    }

    @Test
    fun `display name falls back to object id`() {
        assertEquals("yunus", EntitySearch.displayName(entity("person.yunus", "home")))
        assertEquals("yunus", EntitySearch.displayName(entity("person.yunus", "home", "  ")))
    }
}
