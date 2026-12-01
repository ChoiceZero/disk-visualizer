package dev.diskvisualizer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.analysis.Analysis
import dev.diskvisualizer.model.formatCount
import dev.diskvisualizer.model.formatFiles
import dev.diskvisualizer.model.formatFolders
import dev.diskvisualizer.model.formatPercent
import dev.diskvisualizer.model.formatSize

/** Totals per file type. Tapping one lights up its files in the treemap. */
@Composable
fun TypesTab(
    analysis: Analysis,
    totalSize: Long,
    highlight: String?,
    onHighlight: (String?) -> Unit,
    onShowFiles: (String) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
) {
    Column(Modifier.fillMaxSize()) {
        if (highlight != null) {
            InputChip(
                selected = true,
                onClick = { onHighlight(null) },
                label = { Text("Highlighting ${label(highlight)}") },
                trailingIcon = { Icon(Icons.Filled.Close, "Clear highlight") },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        LazyColumn(Modifier.fillMaxSize().testTag("types"), contentPadding = contentPadding) {
            items(analysis.extensions, key = { it.extension }) { e ->
                val share = if (totalSize > 0) e.size.toFloat() / totalSize else 0f
                val bg = if (e.extension == highlight) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(bg)
                        .clickable { onHighlight(if (e.extension == highlight) null else e.extension) }
                        .padding(start = 16.dp, end = 4.dp)
                        .height(60.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ColorSwatch(e.color)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${label(e.extension)} · ${describeExtension(e.extension)}",
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LinearProgressIndicator(
                                progress = { share },
                                modifier = Modifier.width(56.dp).height(4.dp),
                                color = Color(e.color),
                                drawStopIndicator = {},
                                gapSize = 0.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${formatPercent(e.size, totalSize)} · ${formatFiles(e.count)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(formatSize(e.size), style = MaterialTheme.typography.labelLarge)
                    if (e.extension.isNotEmpty()) {
                        IconButton(onClick = { onShowFiles(e.extension) }) {
                            Icon(Icons.AutoMirrored.Filled.List, "Show ${label(e.extension)} files")
                        }
                    } else {
                        Spacer(Modifier.width(48.dp))
                    }
                }
            }
        }
    }
}

private fun label(ext: String) = if (ext.isEmpty()) "(none)" else ".$ext"
