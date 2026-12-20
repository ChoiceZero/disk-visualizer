package dev.diskvisualizer.ui

import dev.diskvisualizer.LANGUAGES

import androidx.compose.material3.OutlinedTextField

import androidx.compose.material3.MenuDefaults

import androidx.compose.material3.ExposedDropdownMenuDefaults

import androidx.compose.material3.ExposedDropdownMenuBox

import androidx.compose.material3.ExposedDropdownMenuAnchorType

import androidx.compose.material3.ExperimentalMaterial3Api

import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.SelectableDropdownMenuItem

import androidx.compose.material.icons.outlined.Translate

import androidx.compose.runtime.setValue

import androidx.compose.runtime.remember

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.getValue

import androidx.compose.ui.platform.LocalContext

import android.content.ContextWrapper

import android.content.Context

import android.app.Activity

import dev.diskvisualizer.R

import androidx.compose.ui.res.stringResource

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.BorderOuter
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Gradient
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.Settings
import dev.diskvisualizer.ThemeMode
import dev.diskvisualizer.ThemePalette

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsDialog(settings: Settings, onDismiss: () -> Unit) {
    val rows = listOf(
        ToggleRow(
            Icons.Outlined.Gradient,
            stringResource(R.string.cushion_shading),
            stringResource(R.string.cushion_shading_summary),
            settings.cushion,
            settings::updateCushion,
        ),
        ToggleRow(
            Icons.Outlined.BorderOuter,
            stringResource(R.string.folder_borders),
            stringResource(R.string.folder_borders_summary),
            settings.folderBorders,
            settings::updateFolderBorders,
        ),
    )
    val activity = LocalContext.current.findActivity()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DialogLabel(stringResource(R.string.settings_theme))
                ThemeModePicker(settings.themeMode, settings::updateThemeMode)
                DialogLabel(stringResource(R.string.settings_colors))
                // Without wallpaper colors the Wallpaper choice shows the default palette.
                val palette = settings.palette.takeIf { it != ThemePalette.Wallpaper || wallpaperColorsAvailable } ?: ThemePalette.Default
                PalettePicker(palette, isDark(settings.themeMode), settings::updatePalette)
                DialogLabel(stringResource(R.string.settings_language))
                LanguagePicker(settings.language) { tag ->
                    settings.updateLanguage(tag)
                    // The strings are read when an activity starts: restart it to apply the new language.
                    activity?.recreate()
                }
                DialogLabel(stringResource(R.string.settings_treemap))
                // Expressive grouped list: rounded outer corners, tight inner ones.
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    rows.forEachIndexed { i, row ->
                        SegmentedListItem(
                            checked = row.checked,
                            onCheckedChange = row.onChange,
                            shapes = ListItemDefaults.segmentedShapes(i, rows.size),
                            colors = groupColors(MaterialTheme.colorScheme.surfaceContainerHighest),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("setting:${row.title}"),
                            leadingContent = { Icon(row.icon, null, tint = MaterialTheme.colorScheme.primary) },
                            supportingContent = { Text(row.summary) },
                            trailingContent = {
                                Switch(
                                    checked = row.checked,
                                    onCheckedChange = null,
                                    thumbContent = if (row.checked) {
                                        { Icon(Icons.Filled.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
                                    } else null,
                                )
                            },
                        ) { Text(row.title) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}

@Composable
private fun DialogLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp),
    )
}

/** System, Light and Dark as a connected button group. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemeModePicker(mode: ThemeMode, onPick: (ThemeMode) -> Unit) {
    val modes = ThemeMode.entries
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        modes.forEachIndexed { i, m ->
            val label = stringResource(m.label)
            val themeDescription = stringResource(R.string.theme_content_description, label)
            ToggleButton(
                checked = m == mode,
                onCheckedChange = { onPick(m) },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).semantics { contentDescription = themeDescription }.testTag("mode:${m.name}"),
            ) {
                Icon(
                    when (m) {
                        ThemeMode.System -> Icons.Outlined.BrightnessAuto
                        ThemeMode.Light -> Icons.Outlined.LightMode
                        ThemeMode.Dark -> Icons.Outlined.DarkMode
                    },
                    null,
                    Modifier.size(ToggleButtonDefaults.IconSize),
                )
                Spacer(Modifier.width(4.dp))
                Text(label, maxLines = 1)
            }
        }
    }
}

/** One round swatch per palette, showing its primary, secondary and tertiary colors. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PalettePicker(palette: ThemePalette, dark: Boolean, onPick: (ThemePalette) -> Unit) {
    val choices = ThemePalette.entries.filter { it != ThemePalette.Wallpaper || wallpaperColorsAvailable }
    // Three to a row: the nine palettes make an even grid.
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        maxItemsInEachRow = 3,
    ) {
        choices.forEach { p ->
            val selected = p == palette
            Column(
                Modifier
                    .width(72.dp)
                    .selectable(selected, role = Role.RadioButton) { onPick(p) }
                    .testTag("palette:${p.name}"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Swatch(p, dark, selected)
                Text(
                    stringResource(p.label),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/** The language dropdown: the device's own, then each translation under its own name. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LanguagePicker(tag: String, onPick: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val choices = listOf("" to stringResource(R.string.language_system)) + LANGUAGES
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = choices.first { it.first == tag }.second,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            leadingIcon = { Icon(Icons.Outlined.Translate, null) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).testTag("language"),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MenuDefaults.standaloneGroupShape,
            containerColor = MenuDefaults.groupStandardContainerColor,
        ) {
            choices.forEachIndexed { i, (code, name) ->
                val selected = code == tag
                SelectableDropdownMenuItem(
                    selected = selected,
                    onClick = {
                        expanded = false
                        if (!selected) onPick(code)
                    },
                    text = { Text(name) },
                    shapes = MenuDefaults.itemShape(i, choices.size),
                    colors = MenuDefaults.selectableItemColors(),
                    selectedLeadingIcon = { Icon(Icons.Filled.Check, null) },
                    modifier = Modifier.testTag("language:${code.ifEmpty { "system" }}"),
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun Swatch(palette: ThemePalette, dark: Boolean, selected: Boolean) {
    val scheme = colorSchemeFor(palette, dark)
    val ring = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    Box(
        Modifier.size(48.dp).border(ring, CircleShape).padding(if (selected) 6.dp else 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Primary on top, secondary and tertiary below, like the system's wallpaper color picker.
        Canvas(Modifier.matchParentSize()) {
            val d = size.minDimension
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            drawArc(scheme.primary, 180f, 180f, true, topLeft, Size(d, d))
            drawArc(scheme.secondaryContainer, 90f, 90f, true, topLeft, Size(d, d))
            drawArc(scheme.tertiary, 0f, 90f, true, topLeft, Size(d, d))
        }
        if (selected || palette == ThemePalette.Wallpaper) {
            Box(
                Modifier.size(22.dp).background(scheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (selected) Icons.Filled.Check else Icons.Outlined.Wallpaper,
                    null,
                    Modifier.size(14.dp),
                    tint = scheme.onPrimaryContainer,
                )
            }
        }
    }
}

private class ToggleRow(
    val icon: ImageVector,
    val title: String,
    val summary: String,
    val checked: Boolean,
    val onChange: (Boolean) -> Unit,
)
