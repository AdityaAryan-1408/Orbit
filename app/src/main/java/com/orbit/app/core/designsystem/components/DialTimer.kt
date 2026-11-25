package com.orbit.app.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.core.designsystem.theme.OrbitTabularTimerStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Canvas-drawn clock-face focus dial with 60 tick marks, elapsed wedge, rotating hand,
 * and tabular countdown readout (PRD Section 4.2 & 4.7).
 */
@Composable
fun DialTimer(
    remainingSeconds: Int,
    totalSeconds: Int,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 264.dp
) {
    val colors = LocalOrbitColors.current
    val safeTotal = totalSeconds.coerceAtLeast(1)
    val elapsedFraction = ((safeTotal - remainingSeconds).toFloat() / safeTotal).coerceIn(0f, 1f)
    val sweepAngle = 360f * elapsedFraction

    val mins = (remainingSeconds / 60).coerceAtLeast(0)
    val secs = (remainingSeconds % 60).coerceAtLeast(0)
    val timeText = "%02d:%02d".format(mins, secs)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val diameter = this.size.minDimension
            val radius = diameter / 2f
            val center = Offset(radius, radius)

            // Outer dial background ring
            drawCircle(
                color = colors.surfaceElevated,
                radius = radius * 0.94f,
                center = center
            )
            drawCircle(
                color = colors.glassStroke,
                radius = radius * 0.94f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Elapsed time wedge
            val wedgeRadius = radius * 0.84f
            drawArc(
                color = colors.accent.copy(alpha = 0.30f),
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = true,
                topLeft = Offset(center.x - wedgeRadius, center.y - wedgeRadius),
                size = Size(wedgeRadius * 2f, wedgeRadius * 2f)
            )
            drawArc(
                color = colors.accent,
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(center.x - wedgeRadius, center.y - wedgeRadius),
                size = Size(wedgeRadius * 2f, wedgeRadius * 2f),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            )

            // 60 tick marks
            for (i in 0 until 60) {
                val angleRad = (i * 6.0 - 90.0) * PI / 180.0
                val isMajor = i % 5 == 0
                val outerR = radius * 0.90f
                val innerR = radius * (if (isMajor) 0.81f else 0.85f)
                val start = Offset(
                    x = center.x + (cos(angleRad) * innerR).toFloat(),
                    y = center.y + (sin(angleRad) * innerR).toFloat()
                )
                val end = Offset(
                    x = center.x + (cos(angleRad) * outerR).toFloat(),
                    y = center.y + (sin(angleRad) * outerR).toFloat()
                )
                drawLine(
                    color = if (isMajor) colors.textSecondary else colors.ringTrack,
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Inner hub disc
            drawCircle(
                color = colors.surfaceBase,
                radius = radius * 0.56f,
                center = center
            )

            // Rotating dial hand
            val handAngleRad = (sweepAngle - 90.0) * PI / 180.0
            val handTip = Offset(
                x = center.x + (cos(handAngleRad) * wedgeRadius).toFloat(),
                y = center.y + (sin(handAngleRad) * wedgeRadius).toFloat()
            )
            drawLine(
                color = colors.accent,
                start = center,
                end = handTip,
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = colors.accent,
                radius = 5.dp.toPx(),
                center = handTip
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = timeText,
                style = OrbitTabularTimerStyle,
                color = colors.textPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.accentText
            )
        }
    }
}
