package com.tawakkul.app

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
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
    BRONZE_MOSQUE("Mosque Bronze", Color(0xFF9C6024)),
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
    secondaryContainer = Color(0xFFF9DCE1),
    onSecondaryContainer = Color(0xFF2C1118),
    tertiary = Color(0xFF7C5432),
    tertiaryContainer = Color(0xFFFFE0C7),
    onTertiaryContainer = Color(0xFF2C1600),
    background = Color(0xFFFBF3F4),
    surface = Color(0xFFFBF3F4),
    surfaceContainerLow = Color(0xFFF6EBED),
    surfaceContainer = Color(0xFFF0E2E5),
    surfaceContainerHigh = Color(0xFFE8D8DB),
    surfaceContainerHighest = Color(0xFFDFCDD1),
    onSurface = Color(0xFF241417),
    onSurfaceVariant = Color(0xFF5A3F45)
)

private val ProhibitedBurgundyDark = darkColorScheme(
    primary = Color(0xFFFFB2C0),
    onPrimary = Color(0xFF54061B),
    primaryContainer = Color(0xFF6E0D26),
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = Color(0xFFE6BCC4),
    secondaryContainer = Color(0xFF58363E),
    onSecondaryContainer = Color(0xFFFFD9DF),
    tertiary = Color(0xFFF0BA8E),
    tertiaryContainer = Color(0xFF5E3B1D),
    onTertiaryContainer = Color(0xFFFFDCC0),
    background = Color(0xFF1B0B0F),
    surface = Color(0xFF1B0B0F),
    surfaceContainerLow = Color(0xFF251116),
    surfaceContainer = Color(0xFF2D151B),
    surfaceContainerHigh = Color(0xFF381C23),
    surfaceContainerHighest = Color(0xFF45242D),
    onSurface = Color(0xFFF5E0E4),
    onSurfaceVariant = Color(0xFFD9BCC2)
)

private fun prayerPhaseColor(phase: String): Color = when (phase) {
    "fajr" -> Color(0xFF43558C)
    "sunrise" -> Color(0xFF9B650D)
    "dhuhr" -> Color(0xFF006874)
    "asr" -> Color(0xFF9B561B)
    "maghrib" -> Color(0xFFC2521E)
    "isha" -> Color(0xFF575592)
    else -> Color(0xFF465D91)
}

private fun tonalScheme(primary: Color, isDark: Boolean): ColorScheme =
    if (isDark) {
        darkColorScheme(
            primary = primary.copy(alpha = 0.94f),
            onPrimary = Color(0xFF1B1209),
            primaryContainer = primary.copy(alpha = 0.30f),
            onPrimaryContainer = Color(0xFFF7ECE3),
            secondaryContainer = Color(0xFF3A3027),
            onSecondaryContainer = Color(0xFFF0DFD0),
            tertiaryContainer = Color(0xFF2E3828),
            onTertiaryContainer = Color(0xFFDDE8CD),
            background = Color(0xFF15110E),
            surface = Color(0xFF15110E),
            surfaceContainerLow = Color(0xFF1F1914),
            surfaceContainer = Color(0xFF27201A),
            surfaceContainerHigh = Color(0xFF322A22),
            surfaceContainerHighest = Color(0xFF3E352C)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.18f),
            onPrimaryContainer = Color(0xFF21160D),
            secondaryContainer = Color(0xFFF7E4D4),
            onSecondaryContainer = Color(0xFF2C190B),
            tertiaryContainer = Color(0xFFE1E9B8),
            onTertiaryContainer = Color(0xFF1A2006),
            background = Color(0xFFFFF8F3),
            surface = Color(0xFFFFF8F3),
            surfaceContainerLow = Color(0xFFFBF0E7),
            surfaceContainer = Color(0xFFF4E6DA),
            surfaceContainerHigh = Color(0xFFECDDD0),
            surfaceContainerHighest = Color(0xFFE4D3C4)
        )
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
        // Mandatory Deep Burgundy override during ANY prohibited prayer window
        isProhibited -> if (darkTheme) ProhibitedBurgundyDark else ProhibitedBurgundyLight
        colorSource == ColorSource.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        colorSource == ColorSource.PRAYER_TIME ->
            tonalScheme(prayerPhaseColor(prayerPhase), darkTheme)
        else ->
            tonalScheme(customPalette.seed, darkTheme)
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        content = content
    )
}
