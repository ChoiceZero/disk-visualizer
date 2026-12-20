package dev.diskvisualizer

import dev.diskvisualizer.R

import androidx.annotation.StringRes

import android.app.Application
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.diskvisualizer.analysis.Analysis
import dev.diskvisualizer.analysis.AppEntry
import dev.diskvisualizer.analysis.AppFilter
import dev.diskvisualizer.analysis.AppSort
import dev.diskvisualizer.analysis.spliceNode
import dev.diskvisualizer.analysis.writeCsv
import dev.diskvisualizer.model.Node
import dev.diskvisualizer.model.formatCount
import dev.diskvisualizer.scan.AppStorage
import dev.diskvisualizer.scan.AppUsage
import dev.diskvisualizer.scan.FileAccess
import dev.diskvisualizer.scan.LocalFiles
import dev.diskvisualizer.scan.ScanProgress
import dev.diskvisualizer.scan.Scanner
import dev.diskvisualizer.scan.Volume
import dev.diskvisualizer.scan.Volumes
import dev.diskvisualizer.shizuku.ShizukuAccess
import dev.diskvisualizer.shizuku.ShizukuState
import dev.diskvisualizer.update.UpdateState
import dev.diskvisualizer.update.checkForUpdate
import dev.diskvisualizer.update.includePrereleases
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.CancellationException

/** A scan that is running. */
class ActiveScan(val volume: Volume, val progress: ScanProgress, val startedAt: Long)

/** A finished scan. [apps] are the installed apps it lists, if any. */
class ScanSession(val volume: Volume, val root: Node, val durationMs: Long, val apps: List<AppUsage> = emptyList())

/** The panels beside the treemap. Files is not one: it opens as a sheet over the results. */
enum class Tab { Tree, Types, Apps }
enum class TreeSort(@StringRes val label: Int, @StringRes val menu: Int) {
    Size(R.string.sort_size, R.string.sort_by_size),
    Name(R.string.sort_name, R.string.sort_by_name),
    Files(R.string.sort_files, R.string.sort_by_files),
    Modified(R.string.sort_modified, R.string.sort_by_modified),
}

class DiskViewModel(app: Application) : AndroidViewModel(app) {
    val settings = Settings(app)
    val shizuku = ShizukuAccess(app)

    private val localFiles = LocalFiles()

    /** Through Shizuku when it is connected, so Android/data and Android/obb can be read and edited too. */
    val files: FileAccess get() = shizuku.files ?: localFiles
    private val scanner get() = Scanner(files)
    private val editLock = Mutex()

    /** A string in the language picked in Settings: this ViewModel outlives the activity that applies it. */
    private fun str(@StringRes id: Int, vararg args: Any): String =
        getApplication<Application>().withLanguage(settings.language).getString(id, *args)
    private var scanJob: Job? = null

    var volumes by mutableStateOf<List<Volume>>(emptyList())
        private set
    var activeScan by mutableStateOf<ActiveScan?>(null)
        private set
    var session by mutableStateOf<ScanSession?>(null)
        private set
    var analysis by mutableStateOf<Analysis?>(null)
        private set

    /** The latest update check, shown on the About screen. */
    var update by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    private var updateJob: Job? = null

    /** Whether update checks offer pre-releases, for an app at [currentVersion]. */
    fun includePrereleases(currentVersion: String) = includePrereleases(settings.prereleaseUpdates, currentVersion)

    /** Switches between pre-release and stable updates; an earlier result is for the other channel, so it is dropped. */
    fun setPrereleaseUpdates(value: Boolean) {
        settings.updatePrereleaseUpdates(value)
        updateJob?.cancel()
        update = UpdateState.Idle
    }

    fun checkForUpdates(currentVersion: String) {
        if (update == UpdateState.Checking) return
        update = UpdateState.Checking
        val prereleases = includePrereleases(currentVersion)
        updateJob = viewModelScope.launch { update = checkForUpdate(currentVersion, prereleases) }
    }

    /** Shows the home screen even when a scan result exists. */
    var showHome by mutableStateOf(true)
        private set

    /** Bumped after every edit of the tree, so views that read it redraw. */
    var treeVersion by mutableIntStateOf(0)
        private set

    /** The folder the treemap shows. */
    var focus by mutableStateOf<Node?>(null)
        private set
    var selected by mutableStateOf<Node?>(null)
        private set

    /** Bumped when the tree list should scroll to [selected]. */
    var revealToken by mutableIntStateOf(0)
        private set
    var expanded by mutableStateOf<Set<Node>>(emptySet())
        private set
    var treeSort by mutableStateOf(TreeSort.Size)
    var tab by mutableStateOf(Tab.Tree)
    /** Whether the largest-files sheet is open. */
    var filesOpen by mutableStateOf(false)
    var fileQuery by mutableStateOf("")
    /** The folder search of the tree panel; empty shows the whole tree. */
    var treeQuery by mutableStateOf("")

    /** The search, filter and order of the Apps views (the results tab and the screen from home). */
    var appQuery by mutableStateOf("")
    var appFilter by mutableStateOf(AppFilter.All)
    var appSort by mutableStateOf(AppSort.Size)

    /** Whether the Apps screen opened from home is showing. */
    var appsOpen by mutableStateOf(false)
        private set

    /** Every installed app for the Apps screen opened from home; null while loading. */
    var homeApps by mutableStateOf<List<AppEntry>?>(null)
        private set

    /** Internal shared storage, whose numbers the Apps screen opened from home compares apps with. */
    val internalVolume: Volume?
        get() {
            @Suppress("DEPRECATION")
            val primary = Environment.getExternalStorageDirectory().path
            return volumes.firstOrNull { it.path == primary } ?: volumes.firstOrNull { !it.removable }
        }

    fun openApps() {
        appsOpen = true
        homeApps = null
        reloadApps()
    }

    fun closeApps() {
        appsOpen = false
    }

    /** Reads every app's storage again; the current list stays on screen meanwhile. */
    fun reloadApps() {
        val app = getApplication<Application>()
        viewModelScope.launch {
            homeApps = withContext(Dispatchers.IO) { AppStorage.query(app).map(AppEntry::of) }
        }
    }

    /** A file type whose files the treemap shows in color while dimming the rest. */
    var highlightExtension by mutableStateOf<String?>(null)
    var busy by mutableStateOf<String?>(null)
        private set

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Folders only Shizuku can read (Android/data, system partitions…) that exist and are readable here. */
    var shizukuFolders by mutableStateOf<List<Volume>>(emptyList())
        private set

    /** Whether the app has usage access, so scans of internal storage list every installed app's storage. */
    var appStorageAccess by mutableStateOf(false)
        private set

    fun refreshVolumes() {
        volumes = Volumes.list(getApplication<Application>().withLanguage(settings.language))
        appStorageAccess = AppStorage.hasAccess(getApplication())
    }

    /** Grants usage access through Shizuku when it is connected; otherwise, or if that fails, calls [openSettings]. */
    fun requestAppStorageAccess(openSettings: () -> Unit) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            // A binder call that waits for the shell's appops command: off the main thread.
            val granted = withContext(Dispatchers.IO) { shizuku.grantUsageAccess(app.packageName) && AppStorage.hasAccess(app) }
            appStorageAccess = granted
            if (!granted) openSettings()
        }
    }

    /**
     * Where a scan of [volume] shows installed apps: under the root of a scan of internal storage, or
     * of a combined scan that holds it. Null when the scan has no place for them, or reads /data itself.
     */
    private fun appsPlacement(volume: Volume): String? {
        @Suppress("DEPRECATION")
        val primary = Environment.getExternalStorageDirectory().path
        return when {
            volume.parts.isNotEmpty() -> primary.takeIf { primary in volume.parts && volume.parts.none { it == "/data" } }
            volume.isWholeVolume && volume.path == primary -> primary
            else -> null
        }
    }

    /** Looks for the folders Shizuku can read; clears them while it isn't connected. */
    fun refreshShizukuFolders() {
        val access = shizuku.files
        if (access == null) {
            shizukuFolders = emptyList()
            return
        }
        val current = volumes
        val root = shizuku.isRoot
        viewModelScope.launch {
            shizukuFolders = withContext(Dispatchers.IO) {
                Volumes.privilegedFolders(current, root).filter { access.list(it.path) != null }
            }
        }
    }

    /** A scan that starts right after launch should not miss Shizuku because it is still connecting. */
    private suspend fun awaitShizuku() {
        if (shizuku.state != ShizukuState.Connecting) return
        withTimeoutOrNull(3_000) { while (shizuku.state == ShizukuState.Connecting) delay(50) }
    }

    override fun onCleared() {
        shizuku.close()
    }

    fun startScan(volume: Volume) {
        scanJob?.cancel()
        val progress = ScanProgress()
        val started = SystemClock.elapsedRealtime()
        activeScan = ActiveScan(volume, progress, started)
        showHome = false
        scanJob = viewModelScope.launch {
            try {
                awaitShizuku()
                // Asked for while the files are scanned: a few hundred apps take a moment.
                val primary = appsPlacement(volume)
                val apps = primary?.let { async(Dispatchers.IO) { AppStorage.query(getApplication()) } }
                val (root, result, usages) = withContext(Dispatchers.Default) {
                    val root = if (volume.parts.isNotEmpty()) {
                        scanner.scanAll(volume.parts, progress) { files.modified(it) ?: 0 }
                    } else {
                        scanner.scan(volume.path, progress, modified = files.modified(volume.path) ?: 0)
                    }
                    val usages = apps?.await().orEmpty()
                    if (usages.isNotEmpty()) {
                        val shared = if (volume.parts.isEmpty()) root else root.children.firstOrNull { it.path == primary }
                        AppStorage.addTo(root, usages, shared)
                    }
                    Triple(root, Analysis.of(root), usages)
                }
                session = ScanSession(volume, root, SystemClock.elapsedRealtime() - started, usages)
                analysis = result
                focus = root
                selected = null
                expanded = setOf(root)
                highlightExtension = null
                fileQuery = ""
                treeQuery = ""
                tab = Tab.Tree
                filesOpen = false
                treeVersion++
                hiddenFoldersNotice(root)?.let { _messages.send(it) }
            } catch (_: CancellationException) {
                if (session == null) showHome = true
            } finally {
                activeScan = null
            }
        }
    }

    fun cancelScan() {
        activeScan?.progress?.cancelled = true
        if (session == null) showHome = true
    }

    fun openHome() {
        showHome = true
    }

    fun openResults() {
        if (session != null) showHome = false
    }

    /** Selects a node. [reveal] expands the tree down to it and scrolls the list there. */
    fun select(node: Node?, reveal: Boolean = false) {
        selected = node
        if (node == null) return
        val f = focus
        if (f != null && f !== node && !f.isAncestorOf(node)) {
            focus = node.root
        }
        if (reveal) {
            expanded = expanded + node.lineage().dropLast(1)
            revealToken++
        }
    }

    fun zoom(node: Node) {
        focus = if (node.isDirectory) node else node.parent ?: node
        selected?.let { if (!focus!!.isAncestorOf(it) && it !== focus) selected = null }
    }

    fun zoomOut(): Boolean {
        val parent = focus?.parent ?: return false
        focus = parent
        return true
    }

    fun toggleExpanded(node: Node) {
        expanded = if (node in expanded) expanded - node else expanded + node
    }

    fun showFilesOfType(extension: String) {
        fileQuery = if (extension.isEmpty()) "" else "*.$extension"
        filesOpen = true
    }

    fun delete(node: Node) {
        if (node.isVirtual) return
        edit(node, str(R.string.msg_deleting, node.name)) {
            if (!files.delete(node.path)) {
                val replacement = if (node.isDirectory) rescan(node) else null
                spliceNode(node, replacement ?: node)
                str(R.string.msg_delete_partial, node.name)
            } else {
                spliceNode(node, null)
                str(R.string.msg_deleted, node.name)
            }
        }
    }

    fun refresh(node: Node) {
        if (node.isVirtual) return
        if (node.parent == null) {
            session?.let { startScan(it.volume) }
            return
        }
        edit(node, str(R.string.msg_rescanning, node.name)) {
            spliceNode(node, if (files.modified(node.path) != null) rescan(node) else null)
            str(R.string.msg_rescanned, node.name)
        }
    }

    private fun rescan(node: Node): Node =
        scanner.scan(node.path, name = node.name, parent = node.parent, modified = files.modified(node.path) ?: 0)

    /** Says so when Shizuku is connected but this device still hides Android/data or Android/obb from it. */
    private fun hiddenFoldersNotice(root: Node): String? {
        if (shizuku.files == null) return null
        val android = root.children.firstOrNull { it.isDirectory && it.name == "Android" } ?: return null
        val blocked = listOf("data", "obb").filter { name ->
            android.children.firstOrNull { it.isDirectory && it.name == name }?.unreadable == true
        }
        if (blocked.isEmpty()) return null
        return str(R.string.msg_shizuku_blocked, blocked.joinToString(str(R.string.list_or)) { "Android/$it" })
    }

    private fun edit(node: Node, label: String, work: () -> String) {
        val parent = node.parent ?: return
        viewModelScope.launch {
            editLock.withLock {
                busy = label
                try {
                    val (message, result) = withContext(Dispatchers.IO) {
                        val m = work()
                        m to Analysis.of(node.root)
                    }
                    analysis = result
                    // Nodes in a replaced subtree are no longer in the tree: fall back to the parent.
                    if (isDetached(focus)) focus = parent
                    if (isDetached(selected)) selected = null
                    treeVersion++
                    _messages.send(message)
                } catch (e: Exception) {
                    _messages.send(str(R.string.msg_failed, e.message ?: e.javaClass.simpleName))
                } finally {
                    busy = null
                }
            }
        }
    }

    private fun isDetached(n: Node?): Boolean {
        var cur = n ?: return false
        while (true) {
            val p = cur.parent ?: return false
            if (p.children.none { it === cur }) return true
            cur = p
        }
    }

    fun exportCsv(uri: Uri) {
        val root = session?.root ?: return
        viewModelScope.launch {
            busy = str(R.string.msg_exporting)
            try {
                val rows = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)!!.bufferedWriter().use { writeCsv(root, it) }
                }
                _messages.send(
                    getApplication<Application>().withLanguage(settings.language).resources
                        .getQuantityString(R.plurals.items_exported, rows, formatCount(rows)),
                )
            } catch (e: Exception) {
                _messages.send(str(R.string.msg_export_failed, e.message ?: e.javaClass.simpleName))
            } finally {
                busy = null
            }
        }
    }
}
