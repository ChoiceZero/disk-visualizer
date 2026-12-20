package dev.diskvisualizer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings as SystemSettings
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.diskvisualizer.ui.AboutScreen
import dev.diskvisualizer.ui.AppsScreen
import dev.diskvisualizer.ui.DiskVisualizerTheme
import dev.diskvisualizer.ui.HomeScreen
import dev.diskvisualizer.ui.ResultsScreen
import dev.diskvisualizer.ui.ScanningScreen
import dev.diskvisualizer.ui.SettingsDialog
import dev.diskvisualizer.ui.isDark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val vm: DiskViewModel by viewModels()

    // The language picked in Settings; empty follows the device. Strings, dates and numbers all read from this context.
    override fun attachBaseContext(newBase: Context) {
        val tag = Settings(newBase).language
        if (tag.isNotEmpty()) Locale.setDefault(Locale.forLanguageTag(tag))
        super.attachBaseContext(newBase.withLanguage(tag))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val dark = isDark(vm.settings.themeMode)
            // The status and navigation bar icons follow the app's theme, not just the system's.
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            DiskVisualizerTheme(mode = vm.settings.themeMode, palette = vm.settings.palette) {
                App(vm)
            }
        }
    }
}

fun hasStorageAccess(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= 30) {
        Environment.isExternalStorageManager()
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
    }

@Composable
private fun App(vm: DiskViewModel) {
    val context = LocalContext.current
    var permitted by remember { mutableStateOf(hasStorageAccess(context)) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    val version = remember { appVersion(context) }
    LifecycleResumeEffect(Unit) {
        permitted = hasStorageAccess(context)
        vm.refreshVolumes()
        vm.shizuku.update()
        onPauseOrDispose {}
    }
    LaunchedEffect(vm.shizuku.state, vm.volumes) { vm.refreshShizukuFolders() }
    val legacyRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permitted = hasStorageAccess(context)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let(vm::exportCsv)
    }

    val scan = vm.activeScan
    when {
        aboutOpen -> AboutScreen(
            version = version,
            update = vm.update,
            prereleases = vm.includePrereleases(version),
            onPrereleasesChange = vm::setPrereleaseUpdates,
            onCheckForUpdates = { vm.checkForUpdates(version) },
            onBack = { aboutOpen = false },
        )
        scan != null && !vm.showHome -> ScanningScreen(scan, onCancel = vm::cancelScan)
        vm.appsOpen -> AppsScreen(
            apps = vm.homeApps,
            usedBytes = vm.internalVolume?.usedBytes ?: 0,
            grid = vm.settings.appsGrid,
            query = vm.appQuery,
            filter = vm.appFilter,
            sort = vm.appSort,
            onGrid = vm.settings::updateAppsGrid,
            onQuery = { vm.appQuery = it },
            onFilter = { vm.appFilter = it },
            onSort = { vm.appSort = it },
            onReload = vm::reloadApps,
            onBack = vm::closeApps,
        )
        vm.showHome || vm.session == null -> HomeScreen(
            volumes = vm.volumes,
            hasPermission = permitted,
            hasResults = vm.session != null,
            shizuku = vm.shizuku.state,
            shizukuFolders = vm.shizukuFolders,
            appStorage = vm.appStorageAccess,
            listFolder = { vm.files.list(it) },
            onRequestShizuku = vm.shizuku::requestPermission,
            // Shizuku can grant usage access at once; otherwise the user turns it on in Settings.
            onRequestAppStorage = { vm.requestAppStorageAccess { requestUsageAccess(context) } },
            onOpenApps = vm::openApps,
            onRequestPermission = {
                if (Build.VERSION.SDK_INT >= 30) {
                    requestAllFilesAccess(context)
                } else {
                    legacyRequest.launch(
                        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE),
                    )
                }
            },
            onScan = vm::startScan,
            onOpenResults = vm::openResults,
            onOpenSettings = { settingsOpen = true },
            onOpenAbout = { aboutOpen = true },
        )
        else -> ResultsScreen(
            vm,
            onExport = {
                val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                exportLauncher.launch("disk-visualizer-$stamp.csv")
            },
            onOpenSettings = { settingsOpen = true },
            onOpenAbout = { aboutOpen = true },
        )
    }
    if (settingsOpen) SettingsDialog(vm.settings) { settingsOpen = false }
}

private fun appVersion(context: Context): String =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"

private fun requestUsageAccess(context: Context) {
    val app = Intent(SystemSettings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${context.packageName}"))
    try {
        context.startActivity(app)
    } catch (_: Exception) {
        context.startActivity(Intent(SystemSettings.ACTION_USAGE_ACCESS_SETTINGS))
    }
}

private fun requestAllFilesAccess(context: Context) {
    val app = Intent(SystemSettings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
    try {
        context.startActivity(app)
    } catch (_: Exception) {
        context.startActivity(Intent(SystemSettings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
    }
}
