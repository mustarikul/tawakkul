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
import android.graphics.Typeface
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
    val cityName: String,
    val lat: Double,
    val lng: Double
)

private fun loadWidgetState(context: Context): WidgetState {
    val prefs = context.getSharedPreferences(QuickTrackerWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
    val nowMs = System.currentTimeMillis()
    val cityName = prefs.getString("city_name", "Dhaka") ?: "Dhaka"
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
        cityName = cityName,
        lat = lat,
        lng = lng
    )
}

private object WidgetFonts {
    fun display(context: Context, langBn: Boolean): Typeface = runCatching {
        ResourcesCompat.getFont(
            context,
            if (langBn) R.font.noto_sans_bengali_bold else R.font.bricolage_grotesque_extrabold
        )
    }.getOrNull() ?: Typeface.create("sans-serif", Typeface.BOLD)

    fun displayBold(context: Context, langBn: Boolean): Typeface = runCatching {
        ResourcesCompat.getFont(
            context,
            if (langBn) R.font.noto_sans_bengali_bold else R.font.bricolage_grotesque_bold
        )
    }.getOrNull() ?: Typeface.create("sans-serif", Typeface.BOLD)

    fun bodyBold(context: Context, langBn: Boolean): Typeface = runCatching {
        ResourcesCompat.getFont(
            context,
            if (langBn) R.font.noto_sans_bengali_semibold else R.font.plus_jakarta_sans_bold
        )
    }.getOrNull() ?: Typeface.create("sans-serif", Typeface.BOLD)

    fun bodyExtraBold(context: Context, langBn: Boolean): Typeface = runCatching {
        ResourcesCompat.getFont(
            context,
            if (langBn) R.font.noto_sans_bengali_bold else R.font.plus_jakarta_sans_extrabold
        )
    }.getOrNull() ?: Typeface.create("sans-serif", Typeface.BOLD)
}

private fun compactTimeLabel(ms: Long, langBn: Boolean): String {
    val fmt = SimpleDateFormat("h:mm", Locale.US).format(Date(ms))
    val amPm = SimpleDateFormat("a", Locale.US).format(Date(ms))
    val suffix = if (amPm.startsWith("A", ignoreCase = true)) {
        if (langBn) " সকাল" else "a"
    } else {
        if (langBn) " বি" else "p"
    }
    return if (langBn) PrayerEngine.bnDigits(fmt) + suffix else fmt + suffix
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

    fun textBitmap(
        text: String,
        tf: Typeface,
        sizePx: Float,
        colorArgb: Int,
        letterSpacing: Float = -0.01f,
        maxWidthPx: Int = 900,
        heightPx: Int = (sizePx * 1.38f).roundToInt()
    ): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = colorArgb
            textSize = sizePx
            typeface = tf
            this.letterSpacing = letterSpacing
            fontFeatureSettings = "tnum"
        }
        val measured = paint.measureText(text)
        val w = (measured + 8f).roundToInt().coerceIn(8, maxWidthPx)
        val h = heightPx.coerceAtLeast(16)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fm = paint.fontMetrics
        val baseline = h / 2f - (fm.ascent + fm.descent) / 2f
        val drawText = if (measured + 8f > maxWidthPx) {
            android.text.TextUtils.ellipsize(
                text,
                android.text.TextPaint(paint),
                (maxWidthPx - 10f).coerceAtLeast(16f),
                android.text.TextUtils.TruncateAt.END
            ).toString()
        } else {
            text
        }
        canvas.drawText(drawText, 2f, baseline, paint)
        return bmp
    }

    fun pillLabelBitmap(
        text: String,
        tf: Typeface,
        sizePx: Float,
        bgColor: Int,
        fgColor: Int,
        padH: Float = 20f,
        heightPx: Int = 46
    ): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = fgColor
            textSize = sizePx
            typeface = tf
            letterSpacing = 0.04f
            textAlign = Paint.Align.CENTER
            fontFeatureSettings = "tnum"
        }
        val tw = paint.measureText(text)
        val w = (tw + padH * 2f).roundToInt().coerceAtLeast(heightPx)
        val bmp = Bitmap.createBitmap(w, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        val rect = RectF(0f, 0f, w.toFloat(), heightPx.toFloat())
        canvas.drawRoundRect(rect, heightPx / 2f, heightPx / 2f, bgPaint)
        val fm = paint.fontMetrics
        val baseline = heightPx / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, w / 2f, baseline, paint)
        return bmp
    }

    fun pillProgressTrack(
        widthPx: Int,
        heightPx: Int,
        progress: Float,
        activeColor: Int,
        trackColor: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val p = progress.coerceIn(0.03f, 1f)
        val r = heightPx / 2f
        val barTop = heightPx * 0.16f
        val barBottom = heightPx - barTop
        val barR = (barBottom - barTop) / 2f

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = trackColor
            style = Paint.Style.FILL
        }
        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = activeColor
            style = Paint.Style.FILL
        }

        val activeW = (widthPx * p).coerceAtLeast(barR * 2f + 2f).coerceAtMost(widthPx.toFloat())
        val gap = if (p < 0.94f) heightPx * 0.55f else 0f
        val trackStart = (activeW + gap).coerceAtMost(widthPx.toFloat())

        if (trackStart + barR < widthPx) {
            canvas.drawRoundRect(RectF(trackStart, barTop, widthPx.toFloat(), barBottom), barR, barR, trackPaint)
        }
        canvas.drawRoundRect(RectF(0f, barTop, activeW, barBottom), barR, barR, activePaint)

        // Subtle end stop dot for Material 3 Expressive finish
        if (p < 0.92f) {
            canvas.drawCircle(widthPx - r * 0.55f, heightPx / 2f, barR * 0.65f, activePaint)
        }
        return bmp
    }

    fun periodGlyphBadge(
        sizePx: Int,
        isDay: Boolean,
        isProhibited: Boolean,
        isNafl: Boolean,
        bgColor: Int,
        fgColor: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val pad = sizePx * 0.04f
        val rect = RectF(pad, pad, sizePx - pad, sizePx - pad)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        val corner = when {
            isProhibited -> sizePx * 0.28f
            isNafl -> sizePx * 0.34f
            else -> sizePx / 2f
        }
        canvas.drawRoundRect(rect, corner, corner, bgPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.075f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            style = Paint.Style.FILL
        }

        when {
            isProhibited -> {
                // Clean alert diamond/slash circle representing prohibited time
                val r = sizePx * 0.23f
                canvas.drawCircle(cx, cy, r, strokePaint)
                val d = r * 0.70f
                canvas.drawLine(cx - d, cy + d, cx + d, cy - d, strokePaint)
            }
            isNafl -> {
                // Crisp 4-point expressive star representing Nafl period
                val outer = sizePx * 0.26f
                val inner = sizePx * 0.09f
                val star = Path().apply {
                    moveTo(cx, cy - outer)
                    lineTo(cx + inner, cy - inner)
                    lineTo(cx + outer, cy)
                    lineTo(cx + inner, cy + inner)
                    lineTo(cx, cy + outer)
                    lineTo(cx - inner, cy + inner)
                    lineTo(cx - outer, cy)
                    lineTo(cx - inner, cy - inner)
                    close()
                }
                canvas.drawPath(star, fillPaint)
            }
            isDay -> {
                // Crisp sun circle + 8 minimal rays
                val core = sizePx * 0.135f
                canvas.drawCircle(cx, cy, core, fillPaint)
                val rIn = sizePx * 0.22f
                val rOut = sizePx * 0.29f
                for (i in 0 until 8) {
                    val ang = i * (PI / 4.0)
                    canvas.drawLine(
                        cx + (cos(ang) * rIn).toFloat(),
                        cy + (sin(ang) * rIn).toFloat(),
                        cx + (cos(ang) * rOut).toFloat(),
                        cy + (sin(ang) * rOut).toFloat(),
                        strokePaint
                    )
                }
            }
            else -> {
                // Clean crescent moon using geometric overlay
                val layer = canvas.saveLayer(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), null)
                canvas.drawCircle(cx, cy, sizePx * 0.23f, fillPaint)
                val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
                }
                canvas.drawCircle(cx + sizePx * 0.095f, cy - sizePx * 0.08f, sizePx * 0.19f, cutPaint)
                canvas.restoreToCount(layer)
            }
        }
        return bmp
    }

    fun qiblaCompassDisc(
        sizePx: Int,
        bgColor: Int,
        ringColor: Int,
        northColor: Int,
        pointerColor: Int,
        textColor: Int,
        subBgColor: Int,
        subTextColor: Int,
        bearingDeg: Float,
        degText: String,
        subText: String,
        displayFont: Typeface,
        bodyFont: Typeface
    ): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sizePx / 2f
        val cy = sizePx / 2f

        // 12-lobe expressive scalloped medallion filling the 2x2 square harmoniously
        val outerR = sizePx * 0.485f
        val innerR = sizePx * 0.435f
        val midR = (outerR + innerR) / 2f
        val lobeAmp = (outerR - innerR) / 2f
        val scallop = Path()
        val samples = 180
        for (i in 0..samples) {
            val t = (i.toDouble() / samples) * 2.0 * PI
            val r = midR + cos(t * 12.0) * lobeAmp
            val x = cx + (cos(t) * r).toFloat()
            val y = cy + (sin(t) * r).toFloat()
            if (i == 0) scallop.moveTo(x, y) else scallop.lineTo(x, y)
        }
        scallop.close()
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        canvas.drawPath(scallop, bgPaint)

        // Delicate inner dial ring + 24 minimal compass ticks
        val dialR = sizePx * 0.345f
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ringColor
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.008f
        }
        canvas.drawCircle(cx, cy, dialR, ringPaint)

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ringColor
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 24) {
            if (i == 0) continue // Reserved for crisp North pip
            val ang = Math.toRadians(i * 15.0 - 90.0)
            val isCardinal = i % 6 == 0
            val len = if (isCardinal) sizePx * 0.042f else sizePx * 0.022f
            tickPaint.strokeWidth = if (isCardinal) sizePx * 0.011f else sizePx * 0.006f
            canvas.drawLine(
                cx + (cos(ang) * (dialR - len)).toFloat(),
                cy + (sin(ang) * (dialR - len)).toFloat(),
                cx + (cos(ang) * dialR).toFloat(),
                cy + (sin(ang) * dialR).toFloat(),
                tickPaint
            )
        }

        // North marker pip at 12 o'clock
        val northPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = northColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy - dialR, sizePx * 0.022f, northPaint)

        // Orbiting Qibla pointer arrow aligned precisely to bearingDeg
        canvas.save()
        canvas.rotate(bearingDeg, cx, cy)
        val tipY = cy - sizePx * 0.405f
        val baseY = cy - sizePx * 0.285f
        val arrow = Path().apply {
            moveTo(cx, tipY)
            lineTo(cx + sizePx * 0.052f, baseY)
            lineTo(cx, baseY - sizePx * 0.026f)
            lineTo(cx - sizePx * 0.052f, baseY)
            close()
        }
        val ptrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pointerColor
            style = Paint.Style.FILL
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(arrow, ptrPaint)
        canvas.restore()

        // Centered expressive degree numeral
        val degPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = textColor
            textSize = sizePx * 0.23f
            typeface = displayFont
            textAlign = Paint.Align.CENTER
            letterSpacing = -0.03f
            fontFeatureSettings = "tnum"
        }
        val degFm = degPaint.fontMetrics
        val degBaseline = cy - sizePx * 0.045f - (degFm.ascent + degFm.descent) / 2f
        canvas.drawText(degText, cx + sizePx * 0.02f, degBaseline, degPaint)

        // Bottom pill capsule with city / location
        val label = subText.uppercase(Locale.getDefault()).take(12)
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = subTextColor
            textSize = sizePx * 0.072f
            typeface = bodyFont
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.05f
        }
        val subW = subPaint.measureText(label)
        val pillW = (subW + sizePx * 0.11f).coerceIn(sizePx * 0.30f, sizePx * 0.62f)
        val pillH = sizePx * 0.135f
        val pillTop = cy + sizePx * 0.105f
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subBgColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(
            RectF(cx - pillW / 2f, pillTop, cx + pillW / 2f, pillTop + pillH),
            pillH / 2f,
            pillH / 2f,
            pillBg
        )
        val subFm = subPaint.fontMetrics
        val subBaseline = pillTop + pillH / 2f - (subFm.ascent + subFm.descent) / 2f
        canvas.drawText(label, cx, subBaseline, subPaint)

        return bmp
    }

    fun timetableSlotArt(
        widthPx: Int,
        heightPx: Int,
        label: String,
        timeText: String,
        labelColor: Int,
        timeColor: Int,
        dotColor: Int,
        displayFont: Typeface,
        bodyFont: Typeface
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = widthPx / 2f

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = labelColor
            textSize = heightPx * 0.255f
            typeface = displayFont
            textAlign = Paint.Align.CENTER
            letterSpacing = -0.01f
        }
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = timeColor
            textSize = heightPx * 0.245f
            typeface = bodyFont
            textAlign = Paint.Align.CENTER
            letterSpacing = -0.02f
            fontFeatureSettings = "tnum"
        }

        val lFm = labelPaint.fontMetrics
        val tFm = timePaint.fontMetrics
        val lBaseline = heightPx * 0.28f - (lFm.ascent + lFm.descent) / 2f
        val tBaseline = heightPx * 0.59f - (tFm.ascent + tFm.descent) / 2f

        canvas.drawText(label, cx, lBaseline, labelPaint)
        canvas.drawText(timeText, cx, tBaseline, timePaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dotColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, heightPx * 0.835f, heightPx * 0.055f, dotPaint)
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
        val isProhibited = a.prohibited != null
        val isNafl = a.isNafl && !isProhibited
        val isDay = !isProhibited && !isNafl && (a.waqt == WaqtId.DHUHR || a.waqt == WaqtId.ASR)

        val displayFont = WidgetFonts.display(context, langBn)
        val bodyFont = WidgetFonts.bodyBold(context, langBn)

        val titleText = PrayerEngine.activePeriodLabel(a, s.isFriday, langBn)
        val endsPrefix = if (langBn) "শেষ " else "Ends "
        val pctText = if (langBn) "${PrayerEngine.bnDigits(pctInt.toString())}%" else "$pctInt%"
        val subtitleText = "$endsPrefix${PrayerEngine.formatTimeLocalized(a.windowEnd, langBn)} · $pctText"

        val views = RemoteViews(context.packageName, R.layout.widget_countdown).apply {
            setInt(R.id.cd_bg, "setColorFilter", c.primaryContainer.toArgb())
            setOnClickPendingIntent(R.id.cd_bg, openAppIntent(context))

            setImageViewBitmap(
                R.id.cd_icon_badge,
                WidgetArt.periodGlyphBadge(
                    sizePx = 128,
                    isDay = isDay,
                    isProhibited = isProhibited,
                    isNafl = isNafl,
                    bgColor = c.primary.toArgb(),
                    fgColor = c.onPrimary.toArgb()
                )
            )

            setImageViewBitmap(
                R.id.cd_title_img,
                WidgetArt.textBitmap(
                    text = titleText,
                    tf = displayFont,
                    sizePx = 46f,
                    colorArgb = c.onPrimaryContainer.toArgb(),
                    letterSpacing = -0.02f,
                    maxWidthPx = 460,
                    heightPx = 62
                )
            )

            setImageViewBitmap(
                R.id.cd_subtitle_img,
                WidgetArt.textBitmap(
                    text = subtitleText,
                    tf = bodyFont,
                    sizePx = 29f,
                    colorArgb = withAlpha(c.onPrimaryContainer.toArgb(), 0.78f),
                    letterSpacing = 0.0f,
                    maxWidthPx = 480,
                    heightPx = 42
                )
            )

            // Native Chronometer ticks smoothly every second with zero jank
            val targetBase = SystemClock.elapsedRealtime() + a.remainingMs.coerceAtLeast(0L)
            setChronometerCountDown(R.id.cd_timer, true)
            setChronometer(R.id.cd_timer, targetBase, null, true)
            setTextColor(R.id.cd_timer, c.onPrimaryContainer.toArgb())

            setImageViewBitmap(
                R.id.cd_progress_img,
                WidgetArt.pillProgressTrack(
                    widthPx = 300,
                    heightPx = 22,
                    progress = a.progress,
                    activeColor = c.primary.toArgb(),
                    trackColor = withAlpha(c.onPrimaryContainer.toArgb(), 0.22f)
                )
            )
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

        val displayFont = WidgetFonts.display(context, langBn)
        val displayBold = WidgetFonts.displayBold(context, langBn)
        val bodyBold = WidgetFonts.bodyBold(context, langBn)
        val bodyExtraBold = WidgetFonts.bodyExtraBold(context, langBn)

        val slots = listOf(
            R.id.tt_slot_bg_0 to R.id.tt_slot_art_0,
            R.id.tt_slot_bg_1 to R.id.tt_slot_art_1,
            R.id.tt_slot_bg_2 to R.id.tt_slot_art_2,
            R.id.tt_slot_bg_3 to R.id.tt_slot_art_3,
            R.id.tt_slot_bg_4 to R.id.tt_slot_art_4
        )

        val views = RemoteViews(context.packageName, R.layout.widget_timetable).apply {
            setInt(R.id.tt_bg, "setColorFilter", c.surfaceContainerHighest.toArgb())
            setOnClickPendingIntent(R.id.tt_bg, openAppIntent(context))

            val hijriRaw = "${s.hijriDay} ${PrayerEngine.hijriMonthsEn[s.hijriMonth].take(6)} ${s.hijriYear}"
            val hijriStr = if (langBn) PrayerEngine.bnDigits(hijriRaw) else hijriRaw
            setImageViewBitmap(
                R.id.tt_header_left,
                WidgetArt.textBitmap(
                    text = hijriStr,
                    tf = bodyBold,
                    sizePx = 28f,
                    colorArgb = c.onSurfaceVariant.toArgb(),
                    letterSpacing = 0.01f,
                    maxWidthPx = 420,
                    heightPx = 38
                )
            )

            val rightBadge = when {
                a.prohibited != null -> Triple(
                    if (langBn) "নিষিদ্ধ" else "PROHIBITED",
                    c.errorContainer.toArgb(),
                    c.onErrorContainer.toArgb()
                )
                a.isNafl -> Triple(
                    if (langBn) "নফল" else "NAFL",
                    c.secondaryContainer.toArgb(),
                    c.onSecondaryContainer.toArgb()
                )
                s.isFriday -> Triple(
                    if (langBn) "জুম্মা" else "JUMMA",
                    c.primaryContainer.toArgb(),
                    c.onPrimaryContainer.toArgb()
                )
                else -> Triple(
                    state.cityName.uppercase(Locale.getDefault()).take(14),
                    withAlpha(c.surface.toArgb(), 0.72f),
                    c.onSurfaceVariant.toArgb()
                )
            }
            setImageViewBitmap(
                R.id.tt_header_right,
                WidgetArt.pillLabelBitmap(
                    text = rightBadge.first,
                    tf = bodyExtraBold,
                    sizePx = 23f,
                    bgColor = rightBadge.second,
                    fgColor = rightBadge.third,
                    padH = 18f,
                    heightPx = 40
                )
            )

            WaqtId.entries.forEachIndexed { idx, w ->
                val (bgId, artId) = slots[idx]
                val isCurrent = !a.isNafl && a.prohibited == null && w == a.waqt
                val eff = effectiveStatus(prefs, s, nowMs, w)

                val slotBg = if (isCurrent) c.primary.toArgb() else c.surfaceContainerLow.toArgb()
                val labelFg = if (isCurrent) c.onPrimary.toArgb() else c.onSurface.toArgb()
                val timeFg = if (isCurrent) withAlpha(c.onPrimary.toArgb(), 0.88f) else c.onSurfaceVariant.toArgb()
                val dotColor = when {
                    eff != null -> statusSolid(eff, state.isDark).toArgb()
                    isCurrent -> withAlpha(c.onPrimary.toArgb(), 0.48f)
                    else -> withAlpha(c.onSurfaceVariant.toArgb(), 0.24f)
                }

                val shortName = when {
                    w == WaqtId.DHUHR && s.isFriday -> if (langBn) "জুম্মা" else "Jumma"
                    w == WaqtId.MAGHRIB -> if (langBn) "মাগরিব" else "Magh"
                    else -> PrayerEngine.waqtLabel(w, s.isFriday, langBn)
                }
                setInt(bgId, "setColorFilter", slotBg)
                setImageViewBitmap(
                    artId,
                    WidgetArt.timetableSlotArt(
                        widthPx = 154,
                        heightPx = 118,
                        label = shortName,
                        timeText = compactTimeLabel(waqtStartMs(s, w), langBn),
                        labelColor = labelFg,
                        timeColor = timeFg,
                        dotColor = dotColor,
                        displayFont = if (isCurrent) displayFont else displayBold,
                        bodyFont = bodyExtraBold
                    )
                )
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
        val langBn = state.langBn
        val (bearing, _) = PrayerEngine.calculateQibla(state.lat, state.lng)

        val degRaw = bearing.roundToInt().toString()
        val degText = if (langBn) "${PrayerEngine.bnDigits(degRaw)}°" else "$degRaw°"

        val displayFont = WidgetFonts.display(context, langBn)
        val bodyFont = WidgetFonts.bodyExtraBold(context, langBn)

        val views = RemoteViews(context.packageName, R.layout.widget_qibla).apply {
            setOnClickPendingIntent(R.id.qb_disc_img, openAppIntent(context))
            setImageViewBitmap(
                R.id.qb_disc_img,
                WidgetArt.qiblaCompassDisc(
                    sizePx = 440,
                    bgColor = c.tertiaryContainer.toArgb(),
                    ringColor = withAlpha(c.onTertiaryContainer.toArgb(), 0.24f),
                    northColor = statusSolid(PrayerStatus.MISSED, state.isDark).toArgb(),
                    pointerColor = c.tertiary.toArgb(),
                    textColor = c.onTertiaryContainer.toArgb(),
                    subBgColor = withAlpha(c.onTertiaryContainer.toArgb(), 0.14f),
                    subTextColor = c.onTertiaryContainer.toArgb(),
                    bearingDeg = bearing.toFloat(),
                    degText = degText,
                    subText = state.cityName,
                    displayFont = displayFont,
                    bodyFont = bodyFont
                )
            )
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }
}
