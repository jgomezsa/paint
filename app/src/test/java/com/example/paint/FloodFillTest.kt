package com.example.paint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FloodFillTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val red = 0xFFFF0000.toInt()

    @Test
    fun fillsOnlyTheConnectedRegion() {
        // 5x3 grid, a black wall in column 2 splits it in two halves.
        val px = IntArray(15) { if (it % 5 == 2) black else white }
        val n = floodFill(px, 5, 3, 0, 0, red)
        assertEquals(6, n)
        for (y in 0 until 3) {
            assertEquals(red, px[y * 5]); assertEquals(red, px[y * 5 + 1])
            assertEquals(black, px[y * 5 + 2])
            assertEquals(white, px[y * 5 + 3]); assertEquals(white, px[y * 5 + 4])
        }
    }

    @Test
    fun toleranceIncludesNearColorsButNotEdges() {
        val px = intArrayOf(white, 0xFFF0F0F0.toInt(), 0xFF808080.toInt(), white)
        floodFill(px, 4, 1, 0, 0, red)
        assertEquals(red, px[0]); assertEquals(red, px[1])
        assertEquals(0xFF808080.toInt(), px[2]); assertEquals(white, px[3])
    }

    @Test
    fun outOfBoundsDoesNothing() {
        val px = IntArray(4) { white }
        assertEquals(0, floodFill(px, 2, 2, 5, 5, red))
    }

    @Test
    fun blendOverMixesTranslucentColor() {
        assertEquals(red, blendOver(white, red))
        assertEquals(0xFFFF7F7F.toInt(), blendOver(white, 0x80FF0000.toInt()))
    }

    @Test
    fun fillOnBlankCanvasSetsBackground() {
        val d = Drawing()
        d.fill(3, 3, 0xFF00FF00.toInt())
        assertEquals(0xFF00FF00.toInt(), d.background)
        assertTrue(d.isBlank)
        d.fill(3, 3, 0xFF0000FF.toInt())
        assertEquals(0xFF0000FF.toInt(), d.background)
        d.start(Point(0f, 0f)); d.finish()
        d.fill(1, 1, red)
        assertTrue(d.actions.last() is Fill)
        assertEquals(0xFF0000FF.toInt(), d.background)
        d.undo(); d.undo(); d.undo()
        assertEquals(0xFF00FF00.toInt(), d.background)
    }

    @Test
    fun recordedPatchReproducesTheFill() {
        val n = 40
        val base = IntArray(n * n) { white }
        for (i in 5..34) { base[5 * n + i] = black; base[34 * n + i] = black; base[i * n + 5] = black; base[i * n + 34] = black }
        base[5 * n + 6] = 0xFF808080.toInt()          // an anti-aliased pixel next to the line
        val direct = base.copyOf()
        floodFill(direct, n, n, 20, 20, red)
        val patch = computeFill(base, n, n, 20, 20, red)!!
        // computeFill leaves the input untouched; applying the patch gives the same picture,
        // also when applied to just its rectangle.
        assertEquals(white, base[20 * n + 20])
        val whole = base.copyOf()
        patch.applyToImage(whole, n)
        assertTrue(direct.contentEquals(whole))
        val rect = IntArray(patch.width * patch.height)
        for (y in 0 until patch.height) for (x in 0 until patch.width) {
            rect[y * patch.width + x] = base[(patch.top + y) * n + patch.left + x]
        }
        patch.applyToRect(rect)
        for (y in 0 until patch.height) for (x in 0 until patch.width) {
            assertEquals(direct[(patch.top + y) * n + patch.left + x], rect[y * patch.width + x])
        }
    }
}
