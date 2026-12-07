package dev.diskvisualizer.ui

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.model.formatSize
import dev.diskvisualizer.scan.Entry
import dev.diskvisualizer.scan.Volume
import dev.diskvisualizer.scan.Volumes
import dev.diskvisualizer.shizuku.ShizukuState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    volumes: List<Volume>,
    hasPermission: Boolean,
    hasResults: Boolean,
    shizuku: ShizukuState,
    shizukuFolders: List<Volume>,
    listFolder: (String) -> List<Entry>?,
    onRequestPermission: () -> Unit,
    onRequestShizuku: () -> Unit,
    onScan: (Volume) -> Unit,
    onOpenResults: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var picking by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Disk Visualizer") },
                actions = {
                    OverflowMenu(
                        listOf(
                            listOf(
                                MenuEntry("Settings", Icons.Filled.Settings, onOpenSettings),
                                MenuEntry("About", Icons.Outlined.Info, onOpenAbout),
                            ),
                        ),
                    )
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!hasPermission) {
                item { PermissionCard(onRequestPermission) }
            }
            if (hasResults) {
                item {
                    FilledTonalButton(onClick = onOpenResults, Modifier.fillMaxWidth()) {
                        Text("Back to scan results")
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp))
                    }
                }
            }
            item {
                Text(
                    "Storage",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                )
            }
            items(volumes, key = { it.path }) { v ->
                VolumeCard(v, enabled = hasPermission, onScan = { onScan(v) })
            }
            // Every volume and Shizuku folder in one tree and treemap.
            if (volumes.size + shizukuFolders.size > 1) {
                item {
                    OutlinedCard(
                        onClick = { onScan(Volumes.everything(volumes + shizukuFolders)) },
                        enabled = hasPermission,
                        modifier = Modifier.fillMaxWidth().testTag("scan-everything"),
                    ) {
                        ListItem(
                            headlineContent = { Text("Scan everything") },
                            supportingContent = {
                                Text(
                                    if (shizukuFolders.isEmpty()) "All storage volumes in one scan"
                                    else "All storage volumes and Shizuku folders in one scan",
                                )
                            },
                            leadingContent = { Icon(Icons.Filled.AccountTree, null) },
                        )
                    }
                }
            }
            item {
                OutlinedCard(
                    onClick = { picking = true },
                    enabled = hasPermission,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ListItem(
                        headlineContent = { Text("Scan a folder") },
                        supportingContent = { Text("Measure a single folder instead of a whole volume") },
                        leadingContent = { Icon(Icons.Filled.FolderOpen, null) },
                    )
                }
            }
            // Before Android 11 the storage permission already covers Android/data and Android/obb.
            if (Build.VERSION.SDK_INT >= 30) {
                item { ShizukuCard(shizuku, onRequestShizuku) }
                if (shizuku == ShizukuState.Ready && shizukuFolders.isNotEmpty()) {
                    item {
                        Text(
                            "Through Shizuku",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                        )
                    }
                    items(shizukuFolders, key = { "shizuku:" + it.path }) { f ->
                        FolderCard(f, onScan = { onScan(f) })
                    }
                }
            }
        }
    }
    if (picking) {
        val start = volumes.firstOrNull()?.path ?: "/storage/emulated/0"
        FolderPickerDialog(
            start = start,
            // With Shizuku the picker may leave the volume too: system partitions are readable.
            canLeaveStart = shizuku == ShizukuState.Ready,
            list = listFolder,
            onDismiss = { picking = false },
            onPick = { dir ->
                picking = false
                Volumes.statVolume(dir.name.ifEmpty { dir.path }, dir, removable = false, isWholeVolume = false)?.let(onScan)
            },
        )
    }
}

@Composable
private fun PermissionCard(onRequest: () -> Unit) {
    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Storage access needed",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                "To measure every folder, Disk Visualizer needs permission to read all files. " +
                    "Nothing leaves your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Button(onClick = onRequest, Modifier.testTag("grant")) { Text("Allow access") }
        }
    }
}

@Composable
private fun ShizukuCard(state: ShizukuState, onRequest: () -> Unit) {
    val (title, detail) = when (state) {
        ShizukuState.Ready -> "Shizuku connected" to "Scans include Android/data and Android/obb"
        ShizukuState.Connecting -> "Connecting to Shizuku…" to "Scans include Android/data and Android/obb once connected"
        ShizukuState.NeedsPermission -> "Scan Android/data and Android/obb" to
            "Shizuku is running. Allow Disk Visualizer to use it to read the folders Android hides from apps."
        ShizukuState.Denied -> "Shizuku permission denied" to
            "Allow Disk Visualizer in the Shizuku app to scan Android/data and Android/obb."
        ShizukuState.Unavailable -> "Scan Android/data and Android/obb" to
            "Start Shizuku and Disk Visualizer can read the folders Android hides from apps."
    }
    OutlinedCard(Modifier.fillMaxWidth().testTag("shizuku")) {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(detail) },
            leadingContent = {
                Icon(
                    if (state == ShizukuState.Ready) Icons.Filled.VerifiedUser else Icons.Filled.AdminPanelSettings,
                    null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            trailingContent = if (state == ShizukuState.NeedsPermission) {
                { Button(onClick = onRequest, Modifier.testTag("shizuku-allow")) { Text("Allow") } }
            } else {
                null
            },
        )
    }
}

@Composable
private fun FolderCard(folder: Volume, onScan: () -> Unit) {
    OutlinedCard(onClick = onScan, modifier = Modifier.fillMaxWidth().testTag("shizuku-folder")) {
        ListItem(
            headlineContent = { Text(folder.label) },
            supportingContent = {
                Text(folder.path, maxLines = 1, overflow = TextOverflow.StartEllipsis)
            },
            leadingContent = { Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary) },
            trailingContent = { TextButton(onClick = onScan) { Text("Scan") } },
        )
    }
}

@Composable
private fun VolumeCard(v: Volume, enabled: Boolean, onScan: () -> Unit) {
    Card(onClick = onScan, enabled = enabled, modifier = Modifier.fillMaxWidth().testTag("volume")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (v.removable) Icons.Filled.SdCard else Icons.Filled.PhoneAndroid,
                    null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(v.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        v.path,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(onClick = onScan, enabled = enabled) { Text("Scan") }
            }
            val used = if (v.totalBytes > 0) v.usedBytes.toFloat() / v.totalBytes else 0f
            LinearProgressIndicator(
                progress = { used },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                drawStopIndicator = {},
            )
            Text(
                "${formatSize(v.usedBytes)} used of ${formatSize(v.totalBytes)} · ${formatSize(v.freeBytes)} free",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FolderPickerDialog(
    start: String,
    canLeaveStart: Boolean,
    list: (String) -> List<Entry>?,
    onDismiss: () -> Unit,
    onPick: (File) -> Unit,
) {
    var dir by remember { mutableStateOf(File(start)) }

    // Listed through the Shizuku-aware lister, off the main thread: Android/data is readable that way.
    // Null while loading.
    var listing by remember { mutableStateOf<Pair<List<File>, Boolean>?>(null) }
    LaunchedEffect(dir) {
        listing = null
        listing = withContext(Dispatchers.IO) {
            val entries = list(dir.path)
            val folders = entries.orEmpty().filter { it.isDirectory }.map { File(dir, it.name) }
            folders.sortedBy { it.name.lowercase() } to (entries != null)
        }
    }
    val subdirs = listing?.first.orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a folder") },
        text = {
            Column {
                Text(
                    dir.path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.StartEllipsis,
                )
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    val parent = dir.parentFile
                    if (parent != null && (canLeaveStart || dir.path != start)) {
                        item {
                            ListItem(
                                headlineContent = { Text("..") },
                                leadingContent = { Icon(Icons.Filled.ArrowUpward, null) },
                                modifier = Modifier.clickable { dir = parent },
                            )
                        }
                    }
                    items(subdirs, key = { it.path }) { d ->
                        ListItem(
                            headlineContent = { Text(d.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingContent = { Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary) },
                            modifier = Modifier.clickable { dir = d },
                        )
                    }
                    if (listing != null && subdirs.isEmpty()) {
                        item {
                            Text(
                                if (listing?.second == true) "No subfolders" else "This folder can't be read",
                                Modifier.padding(16.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(dir) }) { Text("Scan this folder") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
