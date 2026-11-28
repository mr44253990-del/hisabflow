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
     *
     * The style comes from [ReportTemplate.pdfStyle]: NORMAL is the v1.2
     * text report below, MINIMAL is plain "Label: value" lines with a
     * simple transaction list, ADVANCED is the same report in Bengali
     * (Bengali digits, month/weekday names and labels, daily table,
     * running balances and the verification equations).
     */
    fun formatCustomReport(
        report: ShareReportData,
        template: ReportTemplate,
        currencySymbol: String
    ): String {
        return when (template.pdfStyle) {
            PdfStyle.NORMAL -> formatNormalCustomReport(report, template, currencySymbol)
            PdfStyle.MINIMAL -> formatMinimalCustomReport(report, template, currencySymbol)
            PdfStyle.ADVANCED -> formatAdvancedCustomReport(report, template, currencySymbol)
        }
    }

    /** NORMAL style: the v1.2 formatted text report, unchanged. */
    private fun formatNormalCustomReport(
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

    // ---- MINIMAL style: plain "Label: value" lines ----

    /**
     * MINIMAL style: the same sections and filters as NORMAL, but plain
     * black-on-white text — no divider art, no bars, no padding columns.
     * The transaction list is simple: one "date title +/-amount" line each.
     */
    private fun formatMinimalCustomReport(
        report: ShareReportData,
        template: ReportTemplate,
        currencySymbol: String
    ): String {
        val sb = StringBuilder()
        val months = minimalMonths(report)
        val multiMonth = months.size > 1
        val sections = template.sections

        sb.appendLine(report.title)
        sb.appendLine(report.periodLabel)
        sb.appendLine()

        if (multiMonth) {
            appendMinimalTotals(sb, sections, report.incomeMinor, report.expenseMinor, report.savingsMinor, currencySymbol)
            appendMinimalCategories(sb, sections, report.categoryBreakdown, report.expenseMinor, currencySymbol)
            if (ReportSection.MONTHLY_TREND in sections) {
                for (point in report.monthlyTrend) {
                    sb.appendLine(
                        "${point.monthLabel}: In ${formatMoney(point.incomeMinor, currencySymbol)}, " +
                            "Out ${formatMoney(point.expenseMinor, currencySymbol)}"
                    )
                }
                if (report.monthlyTrend.isNotEmpty()) sb.appendLine()
            }
        }

        for (month in months) {
            if (multiMonth) {
                sb.appendLine(month.monthLabel)
                sb.appendLine()
            }
            appendMinimalTotals(sb, sections, month.incomeMinor, month.expenseMinor, month.savingsMinor, currencySymbol)
            appendMinimalCategories(
                sb, sections,
                month.categoryBreakdown.map { it.name to it.amountMinor },
                month.expenseMinor, currencySymbol
            )
            if (ReportSection.TOP_TRANSACTIONS in sections) {
                sb.appendLine("Transactions:")
                if (month.transactions.isEmpty()) {
                    sb.appendLine("No transactions in this period.")
                } else {
                    for (tx in month.transactions) {
                        sb.appendLine("${tx.dateLabel}  ${tx.title}  ${signedAmount(tx, currencySymbol)}")
                    }
                }
                sb.appendLine()
            }
        }

        appendMinimalPlans(sb, sections, report, currencySymbol)

        sb.appendLine("HisabFlow")
        return sb.toString()
    }

    private fun appendMinimalTotals(
        sb: StringBuilder,
        sections: List<ReportSection>,
        incomeMinor: Long,
        expenseMinor: Long,
        savingsMinor: Long,
        currencySymbol: String
    ) {
        if (ReportSection.SUMMARY in sections) {
            sb.appendLine("Total income: ${formatMoney(incomeMinor, currencySymbol)}")
            sb.appendLine("Total expense: ${formatMoney(expenseMinor, currencySymbol)}")
            sb.appendLine("Net savings: ${formatMoney(savingsMinor, currencySymbol)}")
            if (incomeMinor > 0) {
                val rate = "%.1f%%".format(
                    FinanceCalculator.savingsRate(incomeMinor, expenseMinor) * 100.0
                )
                sb.appendLine("Savings rate: $rate")
            }
            sb.appendLine()
        } else if (ReportSection.INCOME_EXPENSE in sections) {
            sb.appendLine("Total income: ${formatMoney(incomeMinor, currencySymbol)}")
            sb.appendLine("Total expense: ${formatMoney(expenseMinor, currencySymbol)}")
            sb.appendLine()
        }
    }

    private fun appendMinimalCategories(
        sb: StringBuilder,
        sections: List<ReportSection>,
        categoryBreakdown: List<Pair<String, Long>>,
        expenseMinor: Long,
        currencySymbol: String
    ) {
        if (ReportSection.CATEGORY_BREAKDOWN !in sections) return
        sb.appendLine("Spending by category:")
        if (categoryBreakdown.isEmpty()) {
            sb.appendLine("No expenses in this period.")
        } else {
            for ((name, amount) in categoryBreakdown) {
                val pct = if (expenseMinor > 0) {
                    "%.1f%%".format(amount.toDouble() / expenseMinor.toDouble() * 100.0)
                } else {
                    "—"
                }
                sb.appendLine("$name: ${formatMoney(amount, currencySymbol)} ($pct)")
            }
            sb.appendLine("Total: ${formatMoney(expenseMinor, currencySymbol)}")
        }
        sb.appendLine()
    }

    private fun appendMinimalPlans(
        sb: StringBuilder,
        sections: List<ReportSection>,
        report: ShareReportData,
        currencySymbol: String
    ) {
        if (ReportSection.MONTHLY_TREND in sections && report.monthlyTrend.isNotEmpty()) {
            sb.appendLine("Monthly trend:")
            for (point in report.monthlyTrend) {
                sb.appendLine(
                    "${point.monthLabel}: In ${formatMoney(point.incomeMinor, currencySymbol)}, " +
                        "Out ${formatMoney(point.expenseMinor, currencySymbol)}"
                )
            }
            sb.appendLine()
        }
        if (ReportSection.BUDGETS in sections) {
            sb.appendLine("Budgets:")
            if (report.budgetRows.isEmpty()) {
                sb.appendLine("No budgets in this period.")
            } else {
                for (budget in report.budgetRows) {
                    sb.appendLine(
                        "${budget.categoryName} (${budget.monthKey}): " +
                            "${formatMoney(budget.spentMinor, currencySymbol)} / " +
                            formatMoney(budget.limitMinor, currencySymbol)
                    )
                }
            }
            sb.appendLine()
        }
        if (ReportSection.GOALS in sections) {
            sb.appendLine("Goals:")
            if (report.goalRows.isEmpty()) {
                sb.appendLine("No savings goals yet.")
            } else {
                for (goal in report.goalRows) {
                    sb.appendLine(
                        "${goal.name}: ${formatMoney(goal.savedMinor, currencySymbol)} / " +
                            formatMoney(goal.targetMinor, currencySymbol)
                    )
                }
            }
            sb.appendLine()
        }
        if (ReportSection.NOTES in sections) {
            sb.appendLine("Notes:")
            if (report.noteRows.isEmpty()) {
                sb.appendLine("No notes in this period.")
            } else {
                for (note in report.noteRows) {
                    val amountSuffix = note.amountMinor?.let {
                        " · ${formatMoney(it, currencySymbol)}"
                    } ?: ""
                    sb.appendLine("${note.dateLabel}  ${note.title}$amountSuffix")
                    if (note.body.isNotBlank()) sb.appendLine(note.body)
                }
            }
            sb.appendLine()
        }
    }

    /** Months in scope, with the same never-empty fallback as the PDF. */
    private fun minimalMonths(report: ShareReportData): List<MonthReportData> {
        return report.monthPages.ifEmpty {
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
    }

    // ---- ADVANCED style: full Bengali text report ----

    /**
     * ADVANCED style: the text mirror of the Bengali PDF — Bengali digits,
     * month/weekday names and labels, daily table, the full transaction
     * list with running balances, and the verification equations. Same
     * sections and filters as the other styles; same shared math
     * ([AdvancedReportMath]) as the PDF, so the two always agree.
     */
    private fun formatAdvancedCustomReport(
        report: ShareReportData,
        template: ReportTemplate,
        currencySymbol: String
    ): String {
        val sb = StringBuilder()
        val months = minimalMonths(report)
        val sections = template.sections
        val allTx = months.flatMap { it.transactions }
        val period = if (allTx.isEmpty()) {
            advancedFooterLabel(report)
        } else {
            val dates = allTx.map { it.dateLabel }.sorted()
            BengaliFormat.formatBengaliDateRange(dates.first(), dates.last(), dates.distinct().size)
        }

        sb.appendLine("Rakibul | HisabFlow · ব্যক্তিগত আয়-খরচের হিসাব")
        sb.appendLine("মাসিক রিপোর্ট | $period")
        sb.appendLine()

        for (month in months) {
            if (months.size > 1) {
                sb.appendLine(BengaliFormat.monthKeyToBengali(month.monthKey))
                sb.appendLine()
            }
            val txs = month.transactions
            val (incomeCount, expenseCount) = AdvancedReportMath.countByType(txs)
            val daily = AdvancedReportMath.dailySummaries(txs)
            if (ReportSection.SUMMARY in sections) {
                sb.appendLine("সারসংক্ষেপ")
                sb.appendLine(
                    "মোট আয়: ${BengaliFormat.formatBengaliMoney(month.incomeMinor, currencySymbol)} " +
                        "(${BengaliFormat.formatBengaliCount(incomeCount)}টি)"
                )
                sb.appendLine(
                    "মোট খরচ: ${BengaliFormat.formatBengaliMoney(month.expenseMinor, currencySymbol)} " +
                        "(${BengaliFormat.formatBengaliCount(expenseCount)}টি)"
                )
                sb.appendLine(
                    "নিট সঞ্চয়: ${BengaliFormat.formatBengaliMoney(month.savingsMinor, currencySymbol)}"
                )
                sb.appendLine(
                    "সঞ্চয়ের হার: ${BengaliFormat.formatBengaliPercent(FinanceCalculator.savingsRate(month.incomeMinor, month.expenseMinor))}"
                )
                sb.appendLine(
                    "দৈনিক গড় আয়: ${BengaliFormat.formatBengaliMoney(AdvancedReportMath.dailyAverage(month.incomeMinor, daily.size), currencySymbol)}"
                )
                sb.appendLine(
                    "দৈনিক গড় খরচ: ${BengaliFormat.formatBengaliMoney(AdvancedReportMath.dailyAverage(month.expenseMinor, daily.size), currencySymbol)}"
                )
                val biggestIncome = txs.filter { it.type == "INCOME" }.maxByOrNull { it.amountMinor }
                val biggestExpense = txs.filter { it.type == "EXPENSE" }.maxByOrNull { it.amountMinor }
                if (biggestIncome != null) {
                    sb.appendLine(
                        "সবচেয়ে বড় আয়: ${biggestIncome.title} — " +
                            BengaliFormat.formatBengaliMoney(biggestIncome.amountMinor, currencySymbol)
                    )
                }
                if (biggestExpense != null) {
                    sb.appendLine(
                        "সবচেয়ে বড় খরচ: ${biggestExpense.title} — " +
                            BengaliFormat.formatBengaliMoney(biggestExpense.amountMinor, currencySymbol)
                    )
                }
                sb.appendLine(advancedOneLineSummary(month, currencySymbol))
                sb.appendLine()
            }
            if (ReportSection.INCOME_EXPENSE in sections) {
                sb.appendLine("আয় বনাম খরচ এক নজরে")
                val max = maxOf(month.incomeMinor, month.expenseMinor).coerceAtLeast(1L)
                sb.appendLine(
                    "আয়: ${BengaliFormat.formatBengaliMoney(month.incomeMinor, currencySymbol)} " +
                        textBar(month.incomeMinor.toFloat() / max.toFloat())
                )
                sb.appendLine(
                    "খরচ: ${BengaliFormat.formatBengaliMoney(month.expenseMinor, currencySymbol)} " +
                        textBar(month.expenseMinor.toFloat() / max.toFloat())
                )
                sb.appendLine()
            }
            if (ReportSection.CATEGORY_BREAKDOWN in sections) {
                sb.appendLine("খরচের বিভাজন")
                if (month.categoryBreakdown.isEmpty()) {
                    sb.appendLine("এই সময়ে কোনো খরচ নেই।")
                } else {
                    for (row in month.categoryBreakdown) {
                        val pct = if (month.expenseMinor > 0) {
                            BengaliFormat.formatBengaliPercent(
                                row.amountMinor.toDouble() / month.expenseMinor.toDouble()
                            )
                        } else {
                            "—"
                        }
                        sb.appendLine(
                            "${row.name}: ${BengaliFormat.formatBengaliMoney(row.amountMinor, currencySymbol)} ($pct)"
                        )
                    }
                    sb.appendLine(
                        "মোট খরচ: ${BengaliFormat.formatBengaliMoney(month.expenseMinor, currencySymbol)}"
                    )
                }
                sb.appendLine()
            }
            if (ReportSection.MONTHLY_TREND in sections) {
                sb.appendLine("দিনভিত্তিক বিশ্লেষণ")
                if (daily.isEmpty()) {
                    sb.appendLine("এই মাসে কোনো লেনদেন নেই।")
                } else {
                    for (day in daily) {
                        sb.appendLine(
                            "${BengaliFormat.formatBengaliDate(day.dateLabel)}, ${day.weekday}: " +
                                "আয় ${BengaliFormat.formatBengaliMoney(day.incomeMinor, currencySymbol)} · " +
                                "খরচ ${BengaliFormat.formatBengaliMoney(day.expenseMinor, currencySymbol)} · " +
                                "নিট ${BengaliFormat.formatBengaliMoney(day.netMinor, currencySymbol)} · " +
                                "ব্যালান্স ${BengaliFormat.formatBengaliMoney(day.runningBalanceMinor, currencySymbol)}"
                        )
                    }
                    val food = month.categoryBreakdown.firstOrNull {
                        it.name.contains("food", ignoreCase = true) ||
                            it.name.contains("খাবার")
                    }
                    if (food != null && month.expenseMinor > 0) {
                        val pct = BengaliFormat.formatBengaliPercent(
                            food.amountMinor.toDouble() / month.expenseMinor.toDouble()
                        )
                        sb.appendLine(
                            "খাবারের খরচ: ${BengaliFormat.formatBengaliMoney(food.amountMinor, currencySymbol)} " +
                                "(মোট খরচের $pct)"
                        )
                    }
                    val sources = AdvancedReportMath.incomeSources(txs)
                    if (sources.isNotEmpty()) {
                        sb.appendLine("আয়ের উৎস:")
                        for (source in sources) {
                            sb.appendLine(
                                "${source.title}: ${BengaliFormat.formatBengaliMoney(source.amountMinor, currencySymbol)} " +
                                    "(${BengaliFormat.formatBengaliCount(source.count)}টি)"
                            )
                        }
                    }
                }
                sb.appendLine()
            }
            if (ReportSection.TOP_TRANSACTIONS in sections) {
                sb.appendLine("লেনদেনের তালিকা")
                if (txs.isEmpty()) {
                    sb.appendLine("এই মাসে কোনো লেনদেন নেই।")
                } else {
                    val balances = AdvancedReportMath.runningBalanceByIndex(txs)
                    val grouped = txs.withIndex().groupBy { it.value.dateLabel }
                        .toSortedMap(compareByDescending { it })
                    for ((date, rows) in grouped) {
                        sb.appendLine(
                            "${BengaliFormat.formatBengaliDate(date)}, " +
                                BengaliFormat.weekdayNameForDate(date)
                        )
                        for ((index, tx) in rows) {
                            val sign = when (tx.type) {
                                "INCOME" -> "+"
                                "EXPENSE" -> "−"
                                else -> ""
                            }
                            val balance = balances[index] ?: 0L
                            sb.appendLine(
                                "${tx.title}  $sign${BengaliFormat.formatBengaliMoney(tx.amountMinor, currencySymbol)} · " +
                                    "ব্যালান্স ${BengaliFormat.formatBengaliMoney(balance, currencySymbol)}"
                            )
                        }
                    }
                }
                sb.appendLine()
            }
        }

        if (ReportSection.MONTHLY_TREND in sections) {
            sb.appendLine("মাসিক ধারা")
            if (report.monthlyTrend.isEmpty()) {
                sb.appendLine("মাসিক ধারার তথ্য নেই।")
            } else {
                for (point in report.monthlyTrend) {
                    sb.appendLine(
                        "${BengaliFormat.monthKeyToBengali(point.monthKey)}: " +
                            "আয় ${BengaliFormat.formatBengaliMoney(point.incomeMinor, currencySymbol)} · " +
                            "খরচ ${BengaliFormat.formatBengaliMoney(point.expenseMinor, currencySymbol)}"
                    )
                }
            }
            sb.appendLine()
        }
        if (ReportSection.BUDGETS in sections) {
            sb.appendLine("বাজেটের অবস্থা")
            if (report.budgetRows.isEmpty()) {
                sb.appendLine("এই সময়ে কোনো বাজেট নেই।")
            } else {
                for (budget in report.budgetRows) {
                    val pct = if (budget.limitMinor > 0) {
                        BengaliFormat.formatBengaliPercent(
                            budget.spentMinor.toDouble() / budget.limitMinor.toDouble()
                        )
                    } else {
                        "—"
                    }
                    sb.appendLine(
                        "${budget.categoryName} · ${BengaliFormat.monthKeyToBengali(budget.monthKey)} ($pct): " +
                            "${BengaliFormat.formatBengaliMoney(budget.spentMinor, currencySymbol)} / " +
                            BengaliFormat.formatBengaliMoney(budget.limitMinor, currencySymbol)
                    )
                }
            }
            sb.appendLine()
        }
        if (ReportSection.GOALS in sections) {
            sb.appendLine("লক্ষ্যের অবস্থা")
            if (report.goalRows.isEmpty()) {
                sb.appendLine("এখনো কোনো সঞ্চয়ের লক্ষ্য নেই।")
            } else {
                for (goal in report.goalRows) {
                    val pct = if (goal.targetMinor > 0) {
                        BengaliFormat.formatBengaliPercent(
                            goal.savedMinor.toDouble() / goal.targetMinor.toDouble()
                        )
                    } else {
                        "—"
                    }
                    sb.appendLine(
                        "${goal.name} ($pct): " +
                            "${BengaliFormat.formatBengaliMoney(goal.savedMinor, currencySymbol)} / " +
                            BengaliFormat.formatBengaliMoney(goal.targetMinor, currencySymbol)
                    )
                }
            }
            sb.appendLine()
        }
        if (ReportSection.NOTES in sections) {
            sb.appendLine("নোট")
            if (report.noteRows.isEmpty()) {
                sb.appendLine("এই সময়ে কোনো নোট নেই।")
            } else {
                for (note in report.noteRows) {
                    val amountSuffix = note.amountMinor?.let {
                        " · ${BengaliFormat.formatBengaliMoney(it, currencySymbol)}"
                    } ?: ""
                    sb.appendLine(
                        "${BengaliFormat.formatBengaliDate(note.dateLabel)}  ${note.title}$amountSuffix"
                    )
                    if (note.body.isNotBlank()) sb.appendLine(note.body)
                }
            }
            sb.appendLine()
        }

        val overallDaily = AdvancedReportMath.dailySummaries(allTx)
        val verification = AdvancedReportMath.verify(
            incomeMinor = report.incomeMinor,
            expenseMinor = report.expenseMinor,
            savingsMinor = report.savingsMinor,
            categoryAmounts = report.categoryBreakdown.map { it.second },
            daily = overallDaily
        )
        sb.appendLine("হিসাব মিলিয়ে দেখা")
        appendVerificationLine(
            sb, "আয় − খরচ = সঞ্চয়",
            "${BengaliFormat.formatBengaliMoney(report.incomeMinor, currencySymbol)} − " +
                "${BengaliFormat.formatBengaliMoney(report.expenseMinor, currencySymbol)} = " +
                BengaliFormat.formatBengaliMoney(report.savingsMinor, currencySymbol),
            verification.incomeMinusExpenseEqualsSavings
        )
        appendVerificationLine(
            sb, "খরচের বিভাজনের যোগফল = মোট খরচ",
            "${BengaliFormat.formatBengaliMoney(report.categoryBreakdown.sumOf { it.second }, currencySymbol)} = " +
                BengaliFormat.formatBengaliMoney(report.expenseMinor, currencySymbol),
            verification.categorySumEqualsExpense
        )
        appendVerificationLine(
            sb, "দৈনিক যোগফল = মোট",
            "আয় ${BengaliFormat.formatBengaliMoney(overallDaily.sumOf { it.incomeMinor }, currencySymbol)}, " +
                "খরচ ${BengaliFormat.formatBengaliMoney(overallDaily.sumOf { it.expenseMinor }, currencySymbol)}",
            verification.dailySumsEqualTotals
        )
        appendVerificationLine(
            sb, "শেষ ব্যালান্স = সঞ্চয়",
            "${BengaliFormat.formatBengaliMoney(overallDaily.lastOrNull()?.runningBalanceMinor ?: 0L, currencySymbol)} = " +
                BengaliFormat.formatBengaliMoney(report.savingsMinor, currencySymbol),
            verification.finalBalanceEqualsSavings
        )
        appendVerificationLine(
            sb, "সঞ্চয়ের হার",
            BengaliFormat.formatBengaliPercent(verification.savingsRate),
            true
        )
        sb.appendLine()

        sb.appendLine("শব্দের মানে ও হিসাবের নিয়ম")
        sb.appendLine("আয় — এই সময়ে পাওয়া মোট টাকা।")
        sb.appendLine("খরচ — এই সময়ে ব্যয় করা মোট টাকা।")
        sb.appendLine("নিট সঞ্চয় — আয় − খরচ।")
        sb.appendLine("সঞ্চয়ের হার — সঞ্চয় ÷ আয় × ১০০।")
        sb.appendLine("চলমান ব্যালান্স — প্রতিটি লেনদেনের পর জমা থাকা টাকা।")
        sb.appendLine("দৈনিক গড় — মোট ÷ দিনের সংখ্যা।")
        sb.appendLine()

        sb.appendLine("Rakibul · ${advancedFooterLabel(report)} রিপোর্ট, তথ্যসূত্র: HisabFlow")
        return sb.toString()
    }

    private fun appendVerificationLine(
        sb: StringBuilder,
        label: String,
        equation: String,
        matches: Boolean
    ) {
        sb.appendLine("$label: $equation  (${if (matches) "মিলেছে" else "মেলেনি"})")
    }

    /** One-line Bengali summary for a month, from that month's real numbers. */
    private fun advancedOneLineSummary(month: MonthReportData, currencySymbol: String): String {
        val income = BengaliFormat.formatBengaliMoney(month.incomeMinor, currencySymbol)
        val expense = BengaliFormat.formatBengaliMoney(month.expenseMinor, currencySymbol)
        val savings = BengaliFormat.formatBengaliMoney(month.savingsMinor, currencySymbol)
        if (month.incomeMinor <= 0) {
            return "এই সময়ে কোনো আয় হয়নি; মোট খরচ $expense।"
        }
        val rate = BengaliFormat.formatBengaliPercent(
            FinanceCalculator.savingsRate(month.incomeMinor, month.expenseMinor)
        )
        return "এই সময়ে মোট আয় $income, মোট খরচ $expense, তাই নিট সঞ্চয় $savings — আয়ের $rate সঞ্চয় হয়েছে।"
    }

    /** "নভেম্বর ২০২৬" for one month, or the Bengali date range otherwise. */
    private fun advancedFooterLabel(report: ShareReportData): String {
        val months = report.monthPages
        if (months.size == 1) return BengaliFormat.monthKeyToBengali(months[0].monthKey)
        val allTx = months.flatMap { it.transactions }
        if (allTx.isEmpty()) return report.periodLabel
        val dates = allTx.map { it.dateLabel }.sorted()
        return BengaliFormat.formatBengaliDateRange(dates.first(), dates.last(), dates.distinct().size)
    }
}
