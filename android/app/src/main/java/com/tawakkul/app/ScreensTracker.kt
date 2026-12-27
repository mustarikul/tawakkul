package com.tawakkul.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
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
    var sheetDateKey by remember { mutableStateOf<String?>(null) }
    val sc = statusColors(darkTheme)
    val sdfKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val sdfDay = remember { SimpleDateFormat("EE d", Locale.getDefault()) }
    val sdfFull = remember { SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()) }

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

    val isMilestone = streak >= 7 && (streak % 7 == 0 || streak >= 30)
    var lastMilestoneStreak by remember { mutableIntStateOf(streak) }
    LaunchedEffect(streak) {
        if (streak > lastMilestoneStreak && (streak == 7 || streak == 14 || streak == 21 || streak == 30)) {
            TawakkulHaptics.confirm(view)
        }
        lastMilestoneStreak = streak
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Header + connected 7d / 30d expressive button group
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
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                listOf(7, 30).forEachIndexed { idx, range ->
                    val active = days == range
                    val startR by animateDpAsState(
                        targetValue = if (active || idx == 0) 20.dp else 6.dp,
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        label = "range_sr"
                    )
                    val endR by animateDpAsState(
                        targetValue = if (active || idx == 1) 20.dp else 6.dp,
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        label = "range_er"
                    )
                    val bg by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "range_bg"
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(topStart = startR, bottomStart = startR, topEnd = endR, bottomEnd = endR))
                            .background(bg)
                            .noRippleClickable(pressScale = 0.92f) {
                                if (days != range) {
                                    TawakkulHaptics.segment(view)
                                    days = range
                                } else {
                                    TawakkulHaptics.tick(view)
                                }
                            }
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (langBn) "${PrayerEngine.bnDigits(range.toString())} দিন" else "${range}d",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (active) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface
                        )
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
                    val streakShape = if (isMilestone) {
                        MaterialShapes.Sunny.toShape()
                    } else {
                        MaterialShapes.Cookie9Sided.toShape()
                    }
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(88.dp)) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .graphicsLayer {
                                    rotationZ = if (isMilestone) -spinAngle else spinAngle
                                }
                                .clip(streakShape)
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
                        text = if (isMilestone) {
                            if (langBn) "দারুণ ধারাবাহিকতা!" else "Milestone streak!"
                        } else {
                            if (langBn) "ধারাবাহিকতা (দিন)" else "Streak (days)"
                        },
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (langBn) "দিন" else "Day",
                        modifier = Modifier
                            .width(52.dp)
                            .padding(horizontal = 2.dp),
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
                            modifier = Modifier
                                .width(52.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .noRippleClickable(pressScale = 0.9f) {
                                    TawakkulHaptics.segment(view)
                                    sheetDateKey = dateKey
                                }
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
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

    sheetDateKey?.let { dateKey ->
        val isToday = dateKey == schedule.dateKey
        val parsedCal = remember(dateKey) {
            Calendar.getInstance().apply {
                runCatching { sdfKey.parse(dateKey) }.getOrNull()?.let { time = it }
            }
        }
        val isFriday = parsedCal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
        val (hDay, hMonth, hYear) = remember(dateKey) { PrayerEngine.gregorianToHijri(parsedCal) }
        val hijriLabel = "$hDay ${PrayerEngine.hijriMonthsEn[hMonth]} $hYear"
        val gregLabel = remember(dateKey) { sdfFull.format(parsedCal.time) }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { sheetDateKey = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column {
                    Text(
                        text = if (langBn) PrayerEngine.bnDigits(gregLabel) else gregLabel,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (langBn) PrayerEngine.bnDigits(hijriLabel) else hijriLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                WaqtId.entries.forEach { w ->
                    val eff = effectiveStatus(dateKey, w, isToday)
                    val explicit = prayerLog["${dateKey}_${w.name}"]
                    val locked = isToday && !PrayerEngine.isWaqtStarted(w, nowMs, schedule)
                    val timeStr = if (isToday) {
                        val ms = when (w) {
                            WaqtId.FAJR -> schedule.fajr
                            WaqtId.DHUHR -> schedule.dhuhr
                            WaqtId.ASR -> schedule.asr
                            WaqtId.MAGHRIB -> schedule.maghrib
                            WaqtId.ISHA -> schedule.isha
                        }
                        PrayerEngine.formatTimeLocalized(ms, langBn)
                    } else null

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = PrayerEngine.waqtLabel(w, isFriday, langBn),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                timeStr?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!locked && eff != null) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .noRippleClickable(pressScale = 0.9f) {
                                            TawakkulHaptics.tick(view)
                                            onClearStatus(dateKey, w)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = "Clear",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (langBn) "খালি" else "Blank",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (locked) {
                            Text(
                                text = if (langBn) "ওয়াক্ত এখনও শুরু হয়নি" else "Not started yet",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PrayerStatus.entries.forEachIndexed { idx, st ->
                                    val selected = explicit == st || (explicit == null && eff == st)
                                    val startR by animateDpAsState(
                                        targetValue = if (selected || idx == 0) 18.dp else 6.dp,
                                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                        label = "sheet_sr"
                                    )
                                    val endR by animateDpAsState(
                                        targetValue = if (selected || idx == PrayerStatus.entries.lastIndex) 18.dp else 6.dp,
                                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                        label = "sheet_er"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(topStart = startR, bottomStart = startR, topEnd = endR, bottomEnd = endR))
                                            .background(if (selected) statusSolid(st, darkTheme) else statusContainer(st, darkTheme))
                                            .noRippleClickable(pressScale = 0.92f) {
                                                TawakkulHaptics.forStatus(view, st)
                                                onSetStatus(dateKey, w, st)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (langBn) st.displayBn else st.displayEn,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) statusOnSolid(st, darkTheme) else statusOnContainer(st, darkTheme)
                                        )
                                    }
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
