package com.tawakkul.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object NotificationTonePlayer {

    const val CHANNEL_ID = "tawakkul_waqt_reminders_v2"

    data class ToneOption(val id: String, val label: String)

    val tones = listOf(
        ToneOption("chime", "Chime"),
        ToneOption("bell", "Soft Bell"),
        ToneOption("pulse", "Warm Pulse"),
        ToneOption("system", "Default")
    )

    private data class Note(
        val freqHz: Double,
        val delaySec: Double,
        val durSec: Double,
        val triangle: Boolean = false
    )

    fun effectiveMode(context: Context, alertMode: String, respectRinger: Boolean): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return if (respectRinger) {
            when (am.ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> "silent"
                AudioManager.RINGER_MODE_VIBRATE -> if (alertMode == "silent") "silent" else "vibrate"
                else -> alertMode
            }
        } else {
            alertMode
        }
    }

    fun playTone(context: Context, toneId: String, alertMode: String, respectRinger: Boolean) {
        when (effectiveMode(context, alertMode, respectRinger)) {
            "silent" -> return
            "vibrate" -> vibratePulse(context)
            "sound" -> {
                vibrateLight(context)
                if (toneId == "system") {
                    playSystemDefault(context)
                } else {
                    playSynthesized(toneId)
                }
            }
        }
    }

    fun postSystemNotification(
        context: Context,
        title: String,
        body: String,
        notificationId: Int
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_reminders),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_reminders)
                setSound(null, null) // Sound handled explicitly so each tone is distinct & honors ringer mode
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        manager.notify(notificationId, notification)
        return true
    }

    private fun playSystemDefault(context: Context) {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(context, uri)?.play()
        } catch (_: Exception) {
            playSynthesized("chime")
        }
    }

    private fun playSynthesized(toneId: String) {
        val notes = when (toneId) {
            "bell" -> listOf(
                Note(587.33, 0.00, 0.90),
                Note(880.00, 0.04, 0.72)
            )
            "pulse" -> listOf(
                Note(392.00, 0.00, 0.28, triangle = true),
                Note(493.88, 0.28, 0.36, triangle = true)
            )
            else -> listOf( // "chime"
                Note(440.00, 0.00, 0.45),
                Note(554.37, 0.16, 0.50),
                Note(659.25, 0.32, 0.65)
            )
        }

        Thread {
            try {
                val sampleRate = 44100
                val totalSec = notes.maxOf { it.delaySec + it.durSec } + 0.08
                val totalSamples = (totalSec * sampleRate).toInt()
                val pcm = ShortArray(totalSamples)

                for (n in notes) {
                    val startIdx = (n.delaySec * sampleRate).toInt()
                    val count = (n.durSec * sampleRate).toInt()
                    for (i in 0 until count) {
                        val idx = startIdx + i
                        if (idx >= totalSamples) break
                        val t = i.toDouble() / sampleRate
                        val env = when {
                            t < 0.025 -> t / 0.025
                            else -> exp(-5.0 * (t - 0.025) / n.durSec)
                        }
                        val phase = 2.0 * PI * n.freqHz * t
                        val raw = if (n.triangle) {
                            (2.0 / PI) * kotlin.math.asin(sin(phase))
                        } else {
                            sin(phase) * 0.85 + sin(phase * 2.0) * 0.15
                        }
                        val mixed = pcm[idx] + (raw * env * 0.32 * Short.MAX_VALUE).toInt()
                        pcm[idx] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val bufferBytes = pcm.size * 2
                val minBytes = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(bufferBytes)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(minBytes)
                    .build()

                try {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    Thread.sleep((totalSec * 1000).toLong() + 120L)
                    runCatching { track.stop() }
                } finally {
                    runCatching { track.release() }
                }
            } catch (_: Exception) {
            }
        }.start()
    }

    private fun vibrateLight(context: Context) {
        try {
            vibratePattern(context, longArrayOf(0, 35, 35, 45))
        } catch (_: Exception) {
        }
    }

    private fun vibratePulse(context: Context) {
        try {
            vibratePattern(context, longArrayOf(0, 120, 70, 160))
        } catch (_: Exception) {
        }
    }

    private fun vibratePattern(context: Context, timings: LongArray) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
        } else {
            @Suppress("DEPRECATION")
            val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(timings, -1)
            }
        }
    }
}
