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
data class LuxPalette(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val surfaceTonal: Color,
    val hairline: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentOn: Color,
    val navSurface: Color,
    val navIndicator: Color,
    val navHairline: Color,
    val skeleton: Color,
    // Editorial, muted category accents (used delicately for icons only)
    val folderTint: Color,
    val imagesTint: Color,
    val videosTint: Color,
    val audioTint: Color,
    val docsTint: Color,
    val downloadsTint: Color,
    val apksTint: Color,
    val archivesTint: Color,
    val success: Color,
    val warning: Color,
    val danger: Color
)

private val AuraLightPalette = LuxPalette(
    isDark = false,
    canvas = Color(0xFFF6F6F8),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFECECF0),
    surfaceTonal = Color(0xFFE3E4EA),
    hairline = Color(0xFFE8E8ED),
    inkPrimary = Color(0xFF111113),
    inkSecondary = Color(0xFF6B6B73),
    inkTertiary = Color(0xFF9A9AA3),
    accent = Color(0xFF0A66FF),
    accentSoft = Color(0xFFEAF2FF),
    accentOn = Color.White,
    navSurface = Color(0xFAFFFFFF),
    navIndicator = Color(0x140A66FF),
    navHairline = Color(0x14000000),
    skeleton = Color(0xFFE9E9EE),
    folderTint = Color(0xFF2563EB),
    imagesTint = Color(0xFFD97706),
    videosTint = Color(0xFF6D28D9),
    audioTint = Color(0xFFE11D48),
    docsTint = Color(0xFF0A66FF),
    downloadsTint = Color(0xFF059669),
    apksTint = Color(0xFF0891B2),
    archivesTint = Color(0xFF52525B),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626)
)

private val AuraDarkPalette = LuxPalette(
    isDark = true,
    canvas = Color(0xFF09090B),
    surface = Color(0xFF161619),
    surfaceMuted = Color(0xFF232328),
    surfaceTonal = Color(0xFF2E2E35),
    hairline = Color(0xFF26262C),
    inkPrimary = Color(0xFFF4F4F6),
    inkSecondary = Color(0xFF9E9EA8),
    inkTertiary = Color(0xFF666670),
    accent = Color(0xFF4C9AFF),
    accentSoft = Color(0xFF162742),
    accentOn = Color(0xFF04142B),
    navSurface = Color(0xF518181C),
    navIndicator = Color(0x284C9AFF),
    navHairline = Color(0x1FFFFFFF),
    skeleton = Color(0xFF232328),
    folderTint = Color(0xFF60A5FA),
    imagesTint = Color(0xFFF59E0B),
    videosTint = Color(0xFFA78BFA),
    audioTint = Color(0xFFFB7185),
    docsTint = Color(0xFF60A5FA),
    downloadsTint = Color(0xFF34D399),
    apksTint = Color(0xFF22D3EE),
    archivesTint = Color(0xFFA1A1AA),
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFF87171)
)

private val LightScheme = lightColorScheme(
    primary = AuraLightPalette.accent,
    onPrimary = Color.White,
    primaryContainer = AuraLightPalette.accentSoft,
    onPrimaryContainer = Color(0xFF003B99),
    secondary = Color(0xFF52525B),
    onSecondary = Color.White,
    secondaryContainer = AuraLightPalette.surfaceMuted,
    onSecondaryContainer = AuraLightPalette.inkPrimary,
    tertiary = AuraLightPalette.success,
    onTertiary = Color.White,
    background = AuraLightPalette.canvas,
    onBackground = AuraLightPalette.inkPrimary,
    surface = AuraLightPalette.surface,
    onSurface = AuraLightPalette.inkPrimary,
    surfaceVariant = AuraLightPalette.surfaceMuted,
    onSurfaceVariant = AuraLightPalette.inkSecondary,
    outline = Color(0xFFD4D4DC),
    outlineVariant = AuraLightPalette.hairline,
    error = AuraLightPalette.danger,
    onError = Color.White,
    errorContainer = Color(0xFFFEECEC),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkScheme = darkColorScheme(
    primary = AuraDarkPalette.accent,
    onPrimary = AuraDarkPalette.accentOn,
    primaryContainer = AuraDarkPalette.accentSoft,
    onPrimaryContainer = Color(0xFFD1E5FF),
    secondary = Color(0xFFA1A1AA),
    onSecondary = Color(0xFF111113),
    secondaryContainer = AuraDarkPalette.surfaceMuted,
    onSecondaryContainer = AuraDarkPalette.inkPrimary,
    tertiary = AuraDarkPalette.success,
    onTertiary = Color(0xFF022C22),
    background = AuraDarkPalette.canvas,
    onBackground = AuraDarkPalette.inkPrimary,
    surface = AuraDarkPalette.surface,
    onSurface = AuraDarkPalette.inkPrimary,
    surfaceVariant = AuraDarkPalette.surfaceMuted,
    onSurfaceVariant = AuraDarkPalette.inkSecondary,
    outline = Color(0xFF3E3E47),
    outlineVariant = AuraDarkPalette.hairline,
    error = AuraDarkPalette.danger,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF3B1214),
    onErrorContainer = Color(0xFFFECACA)
)

// Backward-compatible property names kept strictly internal to LuxTheme via aliases
val LuxTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.7).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.35).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.25).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.15).sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.15.sp
    )
)

val LuxShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Immutable
object LuxDimens {
    val ScreenHorizontal = 18.dp
    val CardPadding = 16.dp
    val CardRadius = 22.dp
    val RowRadius = 14.dp
    val SectionGap = 20.dp
    val MinTouch = 48.dp
    val BottomNavClearance = 106.dp
}

val LocalLuxPalette = staticCompositionLocalOf { AuraLightPalette }
val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalHapticsEnabled = staticCompositionLocalOf { true }
val LocalCompactMode = staticCompositionLocalOf { false }

object LuxTheme {
    val palette: LuxPalette
        @Composable get() = LocalLuxPalette.current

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
    val systemScale = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
    }
    val reduceMotion = reduceAnimationsPreference || systemScale == 0f

    CompositionLocalProvider(
        LocalLuxPalette provides if (useDark) AuraDarkPalette else AuraLightPalette,
        LocalReduceMotion provides reduceMotion,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalCompactMode provides compactMode
    ) {
        MaterialTheme(
            colorScheme = if (useDark) DarkScheme else LightScheme,
            typography = LuxTypography,
            shapes = LuxShapes,
            content = content
        )
    }
}
