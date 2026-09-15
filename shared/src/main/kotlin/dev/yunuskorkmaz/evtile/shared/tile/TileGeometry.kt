package dev.yunuskorkmaz.evtile.shared.tile

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ScreenShape(val widthDp: Float, val heightDp: Float, val isRound: Boolean)

data class TileGeometry(
    val buttonSize: Float,
    val showHeader: Boolean,
    val showFooter: Boolean,
    // Metin satırlarının genişliği; yuvarlak ekranda bulunduğu yükseklikteki kiriş boyu.
    val headerWidth: Float,
    val footerWidth: Float,
    // Yığının ekran merkezine göre aşağı kayması (dp).
    val verticalOffset: Float = 0f,
)

// Header / düğme ızgarası / footer yığınının ekrana sığdığı en iyi yerleşimi seçer.
// Tercih sırası: önce düğmeler 56dp'den 48dp'ye küçülür, yetmezse footer, sonra
// header gizlenir (footer tek başına kalmaz). Yığın dikeyde ortalanır; yuvarlak
// ekranda sığmazsa MAX_VERTICAL_SHIFT'e kadar aşağı kaydırılarak denenir. Yuvarlak ekranda her satırın uç
// köşeleri (düğmelerde yuvarlatılmış köşe) daireye sığmalıdır.
object TileGeometryFitter {

    fun fit(screen: ScreenShape, headerCount: Int, buttonRows: List<Int>, hasFooter: Boolean): TileGeometry {
        val hasHeader = headerCount > 0
        val sizes = if (buttonRows.isEmpty()) listOf(TileDimens.BUTTON_MAX_SIZE) else buttonSizes()
        // Footer header'sız gösterilmez: header daha önemli bilgi.
        val sections = listOf(
            hasHeader to hasFooter,
            hasHeader to false,
            false to false,
        ).distinct()

        val offsets = if (screen.isRound) verticalOffsets() else listOf(0f)

        for ((showHeader, showFooter) in sections) {
            for (size in sizes) {
                for (offset in offsets) {
                    tryLayout(screen, headerCount, buttonRows, showHeader, showFooter, size, offset)?.let { return it }
                }
            }
        }
        // Hiçbiri sığmıyor (çok küçük ekran): yalnızca en küçük düğmeler.
        return TileGeometry(TileDimens.BUTTON_MIN_SIZE, showHeader = false, showFooter = false, 0f, 0f)
    }

    private fun verticalOffsets(): List<Float> {
        val steps = (TileDimens.MAX_VERTICAL_SHIFT / TileDimens.VERTICAL_SHIFT_STEP).toInt()
        return (0..steps).map { it * TileDimens.VERTICAL_SHIFT_STEP }
    }

    private fun buttonSizes(): List<Float> {
        val steps = ((TileDimens.BUTTON_MAX_SIZE - TileDimens.BUTTON_MIN_SIZE) / TileDimens.BUTTON_SIZE_STEP).toInt()
        return (0..steps).map { TileDimens.BUTTON_MAX_SIZE - it * TileDimens.BUTTON_SIZE_STEP }
    }

    private sealed interface Item {
        val height: Float

        data class Text(override val height: Float, val minWidth: Float, val maxWidth: Float) : Item
        data class ButtonRow(val count: Int, val size: Float) : Item {
            override val height: Float get() = size
        }
    }

    private fun tryLayout(
        screen: ScreenShape,
        headerCount: Int,
        buttonRows: List<Int>,
        showHeader: Boolean,
        showFooter: Boolean,
        size: Float,
        offset: Float,
    ): TileGeometry? {
        val header = Item.Text(
            height = TileDimens.HEADER_HEIGHT,
            minWidth = headerCount * TileDimens.HEADER_CELL_MIN_WIDTH,
            maxWidth = headerCount * TileDimens.HEADER_CELL_MAX_WIDTH,
        )
        val footer = Item.Text(TileDimens.FOOTER_HEIGHT, TileDimens.FOOTER_MIN_WIDTH, TileDimens.FOOTER_MAX_WIDTH)

        // (öğe, üstündeki boşluk) çiftleri
        val stack = buildList {
            if (showHeader) add(header to 0f)
            buttonRows.forEachIndexed { index, count ->
                val gap = when {
                    index > 0 -> TileDimens.BUTTON_GAP
                    isNotEmpty() -> TileDimens.SECTION_GAP
                    else -> 0f
                }
                add(Item.ButtonRow(count, size) to gap)
            }
            if (showFooter) add(footer to if (isNotEmpty()) TileDimens.SECTION_GAP else 0f)
        }

        val totalHeight = stack.sumOf { (item, gap) -> (item.height + gap).toDouble() }.toFloat()
        var top = -totalHeight / 2 + offset
        var headerWidth = 0f
        var footerWidth = 0f

        for ((item, gap) in stack) {
            top += gap
            val bottom = top + item.height
            val width = when (item) {
                is Item.Text -> textWidth(screen, top, bottom)
                    ?.takeIf { it >= item.minWidth }
                    ?.coerceAtMost(item.maxWidth)
                    ?: return null
                is Item.ButtonRow -> if (buttonRowFits(screen, item, top, bottom)) 0f else return null
            }
            if (item === header) headerWidth = width
            if (item === footer) footerWidth = width
            top = bottom
        }
        if (!screen.isRound && totalHeight > screen.heightDp - 2 * TileDimens.EDGE_PADDING) return null

        return TileGeometry(size, showHeader, showFooter, headerWidth, footerWidth, offset)
    }

    private fun textWidth(screen: ScreenShape, top: Float, bottom: Float): Float? {
        if (!screen.isRound) return screen.widthDp - 2 * TileDimens.EDGE_PADDING
        val radius = radius(screen)
        val far = max(-top, bottom)
        if (far >= radius) return null
        val chord = 2 * sqrt(radius * radius - far * far)
        return min(chord, 2 * radius)
    }

    private fun buttonRowFits(screen: ScreenShape, row: Item.ButtonRow, top: Float, bottom: Float): Boolean {
        val rowWidth = row.count * row.size + (row.count - 1) * TileDimens.BUTTON_GAP
        if (!screen.isRound) return rowWidth <= screen.widthDp - 2 * TileDimens.EDGE_PADDING

        val radius = radius(screen)
        val corner = min(TileDimens.BUTTON_CORNER, row.size / 2)
        // En uçtaki düğmenin köşe yayının merkezi daireye (yarıçap - köşe) mesafede kalmalı.
        val centerX = max(rowWidth / 2 - corner, 0f)
        val centerY = max(max(-top, bottom) - corner, 0f)
        return hypot(centerX, centerY) + corner <= radius
    }

    private fun radius(screen: ScreenShape): Float =
        min(screen.widthDp, screen.heightDp) / 2 - TileDimens.ROUND_EDGE_INSET
}
