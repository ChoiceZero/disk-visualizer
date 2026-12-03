package dev.diskvisualizer

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.diskvisualizer.analysis.Analysis
import dev.diskvisualizer.analysis.spliceNode
import dev.diskvisualizer.analysis.writeCsv
import dev.diskvisualizer.model.Node
import dev.diskvisualizer.model.formatCount
import dev.diskvisualizer.scan.AndroidLister
import dev.diskvisualizer.scan.ScanProgress
import dev.diskvisualizer.scan.Scanner
import dev.diskvisualizer.scan.Volume
import dev.diskvisualizer.scan.Volumes
import dev.diskvisualizer.shizuku.ShizukuAccess
import dev.diskvisualizer.update.UpdateState
import dev.diskvisualizer.update.checkForUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.CancellationException

/** A scan that is running. */
class ActiveScan(val volume: Volume, val progress: ScanProgress, val startedAt: Long)

/** A finished scan. */
class ScanSession(val volume: Volume, val root: Node, val durationMs: Long)

/** The panels beside the treemap. Files is not one: it opens as a sheet over the results. */
enum class Tab { Tree, Types }
enum class TreeSort { Size, Name, Files, Modified }

class DiskViewModel(app: Application) : AndroidViewModel(app) {
    val settings = Settings(app)
    val shizuku = ShizukuAccess(app)

    // Through Shizuku when it is connected, so Android/data and Android/obb are measured too.
    private val scanner get() = Scanner(shizuku.lister ?: AndroidLister())
    private val editLock = Mutex()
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

    fun checkForUpdates(currentVersion: String) {
        if (update == UpdateState.Checking) return
        update = UpdateState.Checking
        viewModelScope.launch { update = checkForUpdate(currentVersion) }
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

    /** A file type whose files the treemap shows in color while dimming the rest. */
    var highlightExtension by mutableStateOf<String?>(null)
    var busy by mutableStateOf<String?>(null)
        private set

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun refreshVolumes() {
        volumes = Volumes.list(getApplication())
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
                val (root, result) = withContext(Dispatchers.Default) {
                    val root = scanner.scan(volume.path, progress, modified = File(volume.path).lastModified())
                    root to Analysis.of(root)
                }
                session = ScanSession(volume, root, SystemClock.elapsedRealtime() - started)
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

    fun delete(node: Node) = edit(node, "Deleting ${node.name}…") {
        val file = File(node.path)
        file.deleteRecursively()
        if (file.exists()) {
            val replacement = if (node.isDirectory) rescan(node) else null
            spliceNode(node, replacement ?: node)
            "Some items in ${node.name} could not be deleted"
        } else {
            spliceNode(node, null)
            "Deleted ${node.name}"
        }
    }

    fun refresh(node: Node) {
        if (node.parent == null) {
            session?.let { startScan(it.volume) }
            return
        }
        edit(node, "Rescanning ${node.name}…") {
            val file = File(node.path)
            spliceNode(node, if (file.exists()) rescan(node) else null)
            "Rescanned ${node.name}"
        }
    }

    private fun rescan(node: Node): Node =
        scanner.scan(node.path, name = node.name, parent = node.parent, modified = File(node.path).lastModified())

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
                    _messages.send("Failed: ${e.message ?: e.javaClass.simpleName}")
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
            busy = "Exporting…"
            try {
                val rows = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)!!.bufferedWriter().use { writeCsv(root, it) }
                }
                _messages.send("Exported ${formatCount(rows)} items")
            } catch (e: Exception) {
                _messages.send("Export failed: ${e.message ?: e.javaClass.simpleName}")
            } finally {
                busy = null
            }
        }
    }
}
