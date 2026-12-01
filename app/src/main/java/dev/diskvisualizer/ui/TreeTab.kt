package dev.diskvisualizer.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.ScanSession
import dev.diskvisualizer.TreeSort
import dev.diskvisualizer.model.Node
import dev.diskvisualizer.model.formatCount
import dev.diskvisualizer.model.formatFiles
import dev.diskvisualizer.model.formatFolders
import dev.diskvisualizer.model.formatPercent
import dev.diskvisualizer.model.formatSize

private class TreeRow(val node: Node, val depth: Int)

private fun comparatorFor(sort: TreeSort): Comparator<Node> = when (sort) {
    TreeSort.Size -> Node.BY_SIZE
    TreeSort.Name -> compareBy<Node> { !it.isDirectory }.thenBy { it.name.lowercase() }
    TreeSort.Files -> compareByDescending<Node> { it.fileCount }.thenBy { it.name }
    TreeSort.Modified -> compareByDescending<Node> { it.modified }.thenBy { it.name }
}

private fun flatten(root: Node, expanded: Set<Node>, sort: TreeSort): List<TreeRow> {
    val out = ArrayList<TreeRow>()
    val cmp = comparatorFor(sort)
    fun visit(n: Node, depth: Int) {
        out += TreeRow(n, depth)
        if (n.isDirectory && n in expanded) {
            val kids = if (sort == TreeSort.Size) n.children else n.children.sortedWith(cmp)
            for (c in kids) visit(c, depth + 1)
        }
    }
    visit(root, 0)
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
    onSort: (TreeSort) -> Unit,
    onToggle: (Node) -> Unit,
    onSelect: (Node) -> Unit,
    onLongPress: (Node) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val root = session.root
    val rows = remember(root, version, expanded, sort) { flatten(root, expanded, sort) }
    val state = rememberLazyListState()
    LaunchedEffect(revealToken) {
        if (revealToken == 0) return@LaunchedEffect
        val idx = rows.indexOfFirst { it.node === selected }
        if (idx >= 0) state.animateScrollToItem((idx + 1 - 2).coerceAtLeast(0))
    }
    LazyColumn(state = state, modifier = Modifier.testTag("tree"), contentPadding = contentPadding) {
        item(key = "header") { TreeHeader(session, sort, onSort) }
        itemsIndexed(rows, key = { _, r -> System.identityHashCode(r.node) }) { _, row ->
            TreeRowItem(
                row = row,
                isExpanded = row.node in expanded,
                isSelected = row.node === selected,
                onToggle = { onToggle(row.node) },
                onSelect = { onSelect(row.node) },
                onLongPress = { onLongPress(row.node) },
            )
        }
    }
}

@Composable
private fun TreeHeader(session: ScanSession, sort: TreeSort, onSort: (TreeSort) -> Unit) {
    val v = session.volume
    val root = session.root
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        val hidden = v.usedBytes - root.allocated
        val wholeVolume = v.isWholeVolume && v.totalBytes > 0
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${formatSize(root.size)} in ${formatFiles(root.fileCount)}, ${formatFolders(root.folderCount)}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            var open by remember { mutableStateOf(false) }
            Box {
                TextButton(onClick = { open = true }) {
                    Icon(Icons.AutoMirrored.Filled.Sort, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(sort.name)
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    TreeSort.entries.forEach { s ->
                        DropdownMenuItem(text = { Text("Sort by ${s.name.lowercase()}") }, onClick = {
                            onSort(s)
                            open = false
                        })
                    }
                }
            }
        }
        if (wholeVolume && hidden > 0 && v.path.startsWith("/storage")) {
            Text(
                "${formatSize(v.freeBytes)} free · ${formatSize(hidden)} used by the system and app data that can't be read",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TreeRowItem(
    row: TreeRow,
    isExpanded: Boolean,
    isSelected: Boolean,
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
            .background(bg)
            .combinedClickable(onClick = onSelect, onLongClick = onLongPress, onDoubleClick = onToggle)
            .padding(start = (4 + 14 * row.depth.coerceAtMost(12)).dp, end = 16.dp)
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val expandable = n.isDirectory && n.children.isNotEmpty()
        if (expandable) {
            val angle by animateFloatAsState(if (isExpanded) 90f else 0f, label = "chevron")
            IconButton(onClick = onToggle, Modifier.size(40.dp)) {
                Icon(Icons.Filled.ChevronRight, if (isExpanded) "Collapse" else "Expand", Modifier.rotate(angle))
            }
        } else {
            Spacer(Modifier.width(40.dp))
        }
        Icon(
            if (n.unreadable) Icons.Filled.Lock else iconFor(n),
            null,
            tint = if (n.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (n.parent == null) n.path else n.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { share },
                    modifier = Modifier.width(56.dp).height(4.dp),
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

/** A small square in a file type's treemap color. */
@Composable
fun ColorSwatch(color: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(14.dp)
            .background(Color(color), MaterialTheme.shapes.extraSmall),
    )
}
