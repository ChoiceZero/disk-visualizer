package dev.diskvisualizer.analysis

import dev.diskvisualizer.model.Node
import dev.diskvisualizer.model.forEachNode
import java.io.Writer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** Totals for one file extension ("" = files without one). */
class ExtensionStat(
    val extension: String,
    val size: Long,
    val allocated: Long,
    val count: Int,
    val color: Int,
)

/** Everything derived from a scanned tree: file types, the flat file list and treemap colors. */
class Analysis(
    val extensions: List<ExtensionStat>,
    /** Every file, largest first. */
    val files: List<Node>,
    private val colors: Map<String, Int>,
) {
    fun colorOf(extension: String): Int = colors[extension] ?: fallbackColor(extension)

    companion object {
        fun of(root: Node): Analysis {
            val files = ArrayList<Node>(maxOf(16, root.fileCount))
            class Acc {
                var size = 0L
                var allocated = 0L
                var count = 0
            }
            val byExt = HashMap<String, Acc>()
            root.forEachNode { n ->
                if (!n.isDirectory) {
                    files += n
                    val a = byExt.getOrPut(n.extension) { Acc() }
                    a.size += n.size
                    a.allocated += n.allocated
                    a.count++
                }
            }
            files.sortWith(Node.BY_SIZE)
            val ranked = byExt.entries.sortedWith(
                compareByDescending<Map.Entry<String, Acc>> { it.value.size }.thenBy { it.key },
            )
            val colors = HashMap<String, Int>()
            var paletteIndex = 0
            for ((ext, _) in ranked) {
                colors[ext] = when {
                    ext.isEmpty() -> NO_EXTENSION_COLOR
                    paletteIndex < PALETTE.size -> PALETTE[paletteIndex++]
                    else -> fallbackColor(ext)
                }
            }
            val stats = ranked.map { (ext, a) -> ExtensionStat(ext, a.size, a.allocated, a.count, colors.getValue(ext)) }
            return Analysis(stats, files, colors)
        }

        const val NO_EXTENSION_COLOR = 0xFFB0B0B0.toInt()
        const val FOLDER_COLOR = 0xFFC9C2D3.toInt()
        const val GROUP_COLOR = 0xFF9A9A9A.toInt()

        /** Distinct, bright colors for the largest file types. */
        val PALETTE = intArrayOf(
            0xFF4FC3F7.toInt(), 0xFFFF8A65.toInt(), 0xFF81C784.toInt(), 0xFFFFD54F.toInt(),
            0xFFBA68C8.toInt(), 0xFFE57373.toInt(), 0xFF4DB6AC.toInt(), 0xFF7986CB.toInt(),
            0xFFF06292.toInt(), 0xFFAED581.toInt(), 0xFFFFB74D.toInt(), 0xFF64B5F6.toInt(),
            0xFFDCE775.toInt(), 0xFF9575CD.toInt(), 0xFF4DD0E1.toInt(), 0xFFA1887F.toInt(),
            0xFFFFF176.toInt(), 0xFF90A4AE.toInt(), 0xFFFF80AB.toInt(), 0xFF69F0AE.toInt(),
        )

        /** A stable color for the long tail of file types, derived from the extension. */
        fun fallbackColor(extension: String): Int {
            val hue = (abs(extension.hashCode()) % 360).toFloat()
            return hsv(hue, 0.45f, 0.85f)
        }

        private fun hsv(h: Float, s: Float, v: Float): Int {
            val c = v * s
            val x = c * (1 - abs((h / 60f) % 2 - 1))
            val m = v - c
            val (r, g, b) = when ((h / 60f).toInt()) {
                0 -> Triple(c, x, 0f)
                1 -> Triple(x, c, 0f)
                2 -> Triple(0f, c, x)
                3 -> Triple(0f, x, c)
                4 -> Triple(x, 0f, c)
                else -> Triple(c, 0f, x)
            }
            fun ch(f: Float) = ((f + m) * 255).toInt().coerceIn(0, 255)
            return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
        }
    }
}

/**
 * A file search. Space-separated terms must all match. A term with `*` or `?` is a wildcard
 * pattern for the whole name (`*.mp4`); other terms match anywhere in the name. Terms with a `/`
 * are matched against the full path instead. Matching ignores case.
 */
class FileQuery(text: String) {
    private val terms: List<(Node) -> Boolean> =
        text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.map { term -> matcher(term) }

    val isEmpty get() = terms.isEmpty()

    fun matches(node: Node): Boolean = terms.all { it(node) }

    companion object {
        private fun matcher(term: String): (Node) -> Boolean {
            val onPath = '/' in term
            if ('*' in term || '?' in term) {
                val regex = globToRegex(term)
                return { n -> regex.matches(if (onPath) n.path else n.name) }
            }
            return { n -> (if (onPath) n.path else n.name).contains(term, ignoreCase = true) }
        }

        fun globToRegex(glob: String): Regex {
            val sb = StringBuilder()
            for (ch in glob) {
                when (ch) {
                    '*' -> sb.append(".*")
                    '?' -> sb.append('.')
                    else -> sb.append(Regex.escape(ch.toString()))
                }
            }
            return Regex(sb.toString(), RegexOption.IGNORE_CASE)
        }
    }
}

private val CSV_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault())

/** Writes every file and folder of the tree as CSV, one row per item, parents first. */
fun writeCsv(root: Node, out: Writer): Int {
    var rows = 0
    out.write("Path,Type,Size,Allocated,Modified,Files,Folders\n")
    root.forEachNode { n ->
        out.write(csvField(n.path))
        out.write(if (n.isDirectory) ",Folder," else ",File,")
        val modified = if (n.modified > 0) CSV_DATE.format(Instant.ofEpochMilli(n.modified)) else ""
        out.write("${n.size},${n.allocated},$modified,${n.fileCount},${n.folderCount}\n")
        rows++
    }
    out.flush()
    return rows
}

private fun csvField(s: String): String =
    if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
