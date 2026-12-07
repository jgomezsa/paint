package com.example.paint

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Hue in degrees [0,360), saturation and value in [0,1]. */
data class Hsv(val h: Float, val s: Float, val v: Float)

/** Returns opaque 0xFFRRGGBB. */
fun hsvToRgb(h: Float, s: Float, v: Float): Int {
    val hh = ((h % 360f) + 360f) % 360f
    val c = v * s
    val x = c * (1 - abs((hh / 60f) % 2 - 1))
    val m = v - c
    val (r, g, b) = when {
        hh < 60 -> Triple(c, x, 0f)
        hh < 120 -> Triple(x, c, 0f)
        hh < 180 -> Triple(0f, c, x)
        hh < 240 -> Triple(0f, x, c)
        hh < 300 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    fun ch(f: Float) = ((f + m) * 255f).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
}

fun rgbToHsv(rgb: Int): Hsv {
    val r = ((rgb shr 16) and 0xFF) / 255f
    val g = ((rgb shr 8) and 0xFF) / 255f
    val b = (rgb and 0xFF) / 255f
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val d = mx - mn
    val h = when {
        d == 0f -> 0f
        mx == r -> 60f * (((g - b) / d) % 6f)
        mx == g -> 60f * ((b - r) / d + 2f)
        else -> 60f * ((r - g) / d + 4f)
    }
    return Hsv((h + 360f) % 360f, if (mx == 0f) 0f else d / mx, mx)
}

/** "#RRGGBB" of the color, ignoring alpha. */
fun hexString(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

fun withAlpha(rgb: Int, alpha: Float): Int =
    ((alpha * 255f).roundToInt().coerceIn(0, 255) shl 24) or (rgb and 0xFFFFFF)
