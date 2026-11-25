package com.orbit.app.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import com.orbit.app.core.datastore.OrbitAccents
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorTokensTest {

    @Test
    fun allPresetAccentsMeetContrastGuardrailsInLightAndDark() {
        val seeds = OrbitAccents.presets.map { Color(it.seedColorArgb) } + listOf(
            Color(0xFFFFF59D), // Very light pale yellow
            Color(0xFF1A237E)  // Very dark indigo
        )

        for (seed in seeds) {
            for (isDark in listOf(false, true)) {
                val tokens = buildOrbitColors(seed = seed, isDark = isDark)

                val onAccentRatio = contrastRatio(tokens.onAccent, tokens.accent)
                assertTrue(
                    "onAccent contrast too low ($onAccentRatio) for seed=$seed isDark=$isDark",
                    onAccentRatio >= 4.5f
                )

                val accentTextRatio = contrastRatio(tokens.accentText, tokens.surfaceElevated)
                assertTrue(
                    "accentText contrast too low ($accentTextRatio) for seed=$seed isDark=$isDark",
                    accentTextRatio >= 4.5f
                )
            }
        }
    }
}
