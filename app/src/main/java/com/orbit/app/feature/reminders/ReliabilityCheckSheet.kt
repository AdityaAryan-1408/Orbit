package com.orbit.app.feature.reminders

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.orbit.app.core.designsystem.theme.LocalOrbitColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReliabilityCheckSheet(
    onDismiss: () -> Unit,
    onStatusUpdated: (ReliabilityStatus) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalOrbitColors.current
    var status by remember { mutableStateOf(ReliabilityChecker.check(context)) }

    val refreshStatus = {
        val updated = ReliabilityChecker.check(context)
        status = updated
        onStatusUpdated(updated)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshStatus()
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        refreshStatus()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Alarm & Notification Reliability",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
            Text(
                text = "Ensure Android does not delay or silence your scheduled alarms and reminders.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )

            CheckRow(
                title = "Notifications",
                subtitle = if (status.notificationsGranted) "Granted" else "Required to show reminders",
                granted = status.notificationsGranted,
                onFix = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )

            CheckRow(
                title = "Exact Alarms",
                subtitle = if (status.exactAlarmsGranted) "Granted" else "Required for exact-minute reminders",
                granted = status.exactAlarmsGranted,
                onFix = {
                    context.startActivity(ReliabilityChecker.exactAlarmSettingsIntent(context))
                }
            )

            CheckRow(
                title = "Lock-Screen Alarms",
                subtitle = if (status.fullScreenIntentGranted) {
                    "Granted"
                } else {
                    "Optional — falls back to heads-up alert"
                },
                granted = status.fullScreenIntentGranted,
                onFix = {
                    context.startActivity(ReliabilityChecker.fullScreenIntentSettingsIntent(context))
                }
            )

            CheckRow(
                title = "Unrestricted Battery",
                subtitle = if (status.batteryOptimizationIgnored) {
                    "Battery optimization disabled"
                } else {
                    "Set Orbit to Unrestricted in battery settings"
                },
                granted = status.batteryOptimizationIgnored,
                onFix = {
                    context.startActivity(ReliabilityChecker.batteryOptimizationIntent(context))
                }
            )

            if (Build.VERSION.SDK_INT >= 36) {
                CheckRow(
                    title = "Live Updates (Android 16+)",
                    subtitle = if (status.promotedNotificationsGranted) {
                        "Promoted status bar chips enabled"
                    } else {
                        "Allow Live Updates for Focus countdown chips"
                    },
                    granted = status.promotedNotificationsGranted,
                    onFix = {
                        context.startActivity(ReliabilityChecker.promotedNotificationsSettingsIntent(context))
                    }
                )
            }

            Text(
                text = "Tip: On Samsung, Xiaomi, Oppo, or Vivo devices, also ensure Auto-Start / Background activity is allowed.",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun CheckRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onFix: () -> Unit
) {
    val colors = LocalOrbitColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceSubtle)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (granted) colors.secondaryMintContainer else colors.accentContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (granted) colors.secondaryMint else colors.accentText,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }

        if (!granted) {
            TextButton(
                onClick = onFix,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.accentText)
            ) {
                Text("Allow")
            }
        }
    }
}
