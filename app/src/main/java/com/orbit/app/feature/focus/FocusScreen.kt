package com.orbit.app.feature.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.ProgressRing
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.core.designsystem.theme.OrbitTabularTimerStyle

@Composable
fun FocusScreen(modifier: Modifier = Modifier) {
    val colors = LocalOrbitColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp)),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "Focus",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.textPrimary
        )

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ProgressRing(
                        progress = 0.65f,
                        size = 180.dp,
                        strokeWidth = 10.dp,
                        ringColor = colors.accent
                    )
                    Text(
                        text = "25:00",
                        style = OrbitTabularTimerStyle,
                        color = colors.textPrimary
                    )
                }
                Text(
                    text = "Dial Timer & Sessions arrive in Phase 6",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
    }
}
