package com.example.paint

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs

class FillCornersTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val red = 0xFFFF0000.toInt()

    /** Tilted square (diamond) outline, 2 px thick, centred at (c, c) with "radius" r. */
    private fun diamond(n: Int, c: Int, r: Int, gapAtTop: Int = 0): IntArray {
        val px = IntArray(n * n) { white }
        for (y in 0 until n) for (x in 0 until n) {
            val d = abs(x - c) + abs(y - c)
            if (d == r || d == r + 1) px[y * n + x] = black
        }
        // optional gap in the upper-left side, away from the corners
        for (k in 0 until gapAtTop) {
            val x = c - r / 2 + k
            for (y in 0 until n) if (abs(x - c) + abs(y - c) in r..r + 1 && y < c) px[y * n + x] = white
        }
        return px
    }

    @Test
    fun tiltedSquareCornersAreFilled() {
        val n = 120; val c = 60; val r = 45
        val px = diamond(n, c, r)
        floodFill(px, n, n, c, c, red)
        // Pixels just inside each of the four corners.
        assertEquals("right corner", red, px[c * n + (c + r - 2)])
        assertEquals("left corner", red, px[c * n + (c - r + 2)])
        assertEquals("top corner", red, px[(c - r + 2) * n + c])
        assertEquals("bottom corner", red, px[(c + r - 2) * n + c])
        assertEquals("outside", white, px[0])
    }

    @Test
    fun sharpTriangleTipIsFilled() {
        // Thin wedge: two 2 px lines meeting at (10, 60) with a ~20° opening, closed on the right.
        val n = 160
        val px = IntArray(n * n) { white }
        for (x in 10..150) {
            val half = (x - 10) * 0.18     // tan(~10°)
            for (t in 0..1) {
                val yTop = (60 - half).toInt() - t
                val yBot = (60 + half).toInt() + t
                px[yTop * n + x] = black; px[yBot * n + x] = black
            }
        }
        for (y in 0 until n) if (px[y * n + 150] == black || (y in 30..90)) { px[y * n + 150] = black; px[y * n + 151] = black }
        floodFill(px, n, n, 120, 60, red)
        assertEquals("near the tip", red, px[60 * n + 25])
        assertEquals("outside", white, px[5 * n + 5])
    }

    @Test
    fun gapStillDoesNotLeakWithTiltedShape() {
        val n = 120; val c = 60; val r = 45
        val px = diamond(n, c, r, gapAtTop = 8)
        floodFill(px, n, n, c, c, red)
        assertEquals("outside stays white", white, px[0])
        assertEquals("corner filled", red, px[c * n + (c + r - 2)])
    }
}
