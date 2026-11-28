package com.rakibul.hisabflow.util

import com.rakibul.hisabflow.data.database.entity.Budget
import com.rakibul.hisabflow.data.database.entity.Category
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.domain.FinanceCalculator
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Pure smart-insight calculations for the Analytics screen.
 *
 * No Android UI imports here: every function works only on the entity
 * lists the ViewModels already load from Room, and all money math goes
 * through [FinanceCalculator] in Long minor units — never Double money,
 * never hardcoded amounts. Deleted transactions (deletedAt != null) are
 * ignored defensively even though the DAOs already filter them out.
 *
 * Conventions:
 * - "best day" = the day with the LOWEST expense in the month,
 *   "worst day" = the day with the HIGHEST expense in the month.
 *   Days with no expense transaction are not counted as best days.
 * - Projected month spend = (spend so far / days elapsed) * days in month.
 *   For a past month days elapsed == days in month, so the projection
 *   equals the actual spend. For a future month it is 0.
 * - Transfers are never income or expense and are excluded everywhere.
 */
data class SmartInsights(
    val topCategoryName: String?,
    val topCategoryAmountMinor: Long,
    val dailyAverageSpendMinor: Long,
    /** Savings rate as a percent 0..100; 0.0 when income is 0. */
    val savingsRatePercent: Double,
    /** Percent change vs last month, null when last month was 0. */
    val monthIncomeChangePercent: Double?,
    val monthExpenseChangePercent: Double?,
    /** Start-of-day millis of the lowest-spend day, null when no expense. */
    val bestDayMillis: Long?,
    val bestDayAmountMinor: Long,
    /** Start-of-day millis of the highest-spend day, null when no expense. */
    val worstDayMillis: Long?,
    val worstDayAmountMinor: Long,
    val budgetAlerts: List<String>,
    val projectedMonthSpendMinor: Long
)

/** One day of the last-7-days trend (oldest first). */
data class WeeklyDayEntry(
    val dayStartMillis: Long,
    val label: String,
    val incomeMinor: Long,
    val expenseMinor: Long
)

/** Total expense for one weekday. [weekdayIndexMonFirst]: Mon = 0 .. Sun = 6. */
data class WeekdaySpend(
    val weekdayIndexMonFirst: Int,
    val label: String,
    val totalMinor: Long
)

/** One merchant/shop ranked by total expense. */
data class MerchantTotal(
    val name: String,
    val totalMinor: Long,
    val transactionCount: Int
)

private val WEEKDAY_SHORT_MON_FIRST = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** Calendar.DAY_OF_WEEK (Sun = 1 .. Sat = 7) mapped to Mon-first index 0..6. */
private fun monFirstIndex(dayOfWeek: Int): Int = (dayOfWeek + 5) % 7

private fun activeTransactions(transactions: List<Transaction>): List<Transaction> =
    transactions.filter { it.deletedAt == null }

/**
 * Days elapsed in the selected month as seen from [nowMillis]:
 * the current day-of-month for the current month, the full month for a
 * past month, 0 for a future month.
 */
fun daysElapsedInMonth(monthStartMillis: Long, nowMillis: Long): Int {
    val daysInMonth = Calendar.getInstance().apply { timeInMillis = monthStartMillis }
        .getActualMaximum(Calendar.DAY_OF_MONTH)
    return when {
        monthStartMillis > DateUtils.startOfMonth(nowMillis) -> 0
        DateUtils.monthKey(nowMillis) == DateUtils.monthKey(monthStartMillis) ->
            Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.DAY_OF_MONTH)
        else -> daysInMonth
    }
}

fun daysRemainingInMonth(monthStartMillis: Long, nowMillis: Long): Int {
    val daysInMonth = Calendar.getInstance().apply { timeInMillis = monthStartMillis }
        .getActualMaximum(Calendar.DAY_OF_MONTH)
    if (monthStartMillis > DateUtils.startOfMonth(nowMillis)) return daysInMonth
    if (DateUtils.monthKey(nowMillis) != DateUtils.monthKey(monthStartMillis)) return 0
    val today = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.DAY_OF_MONTH)
    return (daysInMonth - today).coerceAtLeast(0)
}

/**
 * The month's smart insights, computed from the lists the Analytics
 * ViewModel already loads: this month's transactions, last month's
 * income/expense totals, all categories and this month's budgets.
 * No new DAO query is needed.
 */
fun computeInsights(
    monthTransactions: List<Transaction>,
    previousMonthIncomeMinor: Long,
    previousMonthExpenseMinor: Long,
    categories: List<Category>,
    budgets: List<Budget>,
    nowMillis: Long = System.currentTimeMillis(),
    monthStartMillis: Long = DateUtils.startOfMonth(nowMillis),
    currencySymbol: String = Currency.BDT.symbol
): SmartInsights {
    val active = activeTransactions(monthTransactions)
    val income = active.filter { it.type == "INCOME" }.sumOf { it.amountMinor }
    val expense = active.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor }

    val daysInMonth = Calendar.getInstance().apply { timeInMillis = monthStartMillis }
        .getActualMaximum(Calendar.DAY_OF_MONTH)
    val daysElapsed = daysElapsedInMonth(monthStartMillis, nowMillis)

    // Top expense category (uncategorised expenses group under null id).
    val byCategory = active.filter { it.type == "EXPENSE" }
        .groupBy { it.categoryId }
        .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
    val topCategory = byCategory.maxByOrNull { it.value }
    val categoryNames = categories.associate { it.id to it.name }
    val topCategoryName = topCategory?.let { (categoryId, _) ->
        if (categoryId == null) "Uncategorised" else categoryNames[categoryId] ?: "Uncategorised"
    }

    // Best (lowest-spend) and worst (highest-spend) days of the month.
    val byDay = active.filter { it.type == "EXPENSE" }
        .groupBy { DateUtils.startOfDay(it.dateEpochMillis) }
        .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
    val bestDay = byDay.minByOrNull { it.value }
    val worstDay = byDay.maxByOrNull { it.value }

    // Budget alerts: 100%+ is over budget, 80%+ is approaching the limit.
    // Amounts are formatted with the shared money formatter (Long minor).
    val budgetAlerts = budgets.mapNotNull { budget ->
        val spent = active.filter { it.type == "EXPENSE" && it.categoryId == budget.categoryId }
            .sumOf { it.amountMinor }
        val usage = FinanceCalculator.usageFraction(spent, budget.limitMinor)
        val percent = (usage * 100).roundToInt()
        val name = categoryNames[budget.categoryId] ?: "Category ${budget.categoryId}"
        when {
            usage >= 1.0 -> "$name: over budget — spent " +
                "${formatMoney(spent, currencySymbol)} of " +
                "${formatMoney(budget.limitMinor, currencySymbol)} ($percent%)"
            usage >= 0.8 -> "$name: $percent% of budget used — " +
                "${formatMoney(spent, currencySymbol)} of " +
                "${formatMoney(budget.limitMinor, currencySymbol)}"
            else -> null
        }
    }

    // Projected spend: (spend so far / days elapsed) * days in month.
    // Long math only; 0 when no day has elapsed yet (future month).
    val projected = if (daysElapsed <= 0) 0L else expense * daysInMonth / daysElapsed

    return SmartInsights(
        topCategoryName = topCategoryName,
        topCategoryAmountMinor = topCategory?.value ?: 0L,
        dailyAverageSpendMinor = FinanceCalculator.dailyAverage(expense, daysElapsed),
        // FinanceCalculator.savingsRate returns 0.0 when income <= 0.
        savingsRatePercent = FinanceCalculator.savingsRate(income, expense) * 100,
        // percentChange returns null when the previous month is 0.
        monthIncomeChangePercent = FinanceCalculator.percentChange(income, previousMonthIncomeMinor)
            ?.times(100),
        monthExpenseChangePercent = FinanceCalculator.percentChange(expense, previousMonthExpenseMinor)
            ?.times(100),
        bestDayMillis = bestDay?.key,
        bestDayAmountMinor = bestDay?.value ?: 0L,
        worstDayMillis = worstDay?.key,
        worstDayAmountMinor = worstDay?.value ?: 0L,
        budgetAlerts = budgetAlerts,
        projectedMonthSpendMinor = projected
    )
}

/**
 * Last 7 days ending today (oldest first), income vs expense per day.
 * Takes the recent transaction list (e.g. last 7 days from Room) so the
 * window is correct even when it crosses a month boundary.
 */
fun computeWeeklyTrend(
    recentTransactions: List<Transaction>,
    nowMillis: Long = System.currentTimeMillis()
): List<WeeklyDayEntry> {
    val active = activeTransactions(recentTransactions)
    val weekdayShort = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    return (6 downTo 0).map { daysAgo ->
        val dayStart = DateUtils.startOfDay(nowMillis - daysAgo * 86_400_000L)
        val dayEnd = DateUtils.endOfDay(dayStart)
        val dayTx = active.filter { it.dateEpochMillis in dayStart..dayEnd }
        val cal = Calendar.getInstance().apply { timeInMillis = dayStart }
        val label = "${weekdayShort[cal.get(Calendar.DAY_OF_WEEK) - 1]} ${cal.get(Calendar.DAY_OF_MONTH)}"
        WeeklyDayEntry(
            dayStartMillis = dayStart,
            label = label,
            incomeMinor = dayTx.filter { it.type == "INCOME" }.sumOf { it.amountMinor },
            expenseMinor = dayTx.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor }
        )
    }
}

/** Total expense per weekday (Mon..Sun) for the given transactions. */
fun computeWeekdaySpend(monthTransactions: List<Transaction>): List<WeekdaySpend> {
    val totals = LongArray(7)
    activeTransactions(monthTransactions)
        .filter { it.type == "EXPENSE" }
        .forEach { tx ->
            val dayOfWeek = Calendar.getInstance()
                .apply { timeInMillis = tx.dateEpochMillis }.get(Calendar.DAY_OF_WEEK)
            totals[monFirstIndex(dayOfWeek)] += tx.amountMinor
        }
    return WEEKDAY_SHORT_MON_FIRST.mapIndexed { index, label ->
        WeekdaySpend(weekdayIndexMonFirst = index, label = label, totalMinor = totals[index])
    }
}

/**
 * Top merchants/shops by total expense. A transaction with a blank
 * merchant falls back to its title so shop spending is still visible;
 * transactions with neither are skipped.
 */
fun computeTopMerchants(
    monthTransactions: List<Transaction>,
    limit: Int = 5
): List<MerchantTotal> {
    val grouped = activeTransactions(monthTransactions)
        .filter { it.type == "EXPENSE" }
        .mapNotNull { tx ->
            val name = tx.merchant.trim().ifEmpty { tx.title.trim() }
            if (name.isEmpty()) null else name to tx
        }
        .groupBy({ it.first }, { it.second })
    return grouped.entries
        .map { (name, list) ->
            MerchantTotal(
                name = name,
                totalMinor = list.sumOf { it.amountMinor },
                transactionCount = list.size
            )
        }
        .sortedByDescending { it.totalMinor }
        .take(limit.coerceAtLeast(0))
}
