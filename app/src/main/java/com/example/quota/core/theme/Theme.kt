package com.example.quota.core.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = BrandOrange,
    onPrimary = PrimaryText,
    secondary = SecondaryText,
    onSecondary = PrimaryText,
    background = DarkBackground,
    onBackground = PrimaryText,
    surface = DarkSurface,
    onSurface = PrimaryText,
    surfaceVariant = NumpadBackground,
    onSurfaceVariant = SecondaryText,
    error = ErrorRed,
    onError = PrimaryText,
    outline = DividerColor
)

private val LightColorScheme = lightColorScheme(
    primary = BrandOrange,
    onPrimary = Color(0xFF000000),
    secondary = Color(0xFF5E5E5E),
    onSecondary = Color(0xFF000000),
    background = Color(0xFFF5F5F5),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFE5E5E5),
    onSurfaceVariant = Color(0xFF5E5E5E),
    error = ErrorRed,
    onError = Color(0xFFFFFFFF),
    outline = Color(0xFFE5E5E5)
)

@Composable
fun QuotaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = QuotaTypography,
        shapes = QuotaShapes,
        content = content
    )
}
