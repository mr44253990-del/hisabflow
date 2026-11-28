package com.rakibul.hisabflow.ui.screens.planning

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.data.database.entity.Reminder
import com.rakibul.hisabflow.ui.components.AmountField
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.DateField
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.parseOptionalAmount
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.RemindersViewModel

private val REPEATS = listOf("NONE", "DAILY", "WEEKLY", "MONTHLY", "YEARLY")

@Composable
fun AddReminderScreen(
    viewModel: RemindersViewModel,
    reminderId: Long?,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var repeat by remember { mutableStateOf("NONE") }
    var description by remember { mutableStateOf("") }
    var doneState by remember { mutableStateOf(false) }
    var loadedId by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(reminderId, state.rows) {
        if (reminderId != null && loadedId != reminderId) {
            val existing = state.rows.firstOrNull { it.reminder.id == reminderId }?.reminder
            if (existing != null) {
                loadedId = reminderId
                title = existing.title
                amountText = if (existing.amountMinor > 0) {
                    val abs = existing.amountMinor
                    "${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
                } else ""
                dateMillis = existing.dateEpochMillis
                repeat = existing.repeat
                description = existing.description
                doneState = existing.done
            }
        }
    }

    WaveBackground {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Row {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                Text(
                    if (reminderId == null) "Add reminder" else "Edit reminder",
                    fontSize = 20.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                AmountField(amountText, onValueChange = { amountText = it }, label = "Amount (optional)", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                DateField("Date & time", dateMillis, onChange = { dateMillis = it }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Repeat", fontWeight = FontWeight.SemiBold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    REPEATS.forEach { option ->
                        FilterChip(
                            selected = repeat == option,
                            onClick = { repeat = option },
                            label = { Text(option.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description, onValueChange = { description = it },
                    label = { Text("Description (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Reminders are shown in the reminders list — no notification permission is needed for the list to work.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
        }
        item {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            AppButton(if (reminderId == null) "Save reminder" else "Save changes") {
                val amount = parseOptionalAmount(amountText)
                when {
                    title.isBlank() -> error = "Give the reminder a title."
                    amountText.isNotBlank() && amount == null -> error = "Enter a valid amount, or leave it blank."
                    else -> viewModel.saveReminder(
                        Reminder(
                            id = reminderId ?: 0L,
                            title = title.trim(),
                            amountMinor = amount ?: 0L,
                            dateEpochMillis = dateMillis,
                            repeat = repeat,
                            description = description.trim(),
                            done = doneState
                        ),
                        onDone = onSaved
                    )
                }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
    }
}
