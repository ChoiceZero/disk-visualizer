package dev.diskvisualizer.ui

import androidx.compose.ui.res.stringResource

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
import androidx.compose.material.icons.filled.Gavel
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
    var licenses by rememberSaveable { mutableStateOf(false) }
    if (licenses) LicensesDialog { licenses = false }
    val context = LocalContext.current
    val open = { url: String -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.about)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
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
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMediumEmphasized)
                Text(
                    stringResource(R.string.version, version),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("version"),
                )
            }
            UpdateCard(update, prereleases, onPrereleasesChange, onCheckForUpdates, onDownload = open)
            SectionHeader(stringResource(R.string.section_project))
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                Link(0, Icons.Filled.Code, stringResource(R.string.source_code), "github.com/ChoiceZero/disk-visualizer") { open(REPO_URL) }
                Link(1, Icons.Filled.NewReleases, stringResource(R.string.release_notes), stringResource(R.string.release_notes_detail)) { open(RELEASES_URL) }
                Link(2, Icons.Filled.BugReport, stringResource(R.string.report_problem), stringResource(R.string.report_problem_detail)) { open("$REPO_URL/issues") }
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
                        Text(stringResource(R.string.privacy), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.privacy_body),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            SectionHeader(stringResource(R.string.section_legal))
            SegmentedListItem(
                onClick = { licenses = true },
                shapes = ListItemDefaults.segmentedShapes(0, 1),
                colors = groupColors(),
                leadingContent = { Icon(Icons.Filled.Gavel, null) },
                supportingContent = { Text(stringResource(R.string.licenses_detail)) },
                modifier = Modifier.testTag("licenses"),
            ) { Text(stringResource(R.string.licenses)) }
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
                UpdateState.Idle -> Triple(
                    Icons.Filled.SystemUpdate,
                    stringResource(R.string.updates),
                    stringResource(if (prereleases) R.string.updates_idle_newest else R.string.updates_idle_stable),
                )
                UpdateState.Checking -> Triple(
                    Icons.Filled.SystemUpdate,
                    stringResource(R.string.updates_checking),
                    stringResource(if (prereleases) R.string.updates_checking_newest else R.string.updates_checking_stable),
                )
                UpdateState.UpToDate -> Triple(
                    Icons.Filled.CheckCircle,
                    stringResource(R.string.updates_up_to_date),
                    stringResource(if (prereleases) R.string.updates_up_to_date_newest else R.string.updates_up_to_date_stable),
                )
                is UpdateState.Available -> Triple(
                    Icons.Filled.NewReleases,
                    stringResource(R.string.updates_available),
                    stringResource(R.string.updates_available_detail, update.version.toString()),
                )
                is UpdateState.Failed -> Triple(Icons.Filled.ErrorOutline, stringResource(R.string.updates_failed), update.reason)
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
                headlineContent = { Text(stringResource(R.string.include_prereleases)) },
                supportingContent = { Text(stringResource(R.string.include_prereleases_detail)) },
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
                ) { Text(stringResource(R.string.download)) }
            } else {
                FilledTonalButton(
                    onClick = onCheck,
                    enabled = update != UpdateState.Checking,
                    modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag("check"),
                ) { Text(stringResource(if (update == UpdateState.Idle) R.string.check_for_updates else R.string.check_again)) }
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
