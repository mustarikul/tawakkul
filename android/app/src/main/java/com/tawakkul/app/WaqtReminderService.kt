package com.tawakkul.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.TimeZone

/**
 * Optional foreground background service that stays active ONLY when the user
 * enables waqt-end reminders, guaranteeing timely notifications even under
 * aggressive Android battery optimization.
 */
class WaqtReminderService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = getSharedPreferences(QuickTrackerWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(PREF_REMINDER_ENABLED, false)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildOngoingNotification(this, prefs)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    ONGOING_NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(ONGOING_NOTIF_ID, notification)
            }
        } catch (_: Exception) {
            // Gracefully stop if system blocks background FGS launch
            stopSelf()
            return START_NOT_STICKY
        }

        ReminderScheduler.scheduleNextAlarmOnly(this)
        return START_STICKY
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        super.onDestroy()
    }

    companion object {
        const val PREF_REMINDER_ENABLED = "reminder_enabled"
        const val CHANNEL_ID = "tawakkul_bg_service_v1"
        const val ONGOING_NOTIF_ID = 4100

        private fun buildOngoingNotification(
            context: Context,
            prefs: android.content.SharedPreferences
        ): Notification {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val langBn = prefs.getBoolean("lang_bn", false)
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    if (langBn) "ব্যাকগ্রাউন্ড রিমাইন্ডার সেবা" else "Background Reminder Service",
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    description = if (langBn) {
                        "ওয়াক্ত শেষ হওয়ার রিমাইন্ডার নিশ্চিত করতে নীরবে সক্রিয় থাকে।"
                    } else {
                        "Stays quietly active so waqt-end reminders arrive on time."
                    }
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                }
                nm.createNotificationChannel(channel)
            }

            val langBn = prefs.getBoolean("lang_bn", false)
            val nowMs = System.currentTimeMillis()
            val lat = prefs.getFloat("lat", 23.8103f).toDouble()
            val lng = prefs.getFloat("lng", 90.4125f).toDouble()
            val method = runCatching {
                CalcMethod.valueOf(prefs.getString("calc_method", "KARACHI") ?: "KARACHI")
            }.getOrDefault(CalcMethod.KARACHI)
            val madhab = runCatching {
                Madhab.valueOf(prefs.getString("madhab", "HANAFI") ?: "HANAFI")
            }.getOrDefault(Madhab.HANAFI)
            val remMin = prefs.getInt("rem_min", 15)

            val tzHours = TimeZone.getDefault().getOffset(nowMs) / 3_600_000.0
            val schedule = PrayerEngine.calculate(nowMs, lat, lng, tzHours, method, madhab)
            val active = PrayerEngine.activeState(nowMs, schedule)
            val next = ReminderScheduler.findNextReminder(nowMs, schedule, remMin, langBn)

            val title = if (langBn) {
                "${PrayerEngine.activePeriodLabel(active, schedule.isFriday, true)} · রিমাইন্ডার চালু"
            } else {
                "${PrayerEngine.activePeriodLabel(active, schedule.isFriday, false)} · Reminders active"
            }
            val body = if (next != null) {
                val timeStr = PrayerEngine.formatTimeLocalized(next.triggerAtMs, langBn)
                if (langBn) {
                    "পরবর্তী: ${next.waqtLabel} রিমাইন্ডার $timeStr-এ"
                } else {
                    "Next: ${next.waqtLabel} alert at $timeStr"
                }
            } else {
                if (langBn) "রিমাইন্ডার নির্ধারিত আছে" else "Waiting for the next prayer window"
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                ONGOING_NOTIF_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(title)
                .setContentText(body)
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setContentIntent(pi)
                .build()
        }
    }
}

object ReminderScheduler {
    private const val REQ_REMINDER = 9101

    data class NextReminder(val waqtLabel: String, val triggerAtMs: Long)

    fun findNextReminder(
        nowMs: Long,
        schedule: DailySchedule,
        minutesBefore: Int,
        langBn: Boolean
    ): NextReminder? {
        val offsetMs = minutesBefore.coerceAtLeast(1) * 60_000L
        val windows = listOf(
            WaqtId.FAJR to schedule.sunrise,
            WaqtId.DHUHR to schedule.asr,
            WaqtId.ASR to schedule.sunsetStart,
            WaqtId.MAGHRIB to schedule.isha,
            WaqtId.ISHA to schedule.nextFajr
        )
        for ((waqt, endMs) in windows) {
            val trigger = endMs - offsetMs
            if (trigger > nowMs + 5_000L) {
                return NextReminder(
                    waqtLabel = PrayerEngine.waqtLabel(waqt, schedule.isFriday, langBn),
                    triggerAtMs = trigger
                )
            }
        }
        // Fallback: tomorrow's Fajr end (approx +24h sunrise)
        val tomorrowTrigger = (schedule.sunrise + 24 * 60 * 60_000L) - offsetMs
        return NextReminder(
            waqtLabel = PrayerEngine.waqtLabel(WaqtId.FAJR, schedule.isFriday, langBn),
            triggerAtMs = tomorrowTrigger
        )
    }

    fun sync(context: Context) {
        val prefs = context.getSharedPreferences(QuickTrackerWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(WaqtReminderService.PREF_REMINDER_ENABLED, false)
        if (!enabled) {
            cancelAlarm(context)
            runCatching { context.stopService(Intent(context, WaqtReminderService::class.java)) }
            return
        }

        scheduleNextAlarmOnly(context)
        try {
            ContextCompat.startForegroundService(context, Intent(context, WaqtReminderService::class.java))
        } catch (_: Exception) {
            // AlarmManager remains scheduled even if foreground launch is temporarily deferred by OS
        }
    }

    fun scheduleNextAlarmOnly(context: Context) {
        val prefs = context.getSharedPreferences(QuickTrackerWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(WaqtReminderService.PREF_REMINDER_ENABLED, false)) {
            cancelAlarm(context)
            return
        }

        val nowMs = System.currentTimeMillis()
        val lat = prefs.getFloat("lat", 23.8103f).toDouble()
        val lng = prefs.getFloat("lng", 90.4125f).toDouble()
        val method = runCatching {
            CalcMethod.valueOf(prefs.getString("calc_method", "KARACHI") ?: "KARACHI")
        }.getOrDefault(CalcMethod.KARACHI)
        val madhab = runCatching {
            Madhab.valueOf(prefs.getString("madhab", "HANAFI") ?: "HANAFI")
        }.getOrDefault(Madhab.HANAFI)
        val langBn = prefs.getBoolean("lang_bn", false)
        val remMin = prefs.getInt("rem_min", 15)
        val alertMode = prefs.getString("alert_mode", "sound") ?: "sound"
        val toneId = prefs.getString("notif_tone", "chime") ?: "chime"
        val respectRinger = prefs.getBoolean("respect_ringer", true)

        val tzHours = TimeZone.getDefault().getOffset(nowMs) / 3_600_000.0
        val schedule = PrayerEngine.calculate(nowMs, lat, lng, tzHours, method, madhab)
        val next = findNextReminder(nowMs, schedule, remMin, langBn) ?: return

        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_WAQT_NAME, next.waqtLabel)
            putExtra(ReminderReceiver.EXTRA_MINUTES_BEFORE, remMin)
            putExtra(ReminderReceiver.EXTRA_ALERT_MODE, alertMode)
            putExtra(ReminderReceiver.EXTRA_TONE_ID, toneId)
            putExtra(ReminderReceiver.EXTRA_RESPECT_RINGER, respectRinger)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_REMINDER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarm.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAtMs, pi)
            } else {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAtMs, pi)
            }
        } catch (_: Exception) {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAtMs, pi)
        }
    }

    fun cancelAlarm(context: Context) {
        try {
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                context,
                REQ_REMINDER,
                Intent(context, ReminderReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarm.cancel(pi)
        } catch (_: Exception) {
        }
    }
}
