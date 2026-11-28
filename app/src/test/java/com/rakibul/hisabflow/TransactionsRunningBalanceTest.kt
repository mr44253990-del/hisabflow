package com.rakibul.hisabflow

import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.ui.screens.finance.bengaliWeekdayName
import com.rakibul.hisabflow.ui.viewmodel.TransactionsViewModel
import com.rakibul.hisabflow.util.DateUtils
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionsRunningBalanceTest {

    private fun tx(
        id: Long,
        type: String,
        amountMinor: Long,
        dayOffset: Int
    ): Transaction {
        val day = DateUtils.startOfDay(System.currentTimeMillis()) + dayOffset * 86_400_000L
        return Transaction(
            id = id,
            accountId = 1L,
            type = type,
            title = "t$id",
            amountMinor = amountMinor,
            dateEpochMillis = day + 3_600_000L,
            categoryId = null,
            toAccountId = if (type == "TRANSFER") 2L else null,
            description = "",
            merchant = ""
        )
    }

    @Test
    fun `empty list has no running balances`() {
        assertTrue(TransactionsViewModel.computeDayRunningBalances(emptyList()).isEmpty())
    }

    @Test
    fun `income adds and expense subtracts across days`() {
        val day0 = DateUtils.startOfDay(System.currentTimeMillis())
        val day1 = day0 + 86_400_000L
        val balances = TransactionsViewModel.computeDayRunningBalances(
            listOf(
                tx(1, "INCOME", 10_000L, 0),
                tx(2, "EXPENSE", 3_000L, 0),
                tx(3, "INCOME", 5_000L, 1)
            )
        )
        assertEquals(mapOf(day0 to 7_000L, day1 to 12_000L), balances)
    }

    @Test
    fun `transfers net to zero in the running balance`() {
        val day0 = DateUtils.startOfDay(System.currentTimeMillis())
        val balances = TransactionsViewModel.computeDayRunningBalances(
            listOf(
                tx(1, "INCOME", 10_000L, 0),
                tx(2, "TRANSFER", 4_000L, 0)
            )
        )
        assertEquals(mapOf(day0 to 10_000L), balances)
    }

    @Test
    fun `running balance is cumulative in day order regardless of input order`() {
        val day0 = DateUtils.startOfDay(System.currentTimeMillis())
        val day1 = day0 + 86_400_000L
        val balances = TransactionsViewModel.computeDayRunningBalances(
            listOf(
                tx(3, "EXPENSE", 1_000L, 1),
                tx(1, "INCOME", 5_000L, 0),
                tx(2, "EXPENSE", 2_000L, 0)
            )
        )
        assertEquals(mapOf(day0 to 3_000L, day1 to 2_000L), balances)
    }

    @Test
    fun `signed amount is positive for income negative for expense zero for transfer`() {
        assertEquals(1_500L, TransactionsViewModel.signedAmountMinor(tx(1, "INCOME", 1_500L, 0)))
        assertEquals(-1_500L, TransactionsViewModel.signedAmountMinor(tx(2, "EXPENSE", 1_500L, 0)))
        assertEquals(0L, TransactionsViewModel.signedAmountMinor(tx(3, "TRANSFER", 1_500L, 0)))
    }

    @Test
    fun `bengali weekday names cover all seven days`() {
        assertEquals("রবিবার", bengaliWeekdayName(Calendar.SUNDAY))
        assertEquals("সোমবার", bengaliWeekdayName(Calendar.MONDAY))
        assertEquals("মঙ্গলবার", bengaliWeekdayName(Calendar.TUESDAY))
        assertEquals("বুধবার", bengaliWeekdayName(Calendar.WEDNESDAY))
        assertEquals("বৃহস্পতিবার", bengaliWeekdayName(Calendar.THURSDAY))
        assertEquals("শুক্রবার", bengaliWeekdayName(Calendar.FRIDAY))
        assertEquals("শনিবার", bengaliWeekdayName(Calendar.SATURDAY))
    }
}
