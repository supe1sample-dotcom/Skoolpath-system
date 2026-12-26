package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BusAlert
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChildBusInfo
import com.example.data.model.StudentStatus
import com.example.ui.theme.SafeRideTheme

@Composable
fun NotificationBellButton(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "notification_button"
) {
    val extended = SafeRideTheme.extendedColors
    val haptics = rememberAppHaptics()

    Box(modifier = modifier) {
        IconButton(
            onClick = {
                haptics.tick()
                onClick()
            },
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .size(48.dp)
                .pressScale()
                .background(extended.surfaceCard, CircleShape)
                .testTag(testTag)
        ) {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = stringResource(R.string.cd_open_notifications),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        if (unreadCount > 0) {
            Badge(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Text(
                    text = unreadCount.toString(),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
fun SafeRideBrandHeader(
    title: String,
    subtitle: String,
    unreadCount: Int = 0,
    onOpenNotifications: (() -> Unit)? = null
) {
    val extended = SafeRideTheme.extendedColors
    val decorCircleColor = extended.headerTint.copy(alpha = 0.12f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = extended.headerBg,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
            )
            .drawBehind {
                drawCircle(
                    color = decorCircleColor,
                    radius = 80.dp.toPx(),
                    center = Offset(size.width + 30.dp.toPx(), -10.dp.toPx())
                )
            }
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.brand_header),
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.headerTint,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = extended.headerText
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.headerTint
                )
            }

            if (onOpenNotifications != null) {
                NotificationBellButton(
                    unreadCount = unreadCount,
                    onClick = onOpenNotifications,
                    testTag = "header_notification_button"
                )
            }
        }
    }
}

@Composable
fun SafeRideBackTopBar(
    title: String,
    subtitle: String,
    backContentDescription: String,
    backTestTag: String,
    onBack: () -> Unit,
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    val extended = SafeRideTheme.extendedColors
    val haptics = rememberAppHaptics()

    Surface(
        color = extended.headerBg,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptics.tick()
                        onBack()
                    },
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .size(48.dp)
                        .pressScale()
                        .background(extended.surfaceCard, CircleShape)
                        .testTag(backTestTag)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = backContentDescription,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = extended.headerText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.headerTint,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = trailingContent
            )
        }
    }
}

@Composable
fun ChildSelectorChips(
    children: List<ChildBusInfo>,
    selectedChildId: String,
    onSelectChild: (String) -> Unit,
    chipTagPrefix: String
) {
    val extended = SafeRideTheme.extendedColors
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberAppHaptics()

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(children, key = { it.id }) { child ->
            val isSelected = selectedChildId == child.id
            val childLabel = if (chipTagPrefix == "attendance_child_chip") child.name else child.name.substringBefore(" ")
            val containerColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else extended.surfaceCard,
                animationSpec = if (reducedMotion) snap() else tween(200),
                label = "chip_bg_${child.id}"
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                animationSpec = if (reducedMotion) snap() else tween(200),
                label = "chip_border_${child.id}"
            )
            val titleColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                animationSpec = if (reducedMotion) snap() else tween(200),
                label = "chip_title_${child.id}"
            )
            val subColor by animateColorAsState(
                targetValue = if (isSelected) extended.headerTint else extended.mutedText,
                animationSpec = if (reducedMotion) snap() else tween(200),
                label = "chip_sub_${child.id}"
            )

            Surface(
                modifier = Modifier
                    .widthIn(min = 96.dp)
                    .heightIn(min = 48.dp)
                    .pressScale()
                    .semantics(mergeDescendants = true) {
                        selected = isSelected
                        role = Role.Tab
                    }
                    .testTag("${chipTagPrefix}_${child.id}"),
                shape = RoundedCornerShape(10.dp),
                color = containerColor,
                border = BorderStroke(width = 1.dp, color = borderColor),
                onClick = {
                    haptics.tick()
                    onSelectChild(child.id)
                }
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = childLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = titleColor
                    )
                    Text(
                        text = if (chipTagPrefix == "attendance_child_chip") child.admissionNumber.ifBlank { child.busCode } else child.busCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = subColor
                    )
                }
            }
        }
    }
}

@Composable
fun TripStatusBadge(
    isRunning: Boolean,
    modifier: Modifier = Modifier
) {
    val extended = SafeRideTheme.extendedColors
    val reducedMotion = LocalReducedMotion.current
    val bgColor by animateColorAsState(
        targetValue = if (isRunning) extended.successBg else extended.errorBg,
        animationSpec = if (reducedMotion) snap() else tween(220),
        label = "trip_badge_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (isRunning) extended.success else MaterialTheme.colorScheme.error,
        animationSpec = if (reducedMotion) snap() else tween(220),
        label = "trip_badge_fg"
    )
    val icon = if (isRunning) Icons.Default.DirectionsBus else Icons.Default.BusAlert
    val label = stringResource(if (isRunning) R.string.bus_running else R.string.bus_not_running)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(99.dp),
        color = bgColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fgColor
            )
        }
    }
}

@Composable
fun StudentStatusBadge(
    status: StudentStatus,
    modifier: Modifier = Modifier,
    clockTime: String? = null
) {
    val extended = SafeRideTheme.extendedColors
    val reducedMotion = LocalReducedMotion.current
    val (targetBg, targetFg, icon) = when (status) {
        StudentStatus.UNAVAILABLE, StudentStatus.NOT_PICKED_YET -> Triple(
            extended.blueBg,
            MaterialTheme.colorScheme.secondary,
            Icons.Default.Schedule
        )
        StudentStatus.PICKED -> Triple(
            extended.successBg,
            extended.success,
            Icons.Default.CheckCircle
        )
        StudentStatus.DROPPED -> Triple(
            extended.warningBg,
            extended.warning,
            Icons.Default.Home
        )
        StudentStatus.ABSENT -> Triple(
            extended.errorBg,
            MaterialTheme.colorScheme.error,
            Icons.Default.Warning
        )
    }

    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = if (reducedMotion) snap() else tween(220),
        label = "student_badge_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = targetFg,
        animationSpec = if (reducedMotion) snap() else tween(220),
        label = "student_badge_fg"
    )

    val hasTime = !clockTime.isNullOrBlank()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(99.dp),
        color = bgColor,
        border = if (hasTime) BorderStroke(1.dp, fgColor.copy(alpha = 0.28f)) else null
    ) {
        Row(
            modifier = Modifier.padding(
                start = 10.dp,
                end = if (hasTime) 5.dp else 10.dp,
                top = if (hasTime) 4.dp else 5.dp,
                bottom = if (hasTime) 4.dp else 5.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (hasTime) FontWeight.SemiBold else FontWeight.Medium,
                color = fgColor
            )
            if (hasTime) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = fgColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = clockTime.orEmpty(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = fgColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberShimmerBrush(): Brush? {
    if (LocalReducedMotion.current) return null
    val transition = rememberInfiniteTransition(label = "shimmer_transition")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )
    val base = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val highlight = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translateAnim - 250f, 0f),
        end = Offset(translateAnim, 180f)
    )
}

@Composable
fun SkeletonPlaceholder(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val brush = rememberShimmerBrush()
    val fallbackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    Box(
        modifier = modifier
            .clip(shape)
            .let { mod ->
                if (brush != null) mod.background(brush) else mod.background(fallbackColor)
            }
    )
}

@Composable
fun EtaSkeletonBlock(modifier: Modifier = Modifier) {
    SkeletonPlaceholder(
        modifier = modifier
            .width(116.dp)
            .height(38.dp)
            .testTag("eta_skeleton"),
        shape = RoundedCornerShape(10.dp)
    )
}

@Composable
fun AttendanceSkeletonList(
    count: Int = 4,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("attendance_skeleton_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(count) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkeletonPlaceholder(
                            modifier = Modifier
                                .width(112.dp)
                                .height(16.dp)
                        )
                        SkeletonPlaceholder(
                            modifier = Modifier
                                .width(72.dp)
                                .height(12.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        SkeletonPlaceholder(
                            modifier = Modifier.size(34.dp),
                            shape = CircleShape
                        )
                        SkeletonPlaceholder(
                            modifier = Modifier.size(34.dp),
                            shape = CircleShape
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MapZoomControls(
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val buttonShape = RoundedCornerShape(10.dp)
    val surfaceColor = SafeRideTheme.extendedColors.surfaceCard
    val tintColor = MaterialTheme.colorScheme.primary
    val haptics = rememberAppHaptics()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(
            onClick = {
                haptics.tick()
                onZoomIn()
            },
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .size(48.dp)
                .pressScale()
                .background(surfaceColor, buttonShape)
                .testTag("map_zoom_in")
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.cd_zoom_in),
                tint = tintColor,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(
            onClick = {
                haptics.tick()
                onZoomOut()
            },
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .size(48.dp)
                .pressScale()
                .background(surfaceColor, buttonShape)
                .testTag("map_zoom_out")
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = stringResource(R.string.cd_zoom_out),
                tint = tintColor,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(
            onClick = {
                haptics.tick()
                onReset()
            },
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .size(48.dp)
                .pressScale()
                .background(surfaceColor, buttonShape)
                .testTag("map_reset")
        ) {
            Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = stringResource(R.string.cd_reset_map),
                tint = tintColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
