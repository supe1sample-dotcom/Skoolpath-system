package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ThemeMode
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.SafeRideBottomNav
import com.example.ui.components.SafeRideBrandHeader
import com.example.ui.components.pressScale
import com.example.ui.components.rememberAppHaptics
import com.example.ui.theme.SafeRideTheme
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    parentName: String, parentInitials: String,
    parentPhone: String,
    themeMode: ThemeMode,
    unreadCount: Int,
    lastAddedStudentName: String?,
    listState: LazyListState = rememberLazyListState(),
    onConsumeAddedStudentFeedback: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAddStudent: () -> Unit,
    onLogOut: () -> Unit,
    onNavigate: (String) -> Unit
) {
    BackHandler { onNavigate("home") }

    var showLogoutDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = rememberAppHaptics()
    val extended = SafeRideTheme.extendedColors

    val displayPhone = parentPhone.ifBlank { stringResource(R.string.parent_phone) }

    LaunchedEffect(lastAddedStudentName) {
        if (lastAddedStudentName != null) {
            snackbarHostState.showSnackbar(
                context.getString(R.string.student_added_snackbar, lastAddedStudentName)
            )
            onConsumeAddedStudentFeedback()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            SafeRideBottomNav(
                currentRoute = "settings",
                onNavigate = onNavigate
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "settings_header", contentType = "header") {
                SafeRideBrandHeader(
                    title = stringResource(R.string.settings_title),
                    subtitle = stringResource(R.string.settings_subtitle),
                    unreadCount = unreadCount,
                    onOpenNotifications = { onNavigate("notifications") }
                )
            }

            item(key = "profile_card", contentType = "profile_card") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    AccountProfileCard(
                        parentName = parentName,
                        parentInitials = parentInitials,
                        phoneNumber = displayPhone,
                        onAddStudentClick = {
                            haptics.tick()
                            onOpenAddStudent()
                        }
                    )
                }
            }

            item(key = "notification_box", contentType = "notification_box") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    NotificationSettingsEntryCard(
                        onClick = {
                            haptics.tick()
                            onOpenNotificationSettings()
                        }
                    )
                }
            }

            item(key = "appearance_card", contentType = "appearance_card") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    AppearanceCard(
                        themeMode = themeMode,
                        onSelectThemeMode = { mode ->
                            haptics.tick()
                            onThemeModeChange(mode)
                        }
                    )
                }
            }

            item(key = "more_options_card", contentType = "more_options_card") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    MoreOptionsCard(
                        onSupportClick = {
                            haptics.tick()
                            coroutineScope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = context.getString(R.string.support_snackbar),
                                    actionLabel = context.getString(R.string.call_action)
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    val dialIntent = Intent(
                                        Intent.ACTION_DIAL,
                                        Uri.parse(context.getString(R.string.support_phone_uri))
                                    )
                                    try {
                                        context.startActivity(dialIntent)
                                    } catch (_: ActivityNotFoundException) {
                                        // Emulator/device without dialer; number already displayed in snackbar
                                    }
                                }
                            }
                        },
                        onAboutClick = {
                            haptics.tick()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(context.getString(R.string.about_snackbar))
                            }
                        }
                    )
                }
            }

            item(key = "logout_button", contentType = "logout_button") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Button(
                        onClick = {
                            haptics.tick()
                            showLogoutDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .pressScale()
                            .testTag("logout_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extended.errorBg,
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(text = stringResource(R.string.log_out), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        if (showLogoutDialog) {
            AlertDialog(
                onDismissRequest = { showLogoutDialog = false },
                title = { Text(text = stringResource(R.string.log_out_dialog_title)) },
                text = { Text(text = stringResource(R.string.log_out_dialog_desc)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            haptics.confirm()
                            showLogoutDialog = false
                            onLogOut()
                        }
                    ) {
                        Text(text = stringResource(R.string.log_out), color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            haptics.tick()
                            showLogoutDialog = false
                        }
                    ) {
                        Text(text = stringResource(R.string.cancel))
                    }
                }
            )
        }
    }
}

@Composable
private fun AccountProfileCard(
    parentName: String,
    parentInitials: String,
    phoneNumber: String,
    onAddStudentClick: () -> Unit
) {
    val extended = SafeRideTheme.extendedColors
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(2.dp, extended.primaryTint)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = parentInitials.ifBlank { stringResource(R.string.parent_initials) },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = parentName.ifBlank { stringResource(R.string.parent_name) },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = phoneNumber,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.mutedText
                    )
                }
            }

            IconButton(
                onClick = onAddStudentClick,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .size(48.dp)
                    .pressScale()
                    .background(extended.primaryTint, CircleShape)
                    .testTag("add_student_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.cd_add_student),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationSettingsEntryCard(
    onClick: () -> Unit
) {
    val extended = SafeRideTheme.extendedColors
    val openLabel = stringResource(R.string.cd_open_notification_settings)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale()
            .clickable(
                role = Role.Button,
                onClickLabel = openLabel,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) {}
            .testTag("open_notification_settings_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = extended.blueBg
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.notification_settings),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.notification_settings_box_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.mutedText
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = extended.mutedText
            )
        }
    }
}

@Composable
private fun AppearanceCard(
    themeMode: ThemeMode,
    onSelectThemeMode: (ThemeMode) -> Unit
) {
    val extended = SafeRideTheme.extendedColors
    val reducedMotion = LocalReducedMotion.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.appearance_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.appearance_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.mutedText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val isSelected = themeMode == mode
                    val icon = when (mode) {
                        ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                        ThemeMode.LIGHT -> Icons.Default.LightMode
                        ThemeMode.DARK -> Icons.Default.DarkMode
                    }
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        animationSpec = if (reducedMotion) snap() else tween(200),
                        label = "theme_bg_${mode.key}"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        animationSpec = if (reducedMotion) snap() else tween(200),
                        label = "theme_border_${mode.key}"
                    )
                    val fgColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        animationSpec = if (reducedMotion) snap() else tween(200),
                        label = "theme_fg_${mode.key}"
                    )

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .pressScale()
                            .semantics(mergeDescendants = true) {
                                selected = isSelected
                                role = Role.Tab
                            }
                            .testTag("theme_mode_${mode.key}"),
                        shape = RoundedCornerShape(10.dp),
                        color = bgColor,
                        border = BorderStroke(width = 1.dp, color = borderColor),
                        onClick = { onSelectThemeMode(mode) }
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else extended.mutedText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = fgColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreOptionsCard(
    onSupportClick: () -> Unit,
    onAboutClick: () -> Unit
) {
    val extended = SafeRideTheme.extendedColors
    val supportLabel = stringResource(R.string.cd_call_support)
    val aboutLabel = stringResource(R.string.cd_view_about)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.more_options),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .pressScale()
                    .clickable(
                        role = Role.Button,
                        onClickLabel = supportLabel,
                        onClick = onSupportClick
                    )
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                    Text(text = stringResource(R.string.support_option), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = extended.mutedText)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outline)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .pressScale()
                    .clickable(
                        role = Role.Button,
                        onClickLabel = aboutLabel,
                        onClick = onAboutClick
                    )
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                    Text(text = stringResource(R.string.about_option), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                Text(text = stringResource(R.string.app_version), style = MaterialTheme.typography.labelMedium, color = extended.mutedText)
            }
        }
    }
}
