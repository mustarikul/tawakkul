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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
            TawakkulApp()
        }
    }
}

@Composable
private fun TawakkulApp() {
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
                    NavigationBar {
                        val items = listOf(
                            Triple(0, if (langBn) "আজ" else "Today", Icons.Default.Schedule),
                            Triple(1, if (langBn) "হিসাব" else "Tracker", Icons.Default.BarChart),
                            Triple(2, if (langBn) "কিবলা" else "Qibla", Icons.Default.Explore),
                            Triple(3, if (langBn) "সেটিংস" else "Settings", Icons.Default.Settings)
                        )
                        items.forEach { (idx, label, icon) ->
                            NavigationBarItem(
                                selected = tab == idx,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    tab = idx
                                },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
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
                    label = "tab_switch"
                ) { currentTab ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (currentTab) {
                            0 -> TodayScreen(
                                nowMs = nowMs,
                                schedule = schedule,
                                active = active,
                                langBn = langBn,
                                statuses = prayerStatuses,
                                onSetStatus = { waqt, status ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    prayerStatuses[waqt.name] = status
                                    prefs.edit().putString("status_${waqt.name}", status.displayEn).apply()
                                }
                            )

                            1 -> TrackerScreen(
                                langBn = langBn,
                                statuses = prayerStatuses,
                                onCycle = { waqt ->
                                    val next = when (prayerStatuses[waqt.name]) {
                                        PrayerStatus.IN_TIME -> PrayerStatus.QAZA
                                        PrayerStatus.QAZA -> PrayerStatus.MISSED
                                        else -> PrayerStatus.IN_TIME
                                    }
                                    prayerStatuses[waqt.name] = next
                                }
                            )

                            2 -> QiblaScreen(lat = lat, lng = lng, langBn = langBn)

                            3 -> SettingsScreen(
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
                                updateMessage = updateMessage,
                                onCheckUpdate = {
                                    scope.launch {
                                        updateMessage = "Checking GitHub Releases..."
                                        val result = GitHubUpdater.checkLatestRelease(
                                            githubRepo,
                                            BuildConfig.VERSION_NAME
                                        )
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
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayScreen(
    nowMs: Long,
    schedule: DailySchedule,
    active: ActiveWaqtState,
    langBn: Boolean,
    statuses: Map<String, PrayerStatus>,
    onSetStatus: (WaqtId, PrayerStatus) -> Unit
) {
    val greg = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date(nowMs))
    val hijri = "${schedule.hijriDay} ${PrayerEngine.hijriMonthsEn[schedule.hijriMonth]} ${schedule.hijriYear} AH"

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = if (langBn) "তাওয়াক্কুল" else "Tawakkul",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(text = "$greg · $hijri", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (active.prohibited != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (langBn) "নামাজের নিষিদ্ধ সময় (${active.prohibited.name})" else "Prohibited Prayer Time (${active.prohibited.name})",
                    modifier = Modifier.padding(16.dp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        // Hero Countdown Card with M3 Expressive Wavy Progress Bar
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${if (langBn) active.waqt.displayBn else active.waqt.displayEn} · ${PrayerEngine.formatTime(active.windowEnd)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = PrayerEngine.formatHms(active.remainingMs),
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )

                val waveColor = MaterialTheme.colorScheme.primary
                val trackColor = MaterialTheme.colorScheme.outlineVariant
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                ) {
                    val midY = size.height / 2f
                    val splitX = size.width * active.progress.coerceIn(0.02f, 1f)
                    val path = Path().apply {
                        moveTo(0f, midY)
                        var x = 0f
                        while (x <= splitX) {
                            val y = midY + sin(x * 0.14).toFloat() * 6f
                            lineTo(x, y)
                            x += 4f
                        }
                    }
                    drawPath(path, color = waveColor, style = Stroke(width = 8f, cap = StrokeCap.Round))
                    drawLine(trackColor, Offset(splitX + 8f, midY), Offset(size.width, midY), strokeWidth = 8f, cap = StrokeCap.Round)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrayerStatus.entries.forEach { st ->
                        FilterChip(
                            selected = statuses[active.waqt.name] == st,
                            onClick = { onSetStatus(active.waqt, st) },
                            label = { Text(if (langBn) st.displayBn else st.displayEn) }
                        )
                    }
                }
            }
        }

        // Sunrise, Sunset, Sahri, Iftar Strip
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                ("Sunrise" to schedule.sunrise),
                ("Sunset" to schedule.maghrib),
                ("Sahri" to schedule.fajr),
                ("Iftar" to schedule.maghrib)
            ).forEach { (label, ms) ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            PrayerEngine.formatTime(ms),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Daily Waqt List
        val times = mapOf(
            WaqtId.FAJR to schedule.fajr,
            WaqtId.DHUHR to schedule.dhuhr,
            WaqtId.ASR to schedule.asr,
            WaqtId.MAGHRIB to schedule.maghrib,
            WaqtId.ISHA to schedule.isha
        )
        WaqtId.entries.forEach { waqt ->
            val current = waqt == active.waqt
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (current) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (langBn) waqt.displayBn else waqt.displayEn,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        PrayerEngine.formatTime(times[waqt] ?: 0L),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackerScreen(
    langBn: Boolean,
    statuses: Map<String, PrayerStatus>,
    onCycle: (WaqtId) -> Unit
) {
    Text(if (langBn) "নামাজ ট্র্যাকার" else "Prayer Tracker", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    WaqtId.entries.forEach { waqt ->
        val st = statuses[waqt.name]
        Card(
            shape = RoundedCornerShape(22.dp),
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
                Button(onClick = { onCycle(waqt) }) {
                    Text(st?.let { if (langBn) it.displayBn else it.displayEn } ?: "Mark")
                }
            }
        }
    }
}

@Composable
private fun QiblaScreen(lat: Double, lng: Double, langBn: Boolean) {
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(if (langBn) "কিবলা নির্ণয়" else "Qibla Finder", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Box(
            modifier = Modifier
                .size(220.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Explore,
                contentDescription = "Qibla arrow",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(96.dp)
                    .rotate(bearing.toFloat() - azimuth)
            )
        }
        Text("${bearing.toInt()}° · $distance km to Kaaba", fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun SettingsScreen(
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
    updateMessage: String?,
    onCheckUpdate: () -> Unit
) {
    Text(if (langBn) "সেটিংস" else "Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeMode.entries.forEach { m ->
            FilterChip(selected = themeMode == m, onClick = { onThemeMode(m) }, label = { Text(m.name) })
        }
    }

    Text("Color Source", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ColorSource.entries.forEach { s ->
            FilterChip(selected = colorSource == s, onClick = { onColorSource(s) }, label = { Text(s.name) })
        }
    }

    if (colorSource == ColorSource.CUSTOM) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CustomPalette.entries.take(3).forEach { p ->
                FilterChip(selected = customPalette == p, onClick = { onCustomPalette(p) }, label = { Text(p.label.split(" ").first()) })
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Bangla Language (বাংলা)")
        Switch(checked = langBn, onCheckedChange = onLangBn)
    }

    Text("Font Size", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0.92f to "Small", 1.0f to "Standard", 1.14f to "Large").forEach { (sc, label) ->
            FilterChip(selected = fontScale == sc, onClick = { onFontScale(sc) }, label = { Text(label) })
        }
    }

    Text("Asr Madhab", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Madhab.entries.forEach { m ->
            FilterChip(selected = madhab == m, onClick = { onMadhab(m) }, label = { Text(m.name) })
        }
    }

    Text("Calculation Method (${calcMethod.label})", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(CalcMethod.KARACHI, CalcMethod.MWL, CalcMethod.ISNA, CalcMethod.MAKKAH).forEach { cm ->
            FilterChip(selected = calcMethod == cm, onClick = { onCalcMethod(cm) }, label = { Text(cm.name) })
        }
    }

    Text("Reminder before Waqt ends: $reminderMinutes min", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(5, 10, 15, 30).forEach { m ->
            FilterChip(selected = reminderMinutes == m, onClick = { onReminderMinutes(m) }, label = { Text("${m}m") })
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Respect phone ringer state")
        Switch(checked = respectRinger, onCheckedChange = onRespectRinger)
    }

    OutlinedTextField(
        value = githubRepo,
        onValueChange = onGithubRepo,
        label = { Text("GitHub Repo (owner/repo)") },
        modifier = Modifier.fillMaxWidth()
    )

    Button(onClick = onCheckUpdate, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.SystemUpdate, contentDescription = null)
        Spacer(modifier = Modifier.size(8.dp))
        Text("Check GitHub Releases (v${BuildConfig.VERSION_NAME})")
    }
    updateMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}
