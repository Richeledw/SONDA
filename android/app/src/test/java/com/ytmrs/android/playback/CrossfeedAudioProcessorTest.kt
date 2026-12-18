package com.ytmrs.android.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class CrossfeedAudioProcessorTest {

    @After
    fun tearDown() {
        CrossfeedEngine.update(enabled = false, amount = CrossfeedEngine.DEFAULT_AMOUNT)
    }

    @Test
    fun disabledAndSettledIsExactBitTransparentPassThrough() {
        CrossfeedEngine.update(enabled = false, amount = 0f)
        val proc = CrossfeedAudioProcessor()
        proc.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        proc.flush()

        val frames = 256
        val input = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
        val expectedL = ShortArray(frames)
        val expectedR = ShortArray(frames)
        for (i in 0 until frames) {
            val l = (sin(2.0 * PI * 300.0 * i / 48_000.0) * 16_000.0).toInt().toShort()
            expectedL[i] = l
            expectedR[i] = 0
            input.putShort(l)
            input.putShort(0)
        }
        input.flip()

        proc.queueInput(input)
        val out = proc.getOutput().order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            assertEquals("Left frame $i should pass through untouched", expectedL[i], out.short)
            assertEquals("Right frame $i should remain zero when disabled", expectedR[i], out.short)
        }
    }

    @Test
    fun crossfeedFeedsDelayedLowFrequencyIntoSilentOppositeChannel() {
        CrossfeedEngine.update(enabled = true, amount = 1.0f)
        val proc = CrossfeedAudioProcessor()
        val rate = 48_000
        proc.configure(AudioFormat(rate, 2, C.ENCODING_PCM_16BIT))
        proc.flush()

        // Feed 2500 frames (~52 ms) of 220 Hz sine strictly in Left channel (Right = 0)
        // so smoothing ramp settles and head-shadow LPF passes 220 Hz into delayed Right output.
        val frames = 2_500
        val input = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val l = (sin(2.0 * PI * 220.0 * i / rate) * 18_000.0).toInt().toShort()
            input.putShort(l)
            input.putShort(0)
        }
        input.flip()

        proc.queueInput(input)
        val out = proc.getOutput().order(ByteOrder.nativeOrder())

        var tailRightPeak = 0
        var headRightZeroCount = 0
        val itdFrames = (rate * CrossfeedEngine.ITD_SECONDS).toInt()
        for (i in 0 until frames) {
            out.short // L
            val r = abs(out.short.toInt())
            if (i < itdFrames) {
                if (r == 0) headRightZeroCount++
            } else if (i > 1_800) {
                if (r > tailRightPeak) tailRightPeak = r
            }
        }

        assertTrue("Initial ITD samples should remain silent before delay arrives", headRightZeroCount == itdFrames)
        assertTrue(
            "Low-frequency crossfeed energy expected in quiet ear (peak=$tailRightPeak)",
            tailRightPeak in 2_000..9_000,
        )
    }

    @Test
    fun headShadowAttenuatesHighFrequenciesMoreThanLowFrequencies() {
        fun measureCrossPeak(freqHz: Double): Float {
            CrossfeedEngine.update(enabled = true, amount = 0.8f)
            val proc = CrossfeedAudioProcessor()
            val rate = 48_000
            proc.configure(AudioFormat(rate, 2, C.ENCODING_PCM_FLOAT))
            proc.flush()

            val frames = 4_000
            val input = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())
            for (i in 0 until frames) {
                val l = (sin(2.0 * PI * freqHz * i / rate) * 0.5).toFloat()
                input.putFloat(l)
                input.putFloat(0f)
            }
            input.flip()

            proc.queueInput(input)
            val out = proc.getOutput().order(ByteOrder.nativeOrder())
            var peakR = 0f
            for (i in 0 until frames) {
                val l = out.float
                val r = out.float
                assertTrue("Sample must stay finite and unclipped", l.isFinite() && r.isFinite() && abs(l) <= 1f && abs(r) <= 1f)
                if (i > 3_000) {
                    val mag = abs(r)
                    if (mag > peakR) peakR = mag
                }
            }
            return peakR
        }

        val lowPeak = measureCrossPeak(200.0)
        val highPeak = measureCrossPeak(5_000.0)
        assertTrue("Low frequency crossfeed ($lowPeak) must strongly exceed 5 kHz crossfeed ($highPeak)", lowPeak > highPeak * 5f)
    }

    @Test
    fun monoCenterSignalPreservesConstantLoudnessWithoutClipping() {
        CrossfeedEngine.update(enabled = true, amount = 1.0f)
        val proc = CrossfeedAudioProcessor()
        val rate = 48_000
        proc.configure(AudioFormat(rate, 2, C.ENCODING_PCM_FLOAT))
        proc.flush()

        val frames = 3_000
        val input = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val mono = (sin(2.0 * PI * 180.0 * i / rate) * 0.70).toFloat()
            input.putFloat(mono)
            input.putFloat(mono)
        }
        input.flip()

        proc.queueInput(input)
        val out = proc.getOutput().order(ByteOrder.nativeOrder())
        var peakOut = 0f
        for (i in 0 until frames) {
            val l = abs(out.float)
            val r = abs(out.float)
            if (i > 2_000) {
                if (l > peakOut) peakOut = l
                if (r > peakOut) peakOut = r
            }
        }
        // Constant loudness normalization keeps mono center close to input amplitude (~0.70 -> ~0.77 at 100% mix) and never clips
        assertTrue("Normalized mono center should stay close to input level (peak=$peakOut)", peakOut in 0.50f..0.82f)
    }
}
