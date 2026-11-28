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
     *
     * The style comes from [ReportTemplate.pdfStyle] and is honoured by
     * every share: NORMAL is the v1.2 colourful PDF below, MINIMAL is a
     * plain black-on-white rendering of the same runs, ADVANCED is the
     * detailed Bengali report ([generateAdvancedReportPdf]). All three
     * respect the template's enabled sections — a disabled section appears
     * in none of them.
     */
    fun generateCustomReportPdf(
        context: Context,
        report: ShareReportData,
        template: ReportTemplate,
        currencySymbol: String
    ): File {
        return when (template.pdfStyle) {
            PdfStyle.NORMAL -> generateNormalReportPdf(context, report, template, currencySymbol)
            PdfStyle.MINIMAL -> generateMinimalReportPdf(context, report, template, currencySymbol)
            PdfStyle.ADVANCED -> generateAdvancedReportPdf(context, report, template, currencySymbol)
        }
    }

    /** NORMAL style: the v1.2 colourful multi-page PDF, unchanged. */
    private fun generateNormalReportPdf(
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

    /** Writes [doc] to the cache reports dir and returns the file. */
    private fun writePdfFile(context: Context, doc: PdfDocument): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "hisabflow-report-$stamp.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    // ---- MINIMAL style: plain black-on-white ----

    /**
     * MINIMAL style: the same row runs as NORMAL ([buildRuns], so the same
     * sections and filters apply) rendered in plain black on white — title,
     * totals and a simple transaction list. No colours, no bars, no charts,
     * no watermark; only a tiny "HisabFlow · Page X of Y" footer.
     */
    private fun generateMinimalReportPdf(
        context: Context,
        report: ShareReportData,
        template: ReportTemplate,
        currencySymbol: String
    ): File {
        val generatedAt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date())
        val runs = buildRuns(report, template, currencySymbol)
        val (firstDoc, countedPages) = renderMinimalDocument(runs, null, generatedAt)
        firstDoc.close()
        val (doc, _) = renderMinimalDocument(runs, countedPages, generatedAt)
        return writePdfFile(context, doc)
    }

    /** Two-pass render like [renderDocument], but plain black-on-white. */
    private fun renderMinimalDocument(
        runs: List<RowRun>,
        totalPages: Int?,
        @Suppress("UNUSED_PARAMETER") generatedAt: String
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
                    if (chunkIndex == 0) {
                        canvas.drawText(
                            run.title, MARGIN, 58f,
                            paint(16f, INK, bold = true)
                        )
                        if (!run.subtitle.isNullOrBlank()) {
                            canvas.drawText(
                                run.subtitle, MARGIN, 78f, paint(SMALL_SIZE, MUTED)
                            )
                        }
                        canvas.drawLine(
                            MARGIN, 88f, RIGHT_EDGE, 88f,
                            Paint().apply { color = INK; strokeWidth = 1f }
                        )
                        var y = 108f
                        for (row in chunk) y = drawMinimalRow(canvas, row, y)
                    } else {
                        canvas.drawText(
                            "${run.title} (continued)", MARGIN, MARGIN + 6f,
                            paint(HEADING_SIZE, INK, bold = true)
                        )
                        canvas.drawLine(
                            MARGIN, MARGIN + 16f, RIGHT_EDGE, MARGIN + 16f,
                            Paint().apply { color = INK; strokeWidth = 1f }
                        )
                        var y = CONTENT_TOP_CONT
                        for (row in chunk) y = drawMinimalRow(canvas, row, y)
                    }
                    drawMinimalFooter(canvas, pageNumber, totalPages)
                    doc.finishPage(page)
                }
            }
            if (pageNumber == 0) {
                pageNumber++
                val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create()
                val page = doc.startPage(info)
                page.canvas.drawText(
                    "HisabFlow Report", MARGIN, 58f, paint(16f, INK, bold = true)
                )
                drawMinimalFooter(page.canvas, pageNumber, totalPages)
                doc.finishPage(page)
            }
        } catch (e: Exception) {
            runCatching { doc.close() }
            throw e
        }
        return doc to pageNumber
    }

    /** One row of the MINIMAL report: black text, bars become plain lines. */
    private fun drawMinimalRow(canvas: Canvas, row: PdfRow, y: Float): Float {
        when (row) {
            is GapRow -> return y + LINE_H
            is HeaderRow -> {
                canvas.drawText(
                    row.title, MARGIN, y + BODY_SIZE, paint(HEADING_SIZE, INK, bold = true)
                )
                canvas.drawLine(
                    MARGIN, y + HEADER_ROW_H - 4f, RIGHT_EDGE, y + HEADER_ROW_H - 4f,
                    Paint().apply { color = INK; strokeWidth = 1f }
                )
                return y + HEADER_ROW_H + 4f
            }
            is MoneyRow -> {
                val valuePaint = paint(BODY_SIZE, INK, bold = row.bold)
                val labelPaint = paint(BODY_SIZE, INK, bold = row.bold)
                val valueWidth = valuePaint.measureText(row.value)
                val clipped = clip(row.label, labelPaint, CONTENT_W - valueWidth - 8f)
                canvas.drawText(clipped, MARGIN, y + BODY_SIZE, labelPaint)
                canvas.drawText(row.value, RIGHT_EDGE - valueWidth, y + BODY_SIZE, valuePaint)
                return y + LINE_H
            }
            is TextRow -> {
                canvas.drawText(
                    clip(row.text, paint(BODY_SIZE, INK, bold = row.bold), CONTENT_W),
                    MARGIN, y + BODY_SIZE, paint(BODY_SIZE, INK, bold = row.bold)
                )
                return y + LINE_H
            }
            is BarRow -> {
                // No bar chart in MINIMAL: "Label: value" on one plain line.
                val text = "${row.label}: ${row.value}"
                canvas.drawText(
                    clip(text, paint(BODY_SIZE, INK), CONTENT_W),
                    MARGIN, y + BODY_SIZE, paint(BODY_SIZE, INK)
                )
                return y + LINE_H
            }
        }
    }

    private fun drawMinimalFooter(canvas: Canvas, pageNumber: Int, totalPages: Int?) {
        val footerY = PAGE_H - 30f
        val pageText = if (totalPages != null) "Page $pageNumber of $totalPages" else "Page $pageNumber"
        val pagePaint = paint(SMALL_SIZE, MUTED)
        canvas.drawText("HisabFlow", MARGIN, footerY, pagePaint)
        canvas.drawText(pageText, RIGHT_EDGE - pagePaint.measureText(pageText), footerY, pagePaint)
    }

    // ---- ADVANCED style: detailed Bengali report ----

    /**
     * ADVANCED style: replicates the reference PDF the user supplied —
     * full Bengali text (digits, month/weekday names, labels), four pages
     * of structure per scope:
     * (1) summary page — header, 4 summary cards, income-vs-expense,
     * category breakdown, daily averages, biggest income/expense, one-line
     * summary; (2) daily analysis — daily trend bars, daily table (date,
     * weekday, income, expense, net, running balance), food breakdown and
     * income sources (only when the data exists); (3) full transaction
     * list, newest-first grouped by date, each row with +/− amount and
     * running balance; (4) monthly trend, budgets/goals/notes, the five
     * "হিসাব মিলিয়ে দেখা" verification equations computed from real data,
     * and a glossary. Footer on every page plus the diagonal "Rakibul"
     * watermark. Multi-month: one summary page per month, then that
     * month's transaction pages; the final page is overall.
     *
     * Bengali typography: Canvas drawText with a "sans-serif" typeface,
     * which Android resolves through the system fallback to Noto Sans
     * Bengali on most devices — no font file is bundled, so the APK does
     * not grow. On a device without any Bengali font the text draws as
     * boxes instead of crashing; that limitation is noted in the report.
     * Sections disabled in the template are skipped (summary, daily
     * analysis, transaction list, trend/budgets/goals/notes); the
     * verification and glossary are derived content, not sections, so they
     * always close the report.
     */
    private fun generateAdvancedReportPdf(
        context: Context,
        report: ShareReportData,
        template: ReportTemplate,
        currencySymbol: String
    ): File {
        val pages = buildAdvancedPages(report, template, currencySymbol)
        val doc = renderAdvancedDocument(pages, advancedFooterLabel(report))
        return writePdfFile(context, doc)
    }

    /** "নভেম্বর ২০২৬" for one month, or the Bengali date range otherwise. */
    private fun advancedFooterLabel(report: ShareReportData): String {
        val months = report.monthPages
        if (months.size == 1) return BengaliFormat.monthKeyToBengali(months[0].monthKey)
        val allTx = months.flatMap { it.transactions }
        if (allTx.isEmpty()) return report.periodLabel
        val dates = allTx.map { it.dateLabel }.sorted()
        val dayCount = dates.distinct().size
        return BengaliFormat.formatBengaliDateRange(dates.first(), dates.last(), dayCount)
    }

    /** Months in scope, with the same never-empty fallback as [buildRuns]. */
    private fun advancedMonths(report: ShareReportData): List<MonthReportData> {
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
                            name = name, amountMinor = amount, colorArgb = SECTION_PURPLE.toInt()
                        )
                    },
                    transactions = report.topTransactions
                )
            )
        }
    }

    /** Builds every ADVANCED page (page count is known up front). */
    private fun buildAdvancedPages(
        report: ShareReportData,
        template: ReportTemplate,
        currencySymbol: String
    ): List<AdvPage> {
        val sections = template.sections
        val months = advancedMonths(report)
        val builder = AdvBuilder()
        val allTx = months.flatMap { it.transactions }
        val overallPeriod = if (allTx.isEmpty()) {
            advancedFooterLabel(report)
        } else {
            val dates = allTx.map { it.dateLabel }.sorted()
            BengaliFormat.formatBengaliDateRange(dates.first(), dates.last(), dates.distinct().size)
        }

        for ((monthIndex, month) in months.withIndex()) {
            val txs = month.transactions
            val (incomeCount, expenseCount) = AdvancedReportMath.countByType(txs)
            val daily = AdvancedReportMath.dailySummaries(txs)
            val dayCount = daily.size
            val monthPeriod = if (txs.isEmpty()) {
                BengaliFormat.monthKeyToBengali(month.monthKey)
            } else {
                val dates = txs.map { it.dateLabel }.sorted()
                BengaliFormat.formatBengaliDateRange(
                    dates.first(), dates.last(), dates.distinct().size
                )
            }
            val monthTitle = if (months.size > 1) {
                BengaliFormat.monthKeyToBengali(month.monthKey)
            } else {
                null
            }

            // ---- page 1 per month: summary ----
            if (monthIndex > 0) builder.newPage(monthTitle ?: "মাসিক রিপোর্ট")
            if (monthIndex == 0) {
                builder.bigTitle(
                    "Rakibul | HisabFlow · ব্যক্তিগত আয়-খরচের হিসাব",
                    "মাসিক রিপোর্ট | $overallPeriod"
                )
            } else {
                builder.line(
                    "মাসিক রিপোর্ট | $monthPeriod", size = 11f, color = MUTED
                )
                builder.gap(4f)
            }
            if (ReportSection.SUMMARY in sections) {
                builder.section("সারসংক্ষেপ")
                val rate = FinanceCalculator.savingsRate(month.incomeMinor, month.expenseMinor)
                builder.cards(
                    listOf(
                        Triple(
                            "মোট আয়",
                            BengaliFormat.formatBengaliMoney(month.incomeMinor, currencySymbol),
                            "${BengaliFormat.formatBengaliCount(incomeCount)}টি লেনদেন"
                        ),
                        Triple(
                            "মোট খরচ",
                            BengaliFormat.formatBengaliMoney(month.expenseMinor, currencySymbol),
                            "${BengaliFormat.formatBengaliCount(expenseCount)}টি লেনদেন"
                        ),
                        Triple(
                            "নিট সঞ্চয়",
                            BengaliFormat.formatBengaliMoney(month.savingsMinor, currencySymbol),
                            "আয় − খরচ"
                        ),
                        Triple(
                            "সঞ্চয়ের হার",
                            BengaliFormat.formatBengaliPercent(rate),
                            "সঞ্চয় ÷ আয়"
                        )
                    )
                )
                builder.gap(6f)
                builder.moneyLine(
                    "দৈনিক গড় আয়",
                    BengaliFormat.formatBengaliMoney(
                        AdvancedReportMath.dailyAverage(month.incomeMinor, dayCount),
                        currencySymbol
                    )
                )
                builder.moneyLine(
                    "দৈনিক গড় খরচ",
                    BengaliFormat.formatBengaliMoney(
                        AdvancedReportMath.dailyAverage(month.expenseMinor, dayCount),
                        currencySymbol
                    )
                )
                val biggestIncome = txs.filter { it.type == "INCOME" }.maxByOrNull { it.amountMinor }
                val biggestExpense = txs.filter { it.type == "EXPENSE" }.maxByOrNull { it.amountMinor }
                if (biggestIncome != null) {
                    builder.moneyLine(
                        "সবচেয়ে বড় আয়: ${biggestIncome.title} (${BengaliFormat.formatBengaliDate(biggestIncome.dateLabel)})",
                        BengaliFormat.formatBengaliMoney(biggestIncome.amountMinor, currencySymbol)
                    )
                }
                if (biggestExpense != null) {
                    builder.moneyLine(
                        "সবচেয়ে বড় খরচ: ${biggestExpense.title} (${BengaliFormat.formatBengaliDate(biggestExpense.dateLabel)})",
                        BengaliFormat.formatBengaliMoney(biggestExpense.amountMinor, currencySymbol)
                    )
                }
                builder.gap(4f)
                builder.line(advancedOneLineSummary(month, currencySymbol), size = 11f, bold = true)
            }
            if (ReportSection.INCOME_EXPENSE in sections) {
                builder.section("আয় বনাম খরচ এক নজরে")
                val max = maxOf(month.incomeMinor, month.expenseMinor).coerceAtLeast(1L)
                builder.bar(
                    "আয়",
                    BengaliFormat.formatBengaliMoney(month.incomeMinor, currencySymbol),
                    month.incomeMinor.toFloat() / max.toFloat(), INCOME_GREEN.toInt()
                )
                builder.bar(
                    "খরচ",
                    BengaliFormat.formatBengaliMoney(month.expenseMinor, currencySymbol),
                    month.expenseMinor.toFloat() / max.toFloat(), EXPENSE_PINK.toInt()
                )
            }
            if (ReportSection.CATEGORY_BREAKDOWN in sections) {
                builder.section("খরচের বিভাজন")
                if (month.categoryBreakdown.isEmpty()) {
                    builder.line("এই সময়ে কোনো খরচ নেই।")
                } else {
                    val max = month.categoryBreakdown.maxOf { it.amountMinor }.coerceAtLeast(1L)
                    for (row in month.categoryBreakdown) {
                        val pct = if (month.expenseMinor > 0) {
                            BengaliFormat.formatBengaliPercent(
                                row.amountMinor.toDouble() / month.expenseMinor.toDouble()
                            )
                        } else {
                            "—"
                        }
                        builder.bar(
                            row.name,
                            "${BengaliFormat.formatBengaliMoney(row.amountMinor, currencySymbol)} ($pct)",
                            row.amountMinor.toFloat() / max.toFloat(), row.colorArgb
                        )
                    }
                    builder.moneyLine(
                        "মোট খরচ",
                        BengaliFormat.formatBengaliMoney(month.expenseMinor, currencySymbol),
                        bold = true
                    )
                }
            }

            // ---- page 2 per month: daily analysis ----
            if (ReportSection.MONTHLY_TREND in sections) {
                builder.newPage("দিনভিত্তিক বিশ্লেষণ")
                if (daily.isEmpty()) {
                    builder.line("এই মাসে কোনো লেনদেন নেই।")
                } else {
                    val maxAbsNet = daily.maxOf { kotlin.math.abs(it.netMinor) }.coerceAtLeast(1L)
                    for (day in daily) {
                        val color = if (day.netMinor >= 0) INCOME_GREEN.toInt() else EXPENSE_PINK.toInt()
                        builder.bar(
                            BengaliFormat.formatBengaliDate(day.dateLabel),
                            BengaliFormat.formatBengaliMoney(day.netMinor, currencySymbol),
                            kotlin.math.abs(day.netMinor).toFloat() / maxAbsNet.toFloat(),
                            color
                        )
                    }
                    builder.gap(6f)
                    builder.dailyTableHeader()
                    for (day in daily) builder.dailyTableRow(day, currencySymbol)
                    // Food breakdown + income sources, only when the data exists.
                    val food = month.categoryBreakdown.firstOrNull {
                        it.name.contains("food", ignoreCase = true) ||
                            it.name.contains("খাবার")
                    }
                    if (food != null && month.expenseMinor > 0) {
                        builder.gap(6f)
                        builder.section("খাবারের খরচ")
                        val pct = BengaliFormat.formatBengaliPercent(
                            food.amountMinor.toDouble() / month.expenseMinor.toDouble()
                        )
                        builder.moneyLine(
                            "খাবার (মোট খরচের $pct)",
                            BengaliFormat.formatBengaliMoney(food.amountMinor, currencySymbol)
                        )
                    }
                    val sources = AdvancedReportMath.incomeSources(txs)
                    if (sources.isNotEmpty()) {
                        builder.gap(6f)
                        builder.section("আয়ের উৎস")
                        for (source in sources) {
                            builder.moneyLine(
                                "${source.title} (${BengaliFormat.formatBengaliCount(source.count)}টি)",
                                BengaliFormat.formatBengaliMoney(source.amountMinor, currencySymbol)
                            )
                        }
                    }
                }
            }

            // ---- transaction pages: full list, newest-first, grouped by date ----
            if (ReportSection.TOP_TRANSACTIONS in sections) {
                builder.newPage("লেনদেনের তালিকা")
                if (txs.isEmpty()) {
                    builder.line("এই মাসে কোনো লেনদেন নেই।")
                } else {
                    val balances = AdvancedReportMath.runningBalanceByIndex(txs)
                    val grouped = txs.withIndex().groupBy { it.value.dateLabel }.toSortedMap(compareByDescending { it })
                    for ((date, rows) in grouped) {
                        val weekday = BengaliFormat.weekdayNameForDate(date)
                        builder.txGroupHeader(
                            "${BengaliFormat.formatBengaliDate(date)}, $weekday"
                        )
                        for ((index, tx) in rows) {
                            val sign = when (tx.type) {
                                "INCOME" -> "+"
                                "EXPENSE" -> "−"
                                else -> ""
                            }
                            val balance = balances[index] ?: 0L
                            builder.txRow(
                                tx.title,
                                "$sign${BengaliFormat.formatBengaliMoney(tx.amountMinor, currencySymbol)}",
                                "ব্যালান্স ${BengaliFormat.formatBengaliMoney(balance, currencySymbol)}"
                            )
                        }
                    }
                }
            }
        }

        // ---- final page: monthly trend, budgets/goals/notes, verification, glossary ----
        builder.newPage("মাসিক ধারা, নোট ও যাচাই")
        if (ReportSection.MONTHLY_TREND in sections) {
            builder.subSection("মাসিক ধারা")
            if (report.monthlyTrend.isEmpty()) {
                builder.line("মাসিক ধারার তথ্য নেই।")
            } else {
                val max = report.monthlyTrend
                    .maxOf { maxOf(it.incomeMinor, it.expenseMinor) }.coerceAtLeast(1L)
                for (point in report.monthlyTrend) {
                    builder.bar(
                        "${BengaliFormat.monthKeyToBengali(point.monthKey)} আয়",
                        BengaliFormat.formatBengaliMoney(point.incomeMinor, currencySymbol),
                        point.incomeMinor.toFloat() / max.toFloat(), INCOME_GREEN.toInt()
                    )
                    builder.bar(
                        "${BengaliFormat.monthKeyToBengali(point.monthKey)} খরচ",
                        BengaliFormat.formatBengaliMoney(point.expenseMinor, currencySymbol),
                        point.expenseMinor.toFloat() / max.toFloat(), EXPENSE_PINK.toInt()
                    )
                }
            }
        }
        if (ReportSection.BUDGETS in sections) {
            builder.subSection("বাজেটের অবস্থা")
            if (report.budgetRows.isEmpty()) {
                builder.line("এই সময়ে কোনো বাজেট নেই।")
            } else {
                for (budget in report.budgetRows) {
                    val pct = if (budget.limitMinor > 0) {
                        BengaliFormat.formatBengaliPercent(
                            budget.spentMinor.toDouble() / budget.limitMinor.toDouble()
                        )
                    } else {
                        "—"
                    }
                    builder.moneyLine(
                        "${budget.categoryName} · ${BengaliFormat.monthKeyToBengali(budget.monthKey)} ($pct)",
                        "${BengaliFormat.formatBengaliMoney(budget.spentMinor, currencySymbol)} / " +
                            BengaliFormat.formatBengaliMoney(budget.limitMinor, currencySymbol)
                    )
                }
            }
        }
        if (ReportSection.GOALS in sections) {
            builder.subSection("লক্ষ্যের অবস্থা")
            if (report.goalRows.isEmpty()) {
                builder.line("এখনো কোনো সঞ্চয়ের লক্ষ্য নেই।")
            } else {
                for (goal in report.goalRows) {
                    val pct = if (goal.targetMinor > 0) {
                        BengaliFormat.formatBengaliPercent(
                            goal.savedMinor.toDouble() / goal.targetMinor.toDouble()
                        )
                    } else {
                        "—"
                    }
                    builder.moneyLine(
                        "${goal.name} ($pct)",
                        "${BengaliFormat.formatBengaliMoney(goal.savedMinor, currencySymbol)} / " +
                            BengaliFormat.formatBengaliMoney(goal.targetMinor, currencySymbol)
                    )
                }
            }
        }
        if (ReportSection.NOTES in sections) {
            builder.subSection("নোট")
            if (report.noteRows.isEmpty()) {
                builder.line("এই সময়ে কোনো নোট নেই।")
            } else {
                for (note in report.noteRows) {
                    val amountSuffix = note.amountMinor?.let {
                        " · ${BengaliFormat.formatBengaliMoney(it, currencySymbol)}"
                    } ?: ""
                    builder.line("${BengaliFormat.formatBengaliDate(note.dateLabel)}  ${note.title}$amountSuffix", bold = true)
                    if (note.body.isNotBlank()) builder.line(note.body, color = MUTED)
                }
            }
        }

        // Verification: all five equations, computed from the real data.
        val overallDaily = AdvancedReportMath.dailySummaries(allTx)
        val verification = AdvancedReportMath.verify(
            incomeMinor = report.incomeMinor,
            expenseMinor = report.expenseMinor,
            savingsMinor = report.savingsMinor,
            categoryAmounts = report.categoryBreakdown.map { it.second },
            daily = overallDaily
        )
        builder.subSection("হিসাব মিলিয়ে দেখা")
        builder.verificationLine(
            "আয় − খরচ = সঞ্চয়",
            "${BengaliFormat.formatBengaliMoney(report.incomeMinor, currencySymbol)} − " +
                "${BengaliFormat.formatBengaliMoney(report.expenseMinor, currencySymbol)} = " +
                BengaliFormat.formatBengaliMoney(report.savingsMinor, currencySymbol),
            verification.incomeMinusExpenseEqualsSavings
        )
        builder.verificationLine(
            "খরচের বিভাজনের যোগফল = মোট খরচ",
            "${BengaliFormat.formatBengaliMoney(report.categoryBreakdown.sumOf { it.second }, currencySymbol)} = " +
                BengaliFormat.formatBengaliMoney(report.expenseMinor, currencySymbol),
            verification.categorySumEqualsExpense
        )
        builder.verificationLine(
            "দৈনিক যোগফল = মোট",
            "আয় ${BengaliFormat.formatBengaliMoney(overallDaily.sumOf { it.incomeMinor }, currencySymbol)}, " +
                "খরচ ${BengaliFormat.formatBengaliMoney(overallDaily.sumOf { it.expenseMinor }, currencySymbol)}",
            verification.dailySumsEqualTotals
        )
        builder.verificationLine(
            "শেষ ব্যালান্স = সঞ্চয়",
            BengaliFormat.formatBengaliMoney(
                overallDaily.lastOrNull()?.runningBalanceMinor ?: 0L, currencySymbol
            ) + " = " + BengaliFormat.formatBengaliMoney(report.savingsMinor, currencySymbol),
            verification.finalBalanceEqualsSavings
        )
        builder.verificationLine(
            "সঞ্চয়ের হার",
            BengaliFormat.formatBengaliPercent(verification.savingsRate),
            true
        )

        builder.subSection("শব্দের মানে ও হিসাবের নিয়ম")
        builder.line("আয় — এই সময়ে পাওয়া মোট টাকা।")
        builder.line("খরচ — এই সময়ে ব্যয় করা মোট টাকা।")
        builder.line("নিট সঞ্চয় — আয় − খরচ।")
        builder.line("সঞ্চয়ের হার — সঞ্চয় ÷ আয় × ১০০।")
        builder.line("চলমান ব্যালান্স — প্রতিটি লেনদেনের পর জমা থাকা টাকা।")
        builder.line("দৈনিক গড় — মোট ÷ দিনের সংখ্যা।")

        return builder.pages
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

    /** Renders the ADVANCED pages; the page count is already known. */
    private fun renderAdvancedDocument(pages: List<AdvPage>, footerLabel: String): PdfDocument {
        val doc = PdfDocument()
        val total = pages.size.coerceAtLeast(1)
        val toRender = pages.ifEmpty { listOf(AdvPage(null)) }
        try {
            toRender.forEachIndexed { index, page ->
                val pageNumber = index + 1
                val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create()
                val pdfPage = doc.startPage(info)
                val canvas = pdfPage.canvas
                drawWatermark(canvas)
                for (op in page.ops) op(canvas)
                drawAdvancedFooter(canvas, pageNumber, total, footerLabel)
                doc.finishPage(pdfPage)
            }
        } catch (e: Exception) {
            runCatching { doc.close() }
            throw e
        }
        return doc
    }

    /** Footer in the reference style: "Rakibul · নভেম্বর ২০২৬ রিপোর্ট, …, পৃষ্ঠা N / M". */
    private fun drawAdvancedFooter(
        canvas: Canvas,
        pageNumber: Int,
        totalPages: Int,
        footerLabel: String
    ) {
        val footerY = PAGE_H - 30f
        canvas.drawLine(
            MARGIN, footerY - 12f, RIGHT_EDGE, footerY - 12f,
            Paint().apply { color = 0xFFCCCCCC.toInt(); strokeWidth = 1f }
        )
        val left = "Rakibul · $footerLabel রিপোর্ট, তথ্যসূত্র: HisabFlow"
        canvas.drawText(
            left, MARGIN, footerY,
            advPaint(9f, MUTED)
        )
        val pageText = "পৃষ্ঠা ${BengaliFormat.toBengaliDigits(pageNumber)} / ${BengaliFormat.toBengaliDigits(totalPages)}"
        val pagePaint = advPaint(9f, MUTED, bold = true)
        canvas.drawText(pageText, RIGHT_EDGE - pagePaint.measureText(pageText), footerY, pagePaint)
    }

    /**
     * Bengali-capable paint: "sans-serif" falls back to Noto Sans Bengali
     * on most Android devices (see [generateAdvancedReportPdf]).
     */
    private fun advPaint(size: Float, color: Int, bold: Boolean = false) = Paint().apply {
        typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        textSize = size
        isAntiAlias = true
        this.color = color
    }

    /**
     * One ADVANCED page: its small top header (null on the first page,
     * which carries the big title instead) plus the draw operations
     * collected at build time. Operations capture absolute coordinates, so
     * the total page count is known before any rendering happens.
     */
    private class AdvPage(val header: String?) {
        val ops = mutableListOf<(Canvas) -> Unit>()
    }

    /**
     * Page builder for the ADVANCED style. Self-contained (its own page
     * constants, kept in sync with the generator's A4 constants above) so
     * it never depends on the NORMAL renderer's state. [ensureSpace]
     * starts a continuation page headed with the current section title
     * when the content would run into the footer.
     */
    private class AdvBuilder {
        val pages = mutableListOf<AdvPage>()
        private var page = AdvPage(null)
        private var y = 96f
        private var continuationHeader: String? = null

        init {
            pages += page
        }

        private val margin = 48f
        private val contentW = 499f
        private val rightEdge = 547f
        private val lineH = 18f
        private val bottomLimit = 794f
        private val ink = 0xFF222222.toInt()
        private val muted = 0xFF666666.toInt()
        private val ruleGrey = 0xFFBBBBBB.toInt()
        private val borderGrey = 0xFFCCCCCC.toInt()
        private val groupBg = 0xFFF0F0F0.toInt()
        private val trackGrey = 0xFFE0E0E0.toInt()

        private fun paint(size: Float, color: Int, bold: Boolean = false) = Paint().apply {
            // "sans-serif" falls back to Noto Sans Bengali on most devices.
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            textSize = size
            isAntiAlias = true
            this.color = color
        }

        private fun fillPaint(color: Int) = Paint().apply {
            isAntiAlias = true
            this.color = color
            style = Paint.Style.FILL
        }

        private fun strokePaint(color: Int) = Paint().apply {
            isAntiAlias = true
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        private fun clip(text: String, p: Paint, maxWidth: Float): String {
            if (p.measureText(text) <= maxWidth) return text
            var end = text.length
            while (end > 1 && p.measureText(text.take(end) + "…") > maxWidth) end--
            return text.take(end) + "…"
        }

        private fun ensureSpace(needed: Float) {
            if (y + needed > bottomLimit) newPage(continuationHeader)
        }

        /** Starts a new page with a small header; null header = first page layout. */
        fun newPage(header: String?) {
            page = AdvPage(header)
            pages += page
            continuationHeader = header
            y = 82f
            if (header != null) {
                val h = header
                page.ops += { c -> c.drawText(h, margin, 54f, paint(13f, muted, bold = true)) }
                page.ops += { c ->
                    c.drawLine(
                        margin, 64f, rightEdge, 64f,
                        Paint().apply { color = ruleGrey; strokeWidth = 1f }
                    )
                }
            } else {
                y = 96f
            }
        }

        /** Big title + subtitle + rule for the first page. */
        fun bigTitle(title: String, subtitle: String) {
            page.ops += { c -> c.drawText(title, margin, 40f, paint(17f, ink, bold = true)) }
            page.ops += { c -> c.drawText(subtitle, margin, 62f, paint(11f, muted)) }
            page.ops += { c ->
                c.drawLine(
                    margin, 76f, rightEdge, 76f,
                    Paint().apply { color = ruleGrey; strokeWidth = 1f }
                )
            }
            y = 96f
        }

        fun gap(h: Float = 8f) {
            y += h
        }

        fun line(text: String, size: Float = 11f, bold: Boolean = false, color: Int = ink) {
            ensureSpace(lineH)
            val p = paint(size, color, bold = bold)
            val clipped = clip(text, p, contentW)
            val top = y
            page.ops += { c -> c.drawText(clipped, margin, top + size, p) }
            y += lineH
        }

        fun moneyLine(label: String, value: String, bold: Boolean = false, color: Int = ink) {
            ensureSpace(lineH)
            val valuePaint = paint(11f, color, bold = bold)
            val labelPaint = paint(11f, ink, bold = bold)
            val valueWidth = valuePaint.measureText(value)
            val clipped = clip(label, labelPaint, contentW - valueWidth - 8f)
            val top = y
            page.ops += { c ->
                c.drawText(clipped, margin, top + 11f, labelPaint)
                c.drawText(value, rightEdge - valueWidth, top + 11f, valuePaint)
            }
            y += lineH
        }

        /** Bold section heading with an underline; also the continuation header. */
        fun section(text: String) {
            ensureSpace(28f)
            continuationHeader = text
            val top = y
            page.ops += { c -> c.drawText(text, margin, top + 13f, paint(13f, ink, bold = true)) }
            page.ops += { c ->
                c.drawLine(
                    margin, top + 20f, rightEdge, top + 20f,
                    Paint().apply { color = ruleGrey; strokeWidth = 1f }
                )
            }
            y += 26f
        }

        /** Smaller bold sub-heading inside a page (budgets, notes, ...). */
        fun subSection(text: String) {
            ensureSpace(24f)
            continuationHeader = text
            val top = y
            page.ops += { c -> c.drawText(text, margin, top + 12f, paint(12f, ink, bold = true)) }
            y += 20f
        }

        /** Label + horizontal bar + right-aligned value. */
        fun bar(label: String, value: String, fraction: Float, color: Int) {
            ensureSpace(20f)
            val labelPaint = paint(11f, ink)
            val valuePaint = paint(11f, color, bold = true)
            val labelWidth = 150f
            val clipped = clip(label, labelPaint, labelWidth)
            val valueWidth = valuePaint.measureText(value)
            val trackLeft = margin + labelWidth + 8f
            val trackRight = rightEdge - valueWidth - 8f
            val top = y
            val fill = fillPaint(color)
            val track = fillPaint(trackGrey)
            page.ops += { c ->
                c.drawText(clipped, margin, top + 13f, labelPaint)
                c.drawRoundRect(
                    android.graphics.RectF(trackLeft, top + 4f, trackRight, top + 14f),
                    5f, 5f, track
                )
                val fillWidth = (trackRight - trackLeft) * fraction.coerceIn(0f, 1f)
                if (fillWidth > 0f) {
                    c.drawRoundRect(
                        android.graphics.RectF(trackLeft, top + 4f, trackLeft + fillWidth, top + 14f),
                        5f, 5f, fill
                    )
                }
                c.drawText(value, rightEdge - valueWidth, top + 13f, valuePaint)
            }
            y += 20f
        }

        /** Four summary cards in a 2x2 grid: label, big value, small sub-line. */
        fun cards(cards: List<Triple<String, String, String>>) {
            val cardW = (contentW - 8f) / 2f
            val cardH = 54f
            ensureSpace(cardH * 2f + 8f)
            val top0 = y
            cards.forEachIndexed { index, (label, value, sub) ->
                val col = index % 2
                val row = index / 2
                val x = margin + col * (cardW + 8f)
                val top = top0 + row * (cardH + 8f)
                val border = strokePaint(borderGrey)
                val labelPaint = paint(10f, muted)
                val valuePaint = paint(15f, ink, bold = true)
                val subPaint = paint(9f, muted)
                page.ops += { c ->
                    c.drawRoundRect(
                        android.graphics.RectF(x, top, x + cardW, top + cardH),
                        8f, 8f, border
                    )
                    c.drawText(label, x + 10f, top + 16f, labelPaint)
                    c.drawText(clip(value, valuePaint, cardW - 20f), x + 10f, top + 35f, valuePaint)
                    c.drawText(clip(sub, subPaint, cardW - 20f), x + 10f, top + 48f, subPaint)
                }
            }
            y += cardH * 2f + 8f
        }

        /** Daily-table column header (date, weekday, income, expense, net, balance). */
        fun dailyTableHeader() {
            ensureSpace(20f)
            val p = paint(10f, ink, bold = true)
            val top = y
            page.ops += { c ->
                c.drawText("তারিখ", margin, top + 12f, p)
                c.drawText("বার", 130f, top + 12f, p)
                c.drawText("আয়", 300f - p.measureText("আয়"), top + 12f, p)
                c.drawText("খরচ", 380f - p.measureText("খরচ"), top + 12f, p)
                c.drawText("নিট", 460f - p.measureText("নিট"), top + 12f, p)
                c.drawText("ব্যালান্স", rightEdge - p.measureText("ব্যালান্স"), top + 12f, p)
                c.drawLine(
                    margin, top + 17f, rightEdge, top + 17f,
                    Paint().apply { color = ruleGrey; strokeWidth = 1f }
                )
            }
            y += 20f
        }

        /** One daily-table row for [day]. */
        fun dailyTableRow(day: BengaliDaySummary, currencySymbol: String) {
            ensureSpace(lineH)
            val p = paint(10f, ink)
            val dateText = BengaliFormat.formatBengaliDate(day.dateLabel)
            val income = BengaliFormat.formatBengaliMoney(day.incomeMinor, currencySymbol)
            val expense = BengaliFormat.formatBengaliMoney(day.expenseMinor, currencySymbol)
            val net = BengaliFormat.formatBengaliMoney(day.netMinor, currencySymbol)
            val balance = BengaliFormat.formatBengaliMoney(day.runningBalanceMinor, currencySymbol)
            val top = y
            page.ops += { c ->
                c.drawText(clip(dateText, p, 78f), margin, top + 11f, p)
                c.drawText(clip(day.weekday, p, 70f), 130f, top + 11f, p)
                c.drawText(income, 300f - p.measureText(income), top + 11f, p)
                c.drawText(expense, 380f - p.measureText(expense), top + 11f, p)
                c.drawText(net, 460f - p.measureText(net), top + 11f, p)
                c.drawText(balance, rightEdge - p.measureText(balance), top + 11f, p)
            }
            y += lineH
        }

        /** Date group header in the transaction list ("২৮ নভেম্বর ২০২৬, শুক্রবার"). */
        fun txGroupHeader(text: String) {
            ensureSpace(22f)
            val top = y
            val bg = fillPaint(groupBg)
            val p = paint(11f, ink, bold = true)
            page.ops += { c ->
                c.drawRect(margin, top, rightEdge, top + 18f, bg)
                c.drawText(clip(text, p, contentW - 8f), margin + 6f, top + 13f, p)
            }
            y += 22f
        }

        /** One transaction row: title left, signed amount + running balance right. */
        fun txRow(title: String, signedAmount: String, balanceText: String) {
            ensureSpace(lineH)
            val p = paint(10.5f, ink)
            val right = "$signedAmount · $balanceText"
            val rightWidth = p.measureText(right)
            val clipped = clip(title, p, contentW - rightWidth - 8f)
            val top = y
            page.ops += { c ->
                c.drawText(clipped, margin, top + 11f, p)
                c.drawText(right, rightEdge - rightWidth, top + 11f, p)
            }
            y += lineH
        }

        /** One verification equation with মিলেছে / মেলেনি (pink when it does not match). */
        fun verificationLine(label: String, equation: String, matches: Boolean) {
            ensureSpace(lineH)
            val mark = if (matches) "মিলেছে" else "মেলেনি"
            val color = if (matches) ink else 0xFFD81B60.toInt()
            val p = paint(11f, color)
            val text = "$label: $equation  ($mark)"
            val clipped = clip(text, p, contentW)
            val top = y
            page.ops += { c -> c.drawText(clipped, margin, top + 11f, p) }
            y += lineH
        }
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
