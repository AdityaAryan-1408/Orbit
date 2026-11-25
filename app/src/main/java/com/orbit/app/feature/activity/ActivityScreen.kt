package com.orbit.app.feature.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.theme.LocalOrbitColors

@Composable
fun ActivityScreen(modifier: Modifier = Modifier) {
    val colors = LocalOrbitColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp)),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = "Activity",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.textPrimary
        )

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Momentum",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatCell(label = "Streak", value = "--", colors = colors)
                    StatCell(label = "Completion", value = "--%", colors = colors)
                    StatCell(label = "Focus", value = "--h", colors = colors)
                }
                Text(
                    text = "Analytics & weekly bar charts arrive in Phase 5",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    colors: com.orbit.app.core.designsystem.theme.OrbitColors
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary
        )
    }
}
