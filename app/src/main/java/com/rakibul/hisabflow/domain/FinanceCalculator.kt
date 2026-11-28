package com.rakibul.hisabflow.domain

/**
 * THE single calculation layer for all money math in HisabFlow.
 * Every screen and ViewModel must use these functions — never inline
 * balance/income/expense arithmetic anywhere else.
 */
object FinanceCalculator {

    /**
     * Balance of one account in minor units.
     * Transfers move money between accounts, so in- and out-transfers
     * cancel out only when both legs are counted.
     */
    fun accountBalance(
        opening: Long,
        income: Long,
        expense: Long,
        inTransfers: Long,
        outTransfers: Long
    ): Long = opening + income - expense + inTransfers - outTransfers

    /** Total balance across accounts. */
    fun totalBalance(balances: List<Long>): Long = balances.sum()

    /** Money left after spending: income - expense. */
    fun netSavings(income: Long, expense: Long): Long = income - expense

    /**
     * Savings rate as a fraction 0.0..1.0 (multiply by 100 for %).
     * Returns 0.0 when income <= 0 so there is never a division by zero.
     */
    fun savingsRate(income: Long, expense: Long): Double {
        if (income <= 0) return 0.0
        return (income - expense).toDouble() / income.toDouble()
    }

    /** A stored amount is valid only if it is strictly positive. */
    fun isValidAmount(minor: Long): Boolean = minor > 0

    /**
     * Percentage change from [previous] to [current], e.g. 0.25 = +25%.
     * Returns null when [previous] is 0 (no meaningful % exists) so callers
     * show "—" instead of dividing by zero or inventing a number.
     */
    fun percentChange(current: Long, previous: Long): Double? {
        if (previous == 0L) return null
        return (current - previous).toDouble() / previous.toDouble()
    }

    /**
     * Budget/goal usage as a fraction 0.0..1.0 (multiply by 100 for %).
     * Returns 0.0 when [limit] <= 0 so there is never a division by zero.
     * The raw fraction is NOT clamped: callers clamp for progress bars but
     * keep the real value (e.g. 1.25) for over-budget warnings.
     */
    fun usageFraction(used: Long, limit: Long): Double {
        if (limit <= 0) return 0.0
        return used.toDouble() / limit.toDouble()
    }

    /** Progress 0.0..1.0 for a progress bar; 0.0 when [target] <= 0. */
    fun progressFraction(saved: Long, target: Long): Float {
        if (target <= 0) return 0f
        return (saved.toDouble() / target.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    /** Average per day, 0 when [days] <= 0. Integer division, minor units. */
    fun dailyAverage(totalMinor: Long, days: Int): Long {
        if (days <= 0) return 0L
        return totalMinor / days
    }
}
