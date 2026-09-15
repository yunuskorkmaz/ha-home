package dev.yunuskorkmaz.evtile.mobile.editor

import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.HeaderItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutEditsTest {

    private val empty = LayoutRepository.emptyLayout()
    private fun button(n: Int) = ButtonItem("light.l$n", "L$n")

    @Test
    fun `header is limited to two items`() {
        var layout = empty
        repeat(2) { layout = LayoutEdits.addHeader(layout, HeaderItem("sensor.s$it", "S$it"))!! }
        assertNull(LayoutEdits.addHeader(layout, HeaderItem("sensor.extra", "X")))
    }

    @Test
    fun `buttons are limited to six`() {
        var layout = empty
        repeat(6) { layout = LayoutEdits.addButton(layout, button(it))!! }
        assertNull(LayoutEdits.addButton(layout, button(7)))
    }

    @Test
    fun `move reorders buttons`() {
        val layout = empty.copy(buttons = (0..3).map(::button))

        assertEquals(listOf("L1", "L2", "L0", "L3"), LayoutEdits.moveButton(layout, 0, 2).buttons.map { it.label })
        assertEquals(listOf("L3", "L0", "L1", "L2"), LayoutEdits.moveButton(layout, 3, 0).buttons.map { it.label })
        assertEquals(layout, LayoutEdits.moveButton(layout, 1, 9))
    }

    @Test
    fun `update and remove by index`() {
        val layout = empty.copy(buttons = (0..2).map(::button))

        val updated = LayoutEdits.updateButton(layout, 1, ButtonItem("light.l1", "Yeni"))
        assertEquals(listOf("L0", "Yeni", "L2"), updated.buttons.map { it.label })
        assertEquals(listOf("L0", "L2"), LayoutEdits.removeButton(layout, 1).buttons.map { it.label })
        assertEquals(layout, LayoutEdits.updateButton(layout, 5, button(5)))
    }

    @Test
    fun `button labels are flagged by word and total length`() {
        assertFalse(LayoutEdits.isButtonLabelTooLong("Buzdolabı"))
        assertFalse(LayoutEdits.isButtonLabelTooLong("Yatak odası"))
        assertTrue(LayoutEdits.isButtonLabelTooLong("Bulaşıkmakinesi"))
        assertTrue(LayoutEdits.isButtonLabelTooLong("Çalışma odası lamba"))
    }

    @Test
    fun `header labels are single line`() {
        assertFalse(LayoutEdits.isHeaderLabelTooLong("Sıcaklık"))
        assertTrue(LayoutEdits.isHeaderLabelTooLong("Salon sıcaklık"))
    }
}
