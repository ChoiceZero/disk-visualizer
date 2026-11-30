package dev.diskvisualizer

import dev.diskvisualizer.treemap.Box
import dev.diskvisualizer.treemap.squarify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max

class SquarifyTest {
    private val bounds = Box(0f, 0f, 600f, 400f)

    @Test
    fun areasAreProportionalAndFillTheBounds() {
        val weights = longArrayOf(6, 6, 4, 3, 2, 2, 1)
        val boxes = squarify(weights, bounds)
        val total = weights.sum().toDouble()
        for (i in weights.indices) {
            val expected = weights[i] / total * bounds.w * bounds.h
            assertEquals(expected, (boxes[i].w * boxes[i].h).toDouble(), expected * 1e-3)
        }
        assertEquals(bounds.w * bounds.h, boxes.sumOf { (it.w * it.h).toDouble() }.toFloat(), 1f)
    }

    @Test
    fun boxesStayInsideAndDoNotOverlap() {
        val weights = LongArray(200) { (1000 - it * 4).toLong() }
        val boxes = squarify(weights, bounds)
        for (b in boxes) {
            assertTrue(b.x >= -0.01f && b.y >= -0.01f && b.right <= 600.01f && b.bottom <= 400.01f)
        }
        for (i in boxes.indices) for (j in i + 1 until boxes.size) {
            val a = boxes[i]
            val b = boxes[j]
            val ox = minOf(a.right, b.right) - maxOf(a.x, b.x)
            val oy = minOf(a.bottom, b.bottom) - maxOf(a.y, b.y)
            assertTrue("boxes $i and $j overlap", ox <= 0.01f || oy <= 0.01f)
        }
    }

    @Test
    fun tilesAreRoughlySquare() {
        val weights = LongArray(50) { 100L }
        val boxes = squarify(weights, bounds)
        val worst = boxes.maxOf { max(it.w / it.h, it.h / it.w) }
        assertTrue("worst aspect ratio $worst", worst < 3f)
    }

    @Test
    fun singleWeightTakesEverything() {
        val boxes = squarify(longArrayOf(42), bounds)
        assertEquals(bounds, boxes.single())
    }
}
