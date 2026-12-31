package com.music.stax.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates a crisp mechanical rotary-dial detent click (short ~9ms damped impulse)
 * paired with a sharp hardware tick haptic ([VibrationEffect.EFFECT_TICK]).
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

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    val dialTrack = remember {
        runCatching {
            val sampleRate = 22050
            val samples = 220 // ~10ms crisp mechanical dial click
            val pcm = ShortArray(samples)
            for (i in 0 until samples) {
                val t = i.toDouble() / sampleRate
                // Sharp transient + tiny resonant body like an iPod click wheel / rotary dial
                val env = exp(-t * 480.0)
                val wave = sin(2.0 * PI * 1850.0 * t) * 0.65 + sin(2.0 * PI * 3200.0 * t) * 0.35
                pcm[i] = (wave * env * 14000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
                .apply {
                    write(pcm, 0, pcm.size)
                }
        }.getOrNull()
    }

    DisposableEffect(dialTrack) {
        onDispose {
            runCatching { dialTrack?.release() }
        }
    }

    return remember(view, vibrator, audioManager, dialTrack) {
        {
            // Sharp mechanical dial haptic
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && vibrator?.hasVibrator() == true) {
                runCatching {
                    vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                }.onFailure {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }

            // Crisp rotary dial click sound (falls back to system click if track unavailable)
            val played = runCatching {
                val track = dialTrack ?: return@runCatching false
                if (audioManager?.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                    track.stop()
                    track.reloadStaticData()
                    track.play()
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (!played) {
                audioManager?.playSoundEffect(SoundEffectConstants.CLICK, 0.55f)
            }
        }
    }
}
