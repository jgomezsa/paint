package com.example.paint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrushSizeTest {
    @Test
    fun endsOfTheSliderAreTheEndsOfTheRange() {
        assertEquals(MIN_BRUSH, brushSizeFromFraction(0f), 0f)
        assertEquals(MAX_BRUSH, brushSizeFromFraction(1f), 0f)
        assertEquals(0f, brushSizeFraction(MIN_BRUSH), 0f)
        assertEquals(1f, brushSizeFraction(MAX_BRUSH), 0f)
    }

    @Test
    fun fromTheMinimumEverySizeIsReachableAgain() {
        // Every whole width maps to a slider position that gives that width back.
        for (w in MIN_BRUSH.toInt()..MAX_BRUSH.toInt()) {
            assertEquals(w.toFloat(), brushSizeFromFraction(brushSizeFraction(w.toFloat())), 0f)
        }
        // And moving the slider up from the minimum always grows the width.
        assertTrue(brushSizeFromFraction(brushSizeFraction(MIN_BRUSH) + 0.02f) > MIN_BRUSH)
    }

    @Test
    fun outOfRangeValuesAreClamped() {
        assertEquals(MIN_BRUSH, brushSizeFromFraction(-3f), 0f)
        assertEquals(MAX_BRUSH, brushSizeFromFraction(7f), 0f)
        assertEquals(0f, brushSizeFraction(-10f), 0f)
        assertEquals(1f, brushSizeFraction(500f), 0f)
    }

    @Test
    fun stepButtonsMoveOnePixelAndStopAtTheEnds() {
        assertEquals(2f, stepBrushSize(MIN_BRUSH, +1), 0f)
        assertEquals(MIN_BRUSH, stepBrushSize(MIN_BRUSH, -1), 0f)
        assertEquals(MAX_BRUSH, stepBrushSize(MAX_BRUSH, +1), 0f)
        assertEquals(21f, stepBrushSize(20.4f, +1), 0f)
    }
}
