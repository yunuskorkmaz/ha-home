package dev.yunuskorkmaz.evtile.shared.tile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TileGeometryTest {

    private val small = ScreenShape(192f, 192f, isRound = true)
    private val watch7Large = ScreenShape(227f, 227f, isRound = true)
    private val rect = ScreenShape(220f, 240f, isRound = false)

    @Test
    fun `large round fits header, six buttons and footer with smaller buttons`() {
        val g = TileGeometryFitter.fit(watch7Large, headerCount = 2, buttonRows = listOf(3, 3), hasFooter = true)

        assertTrue(g.showHeader)
        assertTrue(g.showFooter)
        assertTrue(g.buttonSize in TileDimens.BUTTON_MIN_SIZE..<TileDimens.BUTTON_MAX_SIZE)
        assertTrue(g.headerWidth >= 2 * TileDimens.HEADER_CELL_MIN_WIDTH)
        assertTrue(g.footerWidth >= TileDimens.FOOTER_MIN_WIDTH)
    }

    @Test
    fun `single row keeps full size buttons`() {
        val g = TileGeometryFitter.fit(watch7Large, headerCount = 2, buttonRows = listOf(3), hasFooter = true)

        assertEquals(TileDimens.BUTTON_MAX_SIZE, g.buttonSize)
        assertTrue(g.showHeader && g.showFooter)
    }

    @Test
    fun `small round drops sections before going under minimum size`() {
        val g = TileGeometryFitter.fit(small, headerCount = 2, buttonRows = listOf(3, 3), hasFooter = true)

        assertTrue(g.buttonSize >= TileDimens.BUTTON_MIN_SIZE)
        assertFalse(g.showFooter)
    }

    @Test
    fun `footer is dropped before header`() {
        for (diameter in 150..260) {
            val g = TileGeometryFitter.fit(
                ScreenShape(diameter.toFloat(), diameter.toFloat(), isRound = true),
                headerCount = 2,
                buttonRows = listOf(3, 3),
                hasFooter = true,
            )
            assertFalse("çap $diameter: footer var ama header yok", g.showFooter && !g.showHeader)
        }
    }

    @Test
    fun `no buttons shows header and footer`() {
        val g = TileGeometryFitter.fit(small, headerCount = 2, buttonRows = emptyList(), hasFooter = true)

        assertTrue(g.showHeader && g.showFooter)
        assertEquals(2 * TileDimens.HEADER_CELL_MAX_WIDTH, g.headerWidth)
    }

    @Test
    fun `rectangular screen uses padded width`() {
        val g = TileGeometryFitter.fit(rect, headerCount = 1, buttonRows = listOf(3, 3), hasFooter = true)

        assertEquals(TileDimens.BUTTON_MAX_SIZE, g.buttonSize)
        assertEquals(TileDimens.HEADER_CELL_MAX_WIDTH, g.headerWidth)
        assertTrue(g.showHeader && g.showFooter)
    }

    @Test
    fun `button size never goes below touch target minimum`() {
        for (diameter in 120..300 step 5) {
            for (rows in listOf(listOf(1), listOf(3), listOf(2, 2), listOf(3, 2), listOf(3, 3))) {
                val g = TileGeometryFitter.fit(
                    ScreenShape(diameter.toFloat(), diameter.toFloat(), isRound = true),
                    headerCount = 2,
                    buttonRows = rows,
                    hasFooter = true,
                )
                assertTrue(g.buttonSize >= TileDimens.BUTTON_MIN_SIZE)
            }
        }
    }
}
