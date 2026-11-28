package com.rakibul.hisabflow.ui.screens.planning

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.ConfirmDialog
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.components.NeonGlassCard
import com.rakibul.hisabflow.ui.viewmodel.GoalRow
import com.rakibul.hisabflow.ui.viewmodel.GoalsViewModel
import com.rakibul.hisabflow.util.formatMoney
import kotlin.math.roundToInt

@Composable
fun GoalsScreen(
    viewModel: GoalsViewModel,
    onGoalClick: (Long) -> Unit,
    onAddGoal: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var toDelete by remember { mutableStateOf<GoalRow?>(null) }

    if (toDelete != null) {
        ConfirmDialog(
            title = "Delete goal?",
            message = "The goal \"${toDelete!!.goal.name}\" and its contribution history will be removed. Money already contributed stays in its account — deleting a goal never moves money.",
            confirmText = "Delete",
            onConfirm = { viewModel.deleteGoal(toDelete!!.goal); toDelete = null },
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
                Text("Savings goals", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                FloatingActionButton(onClick = onAddGoal) {
                    Icon(Icons.Filled.Add, contentDescription = "Add goal")
                }
            }
            Spacer(Modifier.height(8.dp))
            NeonGlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total saved", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    Text(formatMoney(state.totalSaved, state.currencySymbol), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total target", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    Text(formatMoney(state.totalTarget, state.currencySymbol), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (state.rows.isEmpty()) {
            item {
                EmptyState("No savings goals yet", "Tap + to set your first savings goal.")
            }
        } else {
            items(state.rows) { row ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            row.goal.name,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        IconButton(onClick = { toDelete = row }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete goal")
                        }
                    }
                    LinearProgressIndicator(
                        progress = { row.progressFraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${formatMoney(row.savedMinor, state.currencySymbol)} of ${formatMoney(row.goal.targetMinor, state.currencySymbol)} " +
                            "(${(row.progressFraction * 100).roundToInt()}%)",
                        fontSize = 14.sp
                    )
                    if (row.goal.description.isNotBlank()) {
                        Text(row.goal.description, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                    }
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.TextButton(onClick = { onGoalClick(row.goal.id) }) {
                        Text("View details & add money")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
    }
}
