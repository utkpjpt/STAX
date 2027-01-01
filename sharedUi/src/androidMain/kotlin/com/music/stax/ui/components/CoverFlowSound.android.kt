package com.music.stax.ui.components

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

/**
 * Silent haptic-only detent tick for CoverFlow scrolling (no audio playback).
 */
@Composable
internal actual fun rememberCoverFlowShutter(): () -> Unit {
    val view = LocalView.current
    val context = LocalContext.current

    val vibrator = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    val lastTickMs = remember { longArrayOf(0L) }

    return remember(view, vibrator) {
        {
            val now = SystemClock.uptimeMillis()
            if (now - lastTickMs[0] >= 28L) {
                lastTickMs[0] = now
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && vibrator?.hasVibrator() == true) {
                    runCatching {
                        vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                    }.onFailure {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            }
        }
    }
}
