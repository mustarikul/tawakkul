package com.tawakkul.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val waqtName = intent.getStringExtra(EXTRA_WAQT_NAME) ?: "Prayer"
        val minutesBefore = intent.getIntExtra(EXTRA_MINUTES_BEFORE, 15)
        val alertMode = intent.getStringExtra(EXTRA_ALERT_MODE) ?: "sound"
        val respectRinger = intent.getBooleanExtra(EXTRA_RESPECT_RINGER, true)

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val ringerMode = audioManager.ringerMode

        val effectiveMode = if (respectRinger) {
            when (ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> "silent"
                AudioManager.RINGER_MODE_VIBRATE -> if (alertMode == "silent") "silent" else "vibrate"
                else -> alertMode
            }
        } else {
            alertMode
        }

        when (effectiveMode) {
            "sound" -> playTakbir(context)
            "vibrate" -> vibratePulse(context)
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "tawakkul_waqt_reminders"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                context.getString(R.string.channel_reminders),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(null, null) // Handled explicitly above to honor ringer mode
            }
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("$waqtName ending in $minutesBefore min")
            .setContentText("Allahu Akbar — remember to complete your prayer.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        manager.notify(waqtName.hashCode(), notification)
    }

    private fun playTakbir(context: Context) {
        try {
            // Optional bundled imam Takbir recording: res/raw/allahu_akbar_imam.wav or .mp3
            val rawId = context.resources.getIdentifier("allahu_akbar_imam", "raw", context.packageName)
            if (rawId != 0) {
                val player = MediaPlayer.create(context, rawId)
                player?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                player?.setOnCompletionListener { it.release() }
                player?.start()
            } else {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(context, uri)
                ringtone?.play()
            }
        } catch (_: Exception) {
            vibratePulse(context)
        }
    }

    private fun vibratePulse(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 180), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 180), -1))
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        const val EXTRA_WAQT_NAME = "waqt_name"
        const val EXTRA_MINUTES_BEFORE = "minutes_before"
        const val EXTRA_ALERT_MODE = "alert_mode"
        const val EXTRA_RESPECT_RINGER = "respect_ringer"
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            // Re-sync widgets on reboot
            val updateIntent = Intent(context, QuickTrackerWidgetProvider::class.java).apply {
                action = "android.appwidget.action.APPWIDGET_UPDATE"
            }
            context.sendBroadcast(updateIntent)
        }
    }
}
