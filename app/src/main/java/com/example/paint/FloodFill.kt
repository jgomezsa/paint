package com.example.paint

import kotlin.math.abs
import kotlin.math.roundToInt

/** Source-over compositing of ARGB [src] on ARGB [dst]. */
fun blendOver(dst: Int, src: Int): Int {
    val sa = ((src ushr 24) and 0xFF) / 255f
    if (sa >= 1f) return src
    val da = ((dst ushr 24) and 0xFF) / 255f
    val oa = sa + da * (1 - sa)
    if (oa <= 0f) return 0
    fun ch(shift: Int): Int {
        val s = ((src ushr shift) and 0xFF)
        val d = ((dst ushr shift) and 0xFF)
        return ((s * sa + d * da * (1 - sa)) / oa).roundToInt().coerceIn(0, 255)
    }
    return ((oa * 255f).roundToInt() shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

/**
 * Flood fill on ARGB [px] (row-major, [w] x [h]). Pixels whose channels are all within
 * [tolerance] of the pixel at ([x],[y]) and connected to it are painted with [color] (blended over
 * what was there). The tolerance swallows the anti-aliased fringe next to strokes.
 *
 * Gaps of up to about 2*[gap] pixels in an outline don't let the color escape: the region is found
 * with every wall thickened by [gap] pixels and then grown back by [gap] pixels through matching
 * pixels, so it still reaches the walls. When the tapped pixel is too close to a wall for that
 * (or the area is too narrow), the plain fill is used.
 * The light anti-aliased pixels along the edge of a stroke are blended with the fill
 * (see [fixFringe]) so no light halo is left between the fill and the line.
 * Returns the number of pixels painted.
 */
fun floodFill(
    px: IntArray, w: Int, h: Int, x: Int, y: Int, color: Int,
    tolerance: Int = 32, gap: Int = 6, fringe: Boolean = true,
): Int {
    if (x !in 0 until w || y !in 0 until h) return 0
    val n = w * h
    val target = px[y * w + x]
    val match = BooleanArray(n)
    for (i in 0 until n) {
        val p = px[i]
        match[i] = abs(((p ushr 24) and 0xFF) - ((target ushr 24) and 0xFF)) <= tolerance &&
            abs(((p ushr 16) and 0xFF) - ((target ushr 16) and 0xFF)) <= tolerance &&
            abs(((p ushr 8) and 0xFF) - ((target ushr 8) and 0xFF)) <= tolerance &&
            abs((p and 0xFF) - (target and 0xFF)) <= tolerance
    }

    val seed = y * w + x
    var open = match
    var grow = 0
    if (gap > 0) {
        val thick = thickenWalls(match, w, h, gap)
        if (!thick[seed]) {
            open = BooleanArray(n) { match[it] && !thick[it] }
            grow = gap
        }
    }
    val region = scanlineRegion(open, w, h, seed)
    repeat(grow) { growRegion(region, match, w, h) }

    val orig = if (fringe) px.copyOf() else px
    var painted = 0
    for (i in 0 until n) {
        if (region[i]) {
            px[i] = blendOver(px[i], color)
            painted++
        }
    }
    if (fringe) fixFringe(px, orig, region, match, w, h, target, color)
    return painted
}

/** For each pixel: true when a non-matching (wall) pixel lies within [r] pixels (square neighbourhood). */
private fun thickenWalls(match: BooleanArray, w: Int, h: Int, r: Int): BooleanArray {
    val horiz = BooleanArray(w * h)
    val prefix = IntArray(maxOf(w, h) + 1)
    for (y in 0 until h) {
        for (x in 0 until w) prefix[x + 1] = prefix[x] + if (match[y * w + x]) 0 else 1
        for (x in 0 until w) {
            horiz[y * w + x] = prefix[minOf(w, x + r + 1)] - prefix[maxOf(0, x - r)] > 0
        }
    }
    val out = BooleanArray(w * h)
    for (x in 0 until w) {
        for (y in 0 until h) prefix[y + 1] = prefix[y] + if (horiz[y * w + x]) 1 else 0
        for (y in 0 until h) {
            out[y * w + x] = prefix[minOf(h, y + r + 1)] - prefix[maxOf(0, y - r)] > 0
        }
    }
    return out
}

/** Scanline fill over the passable pixels connected to [seed]; returns the visited mask. */
private fun scanlineRegion(open: BooleanArray, w: Int, h: Int, seed: Int): BooleanArray {
    val visited = BooleanArray(w * h)
    var stack = IntArray(1024)
    var top = 0
    fun push(v: Int) {
        if (top == stack.size) stack = stack.copyOf(stack.size * 2)
        stack[top++] = v
    }
    push(seed)
    while (top > 0) {
        val idx = stack[--top]
        val cy = idx / w
        var lx = idx % w
        if (visited[idx] || !open[idx]) continue
        var rx = lx
        while (lx > 0 && !visited[cy * w + lx - 1] && open[cy * w + lx - 1]) lx--
        while (rx < w - 1 && !visited[cy * w + rx + 1] && open[cy * w + rx + 1]) rx++
        for (i in lx..rx) visited[cy * w + i] = true
        for (ny in intArrayOf(cy - 1, cy + 1)) {
            if (ny < 0 || ny >= h) continue
            var i = lx
            while (i <= rx) {
                val k = ny * w + i
                if (!visited[k] && open[k]) {
                    push(k)
                    while (i <= rx && !visited[ny * w + i] && open[ny * w + i]) i++
                } else i++
            }
        }
    }
    return visited
}

/** Grows [region] by one pixel (8-neighbourhood) through [allowed] pixels. */
private fun growRegion(region: BooleanArray, allowed: BooleanArray, w: Int, h: Int) {
    val add = ArrayList<Int>()
    for (y in 0 until h) {
        for (x in 0 until w) {
            val i = y * w + x
            if (region[i] || !allowed[i]) continue
            var near = false
            loop@ for (dy in -1..1) {
                val ny = y + dy
                if (ny < 0 || ny >= h) continue
                for (dx in -1..1) {
                    val nx = x + dx
                    if (nx < 0 || nx >= w) continue
                    if (region[ny * w + nx]) { near = true; break@loop }
                }
            }
            if (near) add.add(i)
        }
    }
    for (i in add) region[i] = true
}

private fun colorDistance(a: Int, b: Int): Int =
    abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)) +
        abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)) +
        abs((a and 0xFF) - (b and 0xFF))

/**
 * The anti-aliased edge of a stroke is a blend between the background and the stroke color, so those
 * pixels are not "the same color" as the area and are skipped by the fill, leaving a light halo.
 * For the pixels up to 2 steps outside [region], estimate how much of the stroke color each one
 * contains (against the most different pixel within 3 pixels, taken as the stroke) and repaint it as
 * the same mix of fill color and stroke color. Pixels that are the stroke itself (thin lines
 * included) are left alone.
 */
private fun fixFringe(
    px: IntArray, orig: IntArray, region: BooleanArray, match: BooleanArray,
    w: Int, h: Int, target: Int, color: Int,
) {
    val ring = region.copyOf()
    val walls = BooleanArray(w * h) { !match[it] }
    repeat(2) { growRegion(ring, walls, w, h) }
    val fill = blendOver(target, color)
    for (y in 0 until h) {
        for (x in 0 until w) {
            val i = y * w + x
            if (!ring[i] || region[i]) continue
            var wall = orig[i]
            var dWall = colorDistance(wall, target)
            for (ny in maxOf(0, y - 3)..minOf(h - 1, y + 3)) {
                for (nx in maxOf(0, x - 3)..minOf(w - 1, x + 3)) {
                    val d = colorDistance(orig[ny * w + nx], target)
                    if (d > dWall) { dWall = d; wall = orig[ny * w + nx] }
                }
            }
            if (dWall == 0) continue
            val coverage = colorDistance(orig[i], target).toFloat() / dWall
            if (coverage >= 0.92f) continue
            px[i] = lerpColor(fill, wall, coverage)
        }
    }
}
