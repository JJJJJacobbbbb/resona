package com.resona.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.resona.data.model.ThemePreference
import com.resona.dsp.model.SoundSourceType
import com.resona.dsp.model.VoiceState

/**
 * Tinted Pressing design tokens (DESIGN.md):
 * Warm uncoated cream paper (#F1E8D8) & espresso ink (#2B1C12) in Light (primary),
 * espresso dark canvas (#1C140E) & cream ink (#F4EBDB) in Dark (secondary).
 * Color enters ONLY through translucent vinyl pressings, sleeves, and data grooves.
 */
@Immutable
data class TintedPressingTokens(
    val isDark: Boolean,
    val canvas: Color,
    val paper: Color,
    val sleeve: Color,
    val ink: Color,
    val secondary: Color,
    val tertiary: Color,
    val hairline: Color,
    val nickel: Color,
    val persimmon: VinylPressingTint,
    val bottle: VinylPressingTint,
    val plum: VinylPressingTint,
    val citron: VinylPressingTint,
    val cobalt: VinylPressingTint
) {
    val allPressings: List<VinylPressingTint>
        get() = listOf(persimmon, bottle, plum, citron, cobalt)
}

@Immutable
data class VinylPressingTint(
    val name: String,
    val displayName: String,
    val codePrefix: String,
    val tint: Color,
    val deep: Color,
    val motifVariant: Int
)

val LightTintedTokens = TintedPressingTokens(
    isDark = false,
    canvas = Color(0xFFF1E8D8),
    paper = Color(0xFFFBF5E9),
    sleeve = Color(0xFFF7EEDC),
    ink = Color(0xFF2B1C12),
    secondary = Color(0xFF7D6A57),
    tertiary = Color(0xFFAD9C87),
    hairline = Color(0xFFD9CCB6),
    nickel = Color(0xFFBDB6AA),
    persimmon = VinylPressingTint("PERSIMMON", "柿红半透", "PER", Color(0xFFF25A1C), Color(0xFFB8320A), 0),
    bottle = VinylPressingTint("BOTTLE", "瓶绿半透", "BTL", Color(0xFF0F8577), Color(0xFF075A52), 1),
    plum = VinylPressingTint("PLUM", "梅紫半透", "PLM", Color(0xFF8E2F6B), Color(0xFF5C1643), 2),
    citron = VinylPressingTint("CITRON", "柠黄半透", "CIT", Color(0xFFE3B505), Color(0xFFA97E00), 3),
    cobalt = VinylPressingTint("COBALT", "钴蓝半透", "COB", Color(0xFF2D55C9), Color(0xFF173392), 4)
)

val DarkTintedTokens = TintedPressingTokens(
    isDark = true,
    canvas = Color(0xFF1C140E),
    paper = Color(0xFF2A1F16),
    sleeve = Color(0xFF33271C),
    ink = Color(0xFFF4EBDB),
    secondary = Color(0xFFB5A28C),
    tertiary = Color(0xFF7F6E5C),
    hairline = Color(0xFF43352A),
    nickel = Color(0xFF8E867A),
    persimmon = VinylPressingTint("PERSIMMON", "柿红半透", "PER", Color(0xFFFF7A3D), Color(0xFFF25A1C), 0),
    bottle = VinylPressingTint("BOTTLE", "瓶绿半透", "BTL", Color(0xFF2FB3A2), Color(0xFF0F8577), 1),
    plum = VinylPressingTint("PLUM", "梅紫半透", "PLM", Color(0xFFC458A0), Color(0xFF8E2F6B), 2),
    citron = VinylPressingTint("CITRON", "柠黄半透", "CIT", Color(0xFFF2CB3A), Color(0xFFE3B505), 3),
    cobalt = VinylPressingTint("COBALT", "钴蓝半透", "COB", Color(0xFF6F8FF0), Color(0xFF2D55C9), 4)
)

val LocalTintedPressing = staticCompositionLocalOf { LightTintedTokens }

fun TintedPressingTokens.pressingFor(type: SoundSourceType?): VinylPressingTint = when (type) {
    SoundSourceType.FIREPLACE, SoundSourceType.CUSTOM_SYNTH -> persimmon
    SoundSourceType.RAIN, SoundSourceType.WIND, SoundSourceType.STREAM -> bottle
    SoundSourceType.THUNDER, SoundSourceType.BINAURAL_BEAT, SoundSourceType.PINK_NOISE -> plum
    SoundSourceType.SINGING_BOWL, SoundSourceType.VINYL, SoundSourceType.WHITE_NOISE -> citron
    SoundSourceType.OCEAN, SoundSourceType.AMBIENT_PAD, SoundSourceType.BROWN_NOISE -> cobalt
    null -> persimmon
}

fun TintedPressingTokens.pressingForAccent(accentHex: Long): VinylPressingTint = when (accentHex) {
    0xFFF25A1C, 0xFFFF8A65 -> persimmon
    0xFF0F8577, 0xFF81C784 -> bottle
    0xFF8E2F6B -> plum
    0xFFE3B505 -> citron
    0xFF2D55C9, 0xFF4FC3F7 -> cobalt
    else -> persimmon
}

fun TintedPressingTokens.pressingForVoice(voice: VoiceState): VinylPressingTint {
    val customHex = voice.customAccentHex
    return if (voice.type == SoundSourceType.CUSTOM_SYNTH && customHex != null) {
        pressingForAccent(customHex)
    } else {
        pressingFor(voice.type)
    }
}

fun TintedPressingTokens.pressingForIndex(index: Int): VinylPressingTint {
    val list = allPressings
    return list[((index % list.size) + list.size) % list.size]
}

private val TintedLightScheme = lightColorScheme(
    primary = LightTintedTokens.ink,
    onPrimary = LightTintedTokens.paper,
    primaryContainer = LightTintedTokens.paper,
    onPrimaryContainer = LightTintedTokens.ink,
    secondary = LightTintedTokens.secondary,
    onSecondary = LightTintedTokens.paper,
    secondaryContainer = LightTintedTokens.sleeve,
    onSecondaryContainer = LightTintedTokens.ink,
    tertiary = LightTintedTokens.persimmon.tint,
    onTertiary = LightTintedTokens.paper,
    background = LightTintedTokens.canvas,
    onBackground = LightTintedTokens.ink,
    surface = LightTintedTokens.paper,
    onSurface = LightTintedTokens.ink,
    surfaceVariant = LightTintedTokens.sleeve,
    onSurfaceVariant = LightTintedTokens.secondary,
    outline = LightTintedTokens.hairline,
    error = Color(0xFFB8320A)
)

private val TintedDarkScheme = darkColorScheme(
    primary = DarkTintedTokens.ink,
    onPrimary = DarkTintedTokens.canvas,
    primaryContainer = DarkTintedTokens.paper,
    onPrimaryContainer = DarkTintedTokens.ink,
    secondary = DarkTintedTokens.secondary,
    onSecondary = DarkTintedTokens.canvas,
    secondaryContainer = DarkTintedTokens.sleeve,
    onSecondaryContainer = DarkTintedTokens.ink,
    tertiary = DarkTintedTokens.persimmon.tint,
    onTertiary = DarkTintedTokens.canvas,
    background = DarkTintedTokens.canvas,
    onBackground = DarkTintedTokens.ink,
    surface = DarkTintedTokens.paper,
    onSurface = DarkTintedTokens.ink,
    surfaceVariant = DarkTintedTokens.sleeve,
    onSurfaceVariant = DarkTintedTokens.secondary,
    outline = DarkTintedTokens.hairline,
    error = Color(0xFFFF7A3D)
)

/**
 * Tinted Pressing typography:
 * - Serif (Regular weight — never bold!) names records, titles, and big figures
 * - Sans names actions, track bodies, and metadata
 * - Mono carries all-caps catalogue numbers, counts, and timecodes
 */
private val TintedTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 48.sp,
        lineHeight = 50.sp,
        letterSpacing = (-1.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 38.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.8).sp
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.7).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontStyle = FontStyle.Italic,
        fontSize = 20.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 19.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.2).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 1.4.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun ResonaTheme(
    preference: ThemePreference = ThemePreference.LIGHT,
    content: @Composable () -> Unit
) {
    val useDark = when (preference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val tokens = if (useDark) DarkTintedTokens else LightTintedTokens

    CompositionLocalProvider(LocalTintedPressing provides tokens) {
        MaterialTheme(
            colorScheme = if (useDark) TintedDarkScheme else TintedLightScheme,
            typography = TintedTypography,
            content = content
        )
    }
}
