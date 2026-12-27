package com.tawakkul.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveTrackerScreen(
    nowMs: Long,
    schedule: DailySchedule,
    langBn: Boolean,
    darkTheme: Boolean,
    prayerLog: Map<String, PrayerStatus>,
    trackingStartDate: String,
    clearedKeys: Map<String, Boolean>,
    onSetStatus: (dateKey: String, waqt: WaqtId, status: PrayerStatus) -> Unit,
    onClearStatus: (dateKey: String, waqt: WaqtId) -> Unit
) {
    val view = LocalView.current
    var days by remember { mutableIntStateOf(7) }
    val sc = statusColors(darkTheme)
    val sdfKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val sdfDay = remember { SimpleDateFormat("EE d", Locale.getDefault()) }

    fun effectiveStatus(dateKey: String, waqt: WaqtId, isToday: Boolean): PrayerStatus? {
        val key = "${dateKey}_${waqt.name}"
        val explicit = prayerLog[key]
        if (explicit != null) return explicit
        if (clearedKeys[key] == true) return null
        if (dateKey < trackingStartDate) return null
        if (isToday && !PrayerEngine.isWaqtEnded(waqt, nowMs, schedule)) return null
        return PrayerStatus.MISSED
    }

    val dayItems = remember(nowMs / 60_000L, days, langBn) {
        val list = mutableListOf<Triple<String, String, Boolean>>()
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        for (i in 0 until days) {
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -i) }
            val key = sdfKey.format(c.time)
            val label = sdfDay.format(c.time)
            list.add(Triple(key, if (langBn) PrayerEngine.bnDigits(label) else label, i == 0))
        }
        list
    }

    val stats by remember(dayItems, trackingStartDate, schedule, nowMs / 60_000L) {
        derivedStateOf {
            var inTime = 0
            var qaza = 0
            var missed = 0
            dayItems.forEach { (dateKey, _, isToday) ->
                WaqtId.entries.forEach { w ->
                    when (effectiveStatus(dateKey, w, isToday)) {
                        PrayerStatus.IN_TIME -> inTime++
                        PrayerStatus.QAZA -> qaza++
                        PrayerStatus.MISSED -> missed++
                        null -> Unit
                    }
                }
            }
            Triple(inTime, qaza, missed)
        }
    }
    val inTimeCount = stats.first
    val qazaCount = stats.second
    val missedCount = stats.third
    val totalRaw = inTimeCount + qazaCount + missedCount
    val onTimeRate = if (totalRaw == 0) 0 else ((inTimeCount * 100f) / totalRaw).toInt()
    val animatedRate by animateFloatAsState(
        targetValue = onTimeRate / 100f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "ontime_ring"
    )

    val streak by remember(nowMs / 60_000L, trackingStartDate, schedule) {
        derivedStateOf {
            var count = 0
            val calStreak = Calendar.getInstance().apply { timeInMillis = nowMs }
            val todayKey = sdfKey.format(calStreak.time)
            val todayHasMissed = WaqtId.entries.any { w ->
                effectiveStatus(todayKey, w, isToday = true) == PrayerStatus.MISSED
            }
            if (!todayHasMissed) {
                for (i in 0 until 60) {
                    val c = (calStreak.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -i) }
                    val key = sdfKey.format(c.time)
                    val ok = WaqtId.entries.all { w ->
                        val st = prayerLog["${key}_${w.name}"]
                        st == PrayerStatus.IN_TIME || st == PrayerStatus.QAZA
                    }
                    if (ok) count++ else if (i > 0) break
                }
            }
            count
        }
    }

    val spin = rememberInfiniteTransition(label = "streak_spin")
    val spinAngle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(42000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin_angle"
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Header + animated 7d / 30d pill toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (langBn) "নামাজ ট্র্যাকার" else "Prayer Tracker",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CircleShape
            ) {
                Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf(7, 30).forEach { range ->
                        val active = days == range
                        val bg by animateColorAsState(
                            if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                            label = "range_bg"
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(bg)
                                .noRippleClickable {
                                    TawakkulHaptics.segment(view)
                                    days = range
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (langBn) "${PrayerEngine.bnDigits(range.toString())} দিন" else "${range}d",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Hero Stat Cards: Spinning Scallop Streak + Green On-Time Ring
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(86.dp)) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .rotate(spinAngle)
                                .clip(MaterialShapes.Cookie9Sided.toShape())
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (langBn) PrayerEngine.bnDigits(streak.toString()) else "$streak",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (langBn) "ধারাবাহিকতা (দিন)" else "Streak (days)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                color = sc.inTimeContainer,
                contentColor = sc.onInTimeContainer,
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(86.dp)) {
                        Canvas(modifier = Modifier.size(82.dp)) {
                            val strokeW = 9.dp.toPx()
                            val inset = strokeW / 2f
                            val arcSize = Size(size.width - strokeW, size.height - strokeW)
                            drawArc(
                                color = sc.onInTimeContainer.copy(alpha = 0.16f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = sc.inTime,
                                startAngle = -90f,
                                sweepAngle = animatedRate * 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = if (langBn) "${PrayerEngine.bnDigits(onTimeRate.toString())}%" else "$onTimeRate%",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (langBn) "সময়মতো হার" else "On-time rate",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Green / Yellow / Red Stacked Distribution Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (langBn) "সময়মতো ${PrayerEngine.bnDigits(inTimeCount.toString())}" else "In Time $inTimeCount",
                        color = sc.inTime,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (langBn) "কাযা ${PrayerEngine.bnDigits(qazaCount.toString())}" else "Qaza $qazaCount",
                        color = sc.qaza,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (langBn) "বাদ ${PrayerEngine.bnDigits(missedCount.toString())}" else "Missed $missedCount",
                        color = sc.missed,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (inTimeCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(inTimeCount.toFloat())
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(sc.inTime)
                        )
                    }
                    if (qazaCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(qazaCount.toFloat())
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(sc.qaza)
                        )
                    }
                    if (missedCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(missedCount.toFloat())
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(sc.missed)
                        )
                    }
                }
                Text(
                    text = if (langBn) "বদলাতে ট্যাপ করুন · খালি রাখতে চেপে ধরুন (হিসাবে ধরা হবে না)।"
                    else "Tap to cycle · Hold any cell to leave blank (excluded from stats).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Today's Connected 5-Waqt Quick Rail
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (langBn) "আজকের ৫ ওয়াক্ত" else "Today's Prayers",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (langBn) "বদলাতে ট্যাপ করুন" else "Tap to cycle",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WaqtId.entries.forEachIndexed { idx, w ->
                        val eff = effectiveStatus(schedule.dateKey, w, isToday = true)
                        val locked = !PrayerEngine.isWaqtStarted(w, nowMs, schedule)
                        val isFirst = idx == 0
                        val isLast = idx == WaqtId.entries.lastIndex
                        val tileShape = RoundedCornerShape(
                            topStart = if (isFirst) 20.dp else 10.dp,
                            bottomStart = if (isFirst) 20.dp else 10.dp,
                            topEnd = if (isLast) 20.dp else 10.dp,
                            bottomEnd = if (isLast) 20.dp else 10.dp
                        )
                        val bg = if (locked) MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                        else eff?.let { statusContainer(it, darkTheme) } ?: MaterialTheme.colorScheme.surface
                        val fg = if (locked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        else eff?.let { statusOnContainer(it, darkTheme) } ?: MaterialTheme.colorScheme.onSurface
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(tileShape)
                                .background(bg)
                                .noRippleCombinedClickable(
                                    onClick = {
                                        if (locked) {
                                            TawakkulHaptics.reject(view)
                                            return@noRippleCombinedClickable
                                        }
                                        val next = when (eff) {
                                            PrayerStatus.IN_TIME -> PrayerStatus.QAZA
                                            PrayerStatus.QAZA -> PrayerStatus.MISSED
                                            else -> PrayerStatus.IN_TIME
                                        }
                                        TawakkulHaptics.forStatus(view, next)
                                        onSetStatus(schedule.dateKey, w, next)
                                    },
                                    onLongClick = {
                                        if (locked) {
                                            TawakkulHaptics.reject(view)
                                            return@noRippleCombinedClickable
                                        }
                                        TawakkulHaptics.tick(view)
                                        onClearStatus(schedule.dateKey, w)
                                    }
                                )
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = PrayerEngine.waqtShortLabel(w, schedule.isFriday, langBn),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = fg
                            )
                            StatusShapeBadge(status = eff, darkTheme = darkTheme, sizeDp = 26)
                        }
                    }
                }
            }
        }

        // Editable History Matrix
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (langBn) "দিন" else "Day",
                        modifier = Modifier.width(56.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    WaqtId.entries.forEach { w ->
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                text = (if (langBn) w.displayBn else w.displayEn).take(3),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                dayItems.forEach { (dateKey, label, isToday) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isToday) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                else Color.Transparent
                            )
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.width(52.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isToday) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        WaqtId.entries.forEach { w ->
                            val eff = effectiveStatus(dateKey, w, isToday)
                            val locked = isToday && !PrayerEngine.isWaqtStarted(w, nowMs, schedule)
                            val cellShape = when (eff) {
                                PrayerStatus.IN_TIME -> CircleShape
                                PrayerStatus.QAZA -> RoundedCornerShape(10.dp)
                                PrayerStatus.MISSED -> RoundedCornerShape(6.dp)
                                null -> RoundedCornerShape(8.dp)
                            }
                            val cellBg = if (locked) MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.28f)
                            else eff?.let { statusSolid(it, darkTheme) } ?: MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                            val cellFg = if (locked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            else eff?.let { statusOnSolid(it, darkTheme) } ?: MaterialTheme.colorScheme.onSurfaceVariant
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(cellShape)
                                    .background(cellBg)
                                    .noRippleCombinedClickable(
                                        onClick = {
                                            if (locked) {
                                                TawakkulHaptics.reject(view)
                                                return@noRippleCombinedClickable
                                            }
                                            val next = when (eff) {
                                                PrayerStatus.IN_TIME -> PrayerStatus.QAZA
                                                PrayerStatus.QAZA -> PrayerStatus.MISSED
                                                else -> PrayerStatus.IN_TIME
                                            }
                                            TawakkulHaptics.forStatus(view, next)
                                            onSetStatus(dateKey, w, next)
                                        },
                                        onLongClick = {
                                            if (locked) {
                                                TawakkulHaptics.reject(view)
                                                return@noRippleCombinedClickable
                                            }
                                            TawakkulHaptics.tick(view)
                                            onClearStatus(dateKey, w)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                when (eff) {
                                    PrayerStatus.IN_TIME -> Icon(Icons.Rounded.Check, null, tint = cellFg, modifier = Modifier.size(16.dp))
                                    PrayerStatus.QAZA -> Icon(Icons.Rounded.AccessTime, null, tint = cellFg, modifier = Modifier.size(14.dp))
                                    PrayerStatus.MISSED -> Icon(Icons.Rounded.Close, null, tint = cellFg, modifier = Modifier.size(16.dp))
                                    null -> Box(Modifier.size(if (locked) 4.dp else 5.dp).clip(CircleShape).background(cellFg.copy(alpha = if (locked) 0.3f else 0.4f)))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusShapeBadge(status: PrayerStatus?, darkTheme: Boolean, sizeDp: Int = 24) {
    val shape = when (status) {
        PrayerStatus.IN_TIME -> CircleShape
        PrayerStatus.QAZA -> RoundedCornerShape(8.dp)
        PrayerStatus.MISSED -> RoundedCornerShape(5.dp)
        null -> CircleShape
    }
    val bg = status?.let { statusSolid(it, darkTheme) } ?: MaterialTheme.colorScheme.surfaceContainerHighest
    val fg = status?.let { statusOnSolid(it, darkTheme) } ?: MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(shape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        when (status) {
            PrayerStatus.IN_TIME -> Icon(Icons.Rounded.Check, null, tint = fg, modifier = Modifier.size((sizeDp * 0.62f).dp))
            PrayerStatus.QAZA -> Icon(Icons.Rounded.AccessTime, null, tint = fg, modifier = Modifier.size((sizeDp * 0.54f).dp))
            PrayerStatus.MISSED -> Icon(Icons.Rounded.Close, null, tint = fg, modifier = Modifier.size((sizeDp * 0.62f).dp))
            null -> Box(Modifier.size(5.dp).clip(CircleShape).background(fg.copy(alpha = 0.5f)))
        }
    }
}
