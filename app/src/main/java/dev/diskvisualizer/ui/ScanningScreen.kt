package dev.diskvisualizer.ui

import dev.diskvisualizer.R

import androidx.compose.ui.res.stringResource

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.ActiveScan
import dev.diskvisualizer.model.formatCount
import dev.diskvisualizer.model.formatSize
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
            Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ContainedLoadingIndicator(Modifier.size(96.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.scanning), style = MaterialTheme.typography.headlineLargeEmphasized)
                    Text(
                        scan.volume.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val used = scan.volume.usedBytes
                if (scan.volume.isWholeVolume && used > 0) {
                    // An estimate: protected system folders are counted as used but can't be read.
                    LinearWavyProgressIndicator(
                        progress = { (bytes.toFloat() / used).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Stat(stringResource(R.string.stat_files), formatCount(files), Modifier.weight(1f))
                        Stat(stringResource(R.string.stat_folders), formatCount(folders), Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Stat(stringResource(R.string.stat_size), formatSize(bytes), Modifier.weight(1f))
                        Stat(stringResource(R.string.stat_time), String.format(Locale.US, "%.1f s", elapsed / 1000.0), Modifier.weight(1f))
                    }
                }
                Text(
                    path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
                OutlinedButton(
                    onClick = onCancel,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.cancel)) }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, modifier = modifier) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1)
        }
    }
}
