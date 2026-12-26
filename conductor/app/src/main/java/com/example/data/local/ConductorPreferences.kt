package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "skoolpath_prefs")

data class LastAttendanceAction(
    val tripId: String,
    val studentId: String,
    val studentName: String,
    val prevStatus: String,
    val prevTime: String?,
    val newStatus: String,
    val newTime: String
)

data class ConductorPrefsState(
    val isLoggedIn: Boolean = false,
    val username: String = "",
    val conductorCode: String = "",
    val conductorName: String = "",
    val conductorInitials: String = "",
    val schoolId: String = "",
    val schoolName: String = "",
    val schoolZone: String = "Asia/Kolkata",
    val busNumber: String = "",
    val busRegistration: String = "",
    val passwordHash: String = "",
    val selectedTripId: String = "",
    val simulatedOffline: Boolean = false,
    val gpsStatusLabel: String = "Updating",
    val lastGpsTime: String = "",
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
    val confirmEndTrip: Boolean = true,
    val lockMarkedAttendance: Boolean = true,
    val pendingReminder: Boolean = true,
    val darkMode: Boolean = false,
    val lastAction: LastAttendanceAction? = null
)

fun hashPassword(raw: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

class ConductorPreferences(private val context: Context) {
    suspend fun setServerProfile(schoolId: String, username: String, name: String, bus: String, registration: String, schoolName:String, schoolZone:String = "Asia/Kolkata", conductorCode:String = "") {
        context.dataStore.edit {
            it[Keys.SCHOOL_ID]=schoolId; it[Keys.SCHOOL_NAME]=schoolName
            it[Keys.SCHOOL_ZONE]=schoolZone.ifBlank { "Asia/Kolkata" }
            it[Keys.USERNAME]=username; it[Keys.CONDUCTOR_NAME]=name
            it[Keys.CONDUCTOR_CODE]=conductorCode
            it[Keys.CONDUCTOR_INITIALS]=name.split(" ").mapNotNull { word -> word.firstOrNull() }.joinToString("")
            it[Keys.BUS_NUMBER]=bus; it[Keys.BUS_REG]=registration
            it[Keys.SIMULATED_OFFLINE]=false
        }
    }

    private object Keys {
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val USERNAME = stringPreferencesKey("username")
        val CONDUCTOR_CODE = stringPreferencesKey("conductor_code")
        val CONDUCTOR_NAME = stringPreferencesKey("conductor_name")
        val CONDUCTOR_INITIALS = stringPreferencesKey("conductor_initials")
        val SCHOOL_ID = stringPreferencesKey("school_id")
        val SCHOOL_ZONE = stringPreferencesKey("school_zone")
        val SCHOOL_NAME = stringPreferencesKey("school_name")
        val BUS_NUMBER = stringPreferencesKey("bus_number")
        val BUS_REG = stringPreferencesKey("bus_reg")
        val PASSWORD_HASH = stringPreferencesKey("password_hash")
        val SELECTED_TRIP_ID = stringPreferencesKey("selected_trip_id")
        val SIMULATED_OFFLINE = booleanPreferencesKey("simulated_offline")
        val GPS_STATUS_LABEL = stringPreferencesKey("gps_status_label")
        val LAST_GPS_TIME = stringPreferencesKey("last_gps_time")
        val LAST_LAT = doublePreferencesKey("last_lat")
        val LAST_LNG = doublePreferencesKey("last_lng")
        val CONFIRM_END_TRIP = booleanPreferencesKey("confirm_end_trip")
        val LOCK_MARKED_ATTENDANCE = booleanPreferencesKey("lock_marked_attendance")
        val PENDING_REMINDER = booleanPreferencesKey("pending_reminder")
        val DARK_MODE = booleanPreferencesKey("dark_mode")

        val LAST_ACT_TRIP_ID = stringPreferencesKey("last_act_trip_id")
        val LAST_ACT_STUDENT_ID = stringPreferencesKey("last_act_student_id")
        val LAST_ACT_STUDENT_NAME = stringPreferencesKey("last_act_student_name")
        val LAST_ACT_PREV_STATUS = stringPreferencesKey("last_act_prev_status")
        val LAST_ACT_PREV_TIME = stringPreferencesKey("last_act_prev_time")
        val LAST_ACT_NEW_STATUS = stringPreferencesKey("last_act_new_status")
        val LAST_ACT_NEW_TIME = stringPreferencesKey("last_act_new_time")
    }

    val prefsFlow: Flow<ConductorPrefsState> = context.dataStore.data.map { prefs ->
        val actTripId = prefs[Keys.LAST_ACT_TRIP_ID]
        val actStudentId = prefs[Keys.LAST_ACT_STUDENT_ID]
        val actStudentName = prefs[Keys.LAST_ACT_STUDENT_NAME]
        val actPrevStatus = prefs[Keys.LAST_ACT_PREV_STATUS]
        val actNewStatus = prefs[Keys.LAST_ACT_NEW_STATUS]
        val actNewTime = prefs[Keys.LAST_ACT_NEW_TIME]
        val lastAction = if (
            !actTripId.isNullOrEmpty() &&
            !actStudentId.isNullOrEmpty() &&
            !actStudentName.isNullOrEmpty() &&
            !actPrevStatus.isNullOrEmpty() &&
            !actNewStatus.isNullOrEmpty() &&
            !actNewTime.isNullOrEmpty()
        ) {
            LastAttendanceAction(
                tripId = actTripId,
                studentId = actStudentId,
                studentName = actStudentName,
                prevStatus = actPrevStatus,
                prevTime = prefs[Keys.LAST_ACT_PREV_TIME],
                newStatus = actNewStatus,
                newTime = actNewTime
            )
        } else {
            null
        }

        ConductorPrefsState(
            isLoggedIn = prefs[Keys.IS_LOGGED_IN] ?: false,
            username = prefs[Keys.USERNAME] ?: "",
            conductorCode = prefs[Keys.CONDUCTOR_CODE] ?: "",
            conductorName = prefs[Keys.CONDUCTOR_NAME] ?: "",
            conductorInitials = prefs[Keys.CONDUCTOR_INITIALS] ?: "",
            schoolId = prefs[Keys.SCHOOL_ID] ?: "",
            schoolZone = prefs[Keys.SCHOOL_ZONE] ?: "Asia/Kolkata",
            schoolName = prefs[Keys.SCHOOL_NAME] ?: "",
            busNumber = prefs[Keys.BUS_NUMBER] ?: "",
            busRegistration = prefs[Keys.BUS_REG] ?: "",
            passwordHash = prefs[Keys.PASSWORD_HASH] ?: "",
            selectedTripId = prefs[Keys.SELECTED_TRIP_ID] ?: "",
            simulatedOffline = prefs[Keys.SIMULATED_OFFLINE] ?: false,
            gpsStatusLabel = prefs[Keys.GPS_STATUS_LABEL] ?: "Updating",
            lastGpsTime = prefs[Keys.LAST_GPS_TIME] ?: "",
            lastLatitude = prefs[Keys.LAST_LAT],
            lastLongitude = prefs[Keys.LAST_LNG],
            confirmEndTrip = prefs[Keys.CONFIRM_END_TRIP] ?: true,
            lockMarkedAttendance = prefs[Keys.LOCK_MARKED_ATTENDANCE] ?: true,
            pendingReminder = prefs[Keys.PENDING_REMINDER] ?: true,
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            lastAction = lastAction
        )
    }

    suspend fun getCurrent(): ConductorPrefsState = prefsFlow.first()

    suspend fun setLoggedIn(loggedIn: Boolean, username: String? = null, newPasswordHash: String? = null) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = loggedIn
            if (username != null) prefs[Keys.USERNAME] = username
            if (newPasswordHash != null) prefs[Keys.PASSWORD_HASH] = newPasswordHash
        }
    }

    suspend fun setSelectedTripId(tripId: String) {
        context.dataStore.edit { it[Keys.SELECTED_TRIP_ID] = tripId }
    }

    suspend fun setSimulatedOffline(offline: Boolean) {
        context.dataStore.edit { it[Keys.SIMULATED_OFFLINE] = offline }
    }

    suspend fun updateGps(statusLabel: String, time: String? = null, lat: Double? = null, lng: Double? = null) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GPS_STATUS_LABEL] = statusLabel
            if (time != null) prefs[Keys.LAST_GPS_TIME] = time
            if (lat != null) prefs[Keys.LAST_LAT] = lat
            if (lng != null) prefs[Keys.LAST_LNG] = lng
        }
    }

    suspend fun updateSettings(
        confirmEndTrip: Boolean? = null,
        lockMarkedAttendance: Boolean? = null,
        pendingReminder: Boolean? = null,
        darkMode: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            if (confirmEndTrip != null) prefs[Keys.CONFIRM_END_TRIP] = confirmEndTrip
            if (lockMarkedAttendance != null) prefs[Keys.LOCK_MARKED_ATTENDANCE] = lockMarkedAttendance
            if (pendingReminder != null) prefs[Keys.PENDING_REMINDER] = pendingReminder
            if (darkMode != null) prefs[Keys.DARK_MODE] = darkMode
        }
    }

    suspend fun setLastAction(action: LastAttendanceAction?) {
        context.dataStore.edit { prefs ->
            if (action == null) {
                prefs.remove(Keys.LAST_ACT_TRIP_ID)
                prefs.remove(Keys.LAST_ACT_STUDENT_ID)
                prefs.remove(Keys.LAST_ACT_STUDENT_NAME)
                prefs.remove(Keys.LAST_ACT_PREV_STATUS)
                prefs.remove(Keys.LAST_ACT_PREV_TIME)
                prefs.remove(Keys.LAST_ACT_NEW_STATUS)
                prefs.remove(Keys.LAST_ACT_NEW_TIME)
            } else {
                prefs[Keys.LAST_ACT_TRIP_ID] = action.tripId
                prefs[Keys.LAST_ACT_STUDENT_ID] = action.studentId
                prefs[Keys.LAST_ACT_STUDENT_NAME] = action.studentName
                prefs[Keys.LAST_ACT_PREV_STATUS] = action.prevStatus
                if (action.prevTime != null) {
                    prefs[Keys.LAST_ACT_PREV_TIME] = action.prevTime
                } else {
                    prefs.remove(Keys.LAST_ACT_PREV_TIME)
                }
                prefs[Keys.LAST_ACT_NEW_STATUS] = action.newStatus
                prefs[Keys.LAST_ACT_NEW_TIME] = action.newTime
            }
        }
    }

    suspend fun resetSettingsAndTransient() {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_TRIP_ID] = ""
            prefs[Keys.SIMULATED_OFFLINE] = false
            prefs[Keys.GPS_STATUS_LABEL] = "Updating"
            prefs[Keys.LAST_GPS_TIME] = ""
            prefs[Keys.CONFIRM_END_TRIP] = true
            prefs[Keys.LOCK_MARKED_ATTENDANCE] = true
            prefs[Keys.PENDING_REMINDER] = true
            prefs[Keys.DARK_MODE] = false
            prefs.remove(Keys.LAST_ACT_TRIP_ID)
            prefs.remove(Keys.LAST_ACT_STUDENT_ID)
            prefs.remove(Keys.LAST_ACT_STUDENT_NAME)
            prefs.remove(Keys.LAST_ACT_PREV_STATUS)
            prefs.remove(Keys.LAST_ACT_PREV_TIME)
            prefs.remove(Keys.LAST_ACT_NEW_STATUS)
            prefs.remove(Keys.LAST_ACT_NEW_TIME)
        }
    }
}
