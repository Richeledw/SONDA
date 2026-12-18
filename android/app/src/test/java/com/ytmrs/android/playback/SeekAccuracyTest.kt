package com.ytmrs.android.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeekAccuracyTest {

    @Test
    fun nearEndTargetsArePreservedDownTo500MsWithoutClampingTo1500Ms() {
        val durationMs = 240_000L // 4:00
        val checkpoints = listOf(
            0.50f to 120_000L,
            0.90f to 216_000L,
            0.95f to 228_000L,
            0.98f to 235_200L,
            ((durationMs - 10_000L).toFloat() / durationMs) to 230_000L,
            ((durationMs - 5_000L).toFloat() / durationMs) to 235_000L,
            ((durationMs - 3_000L).toFloat() / durationMs) to 237_000L,
            ((durationMs - 2_000L).toFloat() / durationMs) to 238_000L,
        )
        for ((fraction, expectedMs) in checkpoints) {
            val fromUi = SeekMath.targetFromFraction(fraction, durationMs)
            val clamped = SeekMath.clampTargetMs(fromUi, durationMs)
            assertTrue(
                "Fraction $fraction landed at $clamped ms (expected ~$expectedMs ms)",
                SeekMath.isWithinTolerance(expectedMs, clamped, isHls = false),
            )
            assertEquals(fromUi, clamped)
        }
    }

    @Test
    fun exactEndReleaseAllowsNaturalAdvanceToNextTrack() {
        val durationMs = 200_000L
        assertEquals(durationMs, SeekMath.targetFromFraction(1.0f, durationMs))
        assertEquals(durationMs, SeekMath.targetFromFraction(0.997f, durationMs))
        assertEquals(durationMs, SeekMath.clampTargetMs(durationMs, durationMs))
        // 500 ms before end stays inside track
        assertEquals(199_500L, SeekMath.clampTargetMs(199_500L, durationMs))
        assertEquals(199_500L, SeekMath.clampTargetMs(199_800L, durationMs))
    }

    @Test
    fun crossfadeAndAutoAdvanceAreBlockedFor3SecondsAfterUserSeek() {
        val seekAt = 50_000L
        assertTrue(SeekMath.isCrossfadeBlockedAfterSeek(seekAt, seekAt))
        assertTrue(SeekMath.isCrossfadeBlockedAfterSeek(seekAt + 1_200L, seekAt))
        assertTrue(SeekMath.isCrossfadeBlockedAfterSeek(seekAt + 2_999L, seekAt))
        assertFalse(SeekMath.isCrossfadeBlockedAfterSeek(seekAt + 3_000L, seekAt))
        assertFalse(SeekMath.isCrossfadeBlockedAfterSeek(seekAt + 5_000L, seekAt))
        assertFalse(SeekMath.isCrossfadeBlockedAfterSeek(seekAt, 0L))
    }

    @Test
    fun toleranceChecksEnforce300MsProgressiveAnd1000MsHls() {
        assertTrue(SeekMath.isWithinTolerance(100_000L, 100_299L, isHls = false))
        assertFalse(SeekMath.isWithinTolerance(100_000L, 100_301L, isHls = false))
        assertTrue(SeekMath.isWithinTolerance(100_000L, 100_999L, isHls = true))
        assertFalse(SeekMath.isWithinTolerance(100_000L, 101_001L, isHls = true))
    }
}
