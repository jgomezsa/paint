package com.example.paint

import kotlin.math.roundToInt

/** Smallest and largest brush width, in canvas pixels. */
const val MIN_BRUSH = 1f
const val MAX_BRUSH = 100f

/** Slider position (0..1) for a brush width; widths outside the range are clamped. */
fun brushSizeFraction(width: Float): Float =
    (width.coerceIn(MIN_BRUSH, MAX_BRUSH) - MIN_BRUSH) / (MAX_BRUSH - MIN_BRUSH)

/** Whole-pixel brush width for a slider position (0..1, clamped). */
fun brushSizeFromFraction(fraction: Float): Float =
    (MIN_BRUSH + fraction.coerceIn(0f, 1f) * (MAX_BRUSH - MIN_BRUSH)).roundToInt().toFloat()

/** Width after pressing − / + ([delta] pixels), always a whole pixel inside the range. */
fun stepBrushSize(width: Float, delta: Int): Float =
    (width.roundToInt() + delta).toFloat().coerceIn(MIN_BRUSH, MAX_BRUSH)
