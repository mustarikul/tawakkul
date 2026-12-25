package com.tawakkul.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.TimeZone

class QuickTrackerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            updateWidget(context, manager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        when (intent.action) {
            ACTION_MARK_PRAYER -> {
                val status = intent.getStringExtra(EXTRA_STATUS) ?: return
                val waqt = intent.getStringExtra(EXTRA_WAQT) ?: return
                prefs.edit().putString("status_$waqt", status).apply()
            }
            ACTION_SELECT_WAQT -> {
                val waqt = intent.getStringExtra(EXTRA_WAQT) ?: return
                prefs.edit().putString("widget_selected_waqt", waqt).apply()
            }
            else -> return
        }
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, QuickTrackerWidgetProvider::class.java))
        onUpdate(context, manager, ids)
    }

    private fun updateWidget(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lat = prefs.getFloat("lat", 23.8103f).toDouble()
        val lng = prefs.getFloat("lng", 90.4125f).toDouble()
        val tz = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3_600_000.0
        val schedule = PrayerEngine.calculate(System.currentTimeMillis(), lat, lng, tz, CalcMethod.KARACHI, Madhab.HANAFI)
        val active = PrayerEngine.activeState(System.currentTimeMillis(), schedule)
        val selectedName = prefs.getString("widget_selected_waqt", active.waqt.name) ?: active.waqt.name
        val selectedWaqt = WaqtId.entries.firstOrNull { it.name == selectedName } ?: active.waqt
        val savedStatus = prefs.getString("status_${selectedWaqt.name}", null)

        val beadMap = listOf(
            WaqtId.FAJR to R.id.bead_fajr,
            WaqtId.DHUHR to R.id.bead_dhuhr,
            WaqtId.ASR to R.id.bead_asr,
            WaqtId.MAGHRIB to R.id.bead_maghrib,
            WaqtId.ISHA to R.id.bead_isha
        )

        val views = RemoteViews(context.packageName, R.layout.widget_quick_tracker).apply {
            val subtitle = savedStatus?.let { "${selectedWaqt.displayEn} · $it" } ?: selectedWaqt.displayEn
            setTextViewText(R.id.widget_waqt_title, subtitle)

            beadMap.forEachIndexed { idx, (waqt, viewId) ->
                val status = prefs.getString("status_${waqt.name}", null)
                val bgRes = when (status) {
                    "In Time" -> R.drawable.widget_bead_in_time
                    "Qaza" -> R.drawable.widget_bead_qaza
                    "Missed" -> R.drawable.widget_bead_missed
                    else -> R.drawable.widget_bead_pending
                }
                val textColor = if (status != null) 0xFFFFFFFF.toInt() else 0xFF241B14.toInt()
                setInt(viewId, "setBackgroundResource", bgRes)
                setTextColor(viewId, textColor)
                setOnClickPendingIntent(viewId, buildSelectIntent(context, waqt.name, 10 + idx))
            }

            setOnClickPendingIntent(R.id.btn_mark_in_time, buildActionIntent(context, selectedWaqt.name, "In Time", 1))
            setOnClickPendingIntent(R.id.btn_mark_qaza, buildActionIntent(context, selectedWaqt.name, "Qaza", 2))
            setOnClickPendingIntent(R.id.btn_mark_missed, buildActionIntent(context, selectedWaqt.name, "Missed", 3))
        }
        manager.updateAppWidget(appWidgetId, views)
    }

    private fun buildSelectIntent(context: Context, waqt: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, QuickTrackerWidgetProvider::class.java).apply {
            action = ACTION_SELECT_WAQT
            putExtra(EXTRA_WAQT, waqt)
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildActionIntent(context: Context, waqt: String, status: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, QuickTrackerWidgetProvider::class.java).apply {
            action = ACTION_MARK_PRAYER
            putExtra(EXTRA_WAQT, waqt)
            putExtra(EXTRA_STATUS, status)
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_MARK_PRAYER = "com.tawakkul.app.ACTION_MARK_PRAYER"
        const val ACTION_SELECT_WAQT = "com.tawakkul.app.ACTION_SELECT_WAQT"
        const val EXTRA_STATUS = "status"
        const val EXTRA_WAQT = "waqt"
        const val PREFS_NAME = "tawakkul_prefs"
    }
}

class CountdownWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val tz = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3_600_000.0
        val schedule = PrayerEngine.calculate(System.currentTimeMillis(), 23.8103, 90.4125, tz, CalcMethod.KARACHI, Madhab.HANAFI)
        val active = PrayerEngine.activeState(System.currentTimeMillis(), schedule)
        val views = RemoteViews(context.packageName, R.layout.widget_countdown).apply {
            setTextViewText(R.id.countdown_waqt_name, active.waqt.displayEn)
            setTextViewText(R.id.countdown_remaining, PrayerEngine.formatHms(active.remainingMs))
            setProgressBar(R.id.countdown_progress, 100, (active.progress * 100).toInt(), false)
            setTextViewText(
                R.id.countdown_footer,
                "Sunrise ${PrayerEngine.formatTime(schedule.sunrise)} · Iftar ${PrayerEngine.formatTime(schedule.maghrib)}"
            )
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }
}

class TimetableWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val tz = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3_600_000.0
        val s = PrayerEngine.calculate(System.currentTimeMillis(), 23.8103, 90.4125, tz, CalcMethod.KARACHI, Madhab.HANAFI)
        val rows = buildString {
            appendLine("Fajr     ${PrayerEngine.formatTime(s.fajr)}")
            appendLine("Dhuhr    ${PrayerEngine.formatTime(s.dhuhr)}")
            appendLine("Asr      ${PrayerEngine.formatTime(s.asr)}")
            appendLine("Maghrib  ${PrayerEngine.formatTime(s.maghrib)}")
            append("Isha     ${PrayerEngine.formatTime(s.isha)}")
        }
        val views = RemoteViews(context.packageName, R.layout.widget_timetable).apply {
            setTextViewText(
                R.id.timetable_header,
                "Tawakkul · ${s.hijriDay} ${PrayerEngine.hijriMonthsEn[s.hijriMonth]}"
            )
            setTextViewText(R.id.timetable_rows, rows)
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }
}

class QiblaCompactWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val tz = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3_600_000.0
        val s = PrayerEngine.calculate(System.currentTimeMillis(), 23.8103, 90.4125, tz, CalcMethod.KARACHI, Madhab.HANAFI)
        val (bearing, _) = PrayerEngine.calculateQibla(23.8103, 90.4125)
        val views = RemoteViews(context.packageName, R.layout.widget_qibla).apply {
            setTextViewText(R.id.qibla_widget_deg, "${bearing.toInt()}°")
            setTextViewText(
                R.id.qibla_widget_date,
                "${s.hijriDay} ${PrayerEngine.hijriMonthsEn[s.hijriMonth].take(5)}"
            )
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }
}
