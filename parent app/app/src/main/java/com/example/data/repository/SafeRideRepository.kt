package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.map

// Preserve existing keys. Local demonstration records never feed the operational UI.
private val Context.safeRideDataStore by preferencesDataStore(name = "saferide_prefs")
class SafeRideRepository(private val context:Context){
    private val theme=stringPreferencesKey("theme_mode")
    val themeMode=context.safeRideDataStore.data.map { ThemeMode.fromKey(it[theme]) }
    suspend fun setThemeMode(mode:ThemeMode){ context.safeRideDataStore.edit { it[theme]=mode.key } }
}
