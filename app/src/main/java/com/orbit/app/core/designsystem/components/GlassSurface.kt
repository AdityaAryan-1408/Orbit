package com.orbit.app.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbit.app.core.datastore.GlassTier
import com.orbit.app.core.designsystem.theme.LocalGlassTier
import com.orbit.app.core.designsystem.theme.LocalHazeState
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Standard glass card surface (24dp radius). Uses translucent frosted fill + 1dp hairline border
 * + soft accent-tinted shadow in Tiers A & B, and opaque tonal surface in Tier C.
 * Individual cards do NOT apply live backdrop blur to keep scrolling at 60/120fps.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    tintOverride: Color? = null,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalOrbitColors.current
    val tier = LocalGlassTier.current
    val shape = RoundedCornerShape(cornerRadius)

    val fill = when (tier) {
        GlassTier.C_SOLID -> tintOverride ?: colors.glassSolidSurface
        GlassTier.A_GLASS, GlassTier.B_FROSTED_FAKE -> tintOverride ?: colors.glassTint
    }

    val borderBrush = Brush.verticalGradient(
        colors = listOf(colors.glassTopHighlight, colors.glassStroke)
    )

    val shadowModifier = if (tier != GlassTier.C_SOLID && !colors.isDark) {
        Modifier.shadow(
            elevation = 10.dp,
            shape = shape,
            ambientColor = colors.glowShadow,
            spotColor = colors.glowShadow
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(shadowModifier)
            .clip(shape)
            .background(fill)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        content = content
    )
}

/**
 * Floating glass bar (used for FloatingPillNav and transient docks).
 * Uses real Haze backdrop blur in Tier A, translucent frosted fill in Tier B, and solid fill in Tier C.
 */
@Composable
fun GlassBar(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalOrbitColors.current
    val tier = LocalGlassTier.current
    val hazeState = LocalHazeState.current

    val borderBrush = Brush.verticalGradient(
        colors = listOf(colors.glassTopHighlight, colors.glassStroke)
    )

    val baseModifier = modifier
        .shadow(
            elevation = if (tier == GlassTier.C_SOLID) 4.dp else 14.dp,
            shape = shape,
            ambientColor = colors.glowShadow,
            spotColor = colors.glowShadow
        )
        .clip(shape)

    val surfaceModifier = when (tier) {
        GlassTier.A_GLASS -> baseModifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = colors.glassBarTint,
                tint = HazeTint(colors.glassBarTint),
                blurRadius = 20.dp
            )
        )
        GlassTier.B_FROSTED_FAKE -> baseModifier.background(colors.glassBarTint)
        GlassTier.C_SOLID -> baseModifier.background(colors.glassSolidSurface)
    }

    Box(
        modifier = surfaceModifier
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Pill chip for filters, weekday selectors, and status badges.
 * Enforces >= 48dp minimum touch target height when clickable.
 */
@Composable
fun GlassChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalOrbitColors.current
    val tier = LocalGlassTier.current
    val shape = CircleShape

    val containerColor = when {
        selected -> colors.accentContainer
        tier == GlassTier.C_SOLID -> colors.surfaceSubtle
        else -> colors.glassTint
    }

    val borderColor = if (selected) colors.accent.copy(alpha = 0.45f) else colors.glassStroke

    Surface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 40.dp),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

/**
 * Circular tonal button (>= 48dp touch target) for secondary icon actions (mute, back, notifications).
 */
@Composable
fun TonalCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    containerColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalOrbitColors.current
    val tier = LocalGlassTier.current
    val bg = containerColor ?: if (tier == GlassTier.C_SOLID) colors.surfaceSubtle else colors.glassTint

    Surface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, colors.glassStroke)
    ) {
        Box(contentAlignment = Alignment.Center, content = content)
    }
}
