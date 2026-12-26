package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kinetiqDataStore by preferencesDataStore(name = "kinetiq_preferences")

class PreferencesManager(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val autoplayKey = booleanPreferencesKey("autoplay_next")
    private val qualityKey = stringPreferencesKey("default_quality")

    val themeMode: Flow<String> = context.kinetiqDataStore.data.map { prefs ->
        prefs[themeKey] ?: "DARK"
    }

    val autoplayNext: Flow<Boolean> = context.kinetiqDataStore.data.map { prefs ->
        prefs[autoplayKey] ?: true
    }

    val defaultQuality: Flow<String> = context.kinetiqDataStore.data.map { prefs ->
        prefs[qualityKey] ?: "AUTO"
    }

    suspend fun setThemeMode(mode: String) {
        context.kinetiqDataStore.edit { prefs -> prefs[themeKey] = mode }
    }

    suspend fun setAutoplayNext(enabled: Boolean) {
        context.kinetiqDataStore.edit { prefs -> prefs[autoplayKey] = enabled }
    }

    suspend fun setDefaultQuality(quality: String) {
        context.kinetiqDataStore.edit { prefs -> prefs[qualityKey] = quality }
    }
}
