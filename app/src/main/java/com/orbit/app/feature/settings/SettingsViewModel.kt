package com.orbit.app.feature.settings

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.ai.GroqAiProvider
import com.orbit.app.core.backup.OrbitBackupManager
import com.orbit.app.core.datastore.AccentSwatch
import com.orbit.app.core.datastore.AppearanceSettings
import com.orbit.app.core.datastore.GlassTierPreference
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.core.datastore.ThemeMode
import com.orbit.app.widget.NextRemindersWidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val widgetUpdater: NextRemindersWidgetUpdater,
    private val backupManager: OrbitBackupManager,
    private val groqAiProvider: GroqAiProvider
) : ViewModel() {

    private val _backupMessage = MutableStateFlow<String?>(null)
    val backupMessage: StateFlow<String?> = _backupMessage.asStateFlow()

    private val _groqTestMessage = MutableStateFlow<String?>(null)
    val groqTestMessage: StateFlow<String?> = _groqTestMessage.asStateFlow()

    val appearanceSettings: StateFlow<AppearanceSettings> =
        preferencesRepository.appearanceSettings.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppearanceSettings()
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
            widgetUpdater.requestUpdate()
        }
    }

    fun setAccentPreset(swatch: AccentSwatch) {
        viewModelScope.launch {
            preferencesRepository.setAccentPreset(swatch)
            widgetUpdater.requestUpdate()
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setUseDynamicColor(enabled)
            widgetUpdater.requestUpdate()
        }
    }

    fun setCustomAccentColor(argb: Long) {
        viewModelScope.launch {
            preferencesRepository.setCustomAccent(argb)
            widgetUpdater.requestUpdate()
        }
    }

    fun setPureOledDark(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setPureOledDark(enabled)
            widgetUpdater.requestUpdate()
        }
    }

    fun syncAccentFromSystemWallpaper() {
        viewModelScope.launch {
            val colors = WallpaperManager.getInstance(context)
                .getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            val primaryInt = colors?.primaryColor?.toArgb()
            if (primaryInt != null) {
                preferencesRepository.setCustomAccent(primaryInt.toLong() and 0xFFFFFFFFL)
                widgetUpdater.requestUpdate()
            }
        }
    }

    fun importBackdropWallpaper(uri: Uri) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val outFile = File(context.filesDir, "orbit_backdrop.jpg")
                    val bmp = context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it)
                    } ?: return@runCatching null
                    val maxDim = 1440
                    val scale = minOf(1f, maxDim.toFloat() / maxOf(bmp.width, bmp.height).coerceAtLeast(1))
                    val scaled = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            bmp,
                            (bmp.width * scale).toInt().coerceAtLeast(1),
                            (bmp.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else bmp
                    FileOutputStream(outFile).use { fos ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                    }
                    if (scaled !== bmp) scaled.recycle()
                    bmp.recycle()
                    outFile.absolutePath
                }.getOrNull()
            }
            if (savedPath != null) {
                preferencesRepository.setCustomBackdropPath(savedPath)
            }
        }
    }

    fun clearBackdropWallpaper() {
        viewModelScope.launch {
            runCatching { File(context.filesDir, "orbit_backdrop.jpg").delete() }
            preferencesRepository.setCustomBackdropPath(null)
        }
    }

    fun setGlassTierPreference(preference: GlassTierPreference) {
        viewModelScope.launch { preferencesRepository.setGlassTierPreference(preference) }
    }

    fun setReduceTransparency(reduce: Boolean) {
        viewModelScope.launch { preferencesRepository.setReduceTransparency(reduce) }
    }

    fun setNotificationRetentionDays(days: Int) {
        viewModelScope.launch { preferencesRepository.setNotificationRetentionDays(days) }
    }

    fun setAiCloudEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAiCloudEnabled(enabled) }
    }

    fun saveGroqApiKey(key: String) {
        viewModelScope.launch {
            preferencesRepository.setGroqApiKey(key)
            if (key.isNotBlank()) {
                preferencesRepository.setAiCloudEnabled(true)
                _groqTestMessage.value = "Key saved & Groq Cloud AI enabled"
            } else {
                _groqTestMessage.value = "Groq API key cleared"
            }
        }
    }

    fun testGroqApiKey() {
        viewModelScope.launch {
            _groqTestMessage.value = "Testing Groq connection..."
            val key = preferencesRepository.getDecryptedGroqApiKey()
            if (key.isBlank()) {
                _groqTestMessage.value = "No saved API key found"
                return@launch
            }
            groqAiProvider.testKey(key)
                .onSuccess { msg -> _groqTestMessage.value = msg }
                .onFailure { err -> _groqTestMessage.value = "Failed: ${err.message}" }
        }
    }

    suspend fun exportBackupJson(): String = backupManager.exportJson()

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            runCatching { backupManager.importJson(rawJson) }
                .onSuccess { count ->
                    _backupMessage.value = "Restored settings & $count reminders"
                }
                .onFailure {
                    _backupMessage.value = "Import failed: invalid backup file"
                }
        }
    }

    fun clearBackupMessage() {
        _backupMessage.value = null
    }
}
