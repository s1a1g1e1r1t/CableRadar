package com.example.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.sensor.DetectionLevel
import kotlin.math.PI
import kotlin.math.sin

/**
 * Provides subtle Geiger-style haptic pulses and synthesized sonar clicks
 * proportional to cable signal strength.
 */
class AlertFeedbackManager(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var lastFeedbackMs = 0L
    private var lastFaultAlertMs = 0L

    fun triggerFaultDropAlert(
        soundEnabled: Boolean,
        vibrationEnabled: Boolean
    ) {
        if (!soundEnabled && !vibrationEnabled) return
        val now = System.currentTimeMillis()
        if (now - lastFaultAlertMs < 1_500L) return
        lastFaultAlertMs = now

        if (vibrationEnabled) {
            val vib = vibrator
            if (vib != null && vib.hasVibrator()) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        val timings = longArrayOf(0L, 60L, 60L, 90L)
                        val amps = intArrayOf(0, 220, 0, 255)
                        vib.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
                    } else {
                        @Suppress("DEPRECATION")
                        vib.vibrate(longArrayOf(0L, 60L, 60L, 90L), -1)
                    }
                } catch (_: SecurityException) {
                }
            }
        }
        if (soundEnabled) {
            triggerTone(DetectionLevel.STRONG, 1.0f)
        }
    }

    fun maybeTriggerFeedback(
        level: DetectionLevel,
        normalizedIntensity: Float,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean
    ) {
        if (level != DetectionLevel.MEDIUM && level != DetectionLevel.STRONG) return
        if (!soundEnabled && !vibrationEnabled) return

        val now = System.currentTimeMillis()
        val intervalMs = when (level) {
            DetectionLevel.MEDIUM -> 300L
            DetectionLevel.STRONG -> 130L
            else -> Long.MAX_VALUE
        }
        if (now - lastFeedbackMs < intervalMs) return
        lastFeedbackMs = now

        if (vibrationEnabled) {
            triggerHaptic(level)
        }
        if (soundEnabled) {
            triggerTone(level, normalizedIntensity)
        }
    }

    private fun triggerHaptic(level: DetectionLevel) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val durationMs = when (level) {
            DetectionLevel.WEAK -> 14L
            DetectionLevel.MEDIUM -> 24L
            DetectionLevel.STRONG -> 40L
            DetectionLevel.IDLE -> return
        }
        val amplitude = when (level) {
            DetectionLevel.WEAK -> 70
            DetectionLevel.MEDIUM -> 140
            DetectionLevel.STRONG -> 230
            DetectionLevel.IDLE -> return
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        } catch (_: SecurityException) {
            // Safe fallback if vibration permission is restricted by OEM policy
        }
    }

    private fun triggerTone(level: DetectionLevel, normalizedIntensity: Float) {
        val freqHz = when (level) {
            DetectionLevel.WEAK -> 520.0
            DetectionLevel.MEDIUM -> 760.0 + normalizedIntensity * 140.0
            DetectionLevel.STRONG -> 1080.0 + normalizedIntensity * 260.0
            DetectionLevel.IDLE -> return
        }
        val sampleRate = 22050
        val durationSec = 0.032
        val numSamples = (sampleRate * durationSec).toInt()
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val envelope = 1.0 - (i.toDouble() / numSamples)
            val sample = sin(2.0 * PI * freqHz * i / sampleRate) * envelope * 0.25
            pcm[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }

        try {
            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            audioTrack.write(pcm, 0, pcm.size)
            audioTrack.setNotificationMarkerPosition(numSamples)
            audioTrack.setPlaybackPositionUpdateListener(object :
                AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(track: AudioTrack?) {
                    try {
                        track?.stop()
                        track?.release()
                    } catch (_: IllegalStateException) {
                    }
                }

                override fun onPeriodicNotification(track: AudioTrack?) {}
            })
            audioTrack.play()
        } catch (_: Throwable) {
            // Ignore audio hardware issues cleanly
        }
    }
}
