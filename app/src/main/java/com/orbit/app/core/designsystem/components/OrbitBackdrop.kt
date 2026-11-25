package com.orbit.app.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.orbit.app.core.datastore.GlassTier
import com.orbit.app.core.designsystem.theme.LocalGlassTier
import com.orbit.app.core.designsystem.theme.LocalOrbitColors

/**
 * Full-bleed soft gradient backdrop with diffused ambient glow orbs derived from the
 * active accent and complementary cool field. Renders flat in Tier C (Solid).
 */
@Composable
fun OrbitBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalOrbitColors.current
    val tier = LocalGlassTier.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surfaceBase)
    ) {
        if (tier != GlassTier.C_SOLID) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Top-left warm accent orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.backdropFieldPrimary, Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.12f),
                        radius = w * 0.85f
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.15f, h * 0.12f)
                )

                // Mid-right cool mint field
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.backdropFieldCool, Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.42f),
                        radius = w * 0.75f
                    ),
                    radius = w * 0.75f,
                    center = Offset(w * 0.88f, h * 0.42f)
                )

                // Bottom-left soft secondary warmth
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.backdropFieldSecondary, Color.Transparent),
                        center = Offset(w * 0.25f, h * 0.86f),
                        radius = w * 0.70f
                    ),
                    radius = w * 0.70f,
                    center = Offset(w * 0.25f, h * 0.86f)
                )
            }
        }
        content()
    }
}
