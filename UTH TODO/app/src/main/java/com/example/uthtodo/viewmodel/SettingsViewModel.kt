package com.example.uthtodo.viewmodel

import androidx.lifecycle.ViewModel
import com.example.uthtodo.data.TaskGraph
import com.example.uthtodo.data.ThemeColorPreset
import com.example.uthtodo.data.ThemeSettingsRepository
import com.example.uthtodo.data.UiSettingsState
import com.example.uthtodo.ui.theme.AppUiSettings
import kotlinx.coroutines.flow.StateFlow

class SettingsViewModel(
    private val themeRepository: ThemeSettingsRepository = TaskGraph.themeRepository
) : ViewModel() {

    val uiState: StateFlow<UiSettingsState> = themeRepository.settings
    val colorOptions: List<ThemeColorPreset> = themeRepository.colorOptions

    fun selectColor(index: Int) {
        themeRepository.setColorIndex(index)
        AppUiSettings.syncFromState(themeRepository.settings.value)
    }

    fun setDarkMode(enabled: Boolean) {
        themeRepository.setDarkMode(enabled)
        AppUiSettings.syncFromState(themeRepository.settings.value)
    }

    fun setFontScale(scale: Float) {
        themeRepository.setFontScale(scale)
        AppUiSettings.syncFromState(themeRepository.settings.value)
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        themeRepository.setNotificationsEnabled(enabled)
        AppUiSettings.syncFromState(themeRepository.settings.value)
    }

    fun setNotificationSound(enabled: Boolean) {
        themeRepository.setNotificationSound(enabled)
        AppUiSettings.syncFromState(themeRepository.settings.value)
    }
}
