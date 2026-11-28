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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.ui.components.AppOutlineButton
import com.rakibul.hisabflow.ui.components.ConfirmDialog
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.TransactionSort
import com.rakibul.hisabflow.ui.viewmodel.TransactionsViewModel
import com.rakibul.hisabflow.util.DateUtils
import com.rakibul.hisabflow.util.formatMoney

/** One row: category icon, title, category, date/time, account, signed amount. */
@Composable
fun TransactionRow(
    transaction: Transaction,
    categoryName: String?,
    categoryColor: Int?,
    categoryIconKey: String?,
    accountName: String?,
    toAccountName: String?,
    currencySymbol: String,
    onClick: () -> Unit
) {
    GlassCard(Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (transaction.type == "TRANSFER") Icons.Filled.SwapHoriz
                else iconForKey(categoryIconKey ?: "tag"),
                contentDescription = null,
                tint = (categoryColor ?: 0xFF7C5CFF.toInt()).let { Color(it) },
                modifier = Modifier.size(28.dp)
            )
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(transaction.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    buildString {
                        append(categoryName ?: transaction.type)
                        if (transaction.type == "TRANSFER" && toAccountName != null) {
                            append(" → $toAccountName")
                        }
                        append(" · ${formatDateTime(transaction.dateEpochMillis)}")
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                if (accountName != null) {
                    Text(
                        accountName,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
            Text(
                text = when (transaction.type) {
                    "INCOME" -> "+${formatMoney(transaction.amountMinor, currencySymbol)}"
                    "EXPENSE" -> "-${formatMoney(transaction.amountMinor, currencySymbol)}"
                    else -> formatMoney(transaction.amountMinor, currencySymbol)
                },
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = when (transaction.type) {
                    "INCOME" -> Color(0xFF2E7D32)
                    "EXPENSE" -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

/** All transactions, grouped by date, with search / filters / sort / load-more. */
@Composable
fun TransactionsScreen(
    viewModel: TransactionsViewModel,
    onTransactionClick: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val query by viewModel.query.collectAsState()
    val typeFilter by viewModel.typeFilter.collectAsState()
    val categoryFilter by viewModel.categoryFilter.collectAsState()
    val accountFilter by viewModel.accountFilter.collectAsState()
    val minAmount by viewModel.minAmountText.collectAsState()
    val maxAmount by viewModel.maxAmountText.collectAsState()
    val sort by viewModel.sort.collectAsState()
    val showDeleted by viewModel.showDeleted.collectAsState()
    var showFilters by remember { mutableStateOf(false) }
    var confirmPurgeAll by remember { mutableStateOf(false) }
    var purgeOneId by remember { mutableStateOf<Long?>(null) }

    val accountById = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val categoryById = remember(state.categories) { state.categories.associateBy { it.id } }

    // Group the visible page by calendar day, newest day first.
    val grouped = remember(state.transactions) {
        state.transactions.groupBy { DateUtils.startOfDay(it.dateEpochMillis) }
            .toSortedMap(compareByDescending { it })
    }

    WaveBackground {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Transactions", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.query.value = it },
                label = { Text("Search title, merchant or note") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = typeFilter == null,
                    onClick = { viewModel.typeFilter.value = null },
                    label = { Text("All") }
                )
                FilterChip(
                    selected = typeFilter == "INCOME",
                    onClick = { viewModel.typeFilter.value = "INCOME" },
                    label = { Text("Income") }
                )
                FilterChip(
                    selected = typeFilter == "EXPENSE",
                    onClick = { viewModel.typeFilter.value = "EXPENSE" },
                    label = { Text("Expense") }
                )
                FilterChip(
                    selected = typeFilter == "TRANSFER",
                    onClick = { viewModel.typeFilter.value = "TRANSFER" },
                    label = { Text("Transfer") }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { showFilters = !showFilters }) {
                    Text(if (showFilters) "Hide filters" else "More filters")
                }
                TextButton(onClick = {
                    viewModel.sort.value = when (sort) {
                        TransactionSort.NEWEST -> TransactionSort.OLDEST
                        TransactionSort.OLDEST -> TransactionSort.HIGHEST
                        TransactionSort.HIGHEST -> TransactionSort.LOWEST
                        TransactionSort.LOWEST -> TransactionSort.NEWEST
                    }
                }) {
                    Text(
                        "Sort: " + when (sort) {
                            TransactionSort.NEWEST -> "Newest"
                            TransactionSort.OLDEST -> "Oldest"
                            TransactionSort.HIGHEST -> "Highest"
                            TransactionSort.LOWEST -> "Lowest"
                        }
                    )
                }
                if (typeFilter != null || categoryFilter != null || accountFilter != null ||
                    minAmount.isNotBlank() || maxAmount.isNotBlank() || query.isNotBlank()
                ) {
                    TextButton(onClick = { viewModel.clearFilters() }) { Text("Clear") }
                }
            }
            if (showFilters) {
                GlassCard(Modifier.fillMaxWidth()) {
                    PickerDropdown(
                        label = "Category",
                        selectedText = categoryById[categoryFilter]?.name ?: "All categories",
                        options = listOf(null) + state.categories.map { it.id },
                        optionText = { it?.let { id -> categoryById[id]?.name } ?: "All categories" },
                        onSelect = { viewModel.categoryFilter.value = it }
                    )
                    Spacer(Modifier.height(8.dp))
                    PickerDropdown(
                        label = "Account",
                        selectedText = accountById[accountFilter]?.name ?: "All accounts",
                        options = listOf(null) + state.accounts.map { it.id },
                        optionText = { it?.let { id -> accountById[id]?.name } ?: "All accounts" },
                        onSelect = { viewModel.accountFilter.value = it }
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minAmount,
                            onValueChange = { viewModel.minAmountText.value = it },
                            label = { Text("Min amount") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxAmount,
                            onValueChange = { viewModel.maxAmountText.value = it },
                            label = { Text("Max amount") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (state.transactions.isEmpty()) {
            item {
                EmptyState(
                    "No transactions found",
                    if (query.isNotBlank() || typeFilter != null) "Try a different search or clear the filters."
                    else "Add your first income or expense with the + button below."
                )
            }
        } else {
            grouped.forEach { (dayStart, dayTransactions) ->
                item {
                    Text(
                        dayHeaderLabel(dayStart),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                    )
                }
                items(dayTransactions, key = { it.id }) { tx ->
                    val category = categoryById[tx.categoryId]
                    TransactionRow(
                        transaction = tx,
                        categoryName = category?.name,
                        categoryColor = category?.colorArgb,
                        categoryIconKey = category?.iconKey,
                        accountName = accountById[tx.accountId]?.name,
                        toAccountName = tx.toAccountId?.let { accountById[it]?.name },
                        currencySymbol = state.currencySymbol,
                        onClick = { onTransactionClick(tx.id) }
                    )
                }
            }
            if (state.hasMore) {
                item {
                    AppOutlineButton(
                        text = "Load more (${state.visibleCount} shown)",
                        onClick = { viewModel.loadMore() }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        // --- Recently Deleted section ---
        item {
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = { viewModel.showDeleted.value = !showDeleted }) {
                Text(
                    if (showDeleted) "Hide Recently Deleted (${state.deleted.size})"
                    else "Recently Deleted (${state.deleted.size})"
                )
            }
            if (showDeleted) {
                if (state.deleted.isEmpty()) {
                    EmptyState("Nothing deleted", "Deleted transactions appear here and can be restored.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.deleted.forEach { tx ->
                            GlassCard(Modifier.fillMaxWidth()) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(tx.title, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${formatMoney(tx.amountMinor, state.currencySymbol)} · ${formatDateTime(tx.dateEpochMillis)}",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                        )
                                    }
                                    TextButton(onClick = { viewModel.restoreDeleted(tx.id) }) {
                                        Text("Restore")
                                    }
                                    TextButton(onClick = { purgeOneId = tx.id }) {
                                        Text("Delete", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                        AppOutlineButton(
                            text = "Delete all permanently",
                            onClick = { confirmPurgeAll = true }
                        )
                    }
                }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
    }

    if (confirmPurgeAll) {
        ConfirmDialog(
            title = "Delete all permanently?",
            message = "All ${state.deleted.size} recently deleted transactions will be permanently removed. This cannot be undone.",
            confirmText = "Delete all",
            onConfirm = { viewModel.purgeAllDeleted(); confirmPurgeAll = false },
            onDismiss = { confirmPurgeAll = false }
        )
    }
    purgeOneId?.let { id ->
        ConfirmDialog(
            title = "Delete permanently?",
            message = "This transaction will be permanently removed. This cannot be undone.",
            confirmText = "Delete",
            onConfirm = { viewModel.purgeDeleted(id); purgeOneId = null },
            onDismiss = { purgeOneId = null }
        )
    }
}
