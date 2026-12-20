package dev.diskvisualizer.ui

import dev.diskvisualizer.R

import androidx.compose.ui.res.stringResource

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.analysis.Analysis
import dev.diskvisualizer.analysis.FileQuery
import dev.diskvisualizer.model.Node
import dev.diskvisualizer.model.formatCount
import dev.diskvisualizer.model.formatFiles
import dev.diskvisualizer.model.formatSize
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_SHOWN = 1000

private class Matches(val shown: List<Node>, val count: Int, val bytes: Long)

/** A sheet with every file of the scan, largest first, and a search box. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilesSheet(
    analysis: Analysis,
    version: Int,
    query: String,
    selected: Node?,
    onQuery: (String) -> Unit,
    onPick: (Node) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        Text(
            stringResource(R.string.largest_files),
            style = MaterialTheme.typography.headlineSmallEmphasized,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        FileList(analysis, version, query, selected, onQuery, onPick)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FileList(
    analysis: Analysis,
    version: Int,
    query: String,
    selected: Node?,
    onQuery: (String) -> Unit,
    onPick: (Node) -> Unit,
) {
    val matches by produceState<Matches?>(null, analysis, version, query) {
        value = withContext(Dispatchers.Default) {
            val q = FileQuery(query)
            val shown = ArrayList<Node>()
            var count = 0
            var bytes = 0L
            for (f in analysis.files) {
                if (q.isEmpty || q.matches(f)) {
                    if (shown.size < MAX_SHOWN) shown += f
                    count++
                    bytes += f.size
                }
            }
            Matches(shown, count, bytes)
        }
    }
    val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)
    Column(Modifier.fillMaxSize()) {
        // The sheet is composed afresh each time it opens, so the starting query is all it needs to take.
        val field = rememberTextFieldState(query)
        LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(onQuery) }
        val focus = LocalFocusManager.current
        // The input field brings no container of its own: a search bar normally draws it.
        Surface(
            shape = SearchBarDefaults.inputFieldShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            SearchBarDefaults.InputField(
                textFieldState = field,
                searchBarState = rememberSearchBarState(),
                onSearch = { focus.clearFocus() },
                modifier = Modifier.fillMaxWidth().testTag("search"),
                placeholder = { Text(stringResource(R.string.search_files_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (field.text.isNotEmpty()) IconButton(onClick = { field.clearText() }) { Icon(Icons.Filled.Close, stringResource(R.string.clear)) }
                },
            )
        }
        val showing = stringResource(R.string.showing_largest, formatCount(matches?.shown?.size ?: 0))
        val filesText = matches?.let { formatFiles(it.count) }
        Text(
            matches?.let { m ->
                buildString {
                    append("$filesText · ${formatSize(m.bytes)}")
                    if (m.count > m.shown.size) append(" · $showing")
                }
            }.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
            items(matches?.shown.orEmpty(), key = { System.identityHashCode(it) }) { f ->
                val bg = if (f === selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 1.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(bg)
                        .clickable { onPick(f) }
                        .padding(horizontal = 12.dp)
                        .height(60.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Icon(iconFor(f), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                        ColorSwatch(analysis.colorOf(f.extension), Modifier.size(10.dp))
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(f.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                        Text(
                            f.parent?.path.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.StartEllipsis,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatSize(f.size), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
                        Text(
                            dateFormat.format(Date(f.modified)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
