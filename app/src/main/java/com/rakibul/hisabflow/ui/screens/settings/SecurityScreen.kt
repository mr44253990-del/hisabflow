package com.rakibul.hisabflow.ui.screens.settings

import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.AppOutlineButton
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.ToggleRow
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.SecurityViewModel

/** True when the device has usable biometric hardware + enrolled biometrics. */
fun isBiometricAvailable(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    return try {
        val manager = context.getSystemService(
            android.hardware.biometrics.BiometricManager::class.java
        ) ?: return false
        manager.canAuthenticate(
            android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
        ) == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS
    } catch (_: Exception) {
        false
    }
}

private val AUTO_LOCK_OPTIONS = listOf(
    0 to "Never (only at app start)",
    1 to "After 1 minute",
    5 to "After 5 minutes",
    15 to "After 15 minutes",
    30 to "After 30 minutes"
)

/**
 * Security screen: PIN setup/change/remove, biometric toggle (only when the
 * device supports it), auto-lock timeout and the hide-balance toggle.
 * The PIN is stored only as a SHA-256 hash + salt — never plaintext.
 */
@Composable
fun SecurityScreen(viewModel: SecurityViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val pinEnabled by viewModel.pinEnabled.collectAsState()
    val biometricEnabled by viewModel.biometricEnabled.collectAsState()
    val autoLock by viewModel.autoLockMinutes.collectAsState()
    val hideBalance by viewModel.hideBalance.collectAsState()
    val message by viewModel.message.collectAsState()
    val biometricAvailable = remember { isBiometricAvailable(context) }

    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var newConfirmPin by remember { mutableStateOf("") }
    var showChange by remember { mutableStateOf(false) }
    var showRemove by remember { mutableStateOf(false) }

    WaveBackground {
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Security", onBack)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader("PIN lock") }
            if (!pinEnabled) {
                item {
                    Text(
                        "Set a 4–6 digit PIN. HisabFlow asks for it every time the app " +
                            "opens. Only a salted hash is stored — the PIN itself is never saved.",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
                item {
                    OutlinedTextField(
                        value = pin, onValueChange = { if (it.length <= 6) pin = it },
                        label = { Text("New PIN (4–6 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 6) confirmPin = it },
                        label = { Text("Confirm PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    AppButton(
                        text = "Set PIN",
                        onClick = {
                            viewModel.setPin(pin, confirmPin)
                            pin = ""; confirmPin = ""
                        }
                    )
                }
            } else {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("PIN lock is on.", fontSize = 15.sp)
                        Text(
                            "You will be asked for your PIN when HisabFlow opens.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                }
                item {
                    AppOutlineButton(
                        text = if (showChange) "Hide change PIN" else "Change PIN",
                        onClick = { showChange = !showChange; showRemove = false }
                    )
                }
                if (showChange) {
                    item {
                        OutlinedTextField(
                            value = oldPin,
                            onValueChange = { if (it.length <= 6) oldPin = it },
                            label = { Text("Current PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { if (it.length <= 6) newPin = it },
                            label = { Text("New PIN (4–6 digits)") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = newConfirmPin,
                            onValueChange = { if (it.length <= 6) newConfirmPin = it },
                            label = { Text("Confirm new PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        AppButton(
                            text = "Change PIN",
                            onClick = {
                                viewModel.changePin(oldPin, newPin, newConfirmPin)
                                oldPin = ""; newPin = ""; newConfirmPin = ""
                            }
                        )
                    }
                }
                item {
                    AppOutlineButton(
                        text = if (showRemove) "Hide remove PIN" else "Remove PIN",
                        onClick = { showRemove = !showRemove; showChange = false }
                    )
                }
                if (showRemove) {
                    item {
                        OutlinedTextField(
                            value = oldPin,
                            onValueChange = { if (it.length <= 6) oldPin = it },
                            label = { Text("Enter PIN to remove the lock") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        AppButton(
                            text = "Remove PIN lock",
                            onClick = { viewModel.removePin(oldPin); oldPin = "" }
                        )
                    }
                }
            }

            item { SectionHeader("Biometrics") }
            item {
                ToggleRow(
                    title = "Unlock with biometrics",
                    subtitle = if (biometricAvailable) {
                        "Use fingerprint / face unlock on the lock screen (when a PIN is set)."
                    } else {
                        "Not available on this device — no biometric hardware or " +
                            "nothing enrolled."
                    },
                    checked = biometricEnabled && biometricAvailable,
                    onCheckedChange = {
                        // The toggle does nothing on devices without biometrics.
                        if (biometricAvailable) viewModel.setBiometricEnabled(it)
                    }
                )
            }
            if (!biometricAvailable) {
                item {
                    Text(
                        "Biometric unlock is hidden because this device cannot use it. " +
                            "The toggle only works on devices with enrolled biometrics.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
            }

            item { SectionHeader("Auto-lock") }
            item {
                DropdownField(
                    label = "Lock again after",
                    options = AUTO_LOCK_OPTIONS,
                    selected = AUTO_LOCK_OPTIONS.firstOrNull { it.first == autoLock }
                        ?: AUTO_LOCK_OPTIONS.first(),
                    onSelected = { viewModel.setAutoLockMinutes(it.first) },
                    labelOf = { it.second },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "The PIN gate runs when the app opens. The timeout is stored and " +
                        "applies to background auto-lock in a later update.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }

            item { SectionHeader("Privacy") }
            item {
                ToggleRow(
                    title = "Hide balance",
                    subtitle = "Hide amounts on the Home screen until you tap to reveal.",
                    checked = hideBalance,
                    onCheckedChange = viewModel::setHideBalance
                )
            }
            item {
                Text(
                    "Private mode: HisabFlow works fully offline. No account is needed " +
                        "and no financial data ever leaves your device.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            if (message != null) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(message ?: "", fontSize = 14.sp)
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
    }
}
