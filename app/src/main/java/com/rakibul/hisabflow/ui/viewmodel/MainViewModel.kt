package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.UserProfile
import com.rakibul.hisabflow.data.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class MainViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val theme: StateFlow<String> = settingsRepository.theme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "Midnight Black")

    val currencyCode: StateFlow<String> = settingsRepository.currencyCode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "BDT")

    val hideBalance: StateFlow<Boolean> = settingsRepository.hideBalance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val setupComplete: StateFlow<Boolean> = settingsRepository.setupComplete
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val profile: StateFlow<UserProfile?> = settingsRepository.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** True when a PIN lock is configured (hook for the lock screen). */
    suspend fun isPinLockEnabled(): Boolean {
        val settings = settingsRepository.getSettingsOnce()
        return settings?.pinHash != null && settings.pinSalt != null
    }
}
