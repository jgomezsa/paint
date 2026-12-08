package com.example.paint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckpointsTest {
    private fun stroke() = Stroke(listOf(Point(0f, 0f), Point(1f, 1f)))

    @Test
    fun prefixIsCheckedByIdentity() {
        val a = stroke(); val b = stroke()
        val actions = listOf<Action>(a, b)
        assertTrue(isPrefix(actions, 0, null))
        assertTrue(isPrefix(actions, 1, a))
        assertTrue(isPrefix(actions, 2, b))
        assertFalse(isPrefix(actions, 2, stroke()))   // equal data, different action
        assertFalse(isPrefix(actions, 3, b))
    }

    @Test
    fun undoUsesNearestEarlierSnapshot() {
        val d = Drawing()
        val cp = Checkpoints<String>(6)
        repeat(5) { d.fill(1, 1, BLACK); cp.add(d.actions.size, d.actions.last(), "after${d.actions.size}") }
        d.undo()
        cp.prune(d.actions)
        assertEquals("after4", cp.best(d.actions)!!.snapshot)
        d.undo(); d.undo()
        cp.prune(d.actions)
        assertEquals("after2", cp.best(d.actions)!!.snapshot)
    }

    @Test
    fun snapshotsAfterAReplacedActionAreDropped() {
        val d = Drawing()
        val cp = Checkpoints<String>(6)
        d.fill(1, 1, BLACK); cp.add(1, d.actions.last(), "one")
        d.fill(1, 1, BLACK); cp.add(2, d.actions.last(), "two")
        d.undo()
        d.start(Point(0f, 0f)); d.extend(Point(2f, 2f)); d.finish()   // new action at index 1
        val dropped = cp.prune(d.actions)
        assertEquals(listOf("two"), dropped)
        assertEquals("one", cp.best(d.actions)!!.snapshot)
    }

    @Test
    fun clearDropsEverything() {
        val d = Drawing()
        val cp = Checkpoints<String>(6)
        d.fill(1, 1, BLACK); cp.add(1, d.actions.last(), "one")
        d.clear()
        cp.prune(d.actions)
        assertNull(cp.best(d.actions))
        assertEquals(0, cp.size)
    }

    @Test
    fun snapshotsStaySpreadOverTheHistory() {
        val cp = Checkpoints<Int>(3)
        val actions = (1..9).map { stroke() }
        for (i in 1..9) cp.add(i, actions[i - 1], i)
        assertEquals(3, cp.size)
        // The newest is always kept and the oldest survives, so undoing far back stays cheap.
        assertEquals(9, cp.best(actions)!!.snapshot)
        assertEquals(1, cp.best(actions.take(2))!!.snapshot)
    }

    @Test
    fun fillCostsMoreThanAShortStroke() {
        assertTrue(replayCost(Fill(0, 0, BLACK)) > replayCost(stroke()))
    }
}
