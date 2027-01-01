package dev.rttf.hausmeister.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// The app's colours and sizes, and the only place they are written. The values are DESIGN.md's.

/** The colour tokens of one mode. */
internal data class Palette(
    val background: Color,
    val surface: Color,
    val raised: Color,
    val control: Color,
    val border: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val accentText: Color,
    val error: Color,
    val ok: Color,
    val info: Color,
    val accentInk: Color,
    val codeBackground: Color,
)

// The colour is the name of its own value: this is where the tokens are written.
@Suppress("MagicNumber")
private val lightPalette =
    Palette(
        background = Color(0xFFFAF6EF),
        surface = Color(0xFFF1E9DD),
        raised = Color(0xFFFFFDF8),
        control = Color(0xFFE2D8C8),
        border = Color(0xFFE4DACB),
        text = Color(0xFF2B2118),
        textMuted = Color(0xFF6F6050),
        accent = Color(0xFFE08E3C),
        accentText = Color(0xFF241A0D),
        error = Color(0xFFB2402E),
        ok = Color(0xFF2F7A46),
        info = Color(0xFF2F5F8F),
        accentInk = Color(0xFF9A5A14),
        codeBackground = Color(0xFFF3ECDF),
    )

// The colour is the name of its own value: this is where the tokens are written.
@Suppress("MagicNumber")
private val darkPalette =
    Palette(
        background = Color(0xFF1C1916),
        surface = Color(0xFF241F1A),
        raised = Color(0xFF2D2721),
        control = Color(0xFF38312A),
        border = Color(0xFF3A332C),
        text = Color(0xFFF4EEE5),
        textMuted = Color(0xFFA2968A),
        accent = Color(0xFFF2A65A),
        accentText = Color(0xFF241A0D),
        error = Color(0xFFFF8A7A),
        ok = Color(0xFF8FD6A0),
        info = Color(0xFF8FC1FF),
        accentInk = Color(0xFFF2A65A),
        codeBackground = Color(0xFF1C1916),
    )

/** The tokens in force, for those Material has no slot for, such as `ok`. */
internal val LocalPalette = staticCompositionLocalOf { lightPalette }

/** Row and control heights, and the gaps between things. */
internal object Sizes {
    val rowHeight = 48.dp
    val controlHeight = 44.dp
    val gapSmall = 4.dp
    val gapMedium = 8.dp
    val gapLarge = 16.dp
    val gap = 12.dp
    val cardRadius = 16.dp
    val hairline = 1.dp
    val pillHeight = 26.dp
    val pillSide = 10.dp
    val dot = 8.dp
    val tick = 20.dp
    val ring = 1.6.dp
    val tagSide = 6.dp
    val progress = 4.dp
    val none = 0.dp
    val chevron = 20.dp
    val chevronStroke = 1.8.dp
    val keyColumn = 76.dp
    val rowPad = 7.dp
    val chipPad = 3.dp
    val chipGap = 6.dp
    val marker = 16.dp
    val listItemGap = 6.dp
}

/** Code within a line of words. */
internal val monoInline = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 20.sp)

/** A block of code. */
internal val monoBlock = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp)

/** A chip's and inline code's fill: `control` at 55 %. */
internal const val CONTROL_FILL = 0.55f

/** The name of a group or a field, shown in upper case. */
internal val fieldLabel =
    TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)

/** The key of a key and value row, and a chip's words. */
internal val monoSmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp)

/** The indent of a wrapped line of code: two characters of the monospace font. */
internal val codeIndent = 1.2.em

private val shapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(16.dp),
    )

// In sp, so the text follows the system's font size.
private val textSmall = 12.sp to 16.sp
private val textBody = 14.sp to 20.sp
private val textLarge = 16.sp to 24.sp
private val textTitle = 22.sp to 28.sp

private fun typography(): Typography {
    val base = Typography()

    fun TextStyle.at(size: Pair<TextUnit, TextUnit>): TextStyle = copy(fontSize = size.first, lineHeight = size.second)

    fun TextStyle.strong(size: Pair<TextUnit, TextUnit>): TextStyle = at(size).copy(fontWeight = FontWeight.Bold)

    return Typography(
        displayLarge = base.displayLarge.at(textTitle),
        displayMedium = base.displayMedium.at(textTitle),
        displaySmall = base.displaySmall.at(textTitle),
        headlineLarge = base.headlineLarge.at(textTitle),
        headlineMedium = base.headlineMedium.at(textTitle),
        headlineSmall = base.headlineSmall.at(textTitle),
        titleLarge = base.titleLarge.at(textTitle).copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.at(textLarge).copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.at(textBody),
        bodyLarge = base.bodyLarge.at(textLarge),
        bodyMedium = base.bodyMedium.at(textBody),
        bodySmall = base.bodySmall.at(textSmall),
        labelLarge = base.labelLarge.at(textBody),
        labelMedium = base.labelMedium.at(textSmall),
        labelSmall = base.labelSmall.at(textSmall),
        displayLargeEmphasized = base.displayLargeEmphasized.strong(textTitle),
        displayMediumEmphasized = base.displayMediumEmphasized.strong(textTitle),
        displaySmallEmphasized = base.displaySmallEmphasized.strong(textTitle),
        headlineLargeEmphasized = base.headlineLargeEmphasized.strong(textTitle),
        headlineMediumEmphasized = base.headlineMediumEmphasized.strong(textTitle),
        headlineSmallEmphasized = base.headlineSmallEmphasized.strong(textTitle),
        titleLargeEmphasized = base.titleLargeEmphasized.strong(textTitle),
        titleMediumEmphasized = base.titleMediumEmphasized.strong(textLarge),
        titleSmallEmphasized = base.titleSmallEmphasized.strong(textBody),
        bodyLargeEmphasized = base.bodyLargeEmphasized.strong(textLarge),
        bodyMediumEmphasized = base.bodyMediumEmphasized.strong(textBody),
        bodySmallEmphasized = base.bodySmallEmphasized.strong(textSmall),
        labelLargeEmphasized = base.labelLargeEmphasized.strong(textBody),
        labelMediumEmphasized = base.labelMediumEmphasized.strong(textSmall),
        labelSmallEmphasized = base.labelSmallEmphasized.strong(textSmall),
    )
}

// Every slot is set, so none of Material's own colours shows through.
private fun Palette.scheme(): ColorScheme =
    lightColorScheme(
        primary = accent,
        onPrimary = accentText,
        primaryContainer = accent,
        onPrimaryContainer = accentText,
        inversePrimary = accent,
        secondary = accent,
        onSecondary = accentText,
        secondaryContainer = control,
        onSecondaryContainer = text,
        tertiary = accent,
        onTertiary = accentText,
        tertiaryContainer = control,
        onTertiaryContainer = text,
        background = background,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = control,
        onSurfaceVariant = textMuted,
        surfaceTint = surface,
        inverseSurface = text,
        inverseOnSurface = background,
        error = error,
        onError = accentText,
        errorContainer = error,
        onErrorContainer = accentText,
        outline = border,
        outlineVariant = border,
        scrim = Color.Black,
        surfaceBright = raised,
        surfaceDim = background,
        surfaceContainer = surface,
        surfaceContainerHigh = raised,
        surfaceContainerHighest = control,
        surfaceContainerLow = surface,
        surfaceContainerLowest = background,
        primaryFixed = accent,
        primaryFixedDim = accent,
        onPrimaryFixed = accentText,
        onPrimaryFixedVariant = accentText,
        secondaryFixed = accent,
        secondaryFixedDim = accent,
        onSecondaryFixed = accentText,
        onSecondaryFixedVariant = accentText,
        tertiaryFixed = accent,
        tertiaryFixedDim = accent,
        onTertiaryFixed = accentText,
        onTertiaryFixedVariant = accentText,
    )

/** Light or dark as the system is; never the wallpaper's colours. */
@Composable
internal fun HausmeisterTheme(content: @Composable () -> Unit) {
    val palette = if (isSystemInDarkTheme()) darkPalette else lightPalette
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialExpressiveTheme(
            colorScheme = palette.scheme(),
            shapes = shapes,
            typography = typography(),
            content = content,
        )
    }
}
