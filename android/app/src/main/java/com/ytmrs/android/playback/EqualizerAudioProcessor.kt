package com.ytmrs.android.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asinh
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt

data class EqPreset(
    val id: String,
    val label: String,
    val bands: List<Float>,
)

/**
 * Ecualizador gráfico de 10 bandas (31 Hz – 16 kHz, ±12 dB) idéntico al algoritmo de escritorio
 * (filtros biquad peaking RBJ + ajuste Välimäki & Liski 2017 + anticlipping).
 *
 * Apagado por defecto: cuando `enabled == false`, `isActive()` devuelve `false` (bypass total).
 */
object EqualizerEngine {
    val BAND_FREQS_HZ = floatArrayOf(
        31.25f, 62.5f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f,
    )
    val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    const val MAX_DB = 12f
    private const val Q = 1.0

    val PRESETS = listOf(
        EqPreset("flat", "Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
        EqPreset("bass", "Bass boost", listOf(6f, 5f, 4f, 2f, 0.5f, 0f, 0f, 0f, 0f, 0f)),
        EqPreset("treble", "Treble boost", listOf(0f, 0f, 0f, 0f, 0f, 0.5f, 2f, 4f, 5f, 6f)),
        EqPreset("vocal", "Vocal", listOf(-2f, -2f, -1f, 0f, 2f, 3f, 3f, 2f, 0f, -1f)),
        EqPreset("rock", "Rock", listOf(4f, 3f, 2f, 0f, -1f, -1f, 1f, 2f, 3f, 4f)),
        EqPreset("pop", "Pop", listOf(-1f, 1f, 2f, 3f, 2f, 0f, -1f, -1f, 1f, 1f)),
        EqPreset("electronic", "Electronic", listOf(5f, 4f, 1f, 0f, -2f, 0f, 1f, 2f, 4f, 5f)),
        EqPreset("acoustic", "Acoustic", listOf(3f, 3f, 2f, 1f, 1f, 1f, 2f, 3f, 2f, 2f)),
        EqPreset("classical", "Classical", listOf(3f, 2f, 1f, 0f, 0f, 0f, -1f, 1f, 2f, 3f)),
        EqPreset("latenight", "Late night", listOf(5f, 4f, 2f, 0f, 0f, 0f, 0f, 1f, 3f, 4f)),
    )

    val processor = EqualizerAudioProcessor()

    @Volatile
    var enabled: Boolean = false
        private set

    @Volatile
    var noClip: Boolean = true
        private set

    @Volatile
    var bands: FloatArray = FloatArray(10)
        private set

    @Volatile
    internal var paramsVersion: Int = 0
        private set

    fun update(enabled: Boolean, noClip: Boolean, bands: List<Float>) {
        this.enabled = enabled
        this.noClip = noClip
        val arr = FloatArray(10) { i -> bands.getOrElse(i) { 0f }.coerceIn(-MAX_DB, MAX_DB) }
        this.bands = arr
        paramsVersion++
        processor.notifyParamsChanged()
    }

    fun matchingPreset(bands: List<Float>): EqPreset? =
        PRESETS.firstOrNull { p ->
            p.bands.indices.all { i -> abs((bands.getOrElse(i) { 0f }) - p.bands[i]) < 0.05f }
        }

    internal data class Coefs(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double,
    ) {
        fun power(phi: Double): Double {
            val num = (b0 + b1 + b2).let { it * it } - phi * (b0 * b1 + b1 * b2 + 4.0 * b0 * b2) + phi * phi * b0 * b2
            val den = (1.0 + a1 + a2).let { it * it } - phi * (a1 + a1 * a2 + 4.0 * a2) + phi * phi * a2
            return num / den
        }
    }

    private val IDENTITY = Coefs(1.0, 0.0, 0.0, 0.0, 0.0)

    internal fun bandsAt(rate: Double): Int =
        BAND_FREQS_HZ.count { it.toDouble() < rate * 0.45 }

    internal fun design(i: Int, db: Double, rate: Double): Coefs {
        if (i >= bandsAt(rate) || abs(db) < 1e-6) {
            return IDENTITY
        }
        val a = 10.0.pow(db / 40.0)
        val w0 = 2.0 * PI * BAND_FREQS_HZ[i].toDouble() / rate
        val s = sin(w0)
        val c = cos(w0)
        val alpha = s * sinh(asinh(1.0 / (2.0 * Q)) * w0 / s)
        val a0 = 1.0 + alpha / a
        return Coefs(
            b0 = (1.0 + alpha * a) / a0,
            b1 = -2.0 * c / a0,
            b2 = (1.0 - alpha * a) / a0,
            a1 = -2.0 * c / a0,
            a2 = (1.0 - alpha / a) / a0,
        )
    }

    private fun phi(f: Double, rate: Double): Double {
        val s = sin(PI * f / rate)
        return 4.0 * s * s
    }

    internal fun curveDb(coefs: Array<Coefs>, f: Double, rate: Double): Double {
        val p = phi(f, rate)
        var prod = 1.0
        for (c in coefs) {
            prod *= c.power(p)
        }
        return 10.0 * log10(max(prod, 1e-18))
    }

    internal fun fit(sliders: FloatArray, rate: Double): FloatArray {
        val prototypeDb = 17.0
        val sliderWeight = 30.0
        val cap = 3.0 * MAX_DB
        val n = bandsAt(rate)
        if (n == 0 || sliders.all { abs(it) < 1e-4f }) {
            return FloatArray(10)
        }
        val at = DoubleArray(10) { prototypeDb }
        val out = FloatArray(10)
        repeat(3) {
            val a = Array(10) { DoubleArray(10) }
            val b = DoubleArray(10)
            val coefs = Array(10) { m -> design(m, at[m], rate) }
            for (k in 0 until (2 * n - 1)) {
                val i = k / 2
                val j = (k + 1) / 2
                val f = sqrt(BAND_FREQS_HZ[i].toDouble() * BAND_FREQS_HZ[j].toDouble())
                val t = (sliders[i] + sliders[j]) / 2.0
                val w = if (k % 2 == 0) sliderWeight else 1.0
                val p = phi(f, rate)
                val row = DoubleArray(10) { m ->
                    if (m < n) 10.0 * log10(max(coefs[m].power(p), 1e-18)) / at[m] else 0.0
                }
                for (r in 0 until n) {
                    b[r] += w * row[r] * t
                    for (c in 0 until n) {
                        a[r][c] += w * row[r] * row[c]
                    }
                }
            }
            val x = solve(a, b, n)
            for (m in 0 until n) {
                out[m] = x[m].toFloat().coerceIn(-cap.toFloat(), cap.toFloat())
                at[m] = abs(x[m]).coerceIn(1.0, cap.toDouble())
            }
        }
        return out
    }

    private fun solve(a: Array<DoubleArray>, b: DoubleArray, n: Int): DoubleArray {
        for (c in 0 until n) {
            var p = c
            for (i in c + 1 until n) {
                if (abs(a[i][c]) > abs(a[p][c])) p = i
            }
            if (p != c) {
                val tmpRow = a[c]; a[c] = a[p]; a[p] = tmpRow
                val tmpB = b[c]; b[c] = b[p]; b[p] = tmpB
            }
            val piv = a[c][c]
            if (abs(piv) < 1e-12) continue
            for (r in c + 1 until n) {
                val k = a[r][c] / piv
                for (col in c until n) {
                    a[r][col] -= k * a[c][col]
                }
                b[r] -= k * b[c]
            }
        }
        val x = DoubleArray(10)
        for (c in n - 1 downTo 0) {
            var sum = 0.0
            for (j in c + 1 until n) sum += a[c][j] * x[j]
            x[c] = if (abs(a[c][c]) > 1e-12) (b[c] - sum) / a[c][c] else 0.0
        }
        return x
    }

    internal fun headroomDb(fittedGains: FloatArray, rate: Double): Float {
        val coefs = Array(10) { i -> design(i, fittedGains[i].toDouble(), rate) }
        var peak = 0.0
        val steps = 120
        val ratio = rate / 20.0
        for (k in 0..steps) {
            val f = 10.0 * ratio.pow(k.toDouble() / steps)
            val db = curveDb(coefs, f, rate)
            if (db > peak) peak = db
        }
        return if (peak > 0.0) -(peak + 0.1).toFloat() else 0f
    }

    fun responseAtBandCenters(sliders: FloatArray, rate: Double = 48_000.0): FloatArray {
        val fitted = fit(sliders, rate)
        val coefs = Array(10) { i -> design(i, fitted[i].toDouble(), rate) }
        return FloatArray(10) { i -> curveDb(coefs, BAND_FREQS_HZ[i].toDouble(), rate).toFloat() }
    }
}

class EqualizerAudioProcessor : BaseAudioProcessor() {
    private var lastVersion = -1
    private var activeNow = false
    private var coefs = Array(10) { EqualizerEngine.Coefs(1.0, 0.0, 0.0, 0.0, 0.0) }
    private var targetGain = 1.0f
    private var currentGain = 1.0f

    // Estado de los 10 biquads por canal (hasta 8 canales): z1, z2 (forma directa II transpuesta)
    private var z1 = Array(10) { DoubleArray(8) }
    private var z2 = Array(10) { DoubleArray(8) }

    fun notifyParamsChanged() {
        // El hilo de audio revisará `paramsVersion` en el siguiente buffer.
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioFormat.NOT_SET
        }
        if (inputAudioFormat.channelCount <= 0 || inputAudioFormat.channelCount > 8) {
            return AudioFormat.NOT_SET
        }
        lastVersion = -1
        return inputAudioFormat
    }

    override fun isActive(): Boolean {
        return super.isActive() && EqualizerEngine.enabled
    }

    override fun onFlush() {
        for (b in 0 until 10) {
            z1[b].fill(0.0)
            z2[b].fill(0.0)
        }
    }

    override fun onReset() {
        onFlush()
        lastVersion = -1
    }

    private fun refreshFiltersIfNeeded(rate: Double) {
        val v = EqualizerEngine.paramsVersion
        if (v == lastVersion) return
        lastVersion = v
        val sliders = EqualizerEngine.bands
        activeNow = EqualizerEngine.enabled && sliders.any { abs(it) > 1e-4f }
        if (!activeNow) {
            coefs = Array(10) { EqualizerEngine.Coefs(1.0, 0.0, 0.0, 0.0, 0.0) }
            targetGain = 1.0f
            return
        }
        val fitted = EqualizerEngine.fit(sliders, rate)
        coefs = Array(10) { i -> EqualizerEngine.design(i, fitted[i].toDouble(), rate) }
        val preampDb = if (EqualizerEngine.noClip) EqualizerEngine.headroomDb(fitted, rate) else 0f
        targetGain = 10.0.pow(preampDb / 20.0).toFloat()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val rate = inputAudioFormat.sampleRate.toDouble()
        val channels = inputAudioFormat.channelCount
        refreshFiltersIfNeeded(rate)

        val out = replaceOutputBuffer(remaining)
        if (!activeNow && abs(currentGain - 1.0f) < 1e-4f) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val frames = remaining / (channels * if (isFloat) 4 else 2)
        val glideStep = if (frames > 0) 1f / frames else 1f
        val startGain = currentGain
        val endGain = targetGain

        for (f in 0 until frames) {
            val t = (f + 1) * glideStep
            val g = startGain + (endGain - startGain) * t
            for (ch in 0 until channels) {
                var x = if (isFloat) {
                    inputBuffer.getFloat().toDouble()
                } else {
                    inputBuffer.getShort().toDouble() / 32768.0
                }
                if (activeNow) {
                    for (b in 0 until 10) {
                        val c = coefs[b]
                        val y = c.b0 * x + z1[b][ch]
                        z1[b][ch] = c.b1 * x - c.a1 * y + z2[b][ch]
                        z2[b][ch] = c.b2 * x - c.a2 * y
                        x = y
                    }
                }
                val scaled = x * g
                if (isFloat) {
                    out.putFloat(scaled.toFloat().coerceIn(-1f, 1f))
                } else {
                    val s = (scaled * 32768.0).toInt().coerceIn(-32768, 32767).toShort()
                    out.putShort(s)
                }
            }
        }
        currentGain = endGain
        out.flip()
    }
}
