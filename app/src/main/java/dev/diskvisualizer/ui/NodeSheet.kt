package dev.diskvisualizer.ui

import dev.diskvisualizer.R

import androidx.compose.ui.res.stringResource

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.model.Node
import dev.diskvisualizer.model.formatCount
import dev.diskvisualizer.model.formatFiles
import dev.diskvisualizer.model.formatFolders
import dev.diskvisualizer.model.formatPercent
import dev.diskvisualizer.model.formatSize
import java.text.DateFormat
import java.util.Date

/** Details and actions for one file or folder. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NodeSheet(
    node: Node,
    onDismiss: () -> Unit,
    onZoom: (Node) -> Unit,
    onReveal: (Node) -> Unit,
    onRefresh: (Node) -> Unit,
    onDelete: (Node) -> Unit,
) {
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ShapedIcon(
                    iconFor(node),
                    shape = if (node.isDirectory) MaterialShapes.Cookie9Sided else MaterialShapes.Square,
                    size = 56.dp,
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(node.name, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 2)
                    Text(
                        if (node.isVirtual) stringResource(R.string.reported_by_android) else node.path,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Detail(stringResource(R.string.detail_size), stringResource(R.string.size_with_bytes, formatSize(node.size), formatCount(node.size)))
                    Detail(stringResource(R.string.detail_on_disk), formatSize(node.allocated))
                    node.parent?.let { Detail(stringResource(R.string.detail_share_of, it.name), formatPercent(node.size, it.size)) }
                    if (node.isDirectory) {
                        Detail(stringResource(R.string.detail_contains), "${formatFiles(node.fileCount)}, ${formatFolders(node.folderCount)}")
                    }
                    if (node.modified > 0) {
                        Detail(stringResource(R.string.detail_modified), DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(node.modified)))
                    }
                    if (node.unreadable) Detail(stringResource(R.string.detail_access), stringResource(R.string.folder_unreadable_detail))
                }
            }
            // The two main actions as buttons, the rest as a grouped list.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (node.isDirectory || node.isVirtual) {
                    MainAction(Icons.Filled.ZoomIn, stringResource(R.string.action_treemap), filled = true, Modifier.weight(1f)) { onZoom(node); onDismiss() }
                    MainAction(Icons.Filled.AccountTree, stringResource(R.string.action_tree), filled = false, Modifier.weight(1f)) { onReveal(node); onDismiss() }
                } else {
                    MainAction(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.open), filled = true, Modifier.weight(1f)) { openFile(context, node) }
                    MainAction(Icons.Filled.Share, stringResource(R.string.share), filled = false, Modifier.weight(1f)) { shareFile(context, node) }
                }
            }
            val rescanFolder = stringResource(R.string.rescan_folder)
            val showInTreemap = stringResource(R.string.show_in_treemap)
            val showInTree = stringResource(R.string.show_in_tree)
            val copyPathLabel = stringResource(R.string.copy_path)
            val actions = buildList<Triple<ImageVector, String, () -> Unit>> {
                // The folder of installed apps has no real path (each app opens its own sheet instead).
                if (node.isVirtual) return@buildList
                if (node.isDirectory) {
                    add(Triple(Icons.Filled.Refresh, rescanFolder) { onRefresh(node); onDismiss() })
                } else {
                    add(Triple(Icons.Filled.ZoomIn, showInTreemap) { onZoom(node); onDismiss() })
                    add(Triple(Icons.Filled.AccountTree, showInTree) { onReveal(node); onDismiss() })
                }
                add(Triple(Icons.Filled.ContentCopy, copyPathLabel) { copyPath(context, node) })
            }
            val deletable = node.parent != null && !node.isVirtual
            val count = actions.size + if (deletable) 1 else 0
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                actions.forEachIndexed { i, (icon, label, onClick) ->
                    SegmentedListItem(
                        onClick = onClick,
                        shapes = ListItemDefaults.segmentedShapes(i, count),
                        colors = groupColors(),
                        leadingContent = { Icon(icon, null) },
                    ) { Text(label) }
                }
                if (deletable) {
                    SegmentedListItem(
                        onClick = { confirmDelete = true },
                        shapes = ListItemDefaults.segmentedShapes(count - 1, count),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            leadingContentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        leadingContent = { Icon(Icons.Filled.Delete, null) },
                    ) { Text(stringResource(if (node.isDirectory) R.string.delete_folder else R.string.delete_file)) }
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Filled.Delete, null) },
            title = { Text(stringResource(R.string.delete_title, node.name)) },
            text = {
                Text(
                    if (node.isDirectory) {
                        stringResource(R.string.delete_body_folder, formatFiles(node.fileCount), formatFolders(node.folderCount), formatSize(node.size))
                    } else {
                        stringResource(R.string.delete_body_file, formatSize(node.size))
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(node)
                    onDismiss()
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
internal fun Detail(label: String, value: String) {
    Row {
        Text(
            label,
            Modifier.width(120.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MainAction(icon: ImageVector, label: String, filled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val content = @Composable {
        Icon(icon, null, Modifier.size(ButtonDefaults.MediumIconSize))
        Spacer(Modifier.width(ButtonDefaults.MediumIconSpacing))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
    val m = modifier.heightIn(min = ButtonDefaults.MediumContainerHeight)
    if (filled) {
        Button(onClick = onClick, modifier = m, shapes = ButtonDefaults.shapes(), contentPadding = ButtonDefaults.MediumContentPadding) { content() }
    } else {
        FilledTonalButton(onClick = onClick, modifier = m, shapes = ButtonDefaults.shapes(), contentPadding = ButtonDefaults.MediumContentPadding) { content() }
    }
}
