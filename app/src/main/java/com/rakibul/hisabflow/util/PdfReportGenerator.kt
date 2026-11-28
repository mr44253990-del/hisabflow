package com.rakibul.hisabflow.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.rakibul.hisabflow.domain.FinanceCalculator
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Real PDF reports built with ONLY android.graphics.pdf.PdfDocument —
 * no extra library, fully offline. The file is written to the app cache
 * directory and is meant to be shared via [ShareHelper] (FileProvider).
 *
 * All money is Long minor units, formatted with [formatMoney]; the net
 * figure comes from [FinanceCalculator.netSavings]. No emoji anywhere —
 * plain text drawn with [Paint]/[Canvas] only.
 */
object PdfReportGenerator {

    // A4 at 72 dpi, in points.
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 48f
    private const val CONTENT_W = PAGE_W - 2 * MARGIN

    private const val TITLE_SIZE = 20f
    private const val HEADING_SIZE = 13f
    private const val BODY_SIZE = 11f
    private const val SMALL_SIZE = 9f
    private const val LINE_H = 18f
    private const val SECTION_GAP = 14f

    private fun titlePaint() = Paint().apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = TITLE_SIZE
        isAntiAlias = true
        color = 0xFF111111.toInt()
    }

    private fun headingPaint() = Paint().apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = HEADING_SIZE
        isAntiAlias = true
        color = 0xFF111111.toInt()
    }

    private fun bodyPaint(bold: Boolean = false) = Paint().apply {
        typeface = Typeface.create(
            Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL
        )
        textSize = BODY_SIZE
        isAntiAlias = true
        color = 0xFF222222.toInt()
    }

    private fun mutedPaint() = Paint().apply {
        typeface = Typeface.DEFAULT
        textSize = SMALL_SIZE
        isAntiAlias = true
        color = 0xFF666666.toInt()
    }

    private fun rulePaint() = Paint().apply {
        color = 0xFFBBBBBB.toInt()
        strokeWidth = 1f
    }

    private fun accentPaint() = Paint().apply {
        color = 0xFF2E7D32.toInt()
        strokeWidth = 2f
    }

    /** Draws pages one at a time; starts a new page when the content overflows. */
    private class Pager(private val doc: PdfDocument) {
        private var page: PdfDocument.Page
        private var canvas: Canvas
        var y = MARGIN
            private set

        init {
            val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
            page = doc.startPage(info)
            canvas = page.canvas
        }

        /** Makes sure [needed] points of vertical space exist, else new page. */
        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_H - MARGIN) {
                doc.finishPage(page)
                val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
                page = doc.startPage(info)
                canvas = page.canvas
                y = MARGIN
            }
        }

        fun finish() = doc.finishPage(page)

        fun text(text: String, paint: Paint, x: Float = MARGIN, dy: Float = LINE_H) {
            ensureSpace(dy)
            canvas.drawText(text, x, y + paint.textSize, paint)
            y += dy
        }

        /** Label left, value right-aligned at the right margin. */
        fun row(label: String, value: String, paint: Paint, bold: Boolean = false) {
            ensureSpace(LINE_H)
            val p = if (bold) bodyPaint(bold = true) else paint
            val clipped = clip(label, p, CONTENT_W - p.measureText(value) - 8f)
            canvas.drawText(clipped, MARGIN, y + p.textSize, p)
            canvas.drawText(
                value, PAGE_W - MARGIN - p.measureText(value), y + p.textSize, p
            )
            y += LINE_H
        }

        fun rule(paint: Paint = rulePaint()) {
            ensureSpace(6f)
            canvas.drawLine(MARGIN, y + 3f, PAGE_W - MARGIN, y + 3f, paint)
            y += 8f
        }

        fun gap(amount: Float = SECTION_GAP) {
            y += amount
        }

        /** Truncates [text] with an ellipsis so it fits [maxWidth]. */
        fun clip(text: String, paint: Paint, maxWidth: Float): String {
            if (paint.measureText(text) <= maxWidth) return text
            var end = text.length
            while (end > 1 && paint.measureText(text.take(end) + "…") > maxWidth) end--
            return text.take(end) + "…"
        }
    }

    /**
     * Generates a monthly-style report PDF. The caller decides the scope —
     * pass the already-filtered numbers for a month, all-time, or a custom
     * range — and matching [title]/[periodLabel].
     *
     * @return the PDF file in [Context.getCacheDir] (subfolder "reports").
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
        val generatedAt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date())
        val doc = PdfDocument()
        val pager = Pager(doc)
        try {
            // Header
            pager.text("HisabFlow", titlePaint(), dy = 26f)
            pager.text(title, headingPaint())
            pager.text(periodLabel, bodyPaint())
            pager.rule(accentPaint())
            pager.gap(4f)

            // Summary
            pager.text("Summary", headingPaint())
            pager.rule()
            pager.row("Total income", formatMoney(incomeMinor, currencySymbol), bodyPaint())
            pager.row("Total expense", formatMoney(expenseMinor, currencySymbol), bodyPaint())
            pager.row(
                "Net savings",
                formatMoney(savingsMinor, currencySymbol),
                bodyPaint(), bold = true
            )
            if (incomeMinor > 0) {
                val rate = FinanceCalculator.savingsRate(incomeMinor, expenseMinor) * 100.0
                pager.row("Savings rate", "%.1f%%".format(rate), bodyPaint())
            }
            // savingsMinor is computed by the caller with
            // FinanceCalculator.netSavings(income, expense); it is displayed
            // as passed so the PDF and the text report always agree.
            pager.gap()

            // Category breakdown
            pager.text("Spending by category", headingPaint())
            pager.rule()
            if (categoryBreakdown.isEmpty()) {
                pager.text("No expenses in this period.", bodyPaint())
            } else {
                for ((name, amount) in categoryBreakdown) {
                    val pct = if (expenseMinor > 0) {
                        "%.1f%%".format(amount.toDouble() / expenseMinor.toDouble() * 100.0)
                    } else {
                        "—"
                    }
                    pager.row(name, "${formatMoney(amount, currencySymbol)}  ($pct)", bodyPaint())
                }
                pager.rule()
                pager.row("Total", formatMoney(expenseMinor, currencySymbol), bodyPaint(), bold = true)
            }
            pager.gap()

            // Top transactions
            pager.text("Top transactions", headingPaint())
            pager.rule()
            if (topTransactions.isEmpty()) {
                pager.text("No transactions in this period.", bodyPaint())
            } else {
                for (tx in topTransactions) {
                    val sign = when (tx.type) {
                        "INCOME" -> "+"
                        "EXPENSE" -> "-"
                        else -> ""
                    }
                    val amount = sign + formatMoney(tx.amountMinor, currencySymbol)
                    pager.row("${tx.dateLabel}  ${tx.title}", amount, bodyPaint())
                }
            }
            pager.gap()

            // Footer
            pager.rule()
            pager.text(
                "Generated by HisabFlow on $generatedAt. All amounts in $currencySymbol.",
                mutedPaint()
            )
            pager.finish()
        } catch (e: Exception) {
            // Never leave a half-written document behind.
            runCatching { pager.finish() }
            doc.close()
            throw e
        }

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "hisabflow-report-$stamp.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }
}
