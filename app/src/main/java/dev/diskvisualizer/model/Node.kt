package dev.diskvisualizer.model

/**
 * One file or folder of a scan. Folders hold the totals of everything below them.
 *
 * The tree is read by the UI while edits (delete, refresh) run in the background, so [children]
 * is replaced, never mutated in place: a reader always sees a complete list.
 */
class Node(
    /** File name; for the scan root, its absolute path. */
    val name: String,
    val parent: Node?,
    val isDirectory: Boolean,
) {
    /** Logical size in bytes (sum of the subtree for folders). */
    var size: Long = 0

    /** Bytes taken on disk (sum of the subtree for folders). */
    var allocated: Long = 0

    /** Last modification time, epoch milliseconds. */
    var modified: Long = 0

    /** Files in the subtree (1 for a file). */
    var fileCount: Int = 0

    /** Folders in the subtree, not counting this one. */
    var folderCount: Int = 0

    /** True when the folder could not be listed (permission denied, I/O error). */
    var unreadable: Boolean = false

    /**
     * Set on nodes that stand for an installed app's storage as Android reports it, rather than
     * real files: the app's package name, or "" for the folder of all apps. They have no real path,
     * so they can't be opened, shared, rescanned or deleted.
     */
    var appPackage: String? = null

    val isVirtual: Boolean get() = appPackage != null

    /** Sorted by size, largest first. */
    @Volatile
    var children: List<Node> = emptyList()

    val path: String
        get() {
            val parts = ArrayList<String>()
            var n: Node? = this
            while (n != null) {
                parts += n.name
                n = n.parent
            }
            val sb = StringBuilder()
            for (i in parts.indices.reversed()) {
                val part = parts[i]
                if (sb.isNotEmpty() && sb.last() != '/') sb.append('/')
                sb.append(part)
            }
            return sb.toString()
        }

    /** Lowercase extension without the dot, or "" for folders and files without one. */
    val extension: String
        get() = when {
            isDirectory -> ""
            isVirtual -> APP_STORAGE
            else -> extensionOf(name)
        }

    val depth: Int
        get() {
            var d = 0
            var n = parent
            while (n != null) {
                d++
                n = n.parent
            }
            return d
        }

    val root: Node
        get() {
            var n = this
            while (true) n = n.parent ?: return n
        }

    fun isAncestorOf(other: Node): Boolean {
        var n: Node? = other.parent
        while (n != null) {
            if (n === this) return true
            n = n.parent
        }
        return false
    }

    /** Ancestors from the root down to this node, both included. */
    fun lineage(): List<Node> {
        val list = ArrayList<Node>()
        var n: Node? = this
        while (n != null) {
            list += n
            n = n.parent
        }
        list.reverse()
        return list
    }

    /** Recomputes this folder's totals from its children and sorts them. */
    fun aggregate() {
        var s = 0L
        var a = 0L
        var files = 0
        var folders = 0
        for (c in children) {
            s += c.size
            a += c.allocated
            if (c.isDirectory) {
                files += c.fileCount
                folders += c.folderCount + 1
            } else {
                files += 1
            }
        }
        size = s
        allocated = a
        fileCount = files
        folderCount = folders
        children = children.sortedWith(BY_SIZE)
    }

    override fun toString() = "Node($name, $size)"

    companion object {
        /** The [extension] of an app's storage (its code, data and cache), so file types keep it apart. */
        const val APP_STORAGE = "app storage"

        val BY_SIZE: Comparator<Node> = compareByDescending<Node> { it.size }.thenBy { it.name }

        fun extensionOf(name: String): String {
            val dot = name.lastIndexOf('.')
            if (dot <= 0 || dot == name.length - 1) return ""
            return name.substring(dot + 1).lowercase()
        }
    }
}

/** Visits every node of the subtree, parents before children. */
inline fun Node.forEachNode(action: (Node) -> Unit) {
    val stack = ArrayDeque<Node>()
    stack.addLast(this)
    while (stack.isNotEmpty()) {
        val n = stack.removeLast()
        action(n)
        val ch = n.children
        for (i in ch.indices.reversed()) stack.addLast(ch[i])
    }
}
