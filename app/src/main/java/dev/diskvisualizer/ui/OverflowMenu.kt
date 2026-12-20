package dev.diskvisualizer.ui

import dev.diskvisualizer.R

import androidx.compose.ui.res.stringResource

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag

class MenuEntry(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** The app bar's "More" button and its Material 3 menu: rounded groups of items, separated by a gap. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OverflowMenu(groups: List<List<MenuEntry>>) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, Modifier.testTag("more")) { Icon(Icons.Filled.MoreVert, stringResource(R.string.more_options)) }
        DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
            groups.forEachIndexed { g, entries ->
                if (g > 0) Spacer(Modifier.height(MenuDefaults.GroupSpacing))
                DropdownMenuGroup(shapes = MenuDefaults.groupShape(g, groups.size)) {
                    entries.forEachIndexed { i, entry ->
                        DropdownMenuItem(
                            onClick = { open = false; entry.onClick() },
                            text = { Text(entry.label) },
                            shape = MenuDefaults.itemShape(i, entries.size).shape,
                            leadingIcon = { Icon(entry.icon, null) },
                        )
                    }
                }
            }
        }
    }
}
