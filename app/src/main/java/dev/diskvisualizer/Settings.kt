package dev.diskvisualizer

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** User preferences, persisted in SharedPreferences and observable from Compose. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var cushion by mutableStateOf(prefs.getBoolean(KEY_CUSHION, true))
        private set
    var dynamicColor by mutableStateOf(prefs.getBoolean(KEY_DYNAMIC, true))
        private set
    var folderBorders by mutableStateOf(prefs.getBoolean(KEY_FOLDER_BORDERS, true))
        private set

    fun updateFolderBorders(value: Boolean) {
        folderBorders = value
        prefs.edit { putBoolean(KEY_FOLDER_BORDERS, value) }
    }

    fun updateCushion(value: Boolean) {
        cushion = value
        prefs.edit { putBoolean(KEY_CUSHION, value) }
    }

    fun updateDynamicColor(value: Boolean) {
        dynamicColor = value
        prefs.edit { putBoolean(KEY_DYNAMIC, value) }
    }

    private companion object {
        const val KEY_CUSHION = "cushion"
        const val KEY_DYNAMIC = "dynamic_color"
        const val KEY_FOLDER_BORDERS = "folder_borders"
    }
}
