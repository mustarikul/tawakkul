package com.tawakkul.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object WidgetScheduler {
    private const val REQ_BOUNDARY = 9001

    fun refreshAllAndSchedule(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val qtIds = manager.getAppWidgetIds(ComponentName(context, QuickTrackerWidgetProvider::class.java))
        if (qtIds.isNotEmpty()) QuickTrackerWidgetProvider().onUpdate(context, manager, qtIds)

        val cdIds = manager.getAppWidgetIds(ComponentName(context, CountdownWidgetProvider::class.java))
        if (cdIds.isNotEmpty()) CountdownWidgetProvider().onUpdate(context, manager, cdIds)

        val ttIds = manager.getAppWidgetIds(ComponentName(context, TimetableWidgetProvider::class.java))
        if (ttIds.isNotEmpty()) TimetableWidgetProvider().onUpdate(context, manager, ttIds)

        val qbIds = manager.getAppWidgetIds(ComponentName(context, QiblaCompactWidgetProvider::class.java))
        if (qbIds.isNotEmpty()) QiblaCompactWidgetProvider().onUpdate(context, manager, qbIds)

        if (qtIds.isNotEmpty() || cdIds.isNotEmpty() || ttIds.isNotEmpty() || qbIds.isNotEmpty()) {
            scheduleNext(context)
        }
    }

    fun scheduleNext(context: Context) {
        try {
            val state = loadWidgetState(context)
            val nowMs = System.currentTimeMillis()
            val boundaryMs = PrayerEngine.nextBoundaryMs(nowMs, state.schedule)
            // Refresh wavy bar & percentage every 5 min OR at the exact prayer/prohibited boundary, whichever comes first
            val nextRefreshMs = minOf(boundaryMs, nowMs + 5 * 60_000L).coerceAtLeast(nowMs + 30_000L)

            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, WidgetBoundaryReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                REQ_BOUNDARY,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarm.setAndAllowWhileIdle(AlarmManager.RTC, nextRefreshMs, pi)
        } catch (_: Exception) {
        }
    }
}

private data class WidgetState(
    val schedule: DailySchedule,
    val active: ActiveWaqtState,
    val colors: ColorScheme,
    val status: SemanticStatusColors,
    val isDark: Boolean,
    val langBn: Boolean,
    val lat: Double,
    val lng: Double
)

private fun loadWidgetState(context: Context): WidgetState {
    val prefs = context.getSharedPreferences(QuickTrackerWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
    val nowMs = System.currentTimeMillis()
    val lat = prefs.getFloat("lat", 23.8103f).toDouble()
    val lng = prefs.getFloat("lng", 90.4125f).toDouble()
    val calcMethod = runCatching {
        CalcMethod.valueOf(prefs.getString("calc_method", "KARACHI") ?: "KARACHI")
    }.getOrDefault(CalcMethod.KARACHI)
    val madhab = runCatching {
        Madhab.valueOf(prefs.getString("madhab", "HANAFI") ?: "HANAFI")
    }.getOrDefault(Madhab.HANAFI)
    val langBn = prefs.getBoolean("lang_bn", false)

    val tzHours = TimeZone.getDefault().getOffset(nowMs) / 3_600_000.0
    val schedule = PrayerEngine.calculate(nowMs, lat, lng, tzHours, calcMethod, madhab)
    val active = PrayerEngine.activeState(nowMs, schedule)

    val themeMode = runCatching {
        ThemeMode.valueOf(prefs.getString("theme_mode", "SYSTEM") ?: "SYSTEM")
    }.getOrDefault(ThemeMode.SYSTEM)
    val colorSource = runCatching {
        ColorSource.valueOf(prefs.getString("color_source", "PRAYER_TIME") ?: "PRAYER_TIME")
    }.getOrDefault(ColorSource.PRAYER_TIME)
    val customPalette = runCatching {
        CustomPalette.valueOf(prefs.getString("custom_palette", "BRONZE_MOSQUE") ?: "BRONZE_MOSQUE")
    }.getOrDefault(CustomPalette.BRONZE_MOSQUE)

    val sysDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> sysDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val isProhibited = active.prohibited != null
    val phase = active.phase
    val scheme = resolveWidgetColors(
        colorSource = colorSource,
        customPalette = customPalette,
        prayerPhase = phase,
        isProhibited = isProhibited,
        isDark = isDark
    )
    return WidgetState(
        schedule = schedule,
        active = active,
        colors = scheme,
        status = statusColors(isDark),
        isDark = isDark,
        langBn = langBn,
        lat = lat,
        lng = lng
    )
}

private fun withAlpha(argb: Int, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
    return (a shl 24) or (argb and 0x00FFFFFF)
}

private fun openAppIntent(context: Context): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return PendingIntent.getActivity(
        context,
        100,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

private fun effectiveStatus(
    prefs: android.content.SharedPreferences,
    schedule: DailySchedule,
    nowMs: Long,
    waqt: WaqtId
): PrayerStatus? {
    val saved = prefs.getString("log_${schedule.dateKey}_${waqt.name}", null)
    val parsed = saved?.let { name -> PrayerStatus.entries.firstOrNull { it.displayEn == name } }
    return parsed ?: if (PrayerEngine.isWaqtEnded(waqt, nowMs, schedule)) PrayerStatus.MISSED else null
}

private fun waqtStartMs(schedule: DailySchedule, waqt: WaqtId): Long = when (waqt) {
    WaqtId.FAJR -> schedule.fajr
    WaqtId.DHUHR -> schedule.dhuhr
    WaqtId.ASR -> schedule.asr
    WaqtId.MAGHRIB -> schedule.maghrib
    WaqtId.ISHA -> schedule.isha
}

private object WidgetArt {

    fun wavyProgressBar(
        widthPx: Int,
        heightPx: Int,
        progress: Float,
        activeColor: Int,
        trackColor: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val p = progress.coerceIn(0f, 1f)
        val stroke = heightPx * 0.23f
        val pad = stroke / 2f + 3f
        val cy = heightPx / 2f
        val usableW = widthPx - pad * 2f
        val waveEndX = pad + usableW * p
        val gap = stroke * 1.45f
        val amp = (heightPx * 0.27f).coerceAtMost((heightPx - stroke) / 2f - 2f)
        val wavelength = heightPx * 2.1f

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = trackColor
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = activeColor
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // Draw flat inactive track after gap
        val trackStartX = if (p > 0.02f) (waveEndX + gap).coerceAtMost(widthPx - pad) else pad
        if (trackStartX < widthPx - pad) {
            canvas.drawLine(trackStartX, cy, widthPx - pad, cy, trackPaint)
        }

        // End stop indicator dot
        if (p < 0.96f) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = activeColor
                style = Paint.Style.FILL
            }
            canvas.drawCircle(widthPx - pad, cy, stroke * 0.42f, dotPaint)
        }

        // Pure uniform harmonic sine wave with rounded caps on both ends
        if (p > 0.02f && waveEndX > pad) {
            val path = Path()
            val span = waveEndX - pad
            val steps = (span / 3f).roundToInt().coerceAtLeast(16)
            for (i in 0..steps) {
                val x = pad + (span * i) / steps
                val angle = ((x - pad) / wavelength) * (2.0 * PI)
                val y = cy + (sin(angle) * amp).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, activePaint)
        }
        return bmp
    }

    fun scallopQiblaBadge(
        sizePx: Int,
        fillColor: Int,
        arrowColor: Int,
        bearingDeg: Float
    ): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val outerR = sizePx * 0.47f
        val innerR = sizePx * 0.39f
        val lobes = 10
        val midR = (outerR + innerR) / 2f
        val lobeAmp = (outerR - innerR) / 2f

        val scallopPath = Path()
        val samples = 120
        for (i in 0..samples) {
            val t = (i.toDouble() / samples) * 2.0 * PI
            val r = midR + sin(t * lobes) * lobeAmp
            val x = cx + (cos(t) * r).toFloat()
            val y = cy + (sin(t) * r).toFloat()
            if (i == 0) scallopPath.moveTo(x, y) else scallopPath.lineTo(x, y)
        }
        scallopPath.close()

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        canvas.drawPath(scallopPath, fillPaint)

        // Rotated crisp navigation arrow pointing to Qibla bearing
        canvas.save()
        canvas.rotate(bearingDeg, cx, cy)
        val arrowPath = Path().apply {
            moveTo(cx, cy - sizePx * 0.22f)
            lineTo(cx + sizePx * 0.14f, cy + sizePx * 0.16f)
            lineTo(cx, cy + sizePx * 0.08f)
            lineTo(cx - sizePx * 0.14f, cy + sizePx * 0.16f)
            close()
        }
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = arrowColor
            style = Paint.Style.FILL
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(arrowPath, arrowPaint)
        canvas.restore()
        return bmp
    }

    fun statusShapeBadge(
        sizePx: Int,
        status: PrayerStatus?,
        colors: SemanticStatusColors,
        fallbackBg: Int,
        fallbackFg: Int,
        fallbackLetter: String? = null
    ): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pad = sizePx * 0.06f
        val rect = RectF(pad, pad, sizePx - pad, sizePx - pad)

        val bg = when (status) {
            PrayerStatus.IN_TIME -> colors.inTime.toArgb()
            PrayerStatus.QAZA -> colors.qaza.toArgb()
            PrayerStatus.MISSED -> colors.missed.toArgb()
            null -> fallbackBg
        }
        val fg = when (status) {
            PrayerStatus.IN_TIME -> colors.onInTime.toArgb()
            PrayerStatus.QAZA -> colors.onQaza.toArgb()
            PrayerStatus.MISSED -> colors.onMissed.toArgb()
            null -> fallbackFg
        }

        val radius = when (status) {
            PrayerStatus.IN_TIME -> sizePx / 2f
            PrayerStatus.QAZA -> sizePx * 0.31f
            PrayerStatus.MISSED -> sizePx * 0.21f
            null -> sizePx / 2f
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bg
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        if (status != null) {
            drawStatusGlyph(canvas, sizePx / 2f, sizePx / 2f, sizePx * 0.25f, status, fg, sizePx * 0.105f)
        } else if (!fallbackLetter.isNullOrEmpty()) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fg
                textSize = sizePx * 0.44f
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }
            val fm = textPaint.fontMetrics
            val baseline = sizePx / 2f - (fm.ascent + fm.descent) / 2f
            canvas.drawText(fallbackLetter, sizePx / 2f, baseline, textPaint)
        } else {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(fg, 0.5f)
                style = Paint.Style.FILL
            }
            canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx * 0.12f, dotPaint)
        }
        return bmp
    }

    fun actionGlyph(sizePx: Int, status: PrayerStatus, fgColor: Int): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawStatusGlyph(canvas, sizePx / 2f, sizePx / 2f, sizePx * 0.35f, status, fgColor, sizePx * 0.13f)
        return bmp
    }

    fun dot(sizePx: Int, colorArgb: Int): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            style = Paint.Style.FILL
        }
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx * 0.44f, p)
        return bmp
    }

    private fun drawStatusGlyph(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        status: PrayerStatus,
        colorArgb: Int,
        strokeWidth: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        when (status) {
            PrayerStatus.IN_TIME -> {
                val path = Path().apply {
                    moveTo(cx - r * 0.85f, cy + r * 0.05f)
                    lineTo(cx - r * 0.22f, cy + r * 0.68f)
                    lineTo(cx + r * 0.90f, cy - r * 0.58f)
                }
                canvas.drawPath(path, paint)
            }
            PrayerStatus.QAZA -> {
                canvas.drawCircle(cx, cy, r * 0.88f, paint)
                canvas.drawLine(cx, cy - r * 0.48f, cx, cy + r * 0.05f, paint)
                canvas.drawLine(cx, cy + r * 0.05f, cx + r * 0.38f, cy + r * 0.30f, paint)
            }
            PrayerStatus.MISSED -> {
                val d = r * 0.68f
                canvas.drawLine(cx - d, cy - d, cx + d, cy + d, paint)
                canvas.drawLine(cx + d, cy - d, cx - d, cy + d, paint)
            }
        }
    }
}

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
                val waqtName = intent.getStringExtra(EXTRA_WAQT) ?: return
                val state = loadWidgetState(context)
                val waqtEnum = WaqtId.entries.firstOrNull { it.name == waqtName } ?: return
                if (!PrayerEngine.isWaqtStarted(waqtEnum, System.currentTimeMillis(), state.schedule)) {
                    return
                }
                prefs.edit()
                    .putString("log_${state.schedule.dateKey}_$waqtName", status)
                    .putString("status_$waqtName", status)
                    .apply()
                TawakkulBackup.saveSnapshot(context, prefs)
            }
            ACTION_SELECT_WAQT -> {
                val waqt = intent.getStringExtra(EXTRA_WAQT) ?: return
                prefs.edit().putString("widget_selected_waqt", waqt).apply()
            }
            else -> return
        }
        val manager = AppWidgetManager.getInstance(context)
        val trackerIds = manager.getAppWidgetIds(ComponentName(context, QuickTrackerWidgetProvider::class.java))
        onUpdate(context, manager, trackerIds)

        // Also keep Bento Timetable dots in sync immediately
        val timetableIds = manager.getAppWidgetIds(ComponentName(context, TimetableWidgetProvider::class.java))
        if (timetableIds.isNotEmpty()) {
            TimetableWidgetProvider().onUpdate(context, manager, timetableIds)
        }
    }

    private fun updateWidget(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val state = loadWidgetState(context)
        val c = state.colors
        val sc = state.status
        val nowMs = System.currentTimeMillis()
        val langBn = state.langBn

        val selectedName = prefs.getString("widget_selected_waqt", state.active.waqt.name) ?: state.active.waqt.name
        val selectedWaqt = WaqtId.entries.firstOrNull { it.name == selectedName } ?: state.active.waqt
        val selectedStatus = effectiveStatus(prefs, state.schedule, nowMs, selectedWaqt)

        val completedCount = WaqtId.entries.count { w ->
            val st = effectiveStatus(prefs, state.schedule, nowMs, w)
            st == PrayerStatus.IN_TIME || st == PrayerStatus.QAZA
        }

        val tileIds = listOf(
            R.id.qt_tile_0 to Triple(R.id.qt_tile_bg_0, R.id.qt_tile_lbl_0, R.id.qt_tile_badge_0),
            R.id.qt_tile_1 to Triple(R.id.qt_tile_bg_1, R.id.qt_tile_lbl_1, R.id.qt_tile_badge_1),
            R.id.qt_tile_2 to Triple(R.id.qt_tile_bg_2, R.id.qt_tile_lbl_2, R.id.qt_tile_badge_2),
            R.id.qt_tile_3 to Triple(R.id.qt_tile_bg_3, R.id.qt_tile_lbl_3, R.id.qt_tile_badge_3),
            R.id.qt_tile_4 to Triple(R.id.qt_tile_bg_4, R.id.qt_tile_lbl_4, R.id.qt_tile_badge_4)
        )

        val views = RemoteViews(context.packageName, R.layout.widget_quick_tracker).apply {
            setInt(R.id.qt_bg, "setColorFilter", c.surfaceContainerHighest.toArgb())
            setInt(R.id.qt_fraction_bg, "setColorFilter", c.surface.toArgb())

            val waqtTitle = PrayerEngine.waqtLabel(selectedWaqt, state.schedule.isFriday, langBn)
            val timeText = PrayerEngine.formatTimeLocalized(waqtStartMs(state.schedule, selectedWaqt), langBn)
            val selectedStarted = PrayerEngine.isWaqtStarted(selectedWaqt, nowMs, state.schedule)
            val statusText = when {
                !selectedStarted -> if (langBn) "এখনও শুরু হয়নি" else "Starts later"
                selectedStatus != null -> if (langBn) selectedStatus.displayBn else selectedStatus.displayEn
                else -> if (langBn) "অচিহ্নিত" else "Unmarked"
            }
            setTextViewText(R.id.qt_title, waqtTitle)
            setTextColor(R.id.qt_title, c.onSurface.toArgb())
            setTextViewText(R.id.qt_subtitle, "$timeText · $statusText")
            setTextColor(R.id.qt_subtitle, c.onSurfaceVariant.toArgb())

            val fractionText = if (langBn) {
                "${PrayerEngine.bnDigits(completedCount.toString())}/${PrayerEngine.bnDigits("5")}"
            } else {
                "$completedCount/5"
            }
            setTextViewText(R.id.qt_fraction, fractionText)
            setTextColor(R.id.qt_fraction, c.onSurface.toArgb())

            setImageViewBitmap(
                R.id.qt_header_badge,
                WidgetArt.statusShapeBadge(
                    sizePx = 88,
                    status = selectedStatus,
                    colors = sc,
                    fallbackBg = c.primaryContainer.toArgb(),
                    fallbackFg = c.onPrimaryContainer.toArgb(),
                    fallbackLetter = waqtTitle.take(1)
                )
            )

            WaqtId.entries.forEachIndexed { idx, waqt ->
                val (rootId, triple) = tileIds[idx]
                val (bgId, lblId, badgeId) = triple
                val isSelected = waqt == selectedWaqt
                val eff = effectiveStatus(prefs, state.schedule, nowMs, waqt)

                val shapeRes = when {
                    isSelected -> R.drawable.widget_shape_r16
                    idx == 0 -> R.drawable.widget_shape_tile_left
                    idx == WaqtId.entries.lastIndex -> R.drawable.widget_shape_tile_right
                    else -> R.drawable.widget_shape_r10
                }
                setImageViewResource(bgId, shapeRes)
                setInt(
                    bgId,
                    "setColorFilter",
                    (if (isSelected) c.primaryContainer else c.surfaceContainerLow).toArgb()
                )

                setTextViewText(lblId, PrayerEngine.waqtShortLabel(waqt, state.schedule.isFriday, langBn))
                setTextColor(
                    lblId,
                    (if (isSelected) c.onPrimaryContainer else c.onSurface).toArgb()
                )
                setImageViewBitmap(
                    badgeId,
                    WidgetArt.statusShapeBadge(
                        sizePx = 56,
                        status = eff,
                        colors = sc,
                        fallbackBg = c.surfaceContainerHighest.toArgb(),
                        fallbackFg = c.onSurfaceVariant.toArgb()
                    )
                )
                setOnClickPendingIntent(rootId, buildSelectIntent(context, waqt.name, 10 + idx))
            }

            // Connected 3-button semantic action group
            val actions = listOf(
                Triple(PrayerStatus.IN_TIME, R.id.btn_mark_in_time, Triple(R.id.act_bg_in_time, R.id.act_icon_in_time, R.id.act_lbl_in_time)),
                Triple(PrayerStatus.QAZA, R.id.btn_mark_qaza, Triple(R.id.act_bg_qaza, R.id.act_icon_qaza, R.id.act_lbl_qaza)),
                Triple(PrayerStatus.MISSED, R.id.btn_mark_missed, Triple(R.id.act_bg_missed, R.id.act_icon_missed, R.id.act_lbl_missed))
            )
            actions.forEachIndexed { idx, (st, btnId, refs) ->
                val (bgId, iconId, lblId) = refs
                val isActive = selectedStarted && selectedStatus == st
                val bgColor = when {
                    !selectedStarted -> withAlpha(c.surfaceContainerLow.toArgb(), 0.7f)
                    isActive -> statusSolid(st, state.isDark).toArgb()
                    else -> statusContainer(st, state.isDark).toArgb()
                }
                val fgColor = when {
                    !selectedStarted -> withAlpha(c.onSurfaceVariant.toArgb(), 0.45f)
                    isActive -> statusOnSolid(st, state.isDark).toArgb()
                    else -> statusOnContainer(st, state.isDark).toArgb()
                }
                val shapeRes = when {
                    isActive -> R.drawable.widget_shape_pill
                    idx == 0 -> R.drawable.widget_shape_act_left
                    idx == 2 -> R.drawable.widget_shape_act_right
                    else -> R.drawable.widget_shape_act_mid
                }
                setImageViewResource(bgId, shapeRes)
                setInt(bgId, "setColorFilter", bgColor)
                setImageViewBitmap(iconId, WidgetArt.actionGlyph(40, st, fgColor))
                setTextViewText(lblId, if (langBn) st.displayBn else st.displayEn)
                setTextColor(lblId, fgColor)
                if (selectedStarted) {
                    setOnClickPendingIntent(btnId, buildActionIntent(context, selectedWaqt.name, st.displayEn, 1 + idx))
                } else {
                    setOnClickPendingIntent(btnId, openAppIntent(context))
                }
            }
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
        val state = loadWidgetState(context)
        val c = state.colors
        val langBn = state.langBn
        val s = state.schedule
        val a = state.active
        val pctInt = (a.progress * 100f).roundToInt()

        val views = RemoteViews(context.packageName, R.layout.widget_countdown).apply {
            setInt(R.id.cd_bg, "setColorFilter", c.primaryContainer.toArgb())
            setOnClickPendingIntent(R.id.cd_bg, openAppIntent(context))

            setTextViewText(R.id.countdown_waqt_name, PrayerEngine.activePeriodLabel(a, s.isFriday, langBn))
            setTextColor(R.id.countdown_waqt_name, c.onPrimaryContainer.toArgb())

            val endsPrefix = if (langBn) "শেষ " else "Ends "
            setTextViewText(R.id.countdown_ends, endsPrefix + PrayerEngine.formatTimeLocalized(a.windowEnd, langBn))
            setTextColor(R.id.countdown_ends, withAlpha(c.onPrimaryContainer.toArgb(), 0.78f))

            setTextViewText(
                R.id.countdown_pct,
                if (langBn) "${PrayerEngine.bnDigits(pctInt.toString())}%" else "$pctInt%"
            )
            setTextColor(R.id.countdown_pct, withAlpha(c.onPrimaryContainer.toArgb(), 0.86f))

            // Live ticking Chronometer counts down every second directly in Pixel Launcher
            val targetBase = SystemClock.elapsedRealtime() + a.remainingMs.coerceAtLeast(0L)
            setChronometerCountDown(R.id.countdown_remaining, true)
            setChronometer(R.id.countdown_remaining, targetBase, null, true)
            setTextColor(R.id.countdown_remaining, c.onPrimaryContainer.toArgb())

            setImageViewBitmap(
                R.id.countdown_wave_img,
                WidgetArt.wavyProgressBar(
                    widthPx = 540,
                    heightPx = 46,
                    progress = a.progress,
                    activeColor = c.primary.toArgb(),
                    trackColor = withAlpha(c.onPrimaryContainer.toArgb(), 0.22f)
                )
            )

            setTextViewText(
                R.id.countdown_sunrise,
                (if (langBn) "সূর্যোদয় " else "Sunrise ") + PrayerEngine.formatTimeLocalized(s.sunrise, langBn)
            )
            setTextColor(R.id.countdown_sunrise, withAlpha(c.onPrimaryContainer.toArgb(), 0.84f))

            setTextViewText(
                R.id.countdown_iftar,
                (if (langBn) "ইফতার " else "Iftar ") + PrayerEngine.formatTimeLocalized(s.maghrib, langBn)
            )
            setTextColor(R.id.countdown_iftar, withAlpha(c.onPrimaryContainer.toArgb(), 0.84f))
        }
        ids.forEach { manager.updateAppWidget(it, views) }
        WidgetScheduler.scheduleNext(context)
    }
}

class TimetableWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val prefs = context.getSharedPreferences(QuickTrackerWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
        val state = loadWidgetState(context)
        val c = state.colors
        val nowMs = System.currentTimeMillis()
        val langBn = state.langBn
        val s = state.schedule
        val a = state.active
        val others = WaqtId.entries.filter { it != a.waqt }

        val cells = listOf(
            Triple(R.id.tt_card_bg_0, R.id.tt_name_0, R.id.tt_time_0) to R.id.tt_dot_0,
            Triple(R.id.tt_card_bg_1, R.id.tt_name_1, R.id.tt_time_1) to R.id.tt_dot_1,
            Triple(R.id.tt_card_bg_2, R.id.tt_name_2, R.id.tt_time_2) to R.id.tt_dot_2,
            Triple(R.id.tt_card_bg_3, R.id.tt_name_3, R.id.tt_time_3) to R.id.tt_dot_3
        )

        val views = RemoteViews(context.packageName, R.layout.widget_timetable).apply {
            setInt(R.id.tt_bg, "setColorFilter", c.surfaceContainerHighest.toArgb())
            setInt(R.id.tt_hero_bg, "setColorFilter", c.primary.toArgb())
            setOnClickPendingIntent(R.id.tt_bg, openAppIntent(context))
            setOnClickPendingIntent(R.id.tt_hero_bg, openAppIntent(context))

            setTextViewText(
                R.id.tt_active_tag,
                when {
                    a.prohibited != null -> if (langBn) "নিষিদ্ধ" else "Prohibited"
                    a.isNafl -> if (langBn) "ইশরাক ও চাশত" else "Ishraq & Duha"
                    else -> if (langBn) "চলমান" else "Active"
                }
            )
            setTextColor(R.id.tt_active_tag, withAlpha(c.onPrimary.toArgb(), 0.85f))

            val hijriStr = "${s.hijriDay} ${PrayerEngine.hijriMonthsEn[s.hijriMonth].take(6)}"
            setTextViewText(R.id.tt_hijri, if (langBn) PrayerEngine.bnDigits(hijriStr) else hijriStr)
            setTextColor(R.id.tt_hijri, withAlpha(c.onPrimary.toArgb(), 0.72f))

            setTextViewText(R.id.tt_active_name, PrayerEngine.activePeriodLabel(a, s.isFriday, langBn))
            setTextColor(R.id.tt_active_name, c.onPrimary.toArgb())

            setTextViewText(
                R.id.tt_active_time,
                if (a.prohibited != null || a.isNafl) {
                    (if (langBn) "শেষ " else "Ends ") + PrayerEngine.formatTimeLocalized(a.windowEnd, langBn)
                } else {
                    PrayerEngine.formatTimeLocalized(waqtStartMs(s, a.waqt), langBn)
                }
            )
            setTextColor(R.id.tt_active_time, withAlpha(c.onPrimary.toArgb(), 0.92f))

            others.take(4).forEachIndexed { idx, w ->
                val (triple, dotId) = cells[idx]
                val (bgId, nameId, timeId) = triple
                val eff = effectiveStatus(prefs, s, nowMs, w)
                setInt(bgId, "setColorFilter", c.surfaceContainerLow.toArgb())
                setTextViewText(nameId, PrayerEngine.waqtLabel(w, s.isFriday, langBn))
                setTextColor(nameId, c.onSurface.toArgb())
                setTextViewText(timeId, PrayerEngine.formatTimeLocalized(waqtStartMs(s, w), langBn))
                setTextColor(timeId, c.onSurfaceVariant.toArgb())
                val dotColor = eff?.let { statusSolid(it, state.isDark).toArgb() }
                    ?: withAlpha(c.onSurfaceVariant.toArgb(), 0.25f)
                setImageViewBitmap(dotId, WidgetArt.dot(24, dotColor))
            }
        }
        ids.forEach { manager.updateAppWidget(it, views) }
        WidgetScheduler.scheduleNext(context)
    }
}

class QiblaCompactWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val state = loadWidgetState(context)
        val c = state.colors
        val s = state.schedule
        val langBn = state.langBn
        val (bearing, _) = PrayerEngine.calculateQibla(state.lat, state.lng)

        val views = RemoteViews(context.packageName, R.layout.widget_qibla).apply {
            setInt(R.id.qb_bg, "setColorFilter", c.tertiaryContainer.toArgb())
            setOnClickPendingIntent(R.id.qb_bg, openAppIntent(context))

            setTextViewText(R.id.qb_label, if (langBn) "কিবলা" else "Qibla")
            setTextColor(R.id.qb_label, withAlpha(c.onTertiaryContainer.toArgb(), 0.78f))

            val deg = bearing.roundToInt().toString()
            setTextViewText(
                R.id.qibla_widget_deg,
                if (langBn) "${PrayerEngine.bnDigits(deg)}°" else "$deg°"
            )
            setTextColor(R.id.qibla_widget_deg, c.onTertiaryContainer.toArgb())

            val hijriStr = "${s.hijriDay} ${PrayerEngine.hijriMonthsEn[s.hijriMonth].take(6)}"
            setTextViewText(R.id.qibla_widget_date, if (langBn) PrayerEngine.bnDigits(hijriStr) else hijriStr)
            setTextColor(R.id.qibla_widget_date, withAlpha(c.onTertiaryContainer.toArgb(), 0.85f))

            setImageViewBitmap(
                R.id.qibla_scallop_img,
                WidgetArt.scallopQiblaBadge(
                    sizePx = 160,
                    fillColor = c.tertiary.toArgb(),
                    arrowColor = c.onTertiary.toArgb(),
                    bearingDeg = bearing.toFloat()
                )
            )
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }
}
