package com.example.paint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingTest {
    @Test
    fun strokeIsRecordedFromStartToFinish() {
        val d = Drawing()
        d.start(Point(0f, 0f))
        d.extend(Point(1f, 1f))
        d.extend(Point(2f, 2f))
        assertEquals(3, d.currentPoints.size)
        assertTrue(d.strokes.isEmpty())
        d.finish()
        assertEquals(1, d.strokes.size)
        assertEquals(3, d.strokes[0].points.size)
        assertTrue(d.currentPoints.isEmpty())
    }

    @Test
    fun extendWithoutStartIsIgnored() {
        val d = Drawing()
        d.extend(Point(1f, 1f))
        d.finish()
        assertTrue(d.strokes.isEmpty())
    }

    private fun stroke(d: Drawing) {
        d.start(Point(0f, 0f)); d.extend(Point(1f, 1f)); d.finish()
    }

    @Test
    fun undoAndRedoMoveStrokesBetweenStacks() {
        val d = Drawing()
        stroke(d); stroke(d)
        assertTrue(d.canUndo)
        assertTrue(!d.canRedo)
        d.undo()
        assertEquals(1, d.strokes.size)
        assertTrue(d.canRedo)
        d.redo()
        assertEquals(2, d.strokes.size)
        assertTrue(!d.canRedo)
    }

    @Test
    fun newStrokeClearsRedo() {
        val d = Drawing()
        stroke(d)
        d.undo()
        stroke(d)
        assertTrue(!d.canRedo)
    }

    @Test
    fun strokeKeepsItsColor() {
        val d = Drawing()
        d.start(Point(0f, 0f), 0xFFFF0000.toInt()); d.extend(Point(1f, 1f)); d.finish()
        assertEquals(0xFFFF0000.toInt(), d.strokes[0].color)
    }
}
