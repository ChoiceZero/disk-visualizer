package dev.diskvisualizer.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.ActiveScan
import dev.diskvisualizer.model.formatCount
import dev.diskvisualizer.model.formatSize
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun ScanningScreen(scan: ActiveScan, onCancel: () -> Unit) {
    var files by remember { mutableLongStateOf(0) }
    var folders by remember { mutableLongStateOf(0) }
    var bytes by remember { mutableLongStateOf(0) }
    var elapsed by remember { mutableLongStateOf(0) }
    var path by remember { mutableStateOf("") }
    LaunchedEffect(scan) {
        while (true) {
            files = scan.progress.files.get()
            folders = scan.progress.folders.get()
            bytes = scan.progress.bytes.get()
            path = scan.progress.currentPath
            elapsed = SystemClock.elapsedRealtime() - scan.startedAt
            delay(100)
        }
    }
    Scaffold { padding ->
        Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
            ElevatedCard(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                Column(
                    Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(Modifier.size(56.dp))
                    Text("Scanning ${scan.volume.label}", style = MaterialTheme.typography.titleLarge)
                    val used = scan.volume.usedBytes
                    if (scan.volume.isWholeVolume && used > 0) {
                        // An estimate: protected system folders are counted as used but can't be read.
                        LinearProgressIndicator(
                            progress = { (bytes.toFloat() / used).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Stat("Files", formatCount(files))
                        Stat("Folders", formatCount(folders))
                        Stat("Size", formatSize(bytes))
                        Stat("Time", String.format(Locale.US, "%.1f s", elapsed / 1000.0))
                    }
                    Text(
                        path,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                    OutlinedButton(onClick = onCancel) { Text("Cancel") }
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
