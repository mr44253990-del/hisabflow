package com.rakibul.hisabflow.ui.screens.planning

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AmountField
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.ConfirmDialog
import com.rakibul.hisabflow.ui.components.DateField
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.formatDate
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.LoanRow
import com.rakibul.hisabflow.ui.viewmodel.LoansViewModel
import com.rakibul.hisabflow.util.formatMoney
import com.rakibul.hisabflow.util.parseAmountToMinorUnits

/**
 * Loans are kept separate from Transactions: lending or borrowing money is
 * NEVER recorded as income or expense, so loans never affect totals.
 */
@Composable
fun LoansScreen(
    viewModel: LoansViewModel,
    onAddLoan: () -> Unit,
    onEditLoan: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var tab by remember { mutableStateOf(0) } // 0 = Lent, 1 = Borrowed
    var toDelete by remember { mutableStateOf<LoanRow?>(null) }
    var paying by remember { mutableStateOf<LoanRow?>(null) }

    if (toDelete != null) {
        ConfirmDialog(
            title = "Delete loan?",
            message = "The loan with ${toDelete!!.loan.personName} and its payment history will be removed.",
            confirmText = "Delete",
            onConfirm = { viewModel.deleteLoan(toDelete!!.loan); toDelete = null },
            onDismiss = { toDelete = null }
        )
    }
    if (paying != null) {
        PaymentDialog(
            row = paying!!,
            currencySymbol = state.currencySymbol,
            error = state.paymentError,
            onDismiss = { paying = null; viewModel.clearPaymentError() },
            onConfirm = { amount, date, note ->
                viewModel.addPayment(paying!!.loan, amount, date, note) { paying = null }
            }
        )
    }

    WaveBackground {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Loans", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                FloatingActionButton(onClick = onAddLoan) {
                    Icon(Icons.Filled.Add, contentDescription = "Add loan")
                }
            }
            Spacer(Modifier.height(8.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("You lent (still owed)", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    Text(formatMoney(state.totalLentRemaining, state.currencySymbol), fontWeight = FontWeight.SemiBold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("You borrowed (still owe)", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    Text(formatMoney(state.totalBorrowedRemaining, state.currencySymbol), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(8.dp))
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Lent") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Borrowed") })
            }
        }
        val rows = if (tab == 0) state.lent else state.borrowed
        if (rows.isEmpty()) {
            item {
                EmptyState(
                    if (tab == 0) "No money lent" else "No money borrowed",
                    "Tap + to record a loan. Loans never count as income or expense."
                )
            }
        } else {
            items(rows) { row ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(row.loan.personName, fontWeight = FontWeight.SemiBold)
                            Text("Lent on ${formatDate(row.loan.dateEpochMillis)}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                            row.loan.dueDate?.let { Text("Due: ${formatDate(it)}", fontSize = 13.sp) }
                            if (row.loan.description.isNotBlank()) Text(row.loan.description, fontSize = 13.sp)
                        }
                        Row {
                            IconButton(onClick = { onEditLoan(row.loan.id) }) { Icon(Icons.Filled.Edit, contentDescription = "Edit loan") }
                            IconButton(onClick = { toDelete = row }) { Icon(Icons.Filled.Delete, contentDescription = "Delete loan") }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = {
                            if (row.loan.amountMinor <= 0) 0f
                            else (row.paidMinor.toFloat() / row.loan.amountMinor.toFloat()).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Amount: ${formatMoney(row.loan.amountMinor, state.currencySymbol)}  •  " +
                            "Paid: ${formatMoney(row.paidMinor, state.currencySymbol)}  •  " +
                            "Remaining: ${formatMoney(row.remainingMinor, state.currencySymbol)}",
                        fontSize = 14.sp
                    )
                    if (row.isSettled) {
                        Text("Settled — fully paid.", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    } else if (row.isOverdue) {
                        Text("Overdue!", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                    if (!row.isSettled) {
                        Spacer(Modifier.height(8.dp))
                        AppButton("Add payment") { paying = row }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
    }
}

@Composable
private fun PaymentDialog(
    row: LoanRow,
    currencySymbol: String,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var dateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var note by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Remaining: ${formatMoney(row.remainingMinor, currencySymbol)}")
                AmountField(amountText, onValueChange = { amountText = it }, label = "Payment amount", modifier = Modifier.fillMaxWidth())
                DateField("Payment date", dateMillis, onChange = { dateMillis = it }, modifier = Modifier.fillMaxWidth())
                androidx.compose.material3.OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                (localError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                val amount = parseAmountToMinorUnits(amountText)
                if (amount == null) localError = "Enter a valid amount greater than zero."
                else onConfirm(amount, dateMillis, note.trim())
            }) { Text("Save payment") }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
