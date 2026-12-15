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
import kotlin.math.roundToInt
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

    val rawBrightness = bgBrightness.coerceIn(0.25f, 1.35f)
    val meanLum = entry?.meanLuminance ?: 0.18f
    val readableDim = kawarpReadableDim(meanLum * rawBrightness)
    val brightnessAlpha = (0.94f * rawBrightness * readableDim).coerceIn(0.24f, 1.0f)

    // Scrim ligero tipo Kawarp: deja brillar los colores en movimiento y sube solo en carátulas muy claras
    val topScrimAlpha = (0.08f + meanLum * 0.36f).coerceIn(0.08f, 0.52f)
    val midScrimAlpha = (0.14f + meanLum * 0.38f).coerceIn(0.14f, 0.58f)
    val bottomScrimAlpha = (0.34f + meanLum * 0.36f).coerceIn(0.34f, 0.72f)

    Box(modifier = modifier.fillMaxSize().background(YtmColors.Bg)) {
        // Respaldo de paleta mientras carga la carátula
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = (0.48f * rawBrightness).coerceIn(0.15f, 0.75f)),
                            YtmColors.Bg.copy(alpha = 0.88f),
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
                    // Capa principal con deriva orgánica tipo Kawarp en GPU
                    Image(
                        bitmap = current.bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = brightnessAlpha
                                scaleX = 1.32f + 0.14f * sin(phase)
                                scaleY = 1.32f + 0.14f * cos(phase)
                                translationX = size.width * 0.14f * cos(phase)
                                translationY = size.height * 0.11f * sin(phase)
                                rotationZ = 10f * sin(phase * 0.5f)
                            },
                    )
                    // Segunda capa contra-rotada para efecto fluido continuo
                    Image(
                        bitmap = current.bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = brightnessAlpha * 0.55f
                                scaleX = 1.48f + 0.12f * cos(phase)
                                scaleY = 1.48f + 0.12f * sin(phase)
                                translationX = -size.width * 0.12f * sin(phase)
                                translationY = -size.height * 0.10f * cos(phase)
                                rotationZ = -12f * cos(phase * 0.5f)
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
                            Color.Black.copy(alpha = midScrimAlpha),
                            YtmColors.Bg.copy(alpha = bottomScrimAlpha),
                        ),
                    ),
                ),
        )
    }
}

private const val KAWARP_SIZE = 64
private const val KAWARP_TINT = 0.45f
private const val KAWARP_TINT_LUMA = 110f
private const val KAWARP_VIVID_SCORE = 0.05f
private const val KAWARP_VIVID_SHARE = 0.015f
private const val KAWARP_HUE_BINS = 12
private const val KAWARP_ACCENT_LUMA = 90f
private const val KAWARP_GREYSCALE = 0.05f
private const val KAWARP_READABLE_KNEE = 0.20f
private const val KAWARP_READABLE_CAP = 0.30f

private fun kawarpReadableDim(shown: Float): Float {
    if (!shown.isFinite() || shown <= KAWARP_READABLE_KNEE) return 1f
    val room = KAWARP_READABLE_CAP - KAWARP_READABLE_KNEE
    val eased = KAWARP_READABLE_KNEE + room * (1f - kotlin.math.exp(-(shown - KAWARP_READABLE_KNEE) / room))
    return eased / shown
}

private fun smoothstep(a: Float, b: Float, x: Float): Float {
    val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private data class KawarpLook(
    val accentR: Float,
    val accentG: Float,
    val accentB: Float,
    val colour: Float,
)

private fun analyseKawarpLook(pixels: IntArray): KawarpLook {
    var sumR = 0f
    var sumG = 0f
    var sumB = 0f
    var n = 0f
    var chroma = 0f
    var bucketN = 0f
    val bins = Array(KAWARP_HUE_BINS) { FloatArray(5) }

    for (c in pixels) {
        val r = ((c ushr 16) and 0xFF) / 255f
        val g = ((c ushr 8) and 0xFF) / 255f
        val b = (c and 0xFF) / 255f
        sumR += r
        sumG += g
        sumB += b
        n += 1f

        val maxC = maxOf(r, g, b)
        val minC = minOf(r, g, b)
        chroma += (maxC - minC)
        if (maxC <= 0.45f) continue

        val sat = (maxC - minC) / maxC
        val score = sat * sat * (1f - kotlin.math.abs(maxC - 0.75f)) * smoothstep(0.45f, 0.6f, maxC)
        if (score > KAWARP_VIVID_SCORE) {
            val d = maxC - minC
            val h = when (maxC) {
                r -> ((g - b) / d).mod(6f)
                g -> (b - r) / d + 2f
                else -> (r - g) / d + 4f
            }
            val idx = ((h / 6f * KAWARP_HUE_BINS).toInt()).coerceIn(0, KAWARP_HUE_BINS - 1)
            val bin = bins[idx]
            bin[0] += r * score
            bin[1] += g * score
            bin[2] += b * score
            bin[3] += score
            bin[4] += 1f
            bucketN += 1f
        }
    }

    val count = n.coerceAtLeast(1f)
    val meanR = sumR / count
    val meanG = sumG / count
    val meanB = sumB / count
    val raw = (chroma / count + (bucketN / count) * 0.35f).coerceIn(0f, 1f)
    val colour = smoothstep(KAWARP_GREYSCALE, 0.26f, raw)
    val luma = 0.299f * meanR + 0.587f * meanG + 0.114f * meanB
    val neutral = if (luma > 0.6f) 140f else 210f

    fun group(i: Int): FloatArray {
        val g = FloatArray(5)
        for (d in intArrayOf(KAWARP_HUE_BINS - 1, 0, 1)) {
            val bin = bins[(i + d) % KAWARP_HUE_BINS]
            for (k in 0..4) g[k] += bin[k]
        }
        return g
    }

    fun lift(r: Float, g: Float, b: Float, gainCap: Float): Triple<Float, Float, Float> {
        val m = maxOf(r, g, b, 1f)
        val k = (220f / m).coerceIn(1f, gainCap)
        return Triple((r * k).coerceAtMost(255f), (g * k).coerceAtMost(255f), (b * k).coerceAtMost(255f))
    }

    var bestGroup: FloatArray? = null
    for (i in 0 until KAWARP_HUE_BINS) {
        val grp = group(i)
        if (bins[i][3] * 4f >= grp[3] && grp[4] / count >= KAWARP_VIVID_SHARE) {
            if (bestGroup == null || grp[3] > bestGroup[3]) bestGroup = grp
        }
    }

    val (ar, ag, ab) = if (bestGroup != null) {
        val w = bestGroup[3].coerceAtLeast(1e-5f)
        lift(bestGroup[0] / w * 255f, bestGroup[1] / w * 255f, bestGroup[2] / w * 255f, 3.5f)
    } else if (colour <= 0f) {
        Triple(neutral, neutral, neutral)
    } else {
        val lifted = lift(meanR * 255f, meanG * 255f, meanB * 255f, 3.0f)
        val keep = (colour * 2f).coerceAtMost(1f)
        if (keep < 1f) {
            Triple(
                neutral + (lifted.first - neutral) * keep,
                neutral + (lifted.second - neutral) * keep,
                neutral + (lifted.third - neutral) * keep,
            )
        } else {
            lifted
        }
    }

    return KawarpLook(ar, ag, ab, colour)
}

/**
 * Extrae el acento vívido de la carátula con el algoritmo Kawarp de PC (analyse + lift + readable).
 */
fun extractKawarpAccent(src: Bitmap): Color? {
    if (src.width <= 0 || src.height <= 0) return null
    val scaled = Bitmap.createScaledBitmap(src, KAWARP_SIZE, KAWARP_SIZE, true)
    val pixels = IntArray(KAWARP_SIZE * KAWARP_SIZE)
    scaled.getPixels(pixels, 0, KAWARP_SIZE, 0, 0, KAWARP_SIZE, KAWARP_SIZE)
    if (scaled !== src) scaled.recycle()

    val look = analyseKawarpLook(pixels)
    val l = 0.299f * look.accentR + 0.587f * look.accentG + 0.114f * look.accentB
    val t = ((KAWARP_ACCENT_LUMA - l) / (255f - l).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val r = (look.accentR + (255f - look.accentR) * t).roundToInt().coerceIn(0, 255)
    val g = (look.accentG + (255f - look.accentG) * t).roundToInt().coerceIn(0, 255)
    val b = (look.accentB + (255f - look.accentB) * t).roundToInt().coerceIn(0, 255)
    return Color(r, g, b)
}

private fun buildBlurredEntry(src: Bitmap): BlurredBackdropEntry {
    val w = KAWARP_SIZE
    val h = KAWARP_SIZE
    val scaled = Bitmap.createScaledBitmap(src, w, h, true)
    val pixels = IntArray(w * h)
    val tmp = IntArray(w * h)
    scaled.getPixels(pixels, 0, w, 0, 0, w, h)
    if (scaled !== src) scaled.recycle()

    // 1. Kawarp tint pass: atrae zonas oscuras hacia el acento (45%) para que carátulas oscuras tengan color
    val look = analyseKawarpLook(pixels)
    var tintR = look.accentR
    var tintG = look.accentG
    var tintB = look.accentB
    val tintLuma = 0.299f * tintR + 0.587f * tintG + 0.114f * tintB
    if (tintLuma > KAWARP_TINT_LUMA) {
        val k = KAWARP_TINT_LUMA / tintLuma
        tintR *= k
        tintG *= k
        tintB *= k
    }
    for (i in pixels.indices) {
        val c = pixels[i]
        val r = ((c ushr 16) and 0xFF).toFloat()
        val g = ((c ushr 8) and 0xFF).toFloat()
        val b = (c and 0xFF).toFloat()
        val luma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        val dark = 1f - smoothstep(0f, 0.5f, luma)
        val pull = dark * KAWARP_TINT * look.colour
        val nr = (r + (tintR - r) * pull).roundToInt().coerceIn(0, 255)
        val ng = (g + (tintG - g) * pull).roundToInt().coerceIn(0, 255)
        val nb = (b + (tintB - b) * pull).roundToInt().coerceIn(0, 255)
        pixels[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
    }

    // 2. Tres pasadas de box blur (radius = 6) como en PC art.rs
    repeat(3) {
        boxBlurHorizontal(pixels, tmp, w, h, radius = 6)
        boxBlurVertical(tmp, pixels, w, h, radius = 6)
    }

    // 3. Saturación (1.45x) + contraste (1.12x) + viñeta suave como en PC shader.rs
    val sat = 1.45f
    val contrast = 1.12f
    for (y in 0 until h) {
        val cy = (y + 0.5f) / h - 0.5f
        for (x in 0 until w) {
            val cx = (x + 0.5f) / w - 0.5f
            val vig = 1f - (cx * cx + cy * cy) * 0.25f
            val idx = y * w + x
            val c = pixels[idx]
            var r = ((c ushr 16) and 0xFF) / 255f * vig
            var g = ((c ushr 8) and 0xFF) / 255f * vig
            var b = (c and 0xFF) / 255f * vig
            val gray = 0.299f * r + 0.587f * g + 0.114f * b
            r = ((gray + (r - gray) * sat) - 0.5f) * contrast + 0.5f
            g = ((gray + (g - gray) * sat) - 0.5f) * contrast + 0.5f
            b = ((gray + (b - gray) * sat) - 0.5f) * contrast + 0.5f
            val ir = (r * 255f).roundToInt().coerceIn(0, 255)
            val ig = (g * 255f).roundToInt().coerceIn(0, 255)
            val ib = (b * 255f).roundToInt().coerceIn(0, 255)
            pixels[idx] = (0xFF shl 24) or (ir shl 16) or (ig shl 8) or ib
        }
    }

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
