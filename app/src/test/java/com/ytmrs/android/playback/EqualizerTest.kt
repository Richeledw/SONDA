package com.ytmrs.android.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class EqualizerTest {

    @Test
    fun disabledEqualizerIsCompleteBypass() {
        EqualizerEngine.update(enabled = false, noClip = true, bands = listOf(6f, 5f, 4f, 0f, 0f, 0f, 0f, 0f, 3f, 4f))
        val proc = EqualizerEngine.processor
        proc.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        proc.flush()
        assertFalse("Disabled EQ must report isActive() == false for total bypass", proc.isActive)
    }

    @Test
    fun filterResponseMatchesBandSliders() {
        val rock = EqualizerEngine.PRESETS.first { it.id == "rock" }.bands.toFloatArray()
        val response = EqualizerEngine.responseAtBandCenters(rock, 48_000.0)
        for (i in 0 until 10) {
            val diff = abs(response[i] - rock[i])
            assertTrue(
                "Band ${EqualizerEngine.BAND_LABELS[i]} expected ${rock[i]} dB, got ${response[i]} dB (diff=$diff)",
                diff <= 0.30f,
            )
        }
    }

    @Test
    fun processTenSecondsStereo48kBenchmark() {
        val rock = EqualizerEngine.PRESETS.first { it.id == "rock" }.bands
        EqualizerEngine.update(enabled = true, noClip = true, bands = rock)
        val proc = EqualizerEngine.processor
        proc.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        proc.flush()
        assertTrue(proc.isActive)

        // 10 seconds of 48 kHz stereo 16-bit PCM = 480,000 frames * 4 bytes = 1,920,000 bytes
        val frameBlock = 1024
        val buf = ByteBuffer.allocateDirect(frameBlock * 4).order(ByteOrder.LITTLE_ENDIAN)
        val startNs = System.nanoTime()
        repeat(480_000 / frameBlock) {
            buf.clear()
            for (i in 0 until frameBlock * 2) {
                buf.putShort(((i * 17) % 10000).toShort())
            }
            buf.flip()
            proc.queueInput(buf)
            proc.getOutput()
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        println("EQ 10s 48kHz stereo processing time: ${"%.2f".format(elapsedMs)} ms (${"%.3f".format(elapsedMs / 100.0)}% of 10s real-time)")
        assertTrue("EQ processing took too long: $elapsedMs ms", elapsedMs < 2000.0)
        EqualizerEngine.update(enabled = false, noClip = true, bands = List(10) { 0f })
    }
}
