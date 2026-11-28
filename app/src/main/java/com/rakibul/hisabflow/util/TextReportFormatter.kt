package com.rakibul.hisabflow.util

import com.rakibul.hisabflow.domain.FinanceCalculator
import com.rakibul.hisabflow.ui.viewmodel.MonthReportData
import com.rakibul.hisabflow.ui.viewmodel.ShareReportData

/**
 * Plain-text financial reports for sharing (share sheet / WhatsApp).
 *
 * All money is Long minor units — never Double. The caller passes the
 * already-filtered numbers, so this formatter works for any scope:
 * a single month, all-time, or a custom date range. Amounts are rendered
 * with [formatMoney] (one representation, one rounding rule).
 *
 * [formatCustomReport] renders the v1.2 customizable report: only the
 * sections enabled in [ReportTemplate] appear, in the template's order,
 * and multi-month reports get a cover block plus one block per month —
 * mirroring the multi-page PDF. In text, a month's TOP_TRANSACTIONS
 * section lists that month's 10 largest transactions (the PDF lists all
 * of them); the cover keeps the global top 10.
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
        // A very long value cannot be right-aligned in the column; show it
        // as-is rather than crashing on a negative repeat count.
        if (value.length >= WIDTH) return value.take(WIDTH)
        val maxLabel = WIDTH - value.length - 1
        val clipped = if (label.length > maxLabel) label.take(maxLabel - 1) + "…" else label
        return clipped + " ".repeat(WIDTH - clipped.length - value.length) + value
    }

    private fun signedAmount(tx: ReportTransactionRow, currencySymbol: String): String {
        val sign = when (tx.type) {
            "INCOME" -> "+"
            "EXPENSE" -> "-"
            else -> ""
        }
        return sign + formatMoney(tx.amountMinor, currencySymbol)
    }

    private fun transactionLine(tx: ReportTransactionRow, currencySymbol: String): String {
        val amount = signedAmount(tx, currencySymbol)
        val label = "${tx.dateLabel}  ${tx.title}"
        val maxLabel = WIDTH - amount.length - 1
        val clipped = if (label.length > maxLabel) label.take(maxLabel - 1) + "…" else label
        return clipped + " ".repeat(WIDTH - clipped.length - amount.length) + amount
    }

    /** Short text bar mirroring the Analytics charts (20 blocks max). */
    private fun textBar(fraction: Float): String {
        val filled = (fraction.coerceIn(0f, 1f) * 20).toInt()
        return "█".repeat(filled) + "░".repeat(20 - filled)
    }

    private fun wrap(text: String): List<String> {
        if (text.length <= WIDTH) return listOf(text)
        val lines = mutableListOf<String>()
        var rest = text
        while (rest.length > WIDTH) {
            val cut = rest.lastIndexOf(' ', WIDTH).takeIf { it > 0 } ?: WIDTH
            lines += rest.take(cut)
            rest = rest.drop(cut).trimStart()
        }
        if (rest.isNotEmpty()) lines += rest
        return lines
    }

    // ---- section builders (shared by cover and month blocks) ----

    private fun appendSummary(
        sb: StringBuilder,
        incomeMinor: Long,
        expenseMinor: Long,
        savingsMinor: Long,
        currencySymbol: String
    ) {
        sb.appendLine("SUMMARY")
        sb.appendLine(divider())
        sb.appendLine(row("Total income", incomeMinor, currencySymbol))
        sb.appendLine(row("Total expense", expenseMinor, currencySymbol))
        sb.appendLine(row("Net savings", savingsMinor, currencySymbol))
        if (incomeMinor > 0) {
            val rate = "%.1f%%".format(
                FinanceCalculator.savingsRate(incomeMinor, expenseMinor) * 100.0
            )
            sb.appendLine(plainRow("Savings rate", rate))
        }
        sb.appendLine()
    }

    private fun appendIncomeExpense(
        sb: StringBuilder,
        incomeMinor: Long,
        expenseMinor: Long,
        currencySymbol: String
    ) {
        sb.appendLine("INCOME VS EXPENSE")
        sb.appendLine(divider())
        val max = maxOf(incomeMinor, expenseMinor).coerceAtLeast(1L)
        sb.appendLine(row("Income", incomeMinor, currencySymbol))
        sb.appendLine(textBar(incomeMinor.toFloat() / max.toFloat()))
        sb.appendLine(row("Expense", expenseMinor, currencySymbol))
        sb.appendLine(textBar(expenseMinor.toFloat() / max.toFloat()))
        sb.appendLine()
    }

    private fun appendCategoryBreakdown(
        sb: StringBuilder,
        categoryBreakdown: List<Pair<String, Long>>,
        expenseMinor: Long,
        currencySymbol: String
    ) {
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
    }

    private fun appendTopTransactions(
        sb: StringBuilder,
        transactions: List<ReportTransactionRow>,
        currencySymbol: String
    ) {
        sb.appendLine("TOP TRANSACTIONS")
        sb.appendLine(divider())
        if (transactions.isEmpty()) {
            sb.appendLine("No transactions in this period.")
        } else {
            for (tx in transactions) {
                sb.appendLine(transactionLine(tx, currencySymbol))
            }
        }
        sb.appendLine()
    }

    // ---- public entry points ----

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
        val month = MonthReportData(
            monthKey = periodLabel,
            monthLabel = periodLabel,
            incomeMinor = incomeMinor,
            expenseMinor = expenseMinor,
            savingsMinor = savingsMinor,
            categoryBreakdown = categoryBreakdown.map { (name, amount) ->
                com.rakibul.hisabflow.ui.viewmodel.CategoryBreakdownRow(
                    name = name, amountMinor = amount, colorArgb = 0
                )
            },
            transactions = topTransactions
        )
        val report = ShareReportData(
            title = title,
            periodLabel = periodLabel,
            incomeMinor = incomeMinor,
            expenseMinor = expenseMinor,
            savingsMinor = savingsMinor,
            categoryBreakdown = categoryBreakdown,
            topTransactions = topTransactions,
            monthPages = listOf(month)
        )
        return formatCustomReport(report, ReportTemplate.DEFAULT, currencySymbol)
    }

    /**
     * Customizable report: only [template]'s enabled sections appear, in
     * the template's order. Multi-month reports start with a cover block
     * (overall summary + per-month totals), then one block per month.
     * All numbers come from [report] — Room data, already filtered by the
     * template's filters in ExportViewModel.
     */
    fun formatCustomReport(
        report: ShareReportData,
        template: ReportTemplate,
        currencySymbol: String
    ): String {
        val sb = StringBuilder()
        val months = report.monthPages.ifEmpty {
            listOf(
                MonthReportData(
                    monthKey = report.periodLabel,
                    monthLabel = report.periodLabel,
                    incomeMinor = report.incomeMinor,
                    expenseMinor = report.expenseMinor,
                    savingsMinor = report.savingsMinor,
                    categoryBreakdown = report.categoryBreakdown.map { (name, amount) ->
                        com.rakibul.hisabflow.ui.viewmodel.CategoryBreakdownRow(
                            name = name, amountMinor = amount, colorArgb = 0
                        )
                    },
                    transactions = report.topTransactions
                )
            )
        }
        val multiMonth = months.size > 1
        val sections = template.sections

        sb.appendLine(divider('═'))
        sb.appendLine(centered(report.title))
        sb.appendLine(centered(report.periodLabel))
        sb.appendLine(divider('═'))
        sb.appendLine()

        if (multiMonth) {
            // Cover block: overall numbers, in template order.
            for (section in sections) {
                when (section) {
                    ReportSection.SUMMARY -> appendSummary(
                        sb, report.incomeMinor, report.expenseMinor,
                        report.savingsMinor, currencySymbol
                    )
                    ReportSection.INCOME_EXPENSE -> appendIncomeExpense(
                        sb, report.incomeMinor, report.expenseMinor, currencySymbol
                    )
                    ReportSection.CATEGORY_BREAKDOWN -> appendCategoryBreakdown(
                        sb, report.categoryBreakdown, report.expenseMinor, currencySymbol
                    )
                    ReportSection.TOP_TRANSACTIONS -> appendTopTransactions(
                        sb, report.topTransactions, currencySymbol
                    )
                    else -> Unit // Trend and plans render after the months.
                }
            }
            sb.appendLine("MONTHS IN THIS REPORT")
            sb.appendLine(divider())
            for (point in report.monthlyTrend) {
                sb.appendLine(
                    plainRow(
                        point.monthLabel,
                        "In ${formatMoney(point.incomeMinor, currencySymbol)}  ·  " +
                            "Out ${formatMoney(point.expenseMinor, currencySymbol)}"
                    )
                )
            }
            sb.appendLine()
        }

        for (month in months) {
            if (multiMonth) {
                sb.appendLine(divider('═'))
                sb.appendLine(centered(month.monthLabel))
                sb.appendLine(divider('═'))
                sb.appendLine()
            }
            for (section in sections) {
                when (section) {
                    ReportSection.SUMMARY -> appendSummary(
                        sb, month.incomeMinor, month.expenseMinor,
                        month.savingsMinor, currencySymbol
                    )
                    ReportSection.INCOME_EXPENSE -> appendIncomeExpense(
                        sb, month.incomeMinor, month.expenseMinor, currencySymbol
                    )
                    ReportSection.CATEGORY_BREAKDOWN -> appendCategoryBreakdown(
                        sb,
                        month.categoryBreakdown.map { it.name to it.amountMinor },
                        month.expenseMinor, currencySymbol
                    )
                    ReportSection.TOP_TRANSACTIONS -> appendTopTransactions(
                        sb,
                        month.transactions.sortedByDescending { it.amountMinor }.take(10),
                        currencySymbol
                    )
                    else -> Unit
                }
            }
        }

        if (ReportSection.MONTHLY_TREND in sections && report.monthlyTrend.isNotEmpty()) {
            sb.appendLine("MONTHLY TREND")
            sb.appendLine(divider())
            for (point in report.monthlyTrend) {
                sb.appendLine(
                    plainRow(
                        point.monthLabel,
                        "In ${formatMoney(point.incomeMinor, currencySymbol)}  ·  " +
                            "Out ${formatMoney(point.expenseMinor, currencySymbol)}"
                    )
                )
            }
            sb.appendLine()
        }

        if (ReportSection.BUDGETS in sections) {
            sb.appendLine("BUDGETS")
            sb.appendLine(divider())
            if (report.budgetRows.isEmpty()) {
                sb.appendLine("No budgets in this period.")
            } else {
                for (budget in report.budgetRows) {
                    val pct = if (budget.limitMinor > 0) {
                        "%.0f%%".format(
                            budget.spentMinor.toDouble() / budget.limitMinor.toDouble() * 100.0
                        )
                    } else {
                        "—"
                    }
                    sb.appendLine(
                        plainRow(
                            "${budget.categoryName} · ${budget.monthKey}",
                            "${formatMoney(budget.spentMinor, currencySymbol)} / " +
                                "${formatMoney(budget.limitMinor, currencySymbol)} ($pct)"
                        )
                    )
                }
            }
            sb.appendLine()
        }

        if (ReportSection.GOALS in sections) {
            sb.appendLine("GOALS")
            sb.appendLine(divider())
            if (report.goalRows.isEmpty()) {
                sb.appendLine("No savings goals yet.")
            } else {
                for (goal in report.goalRows) {
                    val pct = if (goal.targetMinor > 0) {
                        "%.0f%%".format(
                            goal.savedMinor.toDouble() / goal.targetMinor.toDouble() * 100.0
                        )
                    } else {
                        "—"
                    }
                    sb.appendLine(
                        plainRow(
                            goal.name,
                            "${formatMoney(goal.savedMinor, currencySymbol)} / " +
                                "${formatMoney(goal.targetMinor, currencySymbol)} ($pct)"
                        )
                    )
                }
            }
            sb.appendLine()
        }

        if (ReportSection.NOTES in sections) {
            sb.appendLine("NOTES")
            sb.appendLine(divider())
            if (report.noteRows.isEmpty()) {
                sb.appendLine("No notes in this period.")
            } else {
                for (note in report.noteRows) {
                    val amountSuffix = note.amountMinor?.let {
                        " · ${formatMoney(it, currencySymbol)}"
                    } ?: ""
                    sb.appendLine("${note.dateLabel}  ${note.title}$amountSuffix")
                    if (note.body.isNotBlank()) {
                        for (line in wrap(note.body)) sb.appendLine(line)
                    }
                }
            }
            sb.appendLine()
        }

        sb.appendLine(divider('═'))
        sb.appendLine(centered("Generated by HisabFlow"))
        return sb.toString()
    }
}
