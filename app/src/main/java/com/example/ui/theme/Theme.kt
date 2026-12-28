package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val AriaDarkColorScheme = darkColorScheme(
    primary = AriaIndigoLight,
    onPrimary = AriaIndigoDark,
    primaryContainer = AriaIndigoContainerDark,
    onPrimaryContainer = AriaIndigoContainer,
    secondary = Color(0xFFC4B5FD),
    onSecondary = Color(0xFF2E1065),
    secondaryContainer = Color(0xFF3B2C7A),
    onSecondaryContainer = Color(0xFFEDE9FE),
    background = AriaBackgroundDark,
    onBackground = AriaTextPrimaryDark,
    surface = AriaSurfaceDark,
    onSurface = AriaTextPrimaryDark,
    surfaceVariant = AriaSurfaceVariantDark,
    onSurfaceVariant = AriaTextSecondaryDark,
    outline = AriaOutlineDark,
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF7F1D1D),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

private val AriaLightColorScheme = lightColorScheme(
    primary = AriaIndigo,
    onPrimary = Color.White,
    primaryContainer = AriaIndigoContainer,
    onPrimaryContainer = AriaOnIndigoContainer,
    secondary = AriaViolet,
    onSecondary = Color.White,
    secondaryContainer = AriaVioletContainer,
    onSecondaryContainer = AriaOnVioletContainer,
    background = AriaBackgroundLight,
    onBackground = AriaTextPrimaryLight,
    surface = AriaSurfaceLight,
    onSurface = AriaTextPrimaryLight,
    surfaceVariant = AriaSurfaceVariantLight,
    onSurfaceVariant = AriaTextSecondaryLight,
    outline = AriaOutlineLight,
    error = AriaError,
    onError = Color.White,
    errorContainer = AriaErrorContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

enum class AppThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun AriaTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> AriaDarkColorScheme
        else -> AriaLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AriaTypography,
        shapes = AriaShapes,
        content = content
    )
}
