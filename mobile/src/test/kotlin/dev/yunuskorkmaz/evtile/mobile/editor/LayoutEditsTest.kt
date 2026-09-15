package dev.yunuskorkmaz.evtile.mobile.editor

import dev.yunuskorkmaz.evtile.shared.config.AppConfig
import dev.yunuskorkmaz.evtile.shared.config.BigValueRow
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.TextRow
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.TitleRow
import dev.yunuskorkmaz.evtile.shared.config.ValueItem
import dev.yunuskorkmaz.evtile.shared.config.ValueRow
import dev.yunuskorkmaz.evtile.shared.ha.EntityState
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutEditsTest {

    private fun entity(id: String, state: String = "on", name: String? = null, unit: String? = null) = EntityState(
        id,
        state,
        buildJsonObject {
            if (name != null) put("friendly_name", name)
            if (unit != null) put("unit_of_measurement", unit)
        },
    )

    @Test
    fun `tiles are limited to three and at least one remains`() {
        var config = LayoutRepository.emptyLayout()
        repeat(5) { config = LayoutEdits.addTile(config, TileConfig()) }
        assertEquals(AppConfig.MAX_TILES, config.tiles.size)

        repeat(5) { config = LayoutEdits.removeTile(config, 0) }
        assertEquals(1, config.tiles.size)
    }

    @Test
    fun `rows move, update and remove`() {
        val tile = TileConfig(rows = listOf(TitleRow("A"), TitleRow("B"), TitleRow("C")))

        assertEquals(listOf("B", "C", "A"), LayoutEdits.moveRow(tile, 0, 2).rows.map { (it as TitleRow).text })
        assertEquals(listOf("A", "X", "C"), LayoutEdits.updateRow(tile, 1, TitleRow("X")).rows.map { (it as TitleRow).text })
        assertEquals(listOf("A", "C"), LayoutEdits.removeRow(tile, 1).rows.map { (it as TitleRow).text })
        assertEquals(tile, LayoutEdits.moveRow(tile, 0, 7))
    }

    @Test
    fun `assigning entities fills placeholders and appends up to three`() {
        var tile = TileConfig(rows = listOf(ValueRow("Salon", listOf(ValueItem()))))
        tile = LayoutEdits.assignEntity(tile, PickTarget(0, 0, 0), entity("sensor.temp", "25.4", unit = "°C"))
        tile = LayoutEdits.assignEntity(tile, PickTarget(0, 0, 1), entity("sensor.hum", "36.5", unit = "%"))
        tile = LayoutEdits.assignEntity(tile, PickTarget(0, 0, 2), entity("sensor.co2", "612"))
        val full = LayoutEdits.assignEntity(tile, PickTarget(0, 0, 3), entity("sensor.extra", "1"))

        val row = full.rows.single() as ValueRow
        assertEquals(listOf("sensor.temp", "sensor.hum", "sensor.co2"), row.values.map { it.entityId })
        // "%" ve tam sayı değer için ondalık 0, diğerlerinde 1 önerilir
        assertEquals(listOf(1, 0, 0), row.values.map { it.decimals })

        // Dolu öğede entity değişince kullanıcının ondalık ayarı korunur
        val custom = LayoutEdits.updateRow(full, 0, row.copy(values = row.values.mapIndexed { i, v -> if (i == 0) v.copy(decimals = 2) else v }))
        val changed = LayoutEdits.assignEntity(custom, PickTarget(0, 0, 0), entity("sensor.other", "7", unit = "%"))
        assertEquals(2, (changed.rows.single() as ValueRow).values[0].decimals)
    }

    @Test
    fun `button label is shortened from friendly name`() {
        val tile = TileConfig(rows = listOf(ButtonRow(listOf(ButtonItem()))))
        val result = LayoutEdits.assignEntity(tile, PickTarget(0, 0, 0), entity("light.study", name = "Çalışma odası lamba"))

        assertEquals(ButtonItem("light.study", "Çalışma odası"), (result.rows.single() as ButtonRow).buttons.single())
        assertEquals("Buzdolabı", LayoutEdits.suggestButtonLabel(entity("switch.fridge", name = "Buzdolabı")))
    }

    @Test
    fun `big value and text rows take a single entity`() {
        val tile = TileConfig(rows = listOf(BigValueRow("Dış", ValueItem()), TextRow()))
        val withBig = LayoutEdits.assignEntity(tile, PickTarget(0, 0), entity("sensor.out", "12.3", unit = "°C"))
        val withText = LayoutEdits.assignEntity(withBig, PickTarget(0, 1), entity("binary_sensor.door", "off"))

        assertEquals("sensor.out", (withText.rows[0] as BigValueRow).value.entityId)
        assertEquals("binary_sensor.door", (withText.rows[1] as TextRow).entityId)
    }

    @Test
    fun `label length warnings`() {
        assertFalse(LayoutEdits.isButtonLabelTooLong("Yatak odası"))
        assertTrue(LayoutEdits.isButtonLabelTooLong("Bulaşıkmakinesi"))
        assertFalse(LayoutEdits.isRowLabelTooLong("Salon"))
        assertTrue(LayoutEdits.isRowLabelTooLong("Çalışma odası"))
    }
}
