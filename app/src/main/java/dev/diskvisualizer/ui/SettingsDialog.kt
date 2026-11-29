package dev.diskvisualizer.ui

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import dev.diskvisualizer.Settings

@Composable
fun SettingsDialog(settings: Settings, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column {
                ListItem(
                    headlineContent = { Text("Cushion shading") },
                    supportingContent = { Text("Shade treemap tiles so nested folders stand out") },
                    trailingContent = { Switch(settings.cushion, settings::updateCushion) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                if (Build.VERSION.SDK_INT >= 31) {
                    ListItem(
                        headlineContent = { Text("Dynamic color") },
                        supportingContent = { Text("Use colors from your wallpaper") },
                        trailingContent = { Switch(settings.dynamicColor, settings::updateDynamicColor) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
