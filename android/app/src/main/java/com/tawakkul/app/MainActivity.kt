package com.tawakkul.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TawakkulExpressiveApp()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TawakkulExpressiveApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("tawakkul_prefs", Context.MODE_PRIVATE) }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var tab by remember { mutableIntStateOf(0) }
    var themeMode by remember { mutableStateOf(ThemeMode.SYSTEM) }
    var colorSource by remember { mutableStateOf(ColorSource.PRAYER_TIME) }
    var customPalette by remember { mutableStateOf(CustomPalette.BRONZE_MOSQUE) }
    var langBn by remember { mutableStateOf(prefs.getBoolean("lang_bn", false)) }
    var fontScale by remember { mutableFloatStateOf(prefs.getFloat("font_scale", 1.0f)) }
    var calcMethod by remember { mutableStateOf(CalcMethod.KARACHI) }
    var madhab by remember { mutableStateOf(Madhab.HANAFI) }
    var reminderMinutes by remember { mutableIntStateOf(prefs.getInt("rem_min", 15)) }
    var respectRinger by remember { mutableStateOf(prefs.getBoolean("respect_ringer", true)) }
    var githubRepo by remember { mutableStateOf(BuildConfig.GITHUB_REPO) }
    var checkingUpdates by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf<String?>(null) }

    val lat by remember { mutableDoubleStateOf(prefs.getFloat("lat", 23.8103f).toDouble()) }
    val lng by remember { mutableDoubleStateOf(prefs.getFloat("lng", 90.4125f).toDouble()) }
    val prayerStatuses = remember { mutableStateMapOf<String, PrayerStatus>() }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val tzHours = TimeZone.getDefault().getOffset(nowMs) / 3_600_000.0
    val schedule = remember(nowMs / 60_000L, lat, lng, calcMethod, madhab) {
        PrayerEngine.calculate(nowMs, lat, lng, tzHours, calcMethod, madhab)
    }
    val active = PrayerEngine.activeState(nowMs, schedule)

    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val baseDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * fontScale)
    ) {
        TawakkulTheme(
            darkTheme = darkTheme,
            colorSource = colorSource,
            customPalette = customPalette,
            prayerPhase = active.phase,
            isProhibited = active.prohibited != null
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = CircleShape,
                            shadowElevation = 8.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .width(248.dp)
                                    .height(56.dp)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val items = listOf(
                                    Triple(0, if (langBn) "আজ" else "Today", Icons.Default.Schedule),
                                    Triple(1, if (langBn) "হিসাব" else "Tracker", Icons.Default.BarChart),
                                    Triple(2, if (langBn) "কিবলা" else "Qibla", Icons.Default.Explore),
                                    Triple(3, if (langBn) "সেটিংস" else "Settings", Icons.Default.Settings)
                                )
                                items.forEach { (idx, label, icon) ->
                                    val selected = tab == idx
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary
                                                else Color.Transparent
                                            )
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                tab = idx
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = if (selected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                AnimatedContent(
                    targetState = tab,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp),
                    label = "expressive_tabs"
                ) { currentTab ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (currentTab) {
                            0 -> ExpressiveTodayScreen(
                                nowMs = nowMs,
                                schedule = schedule,
                                active = active,
                                langBn = langBn,
                                darkTheme = darkTheme,
                                statuses = prayerStatuses,
                                onSetStatus = { waqt, status ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    prayerStatuses[waqt.name] = status
                                    prefs.edit().putString("status_${waqt.name}", status.displayEn).apply()
                                }
                            )

                            1 -> ExpressiveTrackerScreen(
                                langBn = langBn,
                                darkTheme = darkTheme,
                                statuses = prayerStatuses,
                                onCycle = { waqt ->
                                    val next = when (prayerStatuses[waqt.name]) {
                                        PrayerStatus.IN_TIME -> PrayerStatus.QAZA
                                        PrayerStatus.QAZA -> PrayerStatus.MISSED
                                        else -> PrayerStatus.IN_TIME
                                    }
                                    prayerStatuses[waqt.name] = next
                                    prefs.edit().putString("status_${waqt.name}", next.displayEn).apply()
                                }
                            )

                            2 -> ExpressiveQiblaScreen(lat = lat, lng = lng, langBn = langBn)

                            3 -> ExpressiveSettingsScreen(
                                themeMode = themeMode,
                                onThemeMode = { themeMode = it },
                                colorSource = colorSource,
                                onColorSource = { colorSource = it },
                                customPalette = customPalette,
                                onCustomPalette = { customPalette = it },
                                langBn = langBn,
                                onLangBn = {
                                    langBn = it
                                    prefs.edit().putBoolean("lang_bn", it).apply()
                                },
                                fontScale = fontScale,
                                onFontScale = {
                                    fontScale = it
                                    prefs.edit().putFloat("font_scale", it).apply()
                                },
                                calcMethod = calcMethod,
                                onCalcMethod = { calcMethod = it },
                                madhab = madhab,
                                onMadhab = { madhab = it },
                                reminderMinutes = reminderMinutes,
                                onReminderMinutes = {
                                    reminderMinutes = it
                                    prefs.edit().putInt("rem_min", it).apply()
                                },
                                respectRinger = respectRinger,
                                onRespectRinger = {
                                    respectRinger = it
                                    prefs.edit().putBoolean("respect_ringer", it).apply()
                                },
                                githubRepo = githubRepo,
                                onGithubRepo = { githubRepo = it },
                                checkingUpdates = checkingUpdates,
                                updateMessage = updateMessage,
                                onCheckUpdate = {
                                    scope.launch {
                                        checkingUpdates = true
                                        updateMessage = "Checking GitHub Releases..."
                                        val result = GitHubUpdater.checkLatestRelease(
                                            githubRepo,
                                            BuildConfig.VERSION_NAME
                                        )
                                        checkingUpdates = false
                                        result.onSuccess { info ->
                                            if (info.isNewer && info.apkDownloadUrl != null) {
                                                updateMessage = "Downloading ${info.tagName}..."
                                                GitHubUpdater.downloadAndInstallApk(context, info.apkDownloadUrl)
                                                    .onFailure { updateMessage = "Install failed: ${it.message}" }
                                            } else {
                                                updateMessage = "Up to date (${info.tagName})"
                                            }
                                        }.onFailure {
                                            updateMessage = "Update check: ${it.message}"
                                        }
                                    }
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(72.dp))
                    }
                }
            }
        }
    }
}

private fun statusAccentColor(status: PrayerStatus, darkTheme: Boolean): Color = when (status) {
    PrayerStatus.IN_TIME -> if (darkTheme) Color(0xFF6EE09C) else Color(0xFF1B7F46)
    PrayerStatus.QAZA -> if (darkTheme) Color(0xFFFFD15C) else Color(0xFFB27600)
    PrayerStatus.MISSED -> if (darkTheme) Color(0xFFFF9C97) else Color(0xFFC62828)
}

private fun statusContainerColor(status: PrayerStatus, darkTheme: Boolean): Color = when (status) {
    PrayerStatus.IN_TIME -> if (darkTheme) Color(0xFF0E4726) else Color(0xFFD4F5DF)
    PrayerStatus.QAZA -> if (darkTheme) Color(0xFF4F3400) else Color(0xFFFFECC2)
    PrayerStatus.MISSED -> if (darkTheme) Color(0xFF5D1313) else Color(0xFFFFDAD7)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveTodayScreen(
    nowMs: Long,
    schedule: DailySchedule,
    active: ActiveWaqtState,
    langBn: Boolean,
    darkTheme: Boolean,
    statuses: Map<String, PrayerStatus>,
    onSetStatus: (WaqtId, PrayerStatus) -> Unit
) {
    val greg = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(nowMs))
    val hijri = "${schedule.hijriDay} ${PrayerEngine.hijriMonthsEn[schedule.hijriMonth]} ${schedule.hijriYear} AH"
    val animatedProgress by animateFloatAsState(
        targetValue = active.progress.coerceIn(0.02f, 1f),
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "waqt_progress"
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = if (langBn) "তাওয়াক্কুল" else "Tawakkul",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "$greg · $hijri",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Sculptural Hero Container: Celestial Sun-Arc + CircularWavyProgressIndicator + MaterialShapes Cookie
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(36.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (langBn) active.waqt.displayBn else active.waqt.displayEn,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Ends ${PrayerEngine.formatTime(active.windowEnd)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                // Celestial solar sky dome arc
                val primaryColor = MaterialTheme.colorScheme.primary
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val arcPath = Path().apply {
                        moveTo(16f, h - 8f)
                        quadraticTo(w / 2f, -h * 0.55f, w - 16f, h - 8f)
                    }
                    drawPath(
                        arcPath,
                        color = primaryColor.copy(alpha = 0.25f),
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                    val orbX = 16f + animatedProgress * (w - 32f)
                    val orbY = (h - 8f) - sin(animatedProgress * PI).toFloat() * (h - 16f)
                    drawCircle(color = primaryColor, radius = 12f, center = Offset(orbX, orbY))
                }

                // Circular Wavy Progress Ring + Scalloped Cookie Core
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(210.dp)) {
                    CircularWavyProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.size(204.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
                        wavelength = 28.dp,
                        waveSpeed = 12.dp,
                        gapSize = 6.dp,
                        amplitude = { p -> if (p <= 0.04f || p >= 0.96f) 0f else 1f }
                    )
                    Box(
                        modifier = Modifier
                            .size(146.dp)
                            .clip(MaterialShapes.Cookie12Sided.toShape())
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (active.prohibited != null) "Prohibited" else "Remaining",
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = PrayerEngine.formatHms(active.remainingMs),
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.SansSerif,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrayerStatus.entries.forEach { st ->
                        val accent = statusAccentColor(st, darkTheme)
                        val container = statusContainerColor(st, darkTheme)
                        FilterChip(
                            selected = statuses[active.waqt.name] == st,
                            onClick = { onSetStatus(active.waqt, st) },
                            label = { Text(if (langBn) st.displayBn else st.displayEn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = container,
                                selectedLabelColor = accent
                            )
                        )
                    }
                }
            }
        }

        // Alternating sculptural key-time tiles (Arch Dome, Inverted Arch, Pill)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomStart = 14.dp, bottomEnd = 14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Sunrise", style = MaterialTheme.typography.labelMedium)
                    Text(PrayerEngine.formatTime(schedule.sunrise), fontWeight = FontWeight.ExtraBold)
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 32.dp, bottomEnd = 32.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Iftar / Sunset", style = MaterialTheme.typography.labelMedium)
                    Text(PrayerEngine.formatTime(schedule.maghrib), fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // Grouped Expressive Waqt Rows (outer r=26dp, inner r=10dp)
        val times = mapOf(
            WaqtId.FAJR to schedule.fajr,
            WaqtId.DHUHR to schedule.dhuhr,
            WaqtId.ASR to schedule.asr,
            WaqtId.MAGHRIB to schedule.maghrib,
            WaqtId.ISHA to schedule.isha
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            WaqtId.entries.forEachIndexed { idx, waqt ->
                val isFirst = idx == 0
                val isLast = idx == WaqtId.entries.lastIndex
                val isCurrent = waqt == active.waqt
                val shape = RoundedCornerShape(
                    topStart = if (isFirst) 26.dp else 10.dp,
                    topEnd = if (isFirst) 26.dp else 10.dp,
                    bottomStart = if (isLast) 26.dp else 10.dp,
                    bottomEnd = if (isLast) 26.dp else 10.dp
                )
                Surface(
                    shape = shape,
                    color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            statuses[waqt.name]?.let { st ->
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(statusAccentColor(st, darkTheme))
                                )
                            }
                            Text(
                                if (langBn) waqt.displayBn else waqt.displayEn,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            PrayerEngine.formatTime(times[waqt] ?: 0L),
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveTrackerScreen(
    langBn: Boolean,
    darkTheme: Boolean,
    statuses: Map<String, PrayerStatus>,
    onCycle: (WaqtId) -> Unit
) {
    Text(
        if (langBn) "নামাজ ট্র্যাকার" else "Prayer Tracker",
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.ExtraBold
    )
    WaqtId.entries.forEach { waqt ->
        val st = statuses[waqt.name]
        val rowBg = st?.let { statusContainerColor(it, darkTheme) }
            ?: MaterialTheme.colorScheme.surfaceContainerHigh
        Surface(
            color = rowBg,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (langBn) waqt.displayBn else waqt.displayEn, fontWeight = FontWeight.Bold)
                Button(
                    onClick = { onCycle(waqt) },
                    colors = if (st != null) {
                        ButtonDefaults.buttonColors(
                            containerColor = statusAccentColor(st, darkTheme),
                            contentColor = if (darkTheme) Color(0xFF121212) else Color.White
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    }
                ) {
                    Text(st?.let { if (langBn) it.displayBn else it.displayEn } ?: "Mark")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveQiblaScreen(lat: Double, lng: Double, langBn: Boolean) {
    val context = LocalContext.current
    val (bearing, distance) = remember(lat, lng) { PrayerEngine.calculateQibla(lat, lng) }
    var azimuth by remember { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rotMatrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                val orientation = FloatArray(3)
                SensorManager.getOrientation(rotMatrix, orientation)
                azimuth = ((orientation[0] * 180f / PI.toFloat()) + 360f) % 360f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm.unregisterListener(listener) }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            if (langBn) "কিবলা নির্ণয়" else "Qibla Finder",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold
        )
        Box(
            modifier = Modifier
                .size(230.dp)
                .clip(MaterialShapes.Cookie12Sided.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Explore,
                contentDescription = "Qibla arrow",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(104.dp)
                    .rotate(bearing.toFloat() - azimuth)
            )
        }
        Text(
            "${bearing.toInt()}° · $distance km to Kaaba",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveSettingsScreen(
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    colorSource: ColorSource,
    onColorSource: (ColorSource) -> Unit,
    customPalette: CustomPalette,
    onCustomPalette: (CustomPalette) -> Unit,
    langBn: Boolean,
    onLangBn: (Boolean) -> Unit,
    fontScale: Float,
    onFontScale: (Float) -> Unit,
    calcMethod: CalcMethod,
    onCalcMethod: (CalcMethod) -> Unit,
    madhab: Madhab,
    onMadhab: (Madhab) -> Unit,
    reminderMinutes: Int,
    onReminderMinutes: (Int) -> Unit,
    respectRinger: Boolean,
    onRespectRinger: (Boolean) -> Unit,
    githubRepo: String,
    onGithubRepo: (String) -> Unit,
    checkingUpdates: Boolean,
    updateMessage: String?,
    onCheckUpdate: () -> Unit
) {
    Text(
        if (langBn) "সেটিংস" else "Settings",
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.ExtraBold
    )

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeMode.entries.forEach { m ->
            FilterChip(selected = themeMode == m, onClick = { onThemeMode(m) }, label = { Text(m.name) })
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ColorSource.entries.forEach { s ->
            val label = when (s) {
                ColorSource.SYSTEM -> "System"
                ColorSource.PRAYER_TIME -> if (langBn) "নামাজ" else "Prayer"
                ColorSource.CUSTOM -> "Custom"
            }
            FilterChip(selected = colorSource == s, onClick = { onColorSource(s) }, label = { Text(label) })
        }
    }

    if (colorSource == ColorSource.CUSTOM) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CustomPalette.entries.take(3).forEach { p ->
                FilterChip(
                    selected = customPalette == p,
                    onClick = { onCustomPalette(p) },
                    label = { Text(p.label.split(" ").first()) }
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Bangla Language (বাংলা)", fontWeight = FontWeight.SemiBold)
        Switch(checked = langBn, onCheckedChange = onLangBn)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0.92f to "Small", 1.0f to "Standard", 1.14f to "Large").forEach { (sc, label) ->
            FilterChip(selected = fontScale == sc, onClick = { onFontScale(sc) }, label = { Text(label) })
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Madhab.entries.forEach { m ->
            FilterChip(selected = madhab == m, onClick = { onMadhab(m) }, label = { Text(m.name) })
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(CalcMethod.KARACHI, CalcMethod.MWL, CalcMethod.ISNA, CalcMethod.MAKKAH).forEach { cm ->
            FilterChip(selected = calcMethod == cm, onClick = { onCalcMethod(cm) }, label = { Text(cm.name) })
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(5, 10, 15, 30).forEach { m ->
            FilterChip(selected = reminderMinutes == m, onClick = { onReminderMinutes(m) }, label = { Text("${m}m") })
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Respect phone ringer state", fontWeight = FontWeight.SemiBold)
        Switch(checked = respectRinger, onCheckedChange = onRespectRinger)
    }

    OutlinedTextField(
        value = githubRepo,
        onValueChange = onGithubRepo,
        label = { Text("GitHub Repo (owner/repo)") },
        modifier = Modifier.fillMaxWidth()
    )

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onCheckUpdate, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.SystemUpdate, contentDescription = null)
            Spacer(modifier = Modifier.size(8.dp))
            Text("Check Updates (v${BuildConfig.VERSION_NAME})")
        }
        if (checkingUpdates) {
            ContainedLoadingIndicator()
        }
    }
    updateMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}
