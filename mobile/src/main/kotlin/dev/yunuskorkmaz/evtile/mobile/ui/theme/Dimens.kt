package dev.yunuskorkmaz.evtile.mobile.ui.theme

import androidx.compose.ui.unit.dp

object Dimens {
    val screenPadding = 16.dp
    val fieldSpacing = 12.dp
    val sectionSpacing = 24.dp
    val inlineSpacing = 8.dp
    val progressIndicatorSize = 16.dp
    val progressIndicatorStroke = 2.dp

    val previewSize = 168.dp

    // Önizlemenin temsil ettiği saat ekranı (Galaxy Watch7 44mm ≈ 226dp).
    const val PREVIEW_WATCH_DIAMETER_DP = 226f

    val swatchSize = 40.dp
    val swatchSelectedBorder = 3.dp
    val listRowMinHeight = 56.dp
    val dragHandleSize = 24.dp
    val stepperValueWidth = 32.dp
    val iconChoiceSize = 20.dp

    // Önizlemenin etrafındaki saat gövdesi payı.
    val watchBezel = 6.dp

    // Tuval tam boyda önizleme kadar; kaydırınca bu yüksekliğe çekilir.
    // = önizleme + çerçeve payı + dikey kenar boşluğu; azı daireyi kırpar.
    val canvasHeight = 204.dp
    val canvasCollapsedHeight = 86.dp
    val previewCollapsedSize = 64.dp

    // Satır düzenleyicideki önizleme.
    val rowEditorPreviewSize = 150.dp

    // Bu kadar kaydırınca tuval tamamen küçülmüş olur.
    val canvasCollapseDistance = 140.dp

    val cardBorder = 1.dp
    val cardSelectedBorder = 2.dp
    val emptyStateIcon = 32.dp
    val primaryButtonHeight = 52.dp
}
