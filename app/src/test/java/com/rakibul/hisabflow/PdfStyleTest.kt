package com.rakibul.hisabflow

import com.rakibul.hisabflow.ui.viewmodel.CategoryBreakdownRow
import com.rakibul.hisabflow.ui.viewmodel.MonthReportData
import com.rakibul.hisabflow.ui.viewmodel.MonthlyTrendPoint
import com.rakibul.hisabflow.ui.viewmodel.ShareReportData
import com.rakibul.hisabflow.util.PdfStyle
import com.rakibul.hisabflow.util.ReportPagination
import com.rakibul.hisabflow.util.ReportSection
import com.rakibul.hisabflow.util.ReportTemplate
import com.rakibul.hisabflow.util.ReportTransactionRow
import com.rakibul.hisabflow.util.TextReportFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfStyleTest {

    // ---- template persistence: style survives encode/decode ----

    @Test
    fun `every style round-trips through encode and decode`() {
        for (style in PdfStyle.entries) {
            val template = ReportTemplate(
                sections = listOf(ReportSection.SUMMARY, ReportSection.CATEGORY_BREAKDOWN),
                pdfStyle = style
            )
            val decoded = ReportTemplate.decode(template.encode())
            assertEquals(style, decoded.pdfStyle)
            assertEquals(template.sections, decoded.sections)
        }
    }

    @Test
    fun `default template is NORMAL`() {
        assertEquals(PdfStyle.NORMAL, ReportTemplate.DEFAULT.pdfStyle)
        assertEquals(PdfStyle.NORMAL, ReportTemplate.decode(null).pdfStyle)
        assertEquals(PdfStyle.NORMAL, ReportTemplate.decode("").pdfStyle)
    }

    @Test
    fun `v1-2 saved template without a style decodes as NORMAL`() {
        // Exactly what v1.2 wrote: sections + filter, no third segment.
        val decoded = ReportTemplate.decode("SUMMARY,INCOME_EXPENSE|type=EXPENSE")
        assertEquals(PdfStyle.NORMAL, decoded.pdfStyle)
        assertEquals(
            listOf(ReportSection.SUMMARY, ReportSection.INCOME_EXPENSE),
            decoded.sections
        )
        assertEquals("EXPENSE", decoded.filter.type)
    }

    @Test
    fun `unknown style name falls back to NORMAL and keeps the rest`() {
        val decoded = ReportTemplate.decode("SUMMARY||style=FANCY")
        assertEquals(PdfStyle.NORMAL, decoded.pdfStyle)
        assertEquals(listOf(ReportSection.SUMMARY), decoded.sections)
    }

    @Test
    fun `garbage still decodes to the default template`() {
        assertEquals(ReportTemplate.DEFAULT, ReportTemplate.decode("!!!"))
    }

    @Test
    fun `copy keeps the style when sections change`() {
        val template = ReportTemplate.DEFAULT.copy(pdfStyle = PdfStyle.ADVANCED)
        val moved = template.copy(
            sections = ReportTemplate.moveSectionUp(template.sections, ReportSection.GOALS)
        )
        assertEquals(PdfStyle.ADVANCED, moved.pdfStyle)
    }

    // ---- pagination: one page per month ----

    @Test
    fun `one small month is one page, two months are two pages`() {
        val plan = ReportPagination.planReport(
            monthKeys = listOf("2026-10", "2026-11"),
            monthRowCounts = mapOf("2026-10" to 10, "2026-11" to 12),
            coverRows = 0,
            trendRows = 0,
            plansRows = 0
        )
        assertEquals(2, plan.totalPages)
        assertEquals(1, plan.monthPages["2026-10"])
        assertEquals(1, plan.monthPages["2026-11"])
        assertEquals(0, plan.coverPages)
    }

    @Test
    fun `a month with many transaction rows spills to extra pages for that month only`() {
        val plan = ReportPagination.planReport(
            monthKeys = listOf("2026-10", "2026-11"),
            monthRowCounts = mapOf(
                "2026-10" to 10,
                // 32 on the first page + 8 on a continuation page.
                "2026-11" to ReportPagination.FIRST_PAGE_ROWS + 8
            ),
            coverRows = 0,
            trendRows = 0,
            plansRows = 0
        )
        assertEquals(1, plan.monthPages["2026-10"])
        assertEquals(2, plan.monthPages["2026-11"])
        assertEquals(3, plan.totalPages)
    }

    @Test
    fun `multi-month cover adds its own pages on top of the month pages`() {
        val plan = ReportPagination.planReport(
            monthKeys = listOf("2026-11"),
            monthRowCounts = mapOf("2026-11" to 5),
            coverRows = 10,
            trendRows = 4,
            plansRows = 0
        )
        assertEquals(1, plan.coverPages)
        assertEquals(1, plan.monthPages["2026-11"])
        assertEquals(1, plan.trendPages)
        assertEquals(3, plan.totalPages)
    }

    // ---- text reports: all three styles respect sections and filters ----

    private fun sampleReport(): ShareReportData {
        val txs = listOf(
            ReportTransactionRow("2026-11-28", "Lunch", 20000, "EXPENSE"),
            ReportTransactionRow("2026-11-28", "Salary", 125000, "INCOME"),
            ReportTransactionRow("2026-11-27", "Bus", 5000, "EXPENSE")
        )
        val month = MonthReportData(
            monthKey = "2026-11",
            monthLabel = "November 2026",
            incomeMinor = 125000,
            expenseMinor = 25000,
            savingsMinor = 100000,
            categoryBreakdown = listOf(
                CategoryBreakdownRow("Food", 20000, 0),
                CategoryBreakdownRow("Transport", 5000, 0)
            ),
            transactions = txs
        )
        return ShareReportData(
            title = "HisabFlow Report",
            periodLabel = "November 2026",
            incomeMinor = 125000,
            expenseMinor = 25000,
            savingsMinor = 100000,
            categoryBreakdown = listOf("Food" to 20000L, "Transport" to 5000L),
            topTransactions = txs,
            monthlyTrend = listOf(
                MonthlyTrendPoint("2026-11", "November 2026", 125000, 25000)
            ),
            monthPages = listOf(month)
        )
    }

    @Test
    fun `normal text keeps the v1-2 shape`() {
        val text = TextReportFormatter.formatCustomReport(
            sampleReport(), ReportTemplate.DEFAULT, "৳"
        )
        assertTrue(text.contains("Total income"))
        assertTrue(text.contains("SUMMARY"))
        assertTrue(text.contains("TOP TRANSACTIONS"))
    }

    @Test
    fun `advanced text is fully Bengali with real numbers`() {
        val text = TextReportFormatter.formatCustomReport(
            sampleReport(),
            ReportTemplate.DEFAULT.copy(pdfStyle = PdfStyle.ADVANCED),
            "৳"
        )
        assertTrue(text.contains("মোট আয়: ৳১,২৫০"))
        assertTrue(text.contains("মোট খরচ: ৳২৫০"))
        assertTrue(text.contains("নিট সঞ্চয়: ৳১,০০০"))
        assertTrue(text.contains("সারসংক্ষেপ"))
        assertTrue(text.contains("দিনভিত্তিক বিশ্লেষণ"))
        assertTrue(text.contains("লেনদেনের তালিকা"))
        assertTrue(text.contains("হিসাব মিলিয়ে দেখা"))
        assertTrue(text.contains("মিলেছে"))
        assertTrue(text.contains("২৮ নভেম্বর ২০২৬, শনিবার"))
        assertTrue(text.contains("শব্দের মানে ও হিসাবের নিয়ম"))
        assertTrue(text.contains("তথ্যসূত্র: HisabFlow"))
        assertFalse(text.contains("Total income"))
        assertFalse(text.contains("SUMMARY"))
    }

    @Test
    fun `minimal text is plain with no bars or divider art`() {
        val text = TextReportFormatter.formatCustomReport(
            sampleReport(),
            ReportTemplate.DEFAULT.copy(pdfStyle = PdfStyle.MINIMAL),
            "৳"
        )
        assertTrue(text.contains("Total income:"))
        assertTrue(text.contains("Transactions:"))
        assertTrue(text.contains("2026-11-28  Salary  +"))
        assertFalse(text.contains("█"))
        assertFalse(text.contains("═"))
        assertFalse(text.contains("─"))
    }

    @Test
    fun `a disabled section appears in no style`() {
        val summaryOnly = ReportTemplate(
            sections = listOf(ReportSection.SUMMARY),
            pdfStyle = PdfStyle.NORMAL
        )
        for (style in PdfStyle.entries) {
            val text = TextReportFormatter.formatCustomReport(
                sampleReport(), summaryOnly.copy(pdfStyle = style), "৳"
            )
            assertFalse("style $style must not show transactions", text.contains("TOP TRANSACTIONS"))
            // Newline-terminated: the verification line mentions the category
            // sum ("খরচের বিভাজনের যোগফল") but that is derived content, not
            // the disabled breakdown section.
            assertFalse("style $style must not show transactions", text.contains("লেনদেনের তালিকা\n"))
            assertFalse("style $style must not show transactions", text.contains("Transactions:"))
            assertFalse("style $style must not show categories", text.contains("SPENDING BY CATEGORY"))
            assertFalse("style $style must not show categories", text.contains("খরচের বিভাজন\n"))
            assertFalse("style $style must not show categories", text.contains("Spending by category:"))
        }
    }
}
