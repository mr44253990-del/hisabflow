package com.rakibul.hisabflow.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rakibul.hisabflow.data.database.dao.AppSettingsDao
import com.rakibul.hisabflow.data.database.dao.UserProfileDao
import com.rakibul.hisabflow.data.database.entity.AppSettings
import com.rakibul.hisabflow.data.database.entity.UserProfile
import com.rakibul.hisabflow.util.ReportTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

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
        val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches_json")
        val KEY_DAILY_SUMMARY = booleanPreferencesKey("notify_daily_summary")
        val KEY_BUDGET_ALERTS = booleanPreferencesKey("notify_budget_alerts")
        val KEY_PAYMENT_REMINDERS = booleanPreferencesKey("notify_payment_reminders")
        val KEY_MONTH_START_DAY = intPreferencesKey("financial_month_start_day")
        val KEY_REPORT_TEMPLATE = stringPreferencesKey("report_template")
        // v1.3 additions (appended — existing keys above are untouched).
        val KEY_DEFAULT_INCOME_CATEGORY = stringPreferencesKey("default_income_category_id")
        val KEY_DEFAULT_EXPENSE_CATEGORY = stringPreferencesKey("default_expense_category_id")
    }

    val theme: Flow<String> = context.dataStore.data.map { it[KEY_THEME] ?: "Midnight Black" }
    val currencyCode: Flow<String> = context.dataStore.data.map { it[KEY_CURRENCY] ?: "BDT" }
    val language: Flow<String> = context.dataStore.data.map { it[KEY_LANGUAGE] ?: "en" }
    val setupComplete: Flow<Boolean> = context.dataStore.data.map { it[KEY_SETUP_COMPLETE] ?: false }
    val hideBalance: Flow<Boolean> = context.dataStore.data.map { it[KEY_HIDE_BALANCE] ?: false }

    /** Last 10 search queries, most recent first. */
    val recentSearches: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val json = prefs[KEY_RECENT_SEARCHES] ?: return@map emptyList<String>()
        try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    val dailySummaryEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_DAILY_SUMMARY] ?: true }
    val budgetAlertsEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_BUDGET_ALERTS] ?: true }
    val paymentRemindersEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_PAYMENT_REMINDERS] ?: true }
    val monthStartDay: Flow<Int> =
        context.dataStore.data.map { (it[KEY_MONTH_START_DAY] ?: 1).coerceIn(1, 28) }

    /** Default share/export template (sections, order, filters). */
    val reportTemplate: Flow<ReportTemplate> =
        context.dataStore.data.map { ReportTemplate.decode(it[KEY_REPORT_TEMPLATE]) }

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

    suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val current = recentSearches.first().toMutableList()
        current.remove(trimmed)
        current.add(0, trimmed)
        val json = JSONArray(current.take(10)).toString()
        context.dataStore.edit { it[KEY_RECENT_SEARCHES] = json }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { it.remove(KEY_RECENT_SEARCHES) }
    }

    suspend fun setDailySummary(enabled: Boolean) {
        context.dataStore.edit { it[KEY_DAILY_SUMMARY] = enabled }
    }

    suspend fun setBudgetAlerts(enabled: Boolean) {
        context.dataStore.edit { it[KEY_BUDGET_ALERTS] = enabled }
    }

    suspend fun setPaymentReminders(enabled: Boolean) {
        context.dataStore.edit { it[KEY_PAYMENT_REMINDERS] = enabled }
    }

    suspend fun setMonthStartDay(day: Int) {
        context.dataStore.edit { it[KEY_MONTH_START_DAY] = day.coerceIn(1, 28) }
    }

    suspend fun saveReportTemplate(template: ReportTemplate) {
        context.dataStore.edit { it[KEY_REPORT_TEMPLATE] = template.encode() }
    }

    /** Wipes all DataStore preferences (used by Settings "Clear all data"). */
    suspend fun clearAllPreferences() {
        context.dataStore.edit { it.clear() }
    }

    suspend fun saveProfile(profile: UserProfile) = profileDao.insert(profile)
    suspend fun saveSettings(settings: AppSettings) = settingsDao.insert(settings)
    suspend fun getProfileOnce(): UserProfile? = profileDao.getProfileOnce()
    suspend fun getSettingsOnce(): AppSettings? = settingsDao.getSettingsOnce()

    // v1.3 additions (appended — existing logic above is untouched).

    /** Default category pre-filled on the Add Income form (null = none). */
    val defaultIncomeCategoryId: Flow<Long?> =
        context.dataStore.data.map { it[KEY_DEFAULT_INCOME_CATEGORY]?.toLongOrNull() }

    /** Default category pre-filled on the Add Expense form (null = none). */
    val defaultExpenseCategoryId: Flow<Long?> =
        context.dataStore.data.map { it[KEY_DEFAULT_EXPENSE_CATEGORY]?.toLongOrNull() }

    suspend fun setDefaultIncomeCategory(id: Long?) {
        context.dataStore.edit {
            if (id == null) it.remove(KEY_DEFAULT_INCOME_CATEGORY)
            else it[KEY_DEFAULT_INCOME_CATEGORY] = id.toString()
        }
    }

    suspend fun setDefaultExpenseCategory(id: Long?) {
        context.dataStore.edit {
            if (id == null) it.remove(KEY_DEFAULT_EXPENSE_CATEGORY)
            else it[KEY_DEFAULT_EXPENSE_CATEGORY] = id.toString()
        }
    }
}
