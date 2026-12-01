package com.ytmrs.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ytmrs.android.playback.EqualizerEngine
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

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Bloque 1: Interruptor general + Evitar clipping
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(YtmRadii.Panel))
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(YtmRadii.Panel))
                .padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        Text(
                            text = "10 bandas (31 Hz – 16 kHz). Apagado por defecto.",
                            fontFamily = YtmFonts.Inter,
                            fontSize = 12.sp,
                            color = YtmColors.TextDim,
                        )
                    }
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
                        Text(
                            text = "Baja la ganancia general según suban las bandas para evitar distorsión.",
                            fontFamily = YtmFonts.Inter,
                            fontSize = 12.sp,
                            color = YtmColors.TextDim,
                        )
                    }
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

        // Bloque 2: Preajustes + 10 bandas verticales + Restablecer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(YtmRadii.Panel))
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(YtmRadii.Panel))
                .padding(horizontal = 12.dp, vertical = 14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = activePreset?.label ?: "Personalizado",
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = YtmColors.Text,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable {
                                applyEq(newBands = List(10) { 0f })
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "Restablecer",
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = YtmColors.Text,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EqualizerEngine.PRESETS.forEach { preset ->
                        val selected = activePreset?.id == preset.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) accent.copy(alpha = 0.28f)
                                    else Color.White.copy(alpha = 0.08f),
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) accent else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable {
                                    applyEq(newBands = preset.bands)
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = preset.label,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = YtmColors.Text,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                // 10 controles verticales (caben en 320 dp usando weight(1f) por columna)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    for (i in 0 until 10) {
                        val db = bands[i]
                        VerticalEqBandControl(
                            freqLabel = EqualizerEngine.BAND_LABELS[i],
                            db = db,
                            enabled = settings.eqEnabled,
                            accent = accent,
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
    }
}

@Composable
private fun VerticalEqBandControl(
    freqLabel: String,
    db: Float,
    enabled: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onChange: (Float) -> Unit,
) {
    val activeColor = if (enabled) accent else YtmColors.TextFaint
    val rounded = (db * 2f).roundToInt() / 2f
    val dbText = when {
        rounded > 0f -> "+${if (rounded % 1f == 0f) rounded.toInt().toString() else rounded.toString()}"
        rounded < 0f -> if (rounded % 1f == 0f) rounded.toInt().toString() else rounded.toString()
        else -> "0"
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = dbText,
            fontFamily = YtmFonts.Inter,
            fontSize = 9.5.sp,
            color = if (enabled) YtmColors.Text else YtmColors.TextDim,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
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

            // Pista base
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(cx, topY),
                end = Offset(cx, botY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Marca central 0 dB
            drawLine(
                color = Color.White.copy(alpha = 0.30f),
                start = Offset(cx - 5.dp.toPx(), midY),
                end = Offset(cx + 5.dp.toPx(), midY),
                strokeWidth = 1.dp.toPx(),
            )
            val norm = ((db + 12f) / 24f).coerceIn(0f, 1f)
            val thumbY = botY - norm * (botY - topY)
            // Barra activa desde 0 dB
            drawLine(
                color = activeColor,
                start = Offset(cx, midY),
                end = Offset(cx, thumbY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = Color.White,
                radius = 5.5.dp.toPx(),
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
