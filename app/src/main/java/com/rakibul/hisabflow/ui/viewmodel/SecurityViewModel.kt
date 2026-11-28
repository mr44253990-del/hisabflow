package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.AppSettings
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.util.SecurityUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * PIN / biometric / auto-lock settings.
 *
 * The PIN itself is never stored: only a SHA-256 hash + salt (see
 * [SecurityUtils]). Biometric availability is checked in the screen with the
 * framework BiometricManager (no extra dependency); this ViewModel only
 * stores the toggle.
 */
class SecurityViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val pinEnabled: StateFlow<Boolean> = settingsRepository.appSettings
        .map { it?.pinHash != null && it?.pinSalt != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val biometricEnabled: StateFlow<Boolean> = settingsRepository.appSettings
        .map { it?.biometricEnabled ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val autoLockMinutes: StateFlow<Int> = settingsRepository.appSettings
        .map { it?.autoLockMinutes ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val hideBalance: StateFlow<Boolean> = settingsRepository.hideBalance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun clearMessage() {
        _message.value = null
    }

    private suspend fun currentSettings(): AppSettings =
        settingsRepository.getSettingsOnce() ?: AppSettings()

    private fun isValidPin(pin: String): Boolean =
        pin.length in 4..6 && pin.all { it.isDigit() }

    /** Sets a new PIN (first time). Returns false with a message if invalid. */
    fun setPin(pin: String, confirmPin: String) {
        viewModelScope.launch {
            when {
                !isValidPin(pin) -> _message.value = "PIN must be 4–6 digits."
                pin != confirmPin -> _message.value = "PINs do not match."
                else -> {
                    val salt = SecurityUtils.generateSalt()
                    settingsRepository.saveSettings(
                        currentSettings().copy(
                            pinHash = SecurityUtils.hashPin(pin, salt),
                            pinSalt = salt
                        )
                    )
                    _message.value = "PIN lock enabled."
                }
            }
        }
    }

    /** Changes the PIN after verifying the old one. */
    fun changePin(oldPin: String, newPin: String, confirmPin: String) {
        viewModelScope.launch {
            val settings = currentSettings()
            val hash = settings.pinHash
            val salt = settings.pinSalt
            when {
                hash == null || salt == null -> _message.value = "No PIN is set yet."
                !SecurityUtils.verifyPin(oldPin, salt, hash) ->
                    _message.value = "Current PIN is incorrect."
                !isValidPin(newPin) -> _message.value = "New PIN must be 4–6 digits."
                newPin != confirmPin -> _message.value = "New PINs do not match."
                else -> {
                    val newSalt = SecurityUtils.generateSalt()
                    settingsRepository.saveSettings(
                        settings.copy(
                            pinHash = SecurityUtils.hashPin(newPin, newSalt),
                            pinSalt = newSalt
                        )
                    )
                    _message.value = "PIN changed."
                }
            }
        }
    }

    /** Removes the PIN after verifying it. */
    fun removePin(pin: String) {
        viewModelScope.launch {
            val settings = currentSettings()
            val hash = settings.pinHash
            val salt = settings.pinSalt
            if (hash == null || salt == null) {
                _message.value = "No PIN is set."
            } else if (!SecurityUtils.verifyPin(pin, salt, hash)) {
                _message.value = "PIN is incorrect."
            } else {
                settingsRepository.saveSettings(settings.copy(pinHash = null, pinSalt = null))
                _message.value = "PIN lock removed."
            }
        }
    }

    /** Verifies a PIN for the lock screen. */
    suspend fun verifyPin(pin: String): Boolean {
        val settings = settingsRepository.getSettingsOnce() ?: return false
        val hash = settings.pinHash ?: return false
        val salt = settings.pinSalt ?: return false
        return SecurityUtils.verifyPin(pin, salt, hash)
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.saveSettings(currentSettings().copy(biometricEnabled = enabled))
        }
    }

    fun setAutoLockMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepository.saveSettings(currentSettings().copy(autoLockMinutes = minutes))
        }
    }

    fun setHideBalance(hide: Boolean) {
        viewModelScope.launch { settingsRepository.setHideBalance(hide) }
    }
}
