package com.example.paint

import android.graphics.BlurMaskFilter
import android.graphics.DashPathEffect
import android.graphics.DiscretePathEffect
import android.graphics.Paint
import android.graphics.Path as APath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

private fun strokePaint(color: Int, w: Float, cap: Paint.Cap = Paint.Cap.ROUND) =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = w
        strokeCap = cap
        strokeJoin = Paint.Join.ROUND
        this.color = color
    }

private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    this.color = color
}

private fun blur(p: Paint, radius: Float): Paint {
    p.maskFilter = BlurMaskFilter(max(radius, 1f), BlurMaskFilter.Blur.NORMAL)
    return p
}

private fun smoothPath(points: List<Point>): APath {
    val path = APath()
    val first = points[0]
    path.moveTo(first.x, first.y)
    when (points.size) {
        1 -> path.lineTo(first.x + 0.01f, first.y)
        2 -> path.lineTo(points[1].x, points[1].y)
        else -> {
            for (i in 1 until points.size - 1) {
                val p = points[i]
                val n = points[i + 1]
                path.quadTo(p.x, p.y, (p.x + n.x) / 2f, (p.y + n.y) / 2f)
            }
            val last = points.last()
            path.lineTo(last.x, last.y)
        }
    }
    return path
}

private fun offsetPath(samples: List<Sample>, offset: Float): APath {
    val path = APath()
    samples.forEachIndexed { i, s ->
        val x = s.x - s.ty * offset
        val y = s.y + s.tx * offset
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    if (samples.size == 1) path.lineTo(samples[0].x + 0.01f, samples[0].y)
    return path
}

/** Draws a stroke with the given brush; sampled/particle brushes use deterministic noise. */
fun DrawScope.drawBrushStroke(points: List<Point>, argb: Int, width: Float, style: BrushStyle) {
    if (points.isEmpty()) return
    drawIntoCanvas { renderBrush(it.nativeCanvas, points, argb, width, style) }
}

/** Fills the closed polygon through [points]; the last point is joined to the first by a straight line. */
fun renderShape(c: android.graphics.Canvas, points: List<Point>, argb: Int) {
    if (points.size < 2) return
    val path = APath()
    path.moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size) path.lineTo(points[i].x, points[i].y)
    path.close()
    c.drawPath(path, fillPaint(argb))
}

/** Finely dotted black-and-white outline (alternating dashes, readable on any background) of the shape as it would be closed now. */
fun DrawScope.drawShapeOutline(points: List<Point>) {
    if (points.size < 2) return
    val path = APath()
    path.moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size) path.lineTo(points[i].x, points[i].y)
    path.close()
    val thin = 1.5.dp.toPx()
    val dash = 3.dp.toPx()
    val black = strokePaint(0xFF000000.toInt(), thin, Paint.Cap.BUTT)
    black.pathEffect = DashPathEffect(floatArrayOf(dash, dash), 0f)
    drawIntoCanvas {
        it.nativeCanvas.drawPath(path, strokePaint(0xFFFFFFFF.toInt(), thin, Paint.Cap.BUTT))
        it.nativeCanvas.drawPath(path, black)
    }
}

/** Renders a stroke onto any Android canvas (screen or offscreen bitmap). */
fun renderBrush(c: android.graphics.Canvas, points: List<Point>, argb: Int, width: Float, style: BrushStyle) {
    if (points.isEmpty()) return
    val w = maxWidth(width)
    run {
        val path = smoothPath(points)
        val alpha = ((argb ushr 24) and 0xFF) / 255f

        fun gradientSegments(colorAt: (Float) -> Int) {
            val s = sampleAlong(points, 3f)
            if (s.size == 1) {
                c.drawPath(path, strokePaint(scaleAlpha(colorAt(0f), alpha), w))
                return
            }
            for (i in 1 until s.size) {
                val p = strokePaint(scaleAlpha(colorAt(s[i].dist), alpha), w)
                c.drawLine(s[i - 1].x, s[i - 1].y, s[i].x, s[i].y, p)
            }
        }

        fun scatter(step: Float, perSample: Int, spread: Float, draw: (x: Float, y: Float, i: Int, k: Int) -> Unit) {
            sampleAlong(points, step).forEachIndexed { i, s ->
                for (k in 0 until perSample) {
                    val ang = noise(i, k * 3) * 2f * PI.toFloat()
                    val r = sqrt(noise(i, k * 3 + 1)) * spread
                    draw(s.x + cos(ang) * r, s.y + sin(ang) * r, i, k)
                }
            }
        }

        when (style) {
            BrushStyle.Pen -> c.drawPath(path, strokePaint(argb, w))
            BrushStyle.Soft -> c.drawPath(path, blur(strokePaint(argb, w), w * 0.5f))
            BrushStyle.Watercolor -> {
                c.drawPath(path, blur(strokePaint(scaleAlpha(argb, 0.45f), w * 1.1f), w * 0.12f))
                val grain = strokePaint(scaleAlpha(argb, 0.3f), w * 0.75f)
                grain.pathEffect = DiscretePathEffect(max(w * 0.4f, 2f), w * 0.15f)
                c.drawPath(path, grain)
            }
            BrushStyle.Oil -> {
                c.drawPath(path, strokePaint(shade(argb, 0.9f), w * 0.9f))
                val s = sampleAlong(points, 5f)
                for (j in -3..3) {
                    val p = strokePaint(shade(argb, 0.8f + 0.07f * ((j + 3) % 4)), max(w / 6.5f, 1f))
                    c.drawPath(offsetPath(s, j * w / 7.5f), p)
                }
            }
            BrushStyle.Pencil -> {
                val p = strokePaint(scaleAlpha(argb, 0.9f), max(w * 0.55f, 1f))
                p.pathEffect = DiscretePathEffect(2.5f, 0.8f)
                c.drawPath(path, p)
            }
            BrushStyle.Airbrush -> c.drawPath(path, blur(strokePaint(scaleAlpha(argb, 0.85f), w * 0.9f), w))
            BrushStyle.Crayon -> {
                val p = fillPaint(argb)
                scatter(2.5f, 6, w / 2f) { x, y, i, k ->
                    p.color = scaleAlpha(argb, 0.5f + 0.5f * noise(i, k + 40))
                    c.drawCircle(x, y, 0.6f + noise(i, k + 50) * 0.9f, p)
                }
            }
            BrushStyle.Shadow -> {
                c.save()
                c.translate(w * 0.25f, w * 0.3f)
                c.drawPath(path, blur(strokePaint(0x66000000, w), w * 0.5f))
                c.restore()
                c.drawPath(path, strokePaint(argb, w))
            }
            BrushStyle.Neon -> {
                c.drawPath(path, blur(strokePaint(scaleAlpha(argb, 0.85f), w * 1.8f), w * 0.7f))
                c.drawPath(path, strokePaint(argb, w * 0.9f))
                c.drawPath(path, strokePaint(mixWhite(argb, 0.8f), max(w * 0.4f, 1f)))
            }
            BrushStyle.Glitter -> {
                c.drawPath(path, blur(strokePaint(scaleAlpha(argb, 0.35f), w * 1.6f), w * 0.6f))
                c.drawPath(path, strokePaint(argb, w))
                val p = fillPaint(0xFFFFFFFF.toInt())
                scatter(max(w, 10f), 1, w * 0.35f) { x, y, i, _ ->
                    c.drawCircle(x, y, 0.8f + noise(i, 7) * 1.6f, p)
                }
            }
            BrushStyle.Dotted -> {
                val p = fillPaint(argb)
                sampleAlong(points, max(w * 1.8f, 3f)).forEach { c.drawCircle(it.x, it.y, max(w * 0.4f, 1f), p) }
            }
            BrushStyle.Dashed -> {
                val p = strokePaint(argb, w, Paint.Cap.BUTT)
                p.pathEffect = DashPathEffect(floatArrayOf(w * 2.2f, w * 1.4f), 0f)
                c.drawPath(path, p)
            }
            BrushStyle.Marker -> c.drawPath(path, strokePaint(scaleAlpha(argb, 0.4f), w * 1.6f, Paint.Cap.SQUARE))
            BrushStyle.Double -> {
                val s = sampleAlong(points, 4f)
                listOf(-w * 0.45f, w * 0.45f).forEach {
                    c.drawPath(offsetPath(s, it), strokePaint(argb, max(w * 0.3f, 1f)))
                }
            }
            BrushStyle.Rainbow -> gradientSegments { hsvToRgb(it * 0.8f, 1f, 1f) }
            BrushStyle.Ocean -> gradientSegments { pingPong(0xFF1E88E5.toInt(), 0xFF00E5C4.toInt(), it) }
            BrushStyle.Sunset -> gradientSegments { pingPong(0xFFFF7043.toInt(), 0xFF7E57C2.toInt(), it) }
            BrushStyle.Forest -> gradientSegments { pingPong(0xFF2E7D32.toInt(), 0xFFC0CA33.toInt(), it) }
            BrushStyle.Sparks -> {
                val p = fillPaint(argb)
                scatter(4f, 3, w * 1.2f) { x, y, i, k ->
                    p.color = scaleAlpha(mixWhite(argb, noise(i, k + 60) * 0.6f), 0.3f + 0.7f * noise(i, k + 70))
                    c.drawCircle(x, y, 0.8f + noise(i, k + 80) * 2f, p)
                }
            }
            BrushStyle.Confetti -> {
                val p = fillPaint(argb)
                scatter(max(w * 0.9f, 4f), 1, w) { x, y, i, _ ->
                    p.color = scaleAlpha(hsvToRgb(noise(i, 90) * 360f, 0.85f, 1f), alpha)
                    val size = 2f + w * 0.2f
                    c.save()
                    c.rotate(noise(i, 91) * 360f, x, y)
                    c.drawRect(x - size, y - size / 2, x + size, y + size / 2, p)
                    c.restore()
                }
            }
            BrushStyle.Bubbles -> {
                val line = strokePaint(scaleAlpha(argb, 0.8f), 1.5f)
                val fill = fillPaint(scaleAlpha(argb, 0.12f))
                scatter(max(w * 0.8f, 5f), 1, w * 0.9f) { x, y, i, _ ->
                    val r = w * (0.12f + 0.4f * noise(i, 95)) + 2f
                    c.drawCircle(x, y, r, fill)
                    c.drawCircle(x, y, r, line)
                }
            }
            BrushStyle.Spray -> {
                val p = fillPaint(argb)
                scatter(2f, 6, w / 2f) { x, y, _, _ -> c.drawCircle(x, y, 0.8f, p) }
            }
        }
    }
}
