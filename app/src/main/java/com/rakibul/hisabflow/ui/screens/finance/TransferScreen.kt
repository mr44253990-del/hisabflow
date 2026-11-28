package com.rakibul.hisabflow.ui.screens.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.TransferViewModel
import com.rakibul.hisabflow.util.parseAmountToMinorUnits
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Transfer money between two accounts (atomic two-leg transfer). */
@Composable
fun TransferScreen(
    viewModel: TransferViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val accounts by viewModel.accounts.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    var amountText by remember { mutableStateOf("") }
    var fromAccountId by remember { mutableStateOf<Long?>(null) }
    var toAccountId by remember { mutableStateOf<Long?>(null) }
    var dateEpochMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var description by remember { mutableStateOf("") }
    var amountError by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    WaveBackground {
    Scaffold(containerColor = Color.Transparent, snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Transfer Money", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Moves money between your accounts. Transfers are not income or expense, so they never change your totals.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )

            SectionHeader("Amount ($currencySymbol)")
            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    amountError = if (it.isBlank()) null
                    else if (parseAmountToMinorUnits(it) == null)
                        "Enter a valid amount greater than 0 (max 2 decimal places)."
                    else null
                },
                label = { Text("Amount, e.g. 1000") },
                singleLine = true,
                isError = amountError != null,
                supportingText = amountError?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            SectionHeader("From account")
            AccountDropdown(
                accounts = accounts,
                selectedId = fromAccountId,
                onSelect = { fromAccountId = it },
                label = "From account"
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                IconButton(onClick = {
                    val tmp = fromAccountId
                    fromAccountId = toAccountId
                    toAccountId = tmp
                }) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap accounts")
                }
            }
            SectionHeader("To account")
            AccountDropdown(
                accounts = accounts,
                selectedId = toAccountId,
                onSelect = { toAccountId = it },
                label = "To account"
            )

            SectionHeader("Date & time")
            DateTimeField(dateEpochMillis = dateEpochMillis, onChange = { dateEpochMillis = it })

            SectionHeader("Description (optional)")
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("e.g. Monthly savings") },
                modifier = Modifier.fillMaxWidth()
            )

            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
            }
            Spacer(Modifier.height(20.dp))
            AppButton(
                text = "Transfer",
                onClick = {
                    if (saving) return@AppButton
                    saving = true
                    viewModel.transfer(
                        amountText = amountText,
                        fromAccountId = fromAccountId,
                        toAccountId = toAccountId,
                        dateEpochMillis = dateEpochMillis,
                        description = description
                    ) { resultError ->
                        saving = false
                        if (resultError == null) {
                            error = null
                            scope.launch {
                                snackbarHostState.showSnackbar("Transfer completed")
                                delay(400)
                                onSaved()
                            }
                        } else {
                            error = resultError
                        }
                    }
                }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
    }
}
