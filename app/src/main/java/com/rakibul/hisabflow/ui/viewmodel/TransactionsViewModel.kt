package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.Category
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.util.Currency
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TransactionSort { NEWEST, OLDEST, HIGHEST, LOWEST }

data class TransactionsUiState(
    val transactions: List<Transaction> = emptyList(),
    val visibleCount: Int = 50,
    val hasMore: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val currencySymbol: String = "৳",
    val deleted: List<Transaction> = emptyList(),
    /**
     * Running balance (minor units) after each calendar day, keyed by
     * [DateUtils.startOfDay]. Computed over the whole filtered list
     * (before the visible-page limit), oldest day first, so the number
     * under a date header is the true cumulative net up to that day:
     * income adds, expense subtracts, transfers net to zero because the
     * money stays inside the user's own accounts. It is a net-movement
     * balance, not an account balance — the opening balance is unknown
     * here, so the first day starts from zero.
     */
    val dayRunningBalances: Map<Long, Long> = emptyMap()
)

/**
 * Transactions list: search + type/category/account/amount filters, sorting,
 * grouped-by-date display (grouping happens in the screen) and a
 * load-more button instead of loading thousands of rows at once.
 *
 * Transfer legs are de-duplicated for display: one transfer is stored as
 * two legs (see TransactionRepository.transfer), so only the out-leg
 * (toAccountId != null) is shown; the in-leg is hidden to avoid showing
 * the same transfer twice with the same amount.
 */
class TransactionsViewModel(
    private val transactionRepository: TransactionRepository,
    accountRepository: AccountRepository,
    categoryRepository: CategoryRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    val query = MutableStateFlow("")
    val typeFilter = MutableStateFlow<String?>(null) // INCOME / EXPENSE / TRANSFER
    val categoryFilter = MutableStateFlow<Long?>(null)
    val accountFilter = MutableStateFlow<Long?>(null)
    val minAmountText = MutableStateFlow("")
    val maxAmountText = MutableStateFlow("")
    val sort = MutableStateFlow(TransactionSort.NEWEST)
    val visibleLimit = MutableStateFlow(50)
    val showDeleted = MutableStateFlow(false)

    private val allTransactions: StateFlow<List<Transaction>> =
        transactionRepository.getAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Array form of combine (same as AnalyticsViewModel): the typed
    // 13-parameter combine overload does not resolve here, so the values
    // arrive as Array<Any?> and are cast back in order.
    val uiState: StateFlow<TransactionsUiState> = combine(
        allTransactions,
        query,
        typeFilter,
        categoryFilter,
        accountFilter,
        minAmountText,
        maxAmountText,
        sort,
        visibleLimit,
        accountRepository.getAll(),
        categoryRepository.getAll(),
        settingsRepository.currencyCode,
        transactionRepository.getDeleted()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val all = values[0] as List<Transaction>
        val qRaw = values[1] as String
        val type = values[2] as String?
        val categoryId = values[3] as Long?
        val accountId = values[4] as Long?
        val minText = values[5] as String
        val maxText = values[6] as String
        val sortBy = values[7] as TransactionSort
        val limit = values[8] as Int
        val accounts = values[9] as List<Account>
        val categories = values[10] as List<Category>
        val currencyCode = values[11] as String
        val deleted = values[12] as List<Transaction>
        val q = qRaw.trim().lowercase()
        val minMinor = minText.toDoubleOrNull()?.let { (it * 100).toLong() }
        val maxMinor = maxText.toDoubleOrNull()?.let { (it * 100).toLong() }

        var filtered = dedupeTransferLegs(all)
        if (q.isNotEmpty()) {
            filtered = filtered.filter {
                it.title.lowercase().contains(q) ||
                    it.description.lowercase().contains(q) ||
                    it.merchant.lowercase().contains(q)
            }
        }
        if (type != null) filtered = filtered.filter { it.type == type }
        if (categoryId != null) filtered = filtered.filter { it.categoryId == categoryId }
        if (accountId != null) {
            filtered = filtered.filter { it.accountId == accountId || it.toAccountId == accountId }
        }
        if (minMinor != null) filtered = filtered.filter { it.amountMinor >= minMinor }
        if (maxMinor != null) filtered = filtered.filter { it.amountMinor <= maxMinor }
        filtered = when (sortBy) {
            TransactionSort.NEWEST -> filtered.sortedByDescending { it.dateEpochMillis }
            TransactionSort.OLDEST -> filtered.sortedBy { it.dateEpochMillis }
            TransactionSort.HIGHEST -> filtered.sortedByDescending { it.amountMinor }
            TransactionSort.LOWEST -> filtered.sortedBy { it.amountMinor }
        }
        TransactionsUiState(
            transactions = filtered.take(limit),
            visibleCount = minOf(limit, filtered.size),
            hasMore = filtered.size > limit,
            accounts = accounts,
            categories = categories,
            currencySymbol = Currency.fromCode(currencyCode).symbol,
            deleted = deleted,
            dayRunningBalances = computeDayRunningBalances(filtered)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionsUiState())

    fun loadMore() {
        visibleLimit.value = visibleLimit.value + 50
    }

    fun clearFilters() {
        query.value = ""
        typeFilter.value = null
        categoryFilter.value = null
        accountFilter.value = null
        minAmountText.value = ""
        maxAmountText.value = ""
        sort.value = TransactionSort.NEWEST
    }

    fun restoreDeleted(id: Long) {
        viewModelScope.launch { transactionRepository.restore(id) }
    }

    fun purgeDeleted(id: Long) {
        viewModelScope.launch { transactionRepository.purgeOne(id) }
    }

    fun purgeAllDeleted() {
        viewModelScope.launch { transactionRepository.purgeDeleted() }
    }

    companion object {
        /** Signed movement of one transaction for running-balance math. */
        fun signedAmountMinor(tx: Transaction): Long = when (tx.type) {
            "INCOME" -> tx.amountMinor
            "EXPENSE" -> -tx.amountMinor
            else -> 0L // TRANSFER: money moves between the user's own accounts.
        }

        /**
         * Cumulative net (income − expense) after each calendar day, keyed
         * by [DateUtils.startOfDay]. Days are walked oldest first, so the
         * value for a day already includes that whole day's transactions.
         * Pure function — unit-tested in TransactionsRunningBalanceTest.
         */
        fun computeDayRunningBalances(transactions: List<Transaction>): Map<Long, Long> {
            if (transactions.isEmpty()) return emptyMap()
            val byDay = transactions
                .groupBy { com.rakibul.hisabflow.util.DateUtils.startOfDay(it.dateEpochMillis) }
                .toSortedMap()
            val result = LinkedHashMap<Long, Long>()
            var running = 0L
            for ((day, dayTxs) in byDay) {
                running += dayTxs.sumOf { signedAmountMinor(it) }
                result[day] = running
            }
            return result
        }

        /** Keep one row per transfer: prefer the out-leg (toAccountId != null). */
        fun dedupeTransferLegs(all: List<Transaction>): List<Transaction> {
            val transfers = all.filter { it.type == "TRANSFER" }
            if (transfers.isEmpty()) return all
            val keepIds = transfers
                .groupBy { Triple(it.amountMinor, it.dateEpochMillis, it.title) }
                .values
                .map { group -> group.firstOrNull { it.toAccountId != null } ?: group.first() }
                .map { it.id }
                .toSet()
            return all.filter { it.type != "TRANSFER" || it.id in keepIds }
        }
    }
}
