package dev.yunuskorkmaz.evtile.shared.tile

import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.TextMode
import dev.yunuskorkmaz.evtile.shared.config.TextRow
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.ValueItem
import dev.yunuskorkmaz.evtile.shared.config.ValueRow
import dev.yunuskorkmaz.evtile.shared.ha.ServiceCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StateTemplateTest {

    private val tile = TileConfig(
        rows = listOf(
            ValueRow("Isı", listOf(ValueItem("sensor.temp"))),
            ButtonRow(
                listOf(
                    ButtonItem("light.kitchen", "Mutfak"),
                    ButtonItem("sensor.temp", "Tekrar"),
                    ButtonItem("light.x\" }}{{ bad", "Kötü"),
                ),
            ),
            TextRow("binary_sensor.front_door", TextMode.LAST_CHANGED),
        ),
    )

    @Test
    fun `entity ids are deduplicated and validated`() {
        assertEquals(
            listOf("sensor.temp", "light.kitchen", "binary_sensor.front_door"),
            StateTemplate.entityIds(tile),
        )
    }

    @Test
    fun `template reads state, unit and last_changed for each id`() {
        val template = StateTemplate.build(listOf("sensor.temp", "light.kitchen"))

        assertTrue(template.startsWith("{{ {"))
        assertTrue(template.endsWith("} | tojson }}"))
        assertTrue(template.contains("\"sensor.temp\": {\"s\": states('sensor.temp')"))
        assertTrue(template.contains("state_attr('light.kitchen', 'unit_of_measurement')"))
        assertTrue(template.contains("(states.light.kitchen.last_changed.isoformat() if states.light.kitchen else none)"))
    }

    @Test
    fun `invalid ids never reach the template`() {
        val template = StateTemplate.build(listOf("light.x' }}{{ 7*7", "sensor.ok"))
        assertFalse(template.contains("7*7"))
        assertTrue(template.contains("sensor.ok"))
    }

    @Test
    fun `rendered json is parsed`() {
        val rendered = """{"sensor.temp": {"s": "21.46", "u": "°C", "c": "2026-09-15T07:05:00.123456+00:00"},
            "light.kitchen": {"s": "on", "u": null, "c": "2026-09-15T07:00:00+00:00"},
            "sensor.missing": {"s": "unknown", "u": null, "c": null}}"""

        val values = StateTemplate.parse(rendered)!!

        assertEquals(EntityValue("21.46", "°C", "2026-09-15T07:05:00.123456+00:00"), values["sensor.temp"])
        assertEquals(EntityValue("on", null, "2026-09-15T07:00:00+00:00"), values["light.kitchen"])
        assertEquals(EntityValue("unknown"), values["sensor.missing"])
    }

    @Test
    fun `malformed rendering is null`() {
        assertNull(StateTemplate.parse("TemplateError: UndefinedError"))
        assertNull(StateTemplate.parse("[1,2]"))
    }

    @Test
    fun `entries without state are skipped`() {
        assertEquals(emptyMap<String, EntityValue>(), StateTemplate.parse("""{"a.b": {"u": "W"}, "c.d": 5}"""))
    }

    @Test
    fun `optimistic expectation per service`() {
        fun call(service: String) = ServiceCall("light", service, "light.kitchen")
        assertFalse(OptimisticState.expectedActive(call("toggle"), currentlyActive = true))
        assertTrue(OptimisticState.expectedActive(call("toggle"), currentlyActive = false))
        assertFalse(OptimisticState.expectedActive(call("turn_off"), currentlyActive = true))
        assertTrue(OptimisticState.expectedActive(call("turn_on"), currentlyActive = false))
        assertTrue(OptimisticState.expectedActive(ServiceCall("button", "press", "button.x"), currentlyActive = false))
    }
}
