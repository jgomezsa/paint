package com.example.paint

/**
 * Saved renderings of the picture after the first [Entry.count] actions, so that undo (or any change
 * at the end of the action list) only has to replay the few actions after the nearest snapshot
 * instead of the whole drawing. Plain Kotlin (generic snapshot type) so it can be unit tested.
 *
 * An entry is valid while the action list still starts with the same actions it was taken after;
 * the list only ever changes at its end (append, undo, redo, clear), so it is enough to check that
 * the action at position count-1 is the very same object ([Entry.last]).
 */
class Checkpoints<T>(private val max: Int) {
    class Entry<T>(val count: Int, val last: Action?, val snapshot: T)

    private val entries = ArrayList<Entry<T>>()

    val size: Int get() = entries.size

    /**
     * Adds a snapshot taken after the first [count] actions; returns snapshots dropped to stay within
     * [max]. Instead of always dropping the oldest, the snapshot whose removal leaves the smallest gap
     * is dropped, so snapshots stay spread over the whole history and undoing far back never has to
     * replay everything.
     */
    fun add(count: Int, last: Action?, snapshot: T): List<T> {
        entries.add(Entry(count, last, snapshot))
        val dropped = ArrayList<T>()
        while (entries.size > max) {
            if (entries.size < 3) {
                dropped.add(entries.removeAt(0).snapshot)
                continue
            }
            var victim = 1
            var smallest = Int.MAX_VALUE
            for (i in 1 until entries.size - 1) {
                val gap = entries[i + 1].count - entries[i - 1].count
                if (gap < smallest) { smallest = gap; victim = i }
            }
            dropped.add(entries.removeAt(victim).snapshot)
        }
        return dropped
    }

    /** Removes entries that no longer match [actions]; returns their snapshots (to be freed). */
    fun prune(actions: List<Action>): List<T> {
        val dropped = ArrayList<T>()
        val it = entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (!isPrefix(actions, e.count, e.last)) {
                dropped.add(e.snapshot)
                it.remove()
            }
        }
        return dropped
    }

    /** The valid entry covering the most actions, or null. Call [prune] first. */
    fun best(actions: List<Action>): Entry<T>? =
        entries.filter { isPrefix(actions, it.count, it.last) }.maxByOrNull { it.count }

    fun clear(): List<T> {
        val all = entries.map { it.snapshot }
        entries.clear()
        return all
    }
}

/** True when [actions] still starts with the [count] actions whose last one is [last]. */
fun isPrefix(actions: List<Action>, count: Int, last: Action?): Boolean =
    count <= actions.size && (count == 0 || actions[count - 1] === last)

/**
 * Rough cost of re-rendering an action, used to decide when to save a snapshot: a replayed flood fill
 * re-applies its recorded [FillPatch] (still a pass over its pixels), particle/texture brushes draw
 * many small marks per point.
 */
fun replayCost(action: Action): Int = when (action) {
    is Fill -> 4
    is SetBackground -> 1
    is Shape -> 1
    is Stroke -> {
        val heavy = action.style.category == BrushCategory.Particles ||
            action.style == BrushStyle.Crayon || action.style == BrushStyle.Oil ||
            action.style.category == BrushCategory.Colors
        1 + action.points.size / (if (heavy) 20 else 200)
    }
}

/** A snapshot is saved once the actions since the previous one add up to this cost. */
const val CHECKPOINT_COST = 12
