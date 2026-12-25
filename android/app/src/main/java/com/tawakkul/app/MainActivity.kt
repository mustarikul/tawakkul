package com.tawakkul.app

import android.Manifest
import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.PathEffect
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.location.LocationServices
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

private fun syncWidgets(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    listOf(
        QuickTrackerWidgetProvider::class.java,
        CountdownWidgetProvider::class.java,
        TimetableWidgetProvider::class.java,
        QiblaCompactWidgetProvider::class.java
    ).forEach { cls ->
        val ids = manager.getAppWidgetIds(ComponentName(context, cls))
        if (ids.isNotEmpty()) {
            val intent = Intent(context, cls).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }
}

@SuppressLint("MissingPermission")
private fun fetchGps(context: Context, onResult: (Double, Double, String) -> Unit) {
    try {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                onResult(loc.latitude, loc.longitude, "Current GPS")
            }
        }
    } catch (_: Exception) {
    }
}

private fun playPreviewAlert(context: Context, alertMode: String, respectRinger: Boolean) {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val effective = if (respectRinger) {
        when (am.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "silent"
            AudioManager.RINGER_MODE_VIBRATE -> if (alertMode == "silent") "silent" else "vibrate"
            else -> alertMode
        }
    } else alertMode

    if (effective == "sound") {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(context, uri)?.play()
        } catch (_: Exception) {
        }
    } else if (effective == "vibrate") {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 90, 60, 140), -1))
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 90, 60, 140), -1))
            }
        } catch (_: Exception) {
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
    var themeMode by remember {
        mutableStateOf(
            runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", "SYSTEM") ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM)
        )
    }
    var colorSource by remember {
        mutableStateOf(
            runCatching { ColorSource.valueOf(prefs.getString("color_source", "PRAYER_TIME") ?: "PRAYER_TIME") }.getOrDefault(ColorSource.PRAYER_TIME)
        )
    }
    var customPalette by remember {
        mutableStateOf(
            runCatching { CustomPalette.valueOf(prefs.getString("custom_palette", "BRONZE_MOSQUE") ?: "BRONZE_MOSQUE") }.getOrDefault(CustomPalette.BRONZE_MOSQUE)
        )
    }
    var simulateProhibited by remember { mutableStateOf(false) }
    var langBn by remember { mutableStateOf(prefs.getBoolean("lang_bn", false)) }
    var fontScale by remember { mutableFloatStateOf(prefs.getFloat("font_scale", 1.0f)) }
    var calcMethod by remember {
        mutableStateOf(
            runCatching { CalcMethod.valueOf(prefs.getString("calc_method", "KARACHI") ?: "KARACHI") }.getOrDefault(CalcMethod.KARACHI)
        )
    }
    var madhab by remember {
        mutableStateOf(
            runCatching { Madhab.valueOf(prefs.getString("madhab", "HANAFI") ?: "HANAFI") }.getOrDefault(Madhab.HANAFI)
        )
    }
    var cityName by remember { mutableStateOf(prefs.getString("city_name", "Dhaka") ?: "Dhaka") }
    var lat by remember { mutableDoubleStateOf(prefs.getFloat("lat", 23.8103f).toDouble()) }
    var lng by remember { mutableDoubleStateOf(prefs.getFloat("lng", 90.4125f).toDouble()) }
    var reminderMinutes by remember { mutableIntStateOf(prefs.getInt("rem_min", 15)) }
    var alertMode by remember { mutableStateOf(prefs.getString("alert_mode", "sound") ?: "sound") }
    var notificationTone by remember { mutableStateOf(prefs.getString("notif_tone", "chime") ?: "chime") }
    var respectRinger by remember { mutableStateOf(prefs.getBoolean("respect_ringer", true)) }
    var githubRepo by remember { mutableStateOf(prefs.getString("github_repo", BuildConfig.GITHUB_REPO) ?: BuildConfig.GITHUB_REPO) }
    var checkingUpdates by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var bannerText by remember { mutableStateOf<Pair<String, String>?>(null) }

    val prayerLog = remember {
        mutableStateMapOf<String, PrayerStatus>().apply {
            prefs.all.forEach { (k, v) ->
                if (k.startsWith("log_") && v is String) {
                    val status = PrayerStatus.entries.firstOrNull { it.displayEn == v }
                    if (status != null) put(k.removePrefix("log_"), status)
                }
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                prefs.all.forEach { (k, v) ->
                    if (k.startsWith("log_") && v is String) {
                        val status = PrayerStatus.entries.firstOrNull { it.displayEn == v }
                        if (status != null) prayerLog[k.removePrefix("log_")] = status
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val gpsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true || result[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            fetchGps(context) { newLat, newLng, name ->
                lat = newLat
                lng = newLng
                cityName = name
                prefs.edit().putFloat("lat", newLat.toFloat()).putFloat("lng", newLng.toFloat()).putString("city_name", name).apply()
                syncWidgets(context)
            }
        }
    }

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
    val activeRaw = PrayerEngine.activeState(nowMs, schedule)
    val active = if (simulateProhibited) activeRaw.copy(prohibited = ProhibitedReason.ZAWAL) else activeRaw

    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    LaunchedEffect(themeMode, colorSource, customPalette, active.phase, active.prohibited != null) {
        prefs.edit()
            .putString("theme_mode", themeMode.name)
            .putString("color_source", colorSource.name)
            .putString("custom_palette", customPalette.name)
            .putString("active_phase", active.phase)
            .putBoolean("is_prohibited", active.prohibited != null)
            .apply()
        syncWidgets(context)
    }

    val setPrayerStatus: (String, WaqtId, PrayerStatus) -> Unit = { dateKey, waqt, status ->
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val key = "${dateKey}_${waqt.name}"
        prayerLog[key] = status
        prefs.edit()
            .putString("log_$key", status.displayEn)
            .putString("status_${waqt.name}", status.displayEn)
            .apply()
        syncWidgets(context)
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
            Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        // Compact icons-only floating pill navigation matching preview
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
                                shadowElevation = 10.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .width(248.dp)
                                        .height(54.dp)
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf(
                                        Triple(0, "Today", Icons.Rounded.Schedule),
                                        Triple(1, "Tracker", Icons.Rounded.BarChart),
                                        Triple(2, "Qibla", Icons.Rounded.Explore),
                                        Triple(3, "Settings", Icons.Rounded.Settings)
                                    ).forEach { (idx, label, icon) ->
                                        val selected = tab == idx
                                        val bg by animateColorAsState(
                                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            label = "nav_bg"
                                        )
                                        val fg by animateColorAsState(
                                            if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            label = "nav_fg"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .clip(CircleShape)
                                                .background(bg)
                                                .clickable {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    tab = idx
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(22.dp))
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
                                .padding(top = 12.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            when (currentTab) {
                                0 -> ExpressiveTodayScreen(
                                    nowMs = nowMs,
                                    schedule = schedule,
                                    active = active,
                                    cityName = cityName,
                                    langBn = langBn,
                                    darkTheme = darkTheme,
                                    prayerLog = prayerLog,
                                    onSetStatus = { w, s -> setPrayerStatus(schedule.dateKey, w, s) },
                                    onOpenSettings = { tab = 3 }
                                )

                                1 -> ExpressiveTrackerScreen(
                                    nowMs = nowMs,
                                    schedule = schedule,
                                    langBn = langBn,
                                    darkTheme = darkTheme,
                                    prayerLog = prayerLog,
                                    onSetStatus = setPrayerStatus
                                )

                                2 -> ExpressiveQiblaScreen(
                                    cityName = cityName,
                                    lat = lat,
                                    lng = lng,
                                    langBn = langBn,
                                    darkTheme = darkTheme
                                )

                                3 -> ExpressiveSettingsScreen(
                                    themeMode = themeMode,
                                    onThemeMode = { themeMode = it },
                                    colorSource = colorSource,
                                    onColorSource = { colorSource = it },
                                    customPalette = customPalette,
                                    onCustomPalette = { customPalette = it },
                                    simulateProhibited = simulateProhibited,
                                    onSimulateProhibited = { simulateProhibited = it },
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
                                    selectedCityName = cityName,
                                    onSelectCity = { city ->
                                        cityName = city.name
                                        lat = city.lat
                                        lng = city.lng
                                        prefs.edit().putString("city_name", city.name).putFloat("lat", city.lat.toFloat()).putFloat("lng", city.lng.toFloat()).apply()
                                        syncWidgets(context)
                                    },
                                    onRequestGps = {
                                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                                        if (fine == PackageManager.PERMISSION_GRANTED) {
                                            fetchGps(context) { newLat, newLng, name ->
                                                lat = newLat; lng = newLng; cityName = name
                                                prefs.edit().putFloat("lat", newLat.toFloat()).putFloat("lng", newLng.toFloat()).putString("city_name", name).apply()
                                                syncWidgets(context)
                                            }
                                        } else {
                                            gpsLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                        }
                                    },
                                    calcMethod = calcMethod,
                                    onCalcMethod = {
                                        calcMethod = it
                                        prefs.edit().putString("calc_method", it.name).apply()
                                        syncWidgets(context)
                                    },
                                    madhab = madhab,
                                    onMadhab = {
                                        madhab = it
                                        prefs.edit().putString("madhab", it.name).apply()
                                        syncWidgets(context)
                                    },
                                    reminderMinutes = reminderMinutes,
                                    onReminderMinutes = {
                                        reminderMinutes = it
                                        prefs.edit().putInt("rem_min", it).apply()
                                    },
                                    alertMode = alertMode,
                                    onAlertMode = {
                                        alertMode = it
                                        prefs.edit().putString("alert_mode", it).apply()
                                    },
                                    notificationTone = notificationTone,
                                    onNotificationTone = {
                                        notificationTone = it
                                        prefs.edit().putString("notif_tone", it).apply()
                                        playPreviewAlert(context, "sound", respectRinger)
                                    },
                                    respectRinger = respectRinger,
                                    onRespectRinger = {
                                        respectRinger = it
                                        prefs.edit().putBoolean("respect_ringer", it).apply()
                                    },
                                    onPreviewNotification = {
                                        playPreviewAlert(context, alertMode, respectRinger)
                                        val title = if (langBn) {
                                            "${active.waqt.displayBn} শেষ হতে ${PrayerEngine.bnDigits(reminderMinutes.toString())} মিনিট বাকি"
                                        } else {
                                            "${active.waqt.displayEn} ending in $reminderMinutes min"
                                        }
                                        val body = if (langBn) "সময় শেষ হওয়ার আগে নামাজ আদায় করুন।" else "Take a quiet moment to complete your prayer."
                                        bannerText = title to body
                                        scope.launch {
                                            delay(3600L)
                                            bannerText = null
                                        }
                                    },
                                    githubRepo = githubRepo,
                                    onGithubRepo = {
                                        githubRepo = it
                                        prefs.edit().putString("github_repo", it).apply()
                                    },
                                    checkingUpdates = checkingUpdates,
                                    updateMessage = updateMessage,
                                    onCheckUpdate = {
                                        scope.launch {
                                            checkingUpdates = true
                                            updateMessage = "Checking GitHub Releases..."
                                            val result = GitHubUpdater.checkLatestRelease(githubRepo, BuildConfig.VERSION_NAME)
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
                        }
                    }
                }

                // Sliding Android Heads-Up Notification Preview Banner
                AnimatedVisibility(
                    visible = bannerText != null,
                    enter = slideInVertically { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    bannerText?.let { (title, body) ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = RoundedCornerShape(24.dp),
                            shadowElevation = 12.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (langBn) "তাওয়াক্কুল · এখন" else "Tawakkul · now",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                                    )
                                    Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                                    Text(body, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveTodayScreen(
    nowMs: Long,
    schedule: DailySchedule,
    active: ActiveWaqtState,
    cityName: String,
    langBn: Boolean,
    darkTheme: Boolean,
    prayerLog: Map<String, PrayerStatus>,
    onSetStatus: (WaqtId, PrayerStatus) -> Unit,
    onOpenSettings: () -> Unit
) {
    val greg = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(nowMs))
    val hijri = "${schedule.hijriDay} ${PrayerEngine.hijriMonthsEn[schedule.hijriMonth]} ${schedule.hijriYear}"
    val (solarRatio, isDay) = remember(nowMs / 60_000L, schedule) { PrayerEngine.solarArcRatio(nowMs, schedule) }
    var expandedWaqt by remember { mutableStateOf<WaqtId?>(active.waqt) }

    val animatedProgress by animateFloatAsState(
        targetValue = active.progress.coerceIn(0.03f, 0.98f),
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "waqt_progress"
    )
    val spin = rememberInfiniteTransition(label = "hero_spin")
    val spinDeg by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(48000, easing = LinearEasing), RepeatMode.Restart),
        label = "hero_spin_deg"
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Header Row with Date + Location Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (langBn) PrayerEngine.bnDigits(greg) else greg,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (langBn) PrayerEngine.bnDigits(hijri) else hijri,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CircleShape,
                modifier = Modifier.clickable(onClick = onOpenSettings)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.LocationOn, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(cityName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }

        // SIGNATURE HERO CARD: Sun-Arc Dome + CircularWavyProgressIndicator + Scalloped Core
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(36.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (langBn) active.waqt.displayBn else active.waqt.displayEn,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = (if (langBn) "শেষ " else "Ends ") + PrayerEngine.formatTimeLocalized(active.windowEnd, langBn),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = if (langBn) "${PrayerEngine.bnDigits((active.progress * 100).toInt().toString())}%" else "${(active.progress * 100).toInt()}%",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                // Celestial Solar Sky Dome Canvas with dashed horizon + prohibited markers
                val primaryColor = MaterialTheme.colorScheme.primary
                val onContainer = MaterialTheme.colorScheme.onPrimaryContainer
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val baseLineY = h - 8.dp.toPx()
                    drawLine(
                        color = onContainer.copy(alpha = 0.22f),
                        start = Offset(8.dp.toPx(), baseLineY),
                        end = Offset(w - 8.dp.toPx(), baseLineY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                    val arcPath = Path().apply {
                        moveTo(18.dp.toPx(), baseLineY)
                        quadraticTo(w / 2f, -h * 0.48f, w - 18.dp.toPx(), baseLineY)
                    }
                    drawPath(
                        arcPath,
                        color = onContainer.copy(alpha = 0.28f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Prohibited window markers (sunrise, sunset, zawal)
                    val burgundy = Color(0xFF7B112B)
                    drawCircle(burgundy, radius = 3.5.dp.toPx(), center = Offset(22.dp.toPx(), baseLineY - 3.dp.toPx()))
                    drawCircle(burgundy, radius = 3.5.dp.toPx(), center = Offset(w - 22.dp.toPx(), baseLineY - 3.dp.toPx()))
                    drawArc(
                        color = burgundy,
                        startAngle = 260f,
                        sweepAngle = 20f,
                        useCenter = false,
                        topLeft = Offset(w / 2f - 48.dp.toPx(), 4.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(96.dp.toPx(), 42.dp.toPx()),
                        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val orbX = 18.dp.toPx() + solarRatio * (w - 36.dp.toPx())
                    val orbY = baseLineY - sin(solarRatio * PI).toFloat() * (h - 18.dp.toPx())
                    drawCircle(primaryColor.copy(alpha = 0.22f), radius = 13.dp.toPx(), center = Offset(orbX, orbY))
                    drawCircle(primaryColor, radius = 8.dp.toPx(), center = Offset(orbX, orbY))
                }

                // Smooth CircularWavyProgressIndicator + Spinning Scalloped Cookie Core
                val density = LocalDensity.current
                val heroRingStroke = remember(density) {
                    with(density) { Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round) }
                }
                val heroTrackStroke = remember(density) {
                    with(density) { Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round) }
                }
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(218.dp)) {
                    CircularWavyProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.size(212.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                        stroke = heroRingStroke,
                        trackStroke = heroTrackStroke,
                        wavelength = 32.dp,
                        waveSpeed = 28.dp,
                        gapSize = 6.dp,
                        amplitude = { p -> if (p <= 0.02f || p >= 0.98f) 0f else 1f }
                    )
                    Box(
                        modifier = Modifier
                            .size(152.dp)
                            .clickable {
                                val key = "${schedule.dateKey}_${active.waqt.name}"
                                val cur = prayerLog[key]
                                val next = when (cur) {
                                    PrayerStatus.IN_TIME -> PrayerStatus.QAZA
                                    PrayerStatus.QAZA -> PrayerStatus.MISSED
                                    else -> PrayerStatus.IN_TIME
                                }
                                onSetStatus(active.waqt, next)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .rotate(spinDeg)
                                .clip(MaterialShapes.Cookie12Sided.toShape())
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = when {
                                    active.prohibited != null -> if (langBn) "নিষিদ্ধ" else "Prohibited"
                                    else -> if (langBn) "বাকি সময়" else "Remaining"
                                },
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = PrayerEngine.formatHmsLocalized(active.remainingMs, langBn),
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.SansSerif,
                                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum")
                            )
                            Text(
                                text = (if (langBn) "পরবর্তী: ${active.nextWaqt.displayBn}" else "Next: ${active.nextWaqt.displayEn}"),
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (active.prohibited != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (langBn) "নামাজের নিষিদ্ধ সময় — শেষ হওয়া পর্যন্ত অপেক্ষা করুন" else "Prohibited prayer time — please wait until this window ends",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 4 Alternating Sculptural Key-Time Tiles
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KeyTimeTile(
                label = if (langBn) "সূর্যোদয়" else "Sunrise",
                time = PrayerEngine.formatTimeLocalized(schedule.sunrise, langBn),
                bg = MaterialTheme.colorScheme.secondaryContainer,
                fg = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
                icon = { Icon(Icons.Rounded.WbTwilight, null, modifier = Modifier.size(20.dp)) },
                modifier = Modifier.weight(1f)
            )
            KeyTimeTile(
                label = if (langBn) "সূর্যাস্ত" else "Sunset",
                time = PrayerEngine.formatTimeLocalized(schedule.maghrib, langBn),
                bg = MaterialTheme.colorScheme.tertiaryContainer,
                fg = MaterialTheme.colorScheme.onTertiaryContainer,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 32.dp, bottomEnd = 32.dp),
                icon = { Icon(Icons.Rounded.WbTwilight, null, modifier = Modifier.size(20.dp)) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KeyTimeTile(
                label = if (langBn) "সেহরির শেষ" else "Sahri End",
                time = PrayerEngine.formatTimeLocalized(schedule.fajr, langBn),
                bg = MaterialTheme.colorScheme.surfaceContainerHigh,
                fg = MaterialTheme.colorScheme.onSurface,
                shape = RoundedCornerShape(28.dp),
                icon = { Icon(Icons.Rounded.NightsStay, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) },
                modifier = Modifier.weight(1f)
            )
            KeyTimeTile(
                label = if (langBn) "ইফতার" else "Iftar",
                time = PrayerEngine.formatTimeLocalized(schedule.maghrib, langBn),
                bg = MaterialTheme.colorScheme.surfaceContainerHigh,
                fg = MaterialTheme.colorScheme.onSurface,
                shape = CircleShape,
                icon = { Icon(Icons.Rounded.WbSunny, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) },
                modifier = Modifier.weight(1f)
            )
        }

        // Grouped Expandable Expressive Waqt Rows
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
                val isExpanded = expandedWaqt == waqt
                val explicit = prayerLog["${schedule.dateKey}_${waqt.name}"]
                val eff = explicit ?: if (PrayerEngine.isWaqtEnded(waqt, nowMs, schedule)) PrayerStatus.MISSED else null

                val shape = if (isExpanded) RoundedCornerShape(26.dp)
                else RoundedCornerShape(
                    topStart = if (isFirst) 26.dp else 10.dp,
                    topEnd = if (isFirst) 26.dp else 10.dp,
                    bottomStart = if (isLast) 26.dp else 10.dp,
                    bottomEnd = if (isLast) 26.dp else 10.dp
                )

                Surface(
                    shape = shape,
                    color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedWaqt = if (isExpanded) null else waqt }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(if (isCurrent) CircleShape else RoundedCornerShape(12.dp))
                                        .background(
                                            if (isCurrent) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceContainerLow
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = (if (langBn) waqt.displayBn else waqt.displayEn).take(1),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column {
                                    Text(if (langBn) waqt.displayBn else waqt.displayEn, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = eff?.let { if (langBn) it.displayBn else it.displayEn }
                                            ?: if (isCurrent) (if (langBn) "চলমান" else "Active") else (if (langBn) "পরবর্তী" else "Upcoming"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = eff?.let { statusSolid(it, darkTheme) } ?: MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = PrayerEngine.formatTimeLocalized(times[waqt] ?: 0L, langBn),
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                                )
                                StatusShapeBadge(status = eff, darkTheme = darkTheme, sizeDp = 22)
                            }
                        }

                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PrayerStatus.entries.forEach { st ->
                                    val selected = explicit == st
                                    val bg by animateColorAsState(
                                        if (selected) statusSolid(st, darkTheme) else statusContainer(st, darkTheme),
                                        label = "st_bg"
                                    )
                                    val fg by animateColorAsState(
                                        if (selected) statusOnSolid(st, darkTheme) else statusOnContainer(st, darkTheme),
                                        label = "st_fg"
                                    )
                                    val icon = when (st) {
                                        PrayerStatus.IN_TIME -> Icons.Rounded.CheckCircle
                                        PrayerStatus.QAZA -> Icons.Rounded.AccessTime
                                        PrayerStatus.MISSED -> Icons.Rounded.Close
                                    }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(if (selected) RoundedCornerShape(14.dp) else CircleShape)
                                            .background(bg)
                                            .clickable { onSetStatus(waqt, st) },
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(icon, null, tint = fg, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (langBn) st.displayBn else st.displayEn,
                                            color = fg,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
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
private fun KeyTimeTile(
    label: String,
    time: String,
    bg: Color,
    fg: Color,
    shape: androidx.compose.ui.graphics.Shape,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(color = bg, contentColor = fg, shape = shape, modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.78f))
                Text(
                    text = time,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.SansSerif
                )
            }
            icon()
        }
    }
}
