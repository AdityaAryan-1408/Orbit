package com.orbit.app.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.orbit.app.BuildConfig
import com.orbit.app.core.datastore.AppearanceSettings
import com.orbit.app.core.datastore.GlassTier
import com.orbit.app.core.datastore.GlassTierPreference
import com.orbit.app.core.datastore.OrbitAccents
import com.orbit.app.core.datastore.ThemeMode
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.components.SwatchPicker
import com.orbit.app.core.designsystem.theme.LocalGlassTier
import com.orbit.app.core.designsystem.theme.LocalOrbitColors

@Composable
fun SettingsScreen(
    settings: AppearanceSettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentSelect: (com.orbit.app.core.datastore.AccentSwatch) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onGlassTierChange: (GlassTierPreference) -> Unit,
    onReduceTransparencyChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalOrbitColors.current
    val activeTier = LocalGlassTier.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary
            )
        }

        // Appearance (Light / Dark / System)
        item {
            SectionLabel("Appearance")
            Spacer(Modifier.height(8.dp))
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemeModeCard(
                        label = "Light",
                        selected = settings.themeMode == ThemeMode.LIGHT,
                        previewBg = Color(0xFFFFFBF7),
                        previewCard = Color.White,
                        accent = colors.accent,
                        onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeModeCard(
                        label = "Dark",
                        selected = settings.themeMode == ThemeMode.DARK,
                        previewBg = Color(0xFF0D0E12),
                        previewCard = Color(0xFF15171E),
                        accent = colors.accent,
                        onClick = { onThemeModeChange(ThemeMode.DARK) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeModeCard(
                        label = "System",
                        selected = settings.themeMode == ThemeMode.SYSTEM,
                        previewBg = if (colors.isDark) Color(0xFF15171E) else Color(0xFFF4EFEA),
                        previewCard = colors.surfaceElevated,
                        accent = colors.accent,
                        onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Accent Color + Live Preview
        item {
            SectionLabel("Accent Color")
            Spacer(Modifier.height(8.dp))
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SwatchPicker(
                        swatches = OrbitAccents.presets,
                        selectedId = settings.accentId,
                        useDynamicColor = settings.useDynamicColor,
                        onSelect = onAccentSelect,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.accentText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Material You Wallpaper",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Derive accent from device wallpaper",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        Switch(
                            checked = settings.useDynamicColor,
                            onCheckedChange = onDynamicColorChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onAccent,
                                checkedTrackColor = colors.accent
                            )
                        )
                    }

                    // Live preview row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surfaceSubtle)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Live Preview",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Buttons, rings & widgets",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        Button(
                            onClick = {},
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            )
                        ) {
                            Text("Active")
                        }
                    }
                }
            }
        }

        // Glass Rendering Tier & Accessibility
        item {
            SectionLabel("Glass & Performance")
            Spacer(Modifier.height(8.dp))
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = colors.accentText
                        )
                        Column {
                            Text(
                                text = "Rendering Tier",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Active: ${activeTierLabel(activeTier)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassTierPreference.entries.forEach { pref ->
                            GlassChip(
                                selected = settings.glassTierPreference == pref,
                                onClick = { onGlassTierChange(pref) }
                            ) {
                                Text(
                                    text = tierPrefLabel(pref),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (settings.glassTierPreference == pref) {
                                        colors.accentText
                                    } else {
                                        colors.textPrimary
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(colors.secondaryMintContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Contrast,
                                    contentDescription = null,
                                    tint = colors.secondaryMint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Reduce Transparency",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Force solid surfaces (Tier C)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        Switch(
                            checked = settings.reduceTransparency,
                            onCheckedChange = onReduceTransparencyChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onAccent,
                                checkedTrackColor = colors.accent
                            )
                        )
                    }
                }
            }
        }

        // About Orbit
        item {
            SectionLabel("About Orbit")
            Spacer(Modifier.height(8.dp))
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Orbit for Android",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.secondaryMintContainer)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Phase 1",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.secondaryMint
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = LocalOrbitColors.current.textSecondary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun ThemeModeCard(
    label: String,
    selected: Boolean,
    previewBg: Color,
    previewCard: Color,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalOrbitColors.current
    val border = if (selected) accent else colors.glassStroke
    val bg = if (selected) colors.accentContainer.copy(alpha = 0.45f) else colors.surfaceSubtle

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.5.dp, border, RoundedCornerShape(16.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(previewBg)
                .padding(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(previewCard)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(width = 20.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.accentText,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary
            )
        }
    }
}

private fun tierPrefLabel(pref: GlassTierPreference): String = when (pref) {
    GlassTierPreference.AUTO -> "Auto"
    GlassTierPreference.GLASS -> "Tier A: Glass"
    GlassTierPreference.FROSTED_FAKE -> "Tier B: Frosted"
    GlassTierPreference.SOLID -> "Tier C: Solid"
}

private fun activeTierLabel(tier: GlassTier): String = when (tier) {
    GlassTier.A_GLASS -> "Tier A (Real Blur)"
    GlassTier.B_FROSTED_FAKE -> "Tier B (Frosted)"
    GlassTier.C_SOLID -> "Tier C (Solid)"
}
