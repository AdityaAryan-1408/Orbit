package com.orbit.app.core.designsystem.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbit.app.core.datastore.AccentSwatch
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.core.designsystem.theme.contrastRatio

/**
 * Animated circular progress ring reused across Today habits, Activity, and Glance widgets.
 */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    strokeWidth: Dp = 4.dp,
    ringColor: Color = LocalOrbitColors.current.accent,
    trackColor: Color = LocalOrbitColors.current.ringTrack,
    label: String? = null
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "progressRing"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                style = stroke
            )
        }
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = LocalOrbitColors.current.textPrimary
            )
        }
    }
}

/**
 * Curated accent color swatch picker (Section 4.6).
 */
@Composable
fun SwatchPicker(
    swatches: List<AccentSwatch>,
    selectedId: String,
    useDynamicColor: Boolean,
    onSelect: (AccentSwatch) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalOrbitColors.current

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        swatches.forEach { swatch ->
            val swatchColor = Color(swatch.seedColorArgb)
            val isSelected = !useDynamicColor && swatch.id == selectedId
            val checkInk = if (contrastRatio(swatchColor, Color(0xFF0D0E12)) >= 4.5f) {
                Color(0xFF0D0E12)
            } else {
                Color.White
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .then(
                        if (isSelected) {
                            Modifier.border(2.5.dp, colors.textPrimary, CircleShape)
                        } else {
                            Modifier.border(1.dp, colors.glassStroke, CircleShape)
                        }
                    )
                    .clickable(role = Role.RadioButton) { onSelect(swatch) },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = swatch.label,
                        tint = checkInk,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
