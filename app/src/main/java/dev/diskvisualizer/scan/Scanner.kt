package dev.diskvisualizer.scan

import dev.diskvisualizer.model.Node
import java.util.concurrent.CancellationException
import java.util.concurrent.ForkJoinPool
import java.util.concurrent.RecursiveAction
import java.util.concurrent.atomic.AtomicLong

/** One directory entry, as returned by a [DirectoryLister]. Symlinks are reported, never followed. */
class Entry(
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val allocated: Long,
    val modified: Long,
)

/** Lists a directory. Returns null when it cannot be read. */
fun interface DirectoryLister {
    fun list(path: String): List<Entry>?
}

/** Live counters of a running scan, safe to read from any thread. */
class ScanProgress {
    val files = AtomicLong()
    val folders = AtomicLong()
    val bytes = AtomicLong()

    @Volatile
    var currentPath: String = ""

    @Volatile
    var cancelled = false
}

/**
 * Measures a folder tree. Folders are listed in parallel with a work-stealing pool, which keeps
 * every core busy on both wide and deep trees.
 */
class Scanner(
    private val lister: DirectoryLister,
    private val parallelism: Int = Runtime.getRuntime().availableProcessors().coerceIn(2, 8),
) {
    /**
     * Scans [path] into a new tree. [name] and [parent] let a rescanned subtree replace an existing
     * node; by default the result is a root named after its absolute path.
     *
     * @throws CancellationException if [ScanProgress.cancelled] is set while scanning.
     */
    fun scan(
        path: String,
        progress: ScanProgress = ScanProgress(),
        name: String = path,
        parent: Node? = null,
        modified: Long = 0,
    ): Node {
        val root = Node(name, parent, isDirectory = true)
        root.modified = modified
        val pool = ForkJoinPool(parallelism)
        try {
            pool.invoke(DirTask(root, path, progress))
        } finally {
            pool.shutdownNow()
        }
        if (progress.cancelled) throw CancellationException("Scan cancelled")
        return root
    }

    /**
     * Scans several folders into one tree. Its root is "/", and each folder is a child named after
     * its path without the leading slash, so every node's [Node.path] stays its real path.
     *
     * @throws CancellationException if [ScanProgress.cancelled] is set while scanning.
     */
    fun scanAll(
        paths: List<String>,
        progress: ScanProgress = ScanProgress(),
        modified: (String) -> Long = { 0 },
    ): Node {
        val root = Node("/", null, isDirectory = true)
        val tasks = paths.map { p ->
            val child = Node(p.removePrefix("/"), root, isDirectory = true)
            child.modified = modified(p)
            DirTask(child, p, progress)
        }
        progress.folders.addAndGet(tasks.size.toLong())
        val pool = ForkJoinPool(parallelism)
        try {
            pool.invoke(object : RecursiveAction() {
                override fun compute() {
                    invokeAll(tasks)
                }
            })
        } finally {
            pool.shutdownNow()
        }
        if (progress.cancelled) throw CancellationException("Scan cancelled")
        root.children = tasks.map { it.node }
        root.aggregate()
        return root
    }

    private inner class DirTask(
        val node: Node,
        private val path: String,
        private val progress: ScanProgress,
    ) : RecursiveAction() {
        override fun compute() {
            if (progress.cancelled) return
            progress.currentPath = path
            val entries = lister.list(path)
            if (entries == null) {
                node.unreadable = true
                return
            }
            val children = ArrayList<Node>(entries.size)
            val subtasks = ArrayList<DirTask>()
            var bytes = 0L
            var files = 0L
            for (e in entries) {
                val child = Node(e.name, node, e.isDirectory)
                child.modified = e.modified
                if (e.isDirectory) {
                    subtasks += DirTask(child, childPath(path, e.name), progress)
                } else {
                    child.size = e.size
                    child.allocated = e.allocated
                    child.fileCount = 1
                    bytes += e.size
                    files++
                }
                children += child
            }
            progress.files.addAndGet(files)
            progress.bytes.addAndGet(bytes)
            progress.folders.addAndGet(subtasks.size.toLong())
            if (subtasks.isNotEmpty()) invokeAll(subtasks)
            node.children = children
            node.aggregate()
        }
    }

    companion object {
        fun childPath(dir: String, name: String) = if (dir.endsWith('/')) dir + name else "$dir/$name"
    }
}
