package com.tawakkul.app

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class WaqtId(val displayEn: String, val displayBn: String) {
    FAJR("Fajr", "ফজর"),
    DHUHR("Dhuhr", "যোহর"),
    ASR("Asr", "আসর"),
    MAGHRIB("Maghrib", "মাগরিব"),
    ISHA("Isha", "ইশা")
}

enum class PrayerStatus(val displayEn: String, val displayBn: String) {
    IN_TIME("In Time", "সময়মতো"),
    QAZA("Qaza", "কাযা"),
    MISSED("Missed", "বাদ")
}

enum class CalcMethod(val label: String, val fajrAngle: Double, val ishaAngle: Double?, val ishaMinutes: Int?) {
    KARACHI("University of Islamic Sciences, Karachi", 18.0, 18.0, null),
    MWL("Muslim World League", 18.0, 17.0, null),
    ISNA("Islamic Society of North America", 15.0, 15.0, null),
    MAKKAH("Umm al-Qura University, Makkah", 18.5, null, 90),
    EGYPT("Egyptian General Authority of Survey", 19.5, 17.5, null),
    SINGAPORE("Majlis Ugama Islam Singapura", 20.0, 18.0, null),
    TURKEY("Diyanet İşleri Başkanlığı", 18.0, 17.0, null),
    TEHRAN("Institute of Geophysics, Tehran", 17.7, 14.0, null),
    JAFARI("Shia Ithna-Ashari (Jafari)", 16.0, 14.0, null)
}

enum class Madhab(val label: String, val shadowFactor: Int) {
    SHAFI("Shafi'i / Maliki / Hanbali", 1),
    HANAFI("Hanafi", 2)
}

enum class ProhibitedReason { SUNRISE, ZAWAL, SUNSET }

data class DailySchedule(
    val dateKey: String,
    val fajr: Long,
    val sunrise: Long,
    val zawalStart: Long,
    val dhuhr: Long,
    val asr: Long,
    val sunsetStart: Long,
    val maghrib: Long,
    val isha: Long,
    val nextFajr: Long,
    val hijriDay: Int,
    val hijriMonth: Int,
    val hijriYear: Int,
    val isFriday: Boolean = false
)

data class SolarArcInfo(
    val ratio: Float,
    val isDay: Boolean,
    val sunriseEndRatio: Float,
    val zawalStartRatio: Float,
    val zawalEndRatio: Float,
    val sunsetStartRatio: Float
)

data class ActiveWaqtState(
    val waqt: WaqtId,
    val phase: String,
    val windowStart: Long,
    val windowEnd: Long,
    val remainingMs: Long,
    val progress: Float,
    val nextWaqt: WaqtId,
    val nextStart: Long,
    val prohibited: ProhibitedReason?,
    val isNafl: Boolean = false
)

object PrayerEngine {
    private const val D2R = Math.PI / 180.0
    private const val R2D = 180.0 / Math.PI
    private const val KAABA_LAT = 21.422487
    private const val KAABA_LNG = 39.826206

    private val BN_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    private val DATE_KEY_FMT = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }
    private val TIME_FMT = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
    }

    val hijriMonthsEn = listOf(
        "Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Thani",
        "Jumada al-Ula", "Jumada al-Thani", "Rajab", "Sha'ban",
        "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
    )

    private fun fixAngle(a: Double): Double = a - 360.0 * floor(a / 360.0)
    private fun fixHour(h: Double): Double = h - 24.0 * floor(h / 24.0)

    private fun julianDay(y0: Int, m0: Int, d: Int): Double {
        var y = y0
        var m = m0
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d + b - 1524.5
    }

    private fun sunPos(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(g * D2R) + 0.02 * sin(2 * g * D2R))
        val e = 23.439 - 0.00000036 * d
        val ra = atan2(cos(e * D2R) * sin(l * D2R), cos(l * D2R)) * R2D / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val decl = asin(sin(e * D2R) * sin(l * D2R)) * R2D
        return decl to eqt
    }

    private fun midDay(jd: Double, frac: Double): Double {
        val (_, eqt) = sunPos(jd + frac)
        return fixHour(12.0 - eqt)
    }

    private fun sunAngleTime(jd: Double, lat: Double, angle: Double, frac: Double, ccw: Boolean): Double {
        val (decl, _) = sunPos(jd + frac)
        val noon = midDay(jd, frac)
        val raw = (-sin(angle * D2R) - sin(decl * D2R) * sin(lat * D2R)) /
            (cos(decl * D2R) * cos(lat * D2R))
        val clamped = raw.coerceIn(-1.0, 1.0)
        val t = (acos(clamped) * R2D) / 15.0
        return noon + if (ccw) -t else t
    }

    private fun asrHour(jd: Double, lat: Double, factor: Int, frac: Double): Double {
        val (decl, _) = sunPos(jd + frac)
        val angle = -atan(1.0 / (factor + tan(abs(lat - decl) * D2R))) * R2D
        return sunAngleTime(jd, lat, angle, frac, false)
    }

    private fun toMillis(cal: Calendar, hours: Double): Long {
        val c = cal.clone() as Calendar
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        c.add(Calendar.MINUTE, (fixHour(hours) * 60.0).roundToInt())
        return c.timeInMillis
    }

    fun gregorianToHijri(cal: Calendar): Triple<Int, Int, Int> {
        val day = cal.get(Calendar.DAY_OF_MONTH)
        var month = cal.get(Calendar.MONTH) + 1
        var year = cal.get(Calendar.YEAR)
        if (month < 3) {
            year -= 1
            month += 12
        }
        val a = floor(year / 100.0)
        val b = if (year < 1583) 0.0 else 2 - a + floor(a / 4.0)
        val jd = floor(365.25 * (year + 4716)) + floor(30.6001 * (month + 1)) + day + b - 1524
        val iYear = 10631.0 / 30.0
        var z = jd - 1948084.0
        val cyc = floor(z / 10631.0)
        z -= 10631.0 * cyc
        val j = floor((z - 8.01 / 60.0) / iYear)
        val iy = (30 * cyc + j).toInt()
        z -= floor(j * iYear + 8.01 / 60.0)
        var im = floor((z + 28.5001) / 29.5).toInt()
        if (im == 13) im = 12
        val id = floor(z - floor(29.5001 * im - 29)).toInt().coerceIn(1, 30)
        return Triple(id, (im - 1).coerceIn(0, 11), iy)
    }

    fun calculate(
        nowMs: Long,
        lat: Double,
        lng: Double,
        tzOffsetHours: Double,
        method: CalcMethod,
        madhab: Madhab
    ): DailySchedule {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val jd = julianDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)) - lng / 360.0
        val tzDiff = tzOffsetHours - lng / 15.0

        val fajrH = sunAngleTime(jd, lat, method.fajrAngle, 5.0 / 24.0, true) + tzDiff
        val sunriseH = sunAngleTime(jd, lat, 0.833, 6.0 / 24.0, true) + tzDiff
        val dhuhrH = midDay(jd, 12.0 / 24.0) + tzDiff
        val asrH = asrHour(jd, lat, madhab.shadowFactor, 13.0 / 24.0) + tzDiff
        val sunsetH = sunAngleTime(jd, lat, 0.833, 18.0 / 24.0, false) + tzDiff
        val ishaH = method.ishaAngle?.let {
            sunAngleTime(jd, lat, it, 18.0 / 24.0, false) + tzDiff
        } ?: (sunsetH + (method.ishaMinutes ?: 90) / 60.0)

        val fajr = toMillis(cal, fajrH)
        val sunrise = toMillis(cal, sunriseH)
        val solarNoon = toMillis(cal, dhuhrH)
        val zawalStart = solarNoon - 10 * 60_000L
        val dhuhr = solarNoon + 2 * 60_000L
        val asr = toMillis(cal, asrH)
        val maghrib = toMillis(cal, sunsetH) + 60_000L
        val sunsetStart = maghrib - 15 * 60_000L
        val isha = toMillis(cal, ishaH)

        val tomorrow = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
        val jdNext = julianDay(tomorrow.get(Calendar.YEAR), tomorrow.get(Calendar.MONTH) + 1, tomorrow.get(Calendar.DAY_OF_MONTH)) - lng / 360.0
        val nextFajr = toMillis(tomorrow, sunAngleTime(jdNext, lat, method.fajrAngle, 5.0 / 24.0, true) + tzDiff)

        val (hDay, hMonth, hYear) = gregorianToHijri(cal)
        val dateKey = DATE_KEY_FMT.get()!!.format(Date(nowMs))

        return DailySchedule(
            dateKey = dateKey,
            fajr = fajr,
            sunrise = sunrise,
            zawalStart = zawalStart,
            dhuhr = dhuhr,
            asr = asr,
            sunsetStart = sunsetStart,
            maghrib = maghrib,
            isha = isha,
            nextFajr = nextFajr,
            hijriDay = hDay,
            hijriMonth = hMonth,
            hijriYear = hYear,
            isFriday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
        )
    }

    /** Returns "Jumma" / "জুমুআ" for Dhuhr on Fridays. */
    fun waqtLabel(waqt: WaqtId, isFriday: Boolean, langBn: Boolean): String =
        if (waqt == WaqtId.DHUHR && isFriday) {
            if (langBn) "জুমুআ" else "Jumma"
        } else {
            if (langBn) waqt.displayBn else waqt.displayEn
        }

    fun waqtShortLabel(waqt: WaqtId, isFriday: Boolean, langBn: Boolean): String =
        waqtLabel(waqt, isFriday, langBn).take(3)

    /** Returns true if a yyyy-MM-dd key falls on a Friday. */
    fun isDateKeyFriday(dateKey: String): Boolean = runCatching {
        val parsed = DATE_KEY_FMT.get()!!.parse(dateKey) ?: return false
        val c = Calendar.getInstance().apply { time = parsed }
        c.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
    }.getOrDefault(false)

    fun prohibitedLabel(reason: ProhibitedReason, langBn: Boolean): String = when (reason) {
        ProhibitedReason.SUNRISE -> if (langBn) "সূর্যোদয় (নিষিদ্ধ)" else "Sunrise (Prohibited)"
        ProhibitedReason.ZAWAL -> if (langBn) "যাওয়াল (নিষিদ্ধ)" else "Zawal (Prohibited)"
        ProhibitedReason.SUNSET -> if (langBn) "সূর্যাস্ত (নিষিদ্ধ)" else "Sunset (Prohibited)"
    }

    fun activePeriodLabel(a: ActiveWaqtState, isFriday: Boolean, langBn: Boolean): String = when {
        a.prohibited != null -> prohibitedLabel(a.prohibited, langBn)
        a.isNafl -> if (langBn) "নফল" else "Nafl"
        else -> waqtLabel(a.waqt, isFriday, langBn)
    }

    fun nextPeriodLabel(a: ActiveWaqtState, isFriday: Boolean, langBn: Boolean): String = when {
        a.prohibited == ProhibitedReason.SUNRISE -> if (langBn) "নফল (ইশরাক)" else "Nafl (Ishraq)"
        a.prohibited == ProhibitedReason.ZAWAL -> waqtLabel(WaqtId.DHUHR, isFriday, langBn)
        a.prohibited == ProhibitedReason.SUNSET -> waqtLabel(WaqtId.MAGHRIB, isFriday, langBn)
        else -> waqtLabel(a.nextWaqt, isFriday, langBn)
    }

    fun activeState(nowMs: Long, s: DailySchedule): ActiveWaqtState {
        val sunriseEnd = s.sunrise + 15 * 60_000L
        val prohibited = when {
            nowMs in s.sunrise until sunriseEnd -> ProhibitedReason.SUNRISE
            nowMs in s.zawalStart until s.dhuhr -> ProhibitedReason.ZAWAL
            nowMs in s.sunsetStart until s.maghrib -> ProhibitedReason.SUNSET
            else -> null
        }

        // Prohibited windows carry their OWN dedicated start/end countdown timers & progress rings.
        // After Fajr ends at Sunrise (and after Sunrise prohibited window ends), the period until Zawal/Dhuhr is Nafl.
        val isNafl = prohibited == null && nowMs in sunriseEnd until s.zawalStart

        val (waqt, phase, start, end, next, nextStart) = when {
            prohibited == ProhibitedReason.SUNRISE ->
                Tuple6(WaqtId.DHUHR, "sunrise", s.sunrise, sunriseEnd, WaqtId.DHUHR, s.dhuhr)
            prohibited == ProhibitedReason.ZAWAL ->
                Tuple6(WaqtId.DHUHR, "dhuhr", s.zawalStart, s.dhuhr, WaqtId.DHUHR, s.dhuhr)
            prohibited == ProhibitedReason.SUNSET ->
                Tuple6(WaqtId.MAGHRIB, "asr", s.sunsetStart, s.maghrib, WaqtId.MAGHRIB, s.maghrib)
            nowMs in s.fajr until s.sunrise ->
                Tuple6(WaqtId.FAJR, "fajr", s.fajr, s.sunrise, WaqtId.DHUHR, s.dhuhr)
            nowMs in sunriseEnd until s.zawalStart ->
                Tuple6(WaqtId.DHUHR, "sunrise", sunriseEnd, s.zawalStart, WaqtId.DHUHR, s.dhuhr)
            nowMs in s.dhuhr until s.asr ->
                Tuple6(WaqtId.DHUHR, "dhuhr", s.dhuhr, s.asr, WaqtId.ASR, s.asr)
            nowMs in s.asr until s.sunsetStart ->
                Tuple6(WaqtId.ASR, "asr", s.asr, s.sunsetStart, WaqtId.MAGHRIB, s.maghrib)
            nowMs in s.maghrib until s.isha ->
                Tuple6(WaqtId.MAGHRIB, "maghrib", s.maghrib, s.isha, WaqtId.ISHA, s.isha)
            nowMs >= s.isha ->
                Tuple6(WaqtId.ISHA, "isha", s.isha, s.nextFajr, WaqtId.FAJR, s.nextFajr)
            else ->
                Tuple6(WaqtId.ISHA, "night", s.isha - 86_400_000L, s.fajr, WaqtId.FAJR, s.fajr)
        }

        val total = (end - start).coerceAtLeast(1L).toDouble()
        val elapsed = (nowMs - start).coerceIn(0L, (end - start).coerceAtLeast(1L)).toDouble()
        val remaining = (end - nowMs).coerceAtLeast(0L)

        return ActiveWaqtState(
            waqt = waqt,
            phase = phase,
            windowStart = start,
            windowEnd = end,
            remainingMs = remaining,
            progress = (elapsed / total).toFloat().coerceIn(0f, 1f),
            nextWaqt = next,
            nextStart = nextStart,
            prohibited = prohibited,
            isNafl = isNafl
        )
    }

    fun calculateQibla(lat: Double, lng: Double): Pair<Double, Int> {
        val phi1 = lat * D2R
        val phi2 = KAABA_LAT * D2R
        val dLambda = (KAABA_LNG - lng) * D2R
        val y = sin(dLambda)
        val x = cos(phi1) * tan(phi2) - sin(phi1) * cos(dLambda)
        val bearing = fixAngle(atan2(y, x) * R2D)

        val dPhi = (KAABA_LAT - lat) * D2R
        val a = sin(dPhi / 2.0) * sin(dPhi / 2.0) +
            cos(phi1) * cos(phi2) * sin(dLambda / 2.0) * sin(dLambda / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        return bearing to (6371.0 * c).roundToInt()
    }

    fun formatTime(ms: Long): String =
        TIME_FMT.get()!!.format(Date(ms))

    fun formatHms(ms: Long): String {
        val sec = (ms / 1000L).coerceAtLeast(0L)
        val h = sec / 3600L
        val m = (sec % 3600L) / 60L
        val s = sec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    fun isWaqtStarted(waqt: WaqtId, nowMs: Long, s: DailySchedule): Boolean = when (waqt) {
        WaqtId.FAJR -> nowMs >= s.fajr
        WaqtId.DHUHR -> nowMs >= s.dhuhr
        WaqtId.ASR -> nowMs >= s.asr
        WaqtId.MAGHRIB -> nowMs >= s.maghrib
        WaqtId.ISHA -> nowMs >= s.isha
    }

    fun isWaqtEnded(waqt: WaqtId, nowMs: Long, s: DailySchedule): Boolean = when (waqt) {
        WaqtId.FAJR -> nowMs >= s.sunrise
        WaqtId.DHUHR -> nowMs >= s.asr
        WaqtId.ASR -> nowMs >= s.maghrib
        WaqtId.MAGHRIB -> nowMs >= s.isha
        WaqtId.ISHA -> nowMs >= s.nextFajr
    }

    fun solarArcInfo(nowMs: Long, s: DailySchedule): SolarArcInfo {
        val isDay = nowMs in s.sunrise..s.maghrib
        val daySpan = (s.maghrib - s.sunrise).coerceAtLeast(1L).toFloat()
        val sunriseEndRatio = ((15 * 60_000L) / daySpan).coerceIn(0.02f, 0.14f)
        val zawalStartRatio = ((s.zawalStart - s.sunrise) / daySpan).coerceIn(0.30f, 0.70f)
        val zawalEndRatio = ((s.dhuhr - s.sunrise) / daySpan).coerceIn(zawalStartRatio + 0.025f, 0.76f)
        val sunsetStartRatio = ((s.sunsetStart - s.sunrise) / daySpan).coerceIn(0.86f, 0.98f)
        val ratio = if (isDay) {
            ((nowMs - s.sunrise).toFloat() / daySpan).coerceIn(0.02f, 0.98f)
        } else {
            val nightStart = if (nowMs >= s.maghrib) s.maghrib else s.maghrib - 86_400_000L
            val nightEnd = if (nowMs >= s.maghrib) s.nextFajr else s.sunrise
            ((nowMs - nightStart).toFloat() / (nightEnd - nightStart).coerceAtLeast(1L)).coerceIn(0.04f, 0.96f)
        }
        return SolarArcInfo(
            ratio = ratio,
            isDay = isDay,
            sunriseEndRatio = sunriseEndRatio,
            zawalStartRatio = zawalStartRatio,
            zawalEndRatio = zawalEndRatio,
            sunsetStartRatio = sunsetStartRatio
        )
    }

    /** Returns the next prayer/prohibited boundary timestamp strictly after nowMs for exact widget updates. */
    fun nextBoundaryMs(nowMs: Long, s: DailySchedule): Long {
        val candidates = listOf(
            s.fajr,
            s.sunrise,
            s.sunrise + 15 * 60_000L,
            s.zawalStart,
            s.dhuhr,
            s.asr,
            s.sunsetStart,
            s.maghrib,
            s.isha,
            s.nextFajr
        )
        return candidates.firstOrNull { it > nowMs + 1_000L } ?: (nowMs + 15 * 60_000L)
    }

    fun bnDigits(text: String): String {
        return buildString(text.length) {
            for (ch in text) append(if (ch in '0'..'9') BN_DIGITS[ch - '0'] else ch)
        }
    }

    fun formatTimeLocalized(ms: Long, langBn: Boolean): String {
        val formatted = formatTime(ms)
        return if (langBn) bnDigits(formatted) else formatted
    }

    fun formatHmsLocalized(ms: Long, langBn: Boolean): String {
        val formatted = formatHms(ms)
        return if (langBn) bnDigits(formatted) else formatted
    }

    data class CityPreset(val name: String, val country: String, val lat: Double, val lng: Double)

    val cityPresets = listOf(
        CityPreset("Dhaka", "Bangladesh", 23.8103, 90.4125),
        CityPreset("Chattogram", "Bangladesh", 22.3569, 91.7832),
        CityPreset("Sylhet", "Bangladesh", 24.8949, 91.8687),
        CityPreset("Rajshahi", "Bangladesh", 24.3745, 88.6042),
        CityPreset("Makkah", "Saudi Arabia", 21.3891, 39.8579),
        CityPreset("Madinah", "Saudi Arabia", 24.5247, 39.5692),
        CityPreset("London", "United Kingdom", 51.5072, -0.1276),
        CityPreset("New York", "United States", 40.7128, -74.0060),
        CityPreset("Istanbul", "Türkiye", 41.0082, 28.9784),
        CityPreset("Kuala Lumpur", "Malaysia", 3.1390, 101.6869),
        CityPreset("Tokyo", "Japan", 35.6762, 139.6503),
        CityPreset("Dubai", "UAE", 25.2048, 55.2708)
    )

    private data class Tuple6<A, B, C, D, E, F>(
        val a: A, val b: B, val c: C, val d: D, val e: E, val f: F
    )
}

