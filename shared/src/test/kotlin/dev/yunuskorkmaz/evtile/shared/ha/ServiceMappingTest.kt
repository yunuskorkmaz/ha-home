package dev.yunuskorkmaz.evtile.shared.ha

import dev.yunuskorkmaz.evtile.shared.config.ActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceMappingTest {

    private fun auto(entityId: String) = ServiceMapping.resolve(entityId, ActionType.AUTO)

    @Test
    fun `auto maps toggleable domains to toggle`() {
        for (domain in listOf("light", "switch", "fan", "input_boolean", "cover")) {
            assertEquals(ServiceCall(domain, "toggle", "$domain.x"), auto("$domain.x"))
        }
    }

    @Test
    fun `auto maps scene and script to turn_on`() {
        assertEquals(ServiceCall("scene", "turn_on", "scene.movie"), auto("scene.movie"))
        assertEquals(ServiceCall("script", "turn_on", "script.goodnight"), auto("script.goodnight"))
    }

    @Test
    fun `auto maps buttons to press`() {
        assertEquals(ServiceCall("button", "press", "button.restart"), auto("button.restart"))
        assertEquals(ServiceCall("input_button", "press", "input_button.bell"), auto("input_button.bell"))
    }

    @Test
    fun `other domains are passive`() {
        assertNull(auto("sensor.temperature"))
        assertNull(auto("binary_sensor.door"))
        assertTrue(ServiceMapping.supportedActions("sensor.temperature").isEmpty())
    }

    @Test
    fun `explicit action uses the entity domain`() {
        assertEquals(
            ServiceCall("light", "turn_off", "light.kitchen"),
            ServiceMapping.resolve("light.kitchen", ActionType.TURN_OFF),
        )
    }

    @Test
    fun `unsupported explicit action is rejected`() {
        assertNull(ServiceMapping.resolve("cover.garage", ActionType.TURN_ON))
        assertNull(ServiceMapping.resolve("light.kitchen", ActionType.PRESS))
        assertNull(ServiceMapping.resolve("scene.movie", ActionType.TOGGLE))
    }

    @Test
    fun `malformed entity ids are rejected`() {
        assertNull(auto("light"))
        assertNull(auto("light."))
        assertNull(auto(".kitchen"))
        assertNull(auto(""))
    }
}
