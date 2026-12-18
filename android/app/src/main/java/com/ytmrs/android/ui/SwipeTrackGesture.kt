package com.ytmrs.android.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ytmrs.android.playback.PlayerUiState
import com.ytmrs.android.playback.RepeatMode
import kotlin.math.abs

enum class TrackSwipeOutcome {
    NONE,
    NEXT,
    PREVIOUS,
}

internal fun evaluateTrackSwipe(
    dragOffsetPx: Float,
    velocityPxPerSec: Float,
    distanceThresholdPx: Float,
    flingMinDistancePx: Float,
    flingVelocityThresholdPx: Float,
): TrackSwipeOutcome {
    return when {
        dragOffsetPx <= -distanceThresholdPx ||
            (dragOffsetPx <= -flingMinDistancePx && velocityPxPerSec <= -flingVelocityThresholdPx) -> {
            TrackSwipeOutcome.NEXT
        }
        dragOffsetPx >= distanceThresholdPx ||
            (dragOffsetPx >= flingMinDistancePx && velocityPxPerSec >= flingVelocityThresholdPx) -> {
            TrackSwipeOutcome.PREVIOUS
        }
        else -> TrackSwipeOutcome.NONE
    }
}

internal fun PlayerUiState.canSwipeNext(): Boolean {
    if (queue.isEmpty()) return false
    return queueIndex + 1 < queue.size || repeatMode == RepeatMode.ALL
}

internal fun PlayerUiState.canSwipePrevious(): Boolean {
    if (queue.isEmpty()) return false
    return positionMs > 3_000L || queueIndex > 0 || repeatMode == RepeatMode.ALL
}

/**
 * Gesto horizontal reutilizable para cambiar de canción por distancia o flick rápido,
 * con rotación escalada por densidad y respuesta háptica solo cuando hay cambio real.
 */
fun Modifier.swipeTrackGesture(
    trackKey: Any?,
    enabled: Boolean = true,
    canNext: Boolean = true,
    canPrevious: Boolean = true,
    distanceThreshold: Dp = 80.dp,
    flingMinDistance: Dp = 32.dp,
    flingVelocityThreshold: Dp = 650.dp,
    rotationDivisor: Dp? = 48.dp,
    translationFactor: Float = 0.55f,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
): Modifier = composed {
    if (!enabled) return@composed this

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val distanceThresholdPx = with(density) { distanceThreshold.toPx() }
    val flingMinDistancePx = with(density) { flingMinDistance.toPx() }
    val flingVelocityThresholdPx = with(density) { flingVelocityThreshold.toPx() }
    val rotationDivisorPx = rotationDivisor?.let { with(density) { it.toPx() }.coerceAtLeast(1f) }

    var dragOffsetX by remember(trackKey) { mutableFloatStateOf(0f) }
    val animatedDragX by animateFloatAsState(
        targetValue = dragOffsetX,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
    )

    this
        .graphicsLayer {
            translationX = animatedDragX * translationFactor
            if (rotationDivisorPx != null) {
                rotationZ = (animatedDragX / rotationDivisorPx).coerceIn(-5f, 5f)
            }
            alpha = (1f - (abs(animatedDragX) / (distanceThresholdPx * 3.4f))).coerceIn(0.65f, 1f)
        }
        .pointerInput(trackKey, canNext, canPrevious, distanceThresholdPx) {
            val velocityTracker = VelocityTracker()
            detectHorizontalDragGestures(
                onDragStart = {
                    velocityTracker.resetTracking()
                },
                onDragEnd = {
                    val velocityX = velocityTracker.calculateVelocity().x
                    val outcome = evaluateTrackSwipe(
                        dragOffsetPx = dragOffsetX,
                        velocityPxPerSec = velocityX,
                        distanceThresholdPx = distanceThresholdPx,
                        flingMinDistancePx = flingMinDistancePx,
                        flingVelocityThresholdPx = flingVelocityThresholdPx,
                    )
                    when (outcome) {
                        TrackSwipeOutcome.NEXT -> if (canNext) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNext()
                        }
                        TrackSwipeOutcome.PREVIOUS -> if (canPrevious) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPrevious()
                        }
                        TrackSwipeOutcome.NONE -> Unit
                    }
                    dragOffsetX = 0f
                    velocityTracker.resetTracking()
                },
                onDragCancel = {
                    dragOffsetX = 0f
                    velocityTracker.resetTracking()
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    dragOffsetX = (dragOffsetX + dragAmount).coerceIn(
                        -distanceThresholdPx * 1.6f,
                        distanceThresholdPx * 1.6f,
                    )
                },
            )
        }
}
