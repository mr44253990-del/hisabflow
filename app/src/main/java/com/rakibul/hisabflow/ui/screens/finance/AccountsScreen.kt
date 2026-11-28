package com.rakibul.hisabflow.ui.screens.finance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import com.rakibul.hisabflow.ui.components.AmountText
import com.rakibul.hisabflow.ui.components.ConfirmDialog
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.components.NeonGlassCard
import com.rakibul.hisabflow.ui.viewmodel.AccountsViewModel
import com.rakibul.hisabflow.util.formatMoney

/** All accounts with their live balance each. Tap for detail. */
@Composable
fun AccountsScreen(
    viewModel: AccountsViewModel,
    onAccountClick: (Long) -> Unit,
    onAddAccount: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var showArchived by remember { mutableStateOf(false) }

    WaveBackground {
    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(onClick = onAddAccount) {
                Icon(Icons.Filled.Add, contentDescription = "Add account")
            }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                Text("Accounts", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                NeonGlassCard(Modifier.fillMaxWidth()) {
                    Text(
                        "Total Balance",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    AmountText(state.totalBalance, state.currencySymbol, fontSize = 30)
                }
                SectionHeader("Your accounts")
            }
            if (state.accounts.isEmpty()) {
                item {
                    EmptyState(
                        "No accounts yet",
                        "Add your first account with the + button below."
                    )
                }
            } else {
                items(state.accounts, key = { it.account.id }) { item ->
                    val account = item.account
                    GlassCard(Modifier.fillMaxWidth().clickable { onAccountClick(account.id) }) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = iconForKey(account.iconKey),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(account.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        account.type,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                }
                            }
                            Text(
                                formatMoney(item.balanceMinor, state.currencySymbol),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            if (state.archived.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { showArchived = !showArchived }) {
                        Text(
                            if (showArchived) "Hide archived (${state.archived.size})"
                            else "Archived accounts (${state.archived.size})"
                        )
                    }
                }
                if (showArchived) {
                    items(state.archived, key = { it.account.id }) { item ->
                        val account = item.account
                        GlassCard(Modifier.fillMaxWidth().clickable { onAccountClick(account.id) }) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${account.name} (archived)", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        account.type,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                }
                                Text(
                                    formatMoney(item.balanceMinor, state.currencySymbol),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
    }
}

/** One account: live balance, totals, transaction history, archive/delete. */
@Composable
fun AccountDetailScreen(
    viewModel: AccountsViewModel,
    accountId: Long,
    onBack: () -> Unit,
    onTransactionClick: (Long) -> Unit,
    onDeleted: () -> Unit
) {
    LaunchedEffect(accountId) { viewModel.loadDetail(accountId) }
    val state by viewModel.detailState.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    val account = state.account
    WaveBackground {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Accounts") }
            }
            if (!state.loaded) {
                Text("Loading…", modifier = Modifier.padding(16.dp))
            } else if (account == null) {
                EmptyState("Account not found", "It may have been deleted.")
            } else {
                Text(account.name, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${account.type}${if (account.archived) " · Archived" else ""}",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
                Spacer(Modifier.height(8.dp))
                NeonGlassCard(Modifier.fillMaxWidth()) {
                    Text(
                        "Current Balance",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    AmountText(state.balanceMinor, state.currencySymbol, fontSize = 30)
                    Spacer(Modifier.height(8.dp))
                    LabeledRow("Opening balance", formatMoney(account.openingBalanceMinor, state.currencySymbol))
                    LabeledRow("Total income", formatMoney(state.totalIncome, state.currencySymbol))
                    LabeledRow("Total expense", formatMoney(state.totalExpense, state.currencySymbol))
                    LabeledRow("Transfers in", formatMoney(state.transfersIn, state.currencySymbol))
                    LabeledRow("Transfers out", formatMoney(state.transfersOut, state.currencySymbol))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        viewModel.setArchived(account, !account.archived)
                    }) {
                        Icon(
                            imageVector = if (account.archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(if (account.archived) " Unarchive" else " Archive")
                    }
                    TextButton(
                        onClick = { confirmDelete = true },
                        enabled = !state.hasTransactions
                    ) {
                        Text(
                            "Delete",
                            color = if (state.hasTransactions) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.error
                        )
                    }
                }
                if (state.hasTransactions) {
                    Text(
                        "Accounts with transactions cannot be deleted — archive it instead. Its history is kept and it stays out of the pickers.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
                deleteError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                }
                SectionHeader("Transaction history")
            }
        }
        if (account != null) {
            if (state.transactions.isEmpty()) {
                item {
                    EmptyState("No transactions yet", "Transactions on this account will appear here.")
                }
            } else {
                items(state.transactions, key = { it.id }) { tx ->
                    TransactionRow(
                        transaction = tx,
                        categoryName = null,
                        categoryColor = null,
                        categoryIconKey = "tag",
                        accountName = null,
                        toAccountName = null,
                        currencySymbol = state.currencySymbol,
                        onClick = { onTransactionClick(tx.id) }
                    )
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
    }

    if (confirmDelete && account != null) {
        ConfirmDialog(
            title = "Delete account?",
            message = "“${account.name}” has no transactions and will be permanently deleted.",
            confirmText = "Delete",
            onConfirm = {
                confirmDelete = false
                viewModel.deleteIfEmpty(account) { ok, err ->
                    if (ok) onDeleted() else deleteError = err
                }
            },
            onDismiss = { confirmDelete = false }
        )
    }
}
