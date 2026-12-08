package com.example.paint

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import java.util.IdentityHashMap
import android.graphics.Canvas as AndroidCanvas

/**
 * Bitmap cache of a [Drawing]. New actions are applied incrementally. When the end of the action
 * list changes (undo, clear, new action after undo) the picture is restored from the nearest saved
 * snapshot ([Checkpoints]) and only the actions after it are replayed.
 *
 * Flood fills are the expensive part (a full-screen fill takes ~250 ms on a phone): each one is
 * computed once and recorded as a [FillPatch]; replaying it just re-applies the patch.
 */
class Raster {
    private var bitmap: Bitmap? = null

    /** The last rendered picture, or null before the first draw. */
    val current: Bitmap? get() = bitmap
    private var canvas: AndroidCanvas? = null
    private var w = 0
    private var h = 0

    /** The bitmap shows the first [applied] actions, the last of which is [lastApplied]. */
    private var applied = 0
    private var lastApplied: Action? = null
    private var costSinceCheckpoint = 0
    private val checkpoints = Checkpoints<Bitmap>(MAX_CHECKPOINTS)

    /** Recorded fills, by action identity (two fills with equal data are different fills). */
    private val patches = IdentityHashMap<Fill, FillPatch>()
    private var buffer = IntArray(0)
    private val copyPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC) }

    fun update(drawing: Drawing, width: Int, height: Int): Bitmap {
        var bmp = bitmap
        if (bmp == null || width != w || height != h) {
            bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap = bmp
            canvas = AndroidCanvas(bmp)
            w = width
            h = height
            checkpoints.clear().forEach { it.recycle() }
            patches.clear()   // patches are in pixel coordinates of the old size
            reset(bmp)
        }
        val actions = drawing.actions
        if (!isPrefix(actions, applied, lastApplied)) {
            // The end of the list changed: go back to the closest picture we still have.
            checkpoints.prune(actions).forEach { it.recycle() }
            forgetUnusedPatches(drawing)
            val cp = checkpoints.best(actions)
            if (cp != null) {
                canvas!!.drawBitmap(cp.snapshot, 0f, 0f, copyPaint)
                applied = cp.count
                lastApplied = cp.last
            } else {
                reset(bmp)
            }
            costSinceCheckpoint = 0
        }
        while (applied < actions.size) {
            val action = actions[applied]
            apply(bmp, action)
            applied++
            lastApplied = action
            costSinceCheckpoint += replayCost(action)
            if (costSinceCheckpoint >= CHECKPOINT_COST) {
                checkpoints.add(applied, action, bmp.copy(Bitmap.Config.ARGB_8888, false))
                    .forEach { it.recycle() }
                costSinceCheckpoint = 0
            }
        }
        return bmp
    }

    private fun reset(bmp: Bitmap) {
        bmp.eraseColor(CANVAS_COLOR)
        applied = 0
        lastApplied = null
        costSinceCheckpoint = 0
    }

    /** Drops recorded fills that can no longer come back (neither drawn nor redoable). */
    private fun forgetUnusedPatches(drawing: Drawing) {
        if (patches.isEmpty()) return
        val alive = java.util.Collections.newSetFromMap(IdentityHashMap<Action, Boolean>())
        alive.addAll(drawing.actions)
        alive.addAll(drawing.redoActions)
        patches.keys.retainAll { it in alive }
    }

    private fun buffer(size: Int): IntArray {
        if (buffer.size < size) buffer = IntArray(size)
        return buffer
    }

    private fun apply(bmp: Bitmap, action: Action) {
        when (action) {
            is Stroke -> renderBrush(canvas!!, action.points, action.color, action.width, action.style)
            is Shape -> renderShape(canvas!!, action.points, action.color)
            is SetBackground -> bmp.eraseColor(action.color)
            is Fill -> {
                val patch = patches[action] ?: run {
                    val px = buffer(w * h)
                    bmp.getPixels(px, 0, w, 0, 0, w, h)
                    computeFill(px, w, h, action.x, action.y, action.color)?.also { patches[action] = it }
                } ?: return
                // Only read and write back the rectangle the fill touches.
                val rect = buffer(patch.width * patch.height)
                bmp.getPixels(rect, 0, patch.width, patch.left, patch.top, patch.width, patch.height)
                patch.applyToRect(rect)
                bmp.setPixels(rect, 0, patch.width, patch.left, patch.top, patch.width, patch.height)
            }
        }
    }

    private companion object {
        /** Each snapshot is a full-screen bitmap (~12 MB of native memory on the phone). */
        const val MAX_CHECKPOINTS = 8
    }
}
