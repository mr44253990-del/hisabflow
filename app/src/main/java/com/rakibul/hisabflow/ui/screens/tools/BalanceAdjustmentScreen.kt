package com.rakibul.hisabflow.ui.screens.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AmountField
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.ResultRow
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.ToolsViewModel
import com.rakibul.hisabflow.util.formatMoney
import com.rakibul.hisabflow.util.parseAmountToMinorUnits

/**
 * Balance Adjustment. The account's opening balance is never rewritten:
 * the difference is saved as a correcting "Balance adjustment" transaction
 * (INCOME when the new balance is higher, EXPENSE when lower), so the full
 * history stays auditable.
 */
@Composable
fun BalanceAdjustmentScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    val accounts by viewModel.accounts.collectAsState()
    val message by viewModel.adjustMessage.collectAsState()
    var selected by remember { mutableStateOf<com.rakibul.hisabflow.data.database.entity.Account?>(null) }
    var newBalance by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var currentBalance by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(selected) {
        val account = selected
        if (account == null) {
            currentBalance = null
        } else {
            viewModel.balanceOf(account).collect { currentBalance = it }
        }
    }

    WaveBackground {
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Balance Adjustment", onBack)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    "Correct an account's balance without editing history. The difference " +
                        "is recorded as a \"Balance adjustment\" transaction with your reason.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            if (accounts.isEmpty()) {
                item {
                    EmptyState(
                        "No accounts yet",
                        "Add an account first — accounts are created during setup."
                    )
                }
            } else {
                item {
                    DropdownField(
                        label = "Account",
                        options = accounts,
                        selected = selected,
                        onSelected = { selected = it },
                        labelOf = { it.name },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    AmountField(
                        value = newBalance, onValueChange = { newBalance = it },
                        label = "New correct balance",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason (e.g. counted cash)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    val account = selected
                    val newMinor = parseAmountToMinorUnits(newBalance)
                    val current = currentBalance
                    if (account != null && newMinor != null && current != null) {
                        val diff = newMinor - current
                        GlassCard(Modifier.fillMaxWidth()) {
                            ResultRow("Current balance", formatMoney(current, symbol))
                            ResultRow("New balance", formatMoney(newMinor, symbol))
                            ResultRow(
                                "Adjustment",
                                (if (diff >= 0) "+" else "") + formatMoney(diff, symbol),
                                highlight = true
                            )
                            Text(
                                if (diff > 0) "Will be saved as an INCOME correction."
                                else if (diff < 0) "Will be saved as an EXPENSE correction."
                                else "Balances match — nothing to adjust.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        AppButton(
                            text = "Save adjustment",
                            enabled = diff != 0L,
                            onClick = {
                                viewModel.adjustBalance(account, current, newMinor, reason)
                            }
                        )
                    }
                }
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
