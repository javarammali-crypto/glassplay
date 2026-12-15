package com.glassplay.app.ui.theme

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette as ArtPalette
import com.glassplay.app.R

// ---------- Colour ----------

/** Marquee amber: the one accent, kept for Play, progress and selection. */
val Marquee = Color(0xFFF5B83D)
val Danger = Color(0xFFFF5A4E)
val StarYellow = Color(0xFFFFC94D)

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/** Every colour that changes between dark and light mode. */
@Immutable
data class Palette(
    val isDark: Boolean,
    /** The room: what everything sits on. */
    val background: Color,
    /** Slightly lifted areas: placeholders, list rows, fields. */
    val surface: Color,
    val surfaceHigh: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    /** Text on an ink fill. */
    val inverse: Color,
    /** Accent as text or icon colour; darker in light mode so it reads. */
    val accentInk: Color,
    val hairline: Color,
    /** Glass chrome: tint and edge. */
    val glassTint: Color,
    val glassEdge: Color,
    val sheet: Color,
)

val DarkPalette = Palette(
    isDark = true,
    background = Color(0xFF0B0D16),
    surface = Color(0xFF151927),
    surfaceHigh = Color(0xFF1E2333),
    ink = Color(0xFFF3F0EA),
    inkSecondary = Color(0xFFF3F0EA).copy(alpha = 0.66f),
    inkTertiary = Color(0xFFF3F0EA).copy(alpha = 0.42f),
    inverse = Color(0xFF0B0D16),
    accentInk = Marquee,
    hairline = Color.White.copy(alpha = 0.08f),
    glassTint = Color(0xFF1A1E2C).copy(alpha = 0.55f),
    glassEdge = Color.White.copy(alpha = 0.14f),
    sheet = Color(0xFF141826),
)

val LightPalette = Palette(
    isDark = false,
    background = Color(0xFFEDEFF4),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFE2E5EC),
    ink = Color(0xFF12141C),
    inkSecondary = Color(0xFF12141C).copy(alpha = 0.64f),
    inkTertiary = Color(0xFF12141C).copy(alpha = 0.42f),
    inverse = Color.White,
    accentInk = Color(0xFF9A6200),
    hairline = Color(0xFF12141C).copy(alpha = 0.08f),
    glassTint = Color.White.copy(alpha = 0.62f),
    glassEdge = Color.White.copy(alpha = 0.9f),
    sheet = Color(0xFFF7F8FB),
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

val Background: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.background
val Surface: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.surface
val Ink: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.ink
val InkInverse: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.inverse
val TextPrimary: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.ink
val TextSecondary: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.inkSecondary
val TextTertiary: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.inkTertiary
val AccentInk: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accentInk
val Hairline: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.hairline
val SheetColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.sheet

@Composable
fun rememberDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
}

/** Shows [content] in the dark palette whatever the setting, for artwork-led screens. */
@Composable
fun ForceDark(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPalette provides DarkPalette, content = content)
}

// ---------- Type ----------

@OptIn(ExperimentalTextApi::class)
private fun marquee(weight: Int) = Font(
    R.font.big_shoulders,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

@OptIn(ExperimentalTextApi::class)
private fun figtree(weight: Int) = Font(
    R.font.figtree,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Condensed display face, like a cinema marquee: titles only. */
val MarqueeFamily = FontFamily(marquee(600), marquee(700), marquee(800), marquee(900))

/** Everything else. */
val UiFamily = FontFamily(figtree(400), figtree(500), figtree(600), figtree(700), figtree(800))

object GlassType {
    /** Page names: Discover, Downloads… */
    val display = TextStyle(fontFamily = MarqueeFamily, fontSize = 44.sp, fontWeight = FontWeight(800), lineHeight = 44.sp, letterSpacing = 0.2.sp)
    /** Title of a film over its artwork. */
    val hero = TextStyle(fontFamily = MarqueeFamily, fontSize = 52.sp, fontWeight = FontWeight(800), lineHeight = 50.sp, letterSpacing = 0.2.sp)
    val title1 = TextStyle(fontFamily = MarqueeFamily, fontSize = 34.sp, fontWeight = FontWeight(800), lineHeight = 36.sp, letterSpacing = 0.2.sp)
    val numeral = TextStyle(fontFamily = MarqueeFamily, fontSize = 112.sp, fontWeight = FontWeight(900), lineHeight = 100.sp)

    // Kept for screens that read better in the UI face.
    val largeTitle = display
    val title2 = TextStyle(fontFamily = UiFamily, fontSize = 22.sp, fontWeight = FontWeight(700), lineHeight = 28.sp, letterSpacing = (-0.2).sp)
    val title3 = TextStyle(fontFamily = UiFamily, fontSize = 19.sp, fontWeight = FontWeight(700), lineHeight = 24.sp, letterSpacing = (-0.1).sp)
    val headline = TextStyle(fontFamily = UiFamily, fontSize = 16.sp, fontWeight = FontWeight(600), lineHeight = 21.sp)
    val body = TextStyle(fontFamily = UiFamily, fontSize = 16.sp, fontWeight = FontWeight(400), lineHeight = 24.sp)
    val callout = TextStyle(fontFamily = UiFamily, fontSize = 15.sp, fontWeight = FontWeight(600), lineHeight = 20.sp)
    val subhead = TextStyle(fontFamily = UiFamily, fontSize = 14.sp, fontWeight = FontWeight(400), lineHeight = 20.sp)
    val footnote = TextStyle(fontFamily = UiFamily, fontSize = 13.sp, fontWeight = FontWeight(500), lineHeight = 18.sp)
    val caption = TextStyle(fontFamily = UiFamily, fontSize = 12.sp, fontWeight = FontWeight(600), lineHeight = 16.sp)
    val micro = TextStyle(fontFamily = UiFamily, fontSize = 10.sp, fontWeight = FontWeight(700), lineHeight = 12.sp, letterSpacing = 0.3.sp)
}

@Composable
fun GlassTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    val palette = if (dark) DarkPalette else LightPalette
    val colors = if (dark) {
        darkColorScheme(
            primary = Marquee, onPrimary = Color(0xFF1B1300),
            background = palette.background, onBackground = palette.ink,
            surface = palette.sheet, onSurface = palette.ink,
            surfaceVariant = palette.surfaceHigh, onSurfaceVariant = palette.inkSecondary,
        )
    } else {
        lightColorScheme(
            primary = palette.accentInk, onPrimary = Color.White,
            background = palette.background, onBackground = palette.ink,
            surface = palette.sheet, onSurface = palette.ink,
            surfaceVariant = palette.surfaceHigh, onSurfaceVariant = palette.inkSecondary,
        )
    }
    val ambient = remember { AmbientLight() }
    CompositionLocalProvider(LocalPalette provides palette, LocalAmbient provides ambient) {
        MaterialTheme(
            colorScheme = colors,
            typography = MaterialTheme.typography.let { t ->
                t.copy(
                    bodyLarge = t.bodyLarge.copy(fontFamily = UiFamily),
                    bodyMedium = t.bodyMedium.copy(fontFamily = UiFamily),
                    labelLarge = t.labelLarge.copy(fontFamily = UiFamily),
                )
            },
            content = content,
        )
    }
}

// ---------- Glass (chrome only) ----------

/** Frosted chrome: bars, floating controls, sheets. Content never sits in glass. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(22.dp), strength: Float = 1f): Modifier = composed {
    val p = LocalPalette.current
    this
        .clip(shape)
        .background(p.glassTint.copy(alpha = (p.glassTint.alpha * strength).coerceIn(0f, 1f)))
        .background(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (p.isDark) 0.07f else 0.25f), Color.Transparent)
            )
        )
        .border(
            0.75.dp,
            Brush.verticalGradient(listOf(p.glassEdge, p.glassEdge.copy(alpha = p.glassEdge.alpha * 0.25f))),
            shape,
        )
}

/** Glass over video or artwork: always dark so white controls read on anything. */
fun Modifier.glassDark(shape: Shape = RoundedCornerShape(22.dp)): Modifier =
    this
        .clip(shape)
        .background(Color(0xFF0B0D16).copy(alpha = 0.52f))
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.Transparent)))
        .border(0.75.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.04f))), shape)

/** A plain lifted surface for content rows. */
fun Modifier.surface(shape: Shape = RoundedCornerShape(18.dp)): Modifier = composed {
    val p = LocalPalette.current
    this.clip(shape).background(p.surface).border(0.5.dp, p.hairline, shape)
}

// ---------- Ambient light ----------

/**
 * The colour of whatever artwork is in front of the viewer. The background glows with it, so
 * the room's light follows the film, like a screen lighting up a dark auditorium.
 */
@Stable
class AmbientLight {
    var color by mutableStateOf(Color(0xFF3A4A8C))
        private set

    fun set(c: Color) {
        color = c
    }
}

val LocalAmbient = staticCompositionLocalOf { AmbientLight() }

/** A colour worth glowing with from artwork: vivid, not too dark, not grey. */
fun ambientColorOf(bitmap: Bitmap): Color? = try {
    val small = Bitmap.createScaledBitmap(bitmap.copy(Bitmap.Config.ARGB_8888, false), 64, 96, true)
    val p = ArtPalette.from(small).maximumColorCount(16).generate()
    val swatch = p.vibrantSwatch ?: p.darkVibrantSwatch ?: p.mutedSwatch ?: p.dominantSwatch
    swatch?.rgb?.let { Color(it) }
} catch (e: Exception) {
    null
}

@Composable
fun AmbientBackground(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val ambient = LocalAmbient.current
    val glow by animateColorAsState(ambient.color, tween(1_200), label = "ambient")
    Canvas(modifier.fillMaxSize()) {
        drawRect(palette.background)
        val w = size.width
        val h = size.height
        val strength = if (palette.isDark) 0.42f else 0.30f
        // Light from the screen above, falling off into the room.
        drawRect(
            Brush.radialGradient(
                listOf(glow.copy(alpha = strength), glow.copy(alpha = strength * 0.35f), Color.Transparent),
                center = Offset(w * 0.5f, -h * 0.05f),
                radius = h * 0.75f,
            )
        )
        // A low warm bounce off the floor keeps the bottom from going flat.
        drawRect(
            Brush.radialGradient(
                listOf(lerp(glow, Marquee, 0.5f).copy(alpha = strength * 0.22f), Color.Transparent),
                center = Offset(w * 0.15f, h * 1.05f),
                radius = w * 1.1f,
            )
        )
    }
}
