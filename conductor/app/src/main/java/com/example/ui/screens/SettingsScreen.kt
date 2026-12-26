package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.ConductorUiState
import com.example.ui.components.BackIconBox
import com.example.ui.theme.SkoolColors

@Composable
fun SettingsScreen(
    state: ConductorUiState,
    onBack: () -> Unit,
    onToggleConfirmEndTrip: (Boolean) -> Unit,
    onToggleLockMarkedAttendance: (Boolean) -> Unit,
    onTogglePendingReminder: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onResetDemoData: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SkoolColors.Background)
    ) {
        // Sticky Header
        Surface(
            color = SkoolColors.Surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        BackIconBox(
                            contentDescription = "Back to Home Dashboard",
                            onClick = onBack
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.headlineMedium,
                                color = SkoolColors.OnSurface
                            )
                            Text(
                                text = state.prefs.conductorName,
                                style = MaterialTheme.typography.bodySmall,
                                color = SkoolColors.OnSurfaceSubtle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    AnimatedVisibility(visible = state.settingsSavedVisible) {
                        Surface(
                            color = SkoolColors.SuccessTint,
                            contentColor = SkoolColors.OnSuccessTint,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("Saved", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
            }
        }

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                // Conductor Profile (bus number and registration intentionally omitted)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Conductor profile",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SkoolColors.OnSurface
                    )
                    Surface(
                        color = SkoolColors.Surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SkoolColors.Border),
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Surface(
                                color = SkoolColors.Primary,
                                contentColor = SkoolColors.OnPrimary,
                                shape = CircleShape,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = state.prefs.conductorInitials,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.prefs.conductorName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SkoolColors.OnSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "ID: ${state.prefs.conductorCode.ifBlank { "—" }} · ${state.prefs.schoolName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkoolColors.OnSurfaceSubtle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Appearance
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SkoolColors.OnSurface
                    )
                    Surface(
                        color = SkoolColors.Surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SkoolColors.Border),
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingToggleRow(
                                title = "Dark mode",
                                subtitle = "Use darker colors for comfortable low-light viewing",
                                checked = state.prefs.darkMode,
                                onCheckedChange = onToggleDarkMode,
                                testTag = "setting_dark_mode"
                            )
                        }
                    }
                }

                // Trip & Attendance Controls
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Trip & attendance",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SkoolColors.OnSurface
                    )
                    Surface(
                        color = SkoolColors.Surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SkoolColors.Border),
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingToggleRow(
                                title = "Confirm before ending trip",
                                subtitle = "Show confirmation prompt to prevent accidental stop",
                                checked = state.prefs.confirmEndTrip,
                                onCheckedChange = onToggleConfirmEndTrip,
                                testTag = "setting_confirm_end_trip"
                            )
                            HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
                            SettingToggleRow(
                                title = "Lock marked attendance",
                                subtitle = "Disable buttons after marking a student",
                                checked = state.prefs.lockMarkedAttendance,
                                onCheckedChange = onToggleLockMarkedAttendance,
                                testTag = "setting_lock_attendance"
                            )
                            HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
                            SettingToggleRow(
                                title = "Pending student reminder",
                                subtitle = "Alert if students are unmarked when ending trip",
                                checked = state.prefs.pendingReminder,
                                onCheckedChange = onTogglePendingReminder,
                                testTag = "setting_pending_reminder"
                            )
                        }
                    }
                }

                // Data & App
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Data & app",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SkoolColors.OnSurface
                    )
                    Surface(
                        color = SkoolColors.Surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SkoolColors.Border),
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Text(
                                        text = "App version",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SkoolColors.OnSurface
                                    )
                                    Text(
                                        text = "v1.4.0 · Offline-Ready",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SkoolColors.OnSurfaceSubtle
                                    )
                                }
                                Surface(
                                    color = SkoolColors.SuccessTint,
                                    contentColor = SkoolColors.OnSuccessTint,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Up to date",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onResetDemoData,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SkoolColors.Border),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = SkoolColors.SurfaceSubtle,
                                    contentColor = SkoolColors.OnErrorTint
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .testTag("reset_demo_data_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reset local demo data", style = MaterialTheme.typography.labelLarge)
                            }

                            OutlinedButton(
                                onClick = onSignOut,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SkoolColors.Border),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = SkoolColors.Surface,
                                    contentColor = SkoolColors.Primary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sign out", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 12.dp)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = SkoolColors.OnSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SkoolColors.OnSurfaceSubtle
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SkoolColors.OnPrimary,
                checkedTrackColor = SkoolColors.Primary,
                uncheckedThumbColor = SkoolColors.OnSurfaceSubtle,
                uncheckedTrackColor = SkoolColors.SurfaceSubtle,
                uncheckedBorderColor = SkoolColors.Border
            )
        )
    }
}
