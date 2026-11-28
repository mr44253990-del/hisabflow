package com.rakibul.hisabflow

import com.rakibul.hisabflow.data.ai.LocalMoneyParser
import com.rakibul.hisabflow.data.ai.QuestionKind
import com.rakibul.hisabflow.data.ai.QuestionPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * Unit tests for the offline Bengali/English money parser (Agent D, v1.2).
 * Money is Long minor units (1 Taka = 100); no Double anywhere.
 */
class LocalMoneyParserTest {

    /** Saturday 28 Nov 2026, 12:00 local time — fixed so dates are deterministic. */
    private val now: Long = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 28, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun startOfDay(millis: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun noonDaysAgo(days: Int): Long =
        startOfDay(now) - days * 86_400_000L + 12 * 3_600_000L

    // ---- digits & amounts ----

    @Test
    fun `normalizeDigits converts Bengali digits`() {
        assertEquals("500", LocalMoneyParser.normalizeDigits("৫০০"))
        assertEquals("1234.56", LocalMoneyParser.normalizeDigits("১২৩৪.৫৬"))
        assertEquals("abc 100", LocalMoneyParser.normalizeDigits("abc 100"))
    }

    @Test
    fun `takaToMinor converts whole and decimal amounts`() {
        assertEquals(500_00L, LocalMoneyParser.takaToMinor("500"))
        assertEquals(1234_56L, LocalMoneyParser.takaToMinor("1234.56"))
        assertEquals(99_50L, LocalMoneyParser.takaToMinor("99.5"))
        assertEquals(1000_00L, LocalMoneyParser.takaToMinor("1,000"))
    }

    @Test
    fun `takaToMinor rejects zero and bad input`() {
        assertNull(LocalMoneyParser.takaToMinor("0"))
        assertNull(LocalMoneyParser.takaToMinor("0.00"))
        assertNull(LocalMoneyParser.takaToMinor("10.123"))
        assertNull(LocalMoneyParser.takaToMinor(""))
        assertNull(LocalMoneyParser.takaToMinor("abc"))
    }

    // ---- the example from the task ----

    @Test
    fun `task example parses two entries`() {
        val result = LocalMoneyParser.parse(
            "আজ ৫০০ টাকা খাবারে খরচ হয়েছে, গতকাল ১০০০ টাকা বেতন পেয়েছি", now
        )
        assertEquals(2, result.entries.size)
        val food = result.entries[0]
        assertEquals("EXPENSE", food.type)
        assertEquals(500_00L, food.amountMinor)
        assertEquals("Food", food.categoryName)
        assertEquals(now, food.dateEpochMillis) // আজ, current time
        val salary = result.entries[1]
        assertEquals("INCOME", salary.type)
        assertEquals(1000_00L, salary.amountMinor)
        assertEquals("Salary", salary.categoryName)
        assertEquals(noonDaysAgo(1), salary.dateEpochMillis) // গতকাল, noon
    }

    // ---- dates ----

    @Test
    fun `yesterday and day before yesterday`() {
        val result = LocalMoneyParser.parse(
            "গতকাল ২০০ টাকা যাতায়াতে খরচ, গত পরশু ৩০০ টাকা বাজারে খরচ", now
        )
        assertEquals(2, result.entries.size)
        assertEquals(noonDaysAgo(1), result.entries[0].dateEpochMillis)
        assertEquals(noonDaysAgo(2), result.entries[1].dateEpochMillis)
    }

    @Test
    fun `last Monday resolves to the most recent Monday`() {
        // Now is Saturday 28 Nov 2026; গত সোমবার = Monday 23 Nov (-5 days).
        val result = LocalMoneyParser.parse("গত সোমবার ৩০০ টাকা বাজারে খরচ হয়েছে", now)
        assertEquals(1, result.entries.size)
        assertEquals(noonDaysAgo(5), result.entries[0].dateEpochMillis)
    }

    @Test
    fun `bare weekday resolves to the most recent such day`() {
        // Now is Saturday; শুক্রবার = Friday 27 Nov (-1 day).
        val result = LocalMoneyParser.parse("শুক্রবার ২০০ টাকা খাবারে খরচ হয়েছে", now)
        assertEquals(1, result.entries.size)
        assertEquals(noonDaysAgo(1), result.entries[0].dateEpochMillis)
    }

    @Test
    fun `numeric date is parsed`() {
        val result = LocalMoneyParser.parse("15/11/2026 500 টাকা খাবারে খরচ হয়েছে", now)
        assertEquals(1, result.entries.size)
        val expected = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expected, result.entries[0].dateEpochMillis)
    }

    // ---- categories ----

    @Test
    fun `Bengali and English category keywords`() {
        val cases = mapOf(
            "আজ ৮০০০ টাকা ভাড়া দিয়েছি" to "Rent",
            "আজ ৫০০ টাকা বাজারে খরচ" to "Shopping",
            "আজ ১০০ টাকা রিকশা ভাড়া" to "Transport",
            "spent 250 taka on transport today" to "Transport",
            "spent 1200 taka on shopping today" to "Shopping",
            "আজ ২০০ টাকা ওষুধ কিনেছি" to "Medicine",
            "আজ ১৫০ টাকা মোবাইল রিচার্জ করেছি" to "Mobile Recharge"
        )
        for ((text, expectedCategory) in cases) {
            val result = LocalMoneyParser.parse(text, now)
            assertEquals("for: $text", 1, result.entries.size)
            assertEquals("for: $text", expectedCategory, result.entries[0].categoryName)
        }
    }

    @Test
    fun `nearest keyword wins when two entries share one message`() {
        val result = LocalMoneyParser.parse(
            "আজ খাবারে ৫০০ টাকা আর যাতায়াতে ২০০ টাকা খরচ হয়েছে", now
        )
        assertEquals(2, result.entries.size)
        assertEquals("Food", result.entries[0].categoryName)
        assertEquals("Transport", result.entries[1].categoryName)
    }

    // ---- income vs expense ----

    @Test
    fun `income verbs beat the expense default`() {
        val income = LocalMoneyParser.parse("বেতন পেয়েছি ৫০০০০ টাকা", now)
        assertEquals("INCOME", income.entries[0].type)
        assertEquals("Salary", income.entries[0].categoryName)

        val freelance = LocalMoneyParser.parse("freelancing থেকে ৫০০০ টাকা আয় হয়েছে", now)
        assertEquals("INCOME", freelance.entries[0].type)

        val expense = LocalMoneyParser.parse("ভাড়া দিয়েছি ৮০০০ টাকা", now)
        assertEquals("EXPENSE", expense.entries[0].type)
        assertEquals("Rent", expense.entries[0].categoryName)
    }

    // ---- many entries in one message ----

    @Test
    fun `twelve entries in one message each become a separate entry`() {
        val parts = (1..12).map { i -> "খাবারে ${i * 100} টাকা খরচ" }
        val result = LocalMoneyParser.parse(parts.joinToString(", "), now)
        assertEquals(12, result.entries.size)
        assertEquals(100_00L, result.entries[0].amountMinor)
        assertEquals(1200_00L, result.entries[11].amountMinor)
        assertTrue(result.entries.all { it.type == "EXPENSE" && it.categoryName == "Food" })
    }

    @Test
    fun `twenty entries in one message`() {
        val parts = (1..20).map { i -> "আজ ${i * 10} টাকা খাবারে খরচ" }
        val result = LocalMoneyParser.parse(parts.joinToString("। "), now)
        assertEquals(20, result.entries.size)
        assertEquals((1..20).sumOf { it * 10L * 100L }, result.entries.sumOf { it.amountMinor })
    }

    // ---- ambiguity ----

    @Test
    fun `no amount asks for clarification`() {
        val result = LocalMoneyParser.parse("আজ খাবারে খরচ হয়েছে", now)
        assertTrue(result.entries.isEmpty())
        assertFalse(result.clarifications.isEmpty())
    }

    @Test
    fun `unknown category is flagged uncertain`() {
        val result = LocalMoneyParser.parse("আজ ১০০ টাকা খরচ হয়েছে", now)
        assertEquals(1, result.entries.size)
        assertNull(result.entries[0].categoryName)
        assertTrue(result.entries[0].categoryUncertain)
        assertFalse(result.clarifications.isEmpty())
    }

    @Test
    fun `empty message asks for clarification`() {
        val result = LocalMoneyParser.parse("   ", now)
        assertTrue(result.entries.isEmpty())
        assertFalse(result.clarifications.isEmpty())
    }

    // ---- note-only ----

    @Test
    fun `note-only segment becomes a note entry`() {
        val result = LocalMoneyParser.parse("মনে রাখো আগামীকাল ভাড়া দিতে হবে", now)
        assertEquals(1, result.entries.size)
        assertTrue(result.entries[0].asNote)
    }

    // ---- questions about real data ----

    @Test
    fun `monthly expense question is detected`() {
        val q = LocalMoneyParser.detectQuestion("আমার এই মাসে মোট কত খরচ?", now)
        assertEquals(QuestionKind.TOTAL_EXPENSE, q?.kind)
        assertEquals(QuestionPeriod.THIS_MONTH, q?.period)
    }

    @Test
    fun `balance question is detected`() {
        val q = LocalMoneyParser.detectQuestion("আমার কত টাকা আছে?", now)
        assertEquals(QuestionKind.BALANCE, q?.kind)
    }

    @Test
    fun `category question keeps the category`() {
        val result = LocalMoneyParser.parse("এই মাসে খাবারে মোট কত খরচ হয়েছে?", now)
        assertEquals(QuestionKind.CATEGORY_TOTAL, result.question?.kind)
        assertEquals("Food", result.question?.categoryName)
    }

    @Test
    fun `plain entry text is not a question`() {
        assertNull(LocalMoneyParser.detectQuestion("আজ ৫০০ টাকা খাবারে খরচ হয়েছে", now))
    }
}
