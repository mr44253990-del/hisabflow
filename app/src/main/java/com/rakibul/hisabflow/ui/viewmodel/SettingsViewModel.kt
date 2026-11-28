package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.HisabFlowDatabase
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.AppSettings
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings? = null,
    val theme: String = "Midnight Black",
    val currencyCode: String = "BDT",
    val language: String = "en",
    val hideBalance: Boolean = false,
    val dailySummary: Boolean = true,
    val budgetAlerts: Boolean = true,
    val paymentReminders: Boolean = true,
    val monthStartDay: Int = 1,
    val accounts: List<Account> = emptyList(),
    val categories: List<com.rakibul.hisabflow.data.database.entity.Category> = emptyList(),
    val defaultIncomeCategoryId: Long? = null,
    val defaultExpenseCategoryId: Long? = null,
    val defaultIncomeCategories: Int = 0,
    val defaultExpenseCategories: Int = 0,
    val storageCounts: Map<String, Int> = emptyMap()
)

/**
 * Settings screen: every preference writes through SettingsRepository
 * (DataStore) or the AppSettings Room row — nothing is kept only in memory.
 */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val database: HisabFlowDatabase
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.appSettings,
        settingsRepository.theme,
        settingsRepository.currencyCode,
        settingsRepository.language,
        settingsRepository.hideBalance,
        settingsRepository.dailySummaryEnabled,
        settingsRepository.budgetAlertsEnabled,
        settingsRepository.paymentRemindersEnabled,
        settingsRepository.monthStartDay,
        accountRepository.getActive(),
        categoryRepository.getAll(),
        settingsRepository.defaultIncomeCategoryId,
        settingsRepository.defaultExpenseCategoryId
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val settings = values[0] as AppSettings?
        val accounts = values[9] as List<Account>
        val categories =
            values[10] as List<com.rakibul.hisabflow.data.database.entity.Category>
        SettingsUiState(
            settings = settings,
            theme = values[1] as String,
            currencyCode = values[2] as String,
            language = values[3] as String,
            hideBalance = values[4] as Boolean,
            dailySummary = values[5] as Boolean,
            budgetAlerts = values[6] as Boolean,
            paymentReminders = values[7] as Boolean,
            monthStartDay = values[8] as Int,
            accounts = accounts,
            categories = categories,
            defaultIncomeCategoryId = values[11] as Long?,
            defaultExpenseCategoryId = values[12] as Long?,
            defaultIncomeCategories = categories.count { it.isDefault && it.type == "INCOME" },
            defaultExpenseCategories = categories.count { it.isDefault && it.type == "EXPENSE" }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private val _storageCounts =
        kotlinx.coroutines.flow.MutableStateFlow<Map<String, Int>>(emptyMap())
    val storageCounts: StateFlow<Map<String, Int>> = _storageCounts

    private val _message = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun clearMessage() {
        _message.value = null
    }

    private suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = settingsRepository.getSettingsOnce() ?: AppSettings()
        settingsRepository.saveSettings(transform(current))
    }

    fun setLanguage(code: String) {
        viewModelScope.launch { settingsRepository.setLanguage(code) }
    }

    fun setCurrency(code: String) {
        viewModelScope.launch { settingsRepository.setCurrency(code) }
    }

    fun setTheme(name: String) {
        viewModelScope.launch { settingsRepository.setTheme(name) }
    }

    fun setDateFormat(format: String) {
        viewModelScope.launch { updateSettings { it.copy(dateFormat = format) } }
    }

    fun setTimeFormat(format: String) {
        viewModelScope.launch { updateSettings { it.copy(timeFormat = format) } }
    }

    fun setFirstDayOfWeek(day: Int) {
        viewModelScope.launch { updateSettings { it.copy(firstDayOfWeek = day) } }
    }

    fun setAccentArgb(argb: Int) {
        viewModelScope.launch { updateSettings { it.copy(accentArgb = argb) } }
    }

    fun setGlassStrength(strength: Float) {
        viewModelScope.launch { updateSettings { it.copy(glassStrength = strength) } }
    }

    fun setAnimationLevel(level: String) {
        viewModelScope.launch { updateSettings { it.copy(animationLevel = level) } }
    }

    fun setDefaultAccount(id: Long?) {
        viewModelScope.launch { updateSettings { it.copy(defaultAccountId = id) } }
    }

    /** App-lock timeout (AppSettings.autoLockMinutes) — also on Security screen. */
    fun setAutoLockMinutes(minutes: Int) {
        viewModelScope.launch { updateSettings { it.copy(autoLockMinutes = minutes) } }
    }

    /** Default category pre-filled on the Add Income form (v1.3). */
    fun setDefaultIncomeCategory(id: Long?) {
        viewModelScope.launch { settingsRepository.setDefaultIncomeCategory(id) }
    }

    /** Default category pre-filled on the Add Expense form (v1.3). */
    fun setDefaultExpenseCategory(id: Long?) {
        viewModelScope.launch { settingsRepository.setDefaultExpenseCategory(id) }
    }

    fun setMonthStartDay(day: Int) {
        viewModelScope.launch { settingsRepository.setMonthStartDay(day) }
    }

    fun setHideBalance(hide: Boolean) {
        viewModelScope.launch { settingsRepository.setHideBalance(hide) }
    }

    fun setDailySummary(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDailySummary(enabled) }
    }

    fun setBudgetAlerts(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBudgetAlerts(enabled) }
    }

    fun setPaymentReminders(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPaymentReminders(enabled) }
    }

    /** Dashboard section toggles; HomeScreen reads this CSV. */
    fun setDashboardSection(section: String, visible: Boolean) {
        viewModelScope.launch {
            val current = settingsRepository.getSettingsOnce() ?: AppSettings()
            val sections = current.dashboardSectionsCsv
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
            // Empty CSV means "all sections visible" (the HomeScreen default).
            val all = setOf("monthSummary", "accounts", "recent")
            val effective = if (sections.isEmpty()) all.toMutableSet() else sections
            if (visible) effective.add(section) else effective.remove(section)
            val csv = if (effective == all) "" else effective.joinToString(",")
            settingsRepository.saveSettings(current.copy(dashboardSectionsCsv = csv))
        }
    }

    fun isDashboardSectionVisible(section: String): Boolean {
        val csv = uiState.value.settings?.dashboardSectionsCsv ?: ""
        if (csv.isBlank()) return true
        return csv.split(",").map { it.trim() }.contains(section)
    }

    /** Loads real row counts for the Data > Storage info section. */
    fun loadStorageCounts() {
        viewModelScope.launch {
            _storageCounts.value = mapOf(
                "Transactions" to database.transactionDao().getAll().first().size,
                "Accounts" to database.accountDao().getAll().first().size,
                "Categories" to database.categoryDao().getAll().first().size,
                "Notes" to database.noteDao().getAll().first().size,
                "Budgets" to database.budgetDao().getAll().first().size,
                "Goals" to database.goalDao().getAllGoals().first().size,
                "Loans" to database.loanDao().getAll().first().size,
                "Reminders" to database.reminderDao().getAll().first().size
            )
        }
    }

    /**
     * Clears ALL data: every Room table plus all DataStore preferences.
     * Called only after the double-confirm dialog in the Settings screen.
     */
    fun clearAllData(onDone: () -> Unit) {
        viewModelScope.launch {
            runCatching {
                // clearAllTables() must not run on the main thread.
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    database.clearAllTables()
                }
                settingsRepository.clearAllPreferences()
            }.onSuccess { onDone() }
                .onFailure { _message.value = "Could not clear data: ${it.message}" }
        }
    }
}

/** Dashboard sections the Home screen can show or hide. */
fun dashboardSectionsFromCsv(csv: String): Set<String> {
    if (csv.isBlank()) return setOf("monthSummary", "accounts", "recent")
    return csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}
