package dev.diskvisualizer.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.toShape
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.R
import dev.diskvisualizer.update.RELEASES_URL
import dev.diskvisualizer.update.REPO_URL
import dev.diskvisualizer.update.UpdateState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutScreen(
    version: String,
    update: UpdateState,
    prereleases: Boolean,
    onPrereleasesChange: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val open = { url: String -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painterResource(R.drawable.ic_launcher_foreground),
                    null,
                    Modifier.size(120.dp).background(colorResource(R.color.icon_bg), MaterialShapes.Cookie12Sided.toShape()),
                )
                Spacer(Modifier.height(16.dp))
                Text("Disk Visualizer", style = MaterialTheme.typography.headlineMediumEmphasized)
                Text(
                    "Version $version",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("version"),
                )
            }
            UpdateCard(update, prereleases, onPrereleasesChange, onCheckForUpdates, onDownload = open)
            SectionHeader("Project")
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                Link(0, Icons.Filled.Code, "Source code", "github.com/ChoiceZero/disk-visualizer") { open(REPO_URL) }
                Link(1, Icons.Filled.NewReleases, "Release notes", "Every version and what changed") { open(RELEASES_URL) }
                Link(2, Icons.Filled.BugReport, "Report a problem", "Open an issue on GitHub") { open("$REPO_URL/issues") }
            }
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ShapedIcon(
                        Icons.Filled.Shield,
                        shape = MaterialShapes.Pentagon,
                        container = MaterialTheme.colorScheme.secondary,
                        content = MaterialTheme.colorScheme.onSecondary,
                    )
                    Column {
                        Text("Privacy", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Scans, statistics and exports stay on your device. The app goes online only " +
                                "when you check for updates, to read the release list from GitHub.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateCard(
    update: UpdateState,
    prereleases: Boolean,
    onPrereleasesChange: (Boolean) -> Unit,
    onCheck: () -> Unit,
    onDownload: (String) -> Unit,
) {
    val available = update is UpdateState.Available
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().testTag("update"),
    ) {
        Column(Modifier.padding(bottom = 16.dp)) {
            val (icon, title, detail) = when (update) {
                UpdateState.Idle -> Triple(Icons.Filled.SystemUpdate, "Updates", "Check GitHub for a newer ${if (prereleases) "version" else "stable release"}")
                UpdateState.Checking -> Triple(Icons.Filled.SystemUpdate, "Checking for updates…", "Asking GitHub for the latest ${if (prereleases) "version" else "stable release"}")
                UpdateState.UpToDate -> Triple(Icons.Filled.CheckCircle, "You're up to date", if (prereleases) "This is the newest version" else "No newer stable release yet")
                is UpdateState.Available -> Triple(Icons.Filled.NewReleases, "Update available", "Version ${update.version} is ready to download")
                is UpdateState.Failed -> Triple(Icons.Filled.ErrorOutline, "Couldn't check for updates", update.reason)
            }
            ListItem(
                headlineContent = { Text(title) },
                supportingContent = { Text(detail) },
                leadingContent = {
                    if (update == UpdateState.Checking) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    } else {
                        Icon(
                            icon,
                            null,
                            tint = when (update) {
                                is UpdateState.Failed -> MaterialTheme.colorScheme.error
                                is UpdateState.Available -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
            ListItem(
                headlineContent = { Text("Include pre-releases") },
                supportingContent = { Text("Get test builds before they become stable releases") },
                trailingContent = { Switch(checked = prereleases, onCheckedChange = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .toggleable(
                        value = prereleases,
                        role = Role.Switch,
                        onValueChange = onPrereleasesChange,
                    )
                    .testTag("prereleases"),
            )
            if (available) {
                Button(
                    onClick = { onDownload((update as UpdateState.Available).url) },
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                ) { Text("Download") }
            } else {
                FilledTonalButton(
                    onClick = onCheck,
                    enabled = update != UpdateState.Checking,
                    modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag("check"),
                ) { Text(if (update == UpdateState.Idle) "Check for updates" else "Check again") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Link(index: Int, icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, 3),
        colors = groupColors(),
        leadingContent = { Icon(icon, null) },
        supportingContent = { Text(detail) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(18.dp)) },
    ) { Text(title) }
}
