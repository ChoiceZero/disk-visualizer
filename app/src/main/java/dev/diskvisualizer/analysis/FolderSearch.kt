package dev.diskvisualizer.analysis

import dev.diskvisualizer.model.Node

/** The folders of a tree that match a search, and the folders that lead to them. */
class FolderSearch(
    /** Matching folders. The scan root never matches. */
    val matches: Set<Node>,
    /** Folders with a match somewhere below them: the tree opens these to show the matches. */
    val containing: Set<Node>,
) {
    val isEmpty get() = matches.isEmpty()

    companion object {
        /** Finds the folders below [root] whose name (or path, for terms with a `/`) matches [query]. */
        fun of(root: Node, query: FileQuery): FolderSearch {
            val matches = HashSet<Node>()
            val containing = HashSet<Node>()
            val stack = ArrayDeque<Node>()
            for (c in root.children) if (c.isDirectory) stack.addLast(c)
            while (stack.isNotEmpty()) {
                val n = stack.removeLast()
                if (query.matches(n)) {
                    matches += n
                    var p = n.parent
                    // Stop at the first folder already known to lead to a match: the rest is marked too.
                    while (p != null && containing.add(p)) p = p.parent
                }
                for (c in n.children) if (c.isDirectory) stack.addLast(c)
            }
            return FolderSearch(matches, containing)
        }
    }
}
