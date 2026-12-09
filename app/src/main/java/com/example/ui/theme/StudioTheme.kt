package com.example.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.model.WoodFinish
import kotlin.math.abs

object StudioColors {
    val ObsidianBase = Color(0xFF090A0D)
    val ElevatedPanel = Color(0xFF111318)
    val InteractiveSurface = Color(0xFF181B22)
    val InteractiveSurfaceHi = Color(0xFF222630)
    val GlassPill = Color(0xEB101319)

    val HairlineBorder = Color(0x14FFFFFF) // 8% white
    val StrongBorder = Color(0x26FFFFFF)   // 15% white
    val InnerHighlight = Color(0x1FFFFFFF) // 12% white

    val ElectricEmerald = Color(0xFF10E896)
    val EmeraldDeep = Color(0xFF098E5C)
    val EmeraldSoft = Color(0x2210E896)
    val WarmAmber = Color(0xFFF5A623)
    val CoralRed = Color(0xFFFF5A5F)

    val TextPrimary = Color(0xFFF4F6FA)
    val TextSecondary = Color(0xFF949BA9)
    val TextMuted = Color(0xFF5D6472)

    val GridLine = Color(0x11FFFFFF)
    val CenterLineIdle = Color(0x2EFFFFFF)
}

data class WoodPalette(
    val light: Color,
    val mid: Color,
    val dark: Color,
    val grain: Color,
    val binding: Color,
    val fretboard: Color,
    val fretboardEdge: Color,
    val nut: Color,
    val trussCover: Color
)

fun woodPaletteFor(finish: WoodFinish): WoodPalette = when (finish) {
    WoodFinish.HONEY_MAPLE -> WoodPalette(
        light = Color(0xFFE7BC7C),
        mid = Color(0xFFD6A05C),
        dark = Color(0xFFB37A3D),
        grain = Color(0x308B5523),
        binding = Color(0xFFF5E6C8),
        fretboard = Color(0xFF3E2D24),
        fretboardEdge = Color(0xFF281C16),
        nut = Color(0xFFF0EAD8),
        trussCover = Color(0xFF171312)
    )

    WoodFinish.VINTAGE_MAHOGANY -> WoodPalette(
        light = Color(0xFF8C4620),
        mid = Color(0xFF6B3114),
        dark = Color(0xFF471E0B),
        grain = Color(0x38280E04),
        binding = Color(0xFFF0E4CE),
        fretboard = Color(0xFF3A241A),
        fretboardEdge = Color(0xFF24150E),
        nut = Color(0xFFEFE6D4),
        trussCover = Color(0xFF1A0F0A)
    )

    WoodFinish.OBSIDIAN_EBONY -> WoodPalette(
        light = Color(0xFF30343D),
        mid = Color(0xFF1E2128),
        dark = Color(0xFF121419),
        grain = Color(0x2E07080A),
        binding = Color(0xFFB9C2D0),
        fretboard = Color(0xFF181A20),
        fretboardEdge = Color(0xFF0E1014),
        nut = Color(0xFFD9DEE8),
        trussCover = Color(0xFF0C0D11)
    )
}

/**
 * Smoothly shifts color across the studio pitch spectrum:
 * Idle -> crisp silver-white
 * <= 3¢ or locked -> Electric Emerald (#10E896)
 * 3¢..18¢ -> Emerald -> Warm Amber (#F5A623)
 * > 18¢ -> Warm Amber -> Coral Red (#FF5A5F)
 */
fun pitchColorForCents(
    cents: Float,
    hasSignal: Boolean,
    isLocked: Boolean
): Color {
    if (!hasSignal) return Color(0xFFE5EAF2)
    if (isLocked) return StudioColors.ElectricEmerald
    val absCents = abs(cents)
    return when {
        absCents <= 3.0f -> StudioColors.ElectricEmerald
        absCents <= 10.0f -> {
            val t = ((absCents - 3.0f) / 7.0f).coerceIn(0f, 1f)
            lerp(StudioColors.ElectricEmerald, StudioColors.WarmAmber, t)
        }
        absCents <= 18.0f -> StudioColors.WarmAmber
        else -> {
            val t = ((absCents - 18.0f) / 14.0f).coerceIn(0f, 1f)
            lerp(StudioColors.WarmAmber, StudioColors.CoralRed, t)
        }
    }
}

object StudioTypography {
    val DisplayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        letterSpacing = (-0.5).sp,
        color = StudioColors.TextPrimary
    )
    val SectionTitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        letterSpacing = (-0.3).sp,
        color = StudioColors.TextPrimary
    )
    val CardTitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        letterSpacing = (-0.1).sp,
        color = StudioColors.TextPrimary
    )
    val Body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        color = StudioColors.TextSecondary
    )
    val LabelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp,
        color = StudioColors.TextSecondary
    )
    val MonoReadout = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        fontFeatureSettings = "tnum",
        color = StudioColors.TextPrimary
    )
    val MonoBadge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        fontFeatureSettings = "tnum",
        color = StudioColors.TextPrimary
    )
    val MonoLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        fontFeatureSettings = "tnum",
        color = StudioColors.TextPrimary
    )
}

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioColors.ElectricEmerald,
    onPrimary = StudioColors.ObsidianBase,
    secondary = StudioColors.WarmAmber,
    onSecondary = StudioColors.ObsidianBase,
    tertiary = StudioColors.CoralRed,
    background = StudioColors.ObsidianBase,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.ElevatedPanel,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.InteractiveSurface,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.HairlineBorder
)

@Composable
fun AureaTuneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = Typography(
            headlineLarge = StudioTypography.DisplayLarge,
            titleLarge = StudioTypography.SectionTitle,
            titleMedium = StudioTypography.CardTitle,
            bodyMedium = StudioTypography.Body,
            labelSmall = StudioTypography.LabelSmall
        )
    ) {
        CompositionLocalProvider(LocalContentColor provides StudioColors.TextPrimary) {
            content()
        }
    }
}
