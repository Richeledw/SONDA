package com.ytmrs.android.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import kotlin.math.cos
import kotlin.math.sin

/**
 * Fondo animado estilo aurora con la paleta de SONDA.
 */
@Composable
fun SondaAurora(
    modifier: Modifier = Modifier,
    primaryColor: Color = YtmColors.DefaultAccent,
    secondaryColor: Color = Color(0xFF4A38D4),
    tertiaryColor: Color = Color(0xFFB3287B),
) {
    // Tope de 30 fps y pausa automática cuando la pantalla/app sale de primer plano
    val lifecycleOwner = LocalLifecycleOwner.current
    var phase by remember { mutableFloatStateOf(0f) }
    var colorProgress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastTickNanos = 0L
            var accumSec = 0f
            while (true) {
                withFrameNanos { now ->
                    if (lastTickNanos == 0L) {
                        lastTickNanos = now
                    } else if (now - lastTickNanos >= 33_333_333L) {
                        val dt = ((now - lastTickNanos) / 1_000_000_000f).coerceAtMost(0.1f)
                        lastTickNanos = now
                        accumSec += dt
                        phase = (accumSec * (2f * Math.PI.toFloat() / 16f)) % (2f * Math.PI.toFloat())
                        colorProgress = (accumSec * (4f / 22f)) % 4f
                    }
                }
            }
        }
    }

    val palette1 = remember(primaryColor) { listOf(primaryColor, Color(0xFFA855F7), Color(0xFF3B82F6), Color(0xFFEC4899), primaryColor) }
    val palette2 = remember(secondaryColor) { listOf(secondaryColor, Color(0xFFEC4899), Color(0xFF06B6D4), Color(0xFF8B5CF6), secondaryColor) }
    val palette3 = remember(tertiaryColor) { listOf(tertiaryColor, Color(0xFF2563EB), Color(0xFFF43F5E), Color(0xFF6366F1), tertiaryColor) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(YtmColors.Bg),
    ) {
        val cp = colorProgress
        val ph = phase
        val idx = cp.toInt().coerceIn(0, 3)
        val frac = (cp - idx).coerceIn(0f, 1f)
        val cPrimary = lerp(palette1[idx], palette1[idx + 1], frac)
        val cSecondary = lerp(palette2[idx], palette2[idx + 1], frac)
        val cTertiary = lerp(palette3[idx], palette3[idx + 1], frac)

        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)

        val c1 = Offset(
            x = w * (0.28f + 0.14f * cos(ph)),
            y = h * (0.22f + 0.10f * sin(ph)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cPrimary.copy(alpha = 0.36f), Color.Transparent),
                center = c1,
                radius = minDim * 0.82f,
            ),
            radius = minDim * 0.82f,
            center = c1,
        )

        val c2 = Offset(
            x = w * (0.76f + 0.12f * sin(ph * 0.8f)),
            y = h * (0.36f + 0.12f * cos(ph * 0.8f)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cSecondary.copy(alpha = 0.32f), Color.Transparent),
                center = c2,
                radius = minDim * 0.78f,
            ),
            radius = minDim * 0.78f,
            center = c2,
        )

        val c3 = Offset(
            x = w * (0.50f + 0.16f * cos(ph * 1.1f + 1.4f)),
            y = h * (0.76f + 0.08f * sin(ph * 1.1f + 1.4f)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cTertiary.copy(alpha = 0.26f), Color.Transparent),
                center = c3,
                radius = minDim * 0.75f,
            ),
            radius = minDim * 0.75f,
            center = c3,
        )
    }
}

private val WifiOffVector: ImageVector by lazy {
    ImageVector.Builder(
        name = "SondaWifiOff",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(2f, 2f)
            lineTo(22f, 22f)
            moveTo(8.5f, 16.429f)
            arcTo(5f, 5f, 0f, false, true, 15.5f, 16.429f)
            moveTo(5f, 12.859f)
            arcTo(10f, 10f, 0f, false, true, 10.17f, 10.14f)
            moveTo(19f, 12.859f)
            arcTo(10f, 10f, 0f, false, false, 16.95f, 11.27f)
            moveTo(2f, 8.82f)
            arcTo(15f, 15f, 0f, false, true, 6.17f, 6.22f)
            moveTo(22f, 8.82f)
            arcTo(15f, 15f, 0f, false, false, 11.29f, 5.02f)
            moveTo(12f, 20f)
            lineTo(12.01f, 20f)
        }
    }.build()
}

@Composable
fun OfflineScreen(
    onRetry: () -> Unit,
    onGoDownloads: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        SondaAurora()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    imageVector = WifiOffVector,
                    contentDescription = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.offline_badge),
                    colorFilter = ColorFilter.tint(YtmColors.Text),
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.offline_title),
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = YtmColors.Text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.offline_aurora_desc),
                fontFamily = YtmFonts.Inter,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = YtmColors.TextDim,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )
            Spacer(Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 260.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(YtmColors.Text)
                    .clickable(onClick = onRetry),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_retry),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = YtmColors.OnText,
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 260.dp)
                    .height(46.dp)
                    .clip(RoundedCornerShape(23.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(23.dp))
                    .clickable(onClick = onGoDownloads),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.offline_go_downloads),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = YtmColors.Text,
                )
            }
        }
    }
}
