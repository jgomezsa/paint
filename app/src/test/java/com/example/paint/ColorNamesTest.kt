package com.example.paint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorNamesTest {
    @Test
    fun exactValuesGetTheirOwnName() {
        val n = colorName(0xFF000000.toInt())
        assertTrue(n.exact)
        assertTrue(n.name.startsWith("Negro"))
        assertEquals(ColorName("Amarillo Nápoles", 0xFFECCD6A.toInt(), true), colorName(0xFFECCD6A.toInt()))
    }

    @Test
    fun nearbyValuesGetTheClosestName() {
        // One unit away from Amarillo Nápoles (#ECCD6A).
        val n = colorName(0xFFECCD6B.toInt())
        assertFalse(n.exact)
        assertEquals("Amarillo Nápoles", n.name)
        // The exact named colour, to jump to it from the picker.
        assertEquals(0xFFECCD6A.toInt(), n.rgb)
    }

    @Test
    fun jumpingToTheNamedColourMakesItExact() {
        // The picker keeps colours as HSV; every named colour must survive the round trip.
        for ((rgb, name) in COLOR_NAMES) {
            val hsv = rgbToHsv(rgb)
            val back = hsvToRgb(hsv.h, hsv.s, hsv.v)
            assertEquals(name, rgb, back)
            assertTrue(name, colorName(back).exact)
        }
    }

    @Test
    fun namesDoNotShowRalCodes() {
        assertTrue(COLOR_NAMES.none { it.second.contains(Regex("RAL \\d{4}")) })
    }

    @Test
    fun alphaIsIgnored() {
        assertEquals(colorName(0xFFECCD6A.toInt()), colorName(0x40ECCD6A))
    }

    @Test
    fun labOfWhiteAndBlack() {
        val white = rgbToLab(0xFFFFFF)
        assertEquals(100.0, white.l, 0.01)
        assertEquals(0.0, white.a, 0.01)
        assertEquals(0.0, white.b, 0.01)
        assertEquals(0.0, rgbToLab(0x000000).l, 0.01)
    }

    @Test
    fun listIsLargeAndNamesAreUniquePerValue() {
        assertTrue(COLOR_NAMES.size > 700)
        assertEquals(COLOR_NAMES.size, COLOR_NAMES.map { it.first }.toSet().size)
        assertTrue(COLOR_NAMES.all { it.second.isNotBlank() && (it.first ushr 24) == 0xFF })
    }
}
