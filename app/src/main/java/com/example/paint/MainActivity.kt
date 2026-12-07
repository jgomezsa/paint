package com.example.paint

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableLongStateOf
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    PaintScreen(innerPadding)
                }
            }
        }
    }
}

enum class Tool { Brush, Eraser, Fill, Shape }

@Composable
fun PaintScreen(contentPadding: PaddingValues = PaddingValues()) {
    val drawing = remember { Drawing() }
    val raster = remember { Raster() }
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    // Bumped on every change so the UI and Canvas redraw.
    var version by remember { mutableIntStateOf(0) }
    var tool by remember { mutableStateOf(Tool.Brush) }
    var color by remember { mutableIntStateOf(BLACK) }
    var showPicker by remember { mutableStateOf(false) }
    var showBrush by remember { mutableStateOf(false) }
    var brushWidth by remember { mutableFloatStateOf(DEFAULT_WIDTH) }
    var brushStyle by remember { mutableStateOf(BrushStyle.Pen) }
    val recents = remember { mutableStateListOf<Int>() }

    // The system Back gesture (swipe from the left/right edge) must not close the app by accident:
    // the first Back only warns, a second one within 2 seconds exits.
    var lastBack by remember { mutableLongStateOf(0L) }
    BackHandler {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBack < 2000) (context as? Activity)?.finish()
        else {
            lastBack = now
            Toast.makeText(context, "Desliza otra vez para salir", Toast.LENGTH_SHORT).show()
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(DangerColor),
                    contentAlignment = Alignment.Center,
                ) { IconGlyph(Icons.Eraser, Color.White, 30.dp) }
            },
            title = { Text("Borrar imagen") },
            text = { Text("¿Seguro que quieres borrar la imagen? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = { drawing.clear(); version++; confirmDelete = false }) { Text("Borrar", color = DangerColor) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }

    if (showBrush) {
        BrushSheet(
            color = color,
            width = brushWidth,
            style = brushStyle,
            onWidth = { brushWidth = it },
            onStyle = { brushStyle = it },
            onDone = { showBrush = false },
        )
    }

    if (showPicker) {
        ColorPickerSheet(
            argb = color,
            recents = recents,
            onColor = { color = it },
            onDone = {
                recents.remove(color)
                recents.add(0, color)
                while (recents.size > 8) recents.removeAt(recents.lastIndex)
                showPicker = false
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
        version // read state so toolbar enabled-states refresh
        MenuBar(
            tool = tool,
            canUndo = drawing.canUndo,
            canRedo = drawing.canRedo,
            onColor = { showPicker = true },
            // First tap selects the brush; tapping it again opens its settings.
            onBrush = { if (tool == Tool.Brush) showBrush = true else tool = Tool.Brush },
            onEraser = { tool = if (tool == Tool.Eraser) Tool.Brush else Tool.Eraser },
            onFill = { tool = Tool.Fill },
            onShape = { tool = Tool.Shape },
            onUndo = { drawing.undo(); version++ },
            onRedo = { drawing.redo(); version++ },
            onSave = {
                val bmp = raster.current
                val ok = bmp != null && saveToGallery(context, bmp)
                Toast.makeText(context, if (ok) "Imagen guardada" else "No se pudo guardar la imagen", Toast.LENGTH_SHORT).show()
            },
            onDelete = { confirmDelete = true },
        )
        DrawingCanvas(
            drawing = drawing,
            color = if (tool == Tool.Eraser) drawing.background else color,
            raster = raster,
            fillMode = tool == Tool.Fill,
            shapeMode = tool == Tool.Shape,
            brushWidth = brushWidth,
            brushStyle = if (tool == Tool.Eraser) BrushStyle.Pen else brushStyle,
            version = version,
            onChanged = { version++ },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

private val IconColor = Color(0xFF25303B)
private val DangerColor = Color(0xFFC0344A)
private val IconDisabled = Color(0xFFB8C0C6)

/** Top strip with the icon-based menu. */
@Composable
fun MenuBar(
    tool: Tool,
    canUndo: Boolean,
    canRedo: Boolean,
    onColor: () -> Unit,
    onBrush: () -> Unit,
    onEraser: () -> Unit,
    onFill: () -> Unit,
    onShape: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(Color.White)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolIcon(Icons.Palette, "Color", onClick = onColor)
        ToolIcon(Icons.Brush, "Brush", selected = tool == Tool.Brush, onClick = onBrush)
        ToolIcon(Icons.Eraser, "Eraser", selected = tool == Tool.Eraser, onClick = onEraser)
        ToolIcon(Icons.Fill, "Fill", selected = tool == Tool.Fill, onClick = onFill)
        ToolIcon(Icons.Shape, "Shape", selected = tool == Tool.Shape, onClick = onShape)
        Box(
            Modifier.padding(horizontal = 6.dp).width(1.dp).height(28.dp)
                .background(Color(0xFFD9DEE2))
        )
        ToolIcon(Icons.Undo, "Undo", enabled = canUndo, onClick = onUndo)
        ToolIcon(Icons.Redo, "Redo", enabled = canRedo, onClick = onRedo)
        Spacer(Modifier.weight(1f))
        Box {
            ToolIcon(Icons.More, "More", onClick = { menuOpen = true })
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Guardar dibujo") },
                    leadingIcon = { IconGlyph(Icons.Save, IconColor) },
                    onClick = { menuOpen = false; onSave() },
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Borrar imagen", color = DangerColor) },
                    leadingIcon = { IconGlyph(Icons.Eraser, DangerColor) },
                    onClick = { menuOpen = false; onDelete() },
                )
            }
        }
    }
}

@Composable
fun ToolIcon(
    icon: IconSpec,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
) {
    val tint = if (enabled) IconColor else IconDisabled
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFFE3EAF0) else Color.Transparent)
            .border(1.5.dp, if (selected) Blue else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(26.dp)) {
            val scale = size.width / 24f
            withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
                // Paths are on a 24x24 grid; stroke width is expressed in grid units.
                val s = DrawStroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                icon.paths.forEach { drawPath(it.toPath(), tint, style = s) }
                icon.dots.forEach { drawCircle(tint, radius = 1.3f, center = Offset(it.first, it.second)) }
            }
        }
    }
}

@Composable
fun DrawingCanvas(
    drawing: Drawing,
    color: Int,
    raster: Raster,
    fillMode: Boolean,
    shapeMode: Boolean,
    brushWidth: Float,
    brushStyle: BrushStyle,
    version: Int,
    onChanged: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentColor by rememberUpdatedState(color)
    val currentFillMode by rememberUpdatedState(fillMode)
    val currentShapeMode by rememberUpdatedState(shapeMode)
    val currentWidth by rememberUpdatedState(brushWidth)
    val currentStyle by rememberUpdatedState(brushStyle)
    Canvas(
        modifier = modifier
            .background(Color(CANVAS_COLOR))
            // Ask the system not to treat edge swipes on the canvas as Back/gesture navigation
            // (Android caps this at about 200dp of height per screen edge).
            .systemGestureExclusion()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (currentFillMode) {
                        drawing.fill(down.position.x.toInt(), down.position.y.toInt(), currentColor)
                        down.consume()
                        onChanged()
                        drag(down.id) { it.consume() }
                        return@awaitEachGesture
                    }
                    drawing.start(
                        Point(down.position.x, down.position.y),
                        currentColor, currentWidth, currentStyle, currentShapeMode,
                    )
                    onChanged()
                    drag(down.id) { change ->
                        drawing.extend(Point(change.position.x, change.position.y))
                        change.consume()
                        onChanged()
                    }
                    drawing.finish()
                    onChanged()
                }
            },
    ) {
        version // read so changes trigger a redraw
        val bmp = raster.update(drawing, size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
        drawImage(bmp.asImageBitmap())
        if (drawing.currentIsShape) {
            // Only an outline while the finger is down; the fill happens when it is lifted.
            drawShapeOutline(drawing.currentPoints)
        } else {
            drawBrushStroke(drawing.currentPoints, drawing.currentStrokeColor, drawing.currentWidth, drawing.currentStyle)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PaintScreenPreview() {
    MaterialTheme { PaintScreen() }
}

/** Icon on the 24x24 grid drawn at [size], for use outside a [ToolIcon] button. */
@Composable
fun IconGlyph(icon: IconSpec, tint: Color, size: androidx.compose.ui.unit.Dp = 24.dp) {
    Canvas(Modifier.size(size)) {
        val scale = size.toPx() / 24f
        withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
            val s = DrawStroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            icon.paths.forEach { drawPath(it.toPath(), tint, style = s) }
            icon.dots.forEach { drawCircle(tint, radius = 1.3f, center = Offset(it.first, it.second)) }
        }
    }
}
