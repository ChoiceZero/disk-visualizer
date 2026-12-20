package dev.diskvisualizer

import dev.diskvisualizer.R

import androidx.annotation.StringRes

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** Light or dark, or whatever the system uses. */
enum class ThemeMode(@StringRes val label: Int) {
    System(R.string.theme_system),
    Light(R.string.theme_light),
    Dark(R.string.theme_dark),
}

/** The colors of the app: the wallpaper's (Android 12+), the default violet, or one built from a seed color. */
enum class ThemePalette(@StringRes val label: Int, val seed: Long?) {
    Wallpaper(R.string.palette_wallpaper, null),
    Default(R.string.palette_violet, 0xFF6750A4),
    Blue(R.string.palette_blue, 0xFF1F6FD1),
    Teal(R.string.palette_teal, 0xFF00897B),
    Green(R.string.palette_green, 0xFF3B8132),
    Amber(R.string.palette_amber, 0xFFE08A00),
    Red(R.string.palette_red, 0xFFD0332B),
    Pink(R.string.palette_pink, 0xFFC2185B),
    Mono(R.string.palette_mono, 0xFF5F6368),
}

/** User preferences, persisted in SharedPreferences and observable from Compose. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var cushion by mutableStateOf(prefs.getBoolean(KEY_CUSHION, true))
        private set
    var folderBorders by mutableStateOf(prefs.getBoolean(KEY_FOLDER_BORDERS, true))
        private set
    var themeMode by mutableStateOf(
        prefs.getString(KEY_MODE, null)?.let { n -> ThemeMode.entries.firstOrNull { it.name == n } } ?: ThemeMode.System,
    )
        private set

    // Before palettes there was only a dynamic color switch: on means Wallpaper, off means Default.
    var palette by mutableStateOf(
        prefs.getString(KEY_PALETTE, null)?.let { n -> ThemePalette.entries.firstOrNull { it.name == n } }
            ?: if (prefs.getBoolean(KEY_DYNAMIC, true)) ThemePalette.Wallpaper else ThemePalette.Default,
    )
        private set

    /** Whether update checks offer pre-releases; null until the user picks, see [dev.diskvisualizer.update.includePrereleases]. */
    var prereleaseUpdates by mutableStateOf(
        if (prefs.contains(KEY_PRERELEASE_UPDATES)) prefs.getBoolean(KEY_PRERELEASE_UPDATES, false) else null,
    )
        private set

    /** A tag from [LANGUAGES], or empty to follow the device's language. */
    var language by mutableStateOf(prefs.getString(KEY_LANGUAGE, "").orEmpty().takeIf { tag -> LANGUAGES.any { it.first == tag } } ?: "")
        private set

    fun updateLanguage(value: String) {
        language = value
        prefs.edit { putString(KEY_LANGUAGE, value) }
    }

    fun updatePrereleaseUpdates(value: Boolean) {
        prereleaseUpdates = value
        prefs.edit { putBoolean(KEY_PRERELEASE_UPDATES, value) }
    }

    /** Whether the Apps views show a grid of tiles instead of rows. */
    var appsGrid by mutableStateOf(prefs.getBoolean(KEY_APPS_GRID, false))
        private set

    fun updateAppsGrid(value: Boolean) {
        appsGrid = value
        prefs.edit { putBoolean(KEY_APPS_GRID, value) }
    }

    fun updateFolderBorders(value: Boolean) {
        folderBorders = value
        prefs.edit { putBoolean(KEY_FOLDER_BORDERS, value) }
    }

    fun updateCushion(value: Boolean) {
        cushion = value
        prefs.edit { putBoolean(KEY_CUSHION, value) }
    }

    fun updateThemeMode(value: ThemeMode) {
        themeMode = value
        prefs.edit { putString(KEY_MODE, value.name) }
    }

    fun updatePalette(value: ThemePalette) {
        palette = value
        prefs.edit { putString(KEY_PALETTE, value.name) }
    }

    private companion object {
        const val KEY_APPS_GRID = "apps_grid"
        const val KEY_CUSHION = "cushion"
        const val KEY_DYNAMIC = "dynamic_color"
        const val KEY_LANGUAGE = "language"
        const val KEY_FOLDER_BORDERS = "folder_borders"
        const val KEY_MODE = "theme_mode"
        const val KEY_PALETTE = "theme_palette"
        const val KEY_PRERELEASE_UPDATES = "prerelease_updates"
    }
}
