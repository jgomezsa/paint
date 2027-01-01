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
 * The result of a flood fill, recorded so it can be re-applied without searching again: the filled
 * pixels as horizontal runs (blended with [color]) and the repainted edge pixels with their final
 * values. Bounds are inclusive. Replaying a fill (after undo/redo) only re-applies this, which is
 * far cheaper than [computeFill] on a full-screen bitmap.
 */
class FillPatch(
    val left: Int, val top: Int, val right: Int, val bottom: Int,
    val color: Int,
    /** (y, x, length) triples. */
    val runs: IntArray,
    /** (x, y, argb) triples. */
    val fringe: IntArray,
) {
    val width: Int get() = right - left + 1
    val height: Int get() = bottom - top + 1

    val painted: Int
        get() {
            var n = 0
            for (k in 2 until runs.size step 3) n += runs[k]
            return n
        }

    /** Applies the patch to [rect], which holds just this patch's rectangle (row-major, [width] wide). */
    fun applyToRect(rect: IntArray) = applyWith(rect, width, left, top)

    /** Applies the patch to a whole image [px] of width [w]. */
    fun applyToImage(px: IntArray, w: Int) = applyWith(px, w, 0, 0)

    private fun applyWith(px: IntArray, stride: Int, ox: Int, oy: Int) {
        var k = 0
        while (k < runs.size) {
            val base = (runs[k] - oy) * stride + (runs[k + 1] - ox)
            for (i in base until base + runs[k + 2]) px[i] = blendOver(px[i], color)
            k += 3
        }
        k = 0
        while (k < fringe.size) {
            px[(fringe[k + 1] - oy) * stride + (fringe[k] - ox)] = fringe[k + 2]
            k += 3
        }
    }
}

/**
 * Flood fill on ARGB [px] (row-major, [w] x [h]); see [computeFill]. Returns the number of pixels painted.
 */
fun floodFill(
    px: IntArray, w: Int, h: Int, x: Int, y: Int, color: Int,
    tolerance: Int = 32, gap: Int = 6, fringe: Boolean = true,
): Int {
    val patch = computeFill(px, w, h, x, y, color, tolerance, gap, fringe) ?: return 0
    patch.applyToImage(px, w)
    return patch.painted
}

/**
 * Works out a flood fill on ARGB [px] (row-major, [w] x [h]) without changing it. Pixels whose
 * channels are all within [tolerance] of the pixel at ([x],[y]) and connected to it get [color]
 * (blended over what was there). The tolerance swallows the anti-aliased fringe next to strokes.
 *
 * Gaps of up to about 2*[gap] pixels in an outline don't let the color escape: the region is found
 * with every wall thickened by [gap] pixels and then grown back by [gap] pixels through matching
 * pixels, so it still reaches the walls. When the tapped pixel is too close to a wall for that
 * (or the area is too narrow), the plain fill is used.
 * The light anti-aliased pixels along the edge of a stroke are blended with the fill
 * (see [fringePixels]) so no light halo is left between the fill and the line.
 */
fun computeFill(
    px: IntArray, w: Int, h: Int, x: Int, y: Int, color: Int,
    tolerance: Int = 32, gap: Int = 6, fringe: Boolean = true,
): FillPatch? {
    if (x !in 0 until w || y !in 0 until h) return null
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
    var thick: BooleanArray? = null
    if (gap > 0) {
        thick = thickenWalls(match, w, h, gap)
        if (!thick[seed]) {
            open = BooleanArray(n) { match[it] && !thick[it] }
            grow = gap
        }
    }
    // box = bounding box of the region (minX, minY, maxX, maxY); the later passes only look there.
    val box = IntArray(4)
    val region = scanlineRegion(open, w, h, seed, box)
    repeat(grow) { growRegion(region, match, w, h, box) }
    // Thickening the walls also cuts off the tips of corners (tilted squares, sharp triangle tips).
    // Give back every narrow dead end next to the region; real gaps lead on to a big area and stay out.
    if (grow > 0) addDeadEnds(region, match, thick!!, w, h, box, DEAD_END_MAX)

    val runs = IntList()
    for (yy in box[1]..box[3]) {
        var xx = box[0]
        while (xx <= box[2]) {
            if (region[yy * w + xx]) {
                val start = xx
                while (xx <= box[2] && region[yy * w + xx]) xx++
                runs.add(yy); runs.add(start); runs.add(xx - start)
            } else xx++
        }
    }
    val bounds = box.copyOf()
    val edge = if (fringe) fringePixels(px, region, match, w, h, target, color, box, bounds) else IntList()
    return FillPatch(bounds[0], bounds[1], bounds[2], bounds[3], color, runs.toArray(), edge.toArray())
}

/** Minimal growable int list (avoids boxing millions of Integers). */
private class IntList {
    private var data = IntArray(64)
    var size = 0
        private set

    fun add(v: Int) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = v
    }

    fun toArray(): IntArray = data.copyOf(size)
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

/** Scanline fill over the passable pixels connected to [seed]; returns the visited mask and sets [box]. */
private fun scanlineRegion(open: BooleanArray, w: Int, h: Int, seed: Int, box: IntArray): BooleanArray {
    val visited = BooleanArray(w * h)
    box[0] = seed % w; box[1] = seed / w; box[2] = box[0]; box[3] = box[1]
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
        if (lx < box[0]) box[0] = lx
        if (rx > box[2]) box[2] = rx
        if (cy < box[1]) box[1] = cy
        if (cy > box[3]) box[3] = cy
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

/** Grows [region] by one pixel (8-neighbourhood) through [allowed] pixels, looking only around [box] (updated). */
private fun growRegion(region: BooleanArray, allowed: BooleanArray, w: Int, h: Int, box: IntArray) {
    val x0 = maxOf(0, box[0] - 1)
    val y0 = maxOf(0, box[1] - 1)
    val x1 = minOf(w - 1, box[2] + 1)
    val y1 = minOf(h - 1, box[3] + 1)
    var add = IntArray(256)
    var count = 0
    for (y in y0..y1) {
        for (x in x0..x1) {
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
            if (near) {
                if (count == add.size) add = add.copyOf(add.size * 2)
                add[count++] = i
            }
        }
    }
    for (k in 0 until count) {
        val i = add[k]
        region[i] = true
        val x = i % w
        val y = i / w
        if (x < box[0]) box[0] = x
        if (x > box[2]) box[2] = x
        if (y < box[1]) box[1] = y
        if (y > box[3]) box[3] = y
    }
}

private fun colorDistance(a: Int, b: Int): Int =
    abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)) +
        abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)) +
        abs((a and 0xFF) - (b and 0xFF))

/**
 * The anti-aliased edge of a stroke is a blend between the background and the stroke color, so those
 * pixels are not "the same color" as the area and are skipped by the fill, leaving a light halo.
 * For the pixels up to 2 steps outside [region], estimate how much of the stroke color each one
 * contains (against the most different pixel within 3 pixels, taken as the stroke) and work out the
 * same mix of fill color and stroke color. Pixels that are the stroke itself (thin lines included)
 * are left alone. Returns (x, y, argb) triples and widens [bounds] to include them.
 */
private fun fringePixels(
    px: IntArray, region: BooleanArray, match: BooleanArray,
    w: Int, h: Int, target: Int, color: Int, regionBox: IntArray, bounds: IntArray,
): IntList {
    val out = IntList()
    val ring = region.copyOf()
    val box = regionBox.copyOf()
    val walls = BooleanArray(w * h) { !match[it] }
    repeat(2) { growRegion(ring, walls, w, h, box) }
    val fill = blendOver(target, color)
    for (y in box[1]..box[3]) {
        for (x in box[0]..box[2]) {
            val i = y * w + x
            if (!ring[i] || region[i]) continue
            var wall = px[i]
            var dWall = colorDistance(wall, target)
            for (ny in maxOf(0, y - 3)..minOf(h - 1, y + 3)) {
                for (nx in maxOf(0, x - 3)..minOf(w - 1, x + 3)) {
                    val d = colorDistance(px[ny * w + nx], target)
                    if (d > dWall) { dWall = d; wall = px[ny * w + nx] }
                }
            }
            if (dWall == 0) continue
            val coverage = colorDistance(px[i], target).toFloat() / dWall
            if (coverage >= 0.92f) continue
            out.add(x); out.add(y); out.add(lerpColor(fill, wall, coverage))
            if (x < bounds[0]) bounds[0] = x
            if (x > bounds[2]) bounds[2] = x
            if (y < bounds[1]) bounds[1] = y
            if (y > bounds[3]) bounds[3] = y
        }
    }
    return out
}

/** How far (in pixels) a corner tip may reach beyond the gap-safe region and still be filled. */
private const val DEAD_END_MAX = 40

/**
 * Adds to [region] the parts of the area that the gap closing cut off but that are dead ends, like the
 * tip of a corner. Starting from the region, a breadth-first search walks the matching pixels outside
 * it for up to [maxDist] steps. Each connected piece it finds is added only if
 *  - the search never reached the limit inside it (a corner tip ends soon), and
 *  - every pixel of it is close to a wall ([nearWall]): a corner tip is narrow everywhere, while the
 *    way through a real gap opens into an area away from the walls.
 * So corners get filled and the fill still does not leak through gaps. Updates [box].
 */
private fun addDeadEnds(
    region: BooleanArray, match: BooleanArray, nearWall: BooleanArray,
    w: Int, h: Int, box: IntArray, maxDist: Int,
) {
    val n = w * h
    val reached = BooleanArray(n)
    val far = BooleanArray(n)
    var queue = IntArray(1024)
    var dist = IntArray(1024)
    var tail = 0
    fun enqueue(i: Int, d: Int) {
        if (tail == queue.size) { queue = queue.copyOf(tail * 2); dist = dist.copyOf(tail * 2) }
        queue[tail] = i; dist[tail] = d; tail++
        reached[i] = true
    }
    fun candidate(i: Int) = match[i] && !region[i] && !reached[i]

    // Seeds: candidates touching the region (8-neighbourhood).
    for (y in maxOf(0, box[1] - 1)..minOf(h - 1, box[3] + 1)) {
        for (x in maxOf(0, box[0] - 1)..minOf(w - 1, box[2] + 1)) {
            val i = y * w + x
            if (!candidate(i)) continue
            var touches = false
            loop@ for (dy in -1..1) for (dx in -1..1) {
                val nx = x + dx; val ny = y + dy
                if (nx in 0 until w && ny in 0 until h && region[ny * w + nx]) { touches = true; break@loop }
            }
            if (touches) enqueue(i, 1)
        }
    }
    // Capped breadth-first search; pixels at the cap mark their piece as "leads on".
    var head = 0
    while (head < tail) {
        val i = queue[head]; val d = dist[head]; head++
        if (d > maxDist) { far[i] = true; continue }
        val x = i % w; val y = i / w
        for (dy in -1..1) for (dx in -1..1) {
            val nx = x + dx; val ny = y + dy
            if (nx !in 0 until w || ny !in 0 until h) continue
            val k = ny * w + nx
            if (candidate(k)) enqueue(k, d + 1)
        }
    }
    // Group the reached pixels into connected pieces; keep the pieces without any capped pixel.
    val done = BooleanArray(n)
    var piece = IntArray(256)
    for (q in 0 until tail) {
        val start = queue[q]
        if (done[start]) continue
        var count = 0
        var leadsOn = false
        done[start] = true
        if (count == piece.size) piece = piece.copyOf(count * 2)
        piece[count++] = start
        var p = 0
        while (p < count) {
            val i = piece[p++]
            if (far[i] || !nearWall[i]) leadsOn = true
            val x = i % w; val y = i / w
            for (dy in -1..1) for (dx in -1..1) {
                val nx = x + dx; val ny = y + dy
                if (nx !in 0 until w || ny !in 0 until h) continue
                val k = ny * w + nx
                if (reached[k] && !done[k]) {
                    done[k] = true
                    if (count == piece.size) piece = piece.copyOf(count * 2)
                    piece[count++] = k
                }
            }
        }
        if (leadsOn) continue
        for (c in 0 until count) {
            val i = piece[c]
            region[i] = true
            val x = i % w; val y = i / w
            if (x < box[0]) box[0] = x
            if (x > box[2]) box[2] = x
            if (y < box[1]) box[1] = y
            if (y > box[3]) box[3] = y
        }
    }
}
