package com.ytmrs.android.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Motor DSP de Crossfeed binaural para auriculares inspirado en la arquitectura acústica BS2B /
 * Voxtrona (`700 Hz` low-pass biquad `Q = 0.6` por sombra cefálica + retardo interaural `280 µs`
 * + compensación de sonoridad constante), mejorado con:
 * - Suavizado exponencial por muestra (`τ ≈ 15 ms`) libre de clics/zipper noise al activar o mover el control.
 * - Soporte nativo tanto para PCM 16-bit como PCM Float de 32 bits.
 * - Saturación suave (`tanh` soft-knee por encima de `0.88`) y guarda anti-NaN para evitar cualquier distorsión.
 */
object CrossfeedEngine {
    const val DEFAULT_AMOUNT = 0.50f
    const val HEAD_SHADOW_CUTOFF_HZ = 700.0
    const val HEAD_SHADOW_Q = 0.60
    const val ITD_SECONDS = 0.00028 // 280 microsegundos de diferencia de tiempo interaural
    const val MAX_CROSS_MIX = 0.45f // ~ -7.0 dB de mezcla cruzada máxima

    val processor = CrossfeedAudioProcessor()

    @Volatile
    var enabled: Boolean = false
        private set

    @Volatile
    var amount: Float = DEFAULT_AMOUNT
        private set

    @Volatile
    internal var paramsVersion: Int = 0
        private set

    fun update(enabled: Boolean, amount: Float) {
        this.enabled = enabled
        this.amount = amount.coerceIn(0f, 1f)
        paramsVersion++
    }

    internal fun softLimit(sample: Float): Float {
        if (!sample.isFinite()) return 0f
        val mag = abs(sample)
        if (mag <= 0.88f) return sample
        val compressed = 0.88f + 0.12f * tanh(((mag - 0.88f) / 0.12f).toDouble()).toFloat()
        return if (sample < 0f) -compressed else compressed
    }
}

class CrossfeedAudioProcessor : BaseAudioProcessor() {
    private var sampleRateHz = 0
    private var channelCount = 0
    private var encoding = C.ENCODING_INVALID

    // Coeficientes biquad low-pass de 2º orden (700 Hz, Q = 0.6) en Forma Directa II Transpuesta
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0

    private var lpfZ1L = 0.0
    private var lpfZ2L = 0.0
    private var lpfZ1R = 0.0
    private var lpfZ2R = 0.0

    // Líneas de retardo interaural (ITD = 280 µs) para canal izquierdo y derecho filtrados
    private var delayL = FloatArray(1)
    private var delayR = FloatArray(1)
    private var delayCursor = 0

    // Suavizado exponencial de parámetro para evitar saltos de volumen o chasquidos
    private var smoothedEffectiveAmount = 0f
    private var smoothCoeff = 0.0015f
    private var lastSeenVersion = -1
    private var targetEffectiveAmount = 0f

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioFormat.NOT_SET
        }
        if (inputAudioFormat.channelCount <= 0 || inputAudioFormat.channelCount > 8) {
            return AudioFormat.NOT_SET
        }
        sampleRateHz = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding
        configureDspForRate(sampleRateHz)
        lastSeenVersion = -1
        return inputAudioFormat
    }

    private fun configureDspForRate(rate: Int) {
        if (rate <= 0) return
        val r = rate.toDouble()
        val fc = min(CrossfeedEngine.HEAD_SHADOW_CUTOFF_HZ, r * 0.45)
        val w0 = 2.0 * PI * fc / r
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * CrossfeedEngine.HEAD_SHADOW_Q)
        val a0 = 1.0 + alpha
        b0 = ((1.0 - cosW0) * 0.5) / a0
        b1 = (1.0 - cosW0) / a0
        b2 = ((1.0 - cosW0) * 0.5) / a0
        a1 = (-2.0 * cosW0) / a0
        a2 = (1.0 - alpha) / a0

        val itdSamples = (rate * CrossfeedEngine.ITD_SECONDS).toInt().coerceAtLeast(1)
        delayL = FloatArray(itdSamples + 1)
        delayR = FloatArray(itdSamples + 1)
        delayCursor = 0

        // Constante de tiempo de ~15 ms para transiciones imperceptibles al oído
        smoothCoeff = (1.0 - exp(-1.0 / (r * 0.015))).toFloat().coerceIn(0.0002f, 0.05f)
        resetFilterState()
    }

    private fun resetFilterState() {
        lpfZ1L = 0.0
        lpfZ2L = 0.0
        lpfZ1R = 0.0
        lpfZ2R = 0.0
        delayL.fill(0f)
        delayR.fill(0f)
        delayCursor = 0
    }

    private fun syncTargetParams() {
        val ver = CrossfeedEngine.paramsVersion
        if (ver != lastSeenVersion) {
            lastSeenVersion = ver
            targetEffectiveAmount = if (CrossfeedEngine.enabled) {
                CrossfeedEngine.amount.coerceIn(0f, 1f)
            } else {
                0f
            }
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        syncTargetParams()

        // Crossfeed aplica únicamente a señales estéreo (2 canales); si está completamente inactivo y
        // ya asentado en 0, o si el stream no es estéreo, hacemos copia directa de costo cero.
        val settledOff = targetEffectiveAmount <= 1e-4f && smoothedEffectiveAmount <= 1e-4f
        if (channelCount != 2 || sampleRateHz <= 0 || settledOff) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(remaining)
        inputBuffer.order(java.nio.ByteOrder.nativeOrder())
        val ringL = delayL
        val ringR = delayR
        val ringLen = ringL.size
        var cursor = delayCursor
        var curAmount = smoothedEffectiveAmount
        val tgtAmount = targetEffectiveAmount
        val alpha = smoothCoeff

        if (encoding == C.ENCODING_PCM_16BIT) {
            val frameCount = remaining / 4
            for (f in 0 until frameCount) {
                val inL = inputBuffer.short / 32768f
                val inR = inputBuffer.short / 32768f

                curAmount += (tgtAmount - curAmount) * alpha

                val delayedRightLp = ringR[cursor]
                val delayedLeftLp = ringL[cursor]

                val dL = inL.toDouble()
                val lpL = b0 * dL + lpfZ1L
                lpfZ1L = b1 * dL - a1 * lpL + lpfZ2L
                lpfZ2L = b2 * dL - a2 * lpL

                val dR = inR.toDouble()
                val lpR = b0 * dR + lpfZ1R
                lpfZ1R = b1 * dR - a1 * lpR + lpfZ2R
                lpfZ2R = b2 * dR - a2 * lpR

                ringL[cursor] = if (lpL.isFinite()) lpL.toFloat() else 0f
                ringR[cursor] = if (lpR.isFinite()) lpR.toFloat() else 0f
                cursor++
                if (cursor >= ringLen) cursor = 0

                val k = curAmount * CrossfeedEngine.MAX_CROSS_MIX
                val norm = 1f + 0.5f * k
                val mixL = CrossfeedEngine.softLimit((inL + k * delayedRightLp) / norm)
                val mixR = CrossfeedEngine.softLimit((inR + k * delayedLeftLp) / norm)

                val sL = (mixL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                val sR = (mixR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                out.putShort(sL)
                out.putShort(sR)
            }
            while (inputBuffer.hasRemaining()) {
                out.put(inputBuffer.get())
            }
        } else if (encoding == C.ENCODING_PCM_FLOAT) {
            val frameCount = remaining / 8
            for (f in 0 until frameCount) {
                val inL = inputBuffer.float
                val inR = inputBuffer.float

                curAmount += (tgtAmount - curAmount) * alpha

                val delayedRightLp = ringR[cursor]
                val delayedLeftLp = ringL[cursor]

                val dL = inL.toDouble()
                val lpL = b0 * dL + lpfZ1L
                lpfZ1L = b1 * dL - a1 * lpL + lpfZ2L
                lpfZ2L = b2 * dL - a2 * lpL

                val dR = inR.toDouble()
                val lpR = b0 * dR + lpfZ1R
                lpfZ1R = b1 * dR - a1 * lpR + lpfZ2R
                lpfZ2R = b2 * dR - a2 * lpR

                ringL[cursor] = if (lpL.isFinite()) lpL.toFloat() else 0f
                ringR[cursor] = if (lpR.isFinite()) lpR.toFloat() else 0f
                cursor++
                if (cursor >= ringLen) cursor = 0

                val k = curAmount * CrossfeedEngine.MAX_CROSS_MIX
                val norm = 1f + 0.5f * k
                val mixL = CrossfeedEngine.softLimit((inL + k * delayedRightLp) / norm)
                val mixR = CrossfeedEngine.softLimit((inR + k * delayedLeftLp) / norm)

                out.putFloat(mixL)
                out.putFloat(mixR)
            }
            while (inputBuffer.hasRemaining()) {
                out.put(inputBuffer.get())
            }
        }

        delayCursor = cursor
        smoothedEffectiveAmount = if (curAmount < 1e-5f && tgtAmount == 0f) 0f else curAmount
        if (smoothedEffectiveAmount == 0f && tgtAmount == 0f) {
            resetFilterState()
        }
        out.flip()
    }

    override fun onFlush() {
        resetFilterState()
        syncTargetParams()
        smoothedEffectiveAmount = targetEffectiveAmount
    }

    override fun onReset() {
        resetFilterState()
        sampleRateHz = 0
        channelCount = 0
        encoding = C.ENCODING_INVALID
        smoothedEffectiveAmount = 0f
        lastSeenVersion = -1
    }
}
