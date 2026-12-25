package app.nuvio.android.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class NuvioThemeMode {
    DARK,
    AMOLED,
    LIGHT,
    CATPPUCCIN,
    MATERIAL_YOU,
}

@Immutable
data class NuvioColors(
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentForeground: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val borderSubtle: Color,
    val navBar: Color,
    val isDark: Boolean,
)

private val DarkPalette = NuvioColors(
    background = Color(0xFF101216),
    surface = Color(0xFF181C23),
    surfaceAlt = Color(0xFF242933),
    textPrimary = Color(0xFFE6E8EE),
    textSecondary = Color(0xFFB4BAC6),
    textMuted = Color(0xFF7E8694),
    accent = Color(0xFFF5BF66),
    accentForeground = Color(0xFF3B2600),
    accentContainer = Color(0xFF4B3410),
    onAccentContainer = Color(0xFFFFDDB3),
    borderSubtle = Color(0x14FFFFFF),
    navBar = Color(0xFF16191F),
    isDark = true,
)

private val AmoledPalette = DarkPalette.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF0F1012),
    surfaceAlt = Color(0xFF1B1D21),
    accent = Color(0xFFFF8A9B),
    accentForeground = Color(0xFF4A0014),
    accentContainer = Color(0xFF5C1226),
    onAccentContainer = Color(0xFFFFD9DE),
    navBar = Color(0xFF0B0C0E),
)

private val LightPalette = NuvioColors(
    background = Color(0xFFFAF8F5),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFEFECE6),
    textPrimary = Color(0xFF1B1B18),
    textSecondary = Color(0xFF4A4842),
    textMuted = Color(0xFF6F6C64),
    accent = Color(0xFF825500),
    accentForeground = Color(0xFFFFFFFF),
    accentContainer = Color(0xFFFFDDB3),
    onAccentContainer = Color(0xFF291800),
    borderSubtle = Color(0x1A1B1B18),
    navBar = Color(0xFFF4F1EC),
    isDark = false,
)

private val CatppuccinPalette = NuvioColors(
    background = Color(0xFF1E1E2E),
    surface = Color(0xFF252639),
    surfaceAlt = Color(0xFF313244),
    textPrimary = Color(0xFFCDD6F4),
    textSecondary = Color(0xFFA6ADC8),
    textMuted = Color(0xFF7F849C),
    accent = Color(0xFF89B4FA),
    accentForeground = Color(0xFF11111B),
    accentContainer = Color(0xFF313B5C),
    onAccentContainer = Color(0xFFD8E5FF),
    borderSubtle = Color(0x1ACDD6F4),
    navBar = Color(0xFF181825),
    isDark = true,
)

private val MaterialYouPalette = NuvioColors(
    background = Color(0xFF0F1415),
    surface = Color(0xFF171E20),
    surfaceAlt = Color(0xFF222B2E),
    textPrimary = Color(0xFFE1E8EA),
    textSecondary = Color(0xFFA9B8BC),
    textMuted = Color(0xFF75868B),
    accent = Color(0xFF84D2D9),
    accentForeground = Color(0xFF00363B),
    accentContainer = Color(0xFF124B51),
    onAccentContainer = Color(0xFFBEF0F4),
    borderSubtle = Color(0x1ACEE5E8),
    navBar = Color(0xFF141A1C),
    isDark = true,
)

val NuvioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val NuvioTypography = Typography(
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 14.sp),
)

val LocalNuvioColors = staticCompositionLocalOf { DarkPalette }

@Composable
fun NuvioTheme(
    mode: NuvioThemeMode = NuvioThemeMode.DARK,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val palette = when (mode) {
        NuvioThemeMode.DARK -> DarkPalette
        NuvioThemeMode.AMOLED -> AmoledPalette
        NuvioThemeMode.LIGHT -> LightPalette
        NuvioThemeMode.CATPPUCCIN -> CatppuccinPalette
        NuvioThemeMode.MATERIAL_YOU -> MaterialYouPalette
    }

    val colorScheme: ColorScheme = if (
        (mode == NuvioThemeMode.MATERIAL_YOU || useDynamicColor) &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        if (palette.isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.accentForeground,
            primaryContainer = palette.accentContainer,
            onPrimaryContainer = palette.onAccentContainer,
            secondaryContainer = palette.surfaceAlt,
            onSecondaryContainer = palette.textPrimary,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.navBar,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surfaceAlt,
            onSurfaceVariant = palette.textSecondary,
            outlineVariant = palette.borderSubtle,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.accentForeground,
            primaryContainer = palette.accentContainer,
            onPrimaryContainer = palette.onAccentContainer,
            secondaryContainer = palette.surfaceAlt,
            onSecondaryContainer = palette.textPrimary,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceContainerLowest = palette.surface,
            surfaceContainerLow = palette.navBar,
            surfaceContainer = palette.surfaceAlt,
            surfaceContainerHigh = palette.surfaceAlt,
            onSurfaceVariant = palette.textSecondary,
            outlineVariant = palette.borderSubtle,
        )
    }

    val resolvedNuvio = if (
        (mode == NuvioThemeMode.MATERIAL_YOU || useDynamicColor) &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        palette.copy(
            background = colorScheme.background,
            surface = colorScheme.surfaceContainer,
            surfaceAlt = colorScheme.surfaceContainerHigh,
            textPrimary = colorScheme.onSurface,
            textSecondary = colorScheme.onSurfaceVariant,
            accent = colorScheme.primary,
            accentForeground = colorScheme.onPrimary,
            accentContainer = colorScheme.primaryContainer,
            onAccentContainer = colorScheme.onPrimaryContainer,
            navBar = colorScheme.surfaceContainerLow,
        )
    } else {
        palette
    }

    CompositionLocalProvider(LocalNuvioColors provides resolvedNuvio) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NuvioTypography,
            shapes = NuvioShapes,
            content = content,
        )
    }
}
