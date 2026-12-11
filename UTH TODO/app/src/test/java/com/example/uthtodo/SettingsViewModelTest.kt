package com.example.uthtodo

import com.example.uthtodo.data.SharedPreferencesThemeRepository
import com.example.uthtodo.data.ThemeColorPreset
import com.example.uthtodo.data.ThemeSettingsRepository
import com.example.uthtodo.data.UiSettingsState
import com.example.uthtodo.viewmodel.SettingsViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsViewModelTest {

    private class FakeThemeRepository : ThemeSettingsRepository {
        override val colorOptions: List<ThemeColorPreset> =
            SharedPreferencesThemeRepository.DEFAULT_COLOR_OPTIONS
        private val _settings = MutableStateFlow(UiSettingsState())
        override val settings: StateFlow<UiSettingsState> = _settings.asStateFlow()

        override fun setColorIndex(index: Int) {
            _settings.update { it.copy(selectedColorIndex = index.coerceIn(0, colorOptions.lastIndex)) }
        }

        override fun setDarkMode(enabled: Boolean) {
            _settings.update { it.copy(isDarkMode = enabled) }
        }

        override fun setFontScale(scale: Float) {
            _settings.update { it.copy(fontScale = scale) }
        }

        override fun setNotificationsEnabled(enabled: Boolean) {
            _settings.update { it.copy(notificationsEnabled = enabled) }
        }

        override fun setNotificationSound(enabled: Boolean) {
            _settings.update { it.copy(notificationSound = enabled) }
        }
    }

    @Test
    fun selectingColorAndDarkModeUpdatesUiState() {
        val repo = FakeThemeRepository()
        val viewModel = SettingsViewModel(repo)

        viewModel.selectColor(2)
        viewModel.setDarkMode(true)
        viewModel.setFontScale(1.15f)

        assertEquals(2, viewModel.uiState.value.selectedColorIndex)
        assertTrue(viewModel.uiState.value.isDarkMode)
        assertEquals(1.15f, viewModel.uiState.value.fontScale, 0.001f)
    }
}
