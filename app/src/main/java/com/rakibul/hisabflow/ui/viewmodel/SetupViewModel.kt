package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.UserProfile
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SetupViewModel(
    private val settingsRepository: SettingsRepository,
    private val categoryRepository: CategoryRepository,
    private val accountRepository: AccountRepository
) : ViewModel() {

    val accounts: StateFlow<List<Account>> = accountRepository.getActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // Seed default accounts/categories early so the setup screen's
        // account picker already has real accounts to choose from.
        viewModelScope.launch { categoryRepository.seedDefaults() }
    }

    /**
     * Completes first-run setup: seeds default accounts and categories
     * (first run only), applies the initial balance to the chosen default
     * account's opening balance, saves the profile, currency and theme,
     * then marks setup complete.
     */
    fun completeSetup(
        name: String,
        currencyCode: String,
        initialBalanceMinor: Long,
        startDateEpoch: Long,
        defaultAccountId: Long?,
        theme: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            categoryRepository.seedDefaults()
            if (defaultAccountId != null && initialBalanceMinor > 0) {
                val account = accountRepository.getByIdOnce(defaultAccountId)
                if (account != null) {
                    accountRepository.update(
                        account.copy(openingBalanceMinor = initialBalanceMinor)
                    )
                }
            }
            settingsRepository.saveProfile(
                UserProfile(
                    name = name.trim(),
                    currencyCode = currencyCode,
                    initialBalanceMinor = initialBalanceMinor,
                    startDateEpoch = startDateEpoch,
                    defaultAccountId = defaultAccountId,
                    theme = theme
                )
            )
            settingsRepository.setCurrency(currencyCode)
            settingsRepository.setTheme(theme)
            settingsRepository.setSetupComplete(true)
            onDone()
        }
    }
}
