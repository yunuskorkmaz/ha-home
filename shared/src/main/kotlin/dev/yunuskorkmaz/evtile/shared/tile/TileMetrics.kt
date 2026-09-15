package dev.yunuskorkmaz.evtile.shared.tile

// Yazı ölçeği uygulanmış ölçüler. Yerleşim hesabı, saatteki çizim ve telefon
// önizlemesi yazı ve yazıya bağlı yükseklikleri buradan alır; düğme boyutu,
// köşe ve boşluklar ölçekten etkilenmez.
data class TileMetrics(val scale: Float = 1f) {
    val valueRowHeight get() = TileDimens.VALUE_ROW_HEIGHT * scale
    val valueText get() = TileDimens.VALUE_TEXT * scale
    val valueLabelText get() = TileDimens.VALUE_LABEL_TEXT * scale
    val valueCharWidth get() = TileDimens.VALUE_CHAR_WIDTH * scale
    val labelCharWidth get() = TileDimens.LABEL_CHAR_WIDTH * scale
    val valueRowMinWidth get() = TileDimens.VALUE_ROW_MIN_WIDTH * scale

    val bigValueRowHeight get() = TileDimens.BIG_VALUE_ROW_HEIGHT * scale
    val bigValueText get() = TileDimens.BIG_VALUE_TEXT * scale
    val bigValueLabelText get() = TileDimens.BIG_VALUE_LABEL_TEXT * scale
    val bigValueCharWidth get() = TileDimens.BIG_VALUE_CHAR_WIDTH * scale
    val bigValueMinWidth get() = TileDimens.BIG_VALUE_MIN_WIDTH * scale

    val titleRowHeight get() = TileDimens.TITLE_ROW_HEIGHT * scale
    val titleText get() = TileDimens.TITLE_TEXT * scale
    val titleCharWidth get() = TileDimens.TITLE_CHAR_WIDTH * scale
    val titleMinWidth get() = TileDimens.TITLE_MIN_WIDTH * scale

    val textRowHeight get() = TileDimens.TEXT_ROW_HEIGHT * scale
    val textRowText get() = TileDimens.TEXT_ROW_TEXT * scale
    val textCharWidth get() = TileDimens.TEXT_CHAR_WIDTH * scale
    val textRowMinWidth get() = TileDimens.TEXT_ROW_MIN_WIDTH * scale

    val buttonLabelText get() = TileDimens.BUTTON_LABEL_TEXT * scale
    val buttonIconSize get() = TileDimens.BUTTON_ICON_SIZE * scale
}
