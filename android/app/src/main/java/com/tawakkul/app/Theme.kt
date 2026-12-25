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

enum class ThemeMode(val labelEn: String, val labelBn: String) {
    SYSTEM("System", "সিস্টেম"),
    LIGHT("Light", "লাইট"),
    DARK("Dark", "ডার্ক")
}

enum class ColorSource(val labelEn: String, val labelBn: String) {
    SYSTEM("System", "সিস্টেম"),
    PRAYER_TIME("Prayer", "নামাজ"),
    CUSTOM("Custom", "কাস্টম")
}

enum class CustomPalette(val label: String, val seed: Color) {
    BRONZE_MOSQUE("Bronze", Color(0xFF8F4F12)),
    EMERALD_SANCTUARY("Emerald", Color(0xFF0E6B4F)),
    TWILIGHT_INDIGO("Indigo", Color(0xFF3E4FA3)),
    OLIVE_SAGE("Olive", Color(0xFF4D6A35)),
    DAMASK_ROSE("Rose", Color(0xFF963858)),
    SANDSTONE_CLAY("Clay", Color(0xFF9E4B2B))
}

data class SemanticStatusColors(
    val inTime: Color,
    val onInTime: Color,
    val inTimeContainer: Color,
    val onInTimeContainer: Color,
    val qaza: Color,
    val onQaza: Color,
    val qazaContainer: Color,
    val onQazaContainer: Color,
    val missed: Color,
    val onMissed: Color,
    val missedContainer: Color,
    val onMissedContainer: Color
)

fun statusColors(darkTheme: Boolean): SemanticStatusColors =
    if (darkTheme) {
        SemanticStatusColors(
            inTime = Color(0xFF6EE09C),
            onInTime = Color(0xFF03331A),
            inTimeContainer = Color(0xFF124D2B),
            onInTimeContainer = Color(0xFFC8F7D9),
            qaza = Color(0xFFFFD15C),
            onQaza = Color(0xFF3E2700),
            qazaContainer = Color(0xFF5A3C00),
            onQazaContainer = Color(0xFFFFE9AD),
            missed = Color(0xFFFF9C97),
            onMissed = Color(0xFF540908),
            missedContainer = Color(0xFF6B1412),
            onMissedContainer = Color(0xFFFFDAD7)
        )
    } else {
        SemanticStatusColors(
            inTime = Color(0xFF1B7F46),
            onInTime = Color.White,
            inTimeContainer = Color(0xFFD3F6DE),
            onInTimeContainer = Color(0xFF063D1F),
            qaza = Color(0xFFB27600),
            onQaza = Color.White,
            qazaContainer = Color(0xFFFFEFC2),
            onQazaContainer = Color(0xFF472E00),
            missed = Color(0xFFC62828),
            onMissed = Color.White,
            missedContainer = Color(0xFFFDE0DE),
            onMissedContainer = Color(0xFF5C0C0C)
        )
    }

fun statusSolid(status: PrayerStatus, darkTheme: Boolean): Color {
    val c = statusColors(darkTheme)
    return when (status) {
        PrayerStatus.IN_TIME -> c.inTime
        PrayerStatus.QAZA -> c.qaza
        PrayerStatus.MISSED -> c.missed
    }
}

fun statusOnSolid(status: PrayerStatus, darkTheme: Boolean): Color {
    val c = statusColors(darkTheme)
    return when (status) {
        PrayerStatus.IN_TIME -> c.onInTime
        PrayerStatus.QAZA -> c.onQaza
        PrayerStatus.MISSED -> c.onMissed
    }
}

fun statusContainer(status: PrayerStatus, darkTheme: Boolean): Color {
    val c = statusColors(darkTheme)
    return when (status) {
        PrayerStatus.IN_TIME -> c.inTimeContainer
        PrayerStatus.QAZA -> c.qazaContainer
        PrayerStatus.MISSED -> c.missedContainer
    }
}

fun statusOnContainer(status: PrayerStatus, darkTheme: Boolean): Color {
    val c = statusColors(darkTheme)
    return when (status) {
        PrayerStatus.IN_TIME -> c.onInTimeContainer
        PrayerStatus.QAZA -> c.onQazaContainer
        PrayerStatus.MISSED -> c.onMissedContainer
    }
}

private val ProhibitedLight = lightColorScheme(
    primary = Color(0xFF7B112B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFBD7DF),
    onPrimaryContainer = Color(0xFF3B0212),
    secondary = Color(0xFF754D56),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF9DCE1),
    onSecondaryContainer = Color(0xFF2C1118),
    tertiary = Color(0xFF7C5432),
    onTertiary = Color.White,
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

private val ProhibitedDark = darkColorScheme(
    primary = Color(0xFFFFB2C0),
    onPrimary = Color(0xFF54061B),
    primaryContainer = Color(0xFF6E0D26),
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = Color(0xFFE6BCC4),
    onSecondary = Color(0xFF422129),
    secondaryContainer = Color(0xFF58363E),
    onSecondaryContainer = Color(0xFFFFD9DF),
    tertiary = Color(0xFFF0BA8E),
    onTertiary = Color(0xFF44260E),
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

private data class PaletteTokens(
    val primaryL: Long, val primaryContainerL: Long, val onPrimaryContainerL: Long,
    val secondaryContainerL: Long, val onSecondaryContainerL: Long,
    val tertiaryL: Long, val tertiaryContainerL: Long, val onTertiaryContainerL: Long,
    val bgL: Long, val lowL: Long, val midL: Long, val highL: Long, val highestL: Long,
    val onSurfL: Long, val onSurfVarL: Long,
    val primaryD: Long, val onPrimaryD: Long, val primaryContainerD: Long, val onPrimaryContainerD: Long,
    val secondaryContainerD: Long, val onSecondaryContainerD: Long,
    val tertiaryD: Long, val tertiaryContainerD: Long, val onTertiaryContainerD: Long,
    val bgD: Long, val lowD: Long, val midD: Long, val highD: Long, val highestD: Long,
    val onSurfD: Long, val onSurfVarD: Long
)

private fun PaletteTokens.toColorScheme(isDark: Boolean): ColorScheme =
    if (isDark) darkColorScheme(
        primary = Color(primaryD),
        onPrimary = Color(onPrimaryD),
        primaryContainer = Color(primaryContainerD),
        onPrimaryContainer = Color(onPrimaryContainerD),
        secondary = Color(onSecondaryContainerD),
        secondaryContainer = Color(secondaryContainerD),
        onSecondaryContainer = Color(onSecondaryContainerD),
        tertiary = Color(tertiaryD),
        onTertiary = Color(onPrimaryD),
        tertiaryContainer = Color(tertiaryContainerD),
        onTertiaryContainer = Color(onTertiaryContainerD),
        background = Color(bgD),
        surface = Color(bgD),
        surfaceContainerLow = Color(lowD),
        surfaceContainer = Color(midD),
        surfaceContainerHigh = Color(highD),
        surfaceContainerHighest = Color(highestD),
        onSurface = Color(onSurfD),
        onSurfaceVariant = Color(onSurfVarD)
    ) else lightColorScheme(
        primary = Color(primaryL),
        onPrimary = Color.White,
        primaryContainer = Color(primaryContainerL),
        onPrimaryContainer = Color(onPrimaryContainerL),
        secondary = Color(primaryL),
        secondaryContainer = Color(secondaryContainerL),
        onSecondaryContainer = Color(onSecondaryContainerL),
        tertiary = Color(tertiaryL),
        onTertiary = Color.White,
        tertiaryContainer = Color(tertiaryContainerL),
        onTertiaryContainer = Color(onTertiaryContainerL),
        background = Color(bgL),
        surface = Color(bgL),
        surfaceContainerLow = Color(lowL),
        surfaceContainer = Color(midL),
        surfaceContainerHigh = Color(highL),
        surfaceContainerHighest = Color(highestL),
        onSurface = Color(onSurfL),
        onSurfaceVariant = Color(onSurfVarL)
    )

private val FajrTokens = PaletteTokens(
    0xFF3E5694, 0xFFDCE3FF, 0xFF0A1D4D, 0xFFE0E5F5, 0xFF19223B, 0xFF6B5387, 0xFFF0DBFF, 0xFF28143D,
    0xFFF7F8FD, 0xFFF0F2FA, 0xFFE8ECF7, 0xFFE0E5F2, 0xFFD6DCEC, 0xFF1A1D26, 0xFF4B5164,
    0xFFB4C5FF, 0xFF0F2761, 0xFF253C78, 0xFFDCE3FF, 0xFF333D58, 0xFFDEE4F7, 0xFFD8B9F8, 0xFF4F3869, 0xFFF0DBFF,
    0xFF11131B, 0xFF191C25, 0xFF21242F, 0xFF2B2F3C, 0xFF363A49, 0xFFE3E6F0, 0xFFC0C5D6
)

private val DhuhrTokens = PaletteTokens(
    0xFF006874, 0xFFBDEFF7, 0xFF001F24, 0xFFD4E9EC, 0xFF0F282C, 0xFF4B5F88, 0xFFDDE4FF, 0xFF0C1C3C,
    0xFFF3FAFA, 0xFFEBF4F5, 0xFFE2EEF0, 0xFFD9E7E9, 0xFFCFE0E2, 0xFF141E20, 0xFF435356,
    0xFF81D3E0, 0xFF00363D, 0xFF004F58, 0xFFBDEFF7, 0xFF284145, 0xFFD2E8EC, 0xFFB8C9F2, 0xFF32466E, 0xFFDDE4FF,
    0xFF0C1415, 0xFF141D1F, 0xFF1B2628, 0xFF253133, 0xFF303C3E, 0xFFDBE7E9, 0xFFB5C7CA
)

private val AsrTokens = PaletteTokens(
    0xFF915416, 0xFFFFDCC2, 0xFF301600, 0xFFF7E2CE, 0xFF2C1907, 0xFF56632C, 0xFFDDEAB0, 0xFF172000,
    0xFFFFF8F2, 0xFFFAF0E6, 0xFFF3E6DA, 0xFFECDDD0, 0xFFE4D3C4, 0xFF231A12, 0xFF584435,
    0xFFFFB77C, 0xFF4C2700, 0xFF703D05, 0xFFFFDCC2, 0xFF4C3927, 0xFFF5DEC8, 0xFFC0CD91, 0xFF3E4A18, 0xFFDDEAB0,
    0xFF18110C, 0xFF211812, 0xFF2A2018, 0xFF352920, 0xFF40342A, 0xFFF0DFD2, 0xFFD8C1AF
)

private val MaghribTokens = PaletteTokens(
    0xFFC2521E, 0xFFFFDBCB, 0xFF381100, 0xFFF9DDD1, 0xFF311408, 0xFF6B5E2E, 0xFFF5E3A8, 0xFF231B00,
    0xFFFFF7F4, 0xFFFCEEE8, 0xFFF5E4DC, 0xFFEEDAD1, 0xFFE5CFC5, 0xFF261812, 0xFF5D4337,
    0xFFFFB595, 0xFF5B1E00, 0xFF8C3409, 0xFFFFDBCB, 0xFF533326, 0xFFF9DDD1, 0xFFD7C68E, 0xFF514619, 0xFFF5E3A8,
    0xFF1B110D, 0xFF241813, 0xFF2E2019, 0xFF392921, 0xFF45342B, 0xFFF5E0D7, 0xFFDFC1B4
)

private val IshaTokens = PaletteTokens(
    0xFF524E93, 0xFFE1DEFF, 0xFF100A4B, 0xFFE5E1F6, 0xFF1E1B33, 0xFF7B4D76, 0xFFFFD8F7, 0xFF310F2F,
    0xFFF8F7FD, 0xFFF1EFF9, 0xFFE9E6F4, 0xFFE1DDEF, 0xFFD8D3E8, 0xFF1C1A26, 0xFF4E4A62,
    0xFFC4C0FF, 0xFF231D61, 0xFF3A357A, 0xFFE1DEFF, 0xFF3B3654, 0xFFE4E0F5, 0xFFECBCE4, 0xFF60355D, 0xFFFFD8F7,
    0xFF12101B, 0xFF1A1825, 0xFF22202E, 0xFF2D2A3A, 0xFF383547, 0xFFE6E3F1, 0xFFC5C0D8
)

private val EmeraldTokens = PaletteTokens(
    0xFF0E6B4F, 0xFFB0F2D5, 0xFF002116, 0xFFD1EAE0, 0xFF0A241C, 0xFF3E6378, 0xFFC9E8FB, 0xFF001F2E,
    0xFFF2FBF7, 0xFFEAF5F0, 0xFFE0EEE8, 0xFFD6E6E0, 0xFFCBDDD6, 0xFF131E19, 0xFF41544C,
    0xFF7AD9B3, 0xFF003828, 0xFF00513B, 0xFFB0F2D5, 0xFF244036, 0xFFCDE9DD, 0xFFA4CBE2, 0xFF254B5F, 0xFFC9E8FB,
    0xFF0C1411, 0xFF141E1A, 0xFF1B2722, 0xFF25322C, 0xFF303E38, 0xFFDAE8E2, 0xFFB5C9C0
)

private val OliveTokens = PaletteTokens(
    0xFF4D6A35, 0xFFD2ECC0, 0xFF102203, 0xFFDFE8D6, 0xFF192112, 0xFF2E6868, 0xFFC4ECEB, 0xFF002020,
    0xFFF7FAF2, 0xFFF0F4E9, 0xFFE7EDE0, 0xFFDEE6D6, 0xFFD5DECC, 0xFF191E15, 0xFF495240,
    0xFFB3D19B, 0xFF223710, 0xFF375021, 0xFFD2ECC0, 0xFF333E2B, 0xFFDCE6D2, 0xFF9ACFD0, 0xFF134F50, 0xFFC4ECEB,
    0xFF11150E, 0xFF191E15, 0xFF21271C, 0xFF2C3326, 0xFF373F31, 0xFFE1E6DA, 0xFFC0C9B6
)

private val RoseTokens = PaletteTokens(
    0xFF963858, 0xFFFFD8E4, 0xFF3B031B, 0xFFF5DDE5, 0xFF311520, 0xFF7B5630, 0xFFFFDCBE, 0xFF2D1500,
    0xFFFDF6F8, 0xFFF7ECF0, 0xFFF1E2E7, 0xFFE9D8DE, 0xFFE0CDD4, 0xFF24171C, 0xFF5A414A,
    0xFFFFB0C9, 0xFF5D0F2F, 0xFF7A2241, 0xFFFFD8E4, 0xFF4B303A, 0xFFF3DBE3, 0xFFEFC095, 0xFF5F3F1B, 0xFFFFDCBE,
    0xFF1A1014, 0xFF23171C, 0xFF2C1F24, 0xFF37282E, 0xFF433339, 0xFFF2E0E6, 0xFFD6BAC4
)

fun resolveWidgetColors(
    colorSource: ColorSource,
    customPalette: CustomPalette,
    prayerPhase: String,
    isProhibited: Boolean,
    isDark: Boolean
): ColorScheme = when {
    isProhibited -> if (isDark) ProhibitedDark else ProhibitedLight
    colorSource == ColorSource.PRAYER_TIME -> when (prayerPhase) {
        "fajr" -> FajrTokens
        "sunrise" -> AsrTokens
        "dhuhr" -> DhuhrTokens
        "asr" -> AsrTokens
        "maghrib" -> MaghribTokens
        else -> IshaTokens
    }.toColorScheme(isDark)
    else -> when (customPalette) {
        CustomPalette.BRONZE_MOSQUE -> AsrTokens
        CustomPalette.EMERALD_SANCTUARY -> EmeraldTokens
        CustomPalette.TWILIGHT_INDIGO -> FajrTokens
        CustomPalette.OLIVE_SAGE -> OliveTokens
        CustomPalette.DAMASK_ROSE -> RoseTokens
        CustomPalette.SANDSTONE_CLAY -> MaghribTokens
    }.toColorScheme(isDark)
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
        isProhibited -> if (darkTheme) ProhibitedDark else ProhibitedLight
        colorSource == ColorSource.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> resolveWidgetColors(colorSource, customPalette, prayerPhase, isProhibited = false, isDark = darkTheme)
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        content = content
    )
}
