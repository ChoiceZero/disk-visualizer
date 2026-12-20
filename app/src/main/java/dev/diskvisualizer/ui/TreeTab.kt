package dev.diskvisualizer.ui

import dev.diskvisualizer.model.formatCount

import dev.diskvisualizer.R

import androidx.compose.ui.res.pluralStringResource

import androidx.compose.ui.res.stringResource

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.ScanSession
import dev.diskvisualizer.TreeSort
import dev.diskvisualizer.analysis.FileQuery
import dev.diskvisualizer.analysis.FolderSearch
import dev.diskvisualizer.model.Node
import dev.diskvisualizer.model.formatFiles
import dev.diskvisualizer.model.formatFolders
import dev.diskvisualizer.model.formatPercent
import dev.diskvisualizer.model.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class TreeRow(val node: Node, val depth: Int)

private fun comparatorFor(sort: TreeSort): Comparator<Node> = when (sort) {
    TreeSort.Size -> Node.BY_SIZE
    TreeSort.Name -> compareBy<Node> { !it.isDirectory }.thenBy { it.name.lowercase() }
    TreeSort.Files -> compareByDescending<Node> { it.fileCount }.thenBy { it.name }
    TreeSort.Modified -> compareByDescending<Node> { it.modified }.thenBy { it.name }
}

/**
 * The rows of the tree. With a [search], open folders show only the items that lead to a match,
 * until a match itself is opened: everything inside a match shows.
 */
private fun flatten(root: Node, expanded: Set<Node>, sort: TreeSort, search: FolderSearch?): List<TreeRow> {
    val out = ArrayList<TreeRow>()
    val cmp = comparatorFor(sort)
    fun visit(n: Node, depth: Int, insideMatch: Boolean) {
        out += TreeRow(n, depth)
        if (n.isDirectory && n in expanded) {
            val inside = insideMatch || (search != null && n in search.matches)
            var kids = if (sort == TreeSort.Size) n.children else n.children.sortedWith(cmp)
            if (search != null && !inside) kids = kids.filter { it in search.matches || it in search.containing }
            for (c in kids) visit(c, depth + 1, inside)
        }
    }
    visit(root, 0, false)
    return out
}

/** The folder tree, with sizes and the share of each item in its parent. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TreeTab(
    session: ScanSession,
    version: Int,
    expanded: Set<Node>,
    sort: TreeSort,
    selected: Node?,
    revealToken: Int,
    query: String,
    onQuery: (String) -> Unit,
    onSort: (TreeSort) -> Unit,
    onToggle: (Node) -> Unit,
    onSelect: (Node) -> Unit,
    onLongPress: (Node) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val root = session.root
    // The field stays open while it holds a search, also when the panel comes back from Types.
    var searchOpen by remember { mutableStateOf(query.isNotEmpty()) }
    var focusField by remember { mutableStateOf(false) }
    val search by produceState<FolderSearch?>(null, root, version, query) {
        value = if (query.isBlank()) null else withContext(Dispatchers.Default) { FolderSearch.of(root, FileQuery(query)) }
    }
    // A search opens the folders that lead to its matches; the chevrons then open and close its own copy.
    var searchExpanded by remember(search) { mutableStateOf(search?.containing.orEmpty()) }
    val shownExpanded = if (search != null) searchExpanded else expanded
    val rows = remember(root, version, shownExpanded, sort, search) { flatten(root, shownExpanded, sort, search) }
    val state = rememberLazyListState()
    LaunchedEffect(revealToken) {
        if (revealToken == 0) return@LaunchedEffect
        val idx = rows.indexOfFirst { it.node === selected }
        if (idx >= 0) state.animateScrollToItem((idx + 1 - 2).coerceAtLeast(0))
    }
    LaunchedEffect(search) { if (search != null) state.scrollToItem(0) }
    Column {
        if (searchOpen) {
            FolderSearchField(
                query = query,
                requestFocus = focusField,
                onQuery = onQuery,
                onClose = {
                    onQuery("")
                    searchOpen = false
                },
            )
        }
        LazyColumn(state = state, modifier = Modifier.testTag("tree"), contentPadding = contentPadding) {
            item(key = "header") {
                TreeHeader(
                    session = session,
                    search = search,
                    sort = sort,
                    onSort = onSort,
                    onSearch = if (searchOpen) null else ({ searchOpen = true; focusField = true }),
                )
            }
            if (search?.isEmpty == true) return@LazyColumn
            itemsIndexed(rows, key = { _, r -> System.identityHashCode(r.node) }) { _, row ->
                TreeRowItem(
                    row = row,
                    isExpanded = row.node in shownExpanded,
                    isSelected = row.node === selected,
                    isMatch = search?.matches?.contains(row.node) == true,
                    onToggle = {
                        val n = row.node
                        if (search != null) {
                            searchExpanded = if (n in searchExpanded) searchExpanded - n else searchExpanded + n
                        } else {
                            onToggle(n)
                        }
                    },
                    onSelect = { onSelect(row.node) },
                    onLongPress = { onLongPress(row.node) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolderSearchField(query: String, requestFocus: Boolean, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val field = rememberTextFieldState(query)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(onQuery) }
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (requestFocus) requester.requestFocus() }
    // The input field brings no container of its own: a search bar normally draws it.
    Surface(
        shape = SearchBarDefaults.inputFieldShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp),
    ) {
        SearchBarDefaults.InputField(
            textFieldState = field,
            searchBarState = rememberSearchBarState(),
            onSearch = { focus.clearFocus() },
            modifier = Modifier.fillMaxWidth().focusRequester(requester).testTag("folderSearch"),
            placeholder = { Text(stringResource(R.string.search_folders_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                IconButton(onClick = {
                    field.clearText()
                    focus.clearFocus()
                    onClose()
                }) { Icon(Icons.Filled.Close, stringResource(R.string.close_search)) }
            },
        )
    }
}

@Composable
private fun TreeHeader(
    session: ScanSession,
    search: FolderSearch?,
    sort: TreeSort,
    onSort: (TreeSort) -> Unit,
    onSearch: (() -> Unit)?,
) {
    val v = session.volume
    val root = session.root
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
        val hidden = v.usedBytes - root.allocated
        val wholeVolume = v.isWholeVolume && v.totalBytes > 0
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    search == null -> stringResource(R.string.tree_summary, formatSize(root.size), formatFiles(root.fileCount), formatFolders(root.folderCount))
                    search.isEmpty -> stringResource(R.string.no_folders_match)
                    else -> pluralStringResource(R.plurals.folders_match, search.matches.size, formatCount(search.matches.size))
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            if (onSearch != null) {
                IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, stringResource(R.string.search_folders)) }
            }
            var open by remember { mutableStateOf(false) }
            Box {
                TextButton(onClick = { open = true }) {
                    Icon(Icons.AutoMirrored.Filled.Sort, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(sort.label))
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    TreeSort.entries.forEach { s ->
                        DropdownMenuItem(text = { Text(stringResource(s.menu)) }, onClick = {
                            onSort(s)
                            open = false
                        })
                    }
                }
            }
        }
        if (search == null && wholeVolume && hidden > 0 && v.path.startsWith("/storage")) {
            Text(
                stringResource(
                    if (root.children.any { it.appPackage == "" }) R.string.tree_hidden_system else R.string.tree_hidden_system_apps,
                    formatSize(v.freeBytes),
                    formatSize(hidden),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TreeRowItem(
    row: TreeRow,
    isExpanded: Boolean,
    isSelected: Boolean,
    isMatch: Boolean,
    onToggle: () -> Unit,
    onSelect: () -> Unit,
    onLongPress: () -> Unit,
) {
    val n = row.node
    val parentSize = n.parent?.size ?: n.size
    val share = if (parentSize > 0) n.size.toFloat() / parentSize else 0f
    val bg = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(MaterialTheme.shapes.large)
            .background(bg)
            .combinedClickable(onClick = onSelect, onLongClick = onLongPress, onDoubleClick = onToggle)
            .padding(start = (14 * row.depth.coerceAtMost(12)).dp, end = 12.dp)
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val expandable = n.isDirectory && n.children.isNotEmpty()
        if (expandable) {
            val angle by animateFloatAsState(if (isExpanded) 90f else 0f, label = "chevron")
            IconButton(onClick = onToggle, Modifier.size(40.dp)) {
                Icon(Icons.Filled.ChevronRight, stringResource(if (isExpanded) R.string.collapse else R.string.expand), Modifier.rotate(angle))
            }
        } else {
            Spacer(Modifier.width(40.dp))
        }
        val pkg = n.appPackage
        if (!pkg.isNullOrEmpty() && n.isDirectory) {
            AppIcon(pkg, 36.dp)
        } else {
            ShapedIcon(
                if (n.unreadable) Icons.Filled.Lock else iconFor(n),
                shape = if (n.isDirectory) MaterialShapes.Cookie6Sided else MaterialShapes.Square,
                container = if (n.isDirectory) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                content = if (n.isDirectory) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                size = 36.dp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (n.parent == null) n.path else n.name,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isMatch) MaterialTheme.colorScheme.primary else Color.Unspecified,
                fontWeight = if (isMatch) FontWeight.SemiBold else null,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { share },
                    modifier = Modifier.width(56.dp).height(6.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                    gapSize = 0.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    buildString {
                        append(formatPercent(n.size, parentSize))
                        if (n.isDirectory) append(" · ${formatFiles(n.fileCount)}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            formatSize(n.size),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.widthIn(min = 64.dp),
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}

/** A small dot in a file type's treemap color. */
@Composable
fun ColorSwatch(color: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(14.dp)
            .background(Color(color), CircleShape),
    )
}
