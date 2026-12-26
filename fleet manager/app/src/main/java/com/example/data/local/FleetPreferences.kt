package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.fleetDataStore: DataStore<Preferences> by preferencesDataStore(name = "fleet_prefs")

enum class ThemeMode(val storageValue: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System");

    companion object {
        fun fromStorage(value: String?): ThemeMode =
            entries.find { it.storageValue == value } ?: DARK
    }
}

data class NotificationSettings(
    val busInactive: Boolean = true,
    val busReconnected: Boolean = true,
    val tripStarted: Boolean = true,
    val tripEnded: Boolean = false,
    val gpsProblem: Boolean = true,
    val attendancePending: Boolean = true
)

data class SessionState(
    val isLoggedIn: Boolean = false,
    val schoolId: String = "",
    val schoolName: String = "",
    val username: String = "",
    val isOfflineMode: Boolean = false,
    val schoolCode: String = "--",
    val refreshedAt: String = "--",
    val schoolDisplayCode: String = "--",
    val managerCode: String = ""
)

class FleetPreferences(private val context: Context) {
    private object Keys {
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val SCHOOL_ID = stringPreferencesKey("school_id")
        val SCHOOL_NAME = stringPreferencesKey("school_name")
        val USERNAME = stringPreferencesKey("username")
        val IS_OFFLINE_MODE = booleanPreferencesKey("is_offline_mode")

        val THEME_MODE = stringPreferencesKey("theme_mode")

        val NOTIF_BUS_INACTIVE = booleanPreferencesKey("notif_bus_inactive")
        val NOTIF_BUS_RECONNECTED = booleanPreferencesKey("notif_bus_reconnected")
        val NOTIF_TRIP_STARTED = booleanPreferencesKey("notif_trip_started")
        val NOTIF_TRIP_ENDED = booleanPreferencesKey("notif_trip_ended")
        val NOTIF_GPS_PROBLEM = booleanPreferencesKey("notif_gps_problem")
        val NOTIF_ATTENDANCE_PENDING = booleanPreferencesKey("notif_attendance_pending")
    }

    val themeModeFlow: Flow<ThemeMode> = context.fleetDataStore.data.map { prefs ->
        ThemeMode.fromStorage(prefs[Keys.THEME_MODE])
    }

    val sessionFlow: Flow<SessionState> = context.fleetDataStore.data.map { prefs ->
        SessionState(
            isLoggedIn = prefs[Keys.IS_LOGGED_IN] ?: false,
            schoolId = prefs[Keys.SCHOOL_ID] ?: "",
            schoolName = prefs[Keys.SCHOOL_NAME] ?: "",
            username = prefs[Keys.USERNAME] ?: "",
            isOfflineMode = prefs[Keys.IS_OFFLINE_MODE] ?: false
        )
    }

    val notificationSettingsFlow: Flow<NotificationSettings> = context.fleetDataStore.data.map { prefs ->
        NotificationSettings(
            busInactive = prefs[Keys.NOTIF_BUS_INACTIVE] ?: true,
            busReconnected = prefs[Keys.NOTIF_BUS_RECONNECTED] ?: true,
            tripStarted = prefs[Keys.NOTIF_TRIP_STARTED] ?: true,
            tripEnded = prefs[Keys.NOTIF_TRIP_ENDED] ?: false,
            gpsProblem = prefs[Keys.NOTIF_GPS_PROBLEM] ?: true,
            attendancePending = prefs[Keys.NOTIF_ATTENDANCE_PENDING] ?: true
        )
    }

    suspend fun signIn(schoolId: String, username: String) {
        context.fleetDataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = true
            prefs[Keys.SCHOOL_ID] = schoolId.uppercase()
            prefs[Keys.SCHOOL_NAME] = ""
            prefs[Keys.USERNAME] = username
        }
    }

    suspend fun signOut() {
        context.fleetDataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = false
        }
    }

    suspend fun setOfflineMode(offline: Boolean) {
        context.fleetDataStore.edit { prefs ->
            prefs[Keys.IS_OFFLINE_MODE] = offline
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.fleetDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.storageValue
        }
    }

    suspend fun updateNotificationSetting(keyName: String, enabled: Boolean) {
        context.fleetDataStore.edit { prefs ->
            when (keyName) {
                "busInactive" -> prefs[Keys.NOTIF_BUS_INACTIVE] = enabled
                "busReconnected" -> prefs[Keys.NOTIF_BUS_RECONNECTED] = enabled
                "tripStarted" -> prefs[Keys.NOTIF_TRIP_STARTED] = enabled
                "tripEnded" -> prefs[Keys.NOTIF_TRIP_ENDED] = enabled
                "gpsProblem" -> prefs[Keys.NOTIF_GPS_PROBLEM] = enabled
                "attendancePending" -> prefs[Keys.NOTIF_ATTENDANCE_PENDING] = enabled
            }
        }
    }
}
