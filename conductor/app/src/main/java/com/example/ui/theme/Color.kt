package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class SkoolColorPalette(
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onSecondary: Color,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceSubtle: Color,
    val onSurfaceSubtle: Color,
    val muted: Color,
    val border: Color,
    val disabled: Color,
    val onDisabled: Color,
    val heroContainer: Color,
    val onHeroContainer: Color,

    val success: Color,
    val onSuccess: Color,
    val successTint: Color,
    val onSuccessTint: Color,

    val warning: Color,
    val onWarning: Color,
    val warningTint: Color,
    val onWarningTint: Color,

    val error: Color,
    val onError: Color,
    val errorTint: Color,
    val onErrorTint: Color,

    val info: Color,
    val onInfo: Color,
    val infoTint: Color,
    val onInfoTint: Color,

    val purpleAccent: Color,
    val purpleTint: Color,
    val onPurpleTint: Color,

    val tealAccent: Color,
    val tealTint: Color,
    val onTealTint: Color
)

val SkoolLightPalette = SkoolColorPalette(
    primary = Color(0xFF173B57),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF2878A5),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF4F7FA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceSubtle = Color(0xFFF1F5F9),
    onSurfaceSubtle = Color(0xFF334155),
    muted = Color(0xFF475569),
    border = Color(0xFFD5DFE9),
    disabled = Color(0xFFCBD5E1),
    onDisabled = Color(0xFF334155),
    heroContainer = Color(0xFF173B57),
    onHeroContainer = Color(0xFFFFFFFF),

    success = Color(0xFF15803D),
    onSuccess = Color(0xFFFFFFFF),
    successTint = Color(0xFFECFDF5),
    onSuccessTint = Color(0xFF14532D),

    warning = Color(0xFFB45309),
    onWarning = Color(0xFFFFFFFF),
    warningTint = Color(0xFFFFFBEB),
    onWarningTint = Color(0xFF78350F),

    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorTint = Color(0xFFFEF2F2),
    onErrorTint = Color(0xFF991B1B),

    info = Color(0xFF2878A5),
    onInfo = Color(0xFFFFFFFF),
    infoTint = Color(0xFFEFF6FF),
    onInfoTint = Color(0xFF1E40AF),

    purpleAccent = Color(0xFF7C3AED),
    purpleTint = Color(0xFFF5F3FF),
    onPurpleTint = Color(0xFF5B21B6),

    tealAccent = Color(0xFF0D9488),
    tealTint = Color(0xFFF0FDFA),
    onTealTint = Color(0xFF115E59)
)

val SkoolDarkPalette = SkoolColorPalette(
    primary = Color(0xFF4DAFE6),
    onPrimary = Color(0xFF071522),
    secondary = Color(0xFF2B84B5),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFF0B121C),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF131D2B),
    onSurface = Color(0xFFF1F5F9),
    surfaceSubtle = Color(0xFF1B283A),
    onSurfaceSubtle = Color(0xFFCBD5E1),
    muted = Color(0xFF94A3B8),
    border = Color(0xFF2A3B52),
    disabled = Color(0xFF243142),
    onDisabled = Color(0xFF94A3B8),
    heroContainer = Color(0xFF173652),
    onHeroContainer = Color(0xFFF8FAFC),

    success = Color(0xFF16A34A),
    onSuccess = Color(0xFFFFFFFF),
    successTint = Color(0xFF102A1E),
    onSuccessTint = Color(0xFF6EE7B7),

    warning = Color(0xFFD97706),
    onWarning = Color(0xFFFFFFFF),
    warningTint = Color(0xFF2D1E0A),
    onWarningTint = Color(0xFFFCD34D),

    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorTint = Color(0xFF321317),
    onErrorTint = Color(0xFFFCA5A5),

    info = Color(0xFF38BDF8),
    onInfo = Color(0xFF082F49),
    infoTint = Color(0xFF11263B),
    onInfoTint = Color(0xFF7DD3FC),

    purpleAccent = Color(0xFFA78BFA),
    purpleTint = Color(0xFF221A3B),
    onPurpleTint = Color(0xFFDDD6FE),

    tealAccent = Color(0xFF2DD4BF),
    tealTint = Color(0xFF0F2B2A),
    onTealTint = Color(0xFF99F6E4)
)

val LocalSkoolPalette = staticCompositionLocalOf { SkoolLightPalette }

object SkoolColors {
    val Primary: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.primary
    val OnPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onPrimary
    val Secondary: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.secondary
    val OnSecondary: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onSecondary
    val Background: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.background
    val OnBackground: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onBackground
    val Surface: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.surface
    val OnSurface: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onSurface
    val SurfaceSubtle: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.surfaceSubtle
    val OnSurfaceSubtle: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onSurfaceSubtle
    val Muted: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.muted
    val Border: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.border
    val Disabled: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.disabled
    val OnDisabled: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onDisabled
    val HeroContainer: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.heroContainer
    val OnHeroContainer: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onHeroContainer

    val Success: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.success
    val OnSuccess: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onSuccess
    val SuccessTint: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.successTint
    val OnSuccessTint: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onSuccessTint

    val Warning: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.warning
    val OnWarning: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onWarning
    val WarningTint: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.warningTint
    val OnWarningTint: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onWarningTint

    val Error: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.error
    val OnError: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onError
    val ErrorTint: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.errorTint
    val OnErrorTint: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onErrorTint

    val Info: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.info
    val OnInfo: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onInfo
    val InfoTint: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.infoTint
    val OnInfoTint: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onInfoTint

    val PurpleAccent: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.purpleAccent
    val PurpleTint: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.purpleTint
    val OnPurpleTint: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onPurpleTint

    val TealAccent: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.tealAccent
    val TealTint: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.tealTint
    val OnTealTint: Color
        @Composable @ReadOnlyComposable get() = LocalSkoolPalette.current.onTealTint
}
