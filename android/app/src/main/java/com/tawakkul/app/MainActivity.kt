package com.tawakkul.app

import android.Manifest
import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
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
    WidgetScheduler.scheduleNext(context)
}

@SuppressLint("MissingPermission")
private fun fetchGpsOneShot(
    context: Context,
    onResult: (Double, Double, String) -> Unit,
    onComplete: () -> Unit
) {
    val cts = CancellationTokenSource()
    try {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    onResult(loc.latitude, loc.longitude, "Current GPS")
                } else {
                    fused.lastLocation.addOnSuccessListener { last ->
                        if (last != null) {
                            onResult(last.latitude, last.longitude, "Current GPS")
                        }
                    }
                }
            }
            .addOnCompleteListener {
                // Immediately release GPS request once a fix (or failure) completes
                cts.cancel()
                onComplete()
            }
    } catch (_: Exception) {
        cts.cancel()
        onComplete()
    }
}

private fun formatCoords(lat: Double, lng: Double): String {
    val ns = if (lat >= 0) "N" else "S"
    val ew = if (lng >= 0) "E" else "W"
    return String.format(Locale.US, "%.2f° %s, %.2f° %s", kotlin.math.abs(lat), ns, kotlin.math.abs(lng), ew)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TawakkulExpressiveApp() {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = remember { context.getSharedPreferences(QuickTrackerWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE) }
    val restoredOnStartup = remember { TawakkulBackup.restoreIfNeeded(context, prefs) }
    val scope = rememberCoroutineScope()

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val initialTodayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis())) }
    var trackingStartDate by remember { mutableStateOf(TawakkulBackup.ensureTrackingStartDate(prefs, initialTodayKey)) }
    var backupMessage by remember {
        mutableStateOf(if (restoredOnStartup) "Restored saved prayer records" else null)
    }
    var tab by remember { mutableIntStateOf(0) }
    var navCompact by remember { mutableStateOf(false) }
    var themeMode by remember {
        mutableStateOf(
            runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", "DARK") ?: "DARK") }.getOrDefault(ThemeMode.DARK)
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
    var previewPhase by remember { mutableStateOf<String?>(null) }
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
    var isGpsActive by remember {
        mutableStateOf(
            prefs.getString("location_mode", "manual") == "gps" ||
                (prefs.getString("city_name", "Dhaka") == "Current GPS")
        )
    }
    var gpsBusy by remember { mutableStateOf(false) }
    var gpsCoordsText by remember {
        mutableStateOf(
            if (prefs.getString("location_mode", "manual") == "gps") {
                formatCoords(prefs.getFloat("lat", 23.8103f).toDouble(), prefs.getFloat("lng", 90.4125f).toDouble())
            } else {
                null
            }
        )
    }
    var reminderEnabled by remember { mutableStateOf(prefs.getBoolean(WaqtReminderService.PREF_REMINDER_ENABLED, false)) }
    var reminderMinutes by remember { mutableIntStateOf(prefs.getInt("rem_min", 15)) }
    var alertMode by remember { mutableStateOf(prefs.getString("alert_mode", "sound") ?: "sound") }
    var notificationTone by remember { mutableStateOf(prefs.getString("notif_tone", "chime") ?: "chime") }
    val respectRinger = prefs.getBoolean("respect_ringer", true)
    var pendingEnableReminders by remember { mutableStateOf(false) }

    var updateState by remember { mutableStateOf(UpdateUiState.IDLE) }
    var updateTag by remember { mutableStateOf<String?>(null) }
    var updateNotes by remember { mutableStateOf<String?>(null) }
    var updateSizeBytes by remember { mutableLongStateOf(0L) }
    var downloadFraction by remember { mutableFloatStateOf(0f) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var latestRelease by remember { mutableStateOf<ReleaseInfo?>(null) }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var pendingPreviewNotification by remember { mutableStateOf<Pair<String, String>?>(null) }
    var driveConnected by remember { mutableStateOf(GoogleDriveBackup.getCachedToken() != null) }
    var driveBusy by remember { mutableStateOf(false) }
    var driveNeedsReauth by remember { mutableStateOf(false) }
    var driveError by remember { mutableStateOf<String?>(null) }
    var driveMeta by remember { mutableStateOf<DriveBackupMeta?>(null) }

    val prayerLog = remember {
        mutableStateMapOf<String, PrayerStatus>().apply {
            prefs.all.forEach { (k, v) ->
                if (k.startsWith("log_") && v is String && v != TawakkulBackup.BLANK_SENTINEL) {
                    val status = PrayerStatus.entries.firstOrNull { it.displayEn == v }
                    if (status != null) put(k.removePrefix("log_"), status)
                }
            }
        }
    }
    val clearedKeys = remember {
        mutableStateMapOf<String, Boolean>().apply {
            prefs.all.forEach { (k, v) ->
                if (k.startsWith("log_") && v == TawakkulBackup.BLANK_SENTINEL) {
                    put(k.removePrefix("log_"), true)
                }
            }
        }
    }

    val reloadLogsFromPrefs: () -> Unit = {
        prayerLog.clear()
        clearedKeys.clear()
        prefs.all.forEach { (k, v) ->
            if (k.startsWith("log_") && v is String) {
                val entryKey = k.removePrefix("log_")
                if (v == TawakkulBackup.BLANK_SENTINEL) {
                    clearedKeys[entryKey] = true
                } else {
                    val status = PrayerStatus.entries.firstOrNull { it.displayEn == v }
                    if (status != null) prayerLog[entryKey] = status
                }
            }
        }
        val currentDateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis()))
        trackingStartDate = TawakkulBackup.ensureTrackingStartDate(prefs, currentDateKey)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> reloadLogsFromPrefs()
                Lifecycle.Event.ON_STOP -> TawakkulBackup.saveSnapshot(context, prefs)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val triggerOneShotGps: () -> Unit = {
        gpsBusy = true
        fetchGpsOneShot(
            context = context,
            onResult = { newLat, newLng, name ->
                lat = newLat
                lng = newLng
                cityName = name
                isGpsActive = true
                gpsCoordsText = formatCoords(newLat, newLng)
                prefs.edit()
                    .putFloat("lat", newLat.toFloat())
                    .putFloat("lng", newLng.toFloat())
                    .putString("city_name", name)
                    .putString("location_mode", "gps")
                    .apply()
                TawakkulHaptics.confirm(view)
                syncWidgets(context)
            },
            onComplete = { gpsBusy = false }
        )
    }

    val gpsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true || result[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            triggerOneShotGps()
        } else {
            gpsBusy = false
            TawakkulHaptics.reject(view)
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val pending = pendingPreviewNotification
        pendingPreviewNotification = null
        if (granted && pending != null) {
            NotificationTonePlayer.playTone(context, notificationTone, alertMode, respectRinger)
            NotificationTonePlayer.postSystemNotification(context, pending.first, pending.second, 4042)
        }
        if (pendingEnableReminders) {
            pendingEnableReminders = false
            if (granted) {
                reminderEnabled = true
                prefs.edit().putBoolean(WaqtReminderService.PREF_REMINDER_ENABLED, true).apply()
                ReminderScheduler.sync(context)
            } else {
                reminderEnabled = false
                prefs.edit().putBoolean(WaqtReminderService.PREF_REMINDER_ENABLED, false).apply()
                ReminderScheduler.sync(context)
                TawakkulHaptics.reject(view)
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            TawakkulBackup.exportToUri(context, prefs, uri)
                .onSuccess { count ->
                    TawakkulHaptics.confirm(view)
                    backupMessage = if (langBn) {
                        "${PrayerEngine.bnDigits(count.toString())}টি এন্ট্রি এক্সপোর্ট হয়েছে"
                    } else {
                        "Exported $count prayer records"
                    }
                }
                .onFailure {
                    TawakkulHaptics.reject(view)
                    backupMessage = if (langBn) "ব্যাকআপ এক্সপোর্ট ব্যর্থ" else "Export failed"
                }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            TawakkulBackup.importFromUri(context, prefs, uri)
                .onSuccess { count ->
                    reloadLogsFromPrefs()
                    themeMode = runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", themeMode.name) ?: themeMode.name) }.getOrDefault(themeMode)
                    colorSource = runCatching { ColorSource.valueOf(prefs.getString("color_source", colorSource.name) ?: colorSource.name) }.getOrDefault(colorSource)
                    customPalette = runCatching { CustomPalette.valueOf(prefs.getString("custom_palette", customPalette.name) ?: customPalette.name) }.getOrDefault(customPalette)
                    langBn = prefs.getBoolean("lang_bn", langBn)
                    fontScale = prefs.getFloat("font_scale", fontScale)
                    calcMethod = runCatching { CalcMethod.valueOf(prefs.getString("calc_method", calcMethod.name) ?: calcMethod.name) }.getOrDefault(calcMethod)
                    madhab = runCatching { Madhab.valueOf(prefs.getString("madhab", madhab.name) ?: madhab.name) }.getOrDefault(madhab)
                    cityName = prefs.getString("city_name", cityName) ?: cityName
                    lat = prefs.getFloat("lat", lat.toFloat()).toDouble()
                    lng = prefs.getFloat("lng", lng.toFloat()).toDouble()
                    isGpsActive = prefs.getString("location_mode", "manual") == "gps" || cityName == "Current GPS"
                    gpsCoordsText = if (isGpsActive) formatCoords(lat, lng) else null
                    reminderEnabled = prefs.getBoolean(WaqtReminderService.PREF_REMINDER_ENABLED, reminderEnabled)
                    reminderMinutes = prefs.getInt("rem_min", reminderMinutes)
                    alertMode = prefs.getString("alert_mode", alertMode) ?: alertMode
                    notificationTone = prefs.getString("notif_tone", notificationTone) ?: notificationTone
                    ReminderScheduler.sync(context)
                    syncWidgets(context)
                    TawakkulHaptics.confirm(view)
                    backupMessage = if (langBn) {
                        "${PrayerEngine.bnDigits(count.toString())}টি এন্ট্রি রিস্টোর হয়েছে"
                    } else {
                        "Restored $count prayer records"
                    }
                }
                .onFailure {
                    TawakkulHaptics.reject(view)
                    backupMessage = if (langBn) "ফাইল পড়া যায়নি" else "Couldn't read backup file"
                }
        }
    }

    val refreshDriveMeta: (String) -> Unit = { token ->
        scope.launch {
            driveBusy = true
            driveError = null
            GoogleDriveBackup.getBackupMeta(token)
                .onSuccess { meta ->
                    driveMeta = meta
                    driveNeedsReauth = false
                }
                .onFailure { err ->
                    if (err is DriveApiException && err.code == 401) {
                        GoogleDriveBackup.clearToken()
                        driveConnected = false
                        driveNeedsReauth = true
                        driveError = if (langBn) "সেশনের মেয়াদ শেষ হয়েছে — আবার সংযুক্ত করুন।" else "Session expired — please reconnect Google Drive."
                    } else {
                        driveError = err.message ?: "Could not check Google Drive."
                    }
                    TawakkulHaptics.reject(view)
                }
            driveBusy = false
        }
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        when (val outcome = GoogleDriveBackup.handleAuthorizationResult(context, result.data)) {
            is DriveAuthOutcome.Authorized -> {
                driveConnected = true
                driveNeedsReauth = false
                driveError = null
                TawakkulHaptics.confirm(view)
                refreshDriveMeta(outcome.accessToken)
            }
            is DriveAuthOutcome.Failed -> {
                driveBusy = false
                driveError = outcome.message
                TawakkulHaptics.reject(view)
            }
            is DriveAuthOutcome.ResolutionRequired -> {
                driveBusy = false
            }
        }
    }

    val startDriveSignIn: () -> Unit = {
        driveBusy = true
        driveError = null
        GoogleDriveBackup.requestAuthorization(context) { outcome ->
            when (outcome) {
                is DriveAuthOutcome.Authorized -> {
                    driveConnected = true
                    driveNeedsReauth = false
                    TawakkulHaptics.confirm(view)
                    refreshDriveMeta(outcome.accessToken)
                }
                is DriveAuthOutcome.ResolutionRequired -> {
                    val req = IntentSenderRequest.Builder(outcome.pendingIntent.intentSender).build()
                    driveAuthLauncher.launch(req)
                }
                is DriveAuthOutcome.Failed -> {
                    driveBusy = false
                    driveError = outcome.message
                    TawakkulHaptics.reject(view)
                }
            }
        }
    }

    LaunchedEffect(lifecycleOwner, tab) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(if (tab == 0) 1000L else 15_000L)
            }
        }
    }

    val tzHours = remember(nowMs / 60_000L) {
        TimeZone.getDefault().getOffset(nowMs) / 3_600_000.0
    }
    val schedule = remember(nowMs / 60_000L, lat, lng, calcMethod, madhab) {
        PrayerEngine.calculate(nowMs, lat, lng, tzHours, calcMethod, madhab)
    }
    val active = remember(nowMs / 1000L, schedule) {
        PrayerEngine.activeState(nowMs, schedule)
    }
    val effectivePhase = previewPhase ?: active.phase

    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    LaunchedEffect(themeMode, colorSource, customPalette, effectivePhase, active.prohibited != null, langBn) {
        prefs.edit()
            .putString("theme_mode", themeMode.name)
            .putString("color_source", colorSource.name)
            .putString("custom_palette", customPalette.name)
            .putString("active_phase", effectivePhase)
            .putBoolean("is_prohibited", previewPhase == null && active.prohibited != null)
            .putBoolean("lang_bn", langBn)
            .apply()
        syncWidgets(context)
    }

    LaunchedEffect(reminderEnabled, reminderMinutes, alertMode, notificationTone, lat, lng, calcMethod, madhab, langBn) {
        ReminderScheduler.sync(context)
    }

    val setPrayerStatus: (String, WaqtId, PrayerStatus) -> Unit = { dateKey, waqt, status ->
        if (dateKey == schedule.dateKey && !PrayerEngine.isWaqtStarted(waqt, nowMs, schedule)) {
            TawakkulHaptics.reject(view)
        } else {
            TawakkulHaptics.forStatus(view, status)
            val key = "${dateKey}_${waqt.name}"
            prayerLog[key] = status
            clearedKeys.remove(key)
            prefs.edit().putString("log_$key", status.displayEn).apply()
            TawakkulBackup.saveSnapshot(context, prefs)
            syncWidgets(context)
        }
    }

    val clearPrayerStatus: (String, WaqtId) -> Unit = { dateKey, waqt ->
        if (dateKey == schedule.dateKey && !PrayerEngine.isWaqtStarted(waqt, nowMs, schedule)) {
            TawakkulHaptics.reject(view)
        } else {
            TawakkulHaptics.tick(view)
            val key = "${dateKey}_${waqt.name}"
            prayerLog.remove(key)
            clearedKeys[key] = true
            prefs.edit().putString("log_$key", TawakkulBackup.BLANK_SENTINEL).apply()
            TawakkulBackup.saveSnapshot(context, prefs)
            syncWidgets(context)
        }
    }

    val baseDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * fontScale)
    ) {
        TawakkulTheme(
            darkTheme = darkTheme,
            colorSource = colorSource,
            customPalette = customPalette,
            prayerPhase = effectivePhase,
            isProhibited = previewPhase == null && active.prohibited != null,
            langBn = langBn
        ) {
            // Edge-to-edge Box providing onBackground LocalContentColor so dark-mode text is ALWAYS crisp
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    LaunchedEffect(tab) {
                        navCompact = false
                    }
                    AnimatedContent(
                        targetState = tab,
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp),
                        label = "expressive_tabs"
                    ) { currentTab ->
                        val scrollState = rememberScrollState()
                        LaunchedEffect(scrollState) {
                            var prev = scrollState.value
                            snapshotFlow { scrollState.value }.collect { cur ->
                                val delta = cur - prev
                                if (cur < 40) {
                                    navCompact = false
                                } else if (delta > 14) {
                                    navCompact = true
                                } else if (delta < -14) {
                                    navCompact = false
                                }
                                prev = cur
                            }
                        }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(top = 8.dp, bottom = 104.dp)
                            .navigationBarsPadding(),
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
                                clearedKeys = clearedKeys,
                                onSetStatus = { w, s -> setPrayerStatus(schedule.dateKey, w, s) },
                                onClearStatus = { w -> clearPrayerStatus(schedule.dateKey, w) },
                                onOpenSettings = { tab = 3 }
                            )

                            1 -> ExpressiveTrackerScreen(
                                nowMs = nowMs,
                                schedule = schedule,
                                langBn = langBn,
                                darkTheme = darkTheme,
                                prayerLog = prayerLog,
                                trackingStartDate = trackingStartDate,
                                clearedKeys = clearedKeys,
                                onSetStatus = setPrayerStatus,
                                onClearStatus = clearPrayerStatus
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
                                previewPhase = previewPhase,
                                onPreviewPhase = { previewPhase = it },
                                langBn = langBn,
                                onLangBn = { langBn = it },
                                fontScale = fontScale,
                                onFontScale = {
                                    fontScale = it
                                    prefs.edit().putFloat("font_scale", it).apply()
                                },
                                selectedCityName = cityName,
                                isGpsActive = isGpsActive,
                                gpsCoordsText = gpsCoordsText,
                                gpsBusy = gpsBusy,
                                onSelectCity = { city ->
                                    cityName = city.name
                                    lat = city.lat
                                    lng = city.lng
                                    isGpsActive = false
                                    gpsCoordsText = null
                                    prefs.edit()
                                        .putString("city_name", city.name)
                                        .putFloat("lat", city.lat.toFloat())
                                        .putFloat("lng", city.lng.toFloat())
                                        .putString("location_mode", "manual")
                                        .apply()
                                    TawakkulBackup.saveSnapshot(context, prefs)
                                    syncWidgets(context)
                                },
                                onRequestGps = {
                                    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                                    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                                    if (fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED) {
                                        triggerOneShotGps()
                                    } else {
                                        gpsBusy = true
                                        gpsLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                    }
                                },
                                calcMethod = calcMethod,
                                onCalcMethod = {
                                    calcMethod = it
                                    prefs.edit().putString("calc_method", it.name).apply()
                                    TawakkulBackup.saveSnapshot(context, prefs)
                                    syncWidgets(context)
                                },
                                madhab = madhab,
                                onMadhab = {
                                    madhab = it
                                    prefs.edit().putString("madhab", it.name).apply()
                                    TawakkulBackup.saveSnapshot(context, prefs)
                                    syncWidgets(context)
                                },
                                reminderEnabled = reminderEnabled,
                                onReminderEnabled = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        pendingEnableReminders = true
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        reminderEnabled = enabled
                                        prefs.edit().putBoolean(WaqtReminderService.PREF_REMINDER_ENABLED, enabled).apply()
                                        ReminderScheduler.sync(context)
                                    }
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
                                onNotificationTone = { tone ->
                                    notificationTone = tone
                                    prefs.edit().putString("notif_tone", tone).apply()
                                    NotificationTonePlayer.playTone(context, tone, "sound", false)
                                },
                                onPreviewNotification = {
                                    val activeName = PrayerEngine.waqtLabel(active.waqt, schedule.isFriday, langBn)
                                    val title = if (langBn) {
                                        "$activeName শেষ হতে ${PrayerEngine.bnDigits(reminderMinutes.toString())} মিনিট বাকি"
                                    } else {
                                        "$activeName ending in $reminderMinutes min"
                                    }
                                    val body = if (langBn) {
                                        "সময় শেষ হওয়ার আগে নামাজ আদায় করুন।"
                                    } else {
                                        "Take a quiet moment to complete your prayer."
                                    }

                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        pendingPreviewNotification = title to body
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        NotificationTonePlayer.playTone(context, notificationTone, alertMode, respectRinger)
                                        NotificationTonePlayer.postSystemNotification(context, title, body, 4042)
                                    }
                                },
                                updateState = updateState,
                                updateTag = updateTag,
                                updateNotes = updateNotes,
                                updateSizeBytes = updateSizeBytes,
                                downloadFraction = downloadFraction,
                                downloadedBytes = downloadedBytes,
                                totalBytes = totalBytes,
                                updateMessage = updateMessage,
                                onCheckUpdate = {
                                    scope.launch {
                                        updateState = UpdateUiState.CHECKING
                                        updateMessage = if (langBn) "নতুন ভার্সন খোঁজা হচ্ছে…" else "Checking for new releases…"
                                        val result = GitHubUpdater.checkLatestRelease(BuildConfig.VERSION_NAME)
                                        result.onSuccess { info ->
                                            latestRelease = info
                                            updateTag = info.tagName
                                            updateNotes = info.releaseNotes.ifBlank { null }
                                            updateSizeBytes = info.apkSizeBytes
                                            if (info.isNewer && info.apkDownloadUrl != null) {
                                                updateState = UpdateUiState.AVAILABLE
                                                updateMessage = null
                                                TawakkulHaptics.confirm(view)
                                            } else {
                                                updateState = UpdateUiState.UP_TO_DATE
                                                updateMessage = if (langBn) {
                                                    "আপনি সর্বশেষ ভার্সনে (${info.tagName}) আছেন"
                                                } else {
                                                    "You're on the latest version (${info.tagName})"
                                                }
                                            }
                                        }.onFailure { err ->
                                            updateState = UpdateUiState.ERROR
                                            updateMessage = err.message ?: if (langBn) "চেক করা যায়নি" else "Couldn't check for updates"
                                            TawakkulHaptics.reject(view)
                                        }
                                    }
                                },
                                onDownloadUpdate = {
                                    val info = latestRelease ?: return@ExpressiveSettingsScreen
                                    val apkUrl = info.apkDownloadUrl ?: return@ExpressiveSettingsScreen
                                    scope.launch {
                                        updateState = UpdateUiState.DOWNLOADING
                                        downloadFraction = 0f
                                        downloadedBytes = 0L
                                        totalBytes = info.apkSizeBytes
                                        updateMessage = null
                                        val result = GitHubUpdater.downloadApkWithProgress(
                                            context = context,
                                            apkUrl = apkUrl,
                                            expectedSizeBytes = info.apkSizeBytes
                                        ) { got, total, frac ->
                                            downloadedBytes = got
                                            totalBytes = total
                                            downloadFraction = frac
                                        }
                                        result.onSuccess { apkFile ->
                                            downloadedApkFile = apkFile
                                            updateState = UpdateUiState.READY
                                            downloadFraction = 1f
                                            TawakkulBackup.saveSnapshot(context, prefs)
                                            TawakkulHaptics.confirm(view)
                                            val launched = GitHubUpdater.installApk(context, apkFile)
                                            if (!launched) {
                                                updateMessage = if (langBn) {
                                                    "ইনস্টল করতে অনুমতি দিন, তারপর আবার ট্যাপ করুন"
                                                } else {
                                                    "Allow app installs, then tap Install update"
                                                }
                                            }
                                        }.onFailure { err ->
                                            updateState = UpdateUiState.ERROR
                                            updateMessage = err.message ?: if (langBn) "ডাউনলোড ব্যর্থ" else "Download failed"
                                            TawakkulHaptics.reject(view)
                                        }
                                    }
                                },
                                onInstallUpdate = {
                                    val file = downloadedApkFile ?: return@ExpressiveSettingsScreen
                                    TawakkulBackup.saveSnapshot(context, prefs)
                                    val launched = GitHubUpdater.installApk(context, file)
                                    if (!launched) {
                                        updateMessage = if (langBn) {
                                            "ইনস্টল করতে অনুমতি দিন, তারপর আবার ট্যাপ করুন"
                                        } else {
                                            "Allow app installs, then tap Install update"
                                        }
                                    }
                                },
                                backupMessage = backupMessage,
                                onExportBackup = {
                                    exportBackupLauncher.launch("tawakkul-backup-${schedule.dateKey}.json")
                                },
                                onRestoreBackup = {
                                    importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                driveConnected = driveConnected,
                                driveBusy = driveBusy,
                                driveNeedsReauth = driveNeedsReauth,
                                driveError = driveError,
                                driveMeta = driveMeta,
                                onDriveSignIn = startDriveSignIn,
                                onDriveDisconnect = {
                                    GoogleDriveBackup.clearToken()
                                    driveConnected = false
                                    driveNeedsReauth = false
                                    driveMeta = null
                                    driveError = null
                                    backupMessage = if (langBn) "গুগল ড্রাইভ বিচ্ছিন্ন হয়েছে" else "Google Drive disconnected"
                                },
                                onDriveRefresh = {
                                    val token = GoogleDriveBackup.getCachedToken()
                                    if (token.isNullOrBlank()) {
                                        driveNeedsReauth = true
                                    } else {
                                        refreshDriveMeta(token)
                                    }
                                },
                                onDriveBackup = {
                                    val token = GoogleDriveBackup.getCachedToken()
                                    if (token.isNullOrBlank()) {
                                        driveNeedsReauth = true
                                        return@ExpressiveSettingsScreen
                                    }
                                    scope.launch {
                                        driveBusy = true
                                        driveError = null
                                        val payload = TawakkulBackup.buildSnapshotJson(prefs).toString()
                                        GoogleDriveBackup.uploadBackup(token, payload, driveMeta?.id)
                                            .onSuccess { updated ->
                                                driveMeta = updated
                                                TawakkulHaptics.confirm(view)
                                                backupMessage = if (langBn) "গুগল ড্রাইভে ব্যাকআপ সম্পন্ন" else "Backed up to Google Drive app data"
                                            }
                                            .onFailure { err ->
                                                if (err is DriveApiException && err.code == 401) {
                                                    GoogleDriveBackup.clearToken()
                                                    driveConnected = false
                                                    driveNeedsReauth = true
                                                }
                                                driveError = err.message ?: "Google Drive backup failed."
                                                TawakkulHaptics.reject(view)
                                            }
                                        driveBusy = false
                                    }
                                },
                                onDriveRestore = {
                                    val token = GoogleDriveBackup.getCachedToken()
                                    val fileId = driveMeta?.id
                                    if (token.isNullOrBlank()) {
                                        driveNeedsReauth = true
                                        return@ExpressiveSettingsScreen
                                    }
                                    if (fileId.isNullOrBlank()) return@ExpressiveSettingsScreen
                                    scope.launch {
                                        driveBusy = true
                                        driveError = null
                                        GoogleDriveBackup.downloadBackup(token, fileId)
                                            .onSuccess { json ->
                                                val count = TawakkulBackup.applySnapshot(prefs, json, overwriteExisting = true)
                                                TawakkulBackup.saveSnapshot(context, prefs)
                                                reloadLogsFromPrefs()
                                                themeMode = runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", themeMode.name) ?: themeMode.name) }.getOrDefault(themeMode)
                                                colorSource = runCatching { ColorSource.valueOf(prefs.getString("color_source", colorSource.name) ?: colorSource.name) }.getOrDefault(colorSource)
                                                customPalette = runCatching { CustomPalette.valueOf(prefs.getString("custom_palette", customPalette.name) ?: customPalette.name) }.getOrDefault(customPalette)
                                                langBn = prefs.getBoolean("lang_bn", langBn)
                                                fontScale = prefs.getFloat("font_scale", fontScale)
                                                calcMethod = runCatching { CalcMethod.valueOf(prefs.getString("calc_method", calcMethod.name) ?: calcMethod.name) }.getOrDefault(calcMethod)
                                                madhab = runCatching { Madhab.valueOf(prefs.getString("madhab", madhab.name) ?: madhab.name) }.getOrDefault(madhab)
                                                cityName = prefs.getString("city_name", cityName) ?: cityName
                                                lat = prefs.getFloat("lat", lat.toFloat()).toDouble()
                                                lng = prefs.getFloat("lng", lng.toFloat()).toDouble()
                                                isGpsActive = prefs.getString("location_mode", "manual") == "gps" || cityName == "Current GPS"
                                                gpsCoordsText = if (isGpsActive) formatCoords(lat, lng) else null
                                                reminderEnabled = prefs.getBoolean(WaqtReminderService.PREF_REMINDER_ENABLED, reminderEnabled)
                                                reminderMinutes = prefs.getInt("rem_min", reminderMinutes)
                                                alertMode = prefs.getString("alert_mode", alertMode) ?: alertMode
                                                notificationTone = prefs.getString("notif_tone", notificationTone) ?: notificationTone
                                                ReminderScheduler.sync(context)
                                                syncWidgets(context)
                                                TawakkulHaptics.confirm(view)
                                                backupMessage = if (langBn) {
                                                    "${PrayerEngine.bnDigits(count.toString())}টি এন্ট্রি রিস্টোর হয়েছে"
                                                } else {
                                                    "Restored $count prayer records from Drive"
                                                }
                                            }
                                            .onFailure { err ->
                                                if (err is DriveApiException && err.code == 401) {
                                                    GoogleDriveBackup.clearToken()
                                                    driveConnected = false
                                                    driveNeedsReauth = true
                                                }
                                                driveError = err.message ?: "Google Drive restore failed."
                                                TawakkulHaptics.reject(view)
                                            }
                                        driveBusy = false
                                    }
                                },
                                onDriveDelete = {
                                    val token = GoogleDriveBackup.getCachedToken()
                                    val fileId = driveMeta?.id
                                    if (token.isNullOrBlank()) {
                                        driveNeedsReauth = true
                                        return@ExpressiveSettingsScreen
                                    }
                                    if (fileId.isNullOrBlank()) return@ExpressiveSettingsScreen
                                    scope.launch {
                                        driveBusy = true
                                        driveError = null
                                        GoogleDriveBackup.deleteBackup(token, fileId)
                                            .onSuccess {
                                                driveMeta = null
                                                TawakkulHaptics.confirm(view)
                                                backupMessage = if (langBn) "গুগল ড্রাইভ ব্যাকআপ মুছে ফেলা হয়েছে" else "Google Drive backup deleted"
                                            }
                                            .onFailure { err ->
                                                if (err is DriveApiException && err.code == 401) {
                                                    GoogleDriveBackup.clearToken()
                                                    driveConnected = false
                                                    driveNeedsReauth = true
                                                }
                                                driveError = err.message ?: "Could not delete Drive backup."
                                                TawakkulHaptics.reject(view)
                                            }
                                        driveBusy = false
                                    }
                                }
                            )
                        }
                    }
                }

                // Standalone floating pill with zero opaque outer bar — content shows around & below it
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f),
                    shape = CircleShape,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .wrapContentWidth()
                            .height(54.dp)
                            .padding(4.dp)
                            .animateContentSize(MaterialTheme.motionScheme.fastSpatialSpec()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            Triple(0, if (langBn) "আজ" else "Today", Icons.Outlined.Schedule),
                            Triple(1, if (langBn) "হিসাব" else "Tracker", Icons.Outlined.BarChart),
                            Triple(2, if (langBn) "কিবলা" else "Qibla", Icons.Outlined.Explore),
                            Triple(3, if (langBn) "সেটিংস" else "Settings", Icons.Outlined.Settings)
                        ).forEach { (idx, label, icon) ->
                            val selected = tab == idx
                            val bg by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "nav_bg"
                            )
                            val fg by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "nav_fg"
                            )
                            Row(
                                modifier = Modifier
                                    .height(46.dp)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .noRippleClickable {
                                        if (!selected) {
                                            TawakkulHaptics.press(view)
                                            tab = idx
                                        } else {
                                            TawakkulHaptics.tick(view)
                                        }
                                    }
                                    .padding(horizontal = if (selected && !navCompact) 16.dp else 13.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(20.dp))
                                AnimatedVisibility(
                                    visible = selected && !navCompact,
                                    enter = expandHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                                    exit = shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = label,
                                            color = fg,
                                            style = MaterialTheme.typography.labelLarge,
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
    clearedKeys: Map<String, Boolean>,
    onSetStatus: (WaqtId, PrayerStatus) -> Unit,
    onClearStatus: (WaqtId) -> Unit,
    onOpenSettings: () -> Unit
) {
    val view = LocalView.current
    val greg = remember(schedule.dateKey) {
        SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(nowMs))
    }
    val hijri = "${schedule.hijriDay} ${PrayerEngine.hijriMonthsEn[schedule.hijriMonth]} ${schedule.hijriYear}"
    val arc = remember(nowMs / 60_000L, schedule) { PrayerEngine.solarArcInfo(nowMs, schedule) }
    var expandedWaqt by remember { mutableStateOf<WaqtId?>(null) }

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

    val activeWaqtTitle = PrayerEngine.activePeriodLabel(active, schedule.isFriday, langBn)
    val nextWaqtTitle = PrayerEngine.nextPeriodLabel(active, schedule.isFriday, langBn)
    val isProhibited = active.prohibited != null
    val isNafl = active.isNafl && !isProhibited
    val isUrgent = !isProhibited && !isNafl && active.remainingMs in 1L..(15L * 60_000L)
    val allFiveInTime = WaqtId.entries.all { w ->
        prayerLog["${schedule.dateKey}_${w.name}"] == PrayerStatus.IN_TIME
    }
    val celebrateScale = remember { Animatable(1f) }
    val celebrateSpring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    var wasAllFive by remember { mutableStateOf(allFiveInTime) }
    LaunchedEffect(allFiveInTime) {
        if (allFiveInTime && !wasAllFive) {
            TawakkulHaptics.confirm(view)
            celebrateScale.snapTo(0.92f)
            celebrateScale.animateTo(1.12f, animationSpec = tween(180))
            celebrateScale.animateTo(1f, animationSpec = celebrateSpring)
        }
        wasAllFive = allFiveInTime
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Header Row matching Screenshot 1
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (langBn) PrayerEngine.bnDigits(greg) else greg,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (langBn) PrayerEngine.bnDigits(hijri) else hijri,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .noRippleClickable {
                        TawakkulHaptics.press(view)
                        onOpenSettings()
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.Rounded.LocationOn, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                Text(
                    cityName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }

        // SIGNATURE HERO CARD: Exact proportions & colors of Screenshot 1
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(36.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (arc.isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeWaqtTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = (when {
                                    isNafl -> if (langBn) "ইশরাক ও চাশত · শেষ " else "Ishraq & Duha · Ends "
                                    else -> if (langBn) "শেষ " else "Ends "
                                }) + PrayerEngine.formatTimeLocalized(active.windowEnd, langBn),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isUrgent) statusColors(darkTheme).missedContainer
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            )
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (langBn) "${PrayerEngine.bnDigits((active.progress * 100).toInt().toString())}%" else "${(active.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            color = if (isUrgent) statusColors(darkTheme).onMissedContainer else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                // Celestial Solar/Lunar Sky Dome Canvas using exact quadratic Bézier math.
                // Prohibited burgundy windows ONLY appear during daytime (Sunrise, Zawal, Maghrib/Sunset).
                val primaryColor = MaterialTheme.colorScheme.primary
                val onPrimary = MaterialTheme.colorScheme.onPrimary
                val onContainer = MaterialTheme.colorScheme.onPrimaryContainer
                val prohibitedAccent = if (darkTheme) Color(0xFFFF6B8A) else Color(0xFF8C1533)
                val arcPath = remember { Path() }
                val horizonDash = remember { PathEffect.dashPathEffect(floatArrayOf(9f, 8f), 0f) }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val padX = 20.dp.toPx()
                    val baseLineY = h - 10.dp.toPx()
                    val apexY = 18.dp.toPx()
                    val ctrlY = 2f * apexY - baseLineY
                    val x0 = padX
                    val x1 = w - padX
                    val cx = w / 2f

                    fun bezier(t: Float): Offset {
                        val u = 1f - t
                        val bx = u * u * x0 + 2f * u * t * cx + t * t * x1
                        val by = u * u * baseLineY + 2f * u * t * ctrlY + t * t * baseLineY
                        return Offset(bx, by)
                    }

                    fun drawSubArc(tStart: Float, tEnd: Float, color: Color, strokeWidth: Float) {
                        val steps = 28
                        arcPath.reset()
                        for (i in 0..steps) {
                            val t = tStart + (tEnd - tStart) * (i.toFloat() / steps)
                            val pt = bezier(t)
                            if (i == 0) arcPath.moveTo(pt.x, pt.y) else arcPath.lineTo(pt.x, pt.y)
                        }
                        drawPath(arcPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
                    }

                    // Horizon dashed baseline
                    drawLine(
                        color = onContainer.copy(alpha = 0.20f),
                        start = Offset(10.dp.toPx(), baseLineY),
                        end = Offset(w - 10.dp.toPx(), baseLineY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = horizonDash
                    )

                    // Full dome track
                    drawSubArc(0f, 1f, onContainer.copy(alpha = 0.25f), 2.8.dp.toPx())

                    if (arc.isDay) {
                        // Subtle progress sheen along elapsed daylight
                        drawSubArc(0f, arc.ratio, primaryColor.copy(alpha = 0.50f), 3.0.dp.toPx())
                        // All 3 daytime-only prohibited Makruh windows tightly hugging the exact Bézier curve
                        drawSubArc(0f, arc.sunriseEndRatio, prohibitedAccent, 5.dp.toPx())
                        drawSubArc(arc.zawalStartRatio, arc.zawalEndRatio, prohibitedAccent, 5.dp.toPx())
                        drawSubArc(arc.sunsetStartRatio, 1f, prohibitedAccent, 5.dp.toPx())
                    } else {
                        // Nighttime has NO prohibited prayer arc — draw subtle twilight stars instead
                        val starColor = onContainer.copy(alpha = 0.42f)
                        drawCircle(starColor, radius = 1.6.dp.toPx(), center = Offset(w * 0.22f, apexY + 6.dp.toPx()))
                        drawCircle(starColor, radius = 1.2.dp.toPx(), center = Offset(w * 0.42f, apexY - 8.dp.toPx()))
                        drawCircle(starColor, radius = 1.8.dp.toPx(), center = Offset(w * 0.72f, apexY - 2.dp.toPx()))
                        drawCircle(starColor, radius = 1.3.dp.toPx(), center = Offset(w * 0.84f, apexY + 12.dp.toPx()))
                    }

                    // Glowing Sun or Crescent Moon orb exactly on the arc
                    val orb = bezier(arc.ratio)
                    drawCircle(primaryColor.copy(alpha = 0.24f), radius = 15.5.dp.toPx(), center = orb)
                    drawCircle(primaryColor, radius = 10.dp.toPx(), center = orb)
                    if (arc.isDay) {
                        val rayInner = 5.1.dp.toPx()
                        val rayOuter = 7.0.dp.toPx()
                        for (i in 0 until 8) {
                            val ang = i * (PI / 4.0)
                            drawLine(
                                color = onPrimary,
                                start = Offset(orb.x + (cos(ang) * rayInner).toFloat(), orb.y + (sin(ang) * rayInner).toFloat()),
                                end = Offset(orb.x + (cos(ang) * rayOuter).toFloat(), orb.y + (sin(ang) * rayOuter).toFloat()),
                                strokeWidth = 1.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        drawCircle(onPrimary, radius = 3.5.dp.toPx(), center = orb)
                    } else {
                        // Crisp crescent moon (offset inner cutout matched to orb fill)
                        drawCircle(onPrimary, radius = 4.9.dp.toPx(), center = orb)
                        drawCircle(primaryColor, radius = 4.1.dp.toPx(), center = Offset(orb.x + 2.4.dp.toPx(), orb.y - 1.5.dp.toPx()))
                    }
                }

                // Chunky CircularWavyProgressIndicator + Spinning Scalloped Core (NO tap glow!)
                val density = LocalDensity.current
                val heroRingStroke = remember(density) {
                    with(density) { Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round) }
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
                    val heroCoreBg by animateColorAsState(
                        targetValue = if (allFiveInTime) statusColors(darkTheme).inTime else MaterialTheme.colorScheme.primary,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "hero_core_bg"
                    )
                    val heroCoreFg by animateColorAsState(
                        targetValue = if (allFiveInTime) statusColors(darkTheme).onInTime else MaterialTheme.colorScheme.onPrimary,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "hero_core_fg"
                    )
                    val heroCoreShape = if (allFiveInTime) {
                        MaterialShapes.Sunny.toShape()
                    } else {
                        MaterialShapes.Cookie12Sided.toShape()
                    }
                    Box(
                        modifier = Modifier
                            .size(160.dp)
                            .graphicsLayer {
                                scaleX = celebrateScale.value
                                scaleY = celebrateScale.value
                            }
                            .noRippleClickable(pressScale = 0.93f) {
                                if (isProhibited || isNafl) {
                                    TawakkulHaptics.tick(view)
                                } else {
                                    val key = "${schedule.dateKey}_${active.waqt.name}"
                                    val cur = prayerLog[key]
                                    val next = when (cur) {
                                        PrayerStatus.IN_TIME -> PrayerStatus.QAZA
                                        PrayerStatus.QAZA -> PrayerStatus.MISSED
                                        else -> PrayerStatus.IN_TIME
                                    }
                                    onSetStatus(active.waqt, next)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationZ = if (allFiveInTime) -spinDeg else spinDeg
                                }
                                .clip(heroCoreShape)
                                .background(heroCoreBg)
                        )
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = when {
                                    allFiveInTime -> if (langBn) "৫/৫ সম্পন্ন ✓" else "5/5 Complete ✓"
                                    isProhibited -> if (langBn) "নিষিদ্ধ সময়" else "Prohibited"
                                    isNafl -> if (langBn) "নফল বাকি" else "Nafl remaining"
                                    isUrgent -> if (langBn) "শীঘ্রই শেষ" else "Ending soon"
                                    else -> if (langBn) "বাকি সময়" else "Remaining in"
                                },
                                color = heroCoreFg.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (allFiveInTime || isUrgent) FontWeight.ExtraBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            KineticCountdownText(
                                value = PrayerEngine.formatHmsLocalized(active.remainingMs, langBn),
                                color = heroCoreFg,
                                urgent = isUrgent
                            )
                            Text(
                                text = if (langBn) "পরবর্তী: $nextWaqtTitle" else "Next: $nextWaqtTitle",
                                color = heroCoreFg.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (isProhibited) {
                    val reasonText = when (active.prohibited) {
                        ProhibitedReason.SUNRISE -> if (langBn) "সূর্যোদয়ের সময় ফরজ বা নফল নামাজ নিষিদ্ধ" else "Avoid prayer while the sun is rising"
                        ProhibitedReason.ZAWAL -> if (langBn) "যাওয়ালের সময় নামাজ নিষিদ্ধ" else "Avoid prayer at solar zenith (Zawal)"
                        ProhibitedReason.SUNSET -> if (langBn) "সূর্যাস্তের সময় নামাজ নিষিদ্ধ (আজকের আসর ব্যতীত)" else "Avoid new prayers while the sun is setting"
                        null -> ""
                    }
                    if (reasonText.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = reasonText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // 4 Alternating Sculptural Key-Time Tiles matching Screenshot 1
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KeyTimeTile(
                label = if (langBn) "সূর্যোদয়" else "Sunrise",
                time = PrayerEngine.formatTimeLocalized(schedule.sunrise, langBn),
                bg = MaterialTheme.colorScheme.secondaryContainer,
                fg = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
                icon = { SunriseGlyph(color = MaterialTheme.colorScheme.onSecondaryContainer) },
                modifier = Modifier.weight(1f)
            )
            KeyTimeTile(
                label = if (langBn) "সূর্যাস্ত" else "Sunset",
                time = PrayerEngine.formatTimeLocalized(schedule.maghrib, langBn),
                bg = MaterialTheme.colorScheme.tertiaryContainer,
                fg = MaterialTheme.colorScheme.onTertiaryContainer,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 32.dp, bottomEnd = 32.dp),
                icon = { SunsetGlyph(color = MaterialTheme.colorScheme.onTertiaryContainer) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KeyTimeTile(
                label = if (langBn) "সেহরির শেষ" else "Sahri Ends",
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

        // Grouped Expandable Waqt Rows (ZERO tap glow / ripple!)
        val times = remember(schedule) {
            mapOf(
                WaqtId.FAJR to schedule.fajr,
                WaqtId.DHUHR to schedule.dhuhr,
                WaqtId.ASR to schedule.asr,
                WaqtId.MAGHRIB to schedule.maghrib,
                WaqtId.ISHA to schedule.isha
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            WaqtId.entries.forEachIndexed { idx, waqt ->
                val isFirst = idx == 0
                val isLast = idx == WaqtId.entries.lastIndex
                val isCurrent = !isNafl && !isProhibited && waqt == active.waqt
                val started = PrayerEngine.isWaqtStarted(waqt, nowMs, schedule)
                val isExpanded = expandedWaqt == waqt
                val key = "${schedule.dateKey}_${waqt.name}"
                val explicit = prayerLog[key]
                val isCleared = clearedKeys[key] == true
                val eff = if (!started) null else explicit ?: if (isCleared) null else if (PrayerEngine.isWaqtEnded(waqt, nowMs, schedule)) PrayerStatus.MISSED else null

                val topR by animateDpAsState(
                    targetValue = if (isExpanded || isFirst) 26.dp else 10.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "row_top_r"
                )
                val bottomR by animateDpAsState(
                    targetValue = if (isExpanded || isLast) 26.dp else 10.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "row_bot_r"
                )
                val shape = RoundedCornerShape(
                    topStart = topR,
                    topEnd = topR,
                    bottomStart = bottomR,
                    bottomEnd = bottomR
                )
                val rowIconRadius by animateDpAsState(
                    targetValue = if (isCurrent || isExpanded) 19.dp else 12.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "row_icon_r"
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
                                .noRippleClickable(pressScale = 0.98f) {
                                    TawakkulHaptics.segment(view)
                                    expandedWaqt = if (isExpanded) null else waqt
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val waqtName = PrayerEngine.waqtLabel(waqt, schedule.isFriday, langBn)
                            val isJummaRow = waqt == WaqtId.DHUHR && schedule.isFriday
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(rowIconRadius))
                                        .background(
                                            if (isCurrent) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceContainerLow
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = waqtName.take(1),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column {
                                    Text(
                                        text = waqtName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = eff?.let { if (langBn) it.displayBn else it.displayEn }
                                            ?: when {
                                                isJummaRow -> if (langBn) "জুমুআ · যাওয়ালের পর থেকে আসর" else "Congregation · After Zawal until Asr"
                                                isCurrent -> if (langBn) "চলমান" else "Active"
                                                else -> if (langBn) "পরবর্তী" else "Upcoming"
                                            },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = eff?.let { statusSolid(it, darkTheme) } ?: MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = PrayerEngine.formatTimeLocalized(times[waqt] ?: 0L, langBn),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold
                                )
                                when (eff) {
                                    PrayerStatus.IN_TIME -> Icon(Icons.Outlined.CheckCircle, null, tint = statusSolid(eff, darkTheme), modifier = Modifier.size(20.dp))
                                    PrayerStatus.QAZA -> Icon(Icons.Outlined.AccessTime, null, tint = statusSolid(eff, darkTheme), modifier = Modifier.size(20.dp))
                                    PrayerStatus.MISSED -> Icon(Icons.Rounded.Close, null, tint = statusSolid(eff, darkTheme), modifier = Modifier.size(20.dp))
                                    null -> Icon(Icons.Outlined.AccessTime, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f), modifier = Modifier.size(20.dp))
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            if (!started) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.AccessTime,
                                        null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = (if (langBn) "শুরু " else "Starts at ") + PrayerEngine.formatTimeLocalized(times[waqt] ?: 0L, langBn),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                    )
                                }
                            } else {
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
                                                .noRippleCombinedClickable(
                                                    onClick = { onSetStatus(waqt, st) },
                                                    onLongClick = { onClearStatus(waqt) }
                                                ),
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
}

@Composable
private fun KeyTimeTile(
    label: String,
    time: String,
    bg: Color,
    fg: Color,
    shape: Shape,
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
                    fontWeight = FontWeight.ExtraBold
                )
            }
            icon()
        }
    }
}

@Composable
private fun SunriseGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val u = size.minDimension / 24f
        val stroke = Stroke(width = 2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Arrow pointing UP
        drawLine(color, Offset(12f * u, 2f * u), Offset(12f * u, 9f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
        val chevron = Path().apply {
            moveTo(8f * u, 6f * u)
            lineTo(12f * u, 2f * u)
            lineTo(16f * u, 6f * u)
        }
        drawPath(chevron, color, style = stroke)
        // Diagonal rays
        drawLine(color, Offset(4.93f * u, 10.93f * u), Offset(6.34f * u, 12.34f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
        drawLine(color, Offset(19.07f * u, 10.93f * u), Offset(17.66f * u, 12.34f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
        // Half-sun dome resting on horizon
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(8f * u, 14f * u),
            size = Size(8f * u, 8f * u),
            style = stroke
        )
        // Horizon and ground lines
        drawLine(color, Offset(2f * u, 18f * u), Offset(22f * u, 18f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
        drawLine(color, Offset(6f * u, 22f * u), Offset(18f * u, 22f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
    }
}

@Composable
private fun SunsetGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val u = size.minDimension / 24f
        val stroke = Stroke(width = 2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Arrow pointing DOWN
        drawLine(color, Offset(12f * u, 2f * u), Offset(12f * u, 10f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
        val chevron = Path().apply {
            moveTo(8f * u, 6f * u)
            lineTo(12f * u, 10f * u)
            lineTo(16f * u, 6f * u)
        }
        drawPath(chevron, color, style = stroke)
        // Diagonal rays
        drawLine(color, Offset(4.93f * u, 10.93f * u), Offset(6.34f * u, 12.34f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
        drawLine(color, Offset(19.07f * u, 10.93f * u), Offset(17.66f * u, 12.34f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
        // Half-sun dome dipping below horizon
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(8f * u, 14f * u),
            size = Size(8f * u, 8f * u),
            style = stroke
        )
        // Horizon and ground lines
        drawLine(color, Offset(2f * u, 18f * u), Offset(22f * u, 18f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
        drawLine(color, Offset(6f * u, 22f * u), Offset(18f * u, 22f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KineticCountdownText(
    value: String,
    color: Color,
    urgent: Boolean
) {
    val style = MaterialTheme.typography.headlineSmall.copy(
        fontSize = if (urgent) 24.sp else 22.5.sp,
        lineHeight = if (urgent) 29.sp else 27.sp,
        fontWeight = if (urgent) FontWeight.Black else FontWeight.ExtraBold,
        fontFeatureSettings = "tnum",
        letterSpacing = if (urgent) (-0.6).sp else (-0.4).sp
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        value.forEach { ch ->
            if (ch == ':') {
                Text(
                    text = ":",
                    color = color.copy(alpha = 0.72f),
                    style = style,
                    maxLines = 1,
                    softWrap = false
                )
            } else {
                AnimatedContent(
                    targetState = ch,
                    contentAlignment = Alignment.Center,
                    transitionSpec = {
                        (slideInVertically { it / 2 } + fadeIn()) togetherWith
                            (slideOutVertically { -it / 2 } + fadeOut())
                    },
                    label = "countdown_digit"
                ) { digit ->
                    Text(
                        text = digit.toString(),
                        color = color,
                        style = style,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
