package dev.yunuskorkmaz.evtile.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Varsayılan tile vurgu rengiyle aynı (TileConfig.accentColor).
private val Accent = Color(0xFF854F0B)

// Düzen editöründe seçilebilen vurgu renkleri; serbest renk seçici yok.
// Hepsi beyaz düğme etiketiyle okunacak kadar koyu.
val AccentPresets = listOf("#854F0B", "#1565C0", "#2E7D32", "#AD1457", "#6A1B9A", "#00838F")

private val LightColors = lightColorScheme(primary = Accent)
private val DarkColors = darkColorScheme(primary = Accent)

@Composable
fun EvTileTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
