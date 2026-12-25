package dev.diskvisualizer.treemap

import dev.diskvisualizer.model.Node
import java.util.IdentityHashMap
import java.util.stream.IntStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * One rectangle of a treemap. [node] is null for a tile that groups the many items of [owner] too
 * small to draw on their own.
 */
class Tile(
    val node: Node?,
    val owner: Node,
    val box: Box,
    val depth: Int,
    val children: Array<Tile>?,
    val groupedCount: Int = 0,
    val groupedSize: Long = 0,
    /** For a framed folder: the area inside its frame, where its children are laid out. */
    val content: Box? = null,
) {
    /** The node a tap on this tile selects. */
    val target: Node get() = node ?: owner
}

/** A laid-out treemap of [root] in a [width] × [height] pixel area. */
class TreemapLayout(val root: Node, val width: Int, val height: Int, val top: Tile?) {
    private val byNode = IdentityHashMap<Node, Tile>()

    init {
        top?.let { index(it) }
    }

    private fun index(t: Tile) {
        t.node?.let { byNode[it] = t }
        t.children?.forEach { index(it) }
    }

    /** The tile drawn for [node], or for its nearest ancestor that was drawn. */
    fun tileFor(node: Node): Tile? {
        var n: Node? = node
        while (n != null) {
            byNode[n]?.let { return it }
            n = n.parent
        }
        return null
    }

    /** The deepest tile under the point. */
    fun hit(px: Float, py: Float): Tile? {
        var t = top ?: return null
        if (!t.box.contains(px, py)) return null
        while (true) {
            val next = t.children?.firstOrNull { it.box.contains(px, py) } ?: return t
            t = next
        }
    }

    companion object {
        /** Items smaller than this many square pixels are grouped into one tile per folder. */
        const val MIN_AREA = 6f

        /**
         * Lays out [root]. With a [frame] above zero, each main folder of the view (the folders
         * directly in [root]) keeps a gutter that wide on every side for a border, and its contents
         * are laid out inside it.
         */
        fun build(root: Node, width: Int, height: Int, frame: Float = 0f): TreemapLayout {
            if (width <= 0 || height <= 0 || root.size <= 0) return TreemapLayout(root, width, height, null)
            val top = layout(root, root, Box(0f, 0f, width.toFloat(), height.toFloat()), 0, frame)
            return TreemapLayout(root, width, height, top)
        }

        /** Folders smaller than this many frame widths on a side are left unframed. */
        const val MIN_FRAMED_SIDE = 6f

        private fun layout(node: Node, owner: Node, box: Box, depth: Int, frame: Float): Tile {
            val kids = node.children
            if (!node.isDirectory || kids.isEmpty() || box.w < 2f || box.h < 2f || node.size <= 0) {
                return Tile(node, owner, box, depth, null)
            }
            val framed = depth == 1 && frame > 0f && box.w >= frame * MIN_FRAMED_SIDE && box.h >= frame * MIN_FRAMED_SIDE
            val inner = if (framed) Box(box.x + frame, box.y + frame, box.w - 2 * frame, box.h - 2 * frame) else box
            val area = inner.w * inner.h
            val total = node.size.toDouble()
            val shown = ArrayList<Node>()
            var restSize = 0L
            var restCount = 0
            for (c in kids) {
                if (c.size <= 0) continue
                if (restCount == 0 && c.size / total * area >= MIN_AREA) {
                    shown += c
                } else {
                    restSize += c.size
                    restCount++
                }
            }
            val weights = LongArray(shown.size + if (restCount > 0) 1 else 0)
            for (i in shown.indices) weights[i] = shown[i].size
            if (restCount > 0) weights[shown.size] = restSize
            // The grouped remainder is not necessarily the smallest weight; keep the order sorted.
            val order = weights.indices.sortedByDescending { weights[it] }
            val sorted = LongArray(weights.size) { weights[order[it]] }
            val boxes = squarify(sorted, inner)
            val tiles = arrayOfNulls<Tile>(weights.size)
            for ((pos, idx) in order.withIndex()) {
                val b = boxes[pos]
                tiles[pos] = if (idx < shown.size) {
                    layout(shown[idx], node, b, depth + 1, frame)
                } else {
                    Tile(null, node, b, depth + 1, null, restCount, restSize)
                }
            }
            @Suppress("UNCHECKED_CAST")
            return Tile(node, owner, box, depth, tiles as Array<Tile>, content = if (framed) inner else null)
        }
    }
}

/**
 * Renders a treemap to ARGB pixels. With [cushion] it uses van Wijk & van de Wetering's cushion
 * shading, where every nesting level adds a ridge, so the hierarchy reads without borders.
 */
object TreemapRenderer {
    private const val HEIGHT = 0.5f
    private const val FACTOR = 0.75f
    private const val AMBIENT = 0.42f
    private const val DIFFUSE = 0.68f

    // Light from the top left, mostly from the front.
    private val LX: Float
    private val LY: Float
    private val LZ: Float

    init {
        val x = -1f
        val y = -2f
        val z = 10f
        val len = sqrt(x * x + y * y + z * z)
        LX = x / len
        LY = y / len
        LZ = z / len
    }

    /**
     * The pixels of [layout], row by row. They are drawn in [bands] of rows, one per processor core,
     * so [colorOf] is called from several threads.
     */
    fun render(
        layout: TreemapLayout,
        background: Int,
        cushion: Boolean,
        bands: Int = Runtime.getRuntime().availableProcessors(),
        colorOf: (Tile) -> Int,
    ): IntArray {
        val w = layout.width
        val h = layout.height
        val px = IntArray(max(0, w * h)) { background }
        val top = layout.top ?: return px
        IntStream.range(0, bands).parallel().forEach { i ->
            draw(top, px, w, h * i / bands, h * (i + 1) / bands, FloatArray(4), HEIGHT, cushion, colorOf)
        }
        return px
    }

    /** Draws the part of [t] between the rows [from] and [to]. */
    private fun draw(
        t: Tile,
        px: IntArray,
        w: Int,
        from: Int,
        to: Int,
        surface: FloatArray,
        height: Float,
        cushion: Boolean,
        colorOf: (Tile) -> Int,
    ) {
        val b = t.box
        val y0 = b.y.roundToInt()
        val y1 = b.bottom.roundToInt()
        // One more row on each side: a tile inside can round past its folder's edge.
        if (y1 < from - 1 || y0 > to + 1) return
        val s = surface.copyOf()
        if (cushion) {
            addRidge(b.x, b.right, height, s, 0)
            addRidge(b.y, b.bottom, height, s, 2)
        }
        val children = t.children
        if (children != null) {
            for (c in children) draw(c, px, w, from, to, s, height * FACTOR, cushion, colorOf)
            return
        }
        val color = colorOf(t)
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val bl = color and 0xFF
        val x0 = b.x.roundToInt().coerceIn(0, w)
        val x1 = b.right.roundToInt().coerceIn(0, w)
        val top = y0.coerceIn(from, to)
        val bottom = y1.coerceIn(from, to)
        if (x0 >= x1 || top >= bottom) return
        if (!cushion) {
            val edge = shade(r, g, bl, 0.6f)
            val fill = 0xFF000000.toInt() or (r shl 16) or (g shl 8) or bl
            for (y in top until bottom) {
                val row = y * w
                for (x in x0 until x1) {
                    px[row + x] = if (x == x0 || y == y0) edge else fill
                }
            }
            return
        }
        val s1x = s[0]
        val s2x = s[1]
        val s1y = s[2]
        val s2y = s[3]
        for (y in top until bottom) {
            val ny = -(2f * s2y * (y + 0.5f) + s1y)
            val row = y * w
            for (x in x0 until x1) {
                val nx = -(2f * s2x * (x + 0.5f) + s1x)
                val cos = (nx * LX + ny * LY + LZ) / sqrt(nx * nx + ny * ny + 1f)
                px[row + x] = shade(r, g, bl, AMBIENT + DIFFUSE * max(0f, cos))
            }
        }
    }

    private fun addRidge(x1: Float, x2: Float, h: Float, s: FloatArray, at: Int) {
        val d = x2 - x1
        if (d <= 0f) return
        s[at] += 4f * h * (x2 + x1) / d
        s[at + 1] -= 4f * h / d
    }

    private fun shade(r: Int, g: Int, b: Int, f: Float): Int {
        val rr = min(255, (r * f).toInt())
        val gg = min(255, (g * f).toInt())
        val bb = min(255, (b * f).toInt())
        return (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
    }
}
