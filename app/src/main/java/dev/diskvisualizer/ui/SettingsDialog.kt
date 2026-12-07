package dev.diskvisualizer.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.BorderOuter
import androidx.compose.material.icons.outlined.Gradient
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.Settings

@Composable
fun SettingsDialog(settings: Settings, onDismiss: () -> Unit) {
    val rows = buildList {
        add(Row(Icons.Outlined.Gradient, "Cushion shading", "Shade treemap tiles so nested folders stand out", settings.cushion, settings::updateCushion))
        add(Row(Icons.Outlined.BorderOuter, "Folder borders", "Outline the main folders of the current view", settings.folderBorders, settings::updateFolderBorders))
        if (Build.VERSION.SDK_INT >= 31) {
            add(Row(Icons.Outlined.Palette, "Dynamic color", "Use colors from your wallpaper", settings.dynamicColor, settings::updateDynamicColor))
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            // Expressive grouped list: rounded outer corners, tight inner ones.
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                rows.forEachIndexed { i, row ->
                    val big = 20.dp
                    val small = 4.dp
                    val shape = RoundedCornerShape(
                        topStart = if (i == 0) big else small,
                        topEnd = if (i == 0) big else small,
                        bottomStart = if (i == rows.lastIndex) big else small,
                        bottomEnd = if (i == rows.lastIndex) big else small,
                    )
                    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                        ListItem(
                            leadingContent = { Icon(row.icon, null, tint = MaterialTheme.colorScheme.primary) },
                            headlineContent = { Text(row.title) },
                            supportingContent = { Text(row.summary) },
                            trailingContent = {
                                Switch(
                                    row.checked,
                                    row.onChange,
                                    Modifier.testTag("setting:${row.title}"),
                                    thumbContent = if (row.checked) {
                                        { Icon(Icons.Filled.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
                                    } else null,
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

private class Row(
    val icon: ImageVector,
    val title: String,
    val summary: String,
    val checked: Boolean,
    val onChange: (Boolean) -> Unit,
)
