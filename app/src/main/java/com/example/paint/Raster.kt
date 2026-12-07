package com.example.paint

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas

/**
 * Bitmap cache of a [Drawing]. New actions are applied incrementally; after an undo
 * (or a size change) the picture is rebuilt by replaying every action.
 */
class Raster {
    private var bitmap: Bitmap? = null

    /** The last rendered picture, or null before the first draw. */
    val current: Bitmap? get() = bitmap
    private var canvas: AndroidCanvas? = null
    private var w = 0
    private var h = 0
    private var applied = 0
    private var structure = -1

    fun update(drawing: Drawing, width: Int, height: Int): Bitmap {
        var bmp = bitmap
        if (bmp == null || width != w || height != h) {
            bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap = bmp
            canvas = AndroidCanvas(bmp)
            w = width
            h = height
            structure = -1
        }
        val actions = drawing.actions
        if (structure != drawing.structure || applied > actions.size) {
            bmp.eraseColor(CANVAS_COLOR)
            applied = 0
            structure = drawing.structure
        }
        while (applied < actions.size) {
            apply(bmp, actions[applied])
            applied++
        }
        return bmp
    }

    private fun apply(bmp: Bitmap, action: Action) {
        when (action) {
            is Stroke -> renderBrush(canvas!!, action.points, action.color, action.width, action.style)
            is Shape -> renderShape(canvas!!, action.points, action.color)
            is SetBackground -> bmp.eraseColor(action.color)
            is Fill -> {
                val px = IntArray(w * h)
                bmp.getPixels(px, 0, w, 0, 0, w, h)
                if (floodFill(px, w, h, action.x, action.y, action.color) > 0) {
                    bmp.setPixels(px, 0, w, 0, 0, w, h)
                }
            }
        }
    }
}
