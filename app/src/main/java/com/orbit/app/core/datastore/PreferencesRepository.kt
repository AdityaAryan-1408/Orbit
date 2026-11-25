package com.orbit.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.orbitDataStore: DataStore<Preferences> by preferencesDataStore(name = "orbit_settings")

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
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
                briefPeriodHours = prefs[Keys.BRIEF_PERIOD_HOURS] ?: 12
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
}
