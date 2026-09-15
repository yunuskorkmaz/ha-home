package dev.yunuskorkmaz.evtile.shared.tile

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ScreenShape(val widthDp: Float, val heightDp: Float, val isRound: Boolean)

data class TileGeometry(
    val buttonSize: Float,
    // Baştan kaç satır çizilir; kalanlar ekrana sığmıyor.
    val visibleRows: Int,
    // Görünen her satırın genişliği (düğme satırında kullanılmaz).
    val rowWidths: List<Float>,
    // Yığının ekran merkezine göre dikey kayması (dp, + aşağı).
    val verticalOffset: Float,
    // Metni tahminen genişliğe sığmayan satırlar (content.rows sırası); "…" ile kesilir.
    val truncatedRows: Set<Int>,
)

// Satır yığınının ekrana sığdığı yerleşimi seçer. Tercih sırası: tüm satırlar
// görünsün; bunun için düğmeler 56dp'den 48dp'ye küçülür ve yığın ±20dp
// kaydırılır. Yine sığmazsa alttan satır gizlenir. Yuvarlak ekranda her
// satırın uç köşeleri (düğmelerde yuvarlatılmış köşe) daireye sığmalıdır.
object TileGeometryFitter {

    fun fit(screen: ScreenShape, rows: List<RowContent>): TileGeometry {
        val offsets = if (screen.isRound) verticalOffsets() else listOf(0f)
        for (visible in rows.size downTo 1) {
            val candidate = rows.take(visible)
            val sizes = if (candidate.any { it is RowContent.Buttons }) buttonSizes() else listOf(TileDimens.BUTTON_MAX_SIZE)
            for (size in sizes) {
                for (offset in offsets) {
                    tryLayout(screen, candidate, size, offset)?.let { return it }
                }
            }
        }
        return TileGeometry(TileDimens.BUTTON_MIN_SIZE, visibleRows = if (rows.isEmpty()) 0 else 1, rowWidths = listOf(0f), verticalOffset = 0f, truncatedRows = emptySet())
    }

    private fun buttonSizes(): List<Float> {
        val steps = ((TileDimens.BUTTON_MAX_SIZE - TileDimens.BUTTON_MIN_SIZE) / TileDimens.BUTTON_SIZE_STEP).toInt()
        return (0..steps).map { TileDimens.BUTTON_MAX_SIZE - it * TileDimens.BUTTON_SIZE_STEP }
    }

    // 0, +2, -2, +4, -4 ... ±MAX
    private fun verticalOffsets(): List<Float> {
        val steps = (TileDimens.MAX_VERTICAL_SHIFT / TileDimens.VERTICAL_SHIFT_STEP).toInt()
        return listOf(0f) + (1..steps).flatMap {
            val shift = it * TileDimens.VERTICAL_SHIFT_STEP
            listOf(shift, -shift)
        }
    }

    fun rowHeight(row: RowContent, buttonSize: Float): Float = when (row) {
        is RowContent.Values -> TileDimens.VALUE_ROW_HEIGHT
        is RowContent.Buttons -> buttonSize
        is RowContent.Text -> TileDimens.TEXT_ROW_HEIGHT
        is RowContent.BigValue -> TileDimens.BIG_VALUE_ROW_HEIGHT
        is RowContent.Title -> TileDimens.TITLE_ROW_HEIGHT
    }

    // İki düğme satırı arası ızgara boşluğu, diğer geçişler bölüm boşluğu.
    fun gapBefore(rows: List<RowContent>, index: Int): Float = when {
        index == 0 -> 0f
        rows[index] is RowContent.Buttons && rows[index - 1] is RowContent.Buttons -> TileDimens.BUTTON_GAP
        else -> TileDimens.SECTION_GAP
    }

    private fun tryLayout(screen: ScreenShape, rows: List<RowContent>, size: Float, offset: Float): TileGeometry? {
        val totalHeight = rows.indices.sumOf { (gapBefore(rows, it) + rowHeight(rows[it], size)).toDouble() }.toFloat()
        if (!screen.isRound && totalHeight > screen.heightDp - 2 * TileDimens.EDGE_PADDING) return null

        var top = -totalHeight / 2 + offset
        val widths = mutableListOf<Float>()
        val truncated = mutableSetOf<Int>()

        rows.forEachIndexed { index, row ->
            top += gapBefore(rows, index)
            val bottom = top + rowHeight(row, size)
            when (row) {
                is RowContent.Buttons -> {
                    if (!buttonRowFits(screen, row.buttons.size, size, top, bottom)) return null
                    widths += 0f
                }
                else -> {
                    val minWidth = when (row) {
                        is RowContent.Values -> TileDimens.VALUE_ROW_MIN_WIDTH
                        is RowContent.BigValue -> TileDimens.BIG_VALUE_MIN_WIDTH
                        is RowContent.Title -> TileDimens.TITLE_MIN_WIDTH
                        else -> TileDimens.TEXT_ROW_MIN_WIDTH
                    }
                    val width = textRowWidth(screen, top, bottom)?.takeIf { it >= minWidth } ?: return null
                    val drawn = min(width, TileDimens.ROW_MAX_WIDTH)
                    widths += drawn
                    if (estimatedWidth(row) > drawn) truncated += index
                }
            }
            top = bottom
        }
        return TileGeometry(size, rows.size, widths, offset, truncated)
    }

    // Değer satırında değerler önceliklidir: etiket, değerlerin tahmini genişliğinden
    // kalan alana sığdırılır (taşarsa "…"). Yer kalmazsa 0 döner ve etiket çizilmez.
    fun valueLabelWidth(row: RowContent.Values, rowWidth: Float): Float {
        if (row.label.isEmpty()) return 0f
        val values = valuesWidth(row)
        val available = rowWidth - values - TileDimens.VALUE_GAP
        val needed = row.label.length * TileDimens.LABEL_CHAR_WIDTH + TileDimens.LABEL_SLACK
        return if (available < TileDimens.VALUE_LABEL_MIN_WIDTH) 0f else min(available, needed)
    }

    fun valuesWidth(row: RowContent.Values): Float =
        row.values.sumOf { (it.length * TileDimens.VALUE_CHAR_WIDTH).toDouble() }.toFloat() +
            (row.values.size - 1) * TileDimens.VALUE_GAP

    fun estimatedWidth(row: RowContent): Float = when (row) {
        is RowContent.Values -> {
            val label = row.label.length * TileDimens.LABEL_CHAR_WIDTH + if (row.label.isNotEmpty()) TileDimens.VALUE_GAP else 0f
            label + row.values.sumOf { (it.length * TileDimens.VALUE_CHAR_WIDTH).toDouble() }.toFloat() +
                (row.values.size - 1) * TileDimens.VALUE_GAP
        }
        is RowContent.Text -> row.text.length * TileDimens.TEXT_CHAR_WIDTH
        is RowContent.BigValue -> max(row.value.length * TileDimens.BIG_VALUE_CHAR_WIDTH, row.label.length * TileDimens.LABEL_CHAR_WIDTH)
        is RowContent.Title -> row.text.length * TileDimens.TITLE_CHAR_WIDTH
        is RowContent.Buttons -> 0f
    }

    private fun textRowWidth(screen: ScreenShape, top: Float, bottom: Float): Float? {
        if (!screen.isRound) return screen.widthDp - 2 * TileDimens.EDGE_PADDING
        val radius = radius(screen)
        val far = max(abs(top), abs(bottom))
        if (far >= radius) return null
        return 2 * sqrt(radius * radius - far * far)
    }

    private fun buttonRowFits(screen: ScreenShape, count: Int, size: Float, top: Float, bottom: Float): Boolean {
        val rowWidth = count * size + (count - 1) * TileDimens.BUTTON_GAP
        if (!screen.isRound) return rowWidth <= screen.widthDp - 2 * TileDimens.EDGE_PADDING

        val radius = radius(screen)
        val corner = min(TileDimens.BUTTON_CORNER, size / 2)
        // En uçtaki düğmenin köşe yayının merkezi daireye (yarıçap - köşe) mesafede kalmalı.
        val centerX = max(rowWidth / 2 - corner, 0f)
        val centerY = max(max(abs(top), abs(bottom)) - corner, 0f)
        return hypot(centerX, centerY) + corner <= radius
    }

    private fun radius(screen: ScreenShape): Float =
        min(screen.widthDp, screen.heightDp) / 2 - TileDimens.ROUND_EDGE_INSET
}
