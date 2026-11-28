package com.rakibul.hisabflow.ui.screens.planning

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.ConfirmDialog
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.MonthPickerRow
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.components.NeonGlassCard
import com.rakibul.hisabflow.ui.viewmodel.BudgetRow
import com.rakibul.hisabflow.ui.viewmodel.BudgetsViewModel
import com.rakibul.hisabflow.util.formatMoney
import kotlin.math.roundToInt

@Composable
fun BudgetsScreen(
    viewModel: BudgetsViewModel,
    onAddBudget: () -> Unit,
    onEditBudget: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val monthMillis by viewModel.selectedMonth.collectAsState()
    var toDelete by remember { mutableStateOf<BudgetRow?>(null) }

    if (toDelete != null) {
        ConfirmDialog(
            title = "Delete budget?",
            message = "The budget for ${toDelete!!.categoryName} will be removed.",
            confirmText = "Delete",
            onConfirm = { viewModel.deleteBudget(toDelete!!.budget); toDelete = null },
            onDismiss = { toDelete = null }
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
                Text("Budgets", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                FloatingActionButton(onClick = onAddBudget) {
                    Icon(Icons.Filled.Add, contentDescription = "Add budget")
                }
            }
            Spacer(Modifier.height(8.dp))
            NeonGlassCard(Modifier.fillMaxWidth()) {
                MonthPickerRow(monthMillis, onMonthChange = { viewModel.setMonth(it) })
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total budget", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    Text(formatMoney(state.totalBudget, state.currencySymbol), fontWeight = FontWeight.SemiBold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total spent", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    Text(formatMoney(state.totalUsed, state.currencySymbol), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        val nearLimit = state.rows.filter { it.usageFraction >= 0.8 && it.usageFraction < 1.0 }
        val overBudget = state.rows.filter { it.usageFraction >= 1.0 }
        if (overBudget.isNotEmpty()) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            " Over budget: ${overBudget.joinToString(", ") { it.categoryName }}",
                            color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        } else if (nearLimit.isNotEmpty()) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            " 80% used: ${nearLimit.joinToString(", ") { it.categoryName }} — almost at the limit.",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        if (state.rows.isEmpty()) {
            item {
                EmptyState(
                    "No budgets for ${state.monthLabel}",
                    "Tap + to set a monthly limit for a category."
                )
            }
        } else {
            items(state.rows) { row ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(row.categoryName, fontWeight = FontWeight.SemiBold)
                        Row {
                            IconButton(onClick = { onEditBudget(row.budget.id) }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit budget")
                            }
                            IconButton(onClick = { toDelete = row }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete budget")
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { row.usageFraction.toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = when {
                            row.usageFraction >= 1.0 -> MaterialTheme.colorScheme.error
                            row.usageFraction >= 0.8 -> Color(0xFFF9A825)
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Used ${formatMoney(row.usedMinor, state.currencySymbol)} of ${formatMoney(row.budget.limitMinor, state.currencySymbol)} " +
                            "(${(row.usageFraction * 100).roundToInt()}%)",
                        fontSize = 14.sp
                    )
                    val remainingText = if (row.remainingMinor >= 0) {
                        "Remaining: ${formatMoney(row.remainingMinor, state.currencySymbol)}"
                    } else {
                        "Over by: ${formatMoney(-row.remainingMinor, state.currencySymbol)}"
                    }
                    Text(
                        remainingText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (row.remainingMinor >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                    )
                    if (row.usageFraction >= 1.0) {
                        Text("Over budget!", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    } else if (row.usageFraction >= 0.8) {
                        Text("80% used — almost at the limit.", color = Color(0xFFF9A825), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
    }
}
