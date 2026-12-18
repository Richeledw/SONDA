package com.ytmrs.android.playback

import kotlin.math.abs

/**
 * Cálculos puros de destino, recorte y enfriamiento post-seek para mantener
 * una única fuente de verdad entre la barra de progreso y [YtmPlaybackService].
 */
object SeekMath {
    const val END_MARGIN_MS = 500L
    const val EXACT_END_FRACTION = 0.996f
    const val POST_SEEK_CROSSFADE_COOLDOWN_MS = 3_000L
    const val PROGRESSIVE_TOLERANCE_MS = 300L
    const val HLS_TOLERANCE_MS = 1_000L

    /**
     * Convierte una fracción [0..1] de la barra en milisegundos usando la duración real.
     * Permite posicionarse hasta [END_MARGIN_MS] (~0,5 s) del final; si se suelta en el
     * extremo derecho (>= [EXACT_END_FRACTION]), devuelve [durationMs] para pasar a la siguiente pista.
     */
    fun targetFromFraction(fraction: Float, durationMs: Long): Long {
        if (durationMs <= 0L) return 0L
        val f = fraction.coerceIn(0f, 1f)
        if (f >= EXACT_END_FRACTION) return durationMs
        val raw = (f.toDouble() * durationMs.toDouble()).toLong()
        val maxInside = (durationMs - END_MARGIN_MS).coerceAtLeast(0L)
        return raw.coerceIn(0L, maxInside)
    }

    /**
     * Ajusta un destino de salto recibido por [YtmPlaybackService].
     * Conserva cualquier punto <= `durationMs - 500ms` sin recortarlo a `-1.5s`,
     * y permite el final exacto (`targetMs >= durationMs`) para avance natural.
     */
    fun clampTargetMs(targetMs: Long, durationMs: Long): Long {
        val safe = targetMs.coerceAtLeast(0L)
        if (durationMs <= 0L) return safe
        if (safe >= durationMs) return durationMs
        val maxInside = (durationMs - END_MARGIN_MS).coerceAtLeast(0L)
        return if (safe > maxInside) maxInside else safe
    }

    /**
     * Bloquea el crossfade y el avance automático durante [cooldownMs] (3 s por defecto)
     * después de que el usuario solicite un salto manual.
     */
    fun isCrossfadeBlockedAfterSeek(
        nowElapsedMs: Long,
        lastUserSeekElapsedMs: Long,
        cooldownMs: Long = POST_SEEK_CROSSFADE_COOLDOWN_MS,
    ): Boolean {
        if (lastUserSeekElapsedMs <= 0L) return false
        val elapsed = nowElapsedMs - lastUserSeekElapsedMs
        return elapsed in 0L until cooldownMs
    }

    /**
     * Verifica si la posición real alcanzada cumple la tolerancia esperada
     * (±300 ms para progresivo/local, ±1000 ms para HLS).
     */
    fun isWithinTolerance(requestedMs: Long, actualMs: Long, isHls: Boolean = false): Boolean {
        val tol = if (isHls) HLS_TOLERANCE_MS else PROGRESSIVE_TOLERANCE_MS
        return abs(actualMs - requestedMs) <= tol
    }
}
