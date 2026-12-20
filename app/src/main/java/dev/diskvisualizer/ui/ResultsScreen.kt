package dev.diskvisualizer.ui

import dev.diskvisualizer.R

import androidx.compose.ui.res.stringResource

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.DiskViewModel
import dev.diskvisualizer.Tab as ResultTab
import dev.diskvisualizer.analysis.AppEntry
import dev.diskvisualizer.model.Node
import dev.diskvisualizer.model.formatFiles
import dev.diskvisualizer.model.formatPercent
import dev.diskvisualizer.model.formatSize
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ResultsScreen(vm: DiskViewModel, onExport: () -> Unit, onOpenSettings: () -> Unit, onOpenAbout: () -> Unit) {
    val session = vm.session ?: return
    val analysis = vm.analysis ?: return
    val focus = vm.focus ?: session.root
    val version = vm.treeVersion
    var sheetNode by remember { mutableStateOf<Node?>(null) }
    var sheetApp by remember { mutableStateOf<AppEntry?>(null) }
    // The scan's installed apps, sized as the tree shows them; empty when it lists none.
    val apps = remember(session, version) { AppEntry.fromTree(session.root, session.apps) }
    val usedBytes = session.volume.usedBytes
    // A scan without apps (a folder, a card) has no Apps tab, so it falls back to the tree.
    val tab = if (vm.tab == ResultTab.Apps && apps.isEmpty()) ResultTab.Tree else vm.tab
    // A long press on an app, or on its App, Data or Cache, opens the app's own sheet.
    val openSheet = { n: Node ->
        val appNode = if (n.appPackage.isNullOrEmpty()) null else if (n.isDirectory) n else n.parent
        val app = apps.firstOrNull { it.node === appNode }
        if (app != null) sheetApp = app else sheetNode = n
    }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    BackHandler(enabled = focus.parent != null) { vm.zoomOut() }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = vm::openHome) { Icon(Icons.Filled.Home, stringResource(R.string.home)) } },
                title = { Text(session.volume.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                subtitle = {
                    Text(
                        "${formatSize(session.root.size)} · ${formatFiles(session.root.fileCount)} · " +
                            formatDuration(session.durationMs),
                        maxLines = 1,
                    )
                },
                actions = {
                    OverflowMenu(
                        listOf(
                            listOf(MenuEntry(stringResource(R.string.export_csv), Icons.Filled.FileDownload, onExport)),
                            listOf(
                                MenuEntry(stringResource(R.string.menu_settings), Icons.Filled.Settings, onOpenSettings),
                                MenuEntry(stringResource(R.string.menu_about), Icons.Outlined.Info, onOpenAbout),
                            ),
                        ),
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (vm.busy != null) LinearProgressIndicator(Modifier.fillMaxWidth())
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth > maxHeight && maxWidth >= 600.dp
                val map = @Composable { modifier: Modifier ->
                    Column(modifier) {
                        Breadcrumbs(focus, session.volume.label, onPick = vm::zoom, onUp = { vm.zoomOut() })
                        TreemapView(
                            root = focus,
                            version = version,
                            analysis = analysis,
                            cushion = vm.settings.cushion,
                            folderBorders = vm.settings.folderBorders,
                            highlightExtension = vm.highlightExtension,
                            selected = vm.selected,
                            onSelect = { vm.select(it, reveal = true) },
                            onZoom = { vm.zoom(it) },
                            onLongPress = { vm.select(it, reveal = true); openSheet(it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                                .clip(MaterialTheme.shapes.large),
                        )
                        Selection(vm.selected, onZoom = vm::zoom, onMore = openSheet)
                    }
                }
                val panel = @Composable { modifier: Modifier ->
                    Box(
                        modifier
                            .padding(horizontal = 8.dp)
                            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        // The toolbar floats over the bottom of the lists, so they scroll clear of it.
                        var barHeight by remember { mutableIntStateOf(0) }
                        val listPadding = PaddingValues(
                            bottom = with(LocalDensity.current) { barHeight.toDp() } + FloatingToolbarDefaults.ScreenOffset + 8.dp,
                        )
                        when (tab) {
                            ResultTab.Tree -> TreeTab(
                                session = session,
                                version = version,
                                expanded = vm.expanded,
                                sort = vm.treeSort,
                                selected = vm.selected,
                                revealToken = vm.revealToken,
                                query = vm.treeQuery,
                                onQuery = { vm.treeQuery = it },
                                onSort = { vm.treeSort = it },
                                onToggle = vm::toggleExpanded,
                                onSelect = { vm.select(it) },
                                onLongPress = { vm.select(it); openSheet(it) },
                                contentPadding = listPadding,
                            )
                            ResultTab.Types -> TypesTab(
                                analysis = analysis,
                                totalSize = session.root.size,
                                highlight = vm.highlightExtension,
                                onHighlight = { vm.highlightExtension = it },
                                onShowFiles = vm::showFilesOfType,
                                contentPadding = listPadding,
                            )
                            ResultTab.Apps -> AppsPanel(
                                apps = apps,
                                usedBytes = usedBytes,
                                grid = vm.settings.appsGrid,
                                query = vm.appQuery,
                                filter = vm.appFilter,
                                sort = vm.appSort,
                                onGrid = vm.settings::updateAppsGrid,
                                onQuery = { vm.appQuery = it },
                                onFilter = { vm.appFilter = it },
                                onSort = { vm.appSort = it },
                                // A tap points the app out in the treemap, a long press opens its sheet.
                                onClick = { app -> app.node?.let { vm.select(it) } },
                                onLongPress = { app -> app.node?.let { vm.select(it) }; sheetApp = app },
                                isSelected = { app -> vm.selected.let { s -> s != null && (s === app.node || s.parent === app.node) } },
                                contentPadding = listPadding,
                            )
                        }
                        ResultsToolbar(
                            tab = tab,
                            hasApps = apps.isNotEmpty(),
                            filesOpen = vm.filesOpen,
                            busy = vm.busy != null,
                            onTab = { vm.tab = it; vm.filesOpen = false },
                            onFiles = { vm.filesOpen = true },
                            onRescan = { vm.refresh(session.root) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = FloatingToolbarDefaults.ScreenOffset)
                                .onSizeChanged { barHeight = it.height },
                        )
                    }
                }
                if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        map(Modifier.weight(1.2f).fillMaxSize())
                        panel(Modifier.weight(1f).fillMaxSize())
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        map(Modifier.weight(1f).fillMaxWidth())
                        panel(Modifier.weight(1.1f).fillMaxWidth())
                    }
                }
            }
        }
    }
    if (vm.filesOpen) {
        FilesSheet(
            analysis = analysis,
            version = version,
            query = vm.fileQuery,
            selected = vm.selected,
            onQuery = { vm.fileQuery = it },
            onPick = { vm.select(it); openSheet(it) },
            onDismiss = { vm.filesOpen = false },
        )
    }
    sheetApp?.let { app ->
        AppSheet(
            app = app,
            usedBytes = usedBytes,
            onDismiss = { sheetApp = null },
            onZoom = { vm.filesOpen = false; vm.zoom(it); vm.select(it) },
            onReveal = { vm.filesOpen = false; vm.tab = ResultTab.Tree; vm.select(it, reveal = true) },
        )
    }
    sheetNode?.let { n ->
        NodeSheet(
            node = n,
            onDismiss = { sheetNode = null },
            onZoom = { vm.filesOpen = false; vm.zoom(it) },
            onReveal = { vm.filesOpen = false; vm.tab = ResultTab.Tree; vm.select(it, reveal = true) },
            onRefresh = vm::refresh,
            onDelete = vm::delete,
        )
    }
}

private fun formatDuration(ms: Long) =
    if (ms < 1000) "$ms ms" else String.format(Locale.US, "%.1f s", ms / 1000.0)

@Composable
private fun Breadcrumbs(focus: Node, rootLabel: String, onPick: (Node) -> Unit, onUp: () -> Unit) {
    val lineage = remember(focus) { focus.lineage() }
    val state = rememberLazyListState()
    LaunchedEffect(lineage.size) { state.scrollToItem(lineage.lastIndex.coerceAtLeast(0)) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onUp, enabled = focus.parent != null) { Icon(Icons.Filled.ArrowUpward, stringResource(R.string.up_one_folder)) }
        LazyRow(
            state = state,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(end = 8.dp),
        ) {
            itemsIndexed(lineage) { i, n ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (i > 0) {
                        Icon(
                            Icons.Filled.ChevronRight,
                            null,
                            Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilterChip(
                        selected = i == lineage.lastIndex,
                        onClick = { onPick(n) },
                        label = { Text(if (n.parent == null) rootLabel else n.name, maxLines = 1) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Selection(node: Node?, onZoom: (Node) -> Unit, onMore: (Node) -> Unit) {
    Surface(
        color = if (node == null) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (node == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth().padding(8.dp).animateContentSize(),
    ) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp).height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            if (node == null) {
                Icon(Icons.Filled.TouchApp, null, Modifier.padding(horizontal = 8.dp))
                Text(
                    stringResource(R.string.tap_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                return@Row
            }
            val pkg = node.appPackage
            if (!pkg.isNullOrEmpty() && node.isDirectory) {
                AppIcon(pkg, 40.dp)
            } else {
                ShapedIcon(
                    if (node.unreadable) Icons.Filled.Lock else iconFor(node),
                    shape = if (node.isDirectory) MaterialShapes.Cookie9Sided else MaterialShapes.Square,
                    container = MaterialTheme.colorScheme.secondary,
                    content = MaterialTheme.colorScheme.onSecondary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(node.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                Text(
                    buildString {
                        append(formatSize(node.size))
                        node.parent?.let { append(" · " + stringResource(R.string.percent_of_parent, formatPercent(node.size, it.size), it.name.substringAfterLast('/'))) }
                        if (node.isDirectory) append(" · ${formatFiles(node.fileCount)}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (node.isDirectory) {
                FilledIconButton(onClick = { onZoom(node) }, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Filled.ZoomIn, stringResource(R.string.zoom_in)) }
            }
            IconButton(onClick = { onMore(node) }, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Filled.MoreVert, stringResource(R.string.details_and_actions)) }
        }
    }
}

/** Floating navigation between the panels, with Rescan as its side button. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ResultsToolbar(
    tab: ResultTab,
    hasApps: Boolean,
    filesOpen: Boolean,
    busy: Boolean,
    onTab: (ResultTab) -> Unit,
    onFiles: () -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalFloatingToolbar(
        expanded = true,
        floatingActionButton = {
            FloatingToolbarDefaults.VibrantFloatingActionButton(
                onClick = { if (!busy) onRescan() },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = LocalContentColor.current, strokeWidth = 2.5.dp)
                } else {
                    Icon(Icons.Filled.Refresh, stringResource(R.string.rescan))
                }
            }
        },
        modifier = modifier,
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(),
    ) {
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ToolbarItem(Icons.Filled.AccountTree, stringResource(R.string.tab_tree), selected = !filesOpen && tab == ResultTab.Tree) { onTab(ResultTab.Tree) }
            ToolbarItem(Icons.Filled.Description, stringResource(R.string.tab_files), selected = filesOpen, onClick = onFiles)
            ToolbarItem(Icons.Filled.Category, stringResource(R.string.tab_types), selected = !filesOpen && tab == ResultTab.Types) { onTab(ResultTab.Types) }
            if (hasApps) ToolbarItem(Icons.Filled.Apps, stringResource(R.string.tab_apps), selected = !filesOpen && tab == ResultTab.Apps) { onTab(ResultTab.Apps) }
        }
    }
}

/** An icon that grows a label inside a pill while it is selected. */
@Composable
private fun ToolbarItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(if (selected) colors.secondaryContainer else Color.Transparent, label = "container")
    val content by animateColorAsState(if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant, label = "content")
    Row(
        Modifier
            .animateContentSize()
            .height(48.dp)
            .clip(CircleShape)
            .background(container)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, if (selected) null else label, tint = content)
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
        }
    }
}
