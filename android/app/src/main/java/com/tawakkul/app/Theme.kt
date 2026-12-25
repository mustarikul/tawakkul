package com.tawakkul.app

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class ColorSource { SYSTEM, PRAYER_TIME, CUSTOM }

enum class CustomPalette(val label: String, val seed: Color) {
    BRONZE_MOSQUE("Mosque Bronze", Color(0xFFA66D2E)),
    EMERALD_SANCTUARY("Emerald Sanctuary", Color(0xFF146B52)),
    TWILIGHT_INDIGO("Twilight Indigo", Color(0xFF3C4B9A)),
    OLIVE_SAGE("Olive Sage", Color(0xFF4E6B38)),
    DAMASK_ROSE("Damask Rose", Color(0xFF923B58)),
    SANDSTONE_CLAY("Sandstone Clay", Color(0xFF9C4E2C))
}

private val ProhibitedBurgundyLight = lightColorScheme(
    primary = Color(0xFF7B112B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFBD7DF),
    onPrimaryContainer = Color(0xFF3B0212),
    secondary = Color(0xFF754D56),
    background = Color(0xFFFBF3F4),
    surface = Color(0xFFFBF3F4),
    surfaceContainerLow = Color(0xFFF6EBED),
    surfaceContainer = Color(0xFFF0E2E5),
    surfaceContainerHigh = Color(0xFFE8D8DB),
    onSurface = Color(0xFF241417),
    onSurfaceVariant = Color(0xFF5A3F45)
)

private val ProhibitedBurgundyDark = darkColorScheme(
    primary = Color(0xFFFFB2C0),
    onPrimary = Color(0xFF54061B),
    primaryContainer = Color(0xFF6E0D26),
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = Color(0xFFE6BCC4),
    background = Color(0xFF1B0B0F),
    surface = Color(0xFF1B0B0F),
    surfaceContainerLow = Color(0xFF251116),
    surfaceContainer = Color(0xFF2D151B),
    surfaceContainerHigh = Color(0xFF381C23),
    onSurface = Color(0xFFF5E0E4),
    onSurfaceVariant = Color(0xFFD9BCC2)
)

private fun prayerPhaseColor(phase: String): Color = when (phase) {
    "fajr" -> Color(0xFF43558C)
    "sunrise" -> Color(0xFF9B650D)
    "dhuhr" -> Color(0xFF006874)
    "asr" -> Color(0xFF9B561B)
    "maghrib" -> Color(0xFF9A4057)
    "isha" -> Color(0xFF575592)
    else -> Color(0xFF465D91)
}

private fun tonalScheme(primary: Color, isDark: Boolean): ColorScheme =
    if (isDark) {
        darkColorScheme(
            primary = primary.copy(alpha = 0.92f),
            onPrimary = Color(0xFF1A120A),
            primaryContainer = primary.copy(alpha = 0.28f),
            onPrimaryContainer = Color(0xFFF5ECE3),
            background = Color(0xFF15120F),
            surface = Color(0xFF15120F),
            surfaceContainerLow = Color(0xFF1D1915),
            surfaceContainer = Color(0xFF241F1A),
            surfaceContainerHigh = Color(0xFF2E2822)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.16f),
            onPrimaryContainer = Color(0xFF221810),
            background = Color(0xFFFDF8F4),
            surface = Color(0xFFFDF8F4),
            surfaceContainerLow = Color(0xFFF6EFE9),
            surfaceContainer = Color(0xFFEEE5DC),
            surfaceContainerHigh = Color(0xFFE7DCD2)
        )
    }

@Composable
fun TawakkulTheme(
    darkTheme: Boolean,
    colorSource: ColorSource,
    customPalette: CustomPalette,
    prayerPhase: String,
    isProhibited: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val colorScheme = when {
        // Mandatory Deep Burgundy override during prohibited times
        isProhibited -> if (darkTheme) ProhibitedBurgundyDark else ProhibitedBurgundyLight
        colorSource == ColorSource.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        colorSource == ColorSource.PRAYER_TIME ->
            tonalScheme(prayerPhaseColor(prayerPhase), darkTheme)
        else ->
            tonalScheme(customPalette.seed, darkTheme)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
