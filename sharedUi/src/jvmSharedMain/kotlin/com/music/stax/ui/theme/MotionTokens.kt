package com.music.stax.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Shared motion tokens following `hasanify/ui-animation-polish` v1.2.0:
 * - Strong ease-out for entrances (~80% distance in first third -> feels instant).
 * - Fast exits (exit ≈ entrance × 0.8) using ease-in.
 * - Strong ease-in-out for on-screen travel.
 * - Critically damped springs (dampingRatio = 1f, zero overshoot) for routine UI.
 * - Reduced motion drops travel/scale/3D and keeps a crisp 120ms opacity transition.
 */
object MotionTokens {
    // Curves
    val EaseOutStrong = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val EaseInOutStrong = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)
    val EaseInExit = CubicBezierEasing(0.55f, 0f, 1f, 0.45f)

    // Durations (ms)
    const val DUR_INSTANT = 100
    const val DUR_FAST = 150
    const val DUR_BASE = 200
    const val DUR_SLOW = 250
    const val DUR_SHEET = 320
    const val DUR_PAGE = 400
    const val DUR_EXIT = 160 // 200ms × 0.8
    const val DUR_REDUCED = 120

    // Stagger caps
    const val STAGGER_STEP_MS = 30
    const val STAGGER_CAP_MS = 300

    // Scale starts (never scale(0))
    const val SCALE_POPOVER_START = 0.95f
    const val SCALE_PRESS = 0.97f

    fun <T> enterSpec(durationMs: Int = DUR_BASE) = tween<T>(
        durationMillis = durationMs,
        easing = EaseOutStrong,
    )

    fun <T> exitSpec(durationMs: Int = DUR_EXIT) = tween<T>(
        durationMillis = durationMs,
        easing = EaseInExit,
    )

    fun <T> moveSpec(durationMs: Int = DUR_SLOW) = tween<T>(
        durationMillis = durationMs,
        easing = EaseInOutStrong,
    )

    fun <T> reducedSpec() = tween<T>(
        durationMillis = DUR_REDUCED,
        easing = EaseOutStrong,
    )

    fun <T> criticallyDampedSpring(stiffness: Float = Spring.StiffnessMediumLow) = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = stiffness,
    )

    /** Stagger delay capped at [STAGGER_CAP_MS] so long lists never feel sluggish. */
    fun staggerDelayMs(index: Int): Int = (index * STAGGER_STEP_MS).coerceAtMost(STAGGER_CAP_MS)
}
