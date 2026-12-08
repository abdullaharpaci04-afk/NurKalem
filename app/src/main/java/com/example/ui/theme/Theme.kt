package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppThemeMode(val labelTr: String) {
    SYSTEM("Sistem"),
    LIGHT("Kağıt (Açık)"),
    DARK("Gece (Koyu)"),
    SEPIA("Sepya Okuma")
}

private val LightColorScheme = lightColorScheme(
    primary = ManuscriptEmerald,
    onPrimary = Color.White,
    primaryContainer = ManuscriptEmeraldContainer,
    onPrimaryContainer = OnManuscriptEmeraldContainer,
    secondary = AntiqueBrass,
    onSecondary = Color.White,
    secondaryContainer = AntiqueBrassContainer,
    onSecondaryContainer = OnAntiqueBrassContainer,
    tertiary = RisaleCrimson,
    onTertiary = Color.White,
    tertiaryContainer = RisaleCrimsonContainer,
    onTertiaryContainer = OnRisaleCrimsonContainer,
    background = PaperCreamBg,
    onBackground = InkPrimary,
    surface = PaperSurface,
    onSurface = InkPrimary,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = PaperOutline,
    outlineVariant = PaperOutlineVariant
)

private val SepiaColorScheme = lightColorScheme(
    primary = SepiaAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7D3B5),
    onPrimaryContainer = Color(0xFF3A1E08),
    secondary = ManuscriptEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8E4DC),
    onSecondaryContainer = Color(0xFF0E342D),
    tertiary = RisaleCrimson,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEED3CE),
    onTertiaryContainer = Color(0xFF421015),
    background = SepiaBg,
    onBackground = SepiaInk,
    surface = SepiaSurface,
    onSurface = SepiaInk,
    surfaceVariant = Color(0xFFE9DEC5),
    onSurfaceVariant = Color(0xFF604C38),
    outline = Color(0xFFC5B394),
    outlineVariant = Color(0xFFDDD0B7)
)

private val DarkColorScheme = darkColorScheme(
    primary = LuminousTeal,
    onPrimary = OnLuminousTeal,
    primaryContainer = LuminousTealContainer,
    onPrimaryContainer = OnLuminousTealContainer,
    secondary = LanternGold,
    onSecondary = OnLanternGold,
    secondaryContainer = LanternGoldContainer,
    onSecondaryContainer = OnLanternGoldContainer,
    tertiary = SoftRuby,
    onTertiary = OnSoftRuby,
    tertiaryContainer = SoftRubyContainer,
    onTertiaryContainer = OnSoftRubyContainer,
    background = ObsidianBg,
    onBackground = MoonInk,
    surface = ObsidianSurface,
    onSurface = MoonInk,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = MoonInkSecondary,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant
)

val NurKalemShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun NurKalemTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val colorScheme = when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemDark) DarkColorScheme else LightColorScheme
        AppThemeMode.LIGHT -> LightColorScheme
        AppThemeMode.DARK -> DarkColorScheme
        AppThemeMode.SEPIA -> SepiaColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NurKalemTypography,
        shapes = NurKalemShapes,
        content = content
    )
}
