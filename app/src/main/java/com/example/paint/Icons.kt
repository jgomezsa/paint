package com.example.paint

import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.Path

/** Outline icon on a 24x24 grid: stroked SVG paths plus small filled dots. */
class IconSpec(pathData: List<String>, val dots: List<Pair<Float, Float>> = emptyList()) {
    val paths: List<PathHolder> = pathData.map { PathHolder(it) }

    class PathHolder(private val data: String) {
        fun toPath(): Path = PathParser().parsePathString(data).toPath()
    }
}

object Icons {
    val Palette = IconSpec(
        listOf("M12 3a9 9 0 1 0 0 18c1.1 0 1.8-.9 1.8-1.8 0-.5-.2-.9-.5-1.2-.3-.3-.5-.7-.5-1.2 0-1 .8-1.8 1.8-1.8H17a4 4 0 0 0 4-4c0-4.4-4-8-9-8z"),
        dots = listOf(7.5f to 11f, 10f to 7.5f, 14.5f to 7.5f),
    )
    val Brush = IconSpec(
        listOf(
            // bristles (leaf shape), ferrule band, neck, handle blob
            "M21 3c-5 .5-9 3.5-10.5 8l2.5 2.5c4.5-1.5 7.5-5.5 8-10.5z",
            "M12.2 8.8c1.6.1 3 1.5 3.3 3.2",
            "M8.5 13l2-2",
            "M11 16l2-2.5",
            "M8.5 13c-2.2-.5-4.5 1.2-4.5 3.4 0 1.3-.6 2.2-1.5 2.7 3 1.3 7 .3 7.9-2.7.4-1.3 0-2.6-.9-3.4",
        ),
    )
    val Fill = IconSpec(
        listOf(
            "m19 11-8-8-8.6 8.6a2 2 0 0 0 0 2.8l5.2 5.2c.8.8 2 .8 2.8 0L19 11z",
            "m5 2 5 5",
            "M2 13h15",
            "M22 20a2 2 0 1 1-4 0c0-1.6 1.7-2.4 2-4 .3 1.6 2 2.4 2 4z",
        ),
    )
    val Eraser = IconSpec(
        listOf(
            "m7 21-4.3-4.3c-1-1-1-2.5 0-3.4l9.6-9.6c1-1 2.5-1 3.4 0l5.6 5.6c1 1 1 2.5 0 3.4L13 21",
            "M22 21H7",
            "m5 11 9 9",
        ),
    )
    val Save = IconSpec(
        listOf(
            "M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z",
            "M17 21v-8H7v8",
            "M7 3v5h8",
        ),
    )
    val Shape = IconSpec(listOf("M12 3 21 9.8 17.5 20.5h-11L3 9.8z"))
    val Undo = IconSpec(listOf("M9 14 4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 0 11H11"))
    val Redo = IconSpec(listOf("m15 14 5-5-5-5", "M20 9H9.5a5.5 5.5 0 0 0 0 11H13"))
    val More = IconSpec(emptyList(), dots = listOf(12f to 5f, 12f to 12f, 12f to 19f))
}
