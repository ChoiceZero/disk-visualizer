package dev.diskvisualizer

import dev.diskvisualizer.model.Node

/** Builds trees in memory: a Long is a file of that size, a Map is a folder. */
fun tree(spec: Map<String, Any>, name: String = "/root", parent: Node? = null): Node {
    val node = Node(name, parent, isDirectory = true)
    node.children = spec.map { (childName, value) ->
        when (value) {
            is Long -> Node(childName, node, isDirectory = false).also {
                it.size = value
                it.allocated = value
                it.fileCount = 1
            }
            is Int -> error("use Long sizes")
            else -> {
                @Suppress("UNCHECKED_CAST")
                tree(value as Map<String, Any>, childName, node)
            }
        }
    }
    node.aggregate()
    return node
}

fun Node.child(vararg names: String): Node {
    var n = this
    for (name in names) n = n.children.first { it.name == name }
    return n
}
