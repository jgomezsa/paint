package com.example.paint

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal val Ink = Color(0xFF25303B)
internal val Muted = Color(0xFF5B6772)
internal val Blue = Color(0xFF2F6BFF)


/** Bottom sheet to pick a color; [onColor] is called live with the ARGB value. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorPickerSheet(
    argb: Int,
    recents: List<Int>,
    onColor: (Int) -> Unit,
    onDone: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDone,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        var hsv by remember { mutableStateOf(rgbToHsv(argb)) }
        var alpha by remember { mutableFloatStateOf(((argb ushr 24) and 0xFF) / 255f) }
        val rgb = hsvToRgb(hsv.h, hsv.s, hsv.v)
        val current = withAlpha(rgb, alpha)

        fun update(h: Hsv = hsv, a: Float = alpha) {
            hsv = h
            alpha = a
            onColor(withAlpha(hsvToRgb(h.h, h.s, h.v), a))
        }

        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = 16.dp).padding(bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColorBadge(Color(current))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Seleccione el color", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
                    val named = remember(rgb) { colorName(rgb) }
                    if (named.exact) {
                        Text(
                            named.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        // Only close to a named colour: tapping the name jumps to that exact colour
                        // (keeping the opacity). The small swatch shows what it would become.
                        Row(
                            Modifier.clip(RoundedCornerShape(8.dp))
                                .clickable { update(h = rgbToHsv(named.rgb)) }
                                .semantics { contentDescription = "Usar el color exacto ${named.name}" }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("≈ ", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Muted)
                            Box(
                                Modifier.size(14.dp).clip(CircleShape).background(Color(named.rgb))
                                    .border(1.dp, Color(0x33000000), CircleShape),
                            )
                            Text(
                                " ${named.name}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Blue,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(" ›", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Blue)
                        }
                    }
                    Text(
                        "${hexString(rgb)} · Opacidad ${(alpha * 100).roundToInt()} %",
                        fontSize = 14.sp, color = Muted,
                    )
                }
                DoneButton(onDone)
            }

            Spacer(Modifier.height(16.dp))
            // Big wheel on its own (80 % of the width), sliders below it at full width.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ColorWheel(
                    hsv, { update(h = if (hsv.v == 0f) it.copy(v = 1f) else it) },
                    Modifier.fillMaxWidth(0.8f),
                )
            }
            Spacer(Modifier.height(16.dp))
            Column(Modifier.fillMaxWidth()) {
                SliderLabel("Brillo", hsv.v)
                GradientSlider(hsv.v, { update(h = hsv.copy(v = it)) }) { w, _ ->
                    drawRect(Brush.horizontalGradient(listOf(Color.Black, Color(hsvToRgb(hsv.h, hsv.s, 1f)))))
                }
                Spacer(Modifier.height(12.dp))
                SliderLabel("Opacidad", alpha)
                GradientSlider(alpha, { update(a = it) }) { w, h ->
                    drawChecker(w, h)
                    drawRect(Brush.horizontalGradient(listOf(Color(rgb).copy(alpha = 0f), Color(rgb))))
                }
            }

            if (recents.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("Usados recientemente", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Muted)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    recents.forEach { c ->
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                                .border(if (c == current) BorderStroke(3.dp, Blue) else BorderStroke(1.dp, Color(0x22000000)), CircleShape)
                                .clickable { update(h = rgbToHsv(c), a = ((c ushr 24) and 0xFF) / 255f) },
                        )
                    }
                }
            }

            var expanded by remember { mutableStateOf(false) }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Paleta", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Muted)
                Text(
                    if (expanded) "Ver menos" else "Ver todos",
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Blue,
                    modifier = Modifier.clickable { expanded = !expanded },
                )
            }
            Spacer(Modifier.height(8.dp))
            (if (expanded) FullPalette else BasePalette).chunked(10).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { c ->
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(Color(c))
                                .border(
                                    if (c == (rgb or (0xFF shl 24))) BorderStroke(3.dp, Blue) else BorderStroke(1.dp, Color(0x22000000)),
                                    RoundedCornerShape(8.dp),
                                )
                                .clickable { update(h = rgbToHsv(c)) },
                        )
                    }
                    repeat(10 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun SliderLabel(text: String, value: Float) {
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Muted)
        Text("${(value * 100).roundToInt()} %", fontSize = 16.sp, color = Ink)
    }
}

@Composable
private fun ColorBadge(color: Color) {
    Canvas(Modifier.size(48.dp)) {
        val r = size.width / 2
        val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height)) }
        clipPath(circle) { drawChecker(size.width, size.height) }
        drawCircle(color, r, Offset(r, r))
        drawCircle(Color(0x33000000), r - 0.5.dp.toPx(), Offset(r, r), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
    }
}

private fun DrawScope.drawChecker(w: Float, h: Float) {
    val cell = 8.dp.toPx()
    drawRect(Color.White)
    var row = 0
    var y = 0f
    while (y < h) {
        var col = 0
        var x = 0f
        while (x < w) {
            if ((row + col) % 2 == 0) drawRect(Color(0xFFD8D8D8), Offset(x, y), Size(cell, cell))
            x += cell; col++
        }
        y += cell; row++
    }
}

@Composable
private fun ColorWheel(hsv: Hsv, onChange: (Hsv) -> Unit, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(hsv)
    // Screen angle runs clockwise from 3 o'clock; hue runs the other way (red right, green top).
    val sweep = remember {
        (0..12).map { Color(hsvToRgb(((360 - it * 30) % 360).toFloat(), 1f, 1f)) }
    }
    Canvas(
        modifier.aspectRatio(1f).pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                fun upd(p: Offset) {
                    val d = p - Offset(size.width / 2f, size.height / 2f)
                    val ang = Math.toDegrees(atan2(d.y, d.x).toDouble()).toFloat()
                    val hue = (((360f - ang) % 360f) + 360f) % 360f
                    onChange(current.copy(h = hue, s = min(d.getDistance() / (size.width / 2f), 1f)))
                }
                upd(down.position)
                down.consume()
                drag(down.id) { upd(it.position); it.consume() }
            }
        },
    ) {
        val r = size.width / 2
        drawCircle(Brush.sweepGradient(sweep), r)
        drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), radius = r))
        val a = Math.toRadians((360f - hsv.h).toDouble())
        val pos = Offset(r + (cos(a) * hsv.s * r).toFloat(), r + (sin(a) * hsv.s * r).toFloat())
        drawCircle(Color.White, 15.dp.toPx(), pos)
        drawCircle(Color(hsvToRgb(hsv.h, hsv.s, hsv.v)), 12.dp.toPx(), pos)
    }
}

@Composable
internal fun GradientSlider(
    value: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    track: DrawScope.(w: Float, h: Float) -> Unit,
) {
    // The gesture handler is installed once; always call the latest onChange.
    val latestOnChange by rememberUpdatedState(onChange)
    Canvas(
        modifier.fillMaxWidth().height(36.dp).pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val r = size.height / 2f
                fun upd(x: Float) = latestOnChange(((x - r) / (size.width - 2 * r)).coerceIn(0f, 1f))
                upd(down.position.x)
                down.consume()
                drag(down.id) { upd(it.position.x); it.consume() }
            }
        },
    ) {
        val h = size.height
        val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, h, CornerRadius(h / 2))) }
        clipPath(clip) { track(size.width, h) }
        val cx = h / 2 + value * (size.width - h)
        drawCircle(Color(0x33000000), h / 2 - 1.dp.toPx() + 2.dp.toPx(), Offset(cx, h / 2))
        drawCircle(Color.White, h / 2 - 2.dp.toPx(), Offset(cx, h / 2))
    }
}

@Composable
internal fun DoneButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Blue),
        shape = RoundedCornerShape(14.dp),
    ) { Text("Hecho", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}
