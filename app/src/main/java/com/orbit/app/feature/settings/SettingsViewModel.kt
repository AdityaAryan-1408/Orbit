package com.orbit.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.datastore.AccentSwatch
import com.orbit.app.core.datastore.AppearanceSettings
import com.orbit.app.core.datastore.GlassTierPreference
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.core.datastore.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    val appearanceSettings: StateFlow<AppearanceSettings> =
        preferencesRepository.appearanceSettings.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppearanceSettings()
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setAccentPreset(swatch: AccentSwatch) {
        viewModelScope.launch { preferencesRepository.setAccentPreset(swatch) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setUseDynamicColor(enabled) }
    }

    fun setGlassTierPreference(preference: GlassTierPreference) {
        viewModelScope.launch { preferencesRepository.setGlassTierPreference(preference) }
    }

    fun setReduceTransparency(reduce: Boolean) {
        viewModelScope.launch { preferencesRepository.setReduceTransparency(reduce) }
    }
}
