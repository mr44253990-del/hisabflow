package com.rakibul.hisabflow.ui.screens.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.data.database.entity.AiChatMessage
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.viewmodel.AiAssistantViewModel
import com.rakibul.hisabflow.ui.viewmodel.EditableEntry
import com.rakibul.hisabflow.util.formatMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * AI Assistant chat screen (Agent D, HisabFlow v1.2).
 *
 * Wiring (coordinator): route "ai_assistant", see AiAssistantViewModelFactory.
 * Works end-to-end with NO API key via the built-in local Bengali/English
 * parser. Every assistant reply shows its source: "Local parser" or
 * "Cloud model (provider — model)".
 */
@Composable
fun AiAssistantScreen(
    viewModel: AiAssistantViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val messages by viewModel.messages.collectAsState(initial = emptyList())
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenTopBar("AI Assistant", onBack)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (state.config.hasKey) {
                    "Active: ${state.config.provider.displayName} — ${state.config.effectiveModel()}"
                } else {
                    "No API key — using the local parser"
                },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "AI settings")
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            "Type in Bengali or English, for example:",
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "“আজ ৫০০ টাকা খাবারে খরচ হয়েছে, গতকাল ১০০০ টাকা বেতন পেয়েছি”",
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Or ask: “আমার এই মাসে মোট কত খরচ?” — answers come from your real data. " +
                                "I will show every entry for you to edit before adding anything.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
            items(messages, key = { it.id }) { message ->
                ChatBubble(message)
            }
            if (state.isThinking) {
                item {
                    Text(
                        "Thinking…",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
            if (state.pendingEntries.isNotEmpty()) {
                item { SectionHeader("Review entries") }
                item {
                    PendingEntriesCard(
                        entries = state.pendingEntries,
                        sourceLabel = state.pendingSourceLabel,
                        categories = state.categories.map { it.name to it.type },
                        selectedAccountId = state.selectedAccountId,
                        accounts = state.accounts,
                        onSelectAccount = viewModel::selectAccount,
                        onUpdate = viewModel::updatePendingEntry,
                        onRemove = viewModel::removePendingEntry,
                        onAddAll = viewModel::addAllPending,
                        onDiscard = viewModel::clearPending
                    )
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }

        if (state.statusMessage != null) {
            Text(
                state.statusMessage ?: "",
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("লিখুন… / Type…") },
                maxLines = 4
            )
            IconButton(
                onClick = {
                    viewModel.sendMessage(input)
                    input = ""
                },
                enabled = input.isNotBlank() && !state.isThinking
            ) {
                Icon(Icons.Filled.Send, contentDescription = "Send")
            }
        }
    }
}

@Composable
private fun ChatBubble(message: AiChatMessage) {
    val isUser = message.role == "user"
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            if (isUser) "You" else "Assistant",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(4.dp))
        Text(message.text, fontSize = 15.sp)
        if (message.sourceLabel.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                message.sourceLabel,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
private fun PendingEntriesCard(
    entries: List<EditableEntry>,
    sourceLabel: String,
    categories: List<Pair<String, String>>,
    selectedAccountId: Long?,
    accounts: List<com.rakibul.hisabflow.data.database.entity.Account>,
    onSelectAccount: (Long) -> Unit,
    onUpdate: (EditableEntry) -> Unit,
    onRemove: (Int) -> Unit,
    onAddAll: () -> Unit,
    onDiscard: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    GlassCard(Modifier.fillMaxWidth()) {
        Text(
            "Found ${entries.size} ${if (entries.size == 1) "entry" else "entries"} ($sourceLabel)",
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        DropdownField(
            label = "Account",
            options = accounts,
            selected = accounts.firstOrNull { it.id == selectedAccountId },
            onSelected = { onSelectAccount(it.id) },
            labelOf = { it.name },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        entries.forEach { entry ->
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        (if (entry.asNote) "Note — " else "") +
                            dateFormat.format(Date(entry.dateEpochMillis)),
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = { onRemove(entry.id) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove entry")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onUpdate(entry.copy(type = "EXPENSE")) }
                    ) { Text("Expense", color = if (entry.type == "EXPENSE") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    OutlinedButton(
                        onClick = { onUpdate(entry.copy(type = "INCOME")) }
                    ) { Text("Income", color = if (entry.type == "INCOME") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                }
                if (!entry.asNote) {
                    OutlinedTextField(
                        value = entry.amountText,
                        onValueChange = { onUpdate(entry.copy(amountText = it)) },
                        label = { Text("Amount (Taka)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    val options = categories
                        .filter { it.second == entry.type }
                        .map { it.first } + listOf("Other", "Other Income")
                    DropdownField(
                        label = "Category" + if (entry.categoryUncertain) " — please check" else "",
                        options = options.distinct(),
                        selected = entry.categoryName,
                        onSelected = { onUpdate(entry.copy(categoryName = it, categoryUncertain = false)) },
                        labelOf = { it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = entry.title,
                    onValueChange = { onUpdate(entry.copy(title = it)) },
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = entry.note,
                    onValueChange = { onUpdate(entry.copy(note = it)) },
                    label = { Text("Note") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (!entry.asNote) {
                    Text(
                        "Amount: ${formatMoney(entry.amountMinor)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onAddAll, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text("Add all (${entries.size})")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onDiscard, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Delete, contentDescription = null)
            Text("Discard")
        }
    }
}
