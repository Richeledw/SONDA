package com.ytmrs.android.ui

import com.ytmrs.android.model.LyricLine
import com.ytmrs.android.model.LyricPart
import com.ytmrs.android.model.Thumb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLayoutAndLyricsTest {

    @Test
    fun thumbSizedPreservesOriginalAspectRatioAndDetects4x3Letterbox() {
        val fifeUrl = "https://lh3.googleusercontent.com/abc123=w120-h120-l90-rj"
        assertEquals(
            "https://lh3.googleusercontent.com/abc123=s900-l90-rj",
            Thumb.sized(fifeUrl, 900),
        )

        val ytUrl = "https://i.ytimg.com/vi/xyz/hqdefault.jpg"
        assertEquals(ytUrl, Thumb.sized(ytUrl, 900))
        assertTrue(Thumb.isLetterboxed4x3(listOf(Thumb(ytUrl, 480, 360)), ytUrl))
        assertFalse(Thumb.isLetterboxed4x3(listOf(Thumb(fifeUrl, 544, 544)), fifeUrl))
    }

    @Test
    fun portraitMetricsAdaptCleanlyAcrossScreenSizesAndRaiseDeckOnTallPhones() {
        val tallPhone20x9 = computePortraitPlayerMetrics(maxWidthDp = 402f, maxHeightDp = 835f)
        assertTrue("Tall 20:9 phone should use 1:1 full-bleed square cover", tallPhone20x9.fullBleedSquare)
        assertEquals(402f, tallPhone20x9.artSizeDp, 0.01f)
        assertTrue("Metadata overlaps feathered bottom to raise player", tallPhone20x9.metadataOverlapDp >= 18f)

        val phone16x9 = computePortraitPlayerMetrics(maxWidthDp = 360f, maxHeightDp = 596f)
        assertFalse("16:9 screen should switch to rounded square to avoid crowding controls", phone16x9.fullBleedSquare)
        assertTrue("Rounded square cover must remain positively sized for 1:1 display", phone16x9.artSizeDp in 160f..320f)
        assertEquals(0f, phone16x9.metadataOverlapDp, 0.01f)

        val compactSplit = computePortraitPlayerMetrics(maxWidthDp = 360f, maxHeightDp = 500f)
        assertFalse(compactSplit.fullBleedSquare)
        assertTrue("Split-screen height still reserves room for square art + controls", compactSplit.artSizeDp >= 136f)
        assertTrue("Compact screen keeps all gaps strictly positive", compactSplit.lyricsToSeekGapDp >= 8f && compactSplit.controlsToDockGapDp >= 10f)

        val tablet = computePortraitPlayerMetrics(maxWidthDp = 760f, maxHeightDp = 1100f)
        assertFalse("Tablet width uses centered rounded 1:1 cover instead of full-width blowout", tablet.fullBleedSquare)
        assertTrue("Tablet cover size stays bounded <= 52% of height", tablet.artSizeDp <= 1100f * 0.52f)
    }

    @Test
    fun lineTimedLyricsPaceAcrossVocalSpanInsteadOfRushingIn330ms() {
        val line = LyricLine(
            startMs = 10_000L,
            durMs = 0L,
            text = "Estaba en linea y ni me contesto esta noche",
            translation = null,
            instrumental = false,
            parts = emptyList(),
        )
        val nextStart = 14_800L
        val timings = buildLineWordTimings(line, nextStart)
        assertEquals(9, timings.size)
        // First word starts right at line start, last word ends near ~4.3s vocal span (not ~730ms!)
        assertEquals(10_000L, timings.first().startMs)
        val lastEnd = timings.last().startMs + timings.last().durMs
        assertTrue("Line-timed words should span realistic vocal duration (end=$lastEnd)", lastEnd in 13_800L..14_600L)

        val progressAt400ms = computeLineProgress(line, nextStart, 10_400L)
        val progressAtMid = computeLineProgress(line, nextStart, 12_150L)
        val progressAtEnd = computeLineProgress(line, nextStart, 14_600L)
        assertTrue("Progress at +400ms must stay early ($progressAt400ms)", progressAt400ms < 0.25f)
        assertTrue("Progress should climb smoothly ($progressAt400ms < $progressAtMid < $progressAtEnd)", progressAt400ms < progressAtMid && progressAtMid < progressAtEnd)
        assertEquals(1.0f, progressAtEnd, 0.001f)
    }

    @Test
    fun wordTimedLyricsHonorExplicitPartTimestamps() {
        val line = LyricLine(
            startMs = 5_000L,
            durMs = 2_000L,
            text = "Hello world",
            translation = null,
            instrumental = false,
            parts = listOf(
                LyricPart(text = "Hello", startMs = 5_000L, durMs = 600L),
                LyricPart(text = "world", startMs = 6_000L, durMs = 1_000L),
            ),
        )
        val atPauseBetweenWords = computeLineProgress(line, 7_500L, 5_800L)
        assertEquals(0.5f, atPauseBetweenWords, 0.01f)
        val midSecondWord = computeLineProgress(line, 7_500L, 6_500L)
        assertEquals(0.75f, midSecondWord, 0.02f)
    }
}
