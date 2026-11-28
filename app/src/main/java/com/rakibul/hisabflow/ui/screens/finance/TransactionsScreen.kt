package com.rakibul.hisabflow.ui.screens.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.ui.components.AppOutlineButton
import com.rakibul.hisabflow.ui.components.ConfirmDialog
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.GlassPill
import com.rakibul.hisabflow.ui.components.NeonGlassCard
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.TransactionSort
import com.rakibul.hisabflow.ui.viewmodel.TransactionsViewModel
import com.rakibul.hisabflow.util.DateUtils
import com.rakibul.hisabflow.util.formatMoney
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val IncomeGreen = Color(0xFF22C55E)
private val IncomeCyan = Color(0xFF22D3EE)
private val ExpensePink = Color(0xFFF43F5E)

/** Bengali weekday name for a [Calendar.DAY_OF_WEEK] value (1 = Sunday). */
fun bengaliWeekdayName(dayOfWeek: Int): String = when (dayOfWeek) {
    Calendar.SUNDAY -> "রবিবার"
    Calendar.MONDAY -> "সোমবার"
    Calendar.TUESDAY -> "মঙ্গলবার"
    Calendar.WEDNESDAY -> "বুধবার"
    Calendar.THURSDAY -> "বৃহস্পতিবার"
    Calendar.FRIDAY -> "শুক্রবার"
    Calendar.SATURDAY -> "শনিবার"
    else -> ""
}

private fun englishWeekday(dayStartMillis: Long): String =
    SimpleDateFormat("EEEE", Locale.ENGLISH).format(java.util.Date(dayStartMillis))

private fun bengaliWeekday(dayStartMillis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = dayStartMillis }
    return bengaliWeekdayName(cal.get(Calendar.DAY_OF_WEEK))
}

/** One row: category icon in a tinted circle, title, category, time, account, signed amount pill. */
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
    val accent = (categoryColor ?: 0xFF7C5CFF.toInt()).let { Color(it) }
    val amountColor = when (transaction.type) {
        "INCOME" -> IncomeGreen
        "EXPENSE" -> ExpensePink
        else -> MaterialTheme.colorScheme.onSurface
    }
    GlassCard(Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(accent.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (transaction.type == "TRANSFER") Icons.Filled.SwapHoriz
                    else iconForKey(categoryIconKey ?: "tag"),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(transaction.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    buildString {
                        append(categoryName ?: transaction.type)
                        if (transaction.type == "TRANSFER" && toAccountName != null) {
                            append(" to $toAccountName")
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
            Spacer(Modifier.width(8.dp))
            // Colourful signed amount pill: green/cyan for income, pink/red for expense.
            Box(
                modifier = Modifier.background(
                    amountColor.copy(alpha = 0.14f),
                    RoundedCornerShape(12.dp)
                ).padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (transaction.type) {
                        "INCOME" -> "+${formatMoney(transaction.amountMinor, currencySymbol)}"
                        "EXPENSE" -> "-${formatMoney(transaction.amountMinor, currencySymbol)}"
                        else -> formatMoney(transaction.amountMinor, currencySymbol)
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = amountColor
                )
            }
        }
    }
}

/**
 * Date-group header: date label ("Today" / "Yesterday" / "Mon, 24 Nov 2026")
 * with the English weekday, the Bengali weekday underneath, and the
 * per-day running balance (cumulative net up to and including this day)
 * on the line below the date.
 */
@Composable
private fun DayGroupHeader(
    dayStart: Long,
    runningBalanceMinor: Long?,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                dayHeaderLabel(dayStart),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(8.dp))
            Text(
                englishWeekday(dayStart),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            )
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                bengaliWeekday(dayStart),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = IncomeCyan
            )
            if (runningBalanceMinor != null) {
                Text(
                    "  ·  Balance after this day: ",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
                Text(
                    formatMoney(runningBalanceMinor, currencySymbol),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (runningBalanceMinor >= 0) IncomeGreen
                    else ExpensePink
                )
            }
        }
    }
}

/** Vector-icon empty state (no emoji): a receipt icon in a glass circle + text. */
@Composable
private fun TransactionsEmptyState(hasActiveFilter: Boolean) {
    NeonGlassCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "No transactions found",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (hasActiveFilter) "Try a different search or clear the filters."
                else "Add your first income or expense with the + button below.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                textAlign = TextAlign.Center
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

    // Category quick chips: categories actually present in the filtered
    // list, most-used first (max 8), so one tap narrows the list.
    val quickCategories = remember(state.transactions, state.categories) {
        state.transactions
            .mapNotNull { it.categoryId }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(8)
            .mapNotNull { (id, _) -> categoryById[id] }
    }

    val hasActiveFilter = typeFilter != null || categoryFilter != null ||
        accountFilter != null || minAmount.isNotBlank() || maxAmount.isNotBlank() ||
        query.isNotBlank()

    WaveBackground {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Transactions", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                if (state.transactions.isNotEmpty()) {
                    Text(
                        "${state.visibleCount} shown",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.query.value = it },
                label = { Text("Search title, merchant or note") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            // Type filter chips (glass pills, horizontally scrollable).
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassPill(
                    text = "All",
                    selected = typeFilter == null,
                    onClick = { viewModel.typeFilter.value = null }
                )
                GlassPill(
                    text = "Income",
                    selected = typeFilter == "INCOME",
                    onClick = { viewModel.typeFilter.value = "INCOME" }
                )
                GlassPill(
                    text = "Expense",
                    selected = typeFilter == "EXPENSE",
                    onClick = { viewModel.typeFilter.value = "EXPENSE" }
                )
                GlassPill(
                    text = "Transfer",
                    selected = typeFilter == "TRANSFER",
                    onClick = { viewModel.typeFilter.value = "TRANSFER" }
                )
            }
            // Category quick chips (only categories present in the list).
            if (quickCategories.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (categoryFilter != null) {
                        GlassPill(
                            text = "All categories",
                            onClick = { viewModel.categoryFilter.value = null }
                        )
                    }
                    quickCategories.forEach { category ->
                        GlassPill(
                            text = category.name,
                            selected = categoryFilter == category.id,
                            onClick = {
                                viewModel.categoryFilter.value =
                                    if (categoryFilter == category.id) null else category.id
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassPill(
                    text = if (showFilters) "Hide filters" else "More filters",
                    selected = showFilters,
                    onClick = { showFilters = !showFilters }
                )
                GlassPill(
                    text = "Sort: " + when (sort) {
                        TransactionSort.NEWEST -> "Newest"
                        TransactionSort.OLDEST -> "Oldest"
                        TransactionSort.HIGHEST -> "Highest"
                        TransactionSort.LOWEST -> "Lowest"
                    },
                    onClick = {
                        viewModel.sort.value = when (sort) {
                            TransactionSort.NEWEST -> TransactionSort.OLDEST
                            TransactionSort.OLDEST -> TransactionSort.HIGHEST
                            TransactionSort.HIGHEST -> TransactionSort.LOWEST
                            TransactionSort.LOWEST -> TransactionSort.NEWEST
                        }
                    }
                )
                if (hasActiveFilter) {
                    GlassPill(
                        text = "Clear",
                        onClick = { viewModel.clearFilters() }
                    )
                }
            }
            if (showFilters) {
                Spacer(Modifier.height(8.dp))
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
                TransactionsEmptyState(hasActiveFilter = hasActiveFilter)
            }
        } else {
            grouped.forEach { (dayStart, dayTransactions) ->
                item(key = "header-$dayStart") {
                    DayGroupHeader(
                        dayStart = dayStart,
                        runningBalanceMinor = state.dayRunningBalances[dayStart],
                        currencySymbol = state.currencySymbol,
                        modifier = Modifier.animateItem()
                    )
                }
                items(dayTransactions, key = { it.id }) { tx ->
                    val category = categoryById[tx.categoryId]
                    // animateItem lives on LazyItemScope: wrap so the shared
                    // TransactionRow signature (also used by AccountsScreen)
                    // stays untouched.
                    Box(Modifier.fillMaxWidth().animateItem()) {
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
