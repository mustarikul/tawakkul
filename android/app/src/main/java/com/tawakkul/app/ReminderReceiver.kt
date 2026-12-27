package com.tawakkul.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences(QuickTrackerWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(WaqtReminderService.PREF_REMINDER_ENABLED, false)) {
            return
        }
        val waqtName = intent.getStringExtra(EXTRA_WAQT_NAME) ?: "Prayer"
        val minutesBefore = intent.getIntExtra(EXTRA_MINUTES_BEFORE, 15)
        val alertMode = intent.getStringExtra(EXTRA_ALERT_MODE) ?: prefs.getString("alert_mode", "sound") ?: "sound"
        val toneId = intent.getStringExtra(EXTRA_TONE_ID) ?: prefs.getString("notif_tone", "chime") ?: "chime"
        val respectRinger = intent.getBooleanExtra(EXTRA_RESPECT_RINGER, prefs.getBoolean("respect_ringer", true))
        val langBn = prefs.getBoolean("lang_bn", false)

        val title = if (langBn) {
            "$waqtName শেষ হতে ${PrayerEngine.bnDigits(minutesBefore.toString())} মিনিট বাকি"
        } else {
            "$waqtName ending in $minutesBefore min"
        }
        val body = if (langBn) {
            "সময় শেষ হওয়ার আগে নামাজ আদায় করুন।"
        } else {
            "Take a quiet moment to complete your prayer."
        }

        NotificationTonePlayer.playTone(context, toneId, alertMode, respectRinger)
        NotificationTonePlayer.postSystemNotification(
            context = context,
            title = title,
            body = body,
            notificationId = waqtName.hashCode()
        )
        ReminderScheduler.sync(context)
    }

    companion object {
        const val EXTRA_WAQT_NAME = "waqt_name"
        const val EXTRA_MINUTES_BEFORE = "minutes_before"
        const val EXTRA_ALERT_MODE = "alert_mode"
        const val EXTRA_TONE_ID = "tone_id"
        const val EXTRA_RESPECT_RINGER = "respect_ringer"
    }
}

class WidgetBoundaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WidgetScheduler.refreshAllAndSchedule(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> {
                WidgetScheduler.refreshAllAndSchedule(context)
                ReminderScheduler.sync(context)
            }
        }
    }
}
