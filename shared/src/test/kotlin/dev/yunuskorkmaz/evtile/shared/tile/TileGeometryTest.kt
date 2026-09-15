package dev.yunuskorkmaz.evtile.shared.tile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TileGeometryTest {

    private val watch7 = ScreenShape(226f, 226f, isRound = true)
    private val small = ScreenShape(192f, 192f, isRound = true)
    private val rect = ScreenShape(220f, 240f, isRound = false)

    private fun values(label: String = "Salon", vararg v: String = arrayOf("25.4°", "36%")) =
        RowContent.Values(0, label, v.toList())

    private fun buttons(count: Int) =
        RowContent.Buttons(0, (0 until count).map { ButtonCell("row:0:$it", "L$it", active = false, actionable = true) })

    private val text = RowContent.Text(0, "Zil 01:28")

    @Test
    fun `two climate rows, three buttons and a text row fit on Watch7`() {
        val rows = listOf(values(), values("Yatak"), buttons(3), text)
        val g = TileGeometryFitter.fit(watch7, rows)

        assertEquals(4, g.visibleRows)
        assertTrue(g.buttonSize >= TileDimens.BUTTON_MIN_SIZE)
        assertTrue(g.truncatedRows.isEmpty())
    }

    @Test
    fun `title, big value, values and text fit on Watch7`() {
        val rows = listOf(RowContent.Title(0, "Dışarısı"), RowContent.BigValue(0, "Sıcaklık", "21.5°"), values("", "48%", "12 km/h"), text)
        assertEquals(4, TileGeometryFitter.fit(watch7, rows).visibleRows)
    }

    @Test
    fun `two button rows with climate and text fit on Watch7`() {
        val g = TileGeometryFitter.fit(watch7, listOf(values(), buttons(3), buttons(3), text))
        assertEquals(4, g.visibleRows)
    }

    @Test
    fun `rows that do not fit are dropped from the bottom`() {
        val rows = listOf(values(), values(), values(), buttons(3), buttons(3), text, text)
        val g = TileGeometryFitter.fit(watch7, rows)

        assertTrue(g.visibleRows in 1 until rows.size)
        assertEquals(g.visibleRows, g.rowWidths.size)
    }

    @Test
    fun `small screen shows fewer rows than Watch7`() {
        val rows = listOf(values(), values("Yatak"), buttons(3), buttons(3), text)
        assertTrue(TileGeometryFitter.fit(small, rows).visibleRows < TileGeometryFitter.fit(watch7, rows).visibleRows)
    }

    @Test
    fun `long values are reported as truncated`() {
        val g = TileGeometryFitter.fit(watch7, listOf(values("Çalışma odası", "1234.5 kWh", "99.9 %", "25.4 °C")))
        assertEquals(setOf(0), g.truncatedRows)
    }

    @Test
    fun `value row label yields space to values`() {
        val short = values("Salon", "25.4°", "36%")
        assertEquals("Salon".length * TileDimens.LABEL_CHAR_WIDTH + TileDimens.LABEL_SLACK, TileGeometryFitter.valueLabelWidth(short, 180f))

        val long = values("Ekranlı Sıcaklık Sensörü", "25.4°", "36%")
        val labelWidth = TileGeometryFitter.valueLabelWidth(long, 150f)
        assertEquals(150f - 2 * TileDimens.VALUE_CARD_PADDING - TileGeometryFitter.valuesWidth(long) - TileDimens.VALUE_GAP, labelWidth)

        // Değerler satırı neredeyse dolduruyorsa etiket hiç çizilmez
        assertEquals(0f, TileGeometryFitter.valueLabelWidth(values("Salon", "1234.5 kWh", "99.9 %"), 150f))
    }

    @Test
    fun `smaller text size fits more rows`() {
        // Yazı ağırlıklı düzen: sınırı yazı yükseklikleri belirler (düğmeler ölçeklenmez).
        fun rows(scale: Float) = List(8) { RowContent.Values(0, "Oda$it", listOf("25.4°", "36%"), scale, listOf(scale, scale)) } +
            RowContent.Text(0, "Zil 01:28", scale)
        val normal = TileGeometryFitter.fit(watch7, rows(1f))
        val xsmall = TileGeometryFitter.fit(watch7, rows(0.7f))
        assertTrue("normal=${normal.visibleRows} xsmall=${xsmall.visibleRows}", xsmall.visibleRows > normal.visibleRows)
    }

    @Test
    fun `value row height follows its largest item`() {
        val mixed = RowContent.Values(0, "Salon", listOf("25.4°", "36%"), labelScale = 0.8f, valueScales = listOf(1.3f, 0.8f))
        assertEquals(TileDimens.VALUE_ROW_HEIGHT * 1.3f, TileGeometryFitter.rowHeight(mixed, 56f))
    }

    @Test
    fun `pill buttons share the row width and fit long labels better`() {
        fun cells(n: Int) = (0 until n).map { ButtonCell("row:0:$it", "Çalışma odası", active = false, actionable = true, icon = dev.yunuskorkmaz.evtile.shared.config.TileIcon.LIGHT) }
        val two = RowContent.Buttons(0, cells(2), dev.yunuskorkmaz.evtile.shared.config.ButtonStyle.PILL)
        val g = TileGeometryFitter.fit(watch7, listOf(values(), two, text))

        assertEquals(3, g.visibleRows)
        assertTrue(g.rowWidths[1] in TileDimens.PILL_MIN_WIDTH..TileDimens.PILL_MAX_WIDTH)
        assertEquals(TileDimens.PILL_HEIGHT, TileGeometryFitter.rowHeight(two, 56f))
    }

    @Test
    fun `button size never goes below touch target minimum`() {
        for (diameter in 150..300 step 10) {
            for (rows in listOf(listOf(buttons(3)), listOf(values(), buttons(3), buttons(3)), listOf(buttons(3), buttons(3), buttons(3)))) {
                val g = TileGeometryFitter.fit(ScreenShape(diameter.toFloat(), diameter.toFloat(), true), rows)
                assertTrue(g.buttonSize >= TileDimens.BUTTON_MIN_SIZE)
            }
        }
    }

    @Test
    fun `rectangular screen uses padded width capped at row max`() {
        val g = TileGeometryFitter.fit(rect, listOf(values(), buttons(3), text))
        assertEquals(3, g.visibleRows)
        assertEquals(0f, g.verticalOffset)
        assertEquals(minOf(220f - 2 * TileDimens.EDGE_PADDING, TileDimens.ROW_MAX_WIDTH), g.rowWidths[0])
    }

    @Test
    fun `empty content has no visible rows`() {
        assertEquals(0, TileGeometryFitter.fit(watch7, emptyList()).visibleRows)
        assertFalse(TileGeometryFitter.fit(watch7, listOf(text)).truncatedRows.contains(0))
    }
}
