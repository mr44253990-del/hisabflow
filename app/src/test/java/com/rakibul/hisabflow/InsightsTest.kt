package com.rakibul.hisabflow

import com.rakibul.hisabflow.data.database.entity.Budget
import com.rakibul.hisabflow.data.database.entity.Category
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.util.computeInsights
import com.rakibul.hisabflow.util.computeTopMerchants
import com.rakibul.hisabflow.util.computeWeekdaySpend
import com.rakibul.hisabflow.util.computeWeeklyTrend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class InsightsTest {

    /** 2026-11-01 00:00 local, the start of the month under test. */
    private fun nov1(): Long = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** 2026-11-10 12:00 local: 10 days elapsed in a 30-day month. */
    private fun nov10Noon(): Long = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 10, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun tx(
        type: String,
        amountMinor: Long,
        day: Int,
        categoryId: Long? = null,
        merchant: String = "",
        title: String = "Test"
    ): Transaction = Transaction(
        type = type,
        amountMinor = amountMinor,
        title = title,
        categoryId = categoryId,
        accountId = 1L,
        dateEpochMillis = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis,
        merchant = merchant
    )

    @Test
    fun `empty month has no top category and zero projection`() {
        val insights = computeInsights(
            emptyList(), 0L, 0L, emptyList(), emptyList(),
            nowMillis = nov10Noon(), monthStartMillis = nov1()
        )
        assertNull(insights.topCategoryName)
        assertEquals(0L, insights.topCategoryAmountMinor)
        assertEquals(0.0, insights.savingsRatePercent, 0.0)
        assertNull(insights.monthIncomeChangePercent)
        assertNull(insights.bestDayMillis)
        assertNull(insights.worstDayMillis)
        assertEquals(0L, insights.projectedMonthSpendMinor)
        assertTrue(insights.budgetAlerts.isEmpty())
    }

    @Test
    fun `savings rate is zero when income is zero`() {
        val insights = computeInsights(
            listOf(tx("EXPENSE", 50_00L, 2)), 0L, 0L, emptyList(), emptyList(),
            nowMillis = nov10Noon(), monthStartMillis = nov1()
        )
        assertEquals(0.0, insights.savingsRatePercent, 0.0)
    }

    @Test
    fun `savings rate and top category are correct`() {
        val food = Category(id = 1L, name = "Food", type = "EXPENSE")
        val txs = listOf(
            tx("INCOME", 100_00L, 1),
            tx("EXPENSE", 60_00L, 2, categoryId = 1L),
            tx("EXPENSE", 10_00L, 3, categoryId = 2L)
        )
        val insights = computeInsights(
            txs, 50_00L, 35_00L, listOf(food), emptyList(),
            nowMillis = nov10Noon(), monthStartMillis = nov1()
        )
        // (100 - 70) / 100 = 30%.
        assertEquals(30.0, insights.savingsRatePercent, 0.001)
        assertEquals("Food", insights.topCategoryName)
        assertEquals(60_00L, insights.topCategoryAmountMinor)
        // Income doubled vs last month, expense doubled vs last month.
        assertEquals(100.0, insights.monthIncomeChangePercent!!, 0.001)
        assertEquals(100.0, insights.monthExpenseChangePercent!!, 0.001)
        // Daily average: 70_00 over 10 elapsed days.
        assertEquals(7_00L, insights.dailyAverageSpendMinor)
    }

    @Test
    fun `projected spend scales spend so far to the full month`() {
        // 30_00 spent in 10 of 30 days -> 90_00 projected.
        val insights = computeInsights(
            listOf(tx("EXPENSE", 30_00L, 5)), 0L, 0L, emptyList(), emptyList(),
            nowMillis = nov10Noon(), monthStartMillis = nov1()
        )
        assertEquals(90_00L, insights.projectedMonthSpendMinor)
    }

    @Test
    fun `budget alerts fire at 80 percent and over budget`() {
        val food = Category(id = 1L, name = "Food", type = "EXPENSE")
        val budgets = listOf(Budget(id = 1L, categoryId = 1L, monthKey = "2026-11", limitMinor = 100_00L))
        val approaching = computeInsights(
            listOf(tx("EXPENSE", 85_00L, 2, categoryId = 1L)), 0L, 0L,
            listOf(food), budgets, nowMillis = nov10Noon(), monthStartMillis = nov1()
        )
        assertEquals(1, approaching.budgetAlerts.size)
        assertTrue(approaching.budgetAlerts[0].contains("85%"))
        val over = computeInsights(
            listOf(tx("EXPENSE", 120_00L, 2, categoryId = 1L)), 0L, 0L,
            listOf(food), budgets, nowMillis = nov10Noon(), monthStartMillis = nov1()
        )
        assertEquals(1, over.budgetAlerts.size)
        assertTrue(over.budgetAlerts[0].contains("over budget"))
        val fine = computeInsights(
            listOf(tx("EXPENSE", 50_00L, 2, categoryId = 1L)), 0L, 0L,
            listOf(food), budgets, nowMillis = nov10Noon(), monthStartMillis = nov1()
        )
        assertTrue(fine.budgetAlerts.isEmpty())
    }

    @Test
    fun `best day is lowest spend day and worst day is highest`() {
        val txs = listOf(
            tx("EXPENSE", 10_00L, 2),
            tx("EXPENSE", 40_00L, 5),
            tx("EXPENSE", 20_00L, 7)
        )
        val insights = computeInsights(
            txs, 0L, 0L, emptyList(), emptyList(),
            nowMillis = nov10Noon(), monthStartMillis = nov1()
        )
        assertEquals(10_00L, insights.bestDayAmountMinor)
        assertEquals(40_00L, insights.worstDayAmountMinor)
        assertTrue(insights.bestDayMillis!! < insights.worstDayMillis!!)
    }

    @Test
    fun `weekly trend always has 7 days ending today`() {
        val txs = listOf(
            tx("INCOME", 20_00L, 10),
            tx("EXPENSE", 5_00L, 10),
            tx("EXPENSE", 7_00L, 9)
        )
        val trend = computeWeeklyTrend(txs, nov10Noon())
        assertEquals(7, trend.size)
        val today = trend.last()
        assertEquals(20_00L, today.incomeMinor)
        assertEquals(5_00L, today.expenseMinor)
        assertEquals(7_00L, trend[trend.size - 2].expenseMinor)
        assertTrue(today.label.contains("10"))
    }

    @Test
    fun `weekday spend puts Monday first`() {
        // 2026-11-02 is a Monday; 2026-11-07 is a Saturday.
        val spend = computeWeekdaySpend(
            listOf(tx("EXPENSE", 10_00L, 2), tx("EXPENSE", 30_00L, 7))
        )
        assertEquals(7, spend.size)
        assertEquals("Mon", spend[0].label)
        assertEquals(10_00L, spend[0].totalMinor)
        assertEquals("Sat", spend[5].label)
        assertEquals(30_00L, spend[5].totalMinor)
        assertEquals("Sun", spend[6].label)
        assertEquals(0L, spend[6].totalMinor)
    }

    @Test
    fun `top merchants rank by total and fall back to title`() {
        val txs = listOf(
            tx("EXPENSE", 10_00L, 2, merchant = "Shop A"),
            tx("EXPENSE", 25_00L, 3, merchant = "Shop A"),
            tx("EXPENSE", 50_00L, 4, title = "Corner Store"),
            tx("EXPENSE", 5_00L, 5, merchant = "Shop B")
        )
        val top = computeTopMerchants(txs)
        assertEquals(3, top.size)
        assertEquals("Corner Store", top[0].name)
        assertEquals(50_00L, top[0].totalMinor)
        assertEquals("Shop A", top[1].name)
        assertEquals(35_00L, top[1].totalMinor)
        assertEquals(2, top[1].transactionCount)
    }
}
