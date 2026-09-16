package dev.yunuskorkmaz.evtile.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Düzen editöründe seçilebilen vurgu renkleri; serbest renk seçici yok.
// Hepsi beyaz düğme etiketiyle okunacak kadar koyu.
val AccentPresets = listOf("#854F0B", "#1565C0", "#2E7D32", "#AD1457", "#6A1B9A", "#00838F")

// Marka rengi tile'ın varsayılan vurgusuyla aynı aileden (sıcak kehribar).
// Şema eksiksiz verilir: yalnızca primary verilip gerisi Material'ın mor
// varsayılanlarına bırakılırsa yüzeyler renkle uyumsuz kalıyor.
private val LightColors = lightColorScheme(
    primary = Color(0xFF8A5209),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDCBE),
    onPrimaryContainer = Color(0xFF2D1600),
    secondary = Color(0xFF755846),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDCC2),
    onSecondaryContainer = Color(0xFF2B1709),
    tertiary = Color(0xFF41643C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC2EBB8),
    onTertiaryContainer = Color(0xFF002106),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFFF8F4),
    onBackground = Color(0xFF201A16),
    surface = Color(0xFFFFF8F4),
    onSurface = Color(0xFF201A16),
    surfaceVariant = Color(0xFFF2DFD1),
    onSurfaceVariant = Color(0xFF51443B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFDF1E8),
    surfaceContainer = Color(0xFFF7EBE2),
    surfaceContainerHigh = Color(0xFFF1E5DC),
    surfaceContainerHighest = Color(0xFFEBE0D7),
    outline = Color(0xFF837469),
    outlineVariant = Color(0xFFD5C3B5),
    inverseSurface = Color(0xFF362F2A),
    inverseOnSurface = Color(0xFFFBEEE7),
    inversePrimary = Color(0xFFFFB868),
    scrim = Color(0xFF000000),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB868),
    onPrimary = Color(0xFF4A2800),
    primaryContainer = Color(0xFF693C00),
    onPrimaryContainer = Color(0xFFFFDCBE),
    secondary = Color(0xFFE5BFA5),
    onSecondary = Color(0xFF422B1B),
    secondaryContainer = Color(0xFF5B4130),
    onSecondaryContainer = Color(0xFFFFDCC2),
    tertiary = Color(0xFFA7CF9D),
    onTertiary = Color(0xFF123812),
    tertiaryContainer = Color(0xFF2A4F27),
    onTertiaryContainer = Color(0xFFC2EBB8),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF18120E),
    onBackground = Color(0xFFEDE0D8),
    surface = Color(0xFF18120E),
    onSurface = Color(0xFFEDE0D8),
    surfaceVariant = Color(0xFF51443B),
    onSurfaceVariant = Color(0xFFD5C3B5),
    surfaceContainerLowest = Color(0xFF120D09),
    surfaceContainerLow = Color(0xFF201A16),
    surfaceContainer = Color(0xFF251E1A),
    surfaceContainerHigh = Color(0xFF302924),
    surfaceContainerHighest = Color(0xFF3B332F),
    outline = Color(0xFF9D8E82),
    outlineVariant = Color(0xFF51443B),
    inverseSurface = Color(0xFFEDE0D8),
    inverseOnSurface = Color(0xFF362F2A),
    inversePrimary = Color(0xFF8A5209),
    scrim = Color(0xFF000000),
)

// Başlıklar biraz daha sıkı ve kalın; etiketler daha okunur harf aralığıyla.
private val EvTypography = Typography().let { base ->
    base.copy(
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelSmall = TextStyle(
            fontSize = 11.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
        ),
    )
}

@Composable
fun EvTileTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = EvTypography,
        content = content,
    )
}
