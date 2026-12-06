package com.vitalpulse.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val VitalDarkColorScheme = darkColorScheme(
    primary = PulseOrangeBright,
    onPrimary = Color(0xFF1A0A02),
    primaryContainer = PulseOrangeContainerDark,
    onPrimaryContainer = Color(0xFFFFD6C2),
    secondary = WaterCyanSoft,
    onSecondary = Color(0xFF062030),
    secondaryContainer = WaterContainerDark,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = ProteinEmeraldSoft,
    onTertiary = Color(0xFF032318),
    tertiaryContainer = ProteinContainerDark,
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceMid,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkBg,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceMid,
    surfaceContainerHigh = DarkSurfaceHigh,
    outline = DarkOutline,
    outlineVariant = Color(0xFF2D3750),
    error = AlertRed,
    onError = Color.White,
    errorContainer = AlertContainerDark,
    onErrorContainer = Color(0xFFFCA5A5)
)

private val VitalLightColorScheme = lightColorScheme(
    primary = PulseOrange,
    onPrimary = Color.White,
    primaryContainer = PulseOrangeContainerLight,
    onPrimaryContainer = PulseOrangeDeep,
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = WaterContainerLight,
    onSecondaryContainer = Color(0xFF075985),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    tertiaryContainer = ProteinContainerLight,
    onTertiaryContainer = Color(0xFF065F46),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceMid,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurfaceMid,
    surfaceContainerHigh = LightSurfaceHigh,
    outline = LightOutline,
    outlineVariant = Color(0xFFE6EAF3),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = AlertContainerLight,
    onErrorContainer = Color(0xFF991B1B)
)

val VitalShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VitalPulseTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> VitalDarkColorScheme
        else -> VitalLightColorScheme
    }

    if (!view.isInEditMode) {
        SideEffect {
            val window = (context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VitalTypography,
        shapes = VitalShapes,
        content = content
    )
}
