package dev.yunuskorkmaz.evtile.wear.tile

// Tile renkleri (ARGB). Vurgu rengi config'ten gelir; bu değer yalnızca
// config'teki renk geçersizse kullanılır.
object Theme {
    const val DEFAULT_ACCENT = 0xFF854F0B.toInt()

    const val HEADER_VALUE = 0xFFF5F5F5.toInt()
    const val SECONDARY_TEXT = 0xFF9E9E9E.toInt()

    const val BUTTON_ACTIVE_LABEL = 0xFFFFFFFF.toInt()
    const val BUTTON_INACTIVE_FILL = 0xFF1C1C1E.toInt()
    const val BUTTON_INACTIVE_BORDER = 0xFF5C5C5C.toInt()
    const val BUTTON_INACTIVE_LABEL = 0xFFE0E0E0.toInt()

    // Aksiyon almayan entity'nin düğmesi.
    const val BUTTON_PASSIVE_LABEL = 0xFF8A8A8A.toInt()
}
