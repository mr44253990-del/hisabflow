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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.rakibul.hisabflow.ui.components.formatDateTime
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.ReminderFilter
import com.rakibul.hisabflow.ui.viewmodel.ReminderRow
import com.rakibul.hisabflow.ui.viewmodel.RemindersViewModel
import com.rakibul.hisabflow.util.ReminderUtils
import com.rakibul.hisabflow.util.formatMoney

@Composable
fun RemindersScreen(
    viewModel: RemindersViewModel,
    onAddReminder: () -> Unit,
    onEditReminder: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var toDelete by remember { mutableStateOf<ReminderRow?>(null) }

    if (toDelete != null) {
        ConfirmDialog(
            title = "Delete reminder?",
            message = "The reminder \"${toDelete!!.reminder.title}\" will be removed.",
            confirmText = "Delete",
            onConfirm = { viewModel.deleteReminder(toDelete!!.reminder); toDelete = null },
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
                Text("Reminders", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                FloatingActionButton(onClick = onAddReminder) {
                    Icon(Icons.Filled.Add, contentDescription = "Add reminder")
                }
            }
            Spacer(Modifier.height(8.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    "Reminders work from this list — no notification permission is needed to see them here.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.filter == ReminderFilter.ALL, onClick = { viewModel.setFilter(ReminderFilter.ALL) }, label = { Text("All") })
                FilterChip(selected = state.filter == ReminderFilter.PENDING, onClick = { viewModel.setFilter(ReminderFilter.PENDING) }, label = { Text("Pending") })
                FilterChip(selected = state.filter == ReminderFilter.DONE, onClick = { viewModel.setFilter(ReminderFilter.DONE) }, label = { Text("Done") })
            }
        }
        if (state.rows.isEmpty()) {
            item {
                EmptyState("No reminders", "Tap + to add a reminder for a bill, payment or anything else.")
            }
        } else {
            items(state.rows) { row ->
                val reminder = row.reminder
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(Modifier.weight(1f)) {
                            Checkbox(checked = reminder.done, onCheckedChange = { viewModel.toggleDone(reminder) })
                            androidx.compose.foundation.layout.Column {
                                Text(
                                    reminder.title,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (reminder.done) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                                )
                                Text(formatDateTime(reminder.dateEpochMillis), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                Text("Repeats: ${ReminderUtils.repeatLabel(reminder.repeat)}", fontSize = 13.sp)
                                if (reminder.amountMinor > 0) {
                                    Text("Amount: ${formatMoney(reminder.amountMinor, state.currencySymbol)}", fontSize = 13.sp)
                                }
                                if (reminder.description.isNotBlank()) {
                                    Text(reminder.description, fontSize = 13.sp)
                                }
                                if (!reminder.done) {
                                    val next = row.nextOccurrenceMillis
                                    Text(
                                        if (next != null) "Next: ${formatDateTime(next)}" else "This reminder will not occur again.",
                                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        Row {
                            IconButton(onClick = { onEditReminder(reminder.id) }) { Icon(Icons.Filled.Edit, contentDescription = "Edit reminder") }
                            IconButton(onClick = { toDelete = row }) { Icon(Icons.Filled.Delete, contentDescription = "Delete reminder") }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
    }
}
