package com.orbit.app.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class OrbitColors(
    val isDark: Boolean,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val accentText: Color,
    val secondaryMint: Color,
    val secondaryMintContainer: Color,
    val ringTrack: Color,
    val surfaceBase: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val glassTint: Color,
    val glassBarTint: Color,
    val glassSolidSurface: Color,
    val glassStroke: Color,
    val glassTopHighlight: Color,
    val glowShadow: Color,
    val solidDock: Color,
    val onSolidDock: Color,
    val backdropFieldPrimary: Color,
    val backdropFieldSecondary: Color,
    val backdropFieldCool: Color,
)

val LocalOrbitColors = staticCompositionLocalOf {
    buildOrbitColors(seed = Color(0xFFFF8A71), isDark = false)
}

/**
 * Generates a perceptual tonal palette and semantic tokens from a single [seed] color.
 * Enforces WCAG contrast (>= 4.5:1) for [onAccent] and [accentText] regardless of how light
 * or saturated the user's chosen accent is.
 */
fun buildOrbitColors(seed: Color, isDark: Boolean): OrbitColors {
    val hsl = FloatArray(3)
    colorToHsl(seed.toArgb(), hsl)
    val hue = hsl[0]
    val sat = hsl[1].coerceIn(0.25f, 0.88f)

    // Primary accent tuned for legibility in light vs dark mode
    val accent = if (isDark) {
        Color(hslToColor(floatArrayOf(hue, (sat * 0.92f).coerceIn(0.35f, 0.85f), 0.72f)))
    } else {
        Color(hslToColor(floatArrayOf(hue, sat, 0.65f)))
    }

    // Ensure onAccent meets >= 4.5:1 contrast against accent
    val darkInk = Color(0xFF0D0E12)
    val lightInk = Color(0xFFFFFFFF)
    val onAccent = if (contrastRatio(accent, darkInk) >= 4.5f) {
        darkInk
    } else {
        lightInk
    }

    val surfaceBase = if (isDark) Color(0xFF0D0E12) else Color(0xFFFFFBF7)
    val surfaceElevated = if (isDark) Color(0xFF15171E) else Color(0xFFFFFFFF)
    val surfaceSubtle = if (isDark) Color(0xFF1F212A) else Color(0xFFF4EFEA)

    // Accent text used on surfaceBase / surfaceElevated (e.g. active nav label, links)
    val accentText = ensureContrast(
        foreground = Color(
            hslToColor(
                floatArrayOf(hue, sat, if (isDark) 0.75f else 0.40f)
            )
        ),
        background = surfaceElevated,
        minRatio = 4.5f,
        isDarkBackground = isDark
    )

    val accentContainer = if (isDark) {
        accent.copy(alpha = 0.16f)
    } else {
        Color(hslToColor(floatArrayOf(hue, (sat * 0.75f).coerceAtMost(0.75f), 0.93f)))
    }

    val onAccentContainer = if (isDark) {
        Color(hslToColor(floatArrayOf(hue, sat, 0.86f)))
    } else {
        Color(hslToColor(floatArrayOf(hue, sat, 0.25f)))
    }

    val secondaryMint = if (isDark) Color(0xFF3DDAB4) else Color(0xFF0D9488)
    val secondaryMintContainer = if (isDark) {
        Color(0xFF3DDAB4).copy(alpha = 0.16f)
    } else {
        Color(0xFFE0F7F1)
    }

    val ringTrack = if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color(0xFF1C1917).copy(alpha = 0.08f)
    }

    val textPrimary = if (isDark) Color(0xFFF5F5F7) else Color(0xFF1C1917)
    val textSecondary = if (isDark) Color(0xFFA1A6B3) else Color(0xFF6B6661)

    val glassTint = if (isDark) {
        Color(0xFF15171E).copy(alpha = 0.56f)
    } else {
        Color(0xFFFFFFFF).copy(alpha = 0.52f)
    }

    val glassBarTint = if (isDark) {
        Color(0xFF15171E).copy(alpha = 0.68f)
    } else {
        Color(0xFFFFFBF7).copy(alpha = 0.68f)
    }

    val glassSolidSurface = if (isDark) Color(0xFF181A22) else Color(0xFFFFFFFF)

    val glassStroke = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color(0xFF1C1917).copy(alpha = 0.08f)
    }

    val glassTopHighlight = if (isDark) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = 0.92f)
    }

    val glowShadow = accent.copy(alpha = if (isDark) 0.20f else 0.16f)

    // Counterweight dark pill dock (Section 4.1 #6)
    val solidDock = if (isDark) Color(0xFF232632) else Color(0xFF1C1917)
    val onSolidDock = Color(0xFFF5F5F7)

    // Ambient backdrop fields derived from seed + complementary cool field
    val backdropFieldPrimary = accent.copy(alpha = if (isDark) 0.20f else 0.26f)
    val backdropFieldSecondary = Color(
        hslToColor(floatArrayOf((hue + 28f) % 360f, sat * 0.75f, if (isDark) 0.55f else 0.76f))
    ).copy(alpha = if (isDark) 0.14f else 0.20f)
    val backdropFieldCool = secondaryMint.copy(alpha = if (isDark) 0.15f else 0.18f)

    return OrbitColors(
        isDark = isDark,
        accent = accent,
        onAccent = onAccent,
        accentContainer = accentContainer,
        onAccentContainer = onAccentContainer,
        accentText = accentText,
        secondaryMint = secondaryMint,
        secondaryMintContainer = secondaryMintContainer,
        ringTrack = ringTrack,
        surfaceBase = surfaceBase,
        surfaceElevated = surfaceElevated,
        surfaceSubtle = surfaceSubtle,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        glassTint = glassTint,
        glassBarTint = glassBarTint,
        glassSolidSurface = glassSolidSurface,
        glassStroke = glassStroke,
        glassTopHighlight = glassTopHighlight,
        glowShadow = glowShadow,
        solidDock = solidDock,
        onSolidDock = onSolidDock,
        backdropFieldPrimary = backdropFieldPrimary,
        backdropFieldSecondary = backdropFieldSecondary,
        backdropFieldCool = backdropFieldCool
    )
}

internal fun contrastRatio(foreground: Color, background: Color): Float {
    val l1 = foreground.luminance()
    val l2 = background.luminance()
    val lighter = maxOf(l1, l2)
    val darker = minOf(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

internal fun ensureContrast(
    foreground: Color,
    background: Color,
    minRatio: Float,
    isDarkBackground: Boolean
): Color {
    if (contrastRatio(foreground, background) >= minRatio) return foreground
    val hsl = FloatArray(3)
    colorToHsl(foreground.toArgb(), hsl)
    for (step in 1..20) {
        hsl[2] = if (isDarkBackground) {
            (hsl[2] + 0.04f).coerceAtMost(0.95f)
        } else {
            (hsl[2] - 0.04f).coerceAtLeast(0.10f)
        }
        val candidate = Color(hslToColor(hsl))
        if (contrastRatio(candidate, background) >= minRatio) return candidate
    }
    return if (isDarkBackground) Color(0xFFF5F5F7) else Color(0xFF1C1917)
}

internal fun colorToHsl(argb: Int, outHsl: FloatArray) {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f

    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val l = (max + min) / 2f

    var h = 0f
    var s = 0f
    if (delta != 0f) {
        s = delta / (1f - abs(2f * l - 1f))
        h = when (max) {
            r -> ((g - b) / delta) % 6f
            g -> (b - r) / delta + 2f
            else -> (r - g) / delta + 4f
        } * 60f
        if (h < 0f) h += 360f
    }
    outHsl[0] = h.coerceIn(0f, 360f)
    outHsl[1] = s.coerceIn(0f, 1f)
    outHsl[2] = l.coerceIn(0f, 1f)
}

internal fun hslToColor(hsl: FloatArray): Int {
    val h = hsl[0]
    val s = hsl[1]
    val l = hsl[2]
    val c = (1f - abs(2f * l - 1f)) * s
    val m = l - 0.5f * c
    val x = c * (1f - abs((h / 60f) % 2f - 1f))

    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }

    val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}
