package dev.yunuskorkmaz.evtile.shared.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigJsonTest {

    private val config = AppConfig(
        connection = Connection("http://192.168.1.10:8123", "https://ha.example.com", "secret-token-value"),
        tiles = listOf(
            TileConfig(
                rows = listOf(
                    ValueRow("Salon", listOf(ValueItem("sensor.temp"), ValueItem("sensor.humidity", decimals = 0))),
                    ButtonRow(listOf(ButtonItem("light.kitchen", "Mutfak"), ButtonItem("scene.movie", "Film", ActionType.TURN_ON))),
                    TextRow("binary_sensor.front_door", TextMode.LAST_CHANGED, "Kapı "),
                    TitleRow("Salon"),
                    BigValueRow("Dışarısı", ValueItem("sensor.outdoor", 0, UnitStyle.FULL)),
                ),
            ),
            TileConfig(rows = listOf(ButtonRow(listOf(ButtonItem("switch.coffee", "Kahve")))), accentColor = "#1565C0"),
        ),
    )

    @Test
    fun `encode then decode returns the same config`() {
        assertEquals(config, ConfigJson.decode(ConfigJson.encode(config)))
    }

    @Test
    fun `row type is written as discriminator`() {
        val json = ConfigJson.encode(config)
        assertTrue(json.contains("\"type\":\"values\""))
        assertTrue(json.contains("\"type\":\"buttons\""))
        assertTrue(json.contains("\"type\":\"text\""))
        assertTrue(json.contains("\"type\":\"title\""))
        assertTrue(json.contains("\"type\":\"big_value\""))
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
        assertNull(ConfigJson.decode("""{"version":2}"""))
        assertNull(ConfigJson.decode("""{"version":2,"connection":{"internalUrl":"","externalUrl":"","token":""},"tiles":[{"rows":[{"type":"unknown"}]}]}"""))
    }

    @Test
    fun `unknown action falls back to AUTO`() {
        val text = ConfigJson.encode(config).replace("\"TURN_ON\"", "\"FUTURE_ACTION\"")
        val row = ConfigJson.decode(text)?.tiles?.first()?.rows?.get(1) as ButtonRow
        assertEquals(ActionType.AUTO, row.buttons[1].action)
    }

    @Test
    fun `v1 config is migrated to rows`() {
        val v1 = """
            {"version":1,
             "connection":{"internalUrl":"","externalUrl":"https://ha.example.com","token":"t"},
             "header":[{"entityId":"sensor.temp","label":"Salon","decimals":1,"showUnit":true},
                       {"entityId":"sensor.hum","label":"Nem","decimals":0,"showUnit":false}],
             "buttons":[{"entityId":"light.a","label":"A"},{"entityId":"light.b","label":"B"},
                        {"entityId":"light.c","label":"C"},{"entityId":"light.d","label":"D"}],
             "footer":{"entityId":"binary_sensor.door","mode":"STATE","prefix":"Kapı "},
             "accentColor":"#2E7D32","refreshMinutes":5}
        """.trimIndent()

        val migrated = ConfigJson.decode(v1)!!

        assertEquals(AppConfig.CURRENT_VERSION, migrated.version)
        assertEquals(5, migrated.refreshMinutes)
        val tile = migrated.tiles.single()
        assertEquals("#2E7D32", tile.accentColor)
        assertEquals(
            listOf(
                ValueRow("Salon", listOf(ValueItem("sensor.temp", 1, UnitStyle.FULL))),
                ValueRow("Nem", listOf(ValueItem("sensor.hum", 0, UnitStyle.NONE))),
                ButtonRow(listOf(ButtonItem("light.a", "A"), ButtonItem("light.b", "B"))),
                ButtonRow(listOf(ButtonItem("light.c", "C"), ButtonItem("light.d", "D"))),
                TextRow("binary_sensor.door", TextMode.STATE, "Kapı "),
            ),
            tile.rows,
        )
    }

    @Test
    fun `v1 config without version field is migrated`() {
        val v1 = """{"connection":{"internalUrl":"","externalUrl":"","token":""},"buttons":[{"entityId":"light.a","label":"A"}]}"""
        assertEquals(listOf<TileRow>(ButtonRow(listOf(ButtonItem("light.a", "A")))), ConfigJson.decode(v1)?.tiles?.single()?.rows)
    }

    @Test
    fun `empty placeholders are excluded from entity ids`() {
        val tile = TileConfig(rows = listOf(ValueRow("", listOf(ValueItem(""), ValueItem("sensor.a"))), TextRow("")))
        assertEquals(listOf("sensor.a"), tile.entityIds)
    }
}
