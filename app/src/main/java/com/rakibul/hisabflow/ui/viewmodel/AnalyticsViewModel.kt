package com.rakibul.hisabflow.ui.viewmodel

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.repository.BudgetRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.domain.FinanceCalculator
import com.rakibul.hisabflow.ui.components.BarEntry
import com.rakibul.hisabflow.ui.components.formatDate
import com.rakibul.hisabflow.ui.components.formatMonthYear
import com.rakibul.hisabflow.util.Currency
import com.rakibul.hisabflow.util.DateUtils
import com.rakibul.hisabflow.util.MerchantTotal
import com.rakibul.hisabflow.util.SmartInsights
import com.rakibul.hisabflow.util.WeekdaySpend
import com.rakibul.hisabflow.util.computeInsights
import com.rakibul.hisabflow.util.computeTopMerchants
import com.rakibul.hisabflow.util.computeWeekdaySpend
import com.rakibul.hisabflow.util.computeWeeklyTrend
import com.rakibul.hisabflow.util.daysElapsedInMonth
import com.rakibul.hisabflow.util.daysRemainingInMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar

data class CategorySliceUi(
    val categoryName: String,
    val valueMinor: Long,
    val percent: Double,
    val colorArgb: Int
)

data class AnalyticsUiState(
    val income: Long = 0L,
    val expense: Long = 0L,
    val netSavings: Long = 0L,
    val savingsRate: Double = 0.0,
    val avgDailyExpense: Long = 0L,
    val highestExpenseDayLabel: String? = null,
    val highestExpenseDayAmount: Long = 0L,
    val lowestExpenseDayLabel: String? = null,
    val lowestExpenseDayAmount: Long = 0L,
    val incomeChangePct: Double? = null,
    val expenseChangePct: Double? = null,
    val lastYearIncomeChangePct: Double? = null,
    val lastYearExpenseChangePct: Double? = null,
    val prevIncome: Long = 0L,
    val prevExpense: Long = 0L,
    val lastYearIncome: Long = 0L,
    val lastYearExpense: Long = 0L,
    val yearBars: List<BarEntry> = emptyList(),
    val yearLabel: String = "",
    val dailyIncome: Long = 0L,
    val dailyExpense: Long = 0L,
    val rangeIncome: Long = 0L,
    val rangeExpense: Long = 0L,
    val rangeNet: Long = 0L,
    val expenseSlices: List<CategorySliceUi> = emptyList(),
    val incomeSlices: List<CategorySliceUi> = emptyList(),
    val currencySymbol: String = "৳",
    val monthLabel: String = "",
    val dayLabel: String = "",
    val rangeStartLabel: String = "",
    val rangeEndLabel: String = "",
    /** Smart insights for the selected month (see util/Insights.kt). */
    val insights: SmartInsights = SmartInsights(
        topCategoryName = null,
        topCategoryAmountMinor = 0L,
        dailyAverageSpendMinor = 0L,
        savingsRatePercent = 0.0,
        monthIncomeChangePercent = null,
        monthExpenseChangePercent = null,
        bestDayMillis = null,
        bestDayAmountMinor = 0L,
        worstDayMillis = null,
        worstDayAmountMinor = 0L,
        budgetAlerts = emptyList(),
        projectedMonthSpendMinor = 0L
    ),
    /** Last 7 days (oldest first), income vs expense — for WeeklyBarChart. */
    val weeklyBars: List<BarEntry> = emptyList(),
    /** Expense per weekday Mon..Sun for the selected month. */
    val weekdaySpend: List<WeekdaySpend> = emptyList(),
    /** Top 5 merchants/shops by expense in the selected month. */
    val topMerchants: List<MerchantTotal> = emptyList(),
    val daysElapsedInMonth: Int = 0,
    val daysRemainingInMonth: Int = 0
)

class AnalyticsViewModel(
    private val transactionRepository: TransactionRepository,
    categoryRepository: CategoryRepository,
    settingsRepository: SettingsRepository,
    /**
     * Optional: budget alerts in [SmartInsights] only appear when a
     * BudgetRepository is supplied. Kept nullable with a default so the
     * existing AppViewModelFactory call (3 args) keeps compiling without
     * any change; pass the repository to enable budget alerts.
     */
    private val budgetRepository: BudgetRepository? = null
) : ViewModel() {

    private val now = System.currentTimeMillis()
    val selectedMonth = MutableStateFlow(DateUtils.startOfMonth(now))
    val selectedDate = MutableStateFlow(DateUtils.startOfDay(now))
    val rangeStart = MutableStateFlow(DateUtils.startOfMonth(now))
    val rangeEnd = MutableStateFlow(DateUtils.endOfMonth(now))

    fun setMonth(millis: Long) { selectedMonth.value = DateUtils.startOfMonth(millis) }
    fun setDate(millis: Long) { selectedDate.value = DateUtils.startOfDay(millis) }
    fun setRange(start: Long, end: Long) {
        rangeStart.value = DateUtils.startOfDay(start)
        rangeEnd.value = DateUtils.endOfDay(end)
    }

    private fun shift(millis: Long, field: Int, amount: Int): Long =
        Calendar.getInstance().apply { timeInMillis = millis; add(field, amount) }.timeInMillis

    private val monthTx: Flow<List<Transaction>> = selectedMonth.flatMapLatest { month ->
        transactionRepository.getByDateRange(DateUtils.startOfMonth(month), DateUtils.endOfMonth(month))
    }
    private val monthIncome: Flow<Long> = selectedMonth.flatMapLatest { month ->
        transactionRepository.sumByTypeAndRange("INCOME", DateUtils.startOfMonth(month), DateUtils.endOfMonth(month))
    }
    private val monthExpense: Flow<Long> = selectedMonth.flatMapLatest { month ->
        transactionRepository.sumByTypeAndRange("EXPENSE", DateUtils.startOfMonth(month), DateUtils.endOfMonth(month))
    }
    private val prevIncome: Flow<Long> = selectedMonth.flatMapLatest { month ->
        val prev = shift(month, Calendar.MONTH, -1)
        transactionRepository.sumByTypeAndRange("INCOME", DateUtils.startOfMonth(prev), DateUtils.endOfMonth(prev))
    }
    private val prevExpense: Flow<Long> = selectedMonth.flatMapLatest { month ->
        val prev = shift(month, Calendar.MONTH, -1)
        transactionRepository.sumByTypeAndRange("EXPENSE", DateUtils.startOfMonth(prev), DateUtils.endOfMonth(prev))
    }
    private val lastYearIncome: Flow<Long> = selectedMonth.flatMapLatest { month ->
        val prev = shift(month, Calendar.YEAR, -1)
        transactionRepository.sumByTypeAndRange("INCOME", DateUtils.startOfMonth(prev), DateUtils.endOfMonth(prev))
    }
    private val lastYearExpense: Flow<Long> = selectedMonth.flatMapLatest { month ->
        val prev = shift(month, Calendar.YEAR, -1)
        transactionRepository.sumByTypeAndRange("EXPENSE", DateUtils.startOfMonth(prev), DateUtils.endOfMonth(prev))
    }
    private val dailyIncome: Flow<Long> = selectedDate.flatMapLatest { day ->
        transactionRepository.sumByTypeAndRange("INCOME", DateUtils.startOfDay(day), DateUtils.endOfDay(day))
    }
    private val dailyExpense: Flow<Long> = selectedDate.flatMapLatest { day ->
        transactionRepository.sumByTypeAndRange("EXPENSE", DateUtils.startOfDay(day), DateUtils.endOfDay(day))
    }
    private val rangeIncome: Flow<Long> = combine(rangeStart, rangeEnd) { s, e -> s to e }
        .flatMapLatest { (s, e) -> transactionRepository.sumByTypeAndRange("INCOME", s, e) }
    private val rangeExpense: Flow<Long> = combine(rangeStart, rangeEnd) { s, e -> s to e }
        .flatMapLatest { (s, e) -> transactionRepository.sumByTypeAndRange("EXPENSE", s, e) }

    /**
     * Last 7 days of transactions (independent of the selected month, so
     * the weekly trend stays correct when the window crosses a month
     * boundary). Uses only the existing getByDateRange DAO query.
     */
    private val recentTx: Flow<List<Transaction>> =
        transactionRepository.getByDateRange(
            DateUtils.startOfDay(now - 6 * 86_400_000L),
            DateUtils.endOfDay(now)
        )

    /**
     * This month's budgets for the budget alerts in SmartInsights.
     * Empty when no BudgetRepository was supplied (see constructor note)
     * — no DAO method is invented; BudgetRepository.getByMonth exists.
     */
    private val monthBudgets: Flow<List<com.rakibul.hisabflow.data.database.entity.Budget>> =
        selectedMonth.flatMapLatest { month ->
            budgetRepository?.getByMonth(DateUtils.monthKey(month)) ?: flowOf(emptyList())
        }

    /** 12 grouped bars (Jan..Dec) for the selected month's year, income vs expense. */
    private val yearBars: Flow<List<BarEntry>> = selectedMonth.flatMapLatest { month ->
        val yearStart = DateUtils.startOfYear(month)
        val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val flows = (0..11).flatMap { m ->
            val monthMillis = shift(yearStart, Calendar.MONTH, m)
            listOf(
                transactionRepository.sumByTypeAndRange("INCOME", DateUtils.startOfMonth(monthMillis), DateUtils.endOfMonth(monthMillis)),
                transactionRepository.sumByTypeAndRange("EXPENSE", DateUtils.startOfMonth(monthMillis), DateUtils.endOfMonth(monthMillis))
            )
        }
        combine(flows) { values ->
            (0..11).map { m ->
                BarEntry(monthNames[m], values[m * 2], values[m * 2 + 1])
            }
        }
    }

    private val categories = categoryRepository.getAll()

    private fun slicesFor(txList: List<Transaction>, type: String, categoryNames: Map<Long, String>, categoryColors: Map<Long, Int>): List<CategorySliceUi> {
        val grouped = txList.filter { it.type == type && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
        val total = grouped.values.sum().coerceAtLeast(1L)
        return grouped.entries
            .sortedByDescending { it.value }
            .map { (catId, value) ->
                CategorySliceUi(
                    categoryName = categoryNames[catId] ?: "Uncategorised",
                    valueMinor = value,
                    percent = value.toDouble() / total.toDouble(),
                    colorArgb = categoryColors[catId] ?: 0xFF7C5CFF.toInt()
                )
            }
    }

    val uiState: StateFlow<AnalyticsUiState> = combine(
        monthIncome, monthExpense, prevIncome, prevExpense, lastYearIncome, lastYearExpense,
        dailyIncome, dailyExpense, rangeIncome, rangeExpense, yearBars, monthTx, categories,
        selectedMonth, selectedDate, rangeStart, rangeEnd, settingsRepository.currencyCode,
        recentTx, monthBudgets
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val income = values[0] as Long
        val expense = values[1] as Long
        val prevInc = values[2] as Long
        val prevExp = values[3] as Long
        val lyInc = values[4] as Long
        val lyExp = values[5] as Long
        val dayInc = values[6] as Long
        val dayExp = values[7] as Long
        val rngInc = values[8] as Long
        val rngExp = values[9] as Long
        val bars = values[10] as List<BarEntry>
        val txList = values[11] as List<Transaction>
        val cats = values[12] as List<com.rakibul.hisabflow.data.database.entity.Category>
        val month = values[13] as Long
        val day = values[14] as Long
        val rngStart = values[15] as Long
        val rngEnd = values[16] as Long
        val currencyCode = values[17] as String
        val recentList = values[18] as List<Transaction>
        val budgets = values[19] as List<com.rakibul.hisabflow.data.database.entity.Budget>
        val currencySymbol = Currency.fromCode(currencyCode).symbol

        val daysInMonth = Calendar.getInstance().apply { timeInMillis = month }
            .getActualMaximum(Calendar.DAY_OF_MONTH)
        val byDay = txList.filter { it.type == "EXPENSE" }
            .groupBy { DateUtils.startOfDay(it.dateEpochMillis) }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
        val highest = byDay.maxByOrNull { it.value }
        val lowest = byDay.minByOrNull { it.value }
        val catNames = cats.associate { it.id to it.name }
        val catColors = cats.associate { it.id to it.colorArgb }
        // Smart insights + weekly/weekday/merchant analysis, all computed
        // from the lists already loaded above via the pure util/Insights.kt
        // functions (FinanceCalculator only, Long minor units).
        val weeklyTrend = computeWeeklyTrend(recentList, now)
        AnalyticsUiState(
            income = income,
            expense = expense,
            netSavings = FinanceCalculator.netSavings(income, expense),
            savingsRate = FinanceCalculator.savingsRate(income, expense),
            avgDailyExpense = FinanceCalculator.dailyAverage(expense, daysInMonth),
            highestExpenseDayLabel = highest?.let { formatDate(it.key) },
            highestExpenseDayAmount = highest?.value ?: 0L,
            lowestExpenseDayLabel = lowest?.let { formatDate(it.key) },
            lowestExpenseDayAmount = lowest?.value ?: 0L,
            incomeChangePct = FinanceCalculator.percentChange(income, prevInc),
            expenseChangePct = FinanceCalculator.percentChange(expense, prevExp),
            lastYearIncomeChangePct = FinanceCalculator.percentChange(income, lyInc),
            lastYearExpenseChangePct = FinanceCalculator.percentChange(expense, lyExp),
            prevIncome = prevInc,
            prevExpense = prevExp,
            lastYearIncome = lyInc,
            lastYearExpense = lyExp,
            yearBars = bars,
            yearLabel = Calendar.getInstance().apply { timeInMillis = month }.get(Calendar.YEAR).toString(),
            dailyIncome = dayInc,
            dailyExpense = dayExp,
            rangeIncome = rngInc,
            rangeExpense = rngExp,
            rangeNet = FinanceCalculator.netSavings(rngInc, rngExp),
            expenseSlices = slicesFor(txList, "EXPENSE", catNames, catColors),
            incomeSlices = slicesFor(txList, "INCOME", catNames, catColors),
            currencySymbol = Currency.fromCode(currencyCode).symbol,
            monthLabel = formatMonthYear(month),
            dayLabel = formatDate(day),
            rangeStartLabel = formatDate(rngStart),
            rangeEndLabel = formatDate(rngEnd),
            insights = computeInsights(
                monthTransactions = txList,
                previousMonthIncomeMinor = prevInc,
                previousMonthExpenseMinor = prevExp,
                categories = cats,
                budgets = budgets,
                nowMillis = now,
                monthStartMillis = month,
                currencySymbol = currencySymbol
            ),
            weeklyBars = weeklyTrend.map { BarEntry(it.label, it.incomeMinor, it.expenseMinor) },
            weekdaySpend = computeWeekdaySpend(txList),
            topMerchants = computeTopMerchants(txList),
            daysElapsedInMonth = daysElapsedInMonth(month, now),
            daysRemainingInMonth = daysRemainingInMonth(month, now)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState())

    /** Colour helper for the donut slices (kept here so screens stay dumb). */
    fun sliceColor(argb: Int): Color = Color(argb)
}
