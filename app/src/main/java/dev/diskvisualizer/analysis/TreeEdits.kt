package dev.diskvisualizer.analysis

import dev.diskvisualizer.model.Node

/**
 * Puts [replacement] where [old] was (or just removes [old] when null) and fixes the totals of
 * every ancestor. Children lists are replaced rather than changed, so readers never see a list
 * mid-edit.
 */
fun spliceNode(old: Node, replacement: Node?) {
    val parent = requireNotNull(old.parent) { "The scan root cannot be replaced" }
    require(replacement == null || replacement.parent === parent)
    parent.children = buildList {
        for (c in parent.children) {
            if (c === old) replacement?.let { add(it) } else add(c)
        }
    }
    var n: Node? = parent
    while (n != null) {
        n.aggregate()
        n = n.parent
    }
}
