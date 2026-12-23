package dev.diskvisualizer.ui

import androidx.annotation.RawRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.R

private class Library(val name: String, val license: String, val copyright: String, @RawRes val text: Int)

// Everything in the release APK. Update it when a dependency changes: `gradlew :app:dependencies`.
private val libraries = listOf(
    Library("AndroidX and Jetpack Compose", "Apache 2.0", "The Android Open Source Project", R.raw.license_apache),
    Library("Kotlin, kotlinx.coroutines, JetBrains annotations", "Apache 2.0", "JetBrains s.r.o. and contributors", R.raw.license_apache),
    Library("Guava ListenableFuture", "Apache 2.0", "The Guava Authors", R.raw.license_apache),
    Library("JSpecify", "Apache 2.0", "The JSpecify Authors", R.raw.license_apache),
    Library("Poko annotations", "Apache 2.0", "Drew Hamilton", R.raw.license_apache),
    Library("Material Color Utilities", "Apache 2.0", "Google LLC", R.raw.license_apache),
    Library("MaterialKolor", "MIT", "Jordon de Hoog", R.raw.license_materialkolor),
    Library("Shizuku API", "MIT", "RikkaW", R.raw.license_shizuku),
)

/** Joins the hard-wrapped lines of a license file, keeping its paragraphs, so it wraps to the screen. */
internal fun reflow(text: String): String =
    text.trim().split(Regex("\n\\s*\n")).joinToString("\n\n") { p -> p.lines().joinToString(" ") { it.trim() } }

/** The open source libraries in the app; tapping one unfolds its license. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LicensesDialog(onDismiss: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val resources = LocalResources.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.licenses)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                libraries.forEachIndexed { i, library ->
                    val expanded = open == library.name
                    SegmentedListItem(
                        onClick = { open = if (expanded) null else library.name },
                        shapes = ListItemDefaults.segmentedShapes(i, libraries.size),
                        colors = groupColors(MaterialTheme.colorScheme.surfaceContainerHighest),
                        supportingContent = { Text("${library.license} · ${library.copyright}") },
                        trailingContent = { Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null) },
                        modifier = Modifier.testTag("license:${library.name}"),
                    ) { Text(library.name) }
                    if (expanded) {
                        val text = remember(library.text) {
                            reflow(resources.openRawResource(library.text).bufferedReader().use { it.readText() })
                        }
                        Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}
