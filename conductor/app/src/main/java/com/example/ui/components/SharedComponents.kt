package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SkoolColors

enum class AppRoute(val route: String) {
    Login("login"),
    Home("home"),
    TripDetails("trip_details"),
    Attendance("attendance"),
    Logs("logs"),
    Sync("sync"),
    Settings("settings")
}

@Composable
fun ConnectivityPill(
    isOnline: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bg = if (isOnline) SkoolColors.SuccessTint else SkoolColors.ErrorTint
    val fg = if (isOnline) SkoolColors.OnSuccessTint else SkoolColors.OnErrorTint
    val icon = if (isOnline) Icons.Filled.Wifi else Icons.Filled.WifiOff
    val label = if (isOnline) "Online" else "Offline"

    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .testTag("connectivity_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (isOnline) "Online" else "Offline",
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun BackIconBox(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = SkoolColors.Surface,
        contentColor = SkoolColors.OnSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SkoolColors.Border),
        modifier = modifier
            .size(48.dp)
            .testTag("back_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun TripStatusBadge(
    status: String,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon) = when (status) {
        "Running" -> Triple(SkoolColors.SuccessTint, SkoolColors.OnSuccessTint, Icons.Filled.PlayCircle)
        "Completed" -> Triple(SkoolColors.InfoTint, SkoolColors.OnInfoTint, Icons.Filled.TaskAlt)
        else -> Triple(SkoolColors.SurfaceSubtle, SkoolColors.OnSurfaceSubtle, Icons.Filled.Schedule)
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ActiveTripOfflineWarningBanner(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(SkoolColors.ErrorTint)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WifiOff,
                contentDescription = null,
                tint = SkoolColors.OnErrorTint,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = SkoolColors.OnErrorTint
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SkoolColors.OnErrorTint
                )
            }
        }
        HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
    }
}

@Composable
fun HomeSyncWarningBanner(
    isOnline: Boolean,
    pendingCount: Int,
    onViewSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    val text = if (!isOnline) {
        "Offline mode · $pendingCount pending sync"
    } else {
        "$pendingCount attendance event${if (pendingCount > 1) "s" else ""} pending sync"
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .background(SkoolColors.WarningTint)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = null,
                    tint = SkoolColors.OnWarningTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    color = SkoolColors.OnWarningTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "View sync",
                style = MaterialTheme.typography.labelMedium,
                color = SkoolColors.Secondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onViewSync)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("banner_view_sync")
            )
        }
        HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
    }
}

@Composable
fun ConductorBottomNavBar(
    currentRoute: AppRoute,
    pendingSyncCount: Int,
    onNavigate: (AppRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    data class NavTab(
        val route: AppRoute,
        val label: String,
        val selectedIcon: ImageVector,
        val unselectedIcon: ImageVector,
        val badgeCount: Int = 0
    )

    val tabs = listOf(
        NavTab(AppRoute.Home, "Home", Icons.Filled.Home, Icons.Outlined.Home),
        NavTab(AppRoute.TripDetails, "Trip", Icons.Filled.Route, Icons.Outlined.Route),
        NavTab(AppRoute.Attendance, "Attendance", Icons.Filled.HowToReg, Icons.Outlined.HowToReg),
        NavTab(AppRoute.Logs, "Logs", Icons.Filled.History, Icons.Outlined.History),
        NavTab(AppRoute.Sync, "Sync", Icons.Filled.Sync, Icons.Outlined.Sync, pendingSyncCount)
    )

    Surface(
        color = SkoolColors.Surface,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .height(64.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        val tint = if (selected) SkoolColors.Primary else SkoolColors.OnSurfaceSubtle
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                                .clickable { onNavigate(tab.route) }
                                .testTag("nav_${tab.route.route}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        tint = tint,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    if (tab.badgeCount > 0) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .offset(x = 10.dp, y = (-4).dp)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(SkoolColors.Warning)
                                        ) {
                                            Text(
                                                text = if (tab.badgeCount > 99) "99+" else tab.badgeCount.toString(),
                                                color = SkoolColors.OnWarning,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
