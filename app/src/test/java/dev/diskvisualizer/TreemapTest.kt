package dev.diskvisualizer

import dev.diskvisualizer.treemap.Tile
import dev.diskvisualizer.treemap.TreemapLayout
import dev.diskvisualizer.treemap.TreemapRenderer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TreemapTest {
    private val root = tree(
        mapOf(
            "DCIM" to mapOf("a.jpg" to 4_000L, "b.jpg" to 2_000L),
            "Movies" to mapOf("film.mp4" to 3_000L),
            "notes.txt" to 1_000L,
        ),
    )

    private fun leaves(t: Tile): List<Tile> = t.children?.flatMap { leaves(it) } ?: listOf(t)

    @Test
    fun everyFileGetsATileProportionalToItsSize() {
        val layout = TreemapLayout.build(root, 200, 100)
        val leaves = leaves(layout.top!!)
        assertEquals(4, leaves.size)
        val area = 200.0 * 100
        for (leaf in leaves) {
            val expected = leaf.node!!.size.toDouble() / root.size * area
            assertEquals(expected, (leaf.box.w * leaf.box.h).toDouble(), expected * 1e-3)
        }
    }

    @Test
    fun hitFindsTheDeepestTileAndTileForFindsNodes() {
        val layout = TreemapLayout.build(root, 200, 100)
        val film = root.child("Movies", "film.mp4")
        val tile = layout.tileFor(film)!!
        val hit = layout.hit(tile.box.x + tile.box.w / 2, tile.box.y + tile.box.h / 2)!!
        assertSame(film, hit.target)
        assertNull(layout.hit(-5f, 10f))
    }

    @Test
    fun manyTinyFilesAreGroupedSoTileCountStaysBounded() {
        val files = (0 until 20_000).associate { "f$it.bin" to 1L } + ("big.iso" to 1_000_000L)
        val big = tree(mapOf("data" to files))
        val layout = TreemapLayout.build(big, 100, 100)
        val leaves = leaves(layout.top!!)
        assertTrue("${leaves.size} leaves", leaves.size < 100 * 100 / TreemapLayout.MIN_AREA)
        val group = leaves.single { it.node == null }
        assertEquals(20_000, group.groupedCount)
        assertSame(big.child("data"), group.target)
    }

    @Test
    fun cushionRenderingShadesTilesAndFlatRenderingDoesNot() {
        val layout = TreemapLayout.build(root, 200, 100)
        val red = 0xFFFF0000.toInt()
        val cushion = TreemapRenderer.render(layout, 0, cushion = true) { red }
        assertTrue("cushions vary in brightness", cushion.toSet().size > 10)
        val flat = TreemapRenderer.render(layout, 0, cushion = false) { red }
        assertTrue(flat.toSet().size <= 2)
        assertTrue(flat.all { it != 0 })
        assertNotEquals(cushion[0], cushion[100 * 50 + 100])
    }

    @Test
    fun drawingInBandsGivesTheSamePixels() {
        val files = (1..400).associate { "f$it.bin" to it * 37L % 1_000 + 1 }
        val deep = tree(mapOf("a" to mapOf("b" to files, "c" to files), "d" to files, "e.iso" to 90_000L))
        val layout = TreemapLayout.build(deep, 301, 203, 4f)
        val color = { t: Tile -> t.box.hashCode() }
        for (cushion in listOf(true, false)) {
            val whole = TreemapRenderer.render(layout, 7, cushion, bands = 1, colorOf = color)
            for (bands in listOf(2, 7, 203, 500)) {
                assertArrayEquals("$bands bands", whole, TreemapRenderer.render(layout, 7, cushion, bands, color))
            }
        }
    }

    @Test
    fun emptyTreeHasNoTiles() {
        val empty = tree(mapOf("empty" to emptyMap<String, Any>()))
        assertNull(TreemapLayout.build(empty, 100, 100).top)
    }

    @Test
    fun framedFoldersKeepTheirFilesInsideTheGutter() {
        val frame = 4f
        val layout = TreemapLayout.build(root, 400, 200, frame)
        val top = layout.top!!
        val framed = top.children!!.filter { it.content != null }
        assertEquals(setOf("DCIM", "Movies"), framed.map { it.node!!.name }.toSet())
        for (f in framed) {
            val c = f.content!!
            assertEquals(f.box.x + frame, c.x, 1e-3f)
            assertEquals(f.box.w - 2 * frame, c.w, 1e-3f)
            for (leaf in leaves(f)) {
                val b = leaf.box
                assertTrue("$b inside $c", b.x >= c.x - 1e-3f && b.y >= c.y - 1e-3f && b.right <= c.right + 1e-3f && b.bottom <= c.bottom + 1e-3f)
            }
        }
        // Files directly in the view and the default layout have no frame.
        assertNull(top.children!!.single { it.node!!.name == "notes.txt" }.content)
        assertTrue(TreemapLayout.build(root, 400, 200).top!!.children!!.all { it.content == null })
    }
}
