package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.UserProfile
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.ui.navigation.Routes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

class MainViewModel(
    private val settingsRepository: SettingsRepository,
    accountRepository: AccountRepository
) : ViewModel() {

    val theme: StateFlow<String> = settingsRepository.theme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "Midnight Black")

    val currencyCode: StateFlow<String> = settingsRepository.currencyCode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "BDT")

    val hideBalance: StateFlow<Boolean> = settingsRepository.hideBalance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /**
     * Tri-state setup state. null = still loading: neither DataStore nor
     * Room has emitted yet, so no navigation decision may be taken.
     * true = setup is done — either the persisted setup flag is set OR a
     * UserProfile row exists (this heals v1.2 installs whose flag was never
     * written). false = genuinely fresh install.
     *
     * This used to be a StateFlow<Boolean> defaulting to false, so the
     * splash screen read a stale false while DataStore was still loading
     * and sent every launch back to Welcome.
     */
    val setupComplete: StateFlow<Boolean?> = combine(
        settingsRepository.setupComplete,
        settingsRepository.profile
    ) { flag, profile -> flag || profile != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val profile: StateFlow<UserProfile?> = settingsRepository.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Live total balance across all active accounts (opening + income - expense). */
    val totalBalance: StateFlow<Long> = accountRepository.getActive()
        .flatMapLatest { accounts ->
            if (accounts.isEmpty()) flowOf(0L)
            else combine(accounts.map { accountRepository.balanceOf(it) }) { balances ->
                balances.sum()
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    /** True when a PIN lock is configured (hook for the lock screen). */
    suspend fun isPinLockEnabled(): Boolean {
        val settings = settingsRepository.getSettingsOnce()
        return settings?.pinHash != null && settings.pinSalt != null
    }
}

/**
 * Pure setup decision: setup counts as done when the persisted flag is set
 * OR a user profile row already exists. Kept outside the ViewModel so the
 * start-destination logic is unit-testable without Compose or Android.
 */
fun isSetupDone(setupFlag: Boolean, hasProfile: Boolean): Boolean = setupFlag || hasProfile

/**
 * Pure start-destination decision after the splash screen:
 * (a) setup done -> Home, (b) fresh install -> Welcome,
 * (c) profile exists but the flag was never written -> Home (v1.2 heal),
 * (d) PIN lock set -> Lock instead of Home.
 */
fun resolveStartDestination(setupComplete: Boolean, pinLocked: Boolean = false): String =
    when {
        !setupComplete -> Routes.WELCOME
        pinLocked -> Routes.LOCK
        else -> Routes.HOME
    }
