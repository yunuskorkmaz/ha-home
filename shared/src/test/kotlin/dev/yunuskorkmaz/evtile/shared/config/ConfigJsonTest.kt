package dev.yunuskorkmaz.evtile.shared.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigJsonTest {

    private val config = TileConfig(
        connection = Connection(
            internalUrl = "http://192.168.1.10:8123",
            externalUrl = "https://ha.example.com",
            token = "secret-token-value",
        ),
        header = listOf(HeaderItem("sensor.living_room_temperature", "Salon")),
        buttons = listOf(
            ButtonItem("light.kitchen", "Mutfak"),
            ButtonItem("scene.movie", "Film", ActionType.TURN_ON),
        ),
        footer = FooterItem("binary_sensor.front_door", FooterMode.LAST_CHANGED, "Kapı "),
    )

    @Test
    fun `encode then decode returns the same config`() {
        assertEquals(config, ConfigJson.decode(ConfigJson.encode(config)))
    }

    @Test
    fun `export does not contain the token`() {
        val exported = ConfigJson.encodeForExport(config)
        assertFalse(exported.contains("secret-token-value"))
        assertEquals("", ConfigJson.decode(exported)?.connection?.token)
    }

    @Test
    fun `toString masks the token`() {
        assertFalse(config.toString().contains("secret-token-value"))
        assertTrue(config.connection.toString().contains("token=***"))
    }

    @Test
    fun `malformed json decodes to null`() {
        assertNull(ConfigJson.decode("{not json"))
        assertNull(ConfigJson.decode("""{"version":1}"""))
    }

    @Test
    fun `unknown fields are ignored`() {
        val withExtra = ConfigJson.encode(config).replaceFirst("{", """{"futureField":true,""")
        assertEquals(config, ConfigJson.decode(withExtra))
    }

    @Test
    fun `unknown action falls back to AUTO`() {
        val text = ConfigJson.encode(config).replace("\"TURN_ON\"", "\"FUTURE_ACTION\"")
        assertEquals(ActionType.AUTO, ConfigJson.decode(text)?.buttons?.get(1)?.action)
    }

    @Test
    fun `missing optional fields use defaults`() {
        val minimal = """{"connection":{"internalUrl":"","externalUrl":"https://ha.example.com","token":"t"}}"""
        val decoded = ConfigJson.decode(minimal)
        assertEquals(emptyList<ButtonItem>(), decoded?.buttons)
        assertEquals("#854F0B", decoded?.accentColor)
        assertEquals(15, decoded?.refreshMinutes)
    }
}
