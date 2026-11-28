package com.rakibul.hisabflow.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.rakibul.hisabflow.domain.FinanceCalculator
import com.rakibul.hisabflow.ui.viewmodel.ReportBudgetRow
import com.rakibul.hisabflow.ui.viewmodel.ReportGoalRow
import com.rakibul.hisabflow.ui.viewmodel.MonthReportData
import com.rakibul.hisabflow.ui.viewmodel.NoteRow
import com.rakibul.hisabflow.ui.viewmodel.ShareReportData
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Rich, colourful, multi-page PDF reports built with ONLY
 * android.graphics.pdf.PdfDocument — no extra library, fully offline.
 * The file is written to the app cache directory and shared via
 * [ShareHelper] (FileProvider).
 *
 * Layout mirrors the Analytics screen: summary, income-vs-expense bars,
 * category bars in each category's real colour, monthly-trend bars,
 * budgets / goals / notes. Colours: income green, expense red-pink,
 * savings cyan, gradient header band (blue → purple → pink, like the app).
 * Every page carries a diagonal translucent "Rakibul" watermark and a
 * "Page X of Y" footer.
 *
 * MULTI-PAGE: when the report covers several months, the first page is a
 * cover/summary page and EACH MONTH gets its own page run (month summary +
 * its transactions, with a header showing that month) — months are never
 * crammed onto one page. A month with many transactions continues onto
 * extra pages for that month.
 *
 * Pagination is exact, not estimated: the report is built as runs of rows
 * (one row = one line), each run is chunked with
 * [ReportPagination.splitRowCounts], and the document is rendered twice —
 * the first pass counts the pages, the second draws "Page X of Y" with the
 * real total. All money is Long minor units, formatted with [formatMoney];
 * every number comes from Room via the caller — no fake data. No emoji.
 */
object PdfReportGenerator {

    // A4 at 72 dpi, in points.
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 48f
    private const val CONTENT_W = PAGE_W - 2 * MARGIN
    private const val RIGHT_EDGE = PAGE_W - MARGIN

    private const val TITLE_SIZE = 19f
    private const val SUBTITLE_SIZE = 11f
    private const val HEADING_SIZE = 12f
    private const val BODY_SIZE = 11f
    private const val SMALL_SIZE = 9f
    private const val LINE_H = 18f
    private const val HEADER_ROW_H = 20f
    private const val BAR_ROW_H = 20f
    private const val BAND_H = 78f
    private const val CONTENT_TOP_FIRST = 96f
    private const val CONTENT_TOP_CONT = 82f

    // Colours are Long hex literals narrowed with toInt() (0xFF...... does
    // not fit in a Kotlin Int literal), same pattern as the old generator.
    private val INCOME_GREEN = 0xFF2E7D32.toInt()
    private val EXPENSE_PINK = 0xFFD81B60.toInt()
    private val SAVINGS_CYAN = 0xFF00ACC1.toInt()
    private val INK = 0xFF222222.toInt()
    private val MUTED = 0xFF666666.toInt()
    private val TRACK_GREY = 0xFFE0E0E0.toInt()
    private val SECTION_BLUE = 0xFF1E5BFF.toInt()
    private val SECTION_PURPLE = 0xFF7B2FFF.toInt()
    private val SECTION_ORANGE = 0xFFEF6C00.toInt()
    private val SECTION_TEAL = 0xFF00897B.toInt()
    private val SECTION_DARK = 0xFF37474F.toInt()
    private val GRADIENT_START = 0xFF1E5BFF.toInt()
    private val GRADIENT_MID = 0xFF7B2FFF.toInt()
    private val GRADIENT_END = 0xFFFF2E9A.toInt()

    // ---- paints ----

    private fun paint(size: Float, color: Int, bold: Boolean = false) = Paint().apply {
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        textSize = size
        isAntiAlias = true
        this.color = color
    }

    private fun fillPaint(color: Int) = Paint().apply {
        isAntiAlias = true
        this.color = color
        style = Paint.Style.FILL
    }

    // ---- row model: one row = one line of the report ----

    private sealed interface PdfRow {
        /** Vertical space this row occupies. */
        fun height(): Float = LINE_H
    }

    /** Coloured section header band with white bold text. */
    private data class HeaderRow(val title: String, val color: Int) : PdfRow {
        override fun height(): Float = HEADER_ROW_H
    }

    private data class MoneyRow(
        val label: String,
        val value: String,
        val color: Int = INK,
        val bold: Boolean = false
    ) : PdfRow

    private data class TextRow(
        val text: String,
        val color: Int = INK,
        val bold: Boolean = false
    ) : PdfRow

    /** Label + horizontal bar + right-aligned value. */
    private data class BarRow(
        val label: String,
        val value: String,
        val fraction: Float,
        val color: Int
    ) : PdfRow {
        override fun height(): Float = BAR_ROW_H
    }

    private object GapRow : PdfRow

    /** One page run: a cover, one month, the trend, or the plans section. */
    private data class RowRun(
        val title: String,
        val subtitle: String?,
        val rows: List<PdfRow>
    )

    // ---- public entry points ----

    /**
     * Legacy single-scope entry point (used by the Home / Analytics share
     * dialog): builds a one-month-style report from the given numbers with
     * the default template, then delegates to [generateCustomReportPdf].
     */
    fun generateMonthlyReportPdf(
        context: Context,
        title: String,
        periodLabel: String,
        incomeMinor: Long,
        expenseMinor: Long,
        savingsMinor: Long,
        categoryBreakdown: List<Pair<String, Long>>,
        topTransactions: List<ReportTransactionRow>,
        currencySymbol: String
    ): File {
        val month = MonthReportData(
            monthKey = periodLabel,
            monthLabel = periodLabel,
            incomeMinor = incomeMinor,
            expenseMinor = expenseMinor,
            savingsMinor = savingsMinor,
            categoryBreakdown = categoryBreakdown.map { (name, amount) ->
                com.rakibul.hisabflow.ui.viewmodel.CategoryBreakdownRow(
                    name = name, amountMinor = amount, colorArgb = SECTION_PURPLE.toInt()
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
        return generateCustomReportPdf(context, report, ReportTemplate.DEFAULT, currencySymbol)
    }

    /**
     * Full customizable report: sections and filters come from [template],
     * numbers from [report] (Room data loaded by ExportViewModel).
     * Multi-month reports get a cover page plus one page run per month.
     */
    fun generateCustomReportPdf(
        context: Context,
        report: ShareReportData,
        template: ReportTemplate,
        currencySymbol: String
    ): File {
        val generatedAt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date())
        val runs = buildRuns(report, template, currencySymbol)
        // Pass 1 counts the pages; pass 2 draws the real "Page X of Y".
        // Rendering is deterministic, so both passes lay out identically.
        val (firstDoc, countedPages) = renderDocument(runs, totalPages = null, generatedAt = generatedAt)
        firstDoc.close()
        val (doc, _) = renderDocument(runs, totalPages = countedPages, generatedAt = generatedAt)
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "hisabflow-report-$stamp.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    // ---- building the row runs ----

    private fun buildRuns(
        report: ShareReportData,
        template: ReportTemplate,
        currencySymbol: String
    ): List<RowRun> {
        val sections = template.sections
        val months = report.monthPages.ifEmpty {
            // No transactions in scope: one synthetic month page from the
            // overall numbers, so the report is never an empty document.
            listOf(
                MonthReportData(
                    monthKey = report.periodLabel,
                    monthLabel = report.periodLabel,
                    incomeMinor = report.incomeMinor,
                    expenseMinor = report.expenseMinor,
                    savingsMinor = report.savingsMinor,
                    categoryBreakdown = report.categoryBreakdown.map { (name, amount) ->
                        com.rakibul.hisabflow.ui.viewmodel.CategoryBreakdownRow(
                            name = name, amountMinor = amount, colorArgb = SECTION_PURPLE.toInt()
                        )
                    },
                    transactions = report.topTransactions
                )
            )
        }
        val multiMonth = months.size > 1
        val runs = mutableListOf<RowRun>()
        if (multiMonth) {
            runs += coverRun(report, sections, currencySymbol)
        }
        for (month in months) {
            runs += monthRun(month, sections, currencySymbol)
        }
        trendRun(report, sections, currencySymbol)?.let { runs += it }
        plansRun(report, sections, currencySymbol)?.let { runs += it }
        return runs
    }

    /** Cover/summary page for multi-month reports. */
    private fun coverRun(
        report: ShareReportData,
        sections: List<ReportSection>,
        currencySymbol: String
    ): RowRun {
        val rows = mutableListOf<PdfRow>()
        for (section in sections) {
            when (section) {
                ReportSection.SUMMARY ->
                    rows += summaryRows(report.incomeMinor, report.expenseMinor, report.savingsMinor, currencySymbol)
                ReportSection.INCOME_EXPENSE ->
                    rows += incomeExpenseRows(report.incomeMinor, report.expenseMinor, currencySymbol)
                ReportSection.CATEGORY_BREAKDOWN ->
                    rows += categoryRows(overallCategoryRows(report), report.expenseMinor, currencySymbol)
                ReportSection.TOP_TRANSACTIONS ->
                    rows += topTransactionRows(report.topTransactions, currencySymbol)
                else -> Unit // Trend and plans get their own runs below.
            }
        }
        rows += GapRow
        rows += TextRow("Months in this report:", color = MUTED, bold = true)
        for (point in report.monthlyTrend) {
            rows += MoneyRow(
                label = point.monthLabel,
                value = "In ${formatMoney(point.incomeMinor, currencySymbol)}  ·  " +
                    "Out ${formatMoney(point.expenseMinor, currencySymbol)}",
                color = INK
            )
        }
        return RowRun(
            title = report.title,
            subtitle = report.periodLabel,
            rows = rows
        )
    }

    /** One month's page run: month summary + its transactions. */
    private fun monthRun(
        month: MonthReportData,
        sections: List<ReportSection>,
        currencySymbol: String
    ): RowRun {
        val rows = mutableListOf<PdfRow>()
        for (section in sections) {
            when (section) {
                ReportSection.SUMMARY ->
                    rows += summaryRows(month.incomeMinor, month.expenseMinor, month.savingsMinor, currencySymbol)
                ReportSection.INCOME_EXPENSE ->
                    rows += incomeExpenseRows(month.incomeMinor, month.expenseMinor, currencySymbol)
                ReportSection.CATEGORY_BREAKDOWN ->
                    rows += categoryRows(month.categoryBreakdown, month.expenseMinor, currencySymbol)
                ReportSection.TOP_TRANSACTIONS ->
                    rows += monthTransactionRows(month.transactions, currencySymbol)
                else -> Unit // Trend and plans live on their own runs.
            }
        }
        return RowRun(title = month.monthLabel, subtitle = "Monthly report", rows = rows)
    }

    /** Monthly-trend run: income/expense bars per month (Analytics mirror). */
    private fun trendRun(
        report: ShareReportData,
        sections: List<ReportSection>,
        currencySymbol: String
    ): RowRun? {
        if (ReportSection.MONTHLY_TREND !in sections) return null
        val points = report.monthlyTrend
        val rows = mutableListOf<PdfRow>()
        rows += HeaderRow("Monthly trend", SAVINGS_CYAN.toInt())
        if (points.isEmpty()) {
            rows += TextRow("No monthly data in this period.")
            return RowRun("Monthly trend", report.periodLabel, rows)
        }
        val max = points.maxOf { maxOf(it.incomeMinor, it.expenseMinor) }.coerceAtLeast(1L)
        for (point in points) {
            rows += BarRow(
                label = "${point.monthLabel} income",
                value = formatMoney(point.incomeMinor, currencySymbol),
                fraction = point.incomeMinor.toFloat() / max.toFloat(),
                color = INCOME_GREEN.toInt()
            )
            rows += BarRow(
                label = "${point.monthLabel} expense",
                value = formatMoney(point.expenseMinor, currencySymbol),
                fraction = point.expenseMinor.toFloat() / max.toFloat(),
                color = EXPENSE_PINK.toInt()
            )
        }
        return RowRun("Monthly trend", report.periodLabel, rows)
    }

    /** Budgets / goals / notes run (own pages, after the month pages). */
    private fun plansRun(
        report: ShareReportData,
        sections: List<ReportSection>,
        currencySymbol: String
    ): RowRun? {
        val rows = mutableListOf<PdfRow>()
        if (ReportSection.BUDGETS in sections) rows += budgetRows(report.budgetRows, currencySymbol)
        if (ReportSection.GOALS in sections) rows += goalRows(report.goalRows, currencySymbol)
        if (ReportSection.NOTES in sections) rows += noteRows(report.noteRows, currencySymbol)
        if (rows.isEmpty()) return null
        return RowRun("Budgets, goals and notes", report.periodLabel, rows)
    }

    // ---- section row builders (shared by cover and month runs) ----

    private fun summaryRows(
        incomeMinor: Long,
        expenseMinor: Long,
        savingsMinor: Long,
        currencySymbol: String
    ): List<PdfRow> {
        val rows = mutableListOf<PdfRow>()
        rows += HeaderRow("Summary", SECTION_BLUE.toInt())
        rows += MoneyRow("Total income", formatMoney(incomeMinor, currencySymbol), INCOME_GREEN.toInt())
        rows += MoneyRow("Total expense", formatMoney(expenseMinor, currencySymbol), EXPENSE_PINK.toInt())
        rows += MoneyRow("Net savings", formatMoney(savingsMinor, currencySymbol), SAVINGS_CYAN.toInt(), bold = true)
        if (incomeMinor > 0) {
            val rate = FinanceCalculator.savingsRate(incomeMinor, expenseMinor) * 100.0
            rows += TextRow("Savings rate: %.1f%%".format(rate), color = MUTED)
        }
        rows += GapRow
        return rows
    }

    private fun incomeExpenseRows(
        incomeMinor: Long,
        expenseMinor: Long,
        currencySymbol: String
    ): List<PdfRow> {
        val rows = mutableListOf<PdfRow>()
        rows += HeaderRow("Income vs Expense", INCOME_GREEN.toInt())
        val max = maxOf(incomeMinor, expenseMinor).coerceAtLeast(1L)
        rows += BarRow(
            "Income", formatMoney(incomeMinor, currencySymbol),
            incomeMinor.toFloat() / max.toFloat(), INCOME_GREEN.toInt()
        )
        rows += BarRow(
            "Expense", formatMoney(expenseMinor, currencySymbol),
            expenseMinor.toFloat() / max.toFloat(), EXPENSE_PINK.toInt()
        )
        rows += GapRow
        return rows
    }

    private fun categoryRows(
        breakdown: List<com.rakibul.hisabflow.ui.viewmodel.CategoryBreakdownRow>,
        expenseMinor: Long,
        currencySymbol: String
    ): List<PdfRow> {
        val rows = mutableListOf<PdfRow>()
        rows += HeaderRow("Spending by category", SECTION_PURPLE.toInt())
        if (breakdown.isEmpty()) {
            rows += TextRow("No expenses in this period.")
        } else {
            val max = breakdown.maxOf { it.amountMinor }.coerceAtLeast(1L)
            for (row in breakdown) {
                val pct = if (expenseMinor > 0) {
                    "%.1f%%".format(row.amountMinor.toDouble() / expenseMinor.toDouble() * 100.0)
                } else {
                    "—"
                }
                rows += BarRow(
                    label = row.name,
                    value = "${formatMoney(row.amountMinor, currencySymbol)}  ($pct)",
                    fraction = row.amountMinor.toFloat() / max.toFloat(),
                    color = row.colorArgb
                )
            }
            rows += MoneyRow("Total", formatMoney(expenseMinor, currencySymbol), INK, bold = true)
        }
        rows += GapRow
        return rows
    }

    /** Overall category bars for the cover: coloured slices summed by name. */
    private fun overallCategoryRows(
        report: ShareReportData
    ): List<com.rakibul.hisabflow.ui.viewmodel.CategoryBreakdownRow> {
        val byName = linkedMapOf<String, com.rakibul.hisabflow.ui.viewmodel.CategoryBreakdownRow>()
        for (month in report.monthPages) {
            for (row in month.categoryBreakdown) {
                val existing = byName[row.name]
                byName[row.name] = if (existing == null) {
                    row
                } else {
                    existing.copy(amountMinor = existing.amountMinor + row.amountMinor)
                }
            }
        }
        val merged = byName.values.sortedByDescending { it.amountMinor }
        if (merged.isNotEmpty()) return merged
        return report.categoryBreakdown.map { (name, amount) ->
            com.rakibul.hisabflow.ui.viewmodel.CategoryBreakdownRow(
                name = name, amountMinor = amount, colorArgb = SECTION_PURPLE.toInt()
            )
        }
    }

    /** Global largest transactions (cover page). */
    private fun topTransactionRows(
        top: List<ReportTransactionRow>,
        currencySymbol: String
    ): List<PdfRow> {
        val rows = mutableListOf<PdfRow>()
        rows += HeaderRow("Top transactions", SECTION_DARK.toInt())
        rows += transactionRows(top, currencySymbol)
        rows += GapRow
        return rows
    }

    /** A month's own transactions, newest first (month page). */
    private fun monthTransactionRows(
        transactions: List<ReportTransactionRow>,
        currencySymbol: String
    ): List<PdfRow> {
        val rows = mutableListOf<PdfRow>()
        rows += HeaderRow("Transactions", SECTION_DARK.toInt())
        rows += transactionRows(transactions, currencySymbol)
        rows += GapRow
        return rows
    }

    private fun transactionRows(
        transactions: List<ReportTransactionRow>,
        currencySymbol: String
    ): List<PdfRow> {
        if (transactions.isEmpty()) return listOf(TextRow("No transactions in this period."))
        return transactions.map { tx ->
            val sign = when (tx.type) {
                "INCOME" -> "+"
                "EXPENSE" -> "-"
                else -> ""
            }
            val color = when (tx.type) {
                "INCOME" -> INCOME_GREEN.toInt()
                "EXPENSE" -> EXPENSE_PINK.toInt()
                else -> INK
            }
            MoneyRow(
                label = "${tx.dateLabel}  ${tx.title}",
                value = sign + formatMoney(tx.amountMinor, currencySymbol),
                color = color
            )
        }
    }

    private fun budgetRows(budgets: List<ReportBudgetRow>, currencySymbol: String): List<PdfRow> {
        val rows = mutableListOf<PdfRow>()
        rows += HeaderRow("Budgets", SECTION_ORANGE.toInt())
        if (budgets.isEmpty()) {
            rows += TextRow("No budgets in this period.")
        } else {
            for (budget in budgets) {
                val fraction = if (budget.limitMinor > 0) {
                    (budget.spentMinor.toFloat() / budget.limitMinor.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val over = budget.limitMinor > 0 && budget.spentMinor > budget.limitMinor
                rows += BarRow(
                    label = "${budget.categoryName} · ${budget.monthKey}",
                    value = "${formatMoney(budget.spentMinor, currencySymbol)} / " +
                        formatMoney(budget.limitMinor, currencySymbol),
                    fraction = fraction,
                    color = if (over) EXPENSE_PINK.toInt() else budget.colorArgb
                )
            }
        }
        rows += GapRow
        return rows
    }

    private fun goalRows(goals: List<ReportGoalRow>, currencySymbol: String): List<PdfRow> {
        val rows = mutableListOf<PdfRow>()
        rows += HeaderRow("Goals", SECTION_PURPLE.toInt())
        if (goals.isEmpty()) {
            rows += TextRow("No savings goals yet.")
        } else {
            for (goal in goals) {
                val fraction = if (goal.targetMinor > 0) {
                    (goal.savedMinor.toFloat() / goal.targetMinor.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                rows += BarRow(
                    label = goal.name,
                    value = "${formatMoney(goal.savedMinor, currencySymbol)} / " +
                        formatMoney(goal.targetMinor, currencySymbol),
                    fraction = fraction,
                    color = goal.colorArgb
                )
            }
        }
        rows += GapRow
        return rows
    }

    private fun noteRows(notes: List<NoteRow>, currencySymbol: String): List<PdfRow> {
        val rows = mutableListOf<PdfRow>()
        rows += HeaderRow("Notes", SECTION_TEAL.toInt())
        if (notes.isEmpty()) {
            rows += TextRow("No notes in this period.")
        } else {
            for (note in notes) {
                val amountSuffix = note.amountMinor?.let { " · ${formatMoney(it, currencySymbol)}" } ?: ""
                rows += TextRow("${note.dateLabel}  ${note.title}$amountSuffix", bold = true)
                if (note.body.isNotBlank()) {
                    rows += TextRow(note.body, color = MUTED)
                }
            }
        }
        rows += GapRow
        return rows
    }

    // ---- rendering ----

    /**
     * Renders all runs into a fresh document. Each run is chunked with
     * [ReportPagination.splitRowCounts]; the first page of a run gets the
     * gradient band, later pages get a small "continued" header.
     * Returns the document and the number of pages drawn.
     */
    private fun renderDocument(
        runs: List<RowRun>,
        totalPages: Int?,
        generatedAt: String
    ): Pair<PdfDocument, Int> {
        val doc = PdfDocument()
        var pageNumber = 0
        try {
            for (run in runs) {
                val chunks = ReportPagination.splitRowCounts(run.rows.size)
                for ((chunkIndex, chunkSize) in chunks.withIndex()) {
                    val start = chunks.take(chunkIndex).sum()
                    val chunk = run.rows.subList(start, start + chunkSize)
                    pageNumber++
                    val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create()
                    val page = doc.startPage(info)
                    val canvas = page.canvas
                    drawWatermark(canvas)
                    if (chunkIndex == 0) {
                        drawGradientBand(canvas, run.title, run.subtitle)
                        var y = CONTENT_TOP_FIRST
                        for (row in chunk) y = drawRow(canvas, row, y)
                    } else {
                        drawContinuationHeader(canvas, run.title)
                        var y = CONTENT_TOP_CONT
                        for (row in chunk) y = drawRow(canvas, row, y)
                    }
                    drawFooter(canvas, pageNumber, totalPages, generatedAt)
                    doc.finishPage(page)
                }
            }
            if (pageNumber == 0) {
                // Defensive: a report always has at least one page.
                pageNumber++
                val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create()
                val page = doc.startPage(info)
                drawWatermark(page.canvas)
                drawGradientBand(page.canvas, "HisabFlow Report", null)
                drawFooter(page.canvas, pageNumber, totalPages, generatedAt)
                doc.finishPage(page)
            }
        } catch (e: Exception) {
            // Never leave a half-written document behind.
            runCatching { doc.close() }
            throw e
        }
        return doc to pageNumber
    }

    /** Blue → purple → pink band across the top of a run's first page. */
    private fun drawGradientBand(canvas: Canvas, title: String, subtitle: String?) {
        val strips = 48
        val stripW = PAGE_W.toFloat() / strips
        for (i in 0 until strips) {
            val t = i.toFloat() / (strips - 1)
            val color = when {
                t < 0.5f -> lerpColor(GRADIENT_START.toInt(), GRADIENT_MID.toInt(), t * 2f)
                else -> lerpColor(GRADIENT_MID.toInt(), GRADIENT_END.toInt(), (t - 0.5f) * 2f)
            }
            canvas.drawRect(
                i * stripW, 0f, (i + 1) * stripW, BAND_H, fillPaint(color)
            )
        }
        val titlePaint = paint(TITLE_SIZE, 0xFFFFFFFF.toInt(), bold = true)
        canvas.drawText(title, MARGIN, 40f, titlePaint)
        if (!subtitle.isNullOrBlank()) {
            canvas.drawText(subtitle, MARGIN, 62f, paint(SUBTITLE_SIZE, 0xFFFFFFFF.toInt()))
        }
    }

    private fun drawContinuationHeader(canvas: Canvas, title: String) {
        canvas.drawText(
            "$title (continued)", MARGIN, MARGIN + 6f,
            paint(HEADING_SIZE, MUTED, bold = true)
        )
        canvas.drawLine(
            MARGIN, MARGIN + 16f, RIGHT_EDGE, MARGIN + 16f,
            Paint().apply { color = 0xFFBBBBBB.toInt(); strokeWidth = 1f }
        )
    }

    /** Diagonal translucent "Rakibul" watermark on every page. */
    private fun drawWatermark(canvas: Canvas) {
        val watermarkPaint = paint(96f, 0xFF9E9E9E.toInt(), bold = true).apply { alpha = 16 }
        val text = "Rakibul"
        val width = watermarkPaint.measureText(text)
        canvas.save()
        canvas.rotate(-28f, PAGE_W / 2f, PAGE_H / 2f)
        canvas.drawText(
            text, PAGE_W / 2f - width / 2f, PAGE_H / 2f, watermarkPaint
        )
        canvas.restore()
    }

    private fun drawFooter(
        canvas: Canvas,
        pageNumber: Int,
        totalPages: Int?,
        generatedAt: String
    ) {
        val footerY = PAGE_H - 30f
        canvas.drawLine(
            MARGIN, footerY - 12f, RIGHT_EDGE, footerY - 12f,
            Paint().apply { color = 0xFFCCCCCC.toInt(); strokeWidth = 1f }
        )
        val left = "Generated by HisabFlow on $generatedAt"
        canvas.drawText(left, MARGIN, footerY, paint(SMALL_SIZE, MUTED))
        val pageText = if (totalPages != null) "Page $pageNumber of $totalPages" else "Page $pageNumber"
        val pagePaint = paint(SMALL_SIZE, MUTED, bold = true)
        canvas.drawText(pageText, RIGHT_EDGE - pagePaint.measureText(pageText), footerY, pagePaint)
    }

    /** Draws one row at [y], returning the y for the next row. */
    private fun drawRow(canvas: Canvas, row: PdfRow, y: Float): Float {
        when (row) {
            is GapRow -> return y + LINE_H
            is HeaderRow -> {
                val rectPaint = fillPaint(row.color)
                canvas.drawRoundRect(
                    RectF(MARGIN, y, RIGHT_EDGE, y + HEADER_ROW_H), 6f, 6f, rectPaint
                )
                val textPaint = paint(HEADING_SIZE, 0xFFFFFFFF.toInt(), bold = true)
                canvas.drawText(row.title, MARGIN + 10f, y + 14.5f, textPaint)
                return y + HEADER_ROW_H + 4f
            }
            is MoneyRow -> {
                val valuePaint = paint(BODY_SIZE, row.color, bold = row.bold)
                val labelPaint = paint(BODY_SIZE, INK, bold = row.bold)
                val valueWidth = valuePaint.measureText(row.value)
                val clipped = clip(row.label, labelPaint, CONTENT_W - valueWidth - 8f)
                canvas.drawText(clipped, MARGIN, y + BODY_SIZE, labelPaint)
                canvas.drawText(row.value, RIGHT_EDGE - valueWidth, y + BODY_SIZE, valuePaint)
                return y + LINE_H
            }
            is TextRow -> {
                val textPaint = paint(BODY_SIZE, row.color, bold = row.bold)
                canvas.drawText(clip(row.text, textPaint, CONTENT_W), MARGIN, y + BODY_SIZE, textPaint)
                return y + LINE_H
            }
            is BarRow -> {
                val labelPaint = paint(BODY_SIZE, INK)
                val labelWidth = 150f
                val clipped = clip(row.label, labelPaint, labelWidth)
                canvas.drawText(clipped, MARGIN, y + 13f, labelPaint)
                val trackLeft = MARGIN + labelWidth + 8f
                val valuePaint = paint(BODY_SIZE, row.color, bold = true)
                val valueWidth = valuePaint.measureText(row.value)
                val trackRight = RIGHT_EDGE - valueWidth - 8f
                val barTop = y + 4f
                val barBottom = y + 14f
                canvas.drawRoundRect(
                    RectF(trackLeft, barTop, trackRight, barBottom), 5f, 5f,
                    fillPaint(TRACK_GREY.toInt())
                )
                val fillWidth = (trackRight - trackLeft) * row.fraction.coerceIn(0f, 1f)
                if (fillWidth > 0f) {
                    canvas.drawRoundRect(
                        RectF(trackLeft, barTop, trackLeft + fillWidth, barBottom), 5f, 5f,
                        fillPaint(row.color)
                    )
                }
                canvas.drawText(row.value, RIGHT_EDGE - valueWidth, y + 13f, valuePaint)
                return y + BAR_ROW_H
            }
        }
    }

    /** Truncates [text] with an ellipsis so it fits [maxWidth]. */
    private fun clip(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.take(end) + "…") > maxWidth) end--
        return text.take(end) + "…"
    }

    private fun lerpColor(from: Int, to: Int, t: Float): Int {
        val clamped = t.coerceIn(0f, 1f)
        val r = ((from shr 16) and 0xFF) + (((to shr 16) and 0xFF) - ((from shr 16) and 0xFF)) * clamped
        val g = ((from shr 8) and 0xFF) + (((to shr 8) and 0xFF) - ((from shr 8) and 0xFF)) * clamped
        val b = (from and 0xFF) + ((to and 0xFF) - (from and 0xFF)) * clamped
        return (0xFF shl 24) or (r.roundToInt() shl 16) or (g.roundToInt() shl 8) or b.roundToInt()
    }
}
