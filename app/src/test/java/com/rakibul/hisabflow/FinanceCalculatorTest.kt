package com.rakibul.hisabflow

import com.rakibul.hisabflow.domain.FinanceCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceCalculatorTest {

    @Test
    fun `income adds to opening balance`() {
        assertEquals(150_00L, FinanceCalculator.accountBalance(100_00L, 50_00L, 0L, 0L, 0L))
    }

    @Test
    fun `expense subtracts from balance`() {
        assertEquals(70_00L, FinanceCalculator.accountBalance(100_00L, 0L, 30_00L, 0L, 0L))
    }

    @Test
    fun `transfer in and out net to zero`() {
        val afterOut = FinanceCalculator.accountBalance(100_00L, 0L, 0L, 0L, 25_00L)
        val afterIn = FinanceCalculator.accountBalance(100_00L, 0L, 0L, 25_00L, 0L)
        assertEquals(75_00L, afterOut)
        assertEquals(125_00L, afterIn)
        assertEquals(200_00L, afterOut + afterIn)
    }

    @Test
    fun `total balance sums accounts`() {
        assertEquals(300_00L, FinanceCalculator.totalBalance(listOf(100_00L, 150_00L, 50_00L)))
        assertEquals(0L, FinanceCalculator.totalBalance(emptyList()))
    }

    @Test
    fun `net savings is income minus expense`() {
        assertEquals(40_00L, FinanceCalculator.netSavings(100_00L, 60_00L))
        assertEquals(-10_00L, FinanceCalculator.netSavings(50_00L, 60_00L))
    }

    @Test
    fun `savings rate zero income returns zero`() {
        assertEquals(0.0, FinanceCalculator.savingsRate(0L, 50_00L), 0.0)
        assertEquals(0.0, FinanceCalculator.savingsRate(-10L, 0L), 0.0)
    }

    @Test
    fun `savings rate is correct fraction`() {
        assertEquals(0.4, FinanceCalculator.savingsRate(100_00L, 60_00L), 0.0001)
        assertEquals(1.0, FinanceCalculator.savingsRate(100_00L, 0L), 0.0001)
    }

    @Test
    fun `invalid amounts are rejected`() {
        assertFalse(FinanceCalculator.isValidAmount(0L))
        assertFalse(FinanceCalculator.isValidAmount(-1L))
        assertTrue(FinanceCalculator.isValidAmount(1L))
    }
}
