package dev.yunuskorkmaz.evtile.shared.tile

import dev.yunuskorkmaz.evtile.shared.config.ActionType
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.TextMode
import dev.yunuskorkmaz.evtile.shared.config.TextRow
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.UnitStyle
import dev.yunuskorkmaz.evtile.shared.config.ValueItem
import dev.yunuskorkmaz.evtile.shared.config.ValueRow
import org.junit.Assert.assertEquals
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

    private val values = mapOf(
        "sensor.temp" to EntityValue("21.46", "°C"),
        "sensor.humidity" to EntityValue("48.7", "%"),
        "sensor.power" to EntityValue("120.4", "W"),
        "light.kitchen" to EntityValue("on"),
        "cover.garage" to EntityValue("opening"),
        "binary_sensor.door" to EntityValue("off", lastChanged = "2026-09-15T07:05:00+00:00"),
    )

    private fun content(vararg rows: dev.yunuskorkmaz.evtile.shared.config.TileRow, overrides: Map<String, Boolean> = emptyMap()) =
        TileContent.from(TileConfig(rows = rows.toList()), values, overrides, formatter)

    @Test
    fun `value row formats each value with its unit style`() {
        val row = content(
            ValueRow(
                "Salon",
                listOf(
                    ValueItem("sensor.temp", 1, UnitStyle.SHORT),
                    ValueItem("sensor.humidity", 0, UnitStyle.SHORT),
                    ValueItem("sensor.power", 0, UnitStyle.FULL),
                ),
            ),
        ).rows.single()

        assertEquals(RowContent.Values(0, "Salon", listOf("21,5°", "49%", "120 W"), valueScales = listOf(1f, 1f, 1f)), row)
    }

    @Test
    fun `unit styles`() {
        val temp = EntityValue("21.46", "°C")
        assertEquals("21,5 °C", formatter.value(temp, 1, UnitStyle.FULL))
        assertEquals("21,5°", formatter.value(temp, 1, UnitStyle.SHORT))
        assertEquals("21,5", formatter.value(temp, 1, UnitStyle.NONE))
        assertEquals("120 W", formatter.value(EntityValue("120", "W"), 0, UnitStyle.SHORT))
        assertEquals("home", formatter.value(EntityValue("home"), 1, UnitStyle.SHORT))
        assertEquals("--", formatter.value(EntityValue("unavailable", "°C"), 1, UnitStyle.SHORT))
        assertEquals("--", formatter.value(null, 1, UnitStyle.SHORT))
    }

    @Test
    fun `last changed is shown in local time`() {
        assertEquals("10:05", formatter.lastChanged(EntityValue("on", lastChanged = "2026-09-15T07:05:00+00:00")))
        assertEquals("14.09 23:30", formatter.lastChanged(EntityValue("on", lastChanged = "2026-09-14T20:30:00+00:00")))
        assertEquals("--", formatter.lastChanged(EntityValue("on", lastChanged = "not a date")))
    }

    @Test
    fun `text row combines prefix and value`() {
        assertEquals(
            RowContent.Text(0, "Kapı 10:05"),
            content(TextRow("binary_sensor.door", TextMode.LAST_CHANGED, "Kapı ")).rows.single(),
        )
        assertEquals(RowContent.Text(0, "off"), content(TextRow("binary_sensor.door", TextMode.STATE)).rows.single())
    }

    @Test
    fun `empty placeholders and empty rows are skipped but keep source row index`() {
        val result = content(
            ValueRow("Boş", listOf(ValueItem(""))),
            ButtonRow(listOf(ButtonItem(""), ButtonItem("light.kitchen", "Mutfak"))),
            TextRow(""),
        )

        val buttons = result.rows.single() as RowContent.Buttons
        assertEquals(1, buttons.sourceRow)
        assertEquals("row:1:1", buttons.buttons.single().clickableId)
    }

    @Test
    fun `buttons carry active and actionable flags and honour overrides`() {
        val result = content(
            ButtonRow(
                listOf(
                    ButtonItem("light.kitchen", "Mutfak"),
                    ButtonItem("cover.garage", "Garaj"),
                    ButtonItem("sensor.temp", "Isı", ActionType.AUTO),
                ),
            ),
            overrides = mapOf("light.kitchen" to false),
        ).rows.single() as RowContent.Buttons

        assertEquals(listOf(false, true, false), result.buttons.map { it.active })
        assertEquals(listOf(true, true, false), result.buttons.map { it.actionable })
    }

    @Test
    fun `big value and title rows`() {
        val result = content(
            dev.yunuskorkmaz.evtile.shared.config.TitleRow("  Salon "),
            dev.yunuskorkmaz.evtile.shared.config.BigValueRow("Dışarısı", ValueItem("sensor.temp", 1, UnitStyle.SHORT)),
            dev.yunuskorkmaz.evtile.shared.config.TitleRow(""),
        )
        assertEquals(listOf(RowContent.Title(0, "Salon"), RowContent.BigValue(1, "Dışarısı", "21,5°")), result.rows)
    }

    @Test
    fun `placeholders are drawn in editor preview`() {
        val tile = TileConfig(
            rows = listOf(
                ValueRow("Salon", listOf(ValueItem(""), ValueItem("sensor.temp", 1, UnitStyle.SHORT))),
                ButtonRow(listOf(ButtonItem(""))),
                dev.yunuskorkmaz.evtile.shared.config.TitleRow(""),
                TextRow("", prefix = "Kapı "),
            ),
        )
        val result = TileContent.from(tile, values, formatter = formatter, placeholder = "?")

        assertEquals(RowContent.Values(0, "Salon", listOf("?", "21,5°"), valueScales = listOf(1f, 1f)), result.rows[0])
        assertEquals("?", (result.rows[1] as RowContent.Buttons).buttons.single().label)
        assertEquals(RowContent.Title(2, "?"), result.rows[2])
        assertEquals(RowContent.Text(3, "Kapı ?"), result.rows[3])
        // Saatte (placeholder yok) yalnızca dolu değer kalır
        assertEquals(1, TileContent.from(tile, values, formatter = formatter).rows.size)
    }

    @Test
    fun `button icons resolve from domain and text size sets metrics`() {
        val tile = TileConfig(
            rows = listOf(
                ButtonRow(
                    listOf(
                        ButtonItem("light.kitchen", "Mutfak"),
                        ButtonItem("switch.tv", "TV", icon = dev.yunuskorkmaz.evtile.shared.config.TileIcon.TV),
                        ButtonItem("sensor.temp", "Isı"),
                    ),
                ),
            ),
            textSize = dev.yunuskorkmaz.evtile.shared.config.TextSize.SMALL,
        )
        val result = TileContent.from(tile, values, formatter = formatter)
        val icons = (result.rows.single() as RowContent.Buttons).buttons.map { it.icon }
        assertEquals(
            listOf(dev.yunuskorkmaz.evtile.shared.config.TileIcon.LIGHT, dev.yunuskorkmaz.evtile.shared.config.TileIcon.TV, dev.yunuskorkmaz.evtile.shared.config.TileIcon.NONE),
            icons,
        )
        assertTrue((result.rows.single() as RowContent.Buttons).buttons.all { it.scale == 0.9f })
    }

    @Test
    fun `text size resolves item then row then tile`() {
        val tile = TileConfig(
            rows = listOf(
                ValueRow(
                    "Salon",
                    listOf(ValueItem("sensor.temp", textSize = dev.yunuskorkmaz.evtile.shared.config.TextSize.XLARGE), ValueItem("sensor.humidity")),
                    textSize = dev.yunuskorkmaz.evtile.shared.config.TextSize.SMALL,
                    card = false,
                ),
                TextRow("binary_sensor.door"),
            ),
            textSize = dev.yunuskorkmaz.evtile.shared.config.TextSize.XXSMALL,
        )
        val result = TileContent.from(tile, values, formatter = formatter)
        val row = result.rows[0] as RowContent.Values

        assertEquals(0.9f, row.labelScale)
        assertEquals(listOf(1.3f, 0.9f), row.valueScales)
        assertEquals(false, row.card)
        assertEquals(0.7f, (result.rows[1] as RowContent.Text).scale)
    }

    @Test
    fun `row items are capped at three`() {
        val row = content(ValueRow("", (1..5).map { ValueItem("sensor.temp") })).rows.single() as RowContent.Values
        assertEquals(3, row.values.size)
    }

    @Test
    fun `clickable ids round trip`() {
        assertEquals(2 to 1, TileContent.buttonPositionOf(TileContent.buttonClickableId(2, 1)))
        assertNull(TileContent.buttonPositionOf("button:1"))
        assertNull(TileContent.buttonPositionOf("row:x:1"))
        assertNull(TileContent.buttonPositionOf("row:1"))
    }

    @Test
    fun `accent color parsing`() {
        assertEquals(0xFF854F0B.toInt(), ColorHex.parse("#854F0B"))
        assertEquals(0x80112233.toInt(), ColorHex.parse("#80112233"))
        assertNull(ColorHex.parse("#12345"))
        assertNull(TileContent.from(TileConfig(accentColor = "x"), values).accentColor)
        assertTrue(TileContent.from(TileConfig(), values).isEmpty)
    }

    @Test
    fun `detay dugmesi entity olmadan cizilir ve servis cagirmaz`() {
        val tile = TileConfig(
            rows = listOf(
                ButtonRow(listOf(ButtonItem(label = "Detay", action = ActionType.OPEN_DETAIL))),
            ),
        )

        val cell = (TileContent.from(tile, emptyMap()).rows.single() as RowContent.Buttons).buttons.single()

        assertTrue(cell.opensDetail)
        assertTrue(cell.actionable)
        assertEquals("Detay", cell.label)
    }
}
