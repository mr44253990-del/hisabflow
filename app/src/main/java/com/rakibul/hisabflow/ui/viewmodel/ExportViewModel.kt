package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.Category
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.BudgetRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.GoalRepository
import com.rakibul.hisabflow.data.repository.NoteRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.domain.FinanceCalculator
import com.rakibul.hisabflow.util.CsvExporter
import com.rakibul.hisabflow.util.Currency
import com.rakibul.hisabflow.util.DateUtils
import com.rakibul.hisabflow.util.PdfStyle
import com.rakibul.hisabflow.util.ReportFilter
import com.rakibul.hisabflow.util.ReportFilterTx
import com.rakibul.hisabflow.util.ReportSection
import com.rakibul.hisabflow.util.ReportTemplate
import com.rakibul.hisabflow.util.matches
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
 *
 * The v1.2 fields ([monthlyTrend], [monthPages], [budgetRows], [goalRows],
 * [noteRows]) power the customizable multi-page report: each month in
 * [monthPages] gets its own PDF page run, and the trend / budgets / goals /
 * notes sections render from these lists — never from fake data. When the
 * optional repositories below are null (the factory does not pass them yet),
 * the budget / goal / note lists stay empty and those sections honestly
 * report that there is nothing in the period.
 */
data class ShareReportData(
    val title: String,
    val periodLabel: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val savingsMinor: Long,
    val categoryBreakdown: List<Pair<String, Long>>,
    val topTransactions: List<com.rakibul.hisabflow.util.ReportTransactionRow>,
    val monthlyTrend: List<MonthlyTrendPoint> = emptyList(),
    val monthPages: List<MonthReportData> = emptyList(),
    val budgetRows: List<ReportBudgetRow> = emptyList(),
    val goalRows: List<ReportGoalRow> = emptyList(),
    val noteRows: List<NoteRow> = emptyList()
)

/** One month of the monthly-trend chart (mirrors the Analytics screen). */
data class MonthlyTrendPoint(
    val monthKey: String,
    val monthLabel: String,
    val incomeMinor: Long,
    val expenseMinor: Long
)

/** One category slice with its real category colour (for PDF bars). */
data class CategoryBreakdownRow(
    val name: String,
    val amountMinor: Long,
    val colorArgb: Int
)

/** Everything one month's PDF page run needs. */
data class MonthReportData(
    val monthKey: String,
    val monthLabel: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val savingsMinor: Long,
    val categoryBreakdown: List<CategoryBreakdownRow>,
    /** All transactions of the month, newest first. */
    val transactions: List<com.rakibul.hisabflow.util.ReportTransactionRow>
)

/** One budget in scope: limit vs what was actually spent. */
data class ReportBudgetRow(
    val categoryName: String,
    val monthKey: String,
    val limitMinor: Long,
    val spentMinor: Long,
    val colorArgb: Int
)

/** One savings goal: target vs saved so far. */
data class ReportGoalRow(
    val name: String,
    val targetMinor: Long,
    val savedMinor: Long,
    val colorArgb: Int
)

/** One financial note inside the report period. */
data class NoteRow(
    val dateLabel: String,
    val title: String,
    val body: String,
    val amountMinor: Long?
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
    private val settingsRepository: SettingsRepository,
    // Optional: the factory (owned by the coordinator) does not pass these
    // yet, so they default to null and the budgets / goals / notes sections
    // honestly stay empty until the coordinator wires them in. Passing them
    // needs no change here — only the factory call site.
    private val budgetRepository: BudgetRepository? = null,
    private val goalRepository: GoalRepository? = null,
    private val noteRepository: NoteRepository? = null
) : ViewModel() {

    val uiState: StateFlow<ExportUiState> = combine(
        accountRepository.getActive(),
        settingsRepository.currencyCode
    ) { accounts, code ->
        ExportUiState(accounts = accounts, currencySymbol = Currency.fromCode(code).symbol)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExportUiState())

    /** All categories, for the report-template filter picker. */
    val categories: StateFlow<List<Category>> = categoryRepository.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Default share/export template (sections, order, filters), persisted
     * in DataStore by SettingsRepository. The Share dialog and the Export
     * screen read this when building a report.
     */
    val reportTemplate: StateFlow<ReportTemplate> = settingsRepository.reportTemplate
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportTemplate.DEFAULT)

    /** Persists [template] as the default template. */
    fun updateTemplate(template: ReportTemplate) {
        viewModelScope.launch { settingsRepository.saveReportTemplate(template) }
    }

    fun moveTemplateSectionUp(section: ReportSection) {
        val current = reportTemplate.value
        updateTemplate(
            current.copy(sections = ReportTemplate.moveSectionUp(current.sections, section))
        )
    }

    fun moveTemplateSectionDown(section: ReportSection) {
        val current = reportTemplate.value
        updateTemplate(
            current.copy(sections = ReportTemplate.moveSectionDown(current.sections, section))
        )
    }

    fun toggleTemplateSection(section: ReportSection) {
        val current = reportTemplate.value
        updateTemplate(
            current.copy(sections = ReportTemplate.toggleSection(current.sections, section))
        )
    }

    fun updateTemplateFilter(filter: ReportFilter) {
        updateTemplate(reportTemplate.value.copy(filter = filter))
    }

    /** Persists [style] as the template's PDF/text style (sections and filters kept). */
    fun updateTemplateStyle(style: PdfStyle) {
        updateTemplate(reportTemplate.value.copy(pdfStyle = style))
    }

    fun resetTemplate() {
        updateTemplate(ReportTemplate.DEFAULT)
    }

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
     *
     * The report template's [ReportFilter] is applied on top of the range:
     * account, category, type, date range and amount range all narrow the
     * same transaction list, so the PDF, the text report and the numbers
     * always agree. Monthly trend and per-month pages are computed from
     * that same filtered list; budgets, goals and notes come from their
     * repositories when the factory passes them, and stay empty otherwise.
     */
    suspend fun loadShareReportData(
        range: ExportRange,
        customStart: Long?,
        customEnd: Long?,
        template: ReportTemplate = reportTemplate.value
    ): ShareReportData {
        val now = System.currentTimeMillis()
        val filter = template.filter
        val rawList = filteredTransactions(range, customStart, customEnd, null, null)
        val list = rawList.filter { tx ->
            filter.matches(
                ReportFilterTx(
                    accountId = tx.accountId,
                    toAccountId = tx.toAccountId,
                    categoryId = tx.categoryId,
                    type = tx.type,
                    amountMinor = tx.amountMinor,
                    dateEpochMillis = tx.dateEpochMillis
                )
            )
        }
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
        // Monthly trend + per-month pages, from the same filtered list.
        val monthLabelFormat = SimpleDateFormat("MMMM yyyy", Locale.US)
        val byMonth = list.groupBy { DateUtils.monthKey(it.dateEpochMillis) }
            .toSortedMap()
        val monthlyTrend = byMonth.map { (key, txs) ->
            MonthlyTrendPoint(
                monthKey = key,
                monthLabel = monthLabelOf(key, monthLabelFormat),
                incomeMinor = txs.filter { it.type == "INCOME" }.sumOf { it.amountMinor },
                expenseMinor = txs.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor }
            )
        }
        val monthPages = byMonth.map { (key, txs) ->
            val monthIncome = txs.filter { it.type == "INCOME" }.sumOf { it.amountMinor }
            val monthExpense = txs.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor }
            MonthReportData(
                monthKey = key,
                monthLabel = monthLabelOf(key, monthLabelFormat),
                incomeMinor = monthIncome,
                expenseMinor = monthExpense,
                savingsMinor = FinanceCalculator.netSavings(monthIncome, monthExpense),
                categoryBreakdown = coloredBreakdown(txs, categories),
                transactions = txs.sortedByDescending { it.dateEpochMillis }.map { tx ->
                    com.rakibul.hisabflow.util.ReportTransactionRow(
                        dateLabel = dateFormat.format(Date(tx.dateEpochMillis)),
                        title = tx.title,
                        amountMinor = tx.amountMinor,
                        type = tx.type
                    )
                }
            )
        }
        // Budgets / goals / notes: real Room data when the repositories are
        // available, empty (honestly reported as empty) when they are not.
        val scopeStart = when (range) {
            ExportRange.THIS_MONTH -> DateUtils.startOfMonth(now)
            ExportRange.THIS_YEAR -> DateUtils.startOfYear(now)
            ExportRange.ALL_TIME -> 0L
            ExportRange.CUSTOM -> customStart ?: 0L
        }
        val scopeEnd = when (range) {
            ExportRange.THIS_MONTH -> DateUtils.endOfMonth(now)
            ExportRange.THIS_YEAR, ExportRange.ALL_TIME -> now
            ExportRange.CUSTOM -> customEnd ?: now
        }
        val budgetRows = loadBudgetRows(byMonth.keys, list, categories)
        val goalRows = loadGoalRows()
        val noteRows = loadNoteRows(scopeStart, scopeEnd, dateFormat)
        return ShareReportData(
            title = "HisabFlow Report",
            periodLabel = periodLabel,
            incomeMinor = income,
            expenseMinor = expense,
            savingsMinor = FinanceCalculator.netSavings(income, expense),
            categoryBreakdown = breakdown,
            topTransactions = top,
            monthlyTrend = monthlyTrend,
            monthPages = monthPages,
            budgetRows = budgetRows,
            goalRows = goalRows,
            noteRows = noteRows
        )
    }

    /** "2026-11" -> "November 2026" (falls back to the key itself). */
    private fun monthLabelOf(monthKey: String, format: SimpleDateFormat): String {
        return runCatching {
            val parts = monthKey.split("-")
            val cal = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.YEAR, parts[0].toInt())
                set(java.util.Calendar.MONTH, parts[1].toInt() - 1)
                set(java.util.Calendar.DAY_OF_MONTH, 1)
            }
            format.format(cal.time)
        }.getOrDefault(monthKey)
    }

    /** Expense breakdown of [txs] with each category's real colour. */
    private fun coloredBreakdown(
        txs: List<Transaction>,
        categories: Map<Long, Category>
    ): List<CategoryBreakdownRow> {
        val grouped = txs.filter { it.type == "EXPENSE" }
            .groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
            .entries.sortedByDescending { it.value }
        val top = grouped.take(8).map { (categoryId, amount) ->
            val category = categories[categoryId]
            CategoryBreakdownRow(
                name = category?.name ?: "Uncategorized",
                amountMinor = amount,
                colorArgb = category?.colorArgb ?: 0xFF9E9E9E.toInt()
            )
        }
        val rest = grouped.drop(8).sumOf { it.value }
        return if (rest > 0) {
            top + CategoryBreakdownRow("Other", rest, 0xFF9E9E9E.toInt())
        } else {
            top
        }
    }

    private suspend fun loadBudgetRows(
        monthKeys: Set<String>,
        filteredTxs: List<Transaction>,
        categories: Map<Long, Category>
    ): List<ReportBudgetRow> {
        val repo = budgetRepository ?: return emptyList()
        val budgets = repo.getAll().first().filter { it.monthKey in monthKeys }
        return budgets.map { budget ->
            val spent = filteredTxs
                .filter {
                    it.type == "EXPENSE" && it.categoryId == budget.categoryId &&
                        DateUtils.monthKey(it.dateEpochMillis) == budget.monthKey
                }.sumOf { it.amountMinor }
            val category = categories[budget.categoryId]
            ReportBudgetRow(
                categoryName = category?.name ?: "Uncategorized",
                monthKey = budget.monthKey,
                limitMinor = budget.limitMinor,
                spentMinor = spent,
                colorArgb = category?.colorArgb ?: 0xFF9E9E9E.toInt()
            )
        }.sortedWith(compareBy({ it.monthKey }, { it.categoryName })).take(20)
    }

    private suspend fun loadGoalRows(): List<ReportGoalRow> {
        val repo = goalRepository ?: return emptyList()
        return repo.getAllGoals().first().take(20).map { goal ->
            ReportGoalRow(
                name = goal.name,
                targetMinor = goal.targetMinor,
                savedMinor = repo.sumContributions(goal.id).first(),
                colorArgb = goal.colorArgb
            )
        }
    }

    private suspend fun loadNoteRows(
        start: Long,
        end: Long,
        dateFormat: SimpleDateFormat
    ): List<NoteRow> {
        val repo = noteRepository ?: return emptyList()
        return repo.getByDateRange(start, end).first()
            .filter { !it.archived }
            .sortedByDescending { it.dateEpochMillis }
            .take(20)
            .map { note ->
                NoteRow(
                    dateLabel = dateFormat.format(Date(note.dateEpochMillis)),
                    title = note.title,
                    body = note.body,
                    amountMinor = note.amountMinor
                )
            }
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
