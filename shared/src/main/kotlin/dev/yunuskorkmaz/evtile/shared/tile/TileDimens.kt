package dev.yunuskorkmaz.evtile.shared.tile

// Tile ölçüleri (dp / sp). Saatteki çizim (TileLayout), telefondaki önizleme
// ve yerleşim hesabı (TileGeometry) aynı değerleri kullanır.
object TileDimens {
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
    const val BUTTON_LABEL_PADDING = 2f
    const val BUTTON_LABEL_TEXT = 10f

    // Uzun etiket ("Çalışma odası") iki satıra bölünür; tek kelime yine "…" ile kesilir.
    const val BUTTON_LABEL_MAX_LINES = 2

    const val SECTION_GAP = 6f

    // Yuvarlak ekranda yığın en fazla bu kadar aşağı kaydırılabilir: header geniş,
    // footer dar olduğu için aşağı kaydırmak header'a dairenin geniş kısmını verir.
    const val MAX_VERTICAL_SHIFT = 20f
    const val VERTICAL_SHIFT_STEP = 2f

    const val HEADER_HEIGHT = 38f
    const val HEADER_VALUE_TEXT = 18f
    const val HEADER_LABEL_TEXT = 11f
    // "21.5 °C" gibi tipik bir değer 18sp kalın yazıda ~64dp tutar; daha dar
    // hücrede değer "…" ile kesilir. Yerleşim hesabı header'ı bundan daraltmaz.
    const val HEADER_CELL_MIN_WIDTH = 68f

    // Geniş satırda (ör. düğmesiz düzen) hücreler kenarlara dağılmasın.
    const val HEADER_CELL_MAX_WIDTH = 84f

    // Yan yana iki değerin metni birbirine değmesin.
    const val HEADER_CELL_PADDING = 4f

    const val FOOTER_HEIGHT = 16f
    const val FOOTER_TEXT = 12f
    const val FOOTER_MIN_WIDTH = 80f
    const val FOOTER_MAX_WIDTH = 160f
}
