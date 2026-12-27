package com.tawakkul.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class UpdateUiState {
    IDLE,
    CHECKING,
    AVAILABLE,
    DOWNLOADING,
    READY,
    UP_TO_DATE,
    ERROR
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.noRippleClickable(
    pressScale: Float = 0.94f,
    onClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressScale else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "press_bounce"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.noRippleCombinedClickable(
    pressScale: Float = 0.93f,
    onClick: () -> Unit,
    onLongClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressScale else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "combined_press_bounce"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick
        )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveQiblaScreen(
    cityName: String,
    lat: Double,
    lng: Double,
    langBn: Boolean,
    darkTheme: Boolean
) {
    val context = LocalContext.current
    val view = LocalView.current
    val (bearing, distance) = remember(lat, lng) { PrayerEngine.calculateQibla(lat, lng) }
    var sensorAzimuth by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(false) }
    var manualHeading by remember { mutableFloatStateOf(bearing.toFloat() - 28f) }
    var wasAligned by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        hasSensor = sensor != null
        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var initialized = false
        var smoothed = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                SensorManager.getOrientation(rotMatrix, orientation)
                val raw = ((orientation[0] * 180f / PI.toFloat()) + 360f) % 360f
                if (!initialized) {
                    smoothed = raw
                    initialized = true
                    sensorAzimuth = smoothed
                    return
                }
                val delta = ((raw - smoothed + 540f) % 360f) - 180f
                if (abs(delta) < 0.35f) return
                smoothed = (smoothed + delta * 0.22f + 360f) % 360f
                sensorAzimuth = smoothed
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> sensor?.let {
                    sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
                }
                Lifecycle.Event.ON_PAUSE -> sm.unregisterListener(listener)
                else -> Unit
            }
        }
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            sensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sm.unregisterListener(listener)
        }
    }

    val activeHeading = if (hasSensor) sensorAzimuth else manualHeading
    val rawDiff = ((bearing.toFloat() - activeHeading + 540f) % 360f) - 180f
    val absDiff = abs(rawDiff)
    val aligned = absDiff <= 6f
    val proximityTier = when {
        aligned -> 3
        absDiff <= 8f -> 2
        absDiff <= 15f -> 1
        else -> 0
    }
    var lastTier by remember { mutableIntStateOf(0) }
    LaunchedEffect(proximityTier) {
        if (proximityTier > lastTier) {
            when (proximityTier) {
                3 -> TawakkulHaptics.confirm(view)
                2 -> TawakkulHaptics.segment(view)
                1 -> TawakkulHaptics.tick(view)
            }
        }
        lastTier = proximityTier
        wasAligned = proximityTier == 3
    }
    val smoothArrowAngle by animateFloatAsState(
        targetValue = bearing.toFloat() - activeHeading,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "qibla_arrow"
    )
    val sc = statusColors(darkTheme)
    val hubColor by animateColorAsState(
        if (aligned) sc.inTime else MaterialTheme.colorScheme.primary,
        label = "hub_color"
    )
    val hubScale by animateFloatAsState(
        targetValue = when (proximityTier) {
            3 -> 1.10f
            2 -> 1.05f
            1 -> 1.02f
            else -> 1f
        },
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "hub_scale"
    )
    val dialSpin = rememberInfiniteTransition(label = "qibla_spin")
    val spinDeg by dialSpin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(48000, easing = LinearEasing), RepeatMode.Restart),
        label = "qibla_spin_deg"
    )
    val proximityPulse by dialSpin.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "qibla_pulse"
    )

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            Text(
                text = if (langBn) "কিবলা নির্ণয়" else "Qibla Finder",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "$cityName · 21.4225° N, 39.8262° E",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(
            color = if (aligned) sc.inTimeContainer else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (aligned) sc.onInTimeContainer else MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(36.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(254.dp)) {
                    val tickColor = if (aligned) sc.onInTimeContainer else MaterialTheme.colorScheme.onPrimaryContainer
                    Canvas(modifier = Modifier.size(250.dp)) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outerR = size.minDimension / 2f - 6.dp.toPx()
                        for (i in 0 until 24) {
                            val deg = i * 15.0 - activeHeading
                            val rad = Math.toRadians(deg - 90.0)
                            val major = i % 6 == 0
                            val inner = outerR - if (major) 15.dp.toPx() else 8.dp.toPx()
                            drawLine(
                                color = if (i == 0) sc.missed else tickColor.copy(alpha = if (major) 0.55f else 0.22f),
                                start = Offset(cx + (cos(rad) * inner).toFloat(), cy + (sin(rad) * inner).toFloat()),
                                end = Offset(cx + (cos(rad) * outerR).toFloat(), cy + (sin(rad) * outerR).toFloat()),
                                strokeWidth = if (major) 3.5.dp.toPx() else 1.8.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    val activeScale = hubScale * (if (proximityTier in 1..2) proximityPulse else 1f)
                    val hubShape = if (aligned) {
                        MaterialShapes.Sunny.toShape()
                    } else {
                        MaterialShapes.Cookie12Sided.toShape()
                    }
                    Box(
                        modifier = Modifier
                            .size(162.dp)
                            .graphicsLayer {
                                scaleX = activeScale
                                scaleY = activeScale
                                rotationZ = if (aligned) -spinDeg else spinDeg
                            }
                            .clip(hubShape)
                            .background(hubColor)
                    )

                    Icon(
                        imageVector = Icons.Rounded.Navigation,
                        contentDescription = "Qibla direction",
                        tint = if (aligned) sc.onInTime else MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .size(72.dp)
                            .rotate(smoothArrowAngle)
                    )
                }

                Surface(
                    color = if (aligned) sc.inTime else MaterialTheme.colorScheme.primary,
                    contentColor = if (aligned) sc.onInTime else MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape
                ) {
                    Text(
                        text = when {
                            aligned -> if (langBn) "কিবলার সঠিক দিকে আছেন" else "Aligned with Qibla"
                            rawDiff > 0 -> if (langBn) "ডানে ${PrayerEngine.bnDigits(rawDiff.roundToInt().toString())}° ঘোরান" else "Turn right ${rawDiff.roundToInt()}°"
                            else -> if (langBn) "বামে ${PrayerEngine.bnDigits(abs(rawDiff.roundToInt()).toString())}° ঘোরান" else "Turn left ${abs(rawDiff.roundToInt())}°"
                        },
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp, bottomStart = 14.dp, bottomEnd = 14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(if (langBn) "কৌণিক দিক" else "Bearing", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = if (langBn) "${PrayerEngine.bnDigits(bearing.roundToInt().toString())}°" else "${bearing.roundToInt()}°",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum", fontSize = 26.sp),
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 30.dp, bottomEnd = 30.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(if (langBn) "দূরত্ব" else "Distance", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = if (langBn) "${PrayerEngine.bnDigits(distance.toString())} কিমি" else "$distance km",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum", fontSize = 24.sp),
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = if (hasSensor) {
                        if (langBn) "লাইভ কম্পাস সেন্সর সক্রিয়" else "Live compass sensor active"
                    } else {
                        if (langBn) "ম্যানুয়াল কম্পাস প্রিভিউ" else "Manual compass preview"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                if (!hasSensor) {
                    var lastTickStep by remember { mutableIntStateOf((manualHeading / 5f).toInt()) }
                    Slider(
                        value = manualHeading,
                        onValueChange = {
                            manualHeading = it
                            val step = (it / 5f).toInt()
                            if (step != lastTickStep) {
                                lastTickStep = step
                                TawakkulHaptics.tick(view)
                            }
                        },
                        valueRange = 0f..360f
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun ExpressiveSettingsScreen(
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    colorSource: ColorSource,
    onColorSource: (ColorSource) -> Unit,
    customPalette: CustomPalette,
    onCustomPalette: (CustomPalette) -> Unit,
    previewPhase: String?,
    onPreviewPhase: (String?) -> Unit,
    langBn: Boolean,
    onLangBn: (Boolean) -> Unit,
    fontScale: Float,
    onFontScale: (Float) -> Unit,
    selectedCityName: String,
    isGpsActive: Boolean,
    gpsCoordsText: String?,
    gpsBusy: Boolean,
    onSelectCity: (PrayerEngine.CityPreset) -> Unit,
    onRequestGps: () -> Unit,
    calcMethod: CalcMethod,
    onCalcMethod: (CalcMethod) -> Unit,
    madhab: Madhab,
    onMadhab: (Madhab) -> Unit,
    reminderEnabled: Boolean,
    onReminderEnabled: (Boolean) -> Unit,
    reminderMinutes: Int,
    onReminderMinutes: (Int) -> Unit,
    alertMode: String,
    onAlertMode: (String) -> Unit,
    notificationTone: String,
    onNotificationTone: (String) -> Unit,
    onPreviewNotification: () -> Unit,
    updateState: UpdateUiState,
    updateTag: String?,
    updateNotes: String?,
    updateSizeBytes: Long,
    downloadFraction: Float,
    downloadedBytes: Long,
    totalBytes: Long,
    updateMessage: String?,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    backupMessage: String?,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    driveConnected: Boolean,
    driveBusy: Boolean,
    driveNeedsReauth: Boolean,
    driveError: String?,
    driveMeta: DriveBackupMeta?,
    onDriveSignIn: () -> Unit,
    onDriveDisconnect: () -> Unit,
    onDriveRefresh: () -> Unit,
    onDriveBackup: () -> Unit,
    onDriveRestore: () -> Unit,
    onDriveDelete: () -> Unit
) {
    val view = LocalView.current
    val density = LocalDensity.current
    var cityQuery by remember { mutableStateOf("") }
    var methodMenuOpen by remember { mutableStateOf(false) }
    var driveConfirmAction by remember { mutableStateOf<String?>(null) }

    val filteredCities = remember(cityQuery) {
        if (cityQuery.isBlank()) PrayerEngine.cityPresets
        else PrayerEngine.cityPresets.filter {
            it.name.contains(cityQuery, ignoreCase = true) ||
                it.country.contains(cityQuery, ignoreCase = true)
        }
    }
    val paletteRows = remember { CustomPalette.entries.chunked(3) }
    val toneRows = remember { NotificationTonePlayer.tones.chunked(2) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = if (langBn) "সেটিংস" else "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 4.dp)
        )

        // CARD 1: Theme Mode + Color Palette Source + Live Swatches
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (langBn) "থিম মোড" else "Theme Mode",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SegmentedPillTrack(
                    options = ThemeMode.entries.map { it to (if (langBn) it.labelBn else it.labelEn) },
                    selected = themeMode,
                    onSelect = onThemeMode
                )

                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (langBn) "রঙের প্যালেট উৎস" else "Color Palette Source",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SegmentedPillTrack(
                    options = ColorSource.entries.map { it to (if (langBn) it.labelBn else it.labelEn) },
                    selected = colorSource,
                    onSelect = onColorSource
                )

                if (colorSource == ColorSource.PRAYER_TIME) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        prayerPhaseChips.forEach { chip ->
                            val isSelected = previewPhase == chip.id
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                    .noRippleClickable {
                                        TawakkulHaptics.segment(view)
                                        onPreviewPhase(if (isSelected) null else chip.id)
                                    }
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(chip.swatch)
                                )
                                Text(
                                    text = chip.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                } else if (colorSource == ColorSource.CUSTOM) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        paletteRows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { p ->
                                    val active = customPalette == p
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(
                                                if (active) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.surfaceContainerLow
                                            )
                                            .noRippleClickable {
                                                TawakkulHaptics.segment(view)
                                                onCustomPalette(p)
                                            }
                                            .padding(vertical = 10.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(p.swatch),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (active) {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = p.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurface,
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

        // CARD 2: Language & Font Size
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SegmentedPillTrack(
                    options = listOf(false to "English", true to "বাংলা"),
                    selected = langBn,
                    onSelect = onLangBn
                )
                SegmentedPillTrack(
                    options = listOf(
                        0.92f to (if (langBn) "ছোট" else "Small"),
                        1.0f to (if (langBn) "স্বাভাবিক" else "Standard"),
                        1.10f to (if (langBn) "বড়" else "Large")
                    ),
                    selected = when {
                        fontScale < 0.96f -> 0.92f
                        fontScale > 1.05f -> 1.10f
                        else -> 1.0f
                    },
                    onSelect = onFontScale
                )
            }
        }

        // CARD 3: Location, Method Dropdown & Madhab
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (langBn) "অবস্থান" else "Location",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isGpsActive && !gpsCoordsText.isNullOrBlank()) {
                            Text(
                                text = (if (langBn) "স্বয়ংক্রিয় · " else "Auto · ") + gpsCoordsText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (isGpsActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = if (isGpsActive) null else BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .height(34.dp)
                            .noRippleClickable {
                                if (!gpsBusy) {
                                    TawakkulHaptics.press(view)
                                    onRequestGps()
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.MyLocation,
                                null,
                                tint = if (isGpsActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when {
                                    gpsBusy -> if (langBn) "খোঁজা হচ্ছে..." else "Locating..."
                                    isGpsActive -> if (langBn) "জিপিএস সক্রিয়" else "GPS Active"
                                    else -> if (langBn) "জিপিএস চালু" else "Use GPS"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isGpsActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Filled rounded search input (no outline)
                FilledInputBox(
                    value = cityQuery,
                    onValueChange = { cityQuery = it },
                    placeholder = if (langBn) "শহর খুঁজুন" else "Manual City"
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filteredCities.forEach { city ->
                        val active = !isGpsActive && selectedCityName == city.name
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                )
                                .noRippleClickable {
                                    TawakkulHaptics.segment(view)
                                    onSelectCity(city)
                                }
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = city.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Calculation Method Dropdown
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .noRippleClickable {
                                TawakkulHaptics.segment(view)
                                methodMenuOpen = true
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = calcMethod.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = methodMenuOpen,
                        onDismissRequest = { methodMenuOpen = false }
                    ) {
                        CalcMethod.entries.forEach { method ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = method.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (method == calcMethod) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                },
                                onClick = {
                                    TawakkulHaptics.segment(view)
                                    onCalcMethod(method)
                                    methodMenuOpen = false
                                }
                            )
                        }
                    }
                }

                // Madhab connected button group
                SegmentedPillTrack(
                    options = listOf(
                        Madhab.SHAFI to "Shafi'i (1×)",
                        Madhab.HANAFI to "Hanafi (2×)"
                    ),
                    selected = madhab,
                    onSelect = onMadhab
                )
            }
        }

        // CARD 4: Optional Waqt-End Reminders (runs silent background service only when enabled)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = if (langBn) "ওয়াক্ত-শেষ রিমাইন্ডার" else "Waqt-End Reminders",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (reminderEnabled) {
                                if (langBn) "সঠিক সময়ে অ্যালার্টের জন্য ব্যাকগ্রাউন্ডে চলছে"
                                else "Running quietly in background for reliable alerts"
                            } else {
                                if (langBn) "ঐচ্ছিক · চালু করলে ব্যাকগ্রাউন্ডে সক্রিয় থাকবে"
                                else "Optional · enables background reminder service"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (reminderEnabled) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) TawakkulHaptics.confirm(view) else TawakkulHaptics.segment(view)
                            onReminderEnabled(enabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    )
                }

                AnimatedVisibility(
                    visible = reminderEnabled,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (langBn) "ওয়াক্ত শেষের আগে" else "Alert before waqt ends",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (langBn) "${PrayerEngine.bnDigits(reminderMinutes.toString())}m" else "${reminderMinutes}m",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // 5-10-15-20-30 connected button group
                        SegmentedPillTrack(
                            options = listOf(5, 10, 15, 20, 30).map { mins ->
                                mins to (if (langBn) PrayerEngine.bnDigits(mins.toString()) else "$mins")
                            },
                            selected = reminderMinutes,
                            onSelect = onReminderMinutes
                        )

                        SegmentedPillTrack(
                            options = listOf(
                                "sound" to (if (langBn) "শব্দ" else "Sound"),
                                "vibrate" to (if (langBn) "ভাইব্রেট" else "Vibrate"),
                                "silent" to (if (langBn) "নীরব" else "Silent")
                            ),
                            selected = alertMode,
                            onSelect = onAlertMode
                        )

                        // 2x2 Grid of genuinely distinct synthesized tone buttons
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            toneRows.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    row.forEach { tone ->
                                        val active = notificationTone == tone.id
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(
                                                    if (active) MaterialTheme.colorScheme.primaryContainer
                                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                                )
                                                .noRippleClickable {
                                                    TawakkulHaptics.segment(view)
                                                    onNotificationTone(tone.id)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = tone.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Full-width Preview notification button (pushes real Android notification!)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .noRippleClickable {
                                    TawakkulHaptics.press(view)
                                    onPreviewNotification()
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (langBn) "নোটিফিকেশন প্রিভিউ" else "Preview notification",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }

        // CARD 5: In-App Updates (Hardcoded repo, no user input, full M3 Expressive wavy progress!)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (langBn) "অ্যাপ আপডেট" else "App Updates",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                when (updateState) {
                    UpdateUiState.AVAILABLE -> {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (langBn) "নতুন সংস্করণ ${updateTag ?: ""}" else "New release ${updateTag ?: ""}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    if (updateSizeBytes > 0L) {
                                        Text(
                                            text = GitHubUpdater.formatMb(updateSizeBytes),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (!updateNotes.isNullOrBlank()) {
                                    Text(
                                        text = updateNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                                    )
                                }
                            }
                        }
                    }

                    UpdateUiState.DOWNLOADING -> {
                        val barStroke = remember(density) {
                            with(density) { Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round) }
                        }
                        val pct = (downloadFraction.coerceIn(0f, 1f) * 100f).roundToInt()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (langBn) "ডাউনলোড হচ্ছে..." else "Downloading ${updateTag ?: "update"}...",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (downloadFraction >= 0f) {
                                        if (totalBytes > 0L) "$pct% · ${GitHubUpdater.formatMb(downloadedBytes)} / ${GitHubUpdater.formatMb(totalBytes)}"
                                        else "$pct%"
                                    } else {
                                        GitHubUpdater.formatMb(downloadedBytes)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (downloadFraction >= 0f) {
                                LinearWavyProgressIndicator(
                                    progress = { downloadFraction.coerceIn(0.02f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(18.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    stroke = barStroke,
                                    trackStroke = barStroke,
                                    wavelength = 24.dp,
                                    waveSpeed = 24.dp,
                                    gapSize = 6.dp
                                )
                            } else {
                                LinearWavyProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(18.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    stroke = barStroke,
                                    trackStroke = barStroke,
                                    wavelength = 24.dp,
                                    waveSpeed = 28.dp
                                )
                            }
                        }
                    }

                    UpdateUiState.UP_TO_DATE -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                            Icon(
                                Icons.Rounded.CheckCircle,
                                null,
                                tint = statusColors(isDark).inTime,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = updateMessage ?: (if (langBn) "সর্বশেষ সংস্করণে আছেন" else "You're up to date"),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    else -> {
                        updateMessage?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val btnLabel = when (updateState) {
                        UpdateUiState.CHECKING -> if (langBn) "চেক করা হচ্ছে..." else "Checking..."
                        UpdateUiState.AVAILABLE -> if (langBn) "আপডেট ডাউনলোড করুন" else "Download update"
                        UpdateUiState.DOWNLOADING -> if (langBn) "ডাউনলোড চলছে" else "Downloading"
                        UpdateUiState.READY -> if (langBn) "ইনস্টল করুন" else "Install update"
                        else -> if (langBn) "আপডেট চেক করুন" else "Check for updates"
                    }
                    val btnIcon = when (updateState) {
                        UpdateUiState.AVAILABLE -> Icons.Rounded.Download
                        UpdateUiState.READY -> Icons.Rounded.InstallMobile
                        else -> Icons.Rounded.Refresh
                    }
                    val enabled = updateState != UpdateUiState.CHECKING && updateState != UpdateUiState.DOWNLOADING
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(
                                if (enabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .noRippleClickable {
                                if (!enabled) return@noRippleClickable
                                TawakkulHaptics.press(view)
                                when (updateState) {
                                    UpdateUiState.AVAILABLE -> onDownloadUpdate()
                                    UpdateUiState.READY -> onInstallUpdate()
                                    else -> onCheckUpdate()
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val fg = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        Icon(btnIcon, null, tint = fg, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = btnLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = fg
                        )
                    }
                    if (updateState == UpdateUiState.CHECKING) ContainedLoadingIndicator()
                }
            }
        }

        // CARD 6: Data & Backup (Failsafe persistence across updates + manual JSON export/restore)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (driveConnected) Icons.Rounded.Cloud else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (driveConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (langBn) "গুগল ড্রাইভ ব্যাকআপ" else "Google Drive Backup",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = if (langBn) "হোয়াটসঅ্যাপের মতো আপনার গুগল ড্রাইভের গোপন অ্যাপ ডেটা ফোল্ডারে শুধু তাওয়াক্কুলের ব্যাকআপ সংরক্ষিত থাকে। অ্যান্ড্রয়েড অটো ব্যাকআপও চালু আছে।"
                    else "Saves only Tawakkul backups in your Google Drive app data folder (hidden from regular Drive files, like WhatsApp). Android Auto Backup is also active.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!driveConnected || driveNeedsReauth) {
                        Text(
                            text = if (driveNeedsReauth) {
                                if (langBn) "সেশনের মেয়াদ শেষ হয়েছে — আবার গুগল ড্রাইভ সংযুক্ত করুন।"
                                else "Session expired — reconnect your Google Account to sync backups."
                            } else {
                                if (langBn) "ক্লাউডে ব্যাকআপ নিতে ও রিস্টোর করতে আপনার গুগল অ্যাকাউন্ট সংযুক্ত করুন।"
                                else "Connect your Google Account to back up and restore privately in Drive app data."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        driveError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .noRippleClickable {
                                    if (!driveBusy) {
                                        TawakkulHaptics.press(view)
                                        onDriveSignIn()
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Rounded.Cloud,
                                null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (driveBusy) {
                                    if (langBn) "সংযুক্ত হচ্ছে…" else "Connecting…"
                                } else if (driveNeedsReauth) {
                                    if (langBn) "আবার সংযুক্ত করুন" else "Reconnect Google"
                                } else {
                                    if (langBn) "গুগল দিয়ে সংযুক্ত করুন" else "Sign in with Google"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (langBn) "গুগল অ্যাকাউন্ট সংযুক্ত" else "Google Account connected",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when {
                                        driveBusy -> if (langBn) "সিঙ্ক হচ্ছে…" else "Syncing with Google Drive…"
                                        driveMeta != null -> {
                                            val sz = GoogleDriveBackup.formatBytesCompact(driveMeta.sizeBytes)
                                            val ts = driveMeta.modifiedTime.take(16).replace('T', ' ')
                                            if (langBn) "সর্বশেষ: $ts · $sz" else "Last: $ts · $sz"
                                        }
                                        else -> if (langBn) "গুগল ড্রাইভে এখনও কোনো ব্যাকআপ নেই।" else "No backup in Google Drive yet."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                        .noRippleClickable {
                                            if (!driveBusy) {
                                                TawakkulHaptics.tick(view)
                                                onDriveRefresh()
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurface)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                        .noRippleClickable {
                                            if (!driveBusy) {
                                                TawakkulHaptics.tick(view)
                                                onDriveDisconnect()
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Logout, contentDescription = "Disconnect", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }

                        driveError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .noRippleClickable {
                                        if (!driveBusy) {
                                            TawakkulHaptics.press(view)
                                            if (driveMeta != null) {
                                                driveConfirmAction = "overwrite"
                                            } else {
                                                onDriveBackup()
                                            }
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.Cloud, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (langBn) "ব্যাকআপ নিন" else "Back up",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (driveMeta != null) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                                    )
                                    .noRippleClickable {
                                        if (!driveBusy && driveMeta != null) {
                                            TawakkulHaptics.press(view)
                                            driveConfirmAction = "restore"
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Download,
                                    null,
                                    tint = if (driveMeta != null) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (langBn) "রিস্টোর" else "Restore",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (driveMeta != null) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    maxLines = 1
                                )
                            }
                            if (driveMeta != null) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .noRippleClickable {
                                            if (!driveBusy) {
                                                TawakkulHaptics.press(view)
                                                driveConfirmAction = "delete"
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete backup", tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Text(
                    text = if (langBn) "লোকাল ব্যাকআপ ফাইল" else "LOCAL BACKUP FILE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .noRippleClickable {
                                TawakkulHaptics.press(view)
                                onExportBackup()
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (langBn) "ফাইল এক্সপোর্ট" else "Export file",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .noRippleClickable {
                                TawakkulHaptics.press(view)
                                onRestoreBackup()
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.Upload,
                            null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (langBn) "ফাইল ইমপোর্ট" else "Import file",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                backupMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        driveConfirmAction?.let { action ->
            val title = when (action) {
                "overwrite" -> if (langBn) "পুরনো ব্যাকআপ প্রতিস্থাপন করবেন?" else "Replace Google Drive backup?"
                "restore" -> if (langBn) "গুগল ড্রাইভ থেকে রিস্টোর করবেন?" else "Restore from Google Drive?"
                else -> if (langBn) "গুগল ড্রাইভ ব্যাকআপ মুছবেন?" else "Delete Google Drive backup?"
            }
            val body = when (action) {
                "overwrite" -> if (langBn) "এতে গুগল ড্রাইভের অ্যাপ ডেটা ফোল্ডারে থাকা tawakkul_backup_v1.json বর্তমান তথ্য দিয়ে প্রতিস্থাপিত হবে।" else "This will overwrite your existing tawakkul_backup_v1.json in Google Drive app data with your current records."
                "restore" -> if (langBn) "গুগল ড্রাইভের অ্যাপ ডেটা ফোল্ডারের ব্যাকআপ দিয়ে বর্তমান লোকাল নামাজের হিসাব আপডেট হবে।" else "This will merge and replace local prayer records with the backup saved in your Google Drive app data folder."
                else -> if (langBn) "এতে গুগল ড্রাইভের অ্যাপ ডেটা ফোল্ডার থেকে tawakkul_backup_v1.json স্থায়ীভাবে মুছে যাবে। লোকাল ডেটা ঠিক থাকবে।" else "This permanently deletes tawakkul_backup_v1.json from your Google Drive app data folder. Local records stay untouched."
            }
            val confirmLabel = when (action) {
                "overwrite" -> if (langBn) "ব্যাকআপ নিন" else "Back up"
                "restore" -> if (langBn) "রিস্টোর" else "Restore"
                else -> if (langBn) "মুছে ফেলুন" else "Delete"
            }
            AlertDialog(
                onDismissRequest = { driveConfirmAction = null },
                title = { Text(title, fontWeight = FontWeight.ExtraBold) },
                text = { Text(body, style = MaterialTheme.typography.bodySmall) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            driveConfirmAction = null
                            when (action) {
                                "overwrite" -> onDriveBackup()
                                "restore" -> onDriveRestore()
                                "delete" -> onDriveDelete()
                            }
                        }
                    ) {
                        Text(
                            text = confirmLabel,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (action == "delete") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { driveConfirmAction = null }) {
                        Text(if (langBn) "বাতিল" else "Cancel")
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> SegmentedPillTrack(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val view = LocalView.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEachIndexed { idx, (value, label) ->
            val active = value == selected
            val isFirst = idx == 0
            val isLast = idx == options.lastIndex
            val startR by animateDpAsState(
                targetValue = if (active || isFirst) 22.dp else 7.dp,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "conn_start_r"
            )
            val endR by animateDpAsState(
                targetValue = if (active || isLast) 22.dp else 7.dp,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "conn_end_r"
            )
            val weight by animateFloatAsState(
                targetValue = if (active) 1.15f else 1f,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "conn_weight"
            )
            val bg by animateColorAsState(
                targetValue = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "seg_bg"
            )
            val fg by animateColorAsState(
                targetValue = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "seg_fg"
            )
            val shape = RoundedCornerShape(
                topStart = startR,
                bottomStart = startR,
                topEnd = endR,
                bottomEnd = endR
            )
            Box(
                modifier = Modifier
                    .weight(weight)
                    .height(40.dp)
                    .clip(shape)
                    .background(bg)
                    .noRippleClickable(pressScale = 0.93f) {
                        if (value != selected) {
                            TawakkulHaptics.segment(view)
                            onSelect(value)
                        } else {
                            TawakkulHaptics.tick(view)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FilledInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    val view = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(start = 14.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Clear",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(18.dp)
                    .noRippleClickable {
                        TawakkulHaptics.tick(view)
                        onValueChange("")
                    }
            )
        }
    }
}
