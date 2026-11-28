package com.rakibul.hisabflow

import com.rakibul.hisabflow.util.AdvancedReportMath
import com.rakibul.hisabflow.util.BengaliFormat
import com.rakibul.hisabflow.util.ReportTransactionRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BengaliFormatTest {

    // ---- digits ----

    @Test
    fun `digits 0-9 convert to Bengali digits`() {
        assertEquals("০১২৩৪৫৬৭৮৯", BengaliFormat.toBengaliDigits("0123456789"))
        assertEquals("১২৫০", BengaliFormat.toBengaliDigits(1250))
        assertEquals("২২–২৮ নভেম্বর ২০২৬", BengaliFormat.toBengaliDigits("22–28 November 2026".replace("November", "নভেম্বর")))
    }

    @Test
    fun `non-digits pass through unchanged`() {
        assertEquals("৳১,২৫০.৫০", BengaliFormat.toBengaliDigits("৳1,250.50"))
        assertEquals("৩৮.৪%", BengaliFormat.toBengaliDigits("38.4%"))
    }

    // ---- months and weekdays ----

    @Test
    fun `all twelve month names`() {
        assertEquals("জানুয়ারি", BengaliFormat.monthName(1))
        assertEquals("নভেম্বর", BengaliFormat.monthName(11))
        assertEquals("ডিসেম্বর", BengaliFormat.monthName(12))
        assertEquals("", BengaliFormat.monthName(13))
        assertEquals("", BengaliFormat.monthName(0))
    }

    @Test
    fun `month key to Bengali month year`() {
        assertEquals("নভেম্বর ২০২৬", BengaliFormat.monthKeyToBengali("2026-11"))
        assertEquals("জানুয়ারি ২০২৫", BengaliFormat.monthKeyToBengali("2025-01"))
        // Malformed keys fall back to themselves, never throw.
        assertEquals("garbage", BengaliFormat.monthKeyToBengali("garbage"))
        assertEquals("2026-13", BengaliFormat.monthKeyToBengali("2026-13"))
    }

    @Test
    fun `weekday names match the real calendar`() {
        // 2026-11-22 was a Sunday, 2026-11-28 a Saturday (verified with date).
        assertEquals("রবিবার", BengaliFormat.weekdayNameForDate("2026-11-22"))
        assertEquals("সোমবার", BengaliFormat.weekdayNameForDate("2026-11-23"))
        assertEquals("শুক্রবার", BengaliFormat.weekdayNameForDate("2026-11-27"))
        assertEquals("শনিবার", BengaliFormat.weekdayNameForDate("2026-11-28"))
        assertEquals("", BengaliFormat.weekdayNameForDate("not-a-date"))
        assertEquals("রবিবার", BengaliFormat.weekdayName(java.util.Calendar.SUNDAY))
        assertEquals("শনিবার", BengaliFormat.weekdayName(java.util.Calendar.SATURDAY))
    }

    // ---- dates and money ----

    @Test
    fun `iso date to Bengali date`() {
        assertEquals("২৮ নভেম্বর ২০২৬", BengaliFormat.formatBengaliDate("2026-11-28"))
        assertEquals("১ জানুয়ারি ২০২৫", BengaliFormat.formatBengaliDate("2025-01-01"))
        assertEquals("garbage", BengaliFormat.formatBengaliDate("garbage"))
    }

    @Test
    fun `date range in the reference style`() {
        assertEquals(
            "২২–২৮ নভেম্বর ২০২৬ · ৭ দিন",
            BengaliFormat.formatBengaliDateRange("2026-11-22", "2026-11-28", 7)
        )
        assertEquals(
            "২২ নভেম্বর – ২৮ ডিসেম্বর ২০২৬ · ৩৭ দিন",
            BengaliFormat.formatBengaliDateRange("2026-11-22", "2026-12-28", 37)
        )
        assertEquals(
            "২২–২৮ নভেম্বর ২০২৬",
            BengaliFormat.formatBengaliDateRange("2026-11-22", "2026-11-28", 0)
        )
    }

    @Test
    fun `money uses Bengali digits and whole Taka when there are no paisa`() {
        assertEquals("৳১,২৫০", BengaliFormat.formatBengaliMoney(125000))
        assertEquals("৳৭৭০", BengaliFormat.formatBengaliMoney(77000))
        assertEquals("৳৪৮০", BengaliFormat.formatBengaliMoney(48000))
        assertEquals("৳১,২৫০.৫০", BengaliFormat.formatBengaliMoney(125050))
        assertEquals("৳০", BengaliFormat.formatBengaliMoney(0))
        assertEquals("-৳১,২৫০", BengaliFormat.formatBengaliMoney(-125000))
    }

    @Test
    fun `savings rate formats with one decimal like the reference`() {
        assertEquals("৩৮.৪%", BengaliFormat.formatBengaliPercent(0.384))
        assertEquals("০.০%", BengaliFormat.formatBengaliPercent(0.0))
        assertEquals("১০০.০%", BengaliFormat.formatBengaliPercent(1.0))
    }

    // ---- shared advanced-report math ----

    private fun sampleTxs() = listOf(
        ReportTransactionRow("2026-11-28", "Lunch", 20000, "EXPENSE"),
        ReportTransactionRow("2026-11-28", "Salary", 125000, "INCOME"),
        ReportTransactionRow("2026-11-27", "Bus", 5000, "EXPENSE")
    )

    @Test
    fun `daily summaries are oldest-first with running balances`() {
        val daily = AdvancedReportMath.dailySummaries(sampleTxs())
        assertEquals(2, daily.size)
        assertEquals("2026-11-27", daily[0].dateLabel)
        assertEquals("শুক্রবার", daily[0].weekday)
        assertEquals(0L, daily[0].incomeMinor)
        assertEquals(5000L, daily[0].expenseMinor)
        assertEquals(-5000L, daily[0].netMinor)
        assertEquals(-5000L, daily[0].runningBalanceMinor)
        assertEquals("2026-11-28", daily[1].dateLabel)
        assertEquals("শনিবার", daily[1].weekday)
        assertEquals(125000L, daily[1].incomeMinor)
        assertEquals(20000L, daily[1].expenseMinor)
        assertEquals(100000L, daily[1].runningBalanceMinor)
    }

    @Test
    fun `running balance by index follows chronological order`() {
        val balances = AdvancedReportMath.runningBalanceByIndex(sampleTxs())
        // Bus (oldest, index 2) first: -5000. Salary (index 1) last: 100000.
        assertEquals(-5000L, balances[2])
        assertEquals(100000L, balances[1])
    }

    @Test
    fun `income sources group by title largest first`() {
        val sources = AdvancedReportMath.incomeSources(sampleTxs())
        assertEquals(1, sources.size)
        assertEquals("Salary", sources[0].title)
        assertEquals(125000L, sources[0].amountMinor)
        assertEquals(1, sources[0].count)
    }

    @Test
    fun `verification passes when every sum agrees`() {
        val daily = AdvancedReportMath.dailySummaries(sampleTxs())
        val result = AdvancedReportMath.verify(
            incomeMinor = 125000,
            expenseMinor = 25000,
            savingsMinor = 100000,
            categoryAmounts = listOf(20000, 5000),
            daily = daily
        )
        assertTrue(result.incomeMinusExpenseEqualsSavings)
        assertTrue(result.categorySumEqualsExpense)
        assertTrue(result.dailySumsEqualTotals)
        assertTrue(result.finalBalanceEqualsSavings)
        assertEquals(0.8, result.savingsRate, 0.0001)
    }

    @Test
    fun `verification fails honestly when a sum disagrees`() {
        val daily = AdvancedReportMath.dailySummaries(sampleTxs())
        val result = AdvancedReportMath.verify(
            incomeMinor = 125000,
            expenseMinor = 25000,
            savingsMinor = 99999, // wrong on purpose
            categoryAmounts = listOf(20000, 5000),
            daily = daily
        )
        assertEquals(false, result.incomeMinusExpenseEqualsSavings)
        assertEquals(false, result.finalBalanceEqualsSavings)
        assertTrue(result.categorySumEqualsExpense)
        assertTrue(result.dailySumsEqualTotals)
    }

    @Test
    fun `daily average divides by day count`() {
        assertEquals(17857L, AdvancedReportMath.dailyAverage(125000, 7))
        assertEquals(0L, AdvancedReportMath.dailyAverage(125000, 0))
    }
}
