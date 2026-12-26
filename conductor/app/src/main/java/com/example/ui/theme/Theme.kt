package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val SkoolLightColorScheme = lightColorScheme(
    primary = SkoolLightPalette.primary,
    onPrimary = SkoolLightPalette.onPrimary,
    primaryContainer = SkoolLightPalette.infoTint,
    onPrimaryContainer = SkoolLightPalette.onInfoTint,
    secondary = SkoolLightPalette.secondary,
    onSecondary = SkoolLightPalette.onSecondary,
    secondaryContainer = SkoolLightPalette.surfaceSubtle,
    onSecondaryContainer = SkoolLightPalette.onSurface,
    background = SkoolLightPalette.background,
    onBackground = SkoolLightPalette.onBackground,
    surface = SkoolLightPalette.surface,
    onSurface = SkoolLightPalette.onSurface,
    surfaceVariant = SkoolLightPalette.surfaceSubtle,
    onSurfaceVariant = SkoolLightPalette.onSurfaceSubtle,
    outline = SkoolLightPalette.border,
    outlineVariant = SkoolLightPalette.border,
    error = SkoolLightPalette.error,
    onError = SkoolLightPalette.onError,
    errorContainer = SkoolLightPalette.errorTint,
    onErrorContainer = SkoolLightPalette.onErrorTint
)

private val SkoolDarkColorScheme = darkColorScheme(
    primary = SkoolDarkPalette.primary,
    onPrimary = SkoolDarkPalette.onPrimary,
    primaryContainer = SkoolDarkPalette.infoTint,
    onPrimaryContainer = SkoolDarkPalette.onInfoTint,
    secondary = SkoolDarkPalette.secondary,
    onSecondary = SkoolDarkPalette.onSecondary,
    secondaryContainer = SkoolDarkPalette.surfaceSubtle,
    onSecondaryContainer = SkoolDarkPalette.onSurface,
    background = SkoolDarkPalette.background,
    onBackground = SkoolDarkPalette.onBackground,
    surface = SkoolDarkPalette.surface,
    onSurface = SkoolDarkPalette.onSurface,
    surfaceVariant = SkoolDarkPalette.surfaceSubtle,
    onSurfaceVariant = SkoolDarkPalette.onSurfaceSubtle,
    outline = SkoolDarkPalette.border,
    outlineVariant = SkoolDarkPalette.border,
    error = SkoolDarkPalette.error,
    onError = SkoolDarkPalette.onError,
    errorContainer = SkoolDarkPalette.errorTint,
    onErrorContainer = SkoolDarkPalette.onErrorTint
)

val SkoolShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun SkoolPathTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) SkoolDarkPalette else SkoolLightPalette
    val colorScheme = if (darkTheme) SkoolDarkColorScheme else SkoolLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalSkoolPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SkoolTypography,
            shapes = SkoolShapes,
            content = content
        )
    }
}
