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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.ui.components.AmountField
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.formatDate
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.components.NeonGlassCard
import com.rakibul.hisabflow.ui.viewmodel.GoalDetailViewModel
import com.rakibul.hisabflow.util.formatMoney
import com.rakibul.hisabflow.util.parseAmountToMinorUnits
import kotlin.math.roundToInt

@Composable
fun GoalDetailScreen(
    viewModel: GoalDetailViewModel,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var amountText by remember { mutableStateOf("") }
    var account by remember { mutableStateOf<Account?>(null) }
    var noteText by remember { mutableStateOf("") }
    var showForm by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val goal = state.goal
    val selectedAccount = account ?: state.accounts.firstOrNull()

    WaveBackground {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                if (goal != null) {
                    IconButton(onClick = { onEdit(goal.id) }) { Icon(Icons.Filled.Edit, contentDescription = "Edit goal") }
                }
            }
        }
        if (goal == null) {
            item { EmptyState("Goal not found", "This goal may have been deleted.") }
        } else {
            item {
                NeonGlassCard(Modifier.fillMaxWidth()) {
                    Text(goal.name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    if (goal.description.isNotBlank()) Text(goal.description, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { state.progressFraction }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${formatMoney(state.savedMinor, state.currencySymbol)} of ${formatMoney(goal.targetMinor, state.currencySymbol)} " +
                            "(${(state.progressFraction * 100).roundToInt()}%)",
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("Remaining: ${formatMoney(state.remainingMinor, state.currencySymbol)}", fontSize = 14.sp)
                    goal.targetDate?.let { Text("Target date: ${formatDate(it)}", fontSize = 14.sp) }
                    Text("Started: ${formatDate(goal.startDate)}", fontSize = 14.sp)
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Add money to this goal", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Money comes FROM a real account. It is recorded as a goal contribution plus a TRANSFER out of that account — never as income — so your overall balance is not double-counted.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                    Spacer(Modifier.height(8.dp))
                    if (showForm) {
                        AmountField(amountText, onValueChange = { amountText = it }, label = "Amount", modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        DropdownField(
                            label = "From account",
                            options = state.accounts,
                            selected = selectedAccount,
                            onSelected = { account = it },
                            labelOf = { it.name },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        androidx.compose.material3.OutlinedTextField(
                            value = noteText, onValueChange = { noteText = it },
                            label = { Text("Note (optional)") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true
                        )
                        Spacer(Modifier.height(8.dp))
                        formError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        AppButton("Add contribution") {
                            val amount = parseAmountToMinorUnits(amountText)
                            val from = selectedAccount
                            when {
                                amount == null -> formError = "Enter a valid amount greater than zero."
                                from == null -> formError = "Choose an account to take the money from."
                                else -> viewModel.addContribution(amount, from.id, noteText.trim()) {
                                    amountText = ""
                                    noteText = ""
                                    formError = null
                                    showForm = false
                                }
                            }
                        }
                    } else {
                        AppButton("Add money") { showForm = true }
                    }
                }
            }
            item { Text("Contribution history", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            if (state.contributions.isEmpty()) {
                item { EmptyState("No contributions yet", "Add money to this goal to start saving.") }
            } else {
                items(state.contributions) { contribution ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(formatMoney(contribution.amountMinor, state.currencySymbol), fontWeight = FontWeight.SemiBold)
                                Text(formatDate(contribution.dateEpochMillis), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                if (contribution.note.isNotBlank()) Text(contribution.note, fontSize = 13.sp)
                            }
                            IconButton(onClick = { viewModel.deleteContribution(contribution) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete contribution")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
    }
}
