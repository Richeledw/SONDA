package com.ytmrs.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ytmrs.android.playback.EqualizerEngine
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii
import kotlin.math.roundToInt

@Composable
fun EqualizerSettingsContent(
    settings: AppSettings,
    accent: Color,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
) {
    val bands = if (settings.eqBands.size == 10) settings.eqBands else List(10) { 0f }
    val activePreset = EqualizerEngine.matchingPreset(bands)
    var presetMenuExpanded by remember { mutableStateOf(false) }

    fun applyEq(
        enabled: Boolean = settings.eqEnabled,
        noClip: Boolean = settings.eqNoClip,
        newBands: List<Float> = bands,
    ) {
        EqualizerEngine.update(enabled, noClip, newBands)
        onUpdateSettings {
            it.copy(eqEnabled = enabled, eqNoClip = noClip, eqBands = newBands)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(YtmRadii.Panel))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(YtmRadii.Panel))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Fila 1: Ecualizador (interruptor general)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ecualizador",
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = YtmColors.Text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Da forma al sonido desde el grave profundo hasta el agudo. Solo cambia lo que oyes: no las descargas ni lo que oyen otros en un Jam.",
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.sp,
                        color = YtmColors.TextDim,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = settings.eqEnabled,
                    onCheckedChange = { v -> applyEq(enabled = v) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color.White.copy(alpha = 0.22f),
                    ),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(Color.White.copy(alpha = 0.08f)),
            )

            // Fila 2: Preajuste (menú desplegable estilo escritorio)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Preajuste",
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = YtmColors.Text,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.09f))
                            .clickable { presetMenuExpanded = true }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = activePreset?.label ?: "Personalizado",
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = YtmColors.Text,
                        )
                        Spacer(Modifier.width(6.dp))
                        LucideIcon(
                            glyph = if (presetMenuExpanded) Lucide.CHEVRON_UP else Lucide.CHEVRON_DOWN,
                            size = 14.sp,
                            tint = YtmColors.TextDim,
                        )
                    }
                    DropdownMenu(
                        expanded = presetMenuExpanded,
                        onDismissRequest = { presetMenuExpanded = false },
                        modifier = Modifier.background(YtmColors.Menu),
                    ) {
                        EqualizerEngine.PRESETS.forEach { preset ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = preset.label,
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = if (activePreset?.id == preset.id) FontWeight.Bold else FontWeight.Normal,
                                        color = if (activePreset?.id == preset.id) accent else YtmColors.Text,
                                    )
                                },
                                onClick = {
                                    presetMenuExpanded = false
                                    applyEq(newBands = preset.bands)
                                },
                            )
                        }
                    }
                }
            }

            // Fila 3: 10 controles verticales con curva suave y escala +12 / 0 / -12
            val activeColor = if (settings.eqEnabled) accent else YtmColors.TextFaint
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier
                        .width(24.dp)
                        .height(148.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                ) {
                    Text("+12", fontFamily = YtmFonts.Inter, fontSize = 9.sp, color = YtmColors.TextFaint)
                    Text("0", fontFamily = YtmFonts.Inter, fontSize = 9.sp, color = YtmColors.TextFaint)
                    Text("−12", fontFamily = YtmFonts.Inter, fontSize = 9.sp, color = YtmColors.TextFaint)
                }
                Spacer(Modifier.width(4.dp))
                Box(modifier = Modifier.weight(1f)) {
                    // Curva suave detrás de los 10 controles
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp),
                    ) {
                        val padV = 10.dp.toPx()
                        val topY = padV
                        val botY = size.height - padV
                        val midY = (topY + botY) / 2f
                        drawLine(
                            color = Color.White.copy(alpha = 0.14f),
                            start = Offset(0f, midY),
                            end = Offset(size.width, midY),
                            strokeWidth = 1.dp.toPx(),
                        )
                        val colW = size.width / 10f
                        val pts = List(10) { i ->
                            val norm = ((bands[i] + 12f) / 24f).coerceIn(0f, 1f)
                            val y = botY - norm * (botY - topY)
                            Offset(colW * i + colW / 2f, y)
                        }
                        val path = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            for (i in 0 until pts.lastIndex) {
                                val p0 = pts[i]
                                val p1 = pts[i + 1]
                                val cx = (p0.x + p1.x) / 2f
                                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = activeColor.copy(alpha = 0.55f),
                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        for (i in 0 until 10) {
                            VerticalEqBandControl(
                                freqLabel = EqualizerEngine.BAND_LABELS[i],
                                db = bands[i],
                                activeColor = activeColor,
                                modifier = Modifier.weight(1f),
                                onChange = { nextDb ->
                                    val updated = bands.toMutableList()
                                    updated[i] = nextDb
                                    applyEq(newBands = updated)
                                },
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(Color.White.copy(alpha = 0.08f)),
            )

            // Fila 4: Evitar clipping
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Evitar clipping",
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = YtmColors.Text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Baja todo tanto como las bandas suban, para que las canciones fuertes tengan menos probabilidad de chirriar.",
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.sp,
                        color = YtmColors.TextDim,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = settings.eqNoClip,
                    onCheckedChange = { v -> applyEq(noClip = v) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color.White.copy(alpha = 0.22f),
                    ),
                )
            }
        }
    }
}

@Composable
private fun VerticalEqBandControl(
    freqLabel: String,
    db: Float,
    activeColor: Color,
    modifier: Modifier = Modifier,
    onChange: (Float) -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        val norm = 1f - (pos.y / size.height).coerceIn(0f, 1f)
                        val raw = (norm * 24f) - 12f
                        onChange(((raw * 2f).roundToInt() / 2f).coerceIn(-12f, 12f))
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val norm = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                        val raw = (norm * 24f) - 12f
                        onChange(((raw * 2f).roundToInt() / 2f).coerceIn(-12f, 12f))
                    }
                },
        ) {
            val cx = size.width / 2f
            val padV = 10.dp.toPx()
            val topY = padV
            val botY = size.height - padV
            val midY = (topY + botY) / 2f

            drawLine(
                color = Color.White.copy(alpha = 0.16f),
                start = Offset(cx, topY),
                end = Offset(cx, botY),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            val norm = ((db + 12f) / 24f).coerceIn(0f, 1f)
            val thumbY = botY - norm * (botY - topY)
            drawLine(
                color = activeColor,
                start = Offset(cx, midY),
                end = Offset(cx, thumbY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = Color.White,
                radius = 5.dp.toPx(),
                center = Offset(cx, thumbY),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = freqLabel,
            fontFamily = YtmFonts.Inter,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            color = YtmColors.TextDim,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
        )
    }
}
