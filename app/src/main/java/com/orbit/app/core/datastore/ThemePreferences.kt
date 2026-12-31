package com.orbit.app.core.datastore

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Serializable
enum class GlassTierPreference {
    AUTO,
    GLASS,
    FROSTED_FAKE,
    SOLID
}

enum class GlassTier {
    A_GLASS,
    B_FROSTED_FAKE,
    C_SOLID
}

data class AccentSwatch(
    val id: String,
    val label: String,
    val seedColorArgb: Long
)

object OrbitAccents {
    val Coral = AccentSwatch("coral", "Warm Coral", 0xFFFF8A71)
    val Mint = AccentSwatch("mint", "Crisp Mint", 0xFF3DDAB4)
    val Sky = AccentSwatch("sky", "Calm Sky", 0xFF6B9EFF)
    val Lavender = AccentSwatch("lavender", "Soft Lavender", 0xFFA78BFA)
    val Amber = AccentSwatch("amber", "Golden Amber", 0xFFF5B041)
    val Rose = AccentSwatch("rose", "Blush Rose", 0xFFF472B6)

    val presets = listOf(Coral, Mint, Sky, Lavender, Amber, Rose)

    fun byId(id: String): AccentSwatch = presets.firstOrNull { it.id == id } ?: Coral
}

data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentId: String = OrbitAccents.Coral.id,
    val customAccentArgb: Long? = null,
    val useDynamicColor: Boolean = false,
    val glassTierPreference: GlassTierPreference = GlassTierPreference.AUTO,
    val reduceTransparency: Boolean = false,
    val notificationRetentionDays: Int = 7,
    val captureAllNotifications: Boolean = false,
    val briefPeriodHours: Int = 24,
    val aiCloudEnabled: Boolean = false,
    val hasGroqApiKey: Boolean = false,
    val userName: String = "Aditya",
    val briefWeatherEnabled: Boolean = true,
    val briefNewsEnabled: Boolean = true,
    val briefNewsCount: Int = 5,
    val briefNewsTopics: Set<String> = setOf("TOP", "TECHNOLOGY"),
    val briefNewsRegions: Set<String> = setOf("IN"),
    val customFocusTags: Set<String> = setOf("Deep Work", "Writing", "Study", "Reading"),
    val distractingPackages: Set<String> = emptySet(),
    val customBackdropPath: String? = null,
    val pureOledDark: Boolean = false,
    val userWeightKg: Float = 70f,
    val userHeightCm: Float = 170f
) {
    val effectiveSeedArgb: Long
        get() = customAccentArgb ?: OrbitAccents.byId(accentId).seedColorArgb
}
