package com.example.paint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeAndFillTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val red = 0xFFFF0000.toInt()

    @Test
    fun shapeWithAreaIsKept() {
        val d = Drawing()
        d.start(Point(0f, 0f), red, asShape = true)
        d.extend(Point(10f, 0f)); d.extend(Point(10f, 10f))
        d.finish()
        val shape = d.actions.single() as Shape
        assertEquals(3, shape.points.size)
        assertEquals(red, shape.color)
        assertTrue(!d.isBlank)
    }

    @Test
    fun tapOrLineFillsNothing() {
        val d = Drawing()
        d.start(Point(0f, 0f), red, asShape = true); d.finish()
        d.start(Point(0f, 0f), red, asShape = true); d.extend(Point(5f, 5f)); d.finish()
        assertTrue(d.actions.isEmpty())
    }

    @Test
    fun defaultBrushIsThicker() {
        assertEquals(20f, DEFAULT_WIDTH, 0f)
    }

    @Test
    fun fillDoesNotEscapeThroughSmallGap() {
        // 1px square outline from (20,20) to (39,39) with a 2px gap in the top edge, and a 20 px
        // margin around it (outside a drawn shape there is normally plenty of open canvas).
        val n = 60
        val px = IntArray(n * n) { white }
        for (i in 20..39) {
            px[20 * n + i] = black; px[39 * n + i] = black
            px[i * n + 20] = black; px[i * n + 39] = black
        }
        px[20 * n + 29] = white; px[20 * n + 30] = white
        floodFill(px, n, n, 30, 30, red)
        assertEquals(white, px[0])             // outside stays untouched
        assertEquals(white, px[17 * n + 29])   // nothing leaked through the gap
        assertEquals(red, px[30 * n + 30])     // inside is painted
        assertEquals(red, px[21 * n + 21])     // right up to the walls, corners included
        assertEquals(black, px[20 * n + 20])   // walls untouched
    }

    @Test
    fun fillStillWorksOnClosedShape() {
        val n = 20
        val px = IntArray(n * n) { white }
        for (i in 4..15) {
            px[4 * n + i] = black; px[15 * n + i] = black
            px[i * n + 4] = black; px[i * n + 15] = black
        }
        floodFill(px, n, n, 10, 10, red)
        assertEquals(red, px[5 * n + 5])
        assertEquals(white, px[0])
    }

    @Test
    fun fillBlendsTheAntiAliasedEdgeOfTheLine() {
        val n = 40
        val grey = 0xFFC0C0C0.toInt()
        val px = IntArray(n * n) { white }
        for (y in 0 until n) for (x in 0 until n) {
            val c = maxOf(Math.abs(x - 20), Math.abs(y - 20))
            px[y * n + x] = when (c) {
                6, 10 -> grey            // light fringe on both sides of the line
                in 7..9 -> black         // the line itself
                else -> white
            }
        }
        floodFill(px, n, n, 20, 20, red)
        val inner = px[20 * n + 26]        // fringe pixel next to the filled area
        assertTrue("fringe repainted", inner != grey && inner != white)
        assertTrue("mostly fill color", ((inner shr 16) and 0xFF) > 150 && ((inner shr 8) and 0xFF) < 0x40)
        assertEquals(black, px[20 * n + 27])   // line untouched
        assertEquals(grey, px[20 * n + 30])    // outer fringe untouched
        assertEquals(red, px[20 * n + 20])
    }

    @Test
    fun thinLineIsNotEatenByTheFringeFix() {
        val n = 40
        val px = IntArray(n * n) { white }
        val grey = 0xFF404040.toInt()
        for (i in 5..34) {
            px[5 * n + i] = grey; px[34 * n + i] = grey
            px[i * n + 5] = grey; px[i * n + 34] = grey
        }
        floodFill(px, n, n, 20, 20, red)
        assertEquals(grey, px[5 * n + 20])
        assertEquals(red, px[6 * n + 20])
    }

    @Test
    fun fillDoesNotEscapeThroughWiderGap() {
        val n = 60
        val px = IntArray(n * n) { white }
        for (i in 10..49) {
            px[10 * n + i] = black; px[49 * n + i] = black
            px[i * n + 10] = black; px[i * n + 49] = black
        }
        for (i in 26..35) px[10 * n + i] = white   // 10px gap in the top edge
        floodFill(px, n, n, 30, 30, red)
        assertEquals(white, px[3 * n + 30])    // nothing leaked outside
        assertEquals(white, px[0])
        assertEquals(red, px[30 * n + 30])
        assertEquals(red, px[11 * n + 11])     // still reaches the walls
    }
}
