package com.example.quota.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

interface UserPreferences {
    suspend fun setOnboardingCompleted(value: Boolean)
    fun getOnboardingCompleted(): Flow<Boolean>
    suspend fun setLanguage(value: String)
    fun getLanguage(): Flow<String>
    suspend fun setTheme(value: String)
    fun getTheme(): Flow<String>
    suspend fun setRolloverMode(value: String)
    fun getRolloverMode(): Flow<String>
}

class UserPreferencesDataStore(private val dataStore: DataStore<Preferences>) : UserPreferences {

    companion object {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val ROLLOVER_MODE = stringPreferencesKey("rollover_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    override suspend fun setOnboardingCompleted(value: Boolean) {
        dataStore.edit { preferences ->
            preferences[ONBOARDING_COMPLETED] = value
        }
    }

    override fun getOnboardingCompleted(): Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[ONBOARDING_COMPLETED] ?: false
    }

    override suspend fun setLanguage(value: String) {
        dataStore.edit { preferences ->
            preferences[LANGUAGE] = value
        }
    }

    override fun getLanguage(): Flow<String> = dataStore.data.map { preferences ->
        preferences[LANGUAGE] ?: "ru"
    }

    override suspend fun setTheme(value: String) {
        dataStore.edit { preferences ->
            preferences[THEME] = value
        }
    }

    override fun getTheme(): Flow<String> = dataStore.data.map { preferences ->
        preferences[THEME] ?: "system"
    }

    override suspend fun setRolloverMode(value: String) {
        dataStore.edit { preferences ->
            preferences[ROLLOVER_MODE] = value
        }
    }

    override fun getRolloverMode(): Flow<String> = dataStore.data.map { preferences ->
        preferences[ROLLOVER_MODE] ?: "none"
    }
}
