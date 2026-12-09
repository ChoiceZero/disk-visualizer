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
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    volumes: List<Volume>,
    hasPermission: Boolean,
    hasResults: Boolean,
    shizuku: ShizukuState,
    shizukuFolders: List<Volume>,
    appStorage: Boolean,
    listFolder: (String) -> List<Entry>?,
    onRequestPermission: () -> Unit,
    onRequestShizuku: () -> Unit,
    onRequestAppStorage: () -> Unit,
    onOpenApps: () -> Unit,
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
            LargeFlexibleTopAppBar(
                title = { Text("Disk Visualizer") },
                subtitle = { Text("See what fills your storage") },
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
        floatingActionButton = {
            if (hasResults) {
                ExtendedFloatingActionButton(
                    onClick = onOpenResults,
                    icon = { Icon(Icons.Filled.Dashboard, null) },
                    text = { Text("Scan results") },
                    modifier = Modifier.testTag("results"),
                )
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + if (hasResults) 96.dp else 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!hasPermission) {
                item { PermissionCard(onRequestPermission) }
            }
            item { SectionHeader("Storage") }
            items(volumes, key = { it.path }) { v ->
                VolumeCard(v, enabled = hasPermission, onScan = { onScan(v) })
            }
            item { SectionHeader("More ways to scan") }
            item {
                // Before Android 11 the storage permission already covers Android/data and Android/obb.
                val withShizuku = Build.VERSION.SDK_INT >= 30
                // Every volume and Shizuku folder in one tree and treemap.
                val everything = volumes.size + shizukuFolders.size > 1
                val first = if (everything) 1 else 0
                val count = first + if (withShizuku) 2 else 1
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    if (everything) {
                        SegmentedListItem(
                            onClick = { onScan(Volumes.everything(volumes + shizukuFolders)) },
                            enabled = hasPermission,
                            shapes = ListItemDefaults.segmentedShapes(0, count),
                            colors = groupColors(),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("scan-everything"),
                            leadingContent = { ShapedIcon(Icons.Filled.AccountTree, shape = MaterialShapes.Sunny) },
                            supportingContent = {
                                Text(
                                    if (shizukuFolders.isEmpty()) "All storage volumes in one scan"
                                    else "All storage volumes and Shizuku folders in one scan",
                                )
                            },
                            trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) },
                        ) { Text("Scan everything") }
                    }
                    SegmentedListItem(
                        onClick = { picking = true },
                        enabled = hasPermission,
                        shapes = ListItemDefaults.segmentedShapes(first, count),
                        colors = groupColors(),
                        verticalAlignment = Alignment.CenterVertically,
                        leadingContent = { ShapedIcon(Icons.Filled.FolderOpen, shape = MaterialShapes.Clover4Leaf) },
                        supportingContent = { Text("Measure a single folder instead of a whole volume") },
                        trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) },
                    ) { Text("Scan a folder") }
                    if (withShizuku) ShizukuItem(shizuku, onRequestShizuku, ListItemDefaults.segmentedShapes(first + 1, count))
                }
            }
            item { SectionHeader("Apps") }
            item { AppStorageItem(appStorage, onRequestAppStorage, onOpenApps) }
            if (Build.VERSION.SDK_INT >= 30 && shizuku == ShizukuState.Ready && shizukuFolders.isNotEmpty()) {
                item { SectionHeader("Through Shizuku") }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                        shizukuFolders.forEachIndexed { i, f ->
                            SegmentedListItem(
                                onClick = { onScan(f) },
                                shapes = ListItemDefaults.segmentedShapes(i, shizukuFolders.size),
                                colors = groupColors(),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.testTag("shizuku-folder"),
                                leadingContent = {
                                    ShapedIcon(
                                        Icons.Filled.Folder,
                                        shape = MaterialShapes.Cookie6Sided,
                                        container = MaterialTheme.colorScheme.tertiaryContainer,
                                        content = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                },
                                supportingContent = { Text(f.path, maxLines = 1, overflow = TextOverflow.StartEllipsis) },
                                trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) },
                            ) { Text(f.label) }
                        }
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionCard(onRequest: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ShapedIcon(
                Icons.Filled.Lock,
                shape = MaterialShapes.Cookie9Sided,
                container = MaterialTheme.colorScheme.tertiary,
                content = MaterialTheme.colorScheme.onTertiary,
                size = 56.dp,
            )
            Text("Storage access needed", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                "To measure every folder, Disk Visualizer needs permission to read all files. " +
                    "Nothing leaves your device.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(
                onClick = onRequest,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("grant"),
            ) { Text("Allow access", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShizukuItem(state: ShizukuState, onRequest: () -> Unit, shapes: ListItemShapes) {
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
    val ready = state == ShizukuState.Ready
    SegmentedListItem(
        onClick = { if (state == ShizukuState.NeedsPermission) onRequest() },
        shapes = shapes,
        colors = groupColors(),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("shizuku"),
        leadingContent = {
            ShapedIcon(
                if (ready) Icons.Filled.VerifiedUser else Icons.Filled.AdminPanelSettings,
                shape = if (ready) MaterialShapes.SoftBurst else MaterialShapes.Pentagon,
                container = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                content = if (ready) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
            )
        },
        supportingContent = { Text(detail) },
        trailingContent = if (state == ShizukuState.NeedsPermission) {
            { Button(onClick = onRequest, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("shizuku-allow")) { Text("Allow") } }
        } else {
            null
        },
    ) { Text(title) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppStorageItem(granted: Boolean, onRequest: () -> Unit, onOpen: () -> Unit) {
    SegmentedListItem(
        onClick = { if (granted) onOpen() else onRequest() },
        shapes = ListItemDefaults.segmentedShapes(0, 1),
        colors = groupColors(),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("app-storage"),
        leadingContent = {
            ShapedIcon(
                Icons.Filled.Android,
                shape = if (granted) MaterialShapes.SoftBurst else MaterialShapes.Pentagon,
                container = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                content = if (granted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
            )
        },
        supportingContent = {
            Text(
                if (granted) {
                    "Every app with its size, to search, sort and open in Settings. Scans of internal storage list them too."
                } else {
                    "Apps keep most of their data where no app can look. Allow usage access and scans of " +
                        "internal storage list every app's code, data and cache."
                },
            )
        },
        trailingContent = if (granted) {
            { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }
        } else {
            { Button(onClick = onRequest, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("app-storage-allow")) { Text("Allow") } }
        },
    ) { Text(if (granted) "Installed apps" else "Include installed apps") }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VolumeCard(v: Volume, enabled: Boolean, onScan: () -> Unit) {
    Card(
        onClick = onScan,
        enabled = enabled,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().testTag("volume"),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShapedIcon(
                    if (v.removable) Icons.Filled.SdCard else Icons.Filled.PhoneAndroid,
                    shape = MaterialShapes.Cookie12Sided,
                    size = 48.dp,
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(v.label, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        v.path,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val used = if (v.totalBytes > 0) v.usedBytes.toFloat() / v.totalBytes else 0f
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(formatSize(v.usedBytes), style = MaterialTheme.typography.displaySmallEmphasized)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "used of ${formatSize(v.totalBytes)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                val stroke = with(LocalDensity.current) { Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round) }
                LinearWavyProgressIndicator(
                    progress = { used },
                    modifier = Modifier.fillMaxWidth().height(14.dp),
                    stroke = stroke,
                    trackStroke = stroke,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${formatSize(v.freeBytes)} free",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onScan,
                    enabled = enabled,
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.MediumContentPadding,
                    modifier = Modifier.heightIn(min = ButtonDefaults.MediumContainerHeight),
                ) {
                    Icon(Icons.Filled.DonutLarge, null, Modifier.size(ButtonDefaults.MediumIconSize))
                    Spacer(Modifier.width(ButtonDefaults.MediumIconSpacing))
                    Text("Scan", style = MaterialTheme.typography.titleMedium)
                }
            }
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
