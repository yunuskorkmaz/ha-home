package dev.yunuskorkmaz.evtile.wear.tile

// Tile ölçüleri (dp / sp). Yerleşim hesabı (TileGeometry) ve çizim
// (TileLayout) aynı değerleri kullanır; biri değişirse ikisi birlikte değişir.
object Dimens {
    // Dikdörtgen ekranda dış kenar boşluğu.
    const val EDGE_PADDING = 14f

    // Yuvarlak ekranda içeriğin daire kenarından uzaklığı.
    const val ROUND_EDGE_INSET = 6f

    const val BUTTON_MAX_SIZE = 56f

    // Dokunma hedefi alt sınırı.
    const val BUTTON_MIN_SIZE = 48f
    const val BUTTON_SIZE_STEP = 2f
    const val BUTTON_CORNER = 14f
    const val BUTTON_GAP = 8f
    const val BUTTON_BORDER = 1f
    const val BUTTON_LABEL_PADDING = 4f
    const val BUTTON_LABEL_TEXT = 12f

    const val SECTION_GAP = 6f

    const val HEADER_HEIGHT = 38f
    const val HEADER_VALUE_TEXT = 20f
    const val HEADER_LABEL_TEXT = 11f
    const val HEADER_CELL_MIN_WIDTH = 48f

    // Geniş satırda (ör. düğmesiz düzen) hücreler kenarlara dağılmasın.
    const val HEADER_CELL_MAX_WIDTH = 72f

    const val FOOTER_HEIGHT = 16f
    const val FOOTER_TEXT = 12f
    const val FOOTER_MIN_WIDTH = 80f
    const val FOOTER_MAX_WIDTH = 160f
}
