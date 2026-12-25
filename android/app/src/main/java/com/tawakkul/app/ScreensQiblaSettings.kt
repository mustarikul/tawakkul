package com.tawakkul.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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
    val (bearing, distance) = remember(lat, lng) { PrayerEngine.calculateQibla(lat, lng) }
    var sensorAzimuth by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(false) }
    var manualHeading by remember { mutableFloatStateOf(bearing.toFloat() - 28f) }

    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        hasSensor = sensor != null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rotMatrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                val orientation = FloatArray(3)
                SensorManager.getOrientation(rotMatrix, orientation)
                sensorAzimuth = ((orientation[0] * 180f / PI.toFloat()) + 360f) % 360f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm.unregisterListener(listener) }
    }

    val activeHeading = if (hasSensor) sensorAzimuth else manualHeading
    val rawDiff = ((bearing.toFloat() - activeHeading + 540f) % 360f) - 180f
    val aligned = abs(rawDiff) <= 6f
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
    val dialSpin = rememberInfiniteTransition(label = "qibla_spin")
    val spinDeg by dialSpin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(48000, easing = LinearEasing), RepeatMode.Restart),
        label = "qibla_spin_deg"
    )

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            Text(
                text = if (langBn) "কিবলা নির্ণয়" else "Qibla Finder",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "$cityName · 21.4225° N, 39.8262° E",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Sculptural Astrolabe Dial Card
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

                    // Spinning scalloped hub
                    Box(
                        modifier = Modifier
                            .size(162.dp)
                            .rotate(spinDeg)
                            .clip(MaterialShapes.Cookie12Sided.toShape())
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

        // Bearing & Distance Tiles
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp, bottomStart = 14.dp, bottomEnd = 14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(if (langBn) "কৌণিক দিক" else "Bearing", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = if (langBn) "${PrayerEngine.bnDigits(bearing.roundToInt().toString())}°" else "${bearing.roundToInt()}°",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        fontFamily = FontFamily.SansSerif
                    )
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 30.dp, bottomEnd = 30.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(if (langBn) "দূরত্ব" else "Distance", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = if (langBn) "${PrayerEngine.bnDigits(distance.toString())} কিমি" else "$distance km",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        fontFamily = FontFamily.SansSerif
                    )
                }
            }
        }

        // Manual compass preview fallback slider (always handy for checking bearing)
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
                    Slider(
                        value = manualHeading,
                        onValueChange = { manualHeading = it },
                        valueRange = 0f..360f
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveSettingsScreen(
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    colorSource: ColorSource,
    onColorSource: (ColorSource) -> Unit,
    customPalette: CustomPalette,
    onCustomPalette: (CustomPalette) -> Unit,
    simulateProhibited: Boolean,
    onSimulateProhibited: (Boolean) -> Unit,
    langBn: Boolean,
    onLangBn: (Boolean) -> Unit,
    fontScale: Float,
    onFontScale: (Float) -> Unit,
    selectedCityName: String,
    onSelectCity: (PrayerEngine.CityPreset) -> Unit,
    onRequestGps: () -> Unit,
    calcMethod: CalcMethod,
    onCalcMethod: (CalcMethod) -> Unit,
    madhab: Madhab,
    onMadhab: (Madhab) -> Unit,
    reminderMinutes: Int,
    onReminderMinutes: (Int) -> Unit,
    alertMode: String,
    onAlertMode: (String) -> Unit,
    notificationTone: String,
    onNotificationTone: (String) -> Unit,
    respectRinger: Boolean,
    onRespectRinger: (Boolean) -> Unit,
    onPreviewNotification: () -> Unit,
    githubRepo: String,
    onGithubRepo: (String) -> Unit,
    checkingUpdates: Boolean,
    updateMessage: String?,
    onCheckUpdate: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = if (langBn) "সেটিংস" else "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold
        )

        // SECTION 1: Appearance & Expressive Colors
        SettingsSectionCard(
            title = if (langBn) "থিম ও রঙ" else "Appearance & Colors",
            icon = { Icon(Icons.Rounded.Palette, null, modifier = Modifier.size(18.dp)) }
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ThemeMode.entries.forEach { m ->
                    val active = themeMode == m
                    val icon = when (m) {
                        ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                        ThemeMode.LIGHT -> Icons.Rounded.LightMode
                        ThemeMode.DARK -> Icons.Rounded.DarkMode
                    }
                    PillOptionButton(
                        label = if (langBn) m.labelBn else m.labelEn,
                        selected = active,
                        onClick = { onThemeMode(m) },
                        modifier = Modifier.weight(1f),
                        icon = { Icon(icon, null, modifier = Modifier.size(15.dp)) }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = if (langBn) "রঙের উৎস" else "Color source",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ColorSource.entries.forEach { s ->
                    PillOptionButton(
                        label = if (langBn) s.labelBn else s.labelEn,
                        selected = colorSource == s,
                        onClick = { onColorSource(s) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (colorSource == ColorSource.CUSTOM) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CustomPalette.entries.forEach { p ->
                        val selected = customPalette == p
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { onCustomPalette(p) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(if (selected) RoundedCornerShape(14.dp) else CircleShape)
                                    .background(p.seed)
                                    .border(
                                        width = if (selected) 2.5.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = if (selected) RoundedCornerShape(14.dp) else CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Text(p.label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (langBn) "নিষিদ্ধ সময়ের বারগান্ডি থিম প্রিভিউ" else "Preview prohibited burgundy theme",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = simulateProhibited, onCheckedChange = onSimulateProhibited)
            }

            Text(
                text = if (langBn) "ফন্টের আকার" else "Font size",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    0.92f to (if (langBn) "ছোট" else "Small"),
                    1.0f to (if (langBn) "স্বাভাবিক" else "Standard"),
                    1.12f to (if (langBn) "বড়" else "Large")
                ).forEach { (sc, label) ->
                    PillOptionButton(
                        label = label,
                        selected = abs(fontScale - sc) < 0.03f,
                        onClick = { onFontScale(sc) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (langBn) "বাংলা ভাষা" else "Bangla language (বাংলা)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Switch(checked = langBn, onCheckedChange = onLangBn)
            }
        }

        // SECTION 2: Location
        SettingsSectionCard(
            title = if (langBn) "অবস্থান" else "Location",
            icon = { Icon(Icons.Rounded.LocationOn, null, modifier = Modifier.size(18.dp)) }
        ) {
            Button(onClick = onRequestGps, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.MyLocation, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (langBn) "বর্তমান জিপিএস অবস্থান নিন" else "Use current GPS location")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PrayerEngine.cityPresets.forEach { city ->
                    PillOptionButton(
                        label = city.name,
                        selected = selectedCityName == city.name,
                        onClick = { onSelectCity(city) }
                    )
                }
            }
        }

        // SECTION 3: Prayer Calculation
        SettingsSectionCard(
            title = if (langBn) "সময় হিসাব পদ্ধতি" else "Calculation & Madhab"
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CalcMethod.entries.forEach { cm ->
                    PillOptionButton(
                        label = cm.name.lowercase().replaceFirstChar { it.uppercase() },
                        selected = calcMethod == cm,
                        onClick = { onCalcMethod(cm) }
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Madhab.entries.forEach { m ->
                    PillOptionButton(
                        label = if (m == Madhab.HANAFI) "Hanafi (2×)" else "Shafi'i (1×)",
                        selected = madhab == m,
                        onClick = { onMadhab(m) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // SECTION 4: Reminders & Notification Preview
        SettingsSectionCard(
            title = if (langBn) "রিমাইন্ডার" else "Waqt-End Reminders",
            icon = { Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(18.dp)) }
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(5, 10, 15, 30, 45).forEach { m ->
                    PillOptionButton(
                        label = "${m}m",
                        selected = reminderMinutes == m,
                        onClick = { onReminderMinutes(m) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    Triple("sound", if (langBn) "শব্দ" else "Sound", Icons.Rounded.VolumeUp),
                    Triple("vibrate", if (langBn) "ভাইব্রেট" else "Vibrate", Icons.Rounded.Vibration),
                    Triple("silent", if (langBn) "নীরব" else "Silent", Icons.Rounded.VolumeOff)
                ).forEach { (id, label, icon) ->
                    PillOptionButton(
                        label = label,
                        selected = alertMode == id,
                        onClick = { onAlertMode(id) },
                        modifier = Modifier.weight(1f),
                        icon = { Icon(icon, null, modifier = Modifier.size(15.dp)) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("chime" to "Chime", "bell" to "Soft Bell", "pulse" to "Warm Pulse", "system" to "Default").forEach { (id, label) ->
                    PillOptionButton(
                        label = label,
                        selected = notificationTone == id,
                        onClick = { onNotificationTone(id) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (langBn) "ফোনের রিঙ্গার মোড মানুন" else "Respect phone ringer state",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Switch(checked = respectRinger, onCheckedChange = onRespectRinger)
            }

            Button(onClick = onPreviewNotification, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (langBn) "নোটিফিকেশন প্রিভিউ দেখুন" else "Preview notification")
            }
        }

        // SECTION 5: GitHub Releases Updater
        SettingsSectionCard(
            title = if (langBn) "আপডেট" else "Updates",
            icon = { Icon(Icons.Rounded.SystemUpdate, null, modifier = Modifier.size(18.dp)) }
        ) {
            OutlinedTextField(
                value = githubRepo,
                onValueChange = onGithubRepo,
                label = { Text("GitHub Repo (owner/repo)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(18.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onCheckUpdate, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.SystemUpdate, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Check Updates (v${BuildConfig.VERSION_NAME})")
                }
                if (checkingUpdates) ContainedLoadingIndicator()
            }
            updateMessage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                icon?.invoke()
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            }
            content()
        }
    }
}

@Composable
private fun PillOptionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null
) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        label = "pill_bg"
    )
    val fg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        label = "pill_fg"
    )
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(if (selected) RoundedCornerShape(14.dp) else CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        icon?.let {
            CompositionLocalProvider(LocalContentColor provides fg) {
                it()
            }
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
