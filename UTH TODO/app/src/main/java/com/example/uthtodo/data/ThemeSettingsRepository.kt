package com.example.uthtodo.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ThemeColorPreset(
    val name: String,
    val color: Color,
    val softBg: Color
)

data class UiSettingsState(
    val selectedColorIndex: Int = 0,
    val isDarkMode: Boolean = false,
    val fontScale: Float = 1.0f,
    val notificationsEnabled: Boolean = true,
    val notificationSound: Boolean = true
)

interface ThemeSettingsRepository {
    val settings: StateFlow<UiSettingsState>
    val colorOptions: List<ThemeColorPreset>
    fun setColorIndex(index: Int)
    fun setDarkMode(enabled: Boolean)
    fun setFontScale(scale: Float)
    fun setNotificationsEnabled(enabled: Boolean)
    fun setNotificationSound(enabled: Boolean)
}

class SharedPreferencesThemeRepository(context: Context) : ThemeSettingsRepository {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override val colorOptions: List<ThemeColorPreset> = DEFAULT_COLOR_OPTIONS

    private val _settings = MutableStateFlow(loadFromPrefs())
    override val settings: StateFlow<UiSettingsState> = _settings.asStateFlow()

    private fun loadFromPrefs(): UiSettingsState {
        return UiSettingsState(
            selectedColorIndex = prefs.getInt(KEY_COLOR_INDEX, 0).coerceIn(0, colorOptions.lastIndex),
            isDarkMode = prefs.getBoolean(KEY_DARK_MODE, false),
            fontScale = prefs.getFloat(KEY_FONT_SCALE, 1.0f),
            notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true),
            notificationSound = prefs.getBoolean(KEY_NOTIFICATION_SOUND, true)
        )
    }

    override fun setColorIndex(index: Int) {
        val safeIndex = index.coerceIn(0, colorOptions.lastIndex)
        prefs.edit().putInt(KEY_COLOR_INDEX, safeIndex).apply()
        _settings.update { it.copy(selectedColorIndex = safeIndex) }
    }

    override fun setDarkMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
        _settings.update { it.copy(isDarkMode = enabled) }
    }

    override fun setFontScale(scale: Float) {
        prefs.edit().putFloat(KEY_FONT_SCALE, scale).apply()
        _settings.update { it.copy(fontScale = scale) }
    }

    override fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
        _settings.update { it.copy(notificationsEnabled = enabled) }
    }

    override fun setNotificationSound(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATION_SOUND, enabled).apply()
        _settings.update { it.copy(notificationSound = enabled) }
    }

    companion object {
        private const val PREFS_NAME = "uth_ui_settings"
        private const val KEY_COLOR_INDEX = "color_index"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_FONT_SCALE = "font_scale"
        private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        private const val KEY_NOTIFICATION_SOUND = "notification_sound"

        val DEFAULT_COLOR_OPTIONS = listOf(
            ThemeColorPreset("Xanh", Color(0xFF4362E5), Color(0xFFE8EDFD)),
            ThemeColorPreset("Tím", Color(0xFF7C3AED), Color(0xFFF3E8FF)),
            ThemeColorPreset("Ngọc", Color(0xFF0D9488), Color(0xFFCCFBF1)),
            ThemeColorPreset("Cam", Color(0xFFEA580C), Color(0xFFFFEDD5)),
            ThemeColorPreset("Hồng", Color(0xFFE11D48), Color(0xFFFFE4E6))
        )
    }
}
