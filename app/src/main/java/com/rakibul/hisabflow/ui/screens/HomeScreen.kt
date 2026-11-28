package com.rakibul.hisabflow.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AmountText
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.viewmodel.HomeViewModel
import com.rakibul.hisabflow.util.DateUtils
import com.rakibul.hisabflow.util.formatMoney
import java.util.Calendar

/** Real home screen: balances and totals come only from Room via HomeViewModel. */
@Composable
fun HomeScreen(viewModel: HomeViewModel, userName: String, hideBalance: Boolean = false) {
    val state by viewModel.uiState.collectAsState()
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Text(
                "${DateUtils.greeting(hour)}, $userName",
                fontSize = 20.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Total Balance", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                if (hideBalance) {
                    Text(
                        "••••••", fontSize = 32.sp, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    AmountText(state.totalBalance, state.currencySymbol, fontSize = 32)
                }
                if ("monthSummary" in state.visibleSections) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Income (this month)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                            Text(formatMoney(state.monthIncome, state.currencySymbol), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        }
                        Column {
                            Text("Expense (this month)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                            Text(formatMoney(state.monthExpense, state.currencySymbol), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        if ("accounts" in state.visibleSections) {
            item {
                SectionHeader("Accounts")
                if (state.accounts.isEmpty()) {
                    EmptyState("No accounts yet", "Default accounts are added during setup.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.accounts.forEach { account ->
                            GlassCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(account.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (hideBalance) "••••••"
                                        else formatMoney(account.openingBalanceMinor, state.currencySymbol)
                                    )
                                }
                                Text(account.type, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }
        }
        if ("recent" in state.visibleSections) {
            item { SectionHeader("Recent transactions") }
            if (state.recentTransactions.isEmpty()) {
                item {
                    EmptyState(
                        "No transactions yet",
                        "Add your first income or expense with the + button below."
                    )
                }
            } else {
                items(state.recentTransactions) { tx ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tx.title, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (hideBalance) "••••••"
                                else formatMoney(tx.amountMinor, state.currencySymbol),
                                color = if (tx.type == "EXPENSE") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(tx.type, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}
