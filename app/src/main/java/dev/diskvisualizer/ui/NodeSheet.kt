package dev.diskvisualizer.ui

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import dev.diskvisualizer.model.Node
import dev.diskvisualizer.model.formatCount
import dev.diskvisualizer.model.formatFiles
import dev.diskvisualizer.model.formatFolders
import dev.diskvisualizer.model.formatPercent
import dev.diskvisualizer.model.formatSize
import java.text.DateFormat
import java.util.Date

/** Details and actions for one file or folder. */
@OptIn(ExperimentalMaterial3Api::class)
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
        Column(Modifier.navigationBarsPadding().padding(bottom = 8.dp)) {
            Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(iconFor(node), null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(node.name, style = MaterialTheme.typography.titleLarge, maxLines = 2)
                    Text(
                        node.path,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(
                Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Detail("Size", "${formatSize(node.size)} (${formatCount(node.size)} bytes)")
                Detail("On disk", formatSize(node.allocated))
                node.parent?.let { Detail("Share of ${it.name}", formatPercent(node.size, it.size)) }
                if (node.isDirectory) {
                    Detail("Contains", "${formatFiles(node.fileCount)}, ${formatFolders(node.folderCount)}")
                }
                if (node.modified > 0) {
                    Detail("Modified", DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(node.modified)))
                }
                if (node.unreadable) Detail("Access", "This folder could not be read")
            }
            HorizontalDivider()
            if (node.isDirectory) {
                Action(Icons.Filled.ZoomIn, "Show in treemap") { onZoom(node); onDismiss() }
                Action(Icons.Filled.AccountTree, "Show in tree") { onReveal(node); onDismiss() }
                Action(Icons.Filled.Refresh, "Rescan folder") { onRefresh(node); onDismiss() }
            } else {
                Action(Icons.AutoMirrored.Filled.OpenInNew, "Open") { openFile(context, node) }
                Action(Icons.Filled.Share, "Share") { shareFile(context, node) }
                Action(Icons.Filled.ZoomIn, "Show in treemap") { onZoom(node); onDismiss() }
                Action(Icons.Filled.AccountTree, "Show in tree") { onReveal(node); onDismiss() }
            }
            Action(Icons.Filled.ContentCopy, "Copy path") { copyPath(context, node) }
            if (node.parent != null) {
                Action(Icons.Filled.Delete, if (node.isDirectory) "Delete folder" else "Delete file", MaterialTheme.colorScheme.error) {
                    confirmDelete = true
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Filled.Delete, null) },
            title = { Text("Delete ${node.name}?") },
            text = {
                Text(
                    if (node.isDirectory) {
                        "${formatFiles(node.fileCount)} and ${formatFolders(node.folderCount)} " +
                            "(${formatSize(node.size)}) will be permanently deleted."
                    } else {
                        "${formatSize(node.size)} will be permanently deleted."
                    } + " This can't be undone.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(node)
                    onDismiss()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Detail(label: String, value: String) {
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

@Composable
private fun Action(icon: ImageVector, label: String, tint: Color = Color.Unspecified, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label, color = tint) },
        leadingContent = { Icon(icon, null, tint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else tint) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    )
}
