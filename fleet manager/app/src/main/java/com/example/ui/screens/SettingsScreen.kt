package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.NotificationSettings
import com.example.data.local.ThemeMode
import com.example.ui.components.FleetCard
import com.example.ui.components.FleetTopHeader
import com.example.ui.theme.fleetColors

@Composable
fun SettingsScreen(
    settings: NotificationSettings,
    onBackClick: () -> Unit,
    onToggleSetting: (key: String, enabled: Boolean) -> Unit,
    themeMode: ThemeMode = ThemeMode.DARK,
    onThemeModeChange: (ThemeMode) -> Unit = {}
) {
    val colors = MaterialTheme.fleetColors

    val items = listOf(
        SettingToggleItem(
            key = "busInactive",
            title = "Bus Inactive",
            subtitle = "High-priority alert when a bus stops reporting",
            checked = settings.busInactive
        ),
        SettingToggleItem(
            key = "busReconnected",
            title = "Bus Reconnected",
            subtitle = "Notify when an offline bus resumes signal",
            checked = settings.busReconnected
        ),
        SettingToggleItem(
            key = "tripStarted",
            title = "Trip Started",
            subtitle = "Notify when a conductor starts a trip",
            checked = settings.tripStarted
        ),
        SettingToggleItem(
            key = "tripEnded",
            title = "Trip Ended",
            subtitle = "Notify when a trip is completed",
            checked = settings.tripEnded
        ),
        SettingToggleItem(
            key = "gpsProblem",
            title = "GPS Problem",
            subtitle = "Notify on missing or stale GPS coordinates",
            checked = settings.gpsProblem
        ),
        SettingToggleItem(
            key = "attendancePending",
            title = "Attendance Pending",
            subtitle = "Notify when attendance sync is pending",
            checked = settings.attendancePending
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        FleetTopHeader(
            title = "Settings",
            subtitle = "Appearance & notifications",
            onBackClick = onBackClick,
            backContentDescription = "Back to More"
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Appearance",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Choose how Fleet Manager looks on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                FleetCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val themeOptions = listOf(
                            Triple(ThemeMode.DARK, "Dark", Icons.Filled.DarkMode),
                            Triple(ThemeMode.LIGHT, "Light", Icons.Filled.LightMode),
                            Triple(ThemeMode.SYSTEM, "System", Icons.Filled.SettingsBrightness)
                        )
                        themeOptions.forEach { (mode, label, icon) ->
                            val isSelected = themeMode == mode
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                border = if (isSelected) null else BorderStroke(1.dp, colors.borderStrong),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 56.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { onThemeModeChange(mode) }
                                    .testTag("theme_option_${mode.storageValue}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = "$label theme",
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Notification Settings",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Choose which fleet alerts trigger notifications on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                FleetCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    items.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 64.dp)
                                .clickable { onToggleSetting(item.key, !item.checked) }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("setting_row_${item.key}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText
                                )
                            }
                            Checkbox(
                                checked = item.checked,
                                onCheckedChange = { onToggleSetting(item.key, it) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = MaterialTheme.colorScheme.primary,
                                    uncheckedColor = colors.borderStrong
                                ),
                                modifier = Modifier.testTag("setting_checkbox_${item.key}")
                            )
                        }
                        if (index < items.lastIndex) {
                            HorizontalDivider(color = colors.border)
                        }
                    }
                }
            }
        }
    }
}

private data class SettingToggleItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val checked: Boolean
)
