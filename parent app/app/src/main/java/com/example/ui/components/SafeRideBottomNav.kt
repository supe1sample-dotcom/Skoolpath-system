package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.SafeRideTheme

@Immutable
sealed class SafeRideScreen(
    val route: String,
    val titleRes: Int,
    val filledIcon: ImageVector,
    val outlinedIcon: ImageVector
) {
    data object Home : SafeRideScreen("home", R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home)
    data object BusDetails : SafeRideScreen("bus_details", R.string.nav_bus_details, Icons.Filled.DirectionsBus, Icons.Outlined.DirectionsBus)
    data object Attendance : SafeRideScreen("attendance", R.string.nav_attendance, Icons.Filled.EventAvailable, Icons.Outlined.EventAvailable)
    data object Settings : SafeRideScreen("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
    data object StopSelection : SafeRideScreen("stop_selection", R.string.select_bus_stop, Icons.Filled.DirectionsBus, Icons.Outlined.DirectionsBus)
    data object Notifications : SafeRideScreen("notifications", R.string.notifications_title, Icons.Filled.Home, Icons.Outlined.Home)
}

private val BottomNavItems = listOf(
    SafeRideScreen.Home,
    SafeRideScreen.BusDetails,
    SafeRideScreen.Attendance,
    SafeRideScreen.Settings
)

private val PillShape = RoundedCornerShape(9999.dp)

@Composable
fun SafeRideBottomNav(
    currentRoute: String,
    onNavigate: (String) -> Unit
) {
    val haptics = rememberAppHaptics()
    val reducedMotion = LocalReducedMotion.current
    val extended = SafeRideTheme.extendedColors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = PillShape,
                    ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                )
                .clip(PillShape),
            color = extended.surfaceCard.copy(alpha = 0.96f),
            tonalElevation = 3.dp,
            shape = PillShape
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItems.forEach { screen ->
                    val isSelected = currentRoute == screen.route
                    val backgroundColor by animateColorAsState(
                        targetValue = if (isSelected) extended.primaryTint else Color.Transparent,
                        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 220),
                        label = "nav_pill_bg_${screen.route}"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else extended.mutedText,
                        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 220),
                        label = "nav_icon_tint_${screen.route}"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected && !reducedMotion) 1.08f else 1f,
                        animationSpec = if (reducedMotion) {
                            snap()
                        } else {
                            spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        },
                        label = "nav_icon_scale_${screen.route}"
                    )

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .pressScale()
                            .clip(PillShape)
                            .semantics {
                                selected = isSelected
                                role = Role.Tab
                            }
                            .testTag("nav_${screen.route}"),
                        color = backgroundColor,
                        onClick = {
                            haptics.tick()
                            if (!isSelected) onNavigate(screen.route)
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) screen.filledIcon else screen.outlinedIcon,
                                contentDescription = stringResource(screen.titleRes),
                                tint = contentColor,
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}
