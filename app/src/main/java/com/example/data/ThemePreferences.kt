package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "my_tools_pro_prefs")

class ThemePreferences(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val guestModeKey = booleanPreferencesKey("guest_mode")

    val themeMode: Flow<ThemeMode> = context.applicationContext.themeDataStore.data.map { prefs ->
        ThemeMode.fromKey(prefs[themeModeKey])
    }

    val isGuestMode: Flow<Boolean> = context.applicationContext.themeDataStore.data.map { prefs ->
        prefs[guestModeKey] ?: false
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.applicationContext.themeDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.key
        }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.applicationContext.themeDataStore.edit { prefs ->
            prefs[guestModeKey] = enabled
        }
    }
}
