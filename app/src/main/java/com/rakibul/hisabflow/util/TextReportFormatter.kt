package com.rakibul.hisabflow.util

import com.rakibul.hisabflow.domain.FinanceCalculator

/**
 * Plain-text financial reports for sharing (share sheet / WhatsApp).
 *
 * All money is Long minor units — never Double. The caller passes the
 * already-filtered numbers, so this formatter works for any scope:
 * a single month, all-time, or a custom date range. Amounts are rendered
 * with [formatMoney] (one representation, one rounding rule).
 */

/** One row of the "top transactions" section of a report. */
data class ReportTransactionRow(
    /** Pre-formatted date, e.g. "2026-11-28". */
    val dateLabel: String,
    val title: String,
    /** Long minor units; sign follows the transaction type. */
    val amountMinor: Long,
    /** "INCOME", "EXPENSE" or "TRANSFER". */
    val type: String
)

object TextReportFormatter {

    /** Fixed text width; rows are padded so amounts right-align in a column. */
    private const val WIDTH = 46

    private fun divider(char: Char = '─'): String = char.toString().repeat(WIDTH)

    private fun centered(text: String): String {
        if (text.length >= WIDTH) return text
        val pad = (WIDTH - text.length) / 2
        return " ".repeat(pad) + text
    }

    /** Label left, amount right-aligned in the fixed-width column. */
    private fun row(label: String, amountMinor: Long, currencySymbol: String): String {
        val amount = formatMoney(amountMinor, currencySymbol)
        val maxLabel = WIDTH - amount.length - 1
        val clipped = if (label.length > maxLabel) label.take(maxLabel - 1) + "…" else label
        return clipped + " ".repeat(WIDTH - clipped.length - amount.length) + amount
    }

    private fun plainRow(label: String, value: String): String {
        val maxLabel = WIDTH - value.length - 1
        val clipped = if (label.length > maxLabel) label.take(maxLabel - 1) + "…" else label
        return clipped + " ".repeat(WIDTH - clipped.length - value.length) + value
    }

    /**
     * Builds a share-ready plain-text report.
     *
     * @param title report title, e.g. "HisabFlow Monthly Report"
     * @param periodLabel human period, e.g. "November 2026", "All time",
     *   or "01 Nov 2026 - 28 Nov 2026" — the caller decides the scope.
     * @param incomeMinor total income in Long minor units
     * @param expenseMinor total expense in Long minor units
     * @param savingsMinor net savings (income - expense) in Long minor units
     * @param categoryBreakdown expense per category, already sorted largest first
     * @param topTransactions largest transactions in the period (any type)
     * @param currencySymbol e.g. "৳"
     */
    fun formatReport(
        title: String,
        periodLabel: String,
        incomeMinor: Long,
        expenseMinor: Long,
        savingsMinor: Long,
        categoryBreakdown: List<Pair<String, Long>>,
        topTransactions: List<ReportTransactionRow>,
        currencySymbol: String
    ): String {
        val sb = StringBuilder()
        sb.appendLine(divider('═'))
        sb.appendLine(centered(title))
        sb.appendLine(centered(periodLabel))
        sb.appendLine(divider('═'))
        sb.appendLine()

        sb.appendLine("SUMMARY")
        sb.appendLine(divider())
        sb.appendLine(row("Total income", incomeMinor, currencySymbol))
        sb.appendLine(row("Total expense", expenseMinor, currencySymbol))
        sb.appendLine(row("Net savings", savingsMinor, currencySymbol))
        val rate = if (incomeMinor > 0) {
            "%.1f%%".format(FinanceCalculator.savingsRate(incomeMinor, expenseMinor) * 100.0)
        } else {
            null
        }
        if (rate != null) sb.appendLine(plainRow("Savings rate", rate))
        sb.appendLine()

        sb.appendLine("SPENDING BY CATEGORY")
        sb.appendLine(divider())
        if (categoryBreakdown.isEmpty()) {
            sb.appendLine("No expenses in this period.")
        } else {
            for ((name, amount) in categoryBreakdown) {
                val pct = if (expenseMinor > 0) {
                    "%.1f%%".format(amount.toDouble() / expenseMinor.toDouble() * 100.0)
                } else {
                    "—"
                }
                // Amount column keeps right alignment; percentage rides with it.
                val amount = formatMoney(amount, currencySymbol)
                val right = "$amount  ($pct)"
                val maxLabel = WIDTH - right.length - 1
                val clipped = if (name.length > maxLabel) name.take(maxLabel - 1) + "…" else name
                sb.appendLine(clipped + " ".repeat(WIDTH - clipped.length - right.length) + right)
            }
            sb.appendLine(divider('─'))
            sb.appendLine(row("Total", expenseMinor, currencySymbol))
        }
        sb.appendLine()

        sb.appendLine("TOP TRANSACTIONS")
        sb.appendLine(divider())
        if (topTransactions.isEmpty()) {
            sb.appendLine("No transactions in this period.")
        } else {
            for (tx in topTransactions) {
                val sign = when (tx.type) {
                    "INCOME" -> "+"
                    "EXPENSE" -> "-"
                    else -> ""
                }
                val amount = sign + formatMoney(tx.amountMinor, currencySymbol)
                val label = "${tx.dateLabel}  ${tx.title}"
                val maxLabel = WIDTH - amount.length - 1
                val clipped = if (label.length > maxLabel) label.take(maxLabel - 1) + "…" else label
                sb.appendLine(clipped + " ".repeat(WIDTH - clipped.length - amount.length) + amount)
            }
        }
        sb.appendLine()
        sb.appendLine(divider('═'))
        sb.appendLine(centered("Generated by HisabFlow"))
        return sb.toString()
    }
}
