package com.orbit.app.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.orbit.app.core.datastore.AppearanceSettings
import com.orbit.app.core.datastore.ThemeMode
import dev.chrisbanes.haze.HazeState

val LocalHazeState = staticCompositionLocalOf<HazeState> {
    error("LocalHazeState not provided")
}

val LocalCustomBackdropPath = staticCompositionLocalOf<String?> { null }

@Composable
fun OrbitTheme(
    settings: AppearanceSettings,
    hazeState: HazeState = remember { HazeState() },
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val dynamicScheme = if (settings.useDynamicColor) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }

    val seedColor = dynamicScheme?.primary ?: Color(settings.effectiveSeedArgb)
    val baseColors = remember(seedColor, isDark) {
        buildOrbitColors(seed = seedColor, isDark = isDark)
    }
    val orbitColors = remember(baseColors, isDark, settings.pureOledDark) {
        if (isDark && settings.pureOledDark) {
            baseColors.copy(
                surfaceBase = Color(0xFF000000),
                surfaceElevated = Color(0xFF0A0B0F)
            )
        } else {
            baseColors
        }
    }
    val glassTier = remember(settings, context) {
        GlassTierResolver.resolve(context, settings)
    }

    val m3Scheme = if (dynamicScheme != null) {
        dynamicScheme
    } else if (isDark) {
        darkColorScheme(
            primary = orbitColors.accent,
            onPrimary = orbitColors.onAccent,
            primaryContainer = orbitColors.accentContainer,
            onPrimaryContainer = orbitColors.onAccentContainer,
            secondary = orbitColors.secondaryMint,
            secondaryContainer = orbitColors.secondaryMintContainer,
            background = orbitColors.surfaceBase,
            onBackground = orbitColors.textPrimary,
            surface = orbitColors.surfaceElevated,
            onSurface = orbitColors.textPrimary,
            onSurfaceVariant = orbitColors.textSecondary,
            outline = orbitColors.glassStroke
        )
    } else {
        lightColorScheme(
            primary = orbitColors.accent,
            onPrimary = orbitColors.onAccent,
            primaryContainer = orbitColors.accentContainer,
            onPrimaryContainer = orbitColors.onAccentContainer,
            secondary = orbitColors.secondaryMint,
            secondaryContainer = orbitColors.secondaryMintContainer,
            background = orbitColors.surfaceBase,
            onBackground = orbitColors.textPrimary,
            surface = orbitColors.surfaceElevated,
            onSurface = orbitColors.textPrimary,
            onSurfaceVariant = orbitColors.textSecondary,
            outline = orbitColors.glassStroke
        )
    }

    CompositionLocalProvider(
        LocalOrbitColors provides orbitColors,
        LocalGlassTier provides glassTier,
        LocalHazeState provides hazeState,
        LocalCustomBackdropPath provides settings.customBackdropPath
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = OrbitTypography,
            content = content
        )
    }
}
