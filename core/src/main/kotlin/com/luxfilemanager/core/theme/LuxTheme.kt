package com.luxfilemanager.core.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxfilemanager.domain.model.ThemeMode

@Immutable
data class LuxExtendedColors(
    val groupedBackground: Color,
    val cardSurface: Color,
    val elevatedPill: Color,
    val subtleDivider: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val accentBlue: Color,
    val accentIndigo: Color,
    val folderBlue: Color,
    val imagesAmber: Color,
    val videosPurple: Color,
    val audioRose: Color,
    val downloadsGreen: Color,
    val apksTeal: Color,
    val archivesSlate: Color,
    val destructiveRed: Color,
    val warningOrange: Color,
    val successGreen: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val navBarSurface: Color,
    val navBarBorder: Color
)

private val LightExtendedColors = LuxExtendedColors(
    groupedBackground = Color(0xFFF2F2F7),
    cardSurface = Color(0xFFFFFFFF),
    elevatedPill = Color(0xFFEFEFF4),
    subtleDivider = Color(0xFFE5E5EA),
    secondaryLabel = Color(0xFF6C6C70),
    tertiaryLabel = Color(0xFFAEAEB2),
    accentBlue = Color(0xFF007AFF),
    accentIndigo = Color(0xFF5856D6),
    folderBlue = Color(0xFF42A5F5),
    imagesAmber = Color(0xFFFF9500),
    videosPurple = Color(0xFFAF52DE),
    audioRose = Color(0xFFFF2D55),
    downloadsGreen = Color(0xFF34C759),
    apksTeal = Color(0xFF30B0C7),
    archivesSlate = Color(0xFF636366),
    destructiveRed = Color(0xFFFF3B30),
    warningOrange = Color(0xFFFF9500),
    successGreen = Color(0xFF34C759),
    shimmerBase = Color(0xFFECECF1),
    shimmerHighlight = Color(0xFFF7F7FA),
    navBarSurface = Color(0xF5FFFFFF),
    navBarBorder = Color(0x1A000000)
)

private val DarkExtendedColors = LuxExtendedColors(
    groupedBackground = Color(0xFF000000),
    cardSurface = Color(0xFF1C1C1E),
    elevatedPill = Color(0xFF2C2C2E),
    subtleDivider = Color(0xFF38383A),
    secondaryLabel = Color(0xFF98989F),
    tertiaryLabel = Color(0xFF636366),
    accentBlue = Color(0xFF0A84FF),
    accentIndigo = Color(0xFF5E5CE6),
    folderBlue = Color(0xFF64B5F6),
    imagesAmber = Color(0xFFFF9F0A),
    videosPurple = Color(0xFFBF5AF2),
    audioRose = Color(0xFFFF375F),
    downloadsGreen = Color(0xFF30D158),
    apksTeal = Color(0xFF40C8E0),
    archivesSlate = Color(0xFF98989D),
    destructiveRed = Color(0xFFFF453A),
    warningOrange = Color(0xFFFF9F0A),
    successGreen = Color(0xFF30D158),
    shimmerBase = Color(0xFF242426),
    shimmerHighlight = Color(0xFF363639),
    navBarSurface = Color(0xF01C1C1E),
    navBarBorder = Color(0x28FFFFFF)
)

private val LuxLightScheme = lightColorScheme(
    primary = Color(0xFF007AFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5F1FF),
    onPrimaryContainer = Color(0xFF004088),
    secondary = Color(0xFF5856D6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECEBFF),
    onSecondaryContainer = Color(0xFF2A2773),
    tertiary = Color(0xFF34C759),
    onTertiary = Color.White,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111114),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111114),
    surfaceVariant = Color(0xFFF2F2F7),
    onSurfaceVariant = Color(0xFF6C6C70),
    outline = Color(0xFFD1D1D6),
    outlineVariant = Color(0xFFE5E5EA),
    error = Color(0xFFFF3B30),
    onError = Color.White,
    errorContainer = Color(0xFFFFECEA),
    onErrorContainer = Color(0xFF93000A)
)

private val LuxDarkScheme = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF00326B),
    onPrimaryContainer = Color(0xFFD0E6FF),
    secondary = Color(0xFF5E5CE6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF262466),
    onSecondaryContainer = Color(0xFFDEDEFF),
    tertiary = Color(0xFF30D158),
    onTertiary = Color(0xFF00210A),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFF98989F),
    outline = Color(0xFF48484A),
    outlineVariant = Color(0xFF38383A),
    error = Color(0xFFFF453A),
    onError = Color.White,
    errorContainer = Color(0xFF5A1210),
    onErrorContainer = Color(0xFFFFDAD6)
)

val LuxTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.2.sp
    )
)

val LuxShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalLuxColors = staticCompositionLocalOf { LightExtendedColors }
val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalHapticsEnabled = staticCompositionLocalOf { true }
val LocalCompactMode = staticCompositionLocalOf { false }

object LuxTheme {
    val colors: LuxExtendedColors
        @Composable get() = LocalLuxColors.current

    val reduceMotion: Boolean
        @Composable get() = LocalReduceMotion.current

    val hapticsEnabled: Boolean
        @Composable get() = LocalHapticsEnabled.current

    val compactMode: Boolean
        @Composable get() = LocalCompactMode.current
}

@Composable
fun LuxFileManagerTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    reduceAnimationsPreference: Boolean = false,
    hapticsEnabled: Boolean = true,
    compactMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

    val context = LocalContext.current
    val systemAnimatorScale = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
    }
    val reduceMotion = reduceAnimationsPreference || systemAnimatorScale == 0f

    CompositionLocalProvider(
        LocalLuxColors provides if (useDark) DarkExtendedColors else LightExtendedColors,
        LocalReduceMotion provides reduceMotion,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalCompactMode provides compactMode
    ) {
        MaterialTheme(
            colorScheme = if (useDark) LuxDarkScheme else LuxLightScheme,
            typography = LuxTypography,
            shapes = LuxShapes,
            content = content
        )
    }
}
