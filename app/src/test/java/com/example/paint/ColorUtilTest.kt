package com.example.paint

import org.junit.Assert.assertEquals
import org.junit.Test

class ColorUtilTest {
    @Test
    fun primaries() {
        assertEquals(0xFFFF0000.toInt(), hsvToRgb(0f, 1f, 1f))
        assertEquals(0xFF00FF00.toInt(), hsvToRgb(120f, 1f, 1f))
        assertEquals(0xFF0000FF.toInt(), hsvToRgb(240f, 1f, 1f))
        assertEquals(0xFF000000.toInt(), hsvToRgb(50f, 1f, 0f))
    }

    @Test
    fun roundTrip() {
        val c = 0xFFF1E66B.toInt()
        val hsv = rgbToHsv(c)
        assertEquals(c, hsvToRgb(hsv.h, hsv.s, hsv.v))
    }

    @Test
    fun hexAndAlpha() {
        assertEquals("#F1E66B", hexString(0xFFF1E66B.toInt()))
        assertEquals(0x80102030.toInt(), withAlpha(0xFF102030.toInt(), 128f / 255f))
    }
}
