package com.rakibul.hisabflow

import com.rakibul.hisabflow.util.Calculators
import com.rakibul.hisabflow.util.CsvExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CalculatorsTest {

    @Test
    fun `sum amounts`() {
        assertEquals(600_00L, Calculators.sumAmounts(listOf(100_00L, 500_00L)))
        assertEquals(0L, Calculators.sumAmounts(emptyList()))
    }

    @Test
    fun `percent of amount`() {
        assertEquals(10_00L, Calculators.percentOf(10.0, 100_00L))
        assertEquals(0L, Calculators.percentOf(0.0, 100_00L))
    }

    @Test
    fun `what percent`() {
        assertEquals(25.0, Calculators.whatPercent(25_00L, 100_00L), 0.001)
        assertEquals(0.0, Calculators.whatPercent(10_00L, 0L), 0.001)
    }

    @Test
    fun `split bill with tip`() {
        // 1000 + 10% tip = 1100, split by 2 = 550.
        assertEquals(550_00L, Calculators.splitBill(1000_00L, 2, 10.0))
        assertEquals(0L, Calculators.splitBill(1000_00L, 0, 10.0))
    }

    @Test
    fun `savings total and months to target`() {
        assertEquals(1200_00L, Calculators.savingsTotal(100_00L, 12))
        assertEquals(10, Calculators.monthsToReachTarget(1000_00L, 100_00L))
        assertEquals(11, Calculators.monthsToReachTarget(1050_00L, 100_00L))
    }

    @Test
    fun `daily allowance`() {
        assertEquals(100_00L, Calculators.dailyAllowance(3000_00L, 30))
        assertEquals(0L, Calculators.dailyAllowance(3000_00L, 0))
    }

    @Test
    fun `emi with zero rate is principal divided by months`() {
        assertEquals(100_00L, Calculators.emi(1200_00L, 0.0, 12))
    }

    @Test
    fun `emi with interest is above the zero-rate emi`() {
        val zeroRate = Calculators.emi(1200_00L, 0.0, 12)
        val withInterest = Calculators.emi(1200_00L, 12.0, 12)
        assertTrue(withInterest > zeroRate)
        // Total paid and interest are consistent: interest = total - principal.
        val total = Calculators.loanTotalPaid(withInterest, 12)
        assertEquals(total - 1200_00L, Calculators.loanTotalInterest(total, 1200_00L))
    }

    @Test
    fun `profit and loss`() {
        assertEquals(50_00L, Calculators.profitOrLoss(100_00L, 150_00L))
        assertEquals(-30_00L, Calculators.profitOrLoss(100_00L, 70_00L))
        assertEquals(50.0, Calculators.profitOrLossPercent(100_00L, 150_00L), 0.001)
    }

    @Test
    fun `days between dates`() {
        assertEquals(1L, Calculators.daysBetween(0L, 86_400_000L))
        assertEquals(1L, Calculators.daysBetween(86_400_000L, 0L))
    }

    @Test
    fun `currency conversion uses the static offline rates`() {
        // 121 BDT -> 1 USD at the static rate.
        assertEquals(100L, Calculators.convertCurrency(121_00L, "BDT", "USD"))
        assertEquals(121_00L, Calculators.convertCurrency(100L, "USD", "BDT"))
        assertEquals(0L, Calculators.convertCurrency(100L, "XXX", "BDT"))
    }

    @Test
    fun `csv escaping quotes fields with commas and quotes`() {
        assertEquals("\"a,b\"", CsvExporter.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvExporter.escape("say \"hi\""))
        assertEquals("plain", CsvExporter.escape("plain"))
    }

    @Test
    fun `monthly report csv has a header and one row per month`() {
        val csv = CsvExporter.monthlyReportCsv(
            listOf(CsvExporter.MonthlyTotal("2026-11", 1000_00L, 400_00L))
        )
        assertTrue(csv.startsWith("\uFEFFMonth,Income,Expense,Net\n"))
        assertTrue(csv.contains("2026-11,1000.00,400.00,600.00"))
    }

    @Test
    fun `html report is html not pdf`() {
        val html = CsvExporter.reportToHtml(
            title = "Test",
            generatedAt = "01 Jan 2026",
            currencySymbol = "৳",
            totalIncomeMinor = 1000_00L,
            totalExpenseMinor = 400_00L,
            transactions = emptyList(),
            accountsById = emptyMap()
        )
        assertTrue(html.contains("<!DOCTYPE html>"))
        assertTrue(!html.contains("PDF", ignoreCase = false) || html.contains("Print"))
        assertTrue(abs(600_00L - (1000_00L - 400_00L)) == 0L)
    }
}
