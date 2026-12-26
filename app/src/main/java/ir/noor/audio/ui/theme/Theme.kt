package ir.noor.audio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import ir.noor.audio.R

/** NOOR palette: deep emerald night, restrained gold and warm cream. */
@Immutable
data class NoorColors(
    val isDark: Boolean,
    val night: Color,
    val deep: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val emerald: Color,
    val emeraldBright: Color,
    val gold: Color,
    val goldSoft: Color,
    val goldDeep: Color,
    val onGold: Color,
    val text: Color,
    val textMuted: Color,
    val outline: Color,
    val danger: Color
)

private val DarkColors = NoorColors(
    isDark = true,
    night = Color(0xFF06110C),
    deep = Color(0xFF0A1B13),
    surface = Color(0xFF10241A),
    surfaceHigh = Color(0xFF183325),
    emerald = Color(0xFF1F6B50),
    emeraldBright = Color(0xFF4DBE93),
    gold = Color(0xFFD9B56F),
    goldSoft = Color(0xFFF0DAA6),
    goldDeep = Color(0xFFA9823F),
    onGold = Color(0xFF1B1405),
    text = Color(0xFFF6EFDD),
    textMuted = Color(0xFFB4B8A8),
    outline = Color(0x33D9B56F),
    danger = Color(0xFFF0998A)
)

private val LightColors = NoorColors(
    isDark = false,
    night = Color(0xFFF7F1E3),
    deep = Color(0xFFF0E8D4),
    surface = Color(0xFFFFFBF2),
    surfaceHigh = Color(0xFFEDE3CA),
    emerald = Color(0xFF14533E),
    emeraldBright = Color(0xFF1C7458),
    gold = Color(0xFF8D6A27),
    goldSoft = Color(0xFF6E511B),
    goldDeep = Color(0xFFB8944F),
    onGold = Color(0xFFFFFBF2),
    text = Color(0xFF13261C),
    textMuted = Color(0xFF55645A),
    outline = Color(0x408D6A27),
    danger = Color(0xFFA63A2C)
)

private val LocalNoorColors = staticCompositionLocalOf { DarkColors }

object Noor {
    val colors: NoorColors
        @Composable @ReadOnlyComposable get() = LocalNoorColors.current
}

val Vazir = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

/** Classical Naskh for titles and reading. */
val Amiri = FontFamily(
    Font(R.font.amiri_regular, FontWeight.Normal),
    Font(R.font.amiri_bold, FontWeight.Bold)
)

// Letter spacing must stay zero: it breaks the joining of Persian letters.
private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, family: FontFamily = Vazir) =
    TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = 0.sp,
        textDirection = TextDirection.ContentOrRtl
    )

private val NoorTypography = Typography(
    displayLarge = style(52, 72, FontWeight.Bold, Amiri),
    displayMedium = style(42, 60, FontWeight.Bold, Amiri),
    displaySmall = style(34, 50, FontWeight.Bold, Amiri),
    headlineLarge = style(30, 46, FontWeight.Bold, Amiri),
    headlineMedium = style(26, 40, FontWeight.Bold, Amiri),
    headlineSmall = style(22, 36, FontWeight.Bold, Amiri),
    titleLarge = style(19, 30, FontWeight.Bold),
    titleMedium = style(16, 26, FontWeight.SemiBold),
    titleSmall = style(14, 22, FontWeight.SemiBold),
    bodyLarge = style(16, 28),
    bodyMedium = style(14, 24),
    bodySmall = style(12, 20),
    labelLarge = style(14, 22, FontWeight.Medium),
    labelMedium = style(12, 18, FontWeight.Medium),
    labelSmall = style(11, 16, FontWeight.Medium)
)

@Composable
fun NoorTheme(dark: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.gold, onPrimary = c.onGold,
            primaryContainer = c.surfaceHigh, onPrimaryContainer = c.goldSoft,
            secondary = c.emeraldBright, onSecondary = c.night,
            secondaryContainer = c.surfaceHigh, onSecondaryContainer = c.text,
            tertiary = c.goldSoft,
            background = c.night, onBackground = c.text,
            surface = c.surface, onSurface = c.text,
            surfaceVariant = c.surfaceHigh, onSurfaceVariant = c.textMuted,
            surfaceContainerLowest = c.night, surfaceContainerLow = c.deep,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceHigh,
            surfaceContainerHighest = c.surfaceHigh,
            outline = c.goldDeep, outlineVariant = c.outline, error = c.danger
        )
    } else {
        lightColorScheme(
            primary = c.gold, onPrimary = c.onGold,
            primaryContainer = c.surfaceHigh, onPrimaryContainer = c.goldSoft,
            secondary = c.emerald, onSecondary = c.surface,
            secondaryContainer = c.surfaceHigh, onSecondaryContainer = c.text,
            tertiary = c.emeraldBright,
            background = c.night, onBackground = c.text,
            surface = c.surface, onSurface = c.text,
            surfaceVariant = c.surfaceHigh, onSurfaceVariant = c.textMuted,
            surfaceContainerLowest = c.surface, surfaceContainerLow = c.surface,
            surfaceContainer = c.deep, surfaceContainerHigh = c.surfaceHigh,
            surfaceContainerHighest = c.surfaceHigh,
            outline = c.goldDeep, outlineVariant = c.outline, error = c.danger
        )
    }
    CompositionLocalProvider(
        LocalNoorColors provides c,
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        MaterialTheme(colorScheme = scheme, typography = NoorTypography, content = content)
    }
}
