package com.orbit.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.orbit.app.core.security.KeystoreCipher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.orbitDataStore: DataStore<Preferences> by preferencesDataStore(name = "orbit_settings")

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val keystoreCipher: KeystoreCipher
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_ID = stringPreferencesKey("accent_id")
        val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val GLASS_TIER_PREF = stringPreferencesKey("glass_tier_pref")
        val REDUCE_TRANSPARENCY = booleanPreferencesKey("reduce_transparency")
        val NOTIFICATION_RETENTION_DAYS = intPreferencesKey("notification_retention_days")
        val CAPTURE_ALL_NOTIFICATIONS = booleanPreferencesKey("capture_all_notifications")
        val BRIEF_PERIOD_HOURS = intPreferencesKey("brief_period_hours")
        val AI_CLOUD_ENABLED = booleanPreferencesKey("ai_cloud_enabled")
        val ENCRYPTED_GROQ_API_KEY = stringPreferencesKey("encrypted_groq_api_key")
        val USER_NAME = stringPreferencesKey("user_name")
        val BRIEF_WEATHER_ENABLED = booleanPreferencesKey("brief_weather_enabled")
        val BRIEF_NEWS_ENABLED = booleanPreferencesKey("brief_news_enabled")
        val BRIEF_NEWS_COUNT = intPreferencesKey("brief_news_count")
        val BRIEF_NEWS_TOPICS = stringSetPreferencesKey("brief_news_topics")
        val BRIEF_NEWS_REGIONS = stringSetPreferencesKey("brief_news_regions")
        val CUSTOM_FOCUS_TAGS = stringSetPreferencesKey("custom_focus_tags")
        val DISTRACTING_PACKAGES = stringSetPreferencesKey("distracting_packages")
        val CUSTOM_BACKDROP_PATH = stringPreferencesKey("custom_backdrop_path")
        val PURE_OLED_DARK = booleanPreferencesKey("pure_oled_dark")
        val USER_WEIGHT_KG = floatPreferencesKey("user_weight_kg")
        val USER_HEIGHT_CM = floatPreferencesKey("user_height_cm")
    }

    val appearanceSettings: Flow<AppearanceSettings> = context.orbitDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AppearanceSettings(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.SYSTEM,
                accentId = prefs[Keys.ACCENT_ID] ?: OrbitAccents.Coral.id,
                customAccentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB],
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
                glassTierPreference = prefs[Keys.GLASS_TIER_PREF]?.let {
                    runCatching { GlassTierPreference.valueOf(it) }.getOrNull()
                } ?: GlassTierPreference.AUTO,
                reduceTransparency = prefs[Keys.REDUCE_TRANSPARENCY] ?: false,
                notificationRetentionDays = prefs[Keys.NOTIFICATION_RETENTION_DAYS] ?: 7,
                captureAllNotifications = prefs[Keys.CAPTURE_ALL_NOTIFICATIONS] ?: false,
                briefPeriodHours = prefs[Keys.BRIEF_PERIOD_HOURS] ?: 24,
                aiCloudEnabled = prefs[Keys.AI_CLOUD_ENABLED] ?: false,
                hasGroqApiKey = !prefs[Keys.ENCRYPTED_GROQ_API_KEY].isNullOrBlank(),
                userName = prefs[Keys.USER_NAME] ?: "Aditya",
                briefWeatherEnabled = prefs[Keys.BRIEF_WEATHER_ENABLED] ?: true,
                briefNewsEnabled = prefs[Keys.BRIEF_NEWS_ENABLED] ?: true,
                briefNewsCount = prefs[Keys.BRIEF_NEWS_COUNT] ?: 5,
                briefNewsTopics = prefs[Keys.BRIEF_NEWS_TOPICS] ?: setOf("TOP", "TECHNOLOGY"),
                briefNewsRegions = prefs[Keys.BRIEF_NEWS_REGIONS] ?: setOf("IN"),
                customFocusTags = prefs[Keys.CUSTOM_FOCUS_TAGS]
                    ?: setOf("Deep Work", "Writing", "Study", "Reading"),
                distractingPackages = prefs[Keys.DISTRACTING_PACKAGES] ?: emptySet(),
                customBackdropPath = prefs[Keys.CUSTOM_BACKDROP_PATH],
                pureOledDark = prefs[Keys.PURE_OLED_DARK] ?: false,
                userWeightKg = prefs[Keys.USER_WEIGHT_KG] ?: 70f,
                userHeightCm = prefs[Keys.USER_HEIGHT_CM] ?: 170f
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.orbitDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPreset(swatch: AccentSwatch) {
        context.orbitDataStore.edit {
            it[Keys.ACCENT_ID] = swatch.id
            it.remove(Keys.CUSTOM_ACCENT_ARGB)
            it[Keys.USE_DYNAMIC_COLOR] = false
        }
    }

    suspend fun setCustomAccent(argb: Long) {
        context.orbitDataStore.edit {
            it[Keys.CUSTOM_ACCENT_ARGB] = argb
            it[Keys.USE_DYNAMIC_COLOR] = false
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setGlassTierPreference(preference: GlassTierPreference) {
        context.orbitDataStore.edit { it[Keys.GLASS_TIER_PREF] = preference.name }
    }

    suspend fun setReduceTransparency(reduce: Boolean) {
        context.orbitDataStore.edit { it[Keys.REDUCE_TRANSPARENCY] = reduce }
    }

    suspend fun setNotificationRetentionDays(days: Int) {
        context.orbitDataStore.edit { it[Keys.NOTIFICATION_RETENTION_DAYS] = days.coerceIn(1, 90) }
    }

    suspend fun setCaptureAllNotifications(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.CAPTURE_ALL_NOTIFICATIONS] = enabled }
    }

    suspend fun setBriefPeriodHours(hours: Int) {
        context.orbitDataStore.edit { it[Keys.BRIEF_PERIOD_HOURS] = hours.coerceIn(1, 72) }
    }

    suspend fun setAiCloudEnabled(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.AI_CLOUD_ENABLED] = enabled }
    }

    suspend fun setGroqApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        context.orbitDataStore.edit {
            if (trimmed.isEmpty()) {
                it.remove(Keys.ENCRYPTED_GROQ_API_KEY)
            } else {
                it[Keys.ENCRYPTED_GROQ_API_KEY] = keystoreCipher.encrypt(trimmed)
            }
        }
    }

    suspend fun getDecryptedGroqApiKey(): String {
        val prefs = context.orbitDataStore.data.first()
        val encrypted = prefs[Keys.ENCRYPTED_GROQ_API_KEY].orEmpty()
        return keystoreCipher.decrypt(encrypted)
    }

    suspend fun setUserName(name: String) {
        val trimmed = name.trim()
        context.orbitDataStore.edit {
            if (trimmed.isEmpty()) it.remove(Keys.USER_NAME) else it[Keys.USER_NAME] = trimmed
        }
    }

    suspend fun setBriefWeatherEnabled(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.BRIEF_WEATHER_ENABLED] = enabled }
    }

    suspend fun setBriefNewsEnabled(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.BRIEF_NEWS_ENABLED] = enabled }
    }

    suspend fun setBriefNewsCount(count: Int) {
        context.orbitDataStore.edit { it[Keys.BRIEF_NEWS_COUNT] = count.coerceIn(1, 15) }
    }

    suspend fun setBriefNewsTopics(topics: Set<String>) {
        context.orbitDataStore.edit {
            it[Keys.BRIEF_NEWS_TOPICS] = if (topics.isEmpty()) setOf("TOP") else topics
        }
    }

    suspend fun setBriefNewsRegions(regions: Set<String>) {
        context.orbitDataStore.edit {
            it[Keys.BRIEF_NEWS_REGIONS] = if (regions.isEmpty()) setOf("IN") else regions
        }
    }

    suspend fun addCustomFocusTag(tag: String) {
        val trimmed = tag.trim()
        if (trimmed.isEmpty()) return
        context.orbitDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_FOCUS_TAGS] ?: setOf("Deep Work", "Writing", "Study", "Reading")
            prefs[Keys.CUSTOM_FOCUS_TAGS] = current + trimmed
        }
    }

    suspend fun removeCustomFocusTag(tag: String) {
        context.orbitDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_FOCUS_TAGS] ?: setOf("Deep Work", "Writing", "Study", "Reading")
            val updated = current - tag
            if (updated.isNotEmpty()) {
                prefs[Keys.CUSTOM_FOCUS_TAGS] = updated
            }
        }
    }

    suspend fun toggleDistractingPackage(packageName: String) {
        context.orbitDataStore.edit { prefs ->
            val current = prefs[Keys.DISTRACTING_PACKAGES] ?: emptySet()
            prefs[Keys.DISTRACTING_PACKAGES] = if (packageName in current) {
                current - packageName
            } else {
                current + packageName
            }
        }
    }

    suspend fun setCustomBackdropPath(path: String?) {
        context.orbitDataStore.edit { prefs ->
            if (path.isNullOrBlank()) prefs.remove(Keys.CUSTOM_BACKDROP_PATH)
            else prefs[Keys.CUSTOM_BACKDROP_PATH] = path
        }
    }

    suspend fun setPureOledDark(enabled: Boolean) {
        context.orbitDataStore.edit { it[Keys.PURE_OLED_DARK] = enabled }
    }

    suspend fun setUserWeightKg(weightKg: Float) {
        context.orbitDataStore.edit { it[Keys.USER_WEIGHT_KG] = weightKg.coerceIn(25f, 250f) }
    }

    suspend fun setUserHeightCm(heightCm: Float) {
        context.orbitDataStore.edit { it[Keys.USER_HEIGHT_CM] = heightCm.coerceIn(100f, 240f) }
    }
}
