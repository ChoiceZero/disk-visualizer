package dev.diskvisualizer.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.diskvisualizer.analysis.Analysis
import dev.diskvisualizer.model.Node
import dev.diskvisualizer.treemap.Tile
import dev.diskvisualizer.treemap.TreemapLayout
import dev.diskvisualizer.treemap.TreemapRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Rendered(val layout: TreemapLayout, val image: ImageBitmap)

/**
 * The square-based size map of [root]: every file is a tile whose area matches its size, colored
 * by file type and grouped by folder.
 */
@Composable
fun TreemapView(
    root: Node,
    version: Int,
    analysis: Analysis,
    cushion: Boolean,
    folderBorders: Boolean,
    highlightExtension: String?,
    selected: Node?,
    onSelect: (Node) -> Unit,
    onZoom: (Node) -> Unit,
    onLongPress: (Node) -> Unit,
    modifier: Modifier = Modifier,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val background = MaterialTheme.colorScheme.surfaceContainerLowest.toArgb()
    val rendered by produceState<Rendered?>(null, root, version, size, cushion, highlightExtension, analysis, background) {
        if (size.width == 0 || size.height == 0) return@produceState
        value = withContext(Dispatchers.Default) {
            val layout = TreemapLayout.build(root, size.width, size.height)
            val pixels = TreemapRenderer.render(layout, background, cushion) { tile -> tileColor(tile, analysis, highlightExtension) }
            val bitmap = Bitmap.createBitmap(pixels, size.width, size.height, Bitmap.Config.ARGB_8888)
            Rendered(layout, bitmap.asImageBitmap())
        }
    }
    val accents = MaterialTheme.colorScheme.let { listOf(it.primary, it.tertiary, it.secondary) }
    val density = LocalDensity.current
    val borderWidth = with(density) { 3.dp.toPx() }
    val borderRadius = with(density) { 10.dp.toPx() }
    val current by rememberUpdatedState(rendered)
    val select by rememberUpdatedState(onSelect)
    val zoom by rememberUpdatedState(onZoom)
    val longPress by rememberUpdatedState(onLongPress)

    Box(modifier.onSizeChanged { size = it }.testTag("treemap")) {
        Canvas(
            Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    fun hit(o: Offset): Tile? = current?.layout?.hit(o.x, o.y)
                    detectTapGestures(
                        onTap = { o -> hit(o)?.let { select(it.target) } },
                        onDoubleTap = { o -> hit(o)?.let { zoom(it.target) } },
                        onLongPress = { o -> hit(o)?.let { longPress(it.target) } },
                    )
                },
        ) {
            val r = rendered ?: return@Canvas
            drawImage(r.image)
            if (folderBorders) {
                // Outline each main folder of the view, so its files read as one group.
                val half = borderWidth / 2
                r.layout.top?.children?.filter { it.node?.isDirectory == true }?.forEachIndexed { i, t ->
                    val b = t.box
                    if (b.w < borderWidth * 4 || b.h < borderWidth * 4) return@forEachIndexed
                    drawRoundRect(
                        accents[i % accents.size],
                        Offset(b.x + half, b.y + half),
                        Size(b.w - borderWidth, b.h - borderWidth),
                        CornerRadius(minOf(borderRadius, b.w / 4, b.h / 4)),
                        style = Stroke(width = borderWidth),
                    )
                }
            }
            val sel = selected ?: return@Canvas
            if (sel !== r.layout.root && !r.layout.root.isAncestorOf(sel)) return@Canvas
            val tile = r.layout.tileFor(sel) ?: return@Canvas
            val b = tile.box
            // A dark and a light outline, visible on any tile color.
            drawRect(Color.Black, Offset(b.x, b.y), Size(b.w, b.h), style = Stroke(width = 9f))
            drawRect(Color.White, Offset(b.x, b.y), Size(b.w, b.h), style = Stroke(width = 4f))
        }
        if (root.size <= 0L) {
            Text(
                "Empty",
                Modifier.align(Alignment.Center),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun tileColor(tile: Tile, analysis: Analysis, highlight: String?): Int {
    val node = tile.node
    val color = when {
        node == null -> Analysis.GROUP_COLOR
        node.isDirectory -> Analysis.FOLDER_COLOR
        else -> analysis.colorOf(node.extension)
    }
    if (highlight == null) return color
    val matches = node != null && !node.isDirectory && node.extension == highlight
    return if (matches) color else dim(color)
}

/** A dark gray of the same lightness, so highlighted file types stand out. */
private fun dim(color: Int): Int {
    val r = (color shr 16) and 0xFF
    val g = (color shr 8) and 0xFF
    val b = color and 0xFF
    val l = ((r * 0.3 + g * 0.59 + b * 0.11) * 0.35).toInt()
    return (0xFF shl 24) or (l shl 16) or (l shl 8) or l
}
