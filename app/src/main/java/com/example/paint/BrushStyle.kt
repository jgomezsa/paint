package com.example.paint

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class BrushCategory(val label: String) {
    Basics("Básicos"),
    Shapes("Formas y brillo"),
    Colors("Colores"),
    Particles("Partículas"),
}

/** [sample] is the ARGB used for the thumbnail in the brush picker. */
enum class BrushStyle(val label: String, val category: BrushCategory, private val sample: Long) {
    Pen("Bolígrafo", BrushCategory.Basics, 0xFFE02B2B),
    Soft("Pincel suave", BrushCategory.Basics, 0xFF4A90BE),
    Watercolor("Acuarela", BrushCategory.Basics, 0xFF4FB08C),
    Oil("Óleo", BrushCategory.Basics, 0xFFE8731A),
    Pencil("Lápiz", BrushCategory.Basics, 0xFF555B61),
    Airbrush("Aerógrafo", BrushCategory.Basics, 0xFFEE3C85),
    Crayon("Crayón", BrushCategory.Basics, 0xFFD6384B),
    Shadow("Sombra", BrushCategory.Basics, 0xFF6C47E0),

    Neon("Neón", BrushCategory.Shapes, 0xFF1FE0C0),
    Glitter("Brillo", BrushCategory.Shapes, 0xFFB44CE0),
    Dotted("Punteado", BrushCategory.Shapes, 0xFF2F6BFF),
    Dashed("Guiones", BrushCategory.Shapes, 0xFF25303B),
    Marker("Marcador", BrushCategory.Shapes, 0xFFFFD600),
    Double("Doble línea", BrushCategory.Shapes, 0xFFE0702B),

    Rainbow("Arcoíris", BrushCategory.Colors, 0xFF000000),
    Ocean("Océano", BrushCategory.Colors, 0xFF000000),
    Sunset("Atardecer", BrushCategory.Colors, 0xFF000000),
    Forest("Bosque", BrushCategory.Colors, 0xFF000000),

    Sparks("Chispas", BrushCategory.Particles, 0xFFF5A623),
    Confetti("Confeti", BrushCategory.Particles, 0xFF000000),
    Bubbles("Burbujas", BrushCategory.Particles, 0xFF3DA5E0),
    Spray("Spray", BrushCategory.Particles, 0xFF2E7D32);

    val sampleColor: Int get() = sample.toInt()
}

/** A point on a stroke at distance [dist] along it, with unit tangent ([tx], [ty]). */
data class Sample(val x: Float, val y: Float, val tx: Float, val ty: Float, val dist: Float)

/** Points spaced [step] apart along the polyline, starting at its first point. */
fun sampleAlong(points: List<Point>, step: Float): List<Sample> {
    if (points.isEmpty() || step <= 0f) return emptyList()
    val out = mutableListOf<Sample>()
    if (points.size == 1) return listOf(Sample(points[0].x, points[0].y, 1f, 0f, 0f))
    var total = 0f
    var next = 0f
    for (i in 1 until points.size) {
        val a = points[i - 1]
        val b = points[i]
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = sqrt(dx * dx + dy * dy)
        if (len == 0f) continue
        val tx = dx / len
        val ty = dy / len
        while (next <= total + len) {
            val t = next - total
            out.add(Sample(a.x + tx * t, a.y + ty * t, tx, ty, next))
            next += step
        }
        total += len
    }
    return out
}

/** Deterministic pseudo-random value in [0,1) so particle brushes don't flicker on redraw. */
fun noise(i: Int, k: Int): Float {
    var h = i * 374761393 + k * 668265263
    h = (h xor (h ushr 13)) * 1274126177.toInt()
    h = h xor (h ushr 16)
    return (h and 0xFFFF) / 65536f
}

/** A gentle "~" used for brush previews. */
fun demoWave(width: Float, height: Float): List<Point> =
    (0..40).map {
        val t = it / 40f
        Point(width * (0.12f + 0.76f * t), height * 0.5f - height * 0.2f * sin(2 * PI * t).toFloat())
    }

fun lerpColor(a: Int, b: Int, t: Float): Int {
    fun ch(shift: Int): Int {
        val x = (a ushr shift) and 0xFF
        val y = (b ushr shift) and 0xFF
        return (x + (y - x) * t).roundToInt().coerceIn(0, 255)
    }
    return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

fun scaleAlpha(argb: Int, f: Float): Int =
    ((((argb ushr 24) and 0xFF) * f).roundToInt().coerceIn(0, 255) shl 24) or (argb and 0xFFFFFF)

fun shade(argb: Int, f: Float): Int {
    fun ch(shift: Int) = (((argb ushr shift) and 0xFF) * f).roundToInt().coerceIn(0, 255)
    return (argb and 0xFF000000.toInt()) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

fun mixWhite(argb: Int, t: Float): Int = lerpColor(argb, (argb and 0xFF000000.toInt()) or 0xFFFFFF, t)

/** Smoothly ping-pongs between two colors as [dist] grows. */
fun pingPong(a: Int, b: Int, dist: Float, period: Float = 220f): Int {
    val t = (dist / period) % 2f
    return lerpColor(a, b, if (t <= 1f) t else 2f - t)
}

fun maxWidth(w: Float): Float = max(w, 1f)
