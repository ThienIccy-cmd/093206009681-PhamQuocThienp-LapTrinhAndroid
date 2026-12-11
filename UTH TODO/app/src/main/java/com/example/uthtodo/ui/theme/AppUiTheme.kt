package com.example.uthtodo.ui.theme

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

import com.example.uthtodo.data.SharedPreferencesThemeRepository
import com.example.uthtodo.data.UiSettingsState

data class ThemeColorOption(
    val name: String,
    val color: Color,
    val softBg: Color
)

object AppUiSettings {
    private const val PREFS = "uth_ui_settings"
    private var loaded = false

    val colorOptions = SharedPreferencesThemeRepository.DEFAULT_COLOR_OPTIONS.map {
        ThemeColorOption(it.name, it.color, it.softBg)
    }

    val selectedColorIndex = mutableIntStateOf(0)
    val isDarkMode = mutableStateOf(false)
    val fontScale = mutableFloatStateOf(1.0f) // 0.9f = Nhỏ, 1.0f = Vừa, 1.15f = Lớn
    val notificationsEnabled = mutableStateOf(true)
    val notificationSound = mutableStateOf(true)

    val currentAccent: Color
        get() = colorOptions.getOrElse(selectedColorIndex.intValue) { colorOptions.first() }.color

    val currentSoftBg: Color
        get() = colorOptions.getOrElse(selectedColorIndex.intValue) { colorOptions.first() }.softBg

    fun syncFromState(state: UiSettingsState) {
        loaded = true
        selectedColorIndex.intValue = state.selectedColorIndex.coerceIn(0, colorOptions.lastIndex)
        isDarkMode.value = state.isDarkMode
        fontScale.floatValue = state.fontScale
        notificationsEnabled.value = state.notificationsEnabled
        notificationSound.value = state.notificationSound
    }

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        selectedColorIndex.intValue = prefs.getInt("color_index", 0).coerceIn(0, colorOptions.lastIndex)
        isDarkMode.value = prefs.getBoolean("dark_mode", false)
        fontScale.floatValue = prefs.getFloat("font_scale", 1.0f)
        notificationsEnabled.value = prefs.getBoolean("notifications_enabled", true)
        notificationSound.value = prefs.getBoolean("notification_sound", true)
    }

    fun setColorIndex(context: Context, index: Int) {
        selectedColorIndex.intValue = index
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("color_index", index).apply()
    }

    fun setDarkMode(context: Context, dark: Boolean) {
        isDarkMode.value = dark
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("dark_mode", dark).apply()
    }

    fun setFontScale(context: Context, scale: Float) {
        fontScale.floatValue = scale
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putFloat("font_scale", scale).apply()
    }

    fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        notificationsEnabled.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("notifications_enabled", enabled).apply()
    }

    fun setNotificationSound(context: Context, enabled: Boolean) {
        notificationSound.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("notification_sound", enabled).apply()
    }
}

@Composable
fun EX1_W4Theme(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        AppUiSettings.ensureLoaded(context)
    }

    val accent = AppUiSettings.currentAccent
    val dark = AppUiSettings.isDarkMode.value
    val scale = AppUiSettings.fontScale.floatValue

    val colorScheme = if (dark) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            background = Color(0xFF0F172A),
            onBackground = Color(0xFFF8FAFC),
            surface = Color(0xFF1E293B),
            onSurface = Color(0xFFF8FAFC)
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            background = Color.White,
            onBackground = TextTitle,
            surface = Color.White,
            onSurface = TextTitle
        )
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = baseDensity.fontScale * scale
    )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
                content = content
            )
        }
    }
}
