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
    const val BUTTON_ICON_SIZE = 20f
    const val BUTTON_ICON_GAP = 2f

    // Hap düğme: yükseklik dokunma hedefi kadar, genişlik satırda paylaşılır.
    const val PILL_HEIGHT = 48f
    const val PILL_MIN_WIDTH = 64f
    const val PILL_MAX_WIDTH = 150f
    const val PILL_PADDING = 10f
    const val PILL_ICON_GAP = 6f

    // Uzun etiket ("Çalışma odası") iki satıra bölünür; tek kelime yine "…" ile kesilir.
    const val BUTTON_LABEL_MAX_LINES = 2

    const val SECTION_GAP = 6f

    // Editör önizlemesinde seçili satır çerçevesi.
    const val SELECTION_BORDER = 1.5f
    const val SELECTION_CORNER = 10f

    // Yuvarlak ekranda yığın en fazla bu kadar aşağı kaydırılabilir: header geniş,
    // footer dar olduğu için aşağı kaydırmak header'a dairenin geniş kısmını verir.
    const val MAX_VERTICAL_SHIFT = 20f
    const val VERTICAL_SHIFT_STEP = 2f

    // Değer satırı: solda küçük gri etiket, yanında kalın değerler, tek satır.
    const val VALUE_ROW_HEIGHT = 26f
    const val VALUE_TEXT = 16f
    const val VALUE_LABEL_TEXT = 11f
    const val VALUE_GAP = 8f
    const val VALUE_ROW_MIN_WIDTH = 96f

    // Değer satırı yuvarlatılmış kart içinde çizilir.
    const val VALUE_CARD_CORNER = 13f
    const val VALUE_CARD_PADDING = 10f

    // Değerlere yer kalınca etikete verilen en dar alan; daha azsa etiket çizilmez.
    const val VALUE_LABEL_MIN_WIDTH = 24f

    // Yerleşim hesabında genişlik tahmini için ölçülen ortalama karakter
    // genişlikleri (dp). Tahmin yalnızca "kesilebilir" uyarısı içindir.
    const val VALUE_CHAR_WIDTH = 10f
    const val LABEL_CHAR_WIDTH = 6.5f

    // Etiket kutusuna tahminin üstüne bırakılan pay (yazı tipi farkı).
    const val LABEL_SLACK = 4f

    const val BIG_VALUE_ROW_HEIGHT = 46f
    const val BIG_VALUE_TEXT = 28f
    const val BIG_VALUE_LABEL_TEXT = 11f
    const val BIG_VALUE_CHAR_WIDTH = 15f
    const val BIG_VALUE_MIN_WIDTH = 96f

    const val TITLE_ROW_HEIGHT = 20f
    const val TITLE_TEXT = 15f
    const val TITLE_CHAR_WIDTH = 8f
    const val TITLE_MIN_WIDTH = 80f

    const val TEXT_ROW_HEIGHT = 16f
    const val TEXT_ROW_TEXT = 12f
    const val TEXT_ROW_MIN_WIDTH = 80f
    const val TEXT_CHAR_WIDTH = 6.5f

    // Metin satırları bundan geniş çizilmez (geniş ekranda kenarlara dağılmasın).
    const val ROW_MAX_WIDTH = 180f
}
