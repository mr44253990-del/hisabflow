package com.rakibul.hisabflow.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rakibul.hisabflow.data.database.dao.AppSettingsDao
import com.rakibul.hisabflow.data.database.dao.UserProfileDao
import com.rakibul.hisabflow.data.database.entity.AppSettings
import com.rakibul.hisabflow.data.database.entity.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hisabflow_prefs")

/**
 * Settings live in two places by design: fast UI prefs (theme, currency,
 * language, setup-complete flag) in DataStore Preferences, and the full
 * settings row (PIN, lock, dashboard layout, ...) in Room AppSettings.
 */
class SettingsRepository(
    private val context: Context,
    private val settingsDao: AppSettingsDao,
    private val profileDao: UserProfileDao
) {
    companion object {
        val KEY_THEME = stringPreferencesKey("theme")
        val KEY_CURRENCY = stringPreferencesKey("currency_code")
        val KEY_LANGUAGE = stringPreferencesKey("language")
        val KEY_SETUP_COMPLETE = booleanPreferencesKey("setup_complete")
        val KEY_HIDE_BALANCE = booleanPreferencesKey("hide_balance")
    }

    val theme: Flow<String> = context.dataStore.data.map { it[KEY_THEME] ?: "Midnight Black" }
    val currencyCode: Flow<String> = context.dataStore.data.map { it[KEY_CURRENCY] ?: "BDT" }
    val language: Flow<String> = context.dataStore.data.map { it[KEY_LANGUAGE] ?: "en" }
    val setupComplete: Flow<Boolean> = context.dataStore.data.map { it[KEY_SETUP_COMPLETE] ?: false }
    val hideBalance: Flow<Boolean> = context.dataStore.data.map { it[KEY_HIDE_BALANCE] ?: false }

    val appSettings: Flow<AppSettings?> = settingsDao.getSettings()
    val profile: Flow<UserProfile?> = profileDao.getProfile()

    suspend fun setTheme(theme: String) {
        context.dataStore.edit { it[KEY_THEME] = theme }
    }

    suspend fun setCurrency(code: String) {
        context.dataStore.edit { it[KEY_CURRENCY] = code }
    }

    suspend fun setLanguage(language: String) {
        context.dataStore.edit { it[KEY_LANGUAGE] = language }
    }

    suspend fun setSetupComplete(done: Boolean) {
        context.dataStore.edit { it[KEY_SETUP_COMPLETE] = done }
    }

    suspend fun setHideBalance(hide: Boolean) {
        context.dataStore.edit { it[KEY_HIDE_BALANCE] = hide }
    }

    suspend fun saveProfile(profile: UserProfile) = profileDao.insert(profile)
    suspend fun saveSettings(settings: AppSettings) = settingsDao.insert(settings)
    suspend fun getProfileOnce(): UserProfile? = profileDao.getProfileOnce()
    suspend fun getSettingsOnce(): AppSettings? = settingsDao.getSettingsOnce()
}
