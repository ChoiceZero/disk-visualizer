package dev.diskvisualizer.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.analysis.Analysis
import dev.diskvisualizer.analysis.FileQuery
import dev.diskvisualizer.model.Node
import dev.diskvisualizer.model.formatCount
import dev.diskvisualizer.model.formatFiles
import dev.diskvisualizer.model.formatFolders
import dev.diskvisualizer.model.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

private const val MAX_SHOWN = 1000

private class Matches(val shown: List<Node>, val count: Int, val bytes: Long)

/** Every file of the scan, largest first, with a search box. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilesTab(
    analysis: Analysis,
    version: Int,
    query: String,
    selected: Node?,
    onQuery: (String) -> Unit,
    onSelect: (Node) -> Unit,
    onLongPress: (Node) -> Unit,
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
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("search"),
            placeholder = { Text("Search files, e.g. *.mp4 or whatsapp") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) { Icon(Icons.Filled.Close, "Clear") }
            },
            singleLine = true,
            supportingText = {
                matches?.let { m ->
                    Text(
                        buildString {
                            append("${formatFiles(m.count)} · ${formatSize(m.bytes)}")
                            if (m.count > m.shown.size) append(" · showing the largest ${formatCount(m.shown.size)}")
                        },
                    )
                }
            },
        )
        LazyColumn(Modifier.fillMaxSize()) {
            items(matches?.shown.orEmpty(), key = { System.identityHashCode(it) }) { f ->
                val bg = if (f === selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(bg)
                        .combinedClickable(onClick = { onSelect(f) }, onLongClick = { onLongPress(f) })
                        .padding(horizontal = 16.dp)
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
