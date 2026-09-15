package dev.yunuskorkmaz.evtile.shared.tile

// Tile renkleri (ARGB). Saat ve telefon önizlemesi ortak kullanır. Vurgu rengi
// config'ten gelir; DEFAULT_ACCENT yalnızca config'teki renk geçersizse kullanılır.
object TileTheme {
    const val DEFAULT_ACCENT = 0xFF854F0B.toInt()

    const val HEADER_VALUE = 0xFFF5F5F5.toInt()
    const val SECONDARY_TEXT = 0xFF9AA0A6.toInt()

    // Değer satırının kartı; siyah zeminden hafifçe ayrılır.
    const val VALUE_CARD = 0xFF1B1C1F.toInt()

    const val BUTTON_ACTIVE_LABEL = 0xFFFFFFFF.toInt()
    const val BUTTON_INACTIVE_FILL = 0xFF2A2B2F.toInt()
    const val BUTTON_INACTIVE_LABEL = 0xFFE8EAED.toInt()

    // Aksiyon almayan entity'nin düğmesi.
    const val BUTTON_PASSIVE_FILL = 0xFF1B1C1F.toInt()
    const val BUTTON_PASSIVE_LABEL = 0xFF6F7378.toInt()
}
