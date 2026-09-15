package dev.yunuskorkmaz.evtile.mobile.editor

import dev.yunuskorkmaz.evtile.shared.tile.ScreenShape
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.shared.tile.TileGeometryFitter
import org.junit.Assert.assertEquals
import org.junit.Test

class TileTemplatesTest {

    // Şablonlar Watch7'ye (226dp) tüm satırlarıyla sığmalı; doldurulmamış hâlde
    // editör önizlemesindeki gibi yer tutucularla ölçülür.
    @Test
    fun `every template fits on Watch7`() {
        val screen = ScreenShape(226f, 226f, isRound = true)
        for (template in TileTemplate.entries) {
            val content = TileContent.from(template.build(), emptyMap(), placeholder = "25.4°")
            val geometry = TileGeometryFitter.fit(screen, content.rows)
            assertEquals("${template.name} sığmıyor", content.rows.size, geometry.visibleRows)
        }
    }
}
