package com.example.paint

import kotlin.math.cbrt
import kotlin.math.pow

/** A colour in CIELAB (D65), where distances roughly match perceived differences. */
data class Lab(val l: Double, val a: Double, val b: Double)

/** sRGB (alpha ignored) to CIELAB. */
fun rgbToLab(rgb: Int): Lab {
    fun lin(c: Int): Double {
        val v = c / 255.0
        return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }
    val r = lin((rgb shr 16) and 0xFF)
    val g = lin((rgb shr 8) and 0xFF)
    val b = lin(rgb and 0xFF)
    // linear sRGB -> XYZ, normalised by the D65 white point
    val x = (0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047
    val y = 0.2126729 * r + 0.7151522 * g + 0.0721750 * b
    val z = (0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / 1.08883
    fun f(t: Double) = if (t > 216.0 / 24389) cbrt(t) else (24389.0 / 27 * t + 16) / 116
    val fx = f(x)
    val fy = f(y)
    val fz = f(z)
    return Lab(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
}

/** Squared CIE76 colour difference (no square root needed to compare). */
fun deltaE2(p: Lab, q: Lab): Double {
    val dl = p.l - q.l
    val da = p.a - q.a
    val db = p.b - q.b
    return dl * dl + da * da + db * db
}

/**
 * The Spanish name of a colour: [rgb] is the named colour itself (0xFFRRGGBB) and [exact] tells whether
 * the colour asked about is exactly that one or only the closest named colour.
 */
data class ColorName(val name: String, val rgb: Int, val exact: Boolean)

private val namedLab: List<Triple<Int, String, Lab>> by lazy {
    COLOR_NAMES.map { (rgb, name) -> Triple(rgb and 0xFFFFFF, name, rgbToLab(rgb)) }
}

/** Name of [argb] (alpha ignored): the named colour that looks closest to it. */
fun colorName(argb: Int): ColorName {
    val rgb = argb and 0xFFFFFF
    val lab = rgbToLab(rgb)
    var best = namedLab[0]
    var bestD = Double.MAX_VALUE
    for (entry in namedLab) {
        if (entry.first == rgb) return ColorName(entry.second, entry.first or OPAQUE, exact = true)
        val d = deltaE2(lab, entry.third)
        if (d < bestD) { bestD = d; best = entry }
    }
    return ColorName(best.second, best.first or OPAQUE, exact = false)
}

private const val OPAQUE = 0xFF shl 24
