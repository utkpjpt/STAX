package com.music.stax.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import java.util.concurrent.atomic.AtomicInteger

/**
 * Shared polyphonic SoundPool for the user's two CoverFlow trigger sounds:
 * - `res/raw/coverflow_tick.mp3`
 * - `res/raw/coverflow_tick_alt.mp3`
 *
 * Alternates between both clicks on consecutive ticks so fast multi-album swipes
 * sound organic and mechanical rather than repetitive, with `maxStreams = 8` so
 * overlapping ticks never cut off or stutter.
 */
private object CoverFlowSoundEngine {
    @Volatile private var pool: SoundPool? = null
    @Volatile private var soundIds: IntArray = IntArray(0)
    private val loadedIds = HashSet<Int>()
    private val counter = AtomicInteger(0)
    @Volatile private var lastPlayMs: Long = 0L

    private const val MIN_GAP_MS = 28L

    fun ensureLoaded(context: Context) {
        if (pool != null) return
        synchronized(this) {
            if (pool != null) return
            val appCtx = context.applicationContext
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val sp = SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(attrs)
                .build()
            sp.setOnLoadCompleteListener { _, id, status ->
                if (status == 0) {
                    synchronized(loadedIds) {
                        loadedIds.add(id)
                    }
                }
            }
            val names = listOf("coverflow_tick", "coverflow_tick_alt")
            soundIds = names.mapNotNull { name ->
                val resId = appCtx.resources.getIdentifier(name, "raw", appCtx.packageName)
                if (resId != 0) sp.load(appCtx, resId, 1) else null
            }.toIntArray()
            pool = sp
        }
    }

    fun play(
        context: Context,
        view: View,
        audioManager: AudioManager?,
        vibrator: Vibrator?,
    ) {
        val now = SystemClock.uptimeMillis()
        if (now - lastPlayMs < MIN_GAP_MS) return
        lastPlayMs = now

        // Sharp mechanical detent haptic
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && vibrator?.hasVibrator() == true) {
            runCatching {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            }.onFailure {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }

        // Polyphonic alternating trigger sound playback
        ensureLoaded(context)
        val sp = pool
        val ids = soundIds
        val played = if (sp != null && ids.isNotEmpty() && audioManager?.ringerMode != AudioManager.RINGER_MODE_SILENT) {
            val picked = synchronized(loadedIds) {
                if (loadedIds.isEmpty()) 0
                else {
                    val idx = (counter.getAndIncrement() and Int.MAX_VALUE) % ids.size
                    val candidate = ids[idx]
                    if (candidate in loadedIds) candidate else loadedIds.first()
                }
            }
            if (picked != 0) sp.play(picked, 0.90f, 0.90f, 1, 0, 1.0f) != 0 else false
        } else {
            false
        }
        if (!played && audioManager?.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            audioManager.playSoundEffect(SoundEffectConstants.CLICK, 0.6f)
        }
    }
}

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

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    remember(context) {
        CoverFlowSoundEngine.ensureLoaded(context)
        true
    }

    return remember(context, view, audioManager, vibrator) {
        { CoverFlowSoundEngine.play(context, view, audioManager, vibrator) }
    }
}
