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
}
