package dev.diskvisualizer.treemap

/** An axis-aligned rectangle in pixels. */
data class Box(val x: Float, val y: Float, val w: Float, val h: Float) {
    val right get() = x + w
    val bottom get() = y + h
    fun contains(px: Float, py: Float) = px >= x && px < x + w && py >= y && py < y + h
}

/**
 * Squarified treemap layout (Bruls, Huizing & van Wijk, 2000): splits [bounds] into one rectangle
 * per weight, each with an area proportional to its weight and an aspect ratio close to 1.
 *
 * [weights] must be sorted from largest to smallest and be positive.
 */
fun squarify(weights: LongArray, bounds: Box): Array<Box> {
    val n = weights.size
    val out = arrayOfNulls<Box>(n)
    if (n == 0) return emptyArray()
    val total = weights.sum().toDouble()
    val scale = bounds.w.toDouble() * bounds.h / total
    val areas = DoubleArray(n) { weights[it] * scale }

    var cx = bounds.x.toDouble()
    var cy = bounds.y.toDouble()
    var cw = bounds.w.toDouble()
    var ch = bounds.h.toDouble()
    var i = 0
    while (i < n) {
        val side = minOf(cw, ch)
        var sum = areas[i]
        var min = areas[i]
        var max = areas[i]
        var worst = worst(sum, min, max, side)
        var j = i + 1
        while (j < n) {
            val a = areas[j]
            val nextWorst = worst(sum + a, minOf(min, a), maxOf(max, a), side)
            if (nextWorst > worst) break
            sum += a
            min = minOf(min, a)
            max = maxOf(max, a)
            worst = nextWorst
            j++
        }
        val last = j == n
        if (cw >= ch) {
            // A column on the left, as wide as the row's area needs.
            val stripW = if (last) cw else if (ch > 0) sum / ch else 0.0
            var yy = cy
            for (k in i until j) {
                val hk = if (k == j - 1) cy + ch - yy else if (stripW > 0) areas[k] / stripW else 0.0
                out[k] = Box(cx.toFloat(), yy.toFloat(), stripW.toFloat(), hk.toFloat())
                yy += hk
            }
            cx += stripW
            cw -= stripW
        } else {
            // A row along the top.
            val stripH = if (last) ch else if (cw > 0) sum / cw else 0.0
            var xx = cx
            for (k in i until j) {
                val wk = if (k == j - 1) cx + cw - xx else if (stripH > 0) areas[k] / stripH else 0.0
                out[k] = Box(xx.toFloat(), cy.toFloat(), wk.toFloat(), stripH.toFloat())
                xx += wk
            }
            cy += stripH
            ch -= stripH
        }
        i = j
    }
    @Suppress("UNCHECKED_CAST")
    return out as Array<Box>
}

/** The worst aspect ratio of a row with total area [sum] laid along a side of length [side]. */
private fun worst(sum: Double, min: Double, max: Double, side: Double): Double {
    if (sum <= 0 || min <= 0) return Double.MAX_VALUE
    val s2 = side * side
    val sum2 = sum * sum
    return maxOf(s2 * max / sum2, sum2 / (s2 * min))
}
