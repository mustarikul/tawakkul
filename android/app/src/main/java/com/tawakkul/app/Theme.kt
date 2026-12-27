package com.tawakkul.app

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val BricolageGrotesque = FontFamily(
    Font(R.font.bricolage_grotesque_semibold, FontWeight.SemiBold),
    Font(R.font.bricolage_grotesque_bold, FontWeight.Bold),
    Font(R.font.bricolage_grotesque_extrabold, FontWeight.ExtraBold)
)

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold)
)

val NotoSansBengali = FontFamily(
    Font(R.font.noto_sans_bengali_regular, FontWeight.Normal),
    Font(R.font.noto_sans_bengali_regular, FontWeight.Medium),
    Font(R.font.noto_sans_bengali_semibold, FontWeight.SemiBold),
    Font(R.font.noto_sans_bengali_bold, FontWeight.Bold),
    Font(R.font.noto_sans_bengali_bold, FontWeight.ExtraBold)
)

fun tawakkulTypography(langBn: Boolean): Typography {
    val displayFamily = if (langBn) NotoSansBengali else BricolageGrotesque
    val bodyFamily = if (langBn) NotoSansBengali else PlusJakartaSans
    return Typography(
        displaySmall = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.8).sp),
        headlineLarge = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.7).sp),
        headlineMedium = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 29.sp, letterSpacing = (-0.6).sp),
        headlineSmall = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, lineHeight = 26.sp, letterSpacing = (-0.5).sp),
        titleLarge = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, lineHeight = 23.sp, letterSpacing = (-0.4).sp),
        titleMedium = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = (-0.3).sp),
        titleSmall = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = (-0.2).sp),
        bodyLarge = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp),
        bodyMedium = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
        bodySmall = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp),
        labelMedium = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp),
        labelSmall = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp)
    )
}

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

enum class CustomPalette(val label: String, val swatch: Color) {
    BRONZE_MOSQUE("Mosque", Color(0xFFA66D2E)),
    EMERALD_SANCTUARY("Emerald", Color(0xFF146B52)),
    TWILIGHT_INDIGO("Twilight", Color(0xFF3C4B9A)),
    DESERT_SAGE("Olive", Color(0xFF4E6B38)),
    DAMASK_ROSE("Damask", Color(0xFF923B58)),
    SANDSTONE_CLAY("Sandstone", Color(0xFF9C4E2C))
}

data class PrayerPhaseChip(val id: String, val label: String, val swatch: Color)

val prayerPhaseChips = listOf(
    PrayerPhaseChip("fajr", "Fajr", Color(0xFF43558C)),
    PrayerPhaseChip("sunrise", "Morning", Color(0xFF9B650D)),
    PrayerPhaseChip("dhuhr", "Dhuhr", Color(0xFF006874)),
    PrayerPhaseChip("asr", "Asr", Color(0xFF9B561B)),
    PrayerPhaseChip("maghrib", "Maghrib", Color(0xFFC2521E)),
    PrayerPhaseChip("isha", "Isha", Color(0xFF575592)),
    PrayerPhaseChip("night", "Tahajjud", Color(0xFF465D91))
)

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

// EXACT tokens synced 1:1 with src/lib/themes.ts
private data class PaletteTokens(
    val primaryL: Long, val primaryContainerL: Long, val onPrimaryContainerL: Long,
    val secondaryL: Long, val secondaryContainerL: Long, val onSecondaryContainerL: Long,
    val tertiaryL: Long, val tertiaryContainerL: Long, val onTertiaryContainerL: Long,
    val bgL: Long, val lowL: Long, val midL: Long, val highL: Long, val highestL: Long,
    val onSurfL: Long, val onSurfVarL: Long,
    val primaryD: Long, val onPrimaryD: Long, val primaryContainerD: Long, val onPrimaryContainerD: Long,
    val secondaryD: Long, val onSecondaryD: Long, val secondaryContainerD: Long, val onSecondaryContainerD: Long,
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
        secondary = Color(secondaryD),
        onSecondary = Color(onSecondaryD),
        secondaryContainer = Color(secondaryContainerD),
        onSecondaryContainer = Color(onSecondaryContainerD),
        tertiary = Color(tertiaryD),
        onTertiary = Color(onSecondaryD),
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
        secondary = Color(secondaryL),
        onSecondary = Color.White,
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

private val ProhibitedTokens = PaletteTokens(
    0xFF7B112B, 0xFFFBD7DF, 0xFF3B0212, 0xFF754D56, 0xFFF9DCE1, 0xFF2C1118, 0xFF7C5432, 0xFFFFE0C7, 0xFF2C1600,
    0xFFFBF3F4, 0xFFF6EBED, 0xFFF0E2E5, 0xFFE8D8DB, 0xFFDFCDD1, 0xFF241417, 0xFF5A3F45,
    0xFFFFB2C0, 0xFF54061B, 0xFF6E0D26, 0xFFFFD9DF, 0xFFE6BCC4, 0xFF43252C, 0xFF58363E, 0xFFFFD9DF, 0xFFF0BA8E, 0xFF5E3B1D, 0xFFFFDCC0,
    0xFF1B0B0F, 0xFF251116, 0xFF2D151B, 0xFF381C23, 0xFF45242D, 0xFFF5E0E4, 0xFFD9BCC2
)

private val SystemTokens = PaletteTokens(
    0xFF4C662B, 0xFFCDEDA3, 0xFF102000, 0xFF586249, 0xFFDCE7C8, 0xFF151E0B, 0xFF386663, 0xFFBCECE7, 0xFF00201E,
    0xFFF9FAEF, 0xFFF3F4E9, 0xFFEEEFE3, 0xFFE8E9DE, 0xFFE2E3D8, 0xFF1A1C16, 0xFF44483D,
    0xFFB1D18A, 0xFF1F3701, 0xFF354E16, 0xFFCDEDA3, 0xFFBFCBAD, 0xFF2A331E, 0xFF404A33, 0xFFDCE7C8, 0xFFA0D0CB, 0xFF1F4E4B, 0xFFBCECE7,
    0xFF12140E, 0xFF1A1C16, 0xFF1E201A, 0xFF282B24, 0xFF33362E, 0xFFE2E3D8, 0xFFC5C8BA
)

private val FajrTokens = PaletteTokens(
    0xFF43558C, 0xFFD9E2FF, 0xFF001946, 0xFF575E71, 0xFFDCE2F9, 0xFF141B2C, 0xFF715573, 0xFFFCD7FA, 0xFF29132D,
    0xFFF9F9FF, 0xFFF3F3FA, 0xFFEDEDF4, 0xFFE7E8EE, 0xFFE2E2E9, 0xFF1A1B20, 0xFF44474F,
    0xFFB0C6FF, 0xFF11295E, 0xFF2B3E74, 0xFFD9E2FF, 0xFFC0C6DC, 0xFF293041, 0xFF404659, 0xFFDCE2F9, 0xFFDFBCDF, 0xFF583E5A, 0xFFFCD7FA,
    0xFF111318, 0xFF1A1B20, 0xFF1E1F25, 0xFF282A2F, 0xFF33353A, 0xFFE2E2E9, 0xFFC4C6D0
)

private val SunriseTokens = PaletteTokens(
    0xFF9B650D, 0xFFFFDFB2, 0xFF2D1A00, 0xFF725A40, 0xFFFEDDBC, 0xFF291805, 0xFF57643A, 0xFFDAEAB4, 0xFF161F02,
    0xFFFFF8F1, 0xFFF9F1E7, 0xFFF3EBE1, 0xFFEDE5DB, 0xFFE7DFD5, 0xFF201A13, 0xFF514539,
    0xFFF9BE6B, 0xFF4B2D00, 0xFF6C4300, 0xFFFFDFB2, 0xFFE0C1A2, 0xFF402C16, 0xFF58422B, 0xFFFEDDBC, 0xFFBECB99, 0xFF3F4B25, 0xFFDAEAB4,
    0xFF17120D, 0xFF201A14, 0xFF241E18, 0xFF2F2821, 0xFF3A322B, 0xFFECE0D4, 0xFFD5C4B4
)

private val DhuhrTokens = PaletteTokens(
    0xFF006874, 0xFF9EEFFD, 0xFF001F24, 0xFF4A6267, 0xFFCDE7EC, 0xFF051F23, 0xFF525E7D, 0xFFDAE2FF, 0xFF0E1B37,
    0xFFF5FAFB, 0xFFEFF5F6, 0xFFE9EFF0, 0xFFE3E9EA, 0xFFDEE3E5, 0xFF171D1E, 0xFF3F484A,
    0xFF82D3E0, 0xFF00363D, 0xFF004F58, 0xFF9EEFFD, 0xFFB1CBD0, 0xFF1C3438, 0xFF334B4F, 0xFFCDE7EC, 0xFFBAC6EA, 0xFF3B4664, 0xFFDAE2FF,
    0xFF0E1415, 0xFF171D1E, 0xFF1B2122, 0xFF252B2C, 0xFF303637, 0xFFDEE3E5, 0xFFBFC8CA
)

private val AsrTokens = PaletteTokens(
    0xFF9B561B, 0xFFFFDCBF, 0xFF311300, 0xFF755844, 0xFFFFDCBF, 0xFF2B1607, 0xFF5F6135, 0xFFE5E7AE, 0xFF1B1D00,
    0xFFFFF8F4, 0xFFF9F0E9, 0xFFF3EAE3, 0xFFEDE4DC, 0xFFE6DDD5, 0xFF211A14, 0xFF52443A,
    0xFFFFB87C, 0xFF502500, 0xFF743D06, 0xFFFFDCBF, 0xFFE4BFA6, 0xFF422B1A, 0xFF5B412E, 0xFFFFDCBF, 0xFFC8CA94, 0xFF474920, 0xFFE5E7AE,
    0xFF18120D, 0xFF201914, 0xFF251D17, 0xFF2F2721, 0xFF3B322B, 0xFFEDE0D5, 0xFFD6C3B5
)

private val MaghribTokens = PaletteTokens(
    0xFFC2521E, 0xFFFFDBCC, 0xFF390F00, 0xFF775749, 0xFFFFDBCC, 0xFF2C160B, 0xFF5F6233, 0xFFE5E7AE, 0xFF1C1D00,
    0xFFFFF8F4, 0xFFFAF0EA, 0xFFF5EAE3, 0xFFEFE4DC, 0xFFE9DDD5, 0xFF231A15, 0xFF53433B,
    0xFFFFB595, 0xFF5C1E00, 0xFF83320A, 0xFFFFDBCC, 0xFFE7BEB0, 0xFF442A1E, 0xFF5D4033, 0xFFFFDBCC, 0xFFC8CA93, 0xFF474A1E, 0xFFE5E7AE,
    0xFF19110D, 0xFF221915, 0xFF271E19, 0xFF322823, 0xFF3D322C, 0xFFEFE0D8, 0xFFD8C2B7
)

private val IshaTokens = PaletteTokens(
    0xFF575592, 0xFFE1DFFF, 0xFF13104B, 0xFF5C5D72, 0xFFE1E0F9, 0xFF191A2C, 0xFF79536A, 0xFFFFD8EC, 0xFF2E1125,
    0xFFFCF8FF, 0xFFF5F2FA, 0xFFF0ECF4, 0xFFEAE7EF, 0xFFE4E1E9, 0xFF1B1B21, 0xFF46464F,
    0xFFC0BEFF, 0xFF282661, 0xFF3F3D78, 0xFFE1DFFF, 0xFFC5C4DD, 0xFF2E2F42, 0xFF444559, 0xFFE1E0F9, 0xFFE8B9D4, 0xFF5F3C51, 0xFFFFD8EC,
    0xFF13131A, 0xFF1B1B23, 0xFF1F1F28, 0xFF2A2933, 0xFF35343E, 0xFFE4E1EA, 0xFFC7C5D0
)

private val NightTokens = PaletteTokens(
    0xFF465D91, 0xFFD9E2FF, 0xFF001944, 0xFF575E71, 0xFFDCE2F9, 0xFF141B2C, 0xFF715573, 0xFFFCD7FB, 0xFF29132D,
    0xFFFAF8FF, 0xFFF4F3FA, 0xFFEEEDF4, 0xFFE8E7EF, 0xFFE2E2E9, 0xFF1A1B20, 0xFF44464F,
    0xFFB0C6FF, 0xFF142E60, 0xFF2D4578, 0xFFD9E2FF, 0xFFC0C6DC, 0xFF293042, 0xFF404659, 0xFFDCE2F9, 0xFFDFBCDF, 0xFF583E5A, 0xFFFCD7FB,
    0xFF101319, 0xFF191C23, 0xFF1D2028, 0xFF272A32, 0xFF32353D, 0xFFE2E2EA, 0xFFC5C6D0
)

private val BronzeTokens = PaletteTokens(
    0xFFA66D2E, 0xFFFFDDB8, 0xFF2B1700, 0xFF755941, 0xFFFFDDB8, 0xFF2A1707, 0xFF5D6237, 0xFFE2E7B1, 0xFF1A1E00,
    0xFFFDF8F4, 0xFFF7F0EA, 0xFFF1E8DF, 0xFFEBE1D7, 0xFFE4D9CE, 0xFF201A15, 0xFF52453A,
    0xFFF6BD7A, 0xFF472A00, 0xFF66400C, 0xFFFFDDB8, 0xFFE3C0A2, 0xFF422C17, 0xFF5B422C, 0xFFFFDDB8, 0xFFC6CB97, 0xFF454A21, 0xFFE2E7B1,
    0xFF16120F, 0xFF1E1915, 0xFF231E19, 0xFF2D2721, 0xFF38312A, 0xFFEEE0D5, 0xFFD6C4B5
)

private val EmeraldTokens = PaletteTokens(
    0xFF146B52, 0xFFA4F3D3, 0xFF002116, 0xFF4B6359, 0xFFCEE9DB, 0xFF072018, 0xFF406276, 0xFFC4E7FF, 0xFF001E2C,
    0xFFF5FBF6, 0xFFEFF5F0, 0xFFE9EFEA, 0xFFE4EAE5, 0xFFDEE4DF, 0xFF171D1A, 0xFF3F4944,
    0xFF88D6B8, 0xFF003828, 0xFF00513C, 0xFFA4F3D3, 0xFFB2CCC0, 0xFF1E352C, 0xFF344C42, 0xFFCEE9DB, 0xFFA8CBE2, 0xFF284A5D, 0xFFC4E7FF,
    0xFF0F1512, 0xFF171D1A, 0xFF1B211E, 0xFF252B28, 0xFF303633, 0xFFDEE4DF, 0xFFBFC9C3
)

private val IndigoTokens = PaletteTokens(
    0xFF3C4B9A, 0xFFDDE1FF, 0xFF001258, 0xFF595D72, 0xFFDFE1F9, 0xFF171B2C, 0xFF76546D, 0xFFFFD7F2, 0xFF2C1227,
    0xFFFBF8FF, 0xFFF5F2FB, 0xFFEFECF5, 0xFFE9E7F0, 0xFFE3E1EA, 0xFF1B1B21, 0xFF45464F,
    0xFFB9C3FF, 0xFF0E1F6A, 0xFF243480, 0xFFDDE1FF, 0xFFC3C5DD, 0xFF2B3042, 0xFF414659, 0xFFDFE1F9, 0xFFE4BAD8, 0xFF5C3D54, 0xFFFFD7F2,
    0xFF12131B, 0xFF1B1B23, 0xFF1F1F28, 0xFF292A33, 0xFF34343E, 0xFFE3E1EA, 0xFFC6C5D0
)

private val OliveTokens = PaletteTokens(
    0xFF4E6B38, 0xFFCFF2B3, 0xFF0D2000, 0xFF57624A, 0xFFDBE7C9, 0xFF151E0B, 0xFF386663, 0xFFBCECE7, 0xFF00201E,
    0xFFF9FAF1, 0xFFF3F4EB, 0xFFEDEFE5, 0xFFE7E9DF, 0xFFE2E3DA, 0xFF1A1C16, 0xFF44483E,
    0xFFB3D599, 0xFF21370E, 0xFF365222, 0xFFCFF2B3, 0xFFBFCBAD, 0xFF29341F, 0xFF3F4B34, 0xFFDBE7C9, 0xFFA0D0CB, 0xFF1F4E4B, 0xFFBCECE7,
    0xFF12140E, 0xFF1A1C16, 0xFF1E201A, 0xFF282B24, 0xFF33362F, 0xFFE2E3DA, 0xFFC4C8BB
)

private val RoseTokens = PaletteTokens(
    0xFF923B58, 0xFFFFD9E2, 0xFF3B0018, 0xFF75565E, 0xFFFFD9E2, 0xFF2B151B, 0xFF7B5634, 0xFFFFDCBF, 0xFF2D1600,
    0xFFFFF8F8, 0xFFFBF0F2, 0xFFF5EAEC, 0xFFEFE4E6, 0xFFE9DEE0, 0xFF22191B, 0xFF524347,
    0xFFFFB1C7, 0xFF59112C, 0xFF752341, 0xFFFFD9E2, 0xFFE4BDC6, 0xFF422930, 0xFF5B3F46, 0xFFFFD9E2, 0xFFEDBC92, 0xFF603F20, 0xFFFFDCBF,
    0xFF191113, 0xFF22191B, 0xFF261D1F, 0xFF312729, 0xFF3C3234, 0xFFEFE0E2, 0xFFD6C2C6
)

private val ClayTokens = PaletteTokens(
    0xFF9C4E2C, 0xFFFFDBCD, 0xFF360F00, 0xFF775749, 0xFFFFDBCD, 0xFF2C160C, 0xFF655F31, 0xFFEDE4AA, 0xFF1F1C00,
    0xFFFFF8F6, 0xFFFAF0EC, 0xFFF4EAE5, 0xFFEEE4DF, 0xFFE8DED9, 0xFF221A16, 0xFF53433D,
    0xFFFFB596, 0xFF581F05, 0xFF7B3617, 0xFFFFDBCD, 0xFFE7BDB0, 0xFF442A1E, 0xFF5D4033, 0xFFFFDBCD, 0xFFD1C890, 0xFF4D471C, 0xFFEDE4AA,
    0xFF19120F, 0xFF221A16, 0xFF261E1A, 0xFF312824, 0xFF3C332F, 0xFFEFE0D9, 0xFFD8C2B9
)

fun resolveWidgetColors(
    colorSource: ColorSource,
    customPalette: CustomPalette,
    prayerPhase: String,
    isProhibited: Boolean,
    isDark: Boolean
): ColorScheme = when {
    isProhibited -> ProhibitedTokens
    colorSource == ColorSource.SYSTEM -> SystemTokens
    colorSource == ColorSource.PRAYER_TIME -> when (prayerPhase) {
        "fajr" -> FajrTokens
        "sunrise" -> SunriseTokens
        "dhuhr" -> DhuhrTokens
        "asr" -> AsrTokens
        "maghrib" -> MaghribTokens
        "isha" -> IshaTokens
        else -> NightTokens
    }
    else -> when (customPalette) {
        CustomPalette.BRONZE_MOSQUE -> BronzeTokens
        CustomPalette.EMERALD_SANCTUARY -> EmeraldTokens
        CustomPalette.TWILIGHT_INDIGO -> IndigoTokens
        CustomPalette.DESERT_SAGE -> OliveTokens
        CustomPalette.DAMASK_ROSE -> RoseTokens
        CustomPalette.SANDSTONE_CLAY -> ClayTokens
    }
}.toColorScheme(isDark)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TawakkulTheme(
    darkTheme: Boolean,
    colorSource: ColorSource,
    customPalette: CustomPalette,
    prayerPhase: String,
    isProhibited: Boolean,
    langBn: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val colorScheme = remember(darkTheme, colorSource, customPalette, prayerPhase, isProhibited) {
        when {
            isProhibited -> ProhibitedTokens.toColorScheme(darkTheme)
            colorSource == ColorSource.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            else -> resolveWidgetColors(colorSource, customPalette, prayerPhase, isProhibited = false, isDark = darkTheme)
        }
    }
    val typography = remember(langBn) { tawakkulTypography(langBn) }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        typography = typography,
        motionScheme = MotionScheme.expressive(),
        content = content
    )
}
