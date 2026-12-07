package com.example.paint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrushStyleTest {
    @Test
    fun everyCategoryHasBrushes() {
        BrushCategory.entries.forEach { c -> assertTrue(BrushStyle.entries.any { it.category == c }) }
    }

    @Test
    fun samplesAreSpacedAlongThePath() {
        val s = sampleAlong(listOf(Point(0f, 0f), Point(10f, 0f)), 2f)
        assertEquals(6, s.size)
        assertEquals(10f, s.last().x, 0.001f)
        assertEquals(1f, s[0].tx, 0.001f)
    }

    @Test
    fun noiseIsDeterministicAndInRange() {
        assertEquals(noise(3, 4), noise(3, 4), 0f)
        (0..200).forEach { assertTrue(noise(it, 1) in 0f..1f) }
    }

    @Test
    fun paletteIsCompleteAndOpaque() {
        assertEquals(30, BasePalette.size)
        assertTrue(FullPalette.size > 250)
        assertTrue(FullPalette.all { (it ushr 24) == 0xFF })
    }
}
