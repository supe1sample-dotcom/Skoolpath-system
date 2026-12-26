package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FleetExtendedColors(
    val surfaceCard: Color = FleetSurfaceCard,
    val onSurfaceCard: Color = FleetOnSurfaceCard,
    val mutedText: Color = FleetMutedText,
    val border: Color = FleetBorder,
    val borderStrong: Color = FleetBorderStrong,
    val success: Color = FleetSuccess,
    val successTint: Color = FleetSuccessTint,
    val onSuccessTint: Color = FleetOnSuccessTint,
    val warning: Color = FleetWarning,
    val warningTint: Color = FleetWarningTint,
    val onWarningTint: Color = FleetOnWarningTint,
    val errorTint: Color = FleetErrorTint,
    val onErrorTint: Color = FleetOnErrorTint,
    val infoTint: Color = FleetInfoTint,
    val onInfoTint: Color = FleetOnInfoTint,
    val neutralTint: Color = FleetNeutralTint,
    val onNeutralTint: Color = FleetOnNeutralTint,
    val mapBackground: Color = FleetMapBackground,
    val mapRoad: Color = FleetMapRoad,
    val mapRoute: Color = FleetMapRoute,
    val headerContainer: Color = FleetHeaderContainer,
    val onHeaderContainer: Color = FleetOnHeaderContainer,
    val undoAccent: Color = FleetUndoAccent
)

private val FleetLightExtendedColors = FleetExtendedColors()

private val FleetDarkExtendedColors = FleetExtendedColors(
    surfaceCard = FleetDarkSurfaceCard,
    onSurfaceCard = FleetDarkOnSurfaceCard,
    mutedText = FleetDarkMutedText,
    border = FleetDarkBorder,
    borderStrong = FleetDarkBorderStrong,
    success = FleetDarkSuccess,
    successTint = FleetDarkSuccessTint,
    onSuccessTint = FleetDarkOnSuccessTint,
    warning = FleetDarkWarning,
    warningTint = FleetDarkWarningTint,
    onWarningTint = FleetDarkOnWarningTint,
    errorTint = FleetDarkErrorTint,
    onErrorTint = FleetDarkOnErrorTint,
    infoTint = FleetDarkInfoTint,
    onInfoTint = FleetDarkOnInfoTint,
    neutralTint = FleetDarkNeutralTint,
    onNeutralTint = FleetDarkOnNeutralTint,
    mapBackground = FleetDarkMapBackground,
    mapRoad = FleetDarkMapRoad,
    mapRoute = FleetDarkMapRoute,
    headerContainer = FleetDarkHeaderContainer,
    onHeaderContainer = FleetDarkOnHeaderContainer,
    undoAccent = FleetDarkUndoAccent
)

val LocalFleetColors = staticCompositionLocalOf { FleetLightExtendedColors }

val MaterialTheme.fleetColors: FleetExtendedColors
    @Composable
    get() = LocalFleetColors.current

private val FleetLightColorScheme = lightColorScheme(
    primary = FleetPrimary,
    onPrimary = FleetOnPrimary,
    primaryContainer = FleetInfoTint,
    onPrimaryContainer = FleetOnInfoTint,
    secondary = FleetSecondary,
    onSecondary = FleetOnSecondary,
    secondaryContainer = FleetInfoTint,
    onSecondaryContainer = FleetOnInfoTint,
    background = FleetSurface,
    onBackground = FleetOnSurface,
    surface = FleetSurface,
    onSurface = FleetOnSurface,
    surfaceVariant = FleetSurfaceCard,
    onSurfaceVariant = FleetMutedText,
    surfaceContainer = FleetSurfaceCard,
    surfaceContainerHigh = FleetSurfaceCard,
    surfaceContainerLow = FleetSurface,
    outline = FleetBorderStrong,
    outlineVariant = FleetBorder,
    error = FleetError,
    onError = FleetOnError,
    errorContainer = FleetErrorTint,
    onErrorContainer = FleetOnErrorTint
)

private val FleetDarkColorScheme = darkColorScheme(
    primary = FleetDarkPrimary,
    onPrimary = FleetDarkOnPrimary,
    primaryContainer = FleetDarkInfoTint,
    onPrimaryContainer = FleetDarkOnInfoTint,
    secondary = FleetDarkSecondary,
    onSecondary = FleetDarkOnSecondary,
    secondaryContainer = FleetDarkInfoTint,
    onSecondaryContainer = FleetDarkOnInfoTint,
    background = FleetDarkSurface,
    onBackground = FleetDarkOnSurface,
    surface = FleetDarkSurface,
    onSurface = FleetDarkOnSurface,
    surfaceVariant = FleetDarkSurfaceCard,
    onSurfaceVariant = FleetDarkMutedText,
    surfaceContainer = FleetDarkSurfaceCard,
    surfaceContainerHigh = FleetDarkSurfaceCard,
    surfaceContainerLow = FleetDarkSurface,
    outline = FleetDarkBorderStrong,
    outlineVariant = FleetDarkBorder,
    error = FleetDarkError,
    onError = FleetDarkOnError,
    errorContainer = FleetDarkErrorTint,
    onErrorContainer = FleetDarkOnErrorTint
)

val FleetShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun FleetManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FleetDarkColorScheme else FleetLightColorScheme
    val extendedColors = if (darkTheme) FleetDarkExtendedColors else FleetLightExtendedColors
    CompositionLocalProvider(LocalFleetColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FleetTypography,
            shapes = FleetShapes,
            content = content
        )
    }
}
