package com.rakibul.hisabflow.util

import java.util.Calendar
import kotlin.math.roundToLong

/**
 * Bengali formatting for the ADVANCED PDF / text report style.
 *
 * Pure Kotlin (java.util.Calendar only) — no Android classes — so every
 * function here is unit-testable on the JVM (see BengaliFormatTest).
 *
 * Digits 0-9 become ০-৯, months become জানুয়ারি…ডিসেম্বর, weekdays become
 * রবিবার…শনিবার, and money is rendered like the reference report the user
 * supplied (৳১,২৫০ — whole Taka, Bengali digits, western 3-digit grouping).
 * All numbers still come from the real report data passed in — this file
 * only changes how a number is written, never its value.
 */
object BengaliFormat {

    private val DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    val MONTH_NAMES = listOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    /** Index 1..7 = Calendar.SUNDAY..SATURDAY. */
    val WEEKDAY_NAMES = listOf(
        "", "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার",
        "বৃহস্পতিবার", "শুক্রবার", "শনিবার"
    )

    /** Converts every ASCII digit in [text] to its Bengali digit. */
    fun toBengaliDigits(text: String): String {
        val out = StringBuilder(text.length)
        for (ch in text) {
            out.append(if (ch in '0'..'9') DIGITS[ch - '0'] else ch)
        }
        return out.toString()
    }

    fun toBengaliDigits(value: Long): String = toBengaliDigits(value.toString())

    fun toBengaliDigits(value: Int): String = toBengaliDigits(value.toString())

    /** "2026-11" -> "নভেম্বর ২০২৬". Falls back to the key itself. */
    fun monthKeyToBengali(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val year = parts[0].toIntOrNull() ?: return monthKey
        val month = parts[1].toIntOrNull() ?: return monthKey
        if (month !in 1..12) return monthKey
        return "${MONTH_NAMES[month - 1]} ${toBengaliDigits(year)}"
    }

    /** Month number 1..12 -> Bengali month name, "" when out of range. */
    fun monthName(month: Int): String = MONTH_NAMES.getOrNull(month - 1) ?: ""

    /** Calendar day-of-week (SUNDAY=1..SATURDAY=7) -> Bengali weekday name. */
    fun weekdayName(dayOfWeek: Int): String = WEEKDAY_NAMES.getOrNull(dayOfWeek) ?: ""

    /** Parses "yyyy-MM-dd" into year/month/day, or null when malformed. */
    fun parseIsoDate(dateLabel: String): Triple<Int, Int, Int>? {
        val parts = dateLabel.split("-")
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        return Triple(year, month, day)
    }

    /** Weekday of an ISO date, or "" when the date is malformed. */
    fun weekdayNameForDate(dateLabel: String): String {
        val (year, month, day) = parseIsoDate(dateLabel) ?: return ""
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }
        return weekdayName(cal.get(Calendar.DAY_OF_WEEK))
    }

    /** "2026-11-28" -> "২৮ নভেম্বর ২০২৬". Falls back to the raw label. */
    fun formatBengaliDate(dateLabel: String): String {
        val (year, month, day) = parseIsoDate(dateLabel) ?: return dateLabel
        return "${toBengaliDigits(day)} ${MONTH_NAMES[month - 1]} ${toBengaliDigits(year)}"
    }

    /**
     * A date range in the reference style: "২২–২৮ নভেম্বর ২০২৬ · ৭ দিন".
     * Different months become "২২ নভেম্বর – ২৮ ডিসেম্বর ২০২৬ · ৩৭ দিন".
     * [dayCount] is omitted when it is 0 or unknown.
     */
    fun formatBengaliDateRange(startIso: String, endIso: String, dayCount: Int = 0): String {
        val start = parseIsoDate(startIso)
        val end = parseIsoDate(endIso)
        if (start == null || end == null) return "$startIso – $endIso"
        val (sy, sm, sd) = start
        val (ey, em, ed) = end
        val range = if (sy == ey && sm == em) {
            "${toBengaliDigits(sd)}–${toBengaliDigits(ed)} ${MONTH_NAMES[sm - 1]} ${toBengaliDigits(sy)}"
        } else if (sy == ey) {
            "${toBengaliDigits(sd)} ${MONTH_NAMES[sm - 1]} – " +
                "${toBengaliDigits(ed)} ${MONTH_NAMES[em - 1]} ${toBengaliDigits(ey)}"
        } else {
            "${toBengaliDigits(sd)} ${MONTH_NAMES[sm - 1]} ${toBengaliDigits(sy)} – " +
                "${toBengaliDigits(ed)} ${MONTH_NAMES[em - 1]} ${toBengaliDigits(ey)}"
        }
        return if (dayCount > 0) "$range · ${toBengaliDigits(dayCount)} দিন" else range
    }

    /** Groups [minor] with western 3-digit commas, then Bengali digits. */
    fun formatBengaliNumber(value: Long): String {
        val negative = value < 0
        val grouped = kotlin.math.abs(value).toString()
            .reversed().chunked(3).joinToString(",").reversed()
        return (if (negative) "-" else "") + toBengaliDigits(grouped)
    }

    /**
     * Money in minor units -> "৳১,২৫০" (whole Taka, no decimals) or
     * "৳১,২৫০.৫০" when there are paisa — mirroring [formatMoney]'s value
     * with Bengali digits.
     */
    fun formatBengaliMoney(minor: Long, currencySymbol: String = "৳"): String {
        val negative = minor < 0
        val abs = kotlin.math.abs(minor)
        val whole = abs / 100
        val fraction = abs % 100
        val wholeStr = formatBengaliNumber(whole)
        val sign = if (negative) "-" else ""
        return if (fraction == 0L) {
            "$sign$currencySymbol$wholeStr"
        } else {
            "$sign$currencySymbol$wholeStr.${toBengaliDigits(fraction.toString().padStart(2, '0'))}"
        }
    }

    /** Savings rate 0.0..1.0 -> "৩৮.৪%" (one decimal, Bengali digits). */
    fun formatBengaliPercent(rate: Double): String {
        val percent = rate * 100.0
        return toBengaliDigits("%.1f".format(percent)) + "%"
    }

    /** A plain count -> Bengali digits, e.g. 12 -> "১২". */
    fun formatBengaliCount(count: Int): String = toBengaliDigits(count)
}

/**
 * One day of transactions, oldest-first order, with the running balance
 * (cumulative net income − expense) at the end of that day.
 */
data class BengaliDaySummary(
    val dateLabel: String,
    val weekday: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val count: Int,
    /** Net (income − expense) of this day. */
    val netMinor: Long,
    /** Running balance after this day, oldest-first cumulative. */
    val runningBalanceMinor: Long
)

/** One income source: transactions sharing a title, largest first. */
data class BengaliIncomeSource(
    val title: String,
    val amountMinor: Long,
    val count: Int
)

/** The five "হিসাব মিলিয়ে দেখা" verification checks, from real data. */
data class BengaliVerification(
    /** income − expense == savings */
    val incomeMinusExpenseEqualsSavings: Boolean,
    /** sum of category amounts == total expense */
    val categorySumEqualsExpense: Boolean,
    /** sum of daily income/expense == totals */
    val dailySumsEqualTotals: Boolean,
    /** final running balance == savings */
    val finalBalanceEqualsSavings: Boolean,
    /** savings rate 0.0..1.0 */
    val savingsRate: Double
)

/**
 * Shared math for the ADVANCED (Bengali) report, used by both the PDF
 * generator and the text formatter so the two always agree. Pure Kotlin,
 * JVM-testable. Transactions arrive newest-first (as built by
 * ExportViewModel); daily summaries are returned oldest-first so the
 * running balance accumulates in calendar order.
 */
object AdvancedReportMath {

    /**
     * Daily summaries for [transactions] (any order in, oldest-first out).
     * [openingBalanceMinor] is the balance before the first day (0 for a
     * report that starts from zero — the running balance is the cumulative
     * net of the transactions in scope, so the final balance equals the
     * period's net savings).
     */
    fun dailySummaries(
        transactions: List<ReportTransactionRow>,
        openingBalanceMinor: Long = 0L
    ): List<BengaliDaySummary> {
        val byDate = transactions.groupBy { it.dateLabel }.toSortedMap()
        var running = openingBalanceMinor
        return byDate.map { (date, txs) ->
            val income = txs.filter { it.type == "INCOME" }.sumOf { it.amountMinor }
            val expense = txs.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor }
            running += income - expense
            BengaliDaySummary(
                dateLabel = date,
                weekday = BengaliFormat.weekdayNameForDate(date),
                incomeMinor = income,
                expenseMinor = expense,
                count = txs.size,
                netMinor = income - expense,
                runningBalanceMinor = running
            )
        }
    }

    /**
     * Running balance after each transaction, keyed by the transaction's
     * index in the input list (which is newest-first). Computed oldest-first
     * so the balance shown on a row is the balance right after that
     * transaction happened. Transfers do not change the balance.
     */
    fun runningBalanceByIndex(
        transactionsNewestFirst: List<ReportTransactionRow>,
        openingBalanceMinor: Long = 0L
    ): Map<Int, Long> {
        val result = mutableMapOf<Int, Long>()
        var running = openingBalanceMinor
        val indexed = transactionsNewestFirst.withIndex().sortedBy { it.value.dateLabel }
        for ((index, tx) in indexed) {
            when (tx.type) {
                "INCOME" -> running += tx.amountMinor
                "EXPENSE" -> running -= tx.amountMinor
                else -> Unit
            }
            result[index] = running
        }
        return result
    }

    /** Income transactions grouped by title, largest total first. */
    fun incomeSources(
        transactions: List<ReportTransactionRow>,
        limit: Int = 5
    ): List<BengaliIncomeSource> {
        return transactions.filter { it.type == "INCOME" }
            .groupBy { it.title }
            .map { (title, txs) ->
                BengaliIncomeSource(title, txs.sumOf { it.amountMinor }, txs.size)
            }
            .sortedByDescending { it.amountMinor }
            .take(limit)
    }

    /** Counts of income / expense transactions in the list. */
    fun countByType(transactions: List<ReportTransactionRow>): Pair<Int, Int> {
        val income = transactions.count { it.type == "INCOME" }
        val expense = transactions.count { it.type == "EXPENSE" }
        return income to expense
    }

    /**
     * All five verification checks for a report scope. [categoryAmounts]
     * are the expense-category amounts in scope (their sum must equal the
     * total expense — the breakdown always carries an "Other" slice, so a
     * capped list still sums exactly). [daily] must be the daily summaries
     * of the same transactions.
     */
    fun verify(
        incomeMinor: Long,
        expenseMinor: Long,
        savingsMinor: Long,
        categoryAmounts: List<Long>,
        daily: List<BengaliDaySummary>
    ): BengaliVerification {
        val dailyIncome = daily.sumOf { it.incomeMinor }
        val dailyExpense = daily.sumOf { it.expenseMinor }
        val finalBalance = daily.lastOrNull()?.runningBalanceMinor ?: 0L
        return BengaliVerification(
            incomeMinusExpenseEqualsSavings = incomeMinor - expenseMinor == savingsMinor,
            categorySumEqualsExpense = categoryAmounts.sum() == expenseMinor,
            dailySumsEqualTotals = dailyIncome == incomeMinor && dailyExpense == expenseMinor,
            finalBalanceEqualsSavings = finalBalance == savingsMinor,
            savingsRate = if (incomeMinor > 0) {
                (incomeMinor - expenseMinor).toDouble() / incomeMinor.toDouble()
            } else {
                0.0
            }
        )
    }

    /** Average per day over [dayCount] days (0 when there are no days). */
    fun dailyAverage(totalMinor: Long, dayCount: Int): Long {
        if (dayCount <= 0) return 0L
        return (totalMinor.toDouble() / dayCount).roundToLong()
    }
}
