package com.rakibul.hisabflow.util

import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.Category
import com.rakibul.hisabflow.data.database.entity.Transaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * CSV / report generation for the Export screen.
 *
 * CSV output is UTF-8 with a BOM (so Excel opens it correctly) and RFC 4180
 * escaping. Amounts are written as plain major-unit numbers with 2 decimals.
 * The HTML report is a printable report file — it is labelled HTML, never PDF.
 */
object CsvExporter {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    /** Escape one CSV field per RFC 4180. */
    fun escape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') ||
            value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    fun transactionsToCsv(
        transactions: List<Transaction>,
        accountsById: Map<Long, Account>,
        categoriesById: Map<Long, Category>
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for Excel.
        sb.append("Date,Title,Type,Category,Account,Amount,Merchant,Reference,Description\n")
        for (tx in transactions) {
            val row = listOf(
                dateFormat.format(Date(tx.dateEpochMillis)),
                tx.title,
                tx.type,
                categoriesById[tx.categoryId]?.name ?: "",
                accountsById[tx.accountId]?.name ?: "",
                "%.2f".format(tx.amountMinor / 100.0),
                tx.merchant,
                tx.reference,
                tx.description
            ).joinToString(",") { escape(it) }
            sb.append(row).append('\n')
        }
        return sb.toString()
    }

    /** Monthly totals report: one row per month with income, expense and net. */
    fun monthlyReportCsv(months: List<MonthlyTotal>): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("Month,Income,Expense,Net\n")
        for (m in months) {
            sb.append(
                listOf(
                    m.monthKey,
                    "%.2f".format(m.incomeMinor / 100.0),
                    "%.2f".format(m.expenseMinor / 100.0),
                    "%.2f".format((m.incomeMinor - m.expenseMinor) / 100.0)
                ).joinToString(",")
            ).append('\n')
        }
        return sb.toString()
    }

    data class MonthlyTotal(val monthKey: String, val incomeMinor: Long, val expenseMinor: Long)

    /**
     * A well-formatted, printable HTML report. Open it in a browser and use
     * Print -> Save as PDF to get a PDF. This file itself is HTML, not a PDF.
     */
    fun reportToHtml(
        title: String,
        generatedAt: String,
        currencySymbol: String,
        totalIncomeMinor: Long,
        totalExpenseMinor: Long,
        transactions: List<Transaction>,
        accountsById: Map<Long, Account>
    ): String {
        val rows = transactions.joinToString("\n") { tx ->
            val account = escapeHtml(accountsById[tx.accountId]?.name ?: "")
            "<tr><td>${dateFormat.format(Date(tx.dateEpochMillis))}</td>" +
                "<td>${escapeHtml(tx.title)}</td><td>${tx.type}</td>" +
                "<td>$account</td>" +
                "<td>${formatMoney(tx.amountMinor, currencySymbol)}</td></tr>"
        }
        return """
            <!DOCTYPE html>
            <html><head><meta charset="utf-8">
            <title>${escapeHtml(title)}</title>
            <style>
              body { font-family: sans-serif; margin: 32px; color: #111; }
              h1 { font-size: 22px; } table { border-collapse: collapse; width: 100%; }
              th, td { border: 1px solid #ccc; padding: 6px 8px; text-align: left; font-size: 14px; }
              th { background: #eee; }
            </style></head><body>
            <h1>${escapeHtml(title)}</h1>
            <p>HisabFlow report &mdash; generated $generatedAt. All amounts in $currencySymbol.</p>
            <p>Total income: <b>${formatMoney(totalIncomeMinor, currencySymbol)}</b><br>
            Total expense: <b>${formatMoney(totalExpenseMinor, currencySymbol)}</b><br>
            Net: <b>${formatMoney(totalIncomeMinor - totalExpenseMinor, currencySymbol)}</b></p>
            <table><tr><th>Date</th><th>Title</th><th>Type</th><th>Account</th><th>Amount</th></tr>
            $rows
            </table>
            <p>Generated on-device by HisabFlow. No data leaves your device.</p>
            </body></html>
        """.trimIndent()
    }

    private fun escapeHtml(value: String): String = value
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;")
}
