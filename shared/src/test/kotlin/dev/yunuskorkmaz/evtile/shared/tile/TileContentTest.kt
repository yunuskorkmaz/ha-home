package dev.yunuskorkmaz.evtile.shared.tile

import dev.yunuskorkmaz.evtile.shared.config.ActionType
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.config.FooterItem
import dev.yunuskorkmaz.evtile.shared.config.FooterMode
import dev.yunuskorkmaz.evtile.shared.config.HeaderItem
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class TileContentTest {

    private val zone = ZoneId.of("Europe/Istanbul")
    private val formatter = ValueFormatter(
        locale = Locale.forLanguageTag("tr-TR"),
        zone = zone,
        now = { ZonedDateTime.of(2026, 9, 15, 12, 0, 0, 0, zone) },
    )

    private fun config(buttons: Int = 0) = TileConfig(
        connection = Connection("", "https://ha.example.com", ""),
        header = listOf(
            HeaderItem("sensor.temp", "Salon", decimals = 1),
            HeaderItem("sensor.humidity", "Nem", decimals = 0, showUnit = false),
            HeaderItem("sensor.extra", "Fazla"),
        ),
        buttons = (0 until buttons).map { ButtonItem("light.l$it", "L$it") },
        footer = FooterItem("binary_sensor.door", FooterMode.LAST_CHANGED, "Kapı "),
    )

    @Test
    fun `header values are formatted with locale, decimals and unit`() {
        val content = TileContent.from(
            config(),
            mapOf(
                "sensor.temp" to EntityValue("21.46", "°C"),
                "sensor.humidity" to EntityValue("48.7", "%"),
            ),
            formatter = formatter,
        )

        assertEquals(listOf(HeaderCell("Salon", "21,5 °C"), HeaderCell("Nem", "49")), content.header)
    }

    @Test
    fun `missing and unavailable values show dashes`() {
        assertEquals("--", formatter.headerValue(null, 1, true))
        assertEquals("--", formatter.headerValue(EntityValue("unavailable"), 1, true))
        assertEquals("--", formatter.lastChanged(EntityValue("on", lastChanged = "not a date")))
    }

    @Test
    fun `non numeric header state is shown as is`() {
        assertEquals("home", formatter.headerValue(EntityValue("home"), 1, true))
    }

    @Test
    fun `last changed is shown in local time`() {
        // 07:05 UTC = 10:05 İstanbul
        assertEquals("10:05", formatter.lastChanged(EntityValue("on", lastChanged = "2026-09-15T07:05:00+00:00")))
        assertEquals("14.09 23:30", formatter.lastChanged(EntityValue("on", lastChanged = "2026-09-14T20:30:00+00:00")))
    }

    @Test
    fun `footer combines prefix and value`() {
        val content = TileContent.from(
            config(),
            mapOf("binary_sensor.door" to EntityValue("off", lastChanged = "2026-09-15T07:05:00+00:00")),
            formatter = formatter,
        )
        assertEquals("Kapı 10:05", content.footer)
    }

    @Test
    fun `header and buttons are capped`() {
        val content = TileContent.from(config(buttons = 8), emptyMap(), formatter = formatter)
        assertEquals(2, content.header.size)
        assertEquals(6, content.buttons.size)
    }

    @Test
    fun `button rows follow the grid rule`() {
        assertEquals(emptyList<Int>(), TileContent.rowsFor(0))
        assertEquals(listOf(1), TileContent.rowsFor(1))
        assertEquals(listOf(3), TileContent.rowsFor(3))
        assertEquals(listOf(2, 2), TileContent.rowsFor(4))
        assertEquals(listOf(3, 2), TileContent.rowsFor(5))
        assertEquals(listOf(3, 3), TileContent.rowsFor(6))
    }

    @Test
    fun `buttons carry active and actionable flags`() {
        val cfg = config().copy(
            buttons = listOf(
                ButtonItem("light.kitchen", "Mutfak"),
                ButtonItem("cover.garage", "Garaj"),
                ButtonItem("scene.movie", "Film"),
                ButtonItem("sensor.temp", "Isı"),
                ButtonItem("light.hall", "Hol", ActionType.PRESS),
            ),
        )
        val content = TileContent.from(
            cfg,
            mapOf(
                "light.kitchen" to EntityValue("on"),
                "cover.garage" to EntityValue("opening"),
                "scene.movie" to EntityValue("2026-09-15T07:05:00+00:00"),
            ),
            formatter = formatter,
        )

        assertEquals(listOf(true, true, false, false, false), content.buttons.map { it.active })
        assertEquals(listOf(true, true, true, false, false), content.buttons.map { it.actionable })
    }

    @Test
    fun `active override wins over reported state`() {
        val cfg = config().copy(buttons = listOf(ButtonItem("light.kitchen", "Mutfak"), ButtonItem("light.hall", "Hol")))
        val content = TileContent.from(
            cfg,
            mapOf("light.kitchen" to EntityValue("on"), "light.hall" to EntityValue("on")),
            activeOverrides = mapOf("light.kitchen" to false),
            formatter = formatter,
        )
        assertEquals(listOf(false, true), content.buttons.map { it.active })
    }

    @Test
    fun `clickable ids round trip`() {
        assertEquals(4, TileContent.buttonIndexOf(TileContent.buttonClickableId(4)))
        assertNull(TileContent.buttonIndexOf("header:1"))
        assertNull(TileContent.buttonIndexOf("button:x"))
    }

    @Test
    fun `accent color parsing`() {
        assertEquals(0xFF854F0B.toInt(), ColorHex.parse("#854F0B"))
        assertEquals(0x80112233.toInt(), ColorHex.parse("#80112233"))
        assertNull(ColorHex.parse("#12345"))
        assertNull(ColorHex.parse("brown"))
        assertTrue(TileContent.from(config().copy(accentColor = "x"), emptyMap(), formatter = formatter).accentColor == null)
        assertFalse(TileContent.from(config(), emptyMap(), formatter = formatter).accentColor == null)
    }
}
