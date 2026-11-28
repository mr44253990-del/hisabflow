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
import com.rakibul.hisabflow.domain.FinanceCalculator
import com.rakibul.hisabflow.util.CsvExporter
import com.rakibul.hisabflow.util.Currency
import com.rakibul.hisabflow.util.DateUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExportRange { THIS_MONTH, THIS_YEAR, ALL_TIME, CUSTOM }

/**
 * Aggregated numbers for a shareable report (PDF / formatted text).
 * All money is Long minor units. Category breakdown covers EXPENSE only,
 * largest first; top transactions are the largest in the period, any type.
 */
data class ShareReportData(
    val title: String,
    val periodLabel: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val savingsMinor: Long,
    val categoryBreakdown: List<Pair<String, Long>>,
    val topTransactions: List<com.rakibul.hisabflow.util.ReportTransactionRow>
)

data class ExportUiState(
    val accounts: List<Account> = emptyList(),
    val currencySymbol: String = "৳",
    val lastMessage: String? = null
)

/** Export screen: builds CSV / Excel-compatible CSV / HTML reports from Room. */
class ExportViewModel(
    private val transactionRepository: TransactionRepository,
    accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    val uiState: StateFlow<ExportUiState> = combine(
        accountRepository.getActive(),
        settingsRepository.currencyCode
    ) { accounts, code ->
        ExportUiState(accounts = accounts, currencySymbol = Currency.fromCode(code).symbol)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExportUiState())

    private val _lastMessageFlow = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val lastMessage: StateFlow<String?> get() = _lastMessageFlow

    fun clearMessage() {
        _lastMessageFlow.value = null
    }

    private fun setMessage(text: String) {
        _lastMessageFlow.value = text
    }

    private suspend fun filteredTransactions(
        range: ExportRange,
        customStart: Long?,
        customEnd: Long?,
        accountId: Long?,
        type: String?
    ): List<Transaction> {
        val now = System.currentTimeMillis()
        val (start, end) = when (range) {
            ExportRange.THIS_MONTH -> DateUtils.startOfMonth(now) to DateUtils.endOfMonth(now)
            ExportRange.THIS_YEAR -> DateUtils.startOfYear(now) to now
            ExportRange.ALL_TIME -> 0L to Long.MAX_VALUE
            ExportRange.CUSTOM -> (customStart ?: 0L) to (customEnd ?: now)
        }
        var list = transactionRepository.getByDateRange(start, end).first()
        if (accountId != null) list = list.filter { it.accountId == accountId }
        if (type != null) list = list.filter { it.type == type }
        return list
    }

    private suspend fun lookups(): Pair<Map<Long, Account>, Map<Long, Category>> {
        val accounts = uiState.value.accounts.associateBy { it.id }
        val categories = categoryRepository.getAll().first().associateBy { it.id }
        return accounts to categories
    }

    /**
     * Loads the aggregated numbers for a shareable report, for the scope the
     * user picked in ShareScopeDialog. Reuses the existing
     * [filteredTransactions] path and [FinanceCalculator] — no parallel data
     * path. [range] is the Export screen's range; for a share dialog the
     * THIS_YEAR choice is treated as all-time (the dialog offers month /
     * all-time / custom only).
     */
    suspend fun loadShareReportData(
        range: ExportRange,
        customStart: Long?,
        customEnd: Long?
    ): ShareReportData {
        val now = System.currentTimeMillis()
        val list = filteredTransactions(range, customStart, customEnd, null, null)
        val (_, categories) = lookups()
        val income = list.filter { it.type == "INCOME" }.sumOf { it.amountMinor }
        val expense = list.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor }
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val grouped = list.filter { it.type == "EXPENSE" }
            .groupBy { categories[it.categoryId]?.name ?: "Uncategorized" }
            .mapValues { (_, txs) -> txs.sumOf { it.amountMinor } }
            .entries.sortedByDescending { it.value }
        val breakdown = if (grouped.size > 8) {
            grouped.take(8).map { it.key to it.value } +
                ("Other" to grouped.drop(8).sumOf { it.value })
        } else {
            grouped.map { it.key to it.value }
        }
        val top = list.sortedByDescending { it.amountMinor }.take(10).map { tx ->
            com.rakibul.hisabflow.util.ReportTransactionRow(
                dateLabel = dateFormat.format(Date(tx.dateEpochMillis)),
                title = tx.title,
                amountMinor = tx.amountMinor,
                type = tx.type
            )
        }
        val periodLabel = when (range) {
            ExportRange.THIS_MONTH ->
                SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(now))
            ExportRange.ALL_TIME, ExportRange.THIS_YEAR -> "All time"
            ExportRange.CUSTOM -> {
                val fmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
                "${fmt.format(Date(customStart ?: 0L))} - ${fmt.format(Date(customEnd ?: now))}"
            }
        }
        return ShareReportData(
            title = "HisabFlow Report",
            periodLabel = periodLabel,
            incomeMinor = income,
            expenseMinor = expense,
            savingsMinor = FinanceCalculator.netSavings(income, expense),
            categoryBreakdown = breakdown,
            topTransactions = top
        )
    }

    /** Builds the transactions CSV for the chosen filters. Returns (fileName, content). */
    suspend fun buildTransactionsCsv(
        range: ExportRange,
        customStart: Long?,
        customEnd: Long?,
        accountId: Long?,
        type: String?
    ): Pair<String, String> {
        val list = filteredTransactions(range, customStart, customEnd, accountId, type)
        val (accounts, categories) = lookups()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        val name = "hisabflow-transactions-$stamp.csv"
        return name to CsvExporter.transactionsToCsv(list, accounts, categories)
    }

    /** Monthly totals for the current year, one row per month. */
    suspend fun buildMonthlyReportCsv(): Pair<String, String> {
        val now = System.currentTimeMillis()
        val yearStart = DateUtils.startOfYear(now)
        val all = transactionRepository.getByDateRange(yearStart, now).first()
        val months = (1..12).map { month ->
            val key = "%04d-%02d".format(
                java.util.Calendar.getInstance().apply { timeInMillis = now }
                    .get(java.util.Calendar.YEAR), month
            )
            val inMonth = all.filter { DateUtils.monthKey(it.dateEpochMillis) == key }
            CsvExporter.MonthlyTotal(
                monthKey = key,
                incomeMinor = inMonth.filter { it.type == "INCOME" }.sumOf { it.amountMinor },
                expenseMinor = inMonth.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor }
            )
        }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        return "hisabflow-monthly-report-$stamp.csv" to CsvExporter.monthlyReportCsv(months)
    }

    /** Yearly totals: one row per year present in the data. */
    suspend fun buildYearlyReportCsv(): Pair<String, String> {
        val all = transactionRepository.getAll().first()
        val byYear = all.groupBy {
            java.util.Calendar.getInstance().apply { timeInMillis = it.dateEpochMillis }
                .get(java.util.Calendar.YEAR)
        }.toSortedMap()
        val months = byYear.map { (year, list) ->
            CsvExporter.MonthlyTotal(
                monthKey = year.toString(),
                incomeMinor = list.filter { it.type == "INCOME" }.sumOf { it.amountMinor },
                expenseMinor = list.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor }
            )
        }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        return "hisabflow-yearly-report-$stamp.csv" to CsvExporter.monthlyReportCsv(months)
    }

    /**
     * Printable HTML report (open in a browser, Print -> Save as PDF).
     * This is an HTML file, honestly labelled — HisabFlow has no PDF library.
     */
    suspend fun buildHtmlReport(
        range: ExportRange,
        customStart: Long?,
        customEnd: Long?,
        accountId: Long?,
        type: String?
    ): Pair<String, String> {
        val list = filteredTransactions(range, customStart, customEnd, accountId, type)
        val (accounts, _) = lookups()
        val symbol = uiState.value.currencySymbol
        val generatedAt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date())
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        val html = CsvExporter.reportToHtml(
            title = "HisabFlow Transactions Report",
            generatedAt = generatedAt,
            currencySymbol = symbol,
            totalIncomeMinor = FinanceCalculator.totalBalance(
                list.filter { it.type == "INCOME" }.map { it.amountMinor }
            ),
            totalExpenseMinor = FinanceCalculator.totalBalance(
                list.filter { it.type == "EXPENSE" }.map { it.amountMinor }
            ),
            transactions = list,
            accountsById = accounts
        )
        return "hisabflow-report-$stamp.html" to html
    }

    fun onExportSaved(fileName: String) {
        viewModelScope.launch {
            setMessage("Saved: $fileName")
        }
    }
}
