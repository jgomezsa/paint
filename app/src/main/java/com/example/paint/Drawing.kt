package com.example.paint

const val BLACK = 0xFF000000.toInt()

/** Initial canvas background; the eraser paints with the current background. */
const val CANVAS_COLOR = 0xFFFFFFFF.toInt()

const val DEFAULT_WIDTH = 20f

/** A point in canvas coordinates (plain Kotlin so it can be unit tested on the JVM). */
data class Point(val x: Float, val y: Float)

/** Anything that changes the picture; replayed in order to render it. */
sealed interface Action

/** A single freehand stroke: the ordered points the finger passed through. */
data class Stroke(
    val points: List<Point>,
    val color: Int = BLACK,
    val width: Float = DEFAULT_WIDTH,
    val style: BrushStyle = BrushStyle.Pen,
) : Action

/** A closed shape drawn with the finger (last point joined to the first) and filled. */
data class Shape(val points: List<Point>, val color: Int = BLACK) : Action

/** Flood fill of the contiguous area under ([x],[y]). */
data class Fill(val x: Int, val y: Int, val color: Int) : Action

/** Changes the background color (only done while nothing has been painted). */
data class SetBackground(val color: Int) : Action

/** Holds the finished actions and the stroke currently being drawn. */
class Drawing {
    private val done = mutableListOf<Action>()
    private val undone = mutableListOf<Action>()
    private var current: MutableList<Point>? = null
    private var currentColor = BLACK
    private var width = DEFAULT_WIDTH
    private var style = BrushStyle.Pen
    private var shape = false

    val actions: List<Action> get() = done

    /** Actions that redo would bring back, most recent undo last. */
    val redoActions: List<Action> get() = undone
    val strokes: List<Stroke> get() = done.filterIsInstance<Stroke>()
    val currentPoints: List<Point> get() = current ?: emptyList()
    val currentStrokeColor: Int get() = currentColor
    val currentWidth: Float get() = width
    val currentStyle: BrushStyle get() = style

    /** True while the stroke being drawn is a filled shape rather than a brush line. */
    val currentIsShape: Boolean get() = shape

    /** Bumped on undo, so a cached rendering knows it must be rebuilt from scratch. */
    var structure = 0
        private set

    /** Color the canvas is cleared to (and the eraser paints with). */
    val background: Int
        get() = (done.lastOrNull { it is SetBackground } as SetBackground?)?.color ?: CANVAS_COLOR

    /** True while nothing but (possibly) a background color has been done. */
    val isBlank: Boolean get() = done.none { it !is SetBackground }

    fun start(
        p: Point,
        color: Int = BLACK,
        strokeWidth: Float = DEFAULT_WIDTH,
        brush: BrushStyle = BrushStyle.Pen,
        asShape: Boolean = false,
    ) {
        shape = asShape
        currentColor = color
        width = strokeWidth
        style = brush
        current = mutableListOf(p)
    }

    fun extend(p: Point) {
        current?.add(p)
    }

    fun finish() {
        current?.let {
            if (shape) {
                // A shape needs an area; a tap or a straight line fills nothing.
                if (it.size >= 3) {
                    done.add(Shape(it.toList(), currentColor))
                    undone.clear()
                }
            } else {
                done.add(Stroke(it.toList(), currentColor, width, style))
                undone.clear()
            }
        }
        current = null
    }

    /** Fills the area at ([x],[y]); on a blank canvas this just sets the background color. */
    fun fill(x: Int, y: Int, color: Int) {
        if (isBlank) done.add(SetBackground(blendOver(CANVAS_COLOR, color)))
        else done.add(Fill(x, y, color))
        undone.clear()
    }

    val canUndo: Boolean get() = done.isNotEmpty()
    val canRedo: Boolean get() = undone.isNotEmpty()

    fun undo() {
        if (done.isNotEmpty()) {
            undone.add(done.removeAt(done.lastIndex))
            structure++
        }
    }

    /** Removes everything, including the background color (not undoable). */
    fun clear() {
        done.clear()
        undone.clear()
        current = null
        structure++
    }

    fun redo() {
        if (undone.isNotEmpty()) done.add(undone.removeAt(undone.lastIndex))
    }
}
