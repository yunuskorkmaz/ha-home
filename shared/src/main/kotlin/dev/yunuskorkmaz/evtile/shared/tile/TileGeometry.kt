package dev.yunuskorkmaz.evtile.shared.tile

import dev.yunuskorkmaz.evtile.shared.config.ButtonStyle
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ScreenShape(val widthDp: Float, val heightDp: Float, val isRound: Boolean)

data class TileGeometry(
    // Kare düğme boyutu (tüm kare düğme satırları için ortak).
    val buttonSize: Float,
    // Baştan kaç satır çizilir; kalanlar ekrana sığmıyor.
    val visibleRows: Int,
    // Görünen her satırın genişliği; kare düğme satırında 0, hap satırında tek hapın genişliği.
    val rowWidths: List<Float>,
    // Yığının ekran merkezine göre dikey kayması (dp, + aşağı).
    val verticalOffset: Float,
    // Metni tahminen genişliğe sığmayan satırlar (content.rows sırası); "…" ile kesilir.
    val truncatedRows: Set<Int>,
)

// Satır yığınının ekrana sığdığı yerleşimi seçer. Tercih sırası: tüm satırlar
// görünsün; bunun için kare düğmeler 56dp'den 48dp'ye küçülür ve yığın ±20dp
// kaydırılır. Yine sığmazsa alttan satır gizlenir. Yuvarlak ekranda her
// satırın uç köşeleri (düğmelerde yuvarlatılmış köşe) daireye sığmalıdır.
// Yazıya bağlı yükseklik ve genişlikler satırın/öğenin yazı ölçeğiyle hesaplanır.
object TileGeometryFitter {

    fun fit(screen: ScreenShape, rows: List<RowContent>): TileGeometry {
        val offsets = if (screen.isRound) verticalOffsets() else listOf(0f)
        for (visible in rows.size downTo 1) {
            val candidate = rows.take(visible)
            val hasSquare = candidate.any { it is RowContent.Buttons && it.style == ButtonStyle.SQUARE }
            val sizes = if (hasSquare) buttonSizes() else listOf(TileDimens.BUTTON_MAX_SIZE)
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

    // Değer satırının yüksekliği en büyük yazılı öğesine göre.
    fun rowHeight(row: RowContent, buttonSize: Float): Float = when (row) {
        is RowContent.Values -> TileDimens.VALUE_ROW_HEIGHT * valuesRowScale(row)
        is RowContent.Buttons -> if (row.style == ButtonStyle.PILL) TileDimens.PILL_HEIGHT else buttonSize
        is RowContent.Text -> TileMetrics(row.scale).textRowHeight
        is RowContent.BigValue -> TileMetrics(row.scale).bigValueRowHeight
        is RowContent.Title -> TileMetrics(row.scale).titleRowHeight
    }

    fun valuesRowScale(row: RowContent.Values): Float {
        val valueMax = row.values.indices.maxOfOrNull { row.valueScale(it) } ?: 1f
        return if (row.label.isNotEmpty()) max(valueMax, row.labelScale) else valueMax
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
            when {
                row is RowContent.Buttons && row.style == ButtonStyle.SQUARE -> {
                    if (!squareRowFits(screen, row.buttons.size, size, top, bottom)) return null
                    widths += 0f
                }
                row is RowContent.Buttons -> {
                    val pill = pillWidth(screen, row, top, bottom) ?: return null
                    widths += pill
                    val labelDrawn = row.iconPosition != dev.yunuskorkmaz.evtile.shared.config.IconPosition.ONLY
                    if (labelDrawn && row.buttons.any { pillLabelWidth(it, pill) < it.label.length * TileDimens.LABEL_CHAR_WIDTH * it.scale / TileDimens.BUTTON_LABEL_MAX_LINES }) {
                        truncated += index
                    }
                }
                else -> {
                    val minWidth = when (row) {
                        is RowContent.Values -> TileDimens.VALUE_ROW_MIN_WIDTH * valuesRowScale(row)
                        is RowContent.BigValue -> TileMetrics(row.scale).bigValueMinWidth
                        is RowContent.Title -> TileMetrics(row.scale).titleMinWidth
                        else -> TileMetrics((row as RowContent.Text).scale).textRowMinWidth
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
    // rowWidth kartın dış genişliğidir; kart varsa iç boşluk burada düşülür.
    fun valueLabelWidth(row: RowContent.Values, rowWidth: Float): Float {
        if (row.label.isEmpty()) return 0f
        val inner = rowWidth - if (row.card) 2 * TileDimens.VALUE_CARD_PADDING else 0f
        val available = inner - valuesWidth(row) - TileDimens.VALUE_GAP
        val needed = row.label.length * TileDimens.LABEL_CHAR_WIDTH * row.labelScale + TileDimens.LABEL_SLACK
        return if (available < TileDimens.VALUE_LABEL_MIN_WIDTH) 0f else min(available, needed)
    }

    fun valuesWidth(row: RowContent.Values): Float =
        row.values.withIndex().sumOf { (i, v) -> (v.length * TileDimens.VALUE_CHAR_WIDTH * row.valueScale(i)).toDouble() }.toFloat() +
            (row.values.size - 1) * TileDimens.VALUE_GAP

    fun estimatedWidth(row: RowContent): Float = when (row) {
        is RowContent.Values -> {
            val label = if (row.label.isNotEmpty()) row.label.length * TileDimens.LABEL_CHAR_WIDTH * row.labelScale + TileDimens.VALUE_GAP else 0f
            label + valuesWidth(row) + if (row.card) 2 * TileDimens.VALUE_CARD_PADDING else 0f
        }
        is RowContent.Text -> row.text.length * TileMetrics(row.scale).textCharWidth
        is RowContent.BigValue -> max(row.value.length * TileMetrics(row.scale).bigValueCharWidth, row.label.length * TileMetrics(row.scale).labelCharWidth)
        is RowContent.Title -> row.text.length * TileMetrics(row.scale).titleCharWidth
        is RowContent.Buttons -> 0f
    }

    // Hapın içinde etikete kalan genişlik.
    fun pillLabelWidth(cell: ButtonCell, pillWidth: Float): Float {
        val icon = if (cell.icon != dev.yunuskorkmaz.evtile.shared.config.TileIcon.NONE) {
            TileMetrics(cell.scale).buttonIconSize + TileDimens.PILL_ICON_GAP
        } else {
            0f
        }
        return pillWidth - 2 * TileDimens.PILL_PADDING - icon
    }

    private fun textRowWidth(screen: ScreenShape, top: Float, bottom: Float): Float? {
        if (!screen.isRound) return screen.widthDp - 2 * TileDimens.EDGE_PADDING
        val radius = radius(screen)
        val far = max(abs(top), abs(bottom))
        if (far >= radius) return null
        return 2 * sqrt(radius * radius - far * far)
    }

    private fun squareRowFits(screen: ScreenShape, count: Int, size: Float, top: Float, bottom: Float): Boolean {
        val rowWidth = count * size + (count - 1) * TileDimens.BUTTON_GAP
        if (!screen.isRound) return rowWidth <= screen.widthDp - 2 * TileDimens.EDGE_PADDING
        return cornersFit(screen, rowWidth, min(TileDimens.BUTTON_CORNER, size / 2), top, bottom)
    }

    // Hap genişliği: satırın kiriş genişliği haplar arasında paylaşılır (üst sınırlı).
    private fun pillWidth(screen: ScreenShape, row: RowContent.Buttons, top: Float, bottom: Float): Float? {
        val count = row.buttons.size
        val gaps = (count - 1) * TileDimens.BUTTON_GAP
        val available = if (screen.isRound) {
            val radius = radius(screen)
            val far = max(abs(top), abs(bottom)) - TileDimens.PILL_HEIGHT / 2
            // Uç yarım daireler: merkezleri (x, far) daireye (yarıçap - h/2) içinde kalmalı.
            val inner = radius - TileDimens.PILL_HEIGHT / 2
            if (far >= inner) return null
            2 * (sqrt(inner * inner - max(far, 0f) * max(far, 0f)) + TileDimens.PILL_HEIGHT / 2)
        } else {
            screen.widthDp - 2 * TileDimens.EDGE_PADDING
        }
        val width = min((available - gaps) / count, TileDimens.PILL_MAX_WIDTH)
        return width.takeIf { it >= TileDimens.PILL_MIN_WIDTH }
    }

    private fun cornersFit(screen: ScreenShape, rowWidth: Float, corner: Float, top: Float, bottom: Float): Boolean {
        val radius = radius(screen)
        // En uçtaki öğenin köşe yayının merkezi daireye (yarıçap - köşe) mesafede kalmalı.
        val centerX = max(rowWidth / 2 - corner, 0f)
        val centerY = max(max(abs(top), abs(bottom)) - corner, 0f)
        return hypot(centerX, centerY) + corner <= radius
    }

    private fun radius(screen: ScreenShape): Float =
        min(screen.widthDp, screen.heightDp) / 2 - TileDimens.ROUND_EDGE_INSET
}
