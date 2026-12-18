package com.ytmrs.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.res.stringResource
import com.ytmrs.android.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ytmrs.android.playback.CrossfeedEngine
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

    fun applyCrossfeed(
        enabled: Boolean = settings.crossfeedEnabled,
        amount: Float = settings.crossfeedAmount,
    ) {
        val clamped = amount.coerceIn(0f, 1f)
        CrossfeedEngine.update(enabled, clamped)
        onUpdateSettings {
            it.copy(crossfeedEnabled = enabled, crossfeedAmount = clamped)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { applyEq(enabled = !settings.eqEnabled) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.eq_title),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = YtmColors.Text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.eq_desc),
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
                    text = stringResource(R.string.eq_preset),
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
                            text = activePreset?.label ?: stringResource(R.string.eq_preset_custom),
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
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { applyEq(noClip = !settings.eqNoClip) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.eq_no_clip),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = YtmColors.Text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.eq_no_clip_desc),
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

    CrossfeedSettingsCard(
        enabled = settings.crossfeedEnabled,
        amount = settings.crossfeedAmount,
        accent = accent,
        onToggle = { v -> applyCrossfeed(enabled = v) },
        onAmountChange = { next ->
            applyCrossfeed(
                enabled = if (next > 0.01f && !settings.crossfeedEnabled) true else settings.crossfeedEnabled,
                amount = next,
            )
        },
    )
    }
}

@Composable
private fun CrossfeedSettingsCard(
    enabled: Boolean,
    amount: Float,
    accent: Color,
    onToggle: (Boolean) -> Unit,
    onAmountChange: (Float) -> Unit,
) {
    val clamped = amount.coerceIn(0f, 1f)
    val pctText = "${(clamped * 100f).roundToInt()}%"
    val presets = listOf(
        0.30f to stringResource(R.string.crossfeed_preset_subtle),
        0.50f to stringResource(R.string.crossfeed_preset_natural),
        0.75f to stringResource(R.string.crossfeed_preset_deep),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(YtmRadii.Panel))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(YtmRadii.Panel))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onToggle(!enabled) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LucideIcon(
                            glyph = Lucide.HEADPHONES,
                            size = 15.sp,
                            tint = if (enabled) accent else YtmColors.TextDim,
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = stringResource(R.string.crossfeed_title),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                            color = YtmColors.Text,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.crossfeed_desc),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.sp,
                        color = YtmColors.TextDim,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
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

            // Presets rápidos (Suave 30% | Natural 50% | Profundo 75%)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { (presetVal, label) ->
                    val selected = enabled && kotlin.math.abs(clamped - presetVal) < 0.04f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.07f),
                            )
                            .border(
                                width = 0.75.dp,
                                color = if (selected) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { onAmountChange(presetVal) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontFamily = YtmFonts.Inter,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 12.5.sp,
                            color = if (selected) accent else YtmColors.Text,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Control deslizante continuo 0% – 100%
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.crossfeed_intensity),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = YtmColors.TextDim,
                    )
                    Text(
                        text = if (enabled) pctText else stringResource(R.string.settings_crossfade_off),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = if (enabled) accent else YtmColors.TextFaint,
                    )
                }
                Spacer(Modifier.height(4.dp))
                val barColor = if (enabled) accent else YtmColors.TextFaint
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val f = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                val stepped = (f * 20f).roundToInt() / 20f
                                onAmountChange(stepped)
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val f = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                onAmountChange(f)
                            }
                        },
                ) {
                    val trackH = 5.dp.toPx()
                    val padX = 7.dp.toPx()
                    val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val cy = size.height * 0.5f
                    val r = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.16f),
                        topLeft = Offset(padX, cy - trackH * 0.5f),
                        size = Size(usableW, trackH),
                        cornerRadius = r,
                    )
                    val fillW = usableW * clamped
                    if (fillW > 0f) {
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(padX, cy - trackH * 0.5f),
                            size = Size(fillW, trackH),
                            cornerRadius = r,
                        )
                    }
                    drawCircle(
                        color = if (enabled) Color.White else YtmColors.TextDim,
                        radius = 6.5.dp.toPx(),
                        center = Offset(padX + fillW, cy),
                    )
                }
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
