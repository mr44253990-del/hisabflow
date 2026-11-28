package com.rakibul.hisabflow.data.ai

import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.BudgetRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.GoalRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.util.DateUtils
import kotlinx.coroutines.flow.first

/**
 * Builds the finance-context summary for the cloud model (Agent D, v1.2).
 *
 * AGGREGATES ONLY: account balances, this-month income/expense totals,
 * category names, budget limits vs spent, goal targets vs saved. The full
 * transaction history is NEVER sent to any cloud provider, and no single
 * transaction (title, merchant, note) leaves the device.
 */
class FinanceContextBuilder(
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val budgetRepository: BudgetRepository,
    private val goalRepository: GoalRepository,
    private val settingsRepository: SettingsRepository? = null
) {
    private suspend fun currencyCode(): String =
        settingsRepository?.currencyCode?.first() ?: "BDT"

    suspend fun build(nowMillis: Long = System.currentTimeMillis()): FinanceContextSummary {
        val monthStart = DateUtils.startOfMonth(nowMillis)
        val monthEnd = DateUtils.endOfMonth(nowMillis)
        val monthKey = DateUtils.monthKey(nowMillis)

        val accounts = accountRepository.getActive().first()
        val balances = accounts.map { account ->
            account.name to accountRepository.balanceOf(account).first()
        }
        val monthIncome = transactionRepository.sumByTypeAndRange("INCOME", monthStart, monthEnd).first()
        val monthExpense = transactionRepository.sumByTypeAndRange("EXPENSE", monthStart, monthEnd).first()
        val allCategories = categoryRepository.getAll().first()
        val categories = allCategories.map { it.name to it.type }
        val budgets = budgetRepository.getByMonth(monthKey).first().mapNotNull { budget ->
            val catName = allCategories
                .firstOrNull { it.id == budget.categoryId }?.name ?: return@mapNotNull null
            val spent = transactionRepository
                .sumByCategoryAndRange(budget.categoryId, "EXPENSE", monthStart, monthEnd).first()
            Triple(catName, budget.limitMinor, spent)
        }
        val goals = goalRepository.getAllGoals().first().map { goal ->
            val saved = goalRepository.sumContributions(goal.id).first()
            Triple(goal.name, goal.targetMinor, saved)
        }
        return FinanceContextSummary(
            currencyCode = currencyCode(),
            totalBalanceMinor = balances.sumOf { it.second },
            accounts = balances,
            monthIncomeMinor = monthIncome,
            monthExpenseMinor = monthExpense,
            categoryNames = categories,
            budgets = budgets,
            goals = goals
        )
    }

    /**
     * Answers a [FinanceQuestion] from REAL Room data, locally.
     * Returns a plain Bengali/English sentence with the computed numbers.
     */
    suspend fun answerQuestion(
        question: FinanceQuestion,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val (start, end) = periodRange(question.period, nowMillis)
        val currency = currencyCode()
        return when (question.kind) {
            QuestionKind.TOTAL_EXPENSE -> {
                val total = transactionRepository.sumByTypeAndRange("EXPENSE", start, end).first()
                "এই ${periodLabel(question.period)} মোট খরচ ${formatTaka(total)} $currency।"
            }
            QuestionKind.TOTAL_INCOME -> {
                val total = transactionRepository.sumByTypeAndRange("INCOME", start, end).first()
                "এই ${periodLabel(question.period)} মোট আয় ${formatTaka(total)} $currency।"
            }
            QuestionKind.BALANCE -> {
                val summary = build(nowMillis)
                "আপনার মোট ব্যালেন্স ${formatTaka(summary.totalBalanceMinor)} $currency।"
            }
            QuestionKind.CATEGORY_TOTAL -> {
                val category = categoryRepository.getAll().first()
                    .firstOrNull { it.name.equals(question.categoryName, ignoreCase = true) }
                    ?: return "“${question.categoryName}” নামে কোনো ক্যাটাগরি পেলাম না।"
                val total = transactionRepository
                    .sumByCategoryAndRange(category.id, category.type, start, end).first()
                val verb = if (category.type == "INCOME") "আয়" else "খরচ"
                "এই ${periodLabel(question.period)} ${category.name}-এ মোট $verb ${formatTaka(total)} $currency।"
            }
            QuestionKind.UNKNOWN -> "দুঃখিত, প্রশ্নটা বুঝতে পারিনি।"
        }
    }

    /** [start, end] epoch millis for a question period. */
    fun periodRange(period: QuestionPeriod, nowMillis: Long): Pair<Long, Long> {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when (period) {
            QuestionPeriod.TODAY -> DateUtils.startOfDay(nowMillis) to DateUtils.endOfDay(nowMillis)
            QuestionPeriod.YESTERDAY -> {
                val y = nowMillis - 86_400_000L
                DateUtils.startOfDay(y) to DateUtils.endOfDay(y)
            }
            QuestionPeriod.THIS_WEEK -> {
                cal.set(java.util.Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
                cal.set(java.util.Calendar.MINUTE, 0)
                cal.set(java.util.Calendar.SECOND, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                cal.timeInMillis to DateUtils.endOfDay(nowMillis)
            }
            QuestionPeriod.THIS_MONTH -> DateUtils.startOfMonth(nowMillis) to DateUtils.endOfMonth(nowMillis)
            QuestionPeriod.THIS_YEAR -> DateUtils.startOfYear(nowMillis) to DateUtils.endOfMonth(nowMillis)
            QuestionPeriod.ALL_TIME -> 0L to nowMillis
        }
    }

    private fun periodLabel(period: QuestionPeriod): String = when (period) {
        QuestionPeriod.TODAY -> "আজ"
        QuestionPeriod.YESTERDAY -> "গতকাল"
        QuestionPeriod.THIS_WEEK -> "সপ্তাহে"
        QuestionPeriod.THIS_MONTH -> "মাসে"
        QuestionPeriod.THIS_YEAR -> "বছরে"
        QuestionPeriod.ALL_TIME -> "সব মিলিয়ে"
    }

    /** 123456 minor -> "1,234.56"; -150 minor -> "-1.50" (Long math only). */
    fun formatTaka(minor: Long): String {
        val sign = if (minor < 0) "-" else ""
        val abs = kotlin.math.abs(minor)
        val whole = abs / 100
        val frac = (abs % 100).toString().padStart(2, '0')
        val wholeStr = whole.toString().reversed().chunked(3).joinToString(",").reversed()
        return "$sign$wholeStr.$frac"
    }
}
