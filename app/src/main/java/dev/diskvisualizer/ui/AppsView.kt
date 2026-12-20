package dev.diskvisualizer.ui

import dev.diskvisualizer.R

import androidx.compose.ui.res.pluralStringResource

import androidx.compose.ui.res.stringResource

import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.diskvisualizer.analysis.AppEntry
import dev.diskvisualizer.analysis.AppFilter
import dev.diskvisualizer.analysis.AppSort
import dev.diskvisualizer.analysis.filterApps
import dev.diskvisualizer.model.Node
import dev.diskvisualizer.model.formatCount
import dev.diskvisualizer.model.formatPercent
import dev.diskvisualizer.model.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Launcher icons, decoded once: lists scroll through hundreds of them. */
private val iconCache = LruCache<String, ImageBitmap>(300)

/** An installed app's icon, or an Android robot on a shape while it loads or if it has none. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppIcon(packageName: String, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val key = "$packageName@$px"
    val icon by produceState(iconCache.get(key), key) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            try {
                context.packageManager.getApplicationIcon(packageName).toBitmap(px, px).asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }?.also { iconCache.put(key, it) }
    }
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap, null, modifier.size(size))
    } else {
        ShapedIcon(Icons.Filled.Android, modifier, shape = MaterialShapes.Cookie6Sided, size = size)
    }
}

/**
 * Installed apps as rows or a grid of tiles, with a search, a filter (all, installed, system) and an
 * order. [usedBytes] is the drive's used space, which each app's share is measured against.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppsPanel(
    apps: List<AppEntry>,
    usedBytes: Long,
    grid: Boolean,
    query: String,
    filter: AppFilter,
    sort: AppSort,
    onGrid: (Boolean) -> Unit,
    onQuery: (String) -> Unit,
    onFilter: (AppFilter) -> Unit,
    onSort: (AppSort) -> Unit,
    onClick: (AppEntry) -> Unit,
    onLongPress: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    isSelected: (AppEntry) -> Boolean = { false },
    contentPadding: PaddingValues = PaddingValues(),
) {
    val shown = remember(apps, query, filter, sort) { filterApps(apps, query, filter, sort) }
    LazyVerticalGrid(
        columns = if (grid) GridCells.Adaptive(112.dp) else GridCells.Fixed(1),
        modifier = modifier.fillMaxSize().testTag("apps"),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(if (grid) 8.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(if (grid) 8.dp else 0.dp),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            AppsHeader(shown, grid, query, filter, sort, onGrid, onQuery, onFilter, onSort)
        }
        if (shown.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(if (apps.isEmpty()) R.string.no_apps else R.string.no_apps_match),
                    Modifier.padding(24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(shown, key = { it.packageName }) { app ->
            val share = if (usedBytes > 0) app.totalBytes.toFloat() / usedBytes else 0f
            if (grid) {
                AppTile(app, share, usedBytes, isSelected(app), { onClick(app) }, { onLongPress(app) }, Modifier.padding(horizontal = 4.dp))
            } else {
                AppRow(app, share, usedBytes, isSelected(app), { onClick(app) }, { onLongPress(app) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppsHeader(
    shown: List<AppEntry>,
    grid: Boolean,
    query: String,
    filter: AppFilter,
    sort: AppSort,
    onGrid: (Boolean) -> Unit,
    onQuery: (String) -> Unit,
    onFilter: (AppFilter) -> Unit,
    onSort: (AppSort) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val field = rememberTextFieldState(query)
        LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(onQuery) }
        val focus = LocalFocusManager.current
        // The input field brings no container of its own: a search bar normally draws it.
        Surface(shape = SearchBarDefaults.inputFieldShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            SearchBarDefaults.InputField(
                textFieldState = field,
                searchBarState = rememberSearchBarState(),
                onSearch = { focus.clearFocus() },
                modifier = Modifier.fillMaxWidth().testTag("appSearch"),
                placeholder = { Text(stringResource(R.string.search_apps), maxLines = 1) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = if (query.isEmpty()) {
                    null
                } else {
                    {
                        IconButton(onClick = { field.clearText(); focus.clearFocus() }) { Icon(Icons.Filled.Close, stringResource(R.string.clear_search)) }
                    }
                },
            )
        }
        // A connected button group picks which apps to show.
        Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
            AppFilter.entries.forEachIndexed { i, f ->
                ToggleButton(
                    checked = filter == f,
                    onCheckedChange = { onFilter(f) },
                    shapes = when (i) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        AppFilter.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    // The default unchecked container matches the results panel, so lift it a tone.
                    colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                    modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                ) { Text(stringResource(f.label), maxLines = 1) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                pluralStringResource(R.plurals.apps_summary, shown.size, formatCount(shown.size), formatSize(shown.sumOf { it.totalBytes })),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            var open by remember { mutableStateOf(false) }
            Box {
                TextButton(onClick = { open = true }) {
                    Icon(Icons.AutoMirrored.Filled.Sort, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(sort.label))
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    AppSort.entries.forEach { s ->
                        DropdownMenuItem(text = { Text(stringResource(s.menu)) }, onClick = {
                            onSort(s)
                            open = false
                        })
                    }
                }
            }
            IconButton(onClick = { onGrid(!grid) }, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                    stringResource(if (grid) R.string.show_as_rows else R.string.show_as_grid),
                )
            }
        }
    }
}

/** "1.2% of used storage", the line under each app. */
@Composable
private fun shareText(app: AppEntry, usedBytes: Long) = stringResource(R.string.share_of_used_storage, formatPercent(app.totalBytes, usedBytes))

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(app: AppEntry, share: Float, usedBytes: Long, selected: Boolean, onClick: () -> Unit, onLongPress: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(MaterialTheme.shapes.large)
            .background(bg)
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(horizontal = 12.dp)
            .height(64.dp)
            .testTag("app-row"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app.packageName, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShareBar(share, Modifier.width(56.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    shareText(app, usedBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(formatSize(app.totalBytes), style = MaterialTheme.typography.labelLarge)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(
    app: AppEntry,
    share: Float,
    usedBytes: Long,
    selected: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth().testTag("app-tile"),
    ) {
        Column(
            Modifier.combinedClickable(onClick = onClick, onLongClick = onLongPress).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppIcon(app.packageName, 48.dp)
            Text(
                app.label,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(formatSize(app.totalBytes), style = MaterialTheme.typography.labelLarge)
            ShareBar(share, Modifier.fillMaxWidth())
            Text(
                stringResource(R.string.share_of_used, formatPercent(app.totalBytes, usedBytes)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ShareBar(share: Float, modifier: Modifier) {
    LinearProgressIndicator(
        progress = { share.coerceIn(0f, 1f) },
        modifier = modifier.height(6.dp),
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        drawStopIndicator = {},
        gapSize = 0.dp,
    )
}

/**
 * Details and actions for one app, like the sheet of a file: its sizes, Open in settings and, inside a
 * scan, where it sits in the treemap and the tree.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppSheet(
    app: AppEntry,
    usedBytes: Long,
    onDismiss: () -> Unit,
    onZoom: ((Node) -> Unit)? = null,
    onReveal: ((Node) -> Unit)? = null,
) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp).testTag("app-sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app.packageName, 56.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 2)
                    Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Detail(stringResource(R.string.detail_total), stringResource(R.string.size_with_bytes, formatSize(app.totalBytes), formatCount(app.totalBytes)))
                    Detail(stringResource(R.string.detail_app), formatSize(app.appBytes))
                    Detail(stringResource(R.string.detail_data), formatSize(app.dataBytes))
                    Detail(stringResource(R.string.detail_cache), formatSize(app.cacheBytes))
                    Detail(stringResource(R.string.detail_share), shareText(app, usedBytes))
                    Detail(stringResource(R.string.detail_kind), stringResource(if (app.system) R.string.kind_system_app else R.string.kind_installed_app))
                }
            }
            val node = app.node
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MainAction(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.open_in_settings), filled = true, Modifier.weight(1f).testTag("open-settings")) {
                    openAppInfo(context, app.packageName)
                }
                // Open in settings is the point of this sheet, so it keeps the room and the treemap gets an icon.
                if (node != null && onZoom != null) {
                    FilledTonalIconButton(
                        onClick = { onZoom(node); onDismiss() },
                        modifier = Modifier.height(ButtonDefaults.MediumContainerHeight).width(72.dp),
                        shapes = IconButtonDefaults.shapes(),
                    ) { Icon(Icons.Filled.ZoomIn, stringResource(R.string.show_in_treemap)) }
                }
            }
            if (node != null && onReveal != null) {
                SegmentedListItem(
                    onClick = { onReveal(node); onDismiss() },
                    shapes = ListItemDefaults.segmentedShapes(0, 1),
                    colors = groupColors(),
                    leadingContent = { Icon(Icons.Filled.AccountTree, null) },
                ) { Text(stringResource(R.string.show_in_tree)) }
            }
        }
    }
}

/** Every installed app, opened from the home screen: no scan needed. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppsScreen(
    apps: List<AppEntry>?,
    usedBytes: Long,
    grid: Boolean,
    query: String,
    filter: AppFilter,
    sort: AppSort,
    onGrid: (Boolean) -> Unit,
    onQuery: (String) -> Unit,
    onFilter: (AppFilter) -> Unit,
    onSort: (AppSort) -> Unit,
    onReload: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    // Sizes change after clearing an app's cache in Settings: read them again on return.
    var resumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (resumed) onReload()
        resumed = true
        onPauseOrDispose {}
    }
    var sheet by remember { mutableStateOf<AppEntry?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                title = { Text(stringResource(R.string.installed_apps)) },
                subtitle = {
                    if (apps != null) {
                        Text(pluralStringResource(R.plurals.apps_summary, apps.size, formatCount(apps.size), formatSize(apps.sumOf { it.totalBytes })), maxLines = 1)
                    }
                },
                actions = { IconButton(onClick = onReload) { Icon(Icons.Filled.Refresh, stringResource(R.string.reload)) } },
            )
        },
    ) { padding ->
        if (apps == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { LoadingIndicator() }
        } else {
            AppsPanel(
                apps = apps,
                usedBytes = usedBytes,
                grid = grid,
                query = query,
                filter = filter,
                sort = sort,
                onGrid = onGrid,
                onQuery = onQuery,
                onFilter = onFilter,
                onSort = onSort,
                onClick = { sheet = it },
                onLongPress = { sheet = it },
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(bottom = 24.dp),
            )
        }
    }
    sheet?.let { AppSheet(it, usedBytes, onDismiss = { sheet = null }) }
}
