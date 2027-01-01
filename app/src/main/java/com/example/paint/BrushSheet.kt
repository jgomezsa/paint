package com.example.paint

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min
import kotlin.math.roundToInt

private val Panel = Color(0xFFF7F8F9)
private val Outline = Color(0xFFD9DEE2)

@Composable
private fun StepButton(label: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier.padding(horizontal = 4.dp).size(36.dp).clip(CircleShape)
            .background(Color(0xFFE8EBEE))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink) }
}

/** Bottom sheet to pick brush width and style. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrushSheet(
    color: Int,
    width: Float,
    style: BrushStyle,
    onWidth: (Float) -> Unit,
    onStyle: (BrushStyle) -> Unit,
    onDone: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDone,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        var category by remember { mutableStateOf(style.category) }
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = 16.dp).padding(bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Pincel", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text("${style.label} · ${width.roundToInt()} px", fontSize = 16.sp, color = Muted)
                }
                DoneButton(onDone)
            }

            Spacer(Modifier.height(16.dp))
            Canvas(
                Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(20.dp))
                    .background(Panel).border(1.dp, Outline, RoundedCornerShape(20.dp)),
            ) {
                drawBrushStroke(demoWave(size.width, size.height), color, min(width, size.height * 0.7f), style)
            }

            // Big round-thumb slider (tap anywhere or drag) plus − / + buttons, so the size can
            // always be changed, also from the minimum where a thin thumb is hard to grab.
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Tamaño", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Muted)
                StepButton("−", "Reducir tamaño") { onWidth(stepBrushSize(width, -1)) }
                GradientSlider(
                    brushSizeFraction(width), { onWidth(brushSizeFromFraction(it)) },
                    Modifier.weight(1f),
                ) { w, h ->
                    drawRect(Color(0xFFE8EBEE))
                    drawRect(Blue, size = Size(h / 2 + brushSizeFraction(width) * (w - h), h))
                }
                StepButton("+", "Aumentar tamaño") { onWidth(stepBrushSize(width, +1)) }
                Text(
                    "${width.roundToInt()} px", fontSize = 16.sp, color = Ink,
                    modifier = Modifier.width(56.dp), textAlign = TextAlign.End,
                )
            }

            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BrushCategory.entries.forEach { cat ->
                    val selected = cat == category
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(if (selected) Ink else Color.White)
                            .border(1.dp, if (selected) Ink else Outline, RoundedCornerShape(50))
                            .clickable { category = cat }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(cat.label, fontSize = 15.sp, color = if (selected) Color.White else Ink)
                    }
                }
            }

            BrushStyle.entries.filter { it.category == category }.chunked(3).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { b ->
                        val selected = b == style
                        Column(Modifier.weight(1f).clickable { onStyle(b) }) {
                            Canvas(
                                Modifier.fillMaxWidth().aspectRatio(1.5f)
                                    .clip(RoundedCornerShape(14.dp)).background(Color(0xFFFAFAF7))
                                    .border(
                                        if (selected) BorderStroke(3.dp, Blue) else BorderStroke(1.dp, Outline),
                                        RoundedCornerShape(14.dp),
                                    ),
                            ) {
                                val sample = if (b.category == BrushCategory.Colors) 0xFF000000.toInt() else b.sampleColor
                                drawBrushStroke(demoWave(size.width, size.height), sample, 9.dp.toPx(), b)
                            }
                            Text(
                                b.label, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                                color = if (selected) Blue else Ink,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
