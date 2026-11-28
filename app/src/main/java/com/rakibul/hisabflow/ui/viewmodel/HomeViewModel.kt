package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.AppSettings
import com.rakibul.hisabflow.data.database.entity.Budget
import com.rakibul.hisabflow.data.database.entity.Category
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.BudgetRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.domain.FinanceCalculator
import com.rakibul.hisabflow.util.Currency
import com.rakibul.hisabflow.util.DateUtils
import com.rakibul.hisabflow.util.computeInsights
import com.rakibul.hisabflow.util.daysElapsedInMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val totalBalance: Long = 0L,
    val monthIncome: Long = 0L,
    val monthExpense: Long = 0L,
    val todayExpense: Long = 0L,
    val savingsRate: Double = 0.0,
    val recentTransactions: List<Transaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val currencySymbol: String = "৳",
    val hasData: Boolean = false,
    /** Dashboard sections the user chose to show (Settings screen). */
    val visibleSections: Set<String> = setOf("monthSummary", "accounts", "recent"),
    // --- Smart Insights (computed by util.computeInsights from real Room data) ---
    /** Name of the category with the most expense this month, null when none. */
    val topCategoryName: String? = null,
    val topCategoryAmountMinor: Long = 0L,
    /** Average daily spend so far this month (minor units). */
    val dailyAverageSpendMinor: Long = 0L,
    val daysElapsedThisMonth: Int = 1,
    /** Month-vs-last-month change as a fraction, e.g. 0.25 = +25%; null when last month was 0. */
    val incomeChangePct: Double? = null,
    val expenseChangePct: Double? = null,
    /** Formatted budget alerts (>= 80% used), e.g. "Food: 85% of budget used — ৳… of ৳…". */
    val budgetAlerts: List<String> = emptyList(),
    /** Projected total spend for the whole month (minor units). */
    val projectedMonthSpendMinor: Long = 0L
)

class HomeViewModel(
    transactionRepository: TransactionRepository,
    accountRepository: AccountRepository,
    settingsRepository: SettingsRepository,
    /**
     * Optional: only used for budget alerts and category names.
     * Defaults to null so the existing 3-arg factory call keeps working;
     * pass the real repositories to enable those two insights.
     */
    budgetRepository: BudgetRepository? = null,
    categoryRepository: CategoryRepository? = null
) : ViewModel() {

    private val now = System.currentTimeMillis()
    private val monthStart = DateUtils.startOfMonth(now)
    private val monthEnd = DateUtils.endOfMonth(now)
    private val dayStart = DateUtils.startOfDay(now)
    private val dayEnd = DateUtils.endOfDay(now)
    private val lastMonthEnd = monthStart - 1L
    private val lastMonthStart = DateUtils.startOfMonth(lastMonthEnd)
    private val daysElapsedThisMonth: Int = daysElapsedInMonth(monthStart, now)

    private val monthIncome: Flow<Long> =
        transactionRepository.sumByTypeAndRange("INCOME", monthStart, monthEnd)
    private val monthExpense: Flow<Long> =
        transactionRepository.sumByTypeAndRange("EXPENSE", monthStart, monthEnd)
    private val totalIncome: Flow<Long> =
        transactionRepository.sumByTypeAndRange("INCOME", 0L, Long.MAX_VALUE)
    private val totalExpense: Flow<Long> =
        transactionRepository.sumByTypeAndRange("EXPENSE", 0L, Long.MAX_VALUE)
    private val todayExpense: Flow<Long> =
        transactionRepository.sumByTypeAndRange("EXPENSE", dayStart, dayEnd)
    private val lastMonthIncome: Flow<Long> =
        transactionRepository.sumByTypeAndRange("INCOME", lastMonthStart, lastMonthEnd)
    private val lastMonthExpense: Flow<Long> =
        transactionRepository.sumByTypeAndRange("EXPENSE", lastMonthStart, lastMonthEnd)
    private val recent: Flow<List<Transaction>> =
        transactionRepository.getAll().map { it.take(10) }
    private val allTransactions: Flow<List<Transaction>> = transactionRepository.getAll()
    private val accounts: Flow<List<Account>> = accountRepository.getActive()
    private val categories = categoryRepository?.getAll() ?: flowOf(emptyList())
    private val monthBudgets = budgetRepository?.getByMonth(DateUtils.monthKey(now))
        ?: flowOf(emptyList())

    private data class MoneyTotals(
        val monthIncome: Long,
        val monthExpense: Long,
        val totalIncome: Long,
        val totalExpense: Long,
        val todayExpense: Long
    )

    private val moneyTotals: Flow<MoneyTotals> = combine(
        monthIncome, monthExpense, totalIncome, totalExpense, todayExpense
    ) { income, expense, allIncome, allExpense, today ->
        MoneyTotals(income, expense, allIncome, allExpense, today)
    }

    private val lastMonthTotals: Flow<Pair<Long, Long>> = combine(
        lastMonthIncome, lastMonthExpense
    ) { income, expense -> income to expense }

    // NOTE: the typed 9-flow combine(...) overload does not resolve on this
    // toolchain (same as the 13-flow case in AnalyticsViewModel), so the
    // vararg + values-array form is used, with explicit casts.
    val uiState: StateFlow<HomeUiState> = combine(
        moneyTotals,
        recent,
        accounts,
        settingsRepository.currencyCode,
        settingsRepository.appSettings,
        lastMonthTotals,
        allTransactions,
        categories,
        monthBudgets
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val totals = values[0] as MoneyTotals
        val recentList = values[1] as List<Transaction>
        val accountList = values[2] as List<Account>
        val currencyCode = values[3] as String
        val appSettings = values[4] as AppSettings?
        val lastMonth = values[5] as Pair<Long, Long>
        val allTx = values[6] as List<Transaction>
        val categoryList = values[7] as List<Category>
        val budgetList = values[8] as List<Budget>
        // Total balance = sum of opening balances + all-time income - expense.
        // Transfer legs net to zero across accounts, so they are excluded here.
        val opening = accountList.sumOf { it.openingBalanceMinor }
        val total = FinanceCalculator.accountBalance(
            opening = opening,
            income = totals.totalIncome,
            expense = totals.totalExpense,
            inTransfers = 0L,
            outTransfers = 0L
        )
        // --- Smart Insights: one shared pure function over the Room lists ---
        val currencySymbol = Currency.fromCode(currencyCode).symbol
        val monthTransactions = allTx.filter { it.dateEpochMillis in monthStart..monthEnd }
        val insights = computeInsights(
            monthTransactions = monthTransactions,
            previousMonthIncomeMinor = lastMonth.first,
            previousMonthExpenseMinor = lastMonth.second,
            categories = categoryList,
            budgets = budgetList,
            nowMillis = now,
            monthStartMillis = monthStart,
            currencySymbol = currencySymbol
        )
        HomeUiState(
            totalBalance = total,
            monthIncome = totals.monthIncome,
            monthExpense = totals.monthExpense,
            todayExpense = totals.todayExpense,
            savingsRate = FinanceCalculator.savingsRate(totals.monthIncome, totals.monthExpense),
            recentTransactions = recentList,
            accounts = accountList,
            currencySymbol = currencySymbol,
            hasData = recentList.isNotEmpty() || accountList.any { it.openingBalanceMinor != 0L },
            visibleSections = dashboardSectionsFromCsv(
                appSettings?.dashboardSectionsCsv ?: ""
            ),
            topCategoryName = insights.topCategoryName,
            topCategoryAmountMinor = insights.topCategoryAmountMinor,
            dailyAverageSpendMinor = insights.dailyAverageSpendMinor,
            daysElapsedThisMonth = daysElapsedThisMonth,
            // computeInsights returns percents (0..100); state keeps fractions.
            incomeChangePct = insights.monthIncomeChangePercent?.div(100.0),
            expenseChangePct = insights.monthExpenseChangePercent?.div(100.0),
            budgetAlerts = insights.budgetAlerts,
            projectedMonthSpendMinor = insights.projectedMonthSpendMinor
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}
