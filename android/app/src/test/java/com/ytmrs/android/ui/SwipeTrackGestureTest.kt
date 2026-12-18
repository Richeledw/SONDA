package com.ytmrs.android.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeTrackGestureTest {

    @Test
    fun `distance threshold triggers next and previous`() {
        assertEquals(
            TrackSwipeOutcome.NEXT,
            evaluateTrackSwipe(
                dragOffsetPx = -240f,
                velocityPxPerSec = 0f,
                distanceThresholdPx = 240f,
                flingMinDistancePx = 96f,
                flingVelocityThresholdPx = 1950f,
            ),
        )
        assertEquals(
            TrackSwipeOutcome.PREVIOUS,
            evaluateTrackSwipe(
                dragOffsetPx = 245f,
                velocityPxPerSec = 0f,
                distanceThresholdPx = 240f,
                flingMinDistancePx = 96f,
                flingVelocityThresholdPx = 1950f,
            ),
        )
    }

    @Test
    fun `fast fling with short distance triggers track change`() {
        assertEquals(
            TrackSwipeOutcome.NEXT,
            evaluateTrackSwipe(
                dragOffsetPx = -110f,
                velocityPxPerSec = -2200f,
                distanceThresholdPx = 240f,
                flingMinDistancePx = 96f,
                flingVelocityThresholdPx = 1950f,
            ),
        )
        assertEquals(
            TrackSwipeOutcome.PREVIOUS,
            evaluateTrackSwipe(
                dragOffsetPx = 110f,
                velocityPxPerSec = 2100f,
                distanceThresholdPx = 240f,
                flingMinDistancePx = 96f,
                flingVelocityThresholdPx = 1950f,
            ),
        )
    }

    @Test
    fun `short slow drag or opposite velocity does not trigger`() {
        assertEquals(
            TrackSwipeOutcome.NONE,
            evaluateTrackSwipe(
                dragOffsetPx = -120f,
                velocityPxPerSec = -400f,
                distanceThresholdPx = 240f,
                flingMinDistancePx = 96f,
                flingVelocityThresholdPx = 1950f,
            ),
        )
        assertEquals(
            TrackSwipeOutcome.NONE,
            evaluateTrackSwipe(
                dragOffsetPx = -40f,
                velocityPxPerSec = -3000f,
                distanceThresholdPx = 240f,
                flingMinDistancePx = 96f,
                flingVelocityThresholdPx = 1950f,
            ),
        )
    }
}
