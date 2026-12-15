package com.ytmrs.android.ui

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.ytmrs.android.theme.YtmColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class BlurredBackdropEntry(
    val bitmap: ImageBitmap,
    val meanLuminance: Float,
)

private object BlurredBackdropCache {
    val lru = LruCache<String, BlurredBackdropEntry>(16)
}

/**
 * Fondo animado del reproductor: pre-reduce y desenfoca la carátula UNA sola vez,
 * la cachea en memoria y anima únicamente transformaciones GPU en `graphicsLayer`,
 * pausándose por completo cuando la app sale de pantalla o se apaga la pantalla.
 */
@Composable
fun AnimatedArtworkBackdrop(
    artworkUrl: String?,
    accent: Color,
    animatedBg: Boolean,
    bgSpeed: Float,
    bgBrightness: Float,
    flatBg: Boolean,
    modifier: Modifier = Modifier,
) {
    if (flatBg) {
        Box(modifier = modifier.fillMaxSize().background(YtmColors.Bg))
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    var entry by remember(artworkUrl) {
        mutableStateOf(artworkUrl?.let { BlurredBackdropCache.lru.get(it) })
    }

    LaunchedEffect(artworkUrl) {
        val url = artworkUrl?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        BlurredBackdropCache.lru.get(url)?.let {
            entry = it
            return@LaunchedEffect
        }
        val computed = withContext(Dispatchers.IO) {
            val req = ImageRequest.Builder(context)
                .data(url)
                .size(96, 96)
                .allowHardware(false)
                .build()
            val res = runCatching { context.imageLoader.execute(req) }.getOrNull() as? SuccessResult
            val rawBmp = (res?.drawable as? BitmapDrawable)?.bitmap ?: return@withContext null
            withContext(Dispatchers.Default) {
                buildBlurredEntry(rawBmp)
            }
        }
        if (computed != null) {
            BlurredBackdropCache.lru.put(url, computed)
            entry = computed
        }
    }

    val reduceMotion = remember(context) { context.isAnimatorScaleZero() }
    val shouldAnimate = animatedBg && isResumed && !reduceMotion
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldAnimate, bgSpeed) {
        if (!shouldAnimate) return@LaunchedEffect
        val speedRadPerSec = (2.0 * PI / 18.0) * bgSpeed.coerceIn(0.25f, 3.0f)
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000.0).coerceAtMost(0.1)
                    phase = ((phase + dt * speedRadPerSec) % (2.0 * PI)).toFloat()
                }
                lastNanos = now
            }
        }
    }

    val brightnessAlpha = (0.62f * bgBrightness.coerceIn(0.2f, 1.2f)).coerceIn(0.15f, 0.85f)
    val meanLum = entry?.meanLuminance ?: 0.25f
    // Scrim adaptativo para garantizar contraste >= 4.5:1 con texto blanco sobre carátulas claras
    val topScrimAlpha = (0.36f + meanLum * 0.44f).coerceIn(0.36f, 0.78f)
    val bottomScrimAlpha = (0.68f + meanLum * 0.24f).coerceIn(0.68f, 0.92f)

    Box(modifier = modifier.fillMaxSize().background(YtmColors.Bg)) {
        // Respaldo de paleta mientras carga la carátula
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.38f * bgBrightness.coerceIn(0.2f, 1.2f)),
                            YtmColors.Bg.copy(alpha = 0.92f),
                            YtmColors.Bg,
                        ),
                    ),
                ),
        )

        Crossfade(
            targetState = entry,
            animationSpec = tween(durationMillis = 700),
        ) { current ->
            if (current != null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Capa principal con deriva lenta en GPU
                    Image(
                        bitmap = current.bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = brightnessAlpha
                                scaleX = 1.45f + 0.08f * sin(phase)
                                scaleY = 1.45f + 0.08f * cos(phase)
                                translationX = size.width * 0.08f * cos(phase)
                                translationY = size.height * 0.06f * sin(phase)
                                rotationZ = 6f * sin(phase * 0.5f)
                            },
                    )
                    // Segunda capa contra-rotada para efecto orgánico tipo Kawarp
                    Image(
                        bitmap = current.bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = brightnessAlpha * 0.45f
                                scaleX = 1.6f + 0.06f * cos(phase)
                                scaleY = 1.6f + 0.06f * sin(phase)
                                translationX = -size.width * 0.07f * sin(phase)
                                translationY = -size.height * 0.05f * cos(phase)
                                rotationZ = -8f * cos(phase * 0.5f)
                            },
                    )
                }
            }
        }

        // Scrim adaptativo para contraste >= 4.5:1
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = topScrimAlpha),
                            Color.Black.copy(alpha = (topScrimAlpha + bottomScrimAlpha) * 0.5f),
                            YtmColors.Bg.copy(alpha = bottomScrimAlpha),
                        ),
                    ),
                ),
        )
    }
}

private fun buildBlurredEntry(src: Bitmap): BlurredBackdropEntry {
    val w = 80
    val h = 80
    val scaled = Bitmap.createScaledBitmap(src, w, h, true)
    val pixels = IntArray(w * h)
    val tmp = IntArray(w * h)
    scaled.getPixels(pixels, 0, w, 0, 0, w, h)
    if (scaled !== src) scaled.recycle()

    // Dos pasadas de box blur (equivale a desenfoque gaussiano suave)
    boxBlurHorizontal(pixels, tmp, w, h, radius = 9)
    boxBlurVertical(tmp, pixels, w, h, radius = 9)
    boxBlurHorizontal(pixels, tmp, w, h, radius = 7)
    boxBlurVertical(tmp, pixels, w, h, radius = 7)

    var lumSum = 0.0
    for (p in pixels) {
        val r = ((p ushr 16) and 0xFF) / 255.0
        val g = ((p ushr 8) and 0xFF) / 255.0
        val b = (p and 0xFF) / 255.0
        lumSum += 0.2126 * r + 0.7152 * g + 0.0722 * b
    }
    val meanLum = (lumSum / pixels.size).toFloat().coerceIn(0f, 1f)
    val outBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    outBmp.setPixels(pixels, 0, w, 0, 0, w, h)
    return BlurredBackdropEntry(bitmap = outBmp.asImageBitmap(), meanLuminance = meanLum)
}

private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
    val div = radius * 2 + 1
    for (y in 0 until h) {
        val rowOffset = y * w
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (i in -radius..radius) {
            val c = src[rowOffset + i.coerceIn(0, w - 1)]
            rSum += (c ushr 16) and 0xFF
            gSum += (c ushr 8) and 0xFF
            bSum += c and 0xFF
        }
        for (x in 0 until w) {
            dst[rowOffset + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
            val addIdx = rowOffset + (x + radius + 1).coerceAtMost(w - 1)
            val subIdx = rowOffset + (x - radius).coerceAtLeast(0)
            val addC = src[addIdx]
            val subC = src[subIdx]
            rSum += ((addC ushr 16) and 0xFF) - ((subC ushr 16) and 0xFF)
            gSum += ((addC ushr 8) and 0xFF) - ((subC ushr 8) and 0xFF)
            bSum += (addC and 0xFF) - (subC and 0xFF)
        }
    }
}

private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
    val div = radius * 2 + 1
    for (x in 0 until w) {
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (i in -radius..radius) {
            val c = src[i.coerceIn(0, h - 1) * w + x]
            rSum += (c ushr 16) and 0xFF
            gSum += (c ushr 8) and 0xFF
            bSum += c and 0xFF
        }
        for (y in 0 until h) {
            dst[y * w + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
            val addIdx = (y + radius + 1).coerceAtMost(h - 1) * w + x
            val subIdx = (y - radius).coerceAtLeast(0) * w + x
            val addC = src[addIdx]
            val subC = src[subIdx]
            rSum += ((addC ushr 16) and 0xFF) - ((subC ushr 16) and 0xFF)
            gSum += ((addC ushr 8) and 0xFF) - ((subC ushr 8) and 0xFF)
            bSum += (addC and 0xFF) - (subC and 0xFF)
        }
    }
}
