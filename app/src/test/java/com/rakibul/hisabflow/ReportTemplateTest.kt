package com.rakibul.hisabflow

import com.rakibul.hisabflow.util.ReportFilter
import com.rakibul.hisabflow.util.ReportFilterTx
import com.rakibul.hisabflow.util.ReportSection
import com.rakibul.hisabflow.util.ReportTemplate
import com.rakibul.hisabflow.util.matches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportTemplateTest {

    private val sections = listOf(
        ReportSection.SUMMARY,
        ReportSection.INCOME_EXPENSE,
        ReportSection.CATEGORY_BREAKDOWN
    )

    // ---- ordering ----

    @Test
    fun `move up swaps with previous`() {
        val moved = ReportTemplate.moveSectionUp(sections, ReportSection.INCOME_EXPENSE)
        assertEquals(
            listOf(
                ReportSection.INCOME_EXPENSE,
                ReportSection.SUMMARY,
                ReportSection.CATEGORY_BREAKDOWN
            ),
            moved
        )
    }

    @Test
    fun `move up first section stays put`() {
        assertEquals(
            sections,
            ReportTemplate.moveSectionUp(sections, ReportSection.SUMMARY)
        )
    }

    @Test
    fun `move down swaps with next`() {
        val moved = ReportTemplate.moveSectionDown(sections, ReportSection.SUMMARY)
        assertEquals(
            listOf(
                ReportSection.INCOME_EXPENSE,
                ReportSection.SUMMARY,
                ReportSection.CATEGORY_BREAKDOWN
            ),
            moved
        )
    }

    @Test
    fun `move down last section stays put`() {
        assertEquals(
            sections,
            ReportTemplate.moveSectionDown(sections, ReportSection.CATEGORY_BREAKDOWN)
        )
    }

    @Test
    fun `move unknown section stays put`() {
        assertEquals(
            sections,
            ReportTemplate.moveSectionUp(sections, ReportSection.GOALS)
        )
        assertEquals(
            sections,
            ReportTemplate.moveSectionDown(sections, ReportSection.GOALS)
        )
    }

    @Test
    fun `toggle removes enabled section`() {
        assertEquals(
            listOf(ReportSection.SUMMARY, ReportSection.CATEGORY_BREAKDOWN),
            ReportTemplate.toggleSection(sections, ReportSection.INCOME_EXPENSE)
        )
    }

    @Test
    fun `toggle inserts disabled section at default position`() {
        val withoutCategory = listOf(
            ReportSection.SUMMARY, ReportSection.TOP_TRANSACTIONS
        )
        assertEquals(
            listOf(
                ReportSection.SUMMARY,
                ReportSection.CATEGORY_BREAKDOWN,
                ReportSection.TOP_TRANSACTIONS
            ),
            ReportTemplate.toggleSection(withoutCategory, ReportSection.CATEGORY_BREAKDOWN)
        )
    }

    @Test
    fun `toggle cannot remove the last section`() {
        val only = listOf(ReportSection.SUMMARY)
        assertEquals(only, ReportTemplate.toggleSection(only, ReportSection.SUMMARY))
    }

    // ---- encode / decode ----

    @Test
    fun `encode decode round trip keeps order and filter`() {
        val template = ReportTemplate(
            sections = listOf(ReportSection.GOALS, ReportSection.SUMMARY),
            filter = ReportFilter(
                accountId = 5L,
                categoryId = 7L,
                type = "EXPENSE",
                startMillis = 123L,
                endMillis = 456L,
                minAmountMinor = 10_000L,
                maxAmountMinor = 99_000L
            )
        )
        assertEquals(template, ReportTemplate.decode(template.encode()))
    }

    @Test
    fun `encode decode round trip keeps default template`() {
        assertEquals(
            ReportTemplate.DEFAULT,
            ReportTemplate.decode(ReportTemplate.DEFAULT.encode())
        )
    }

    @Test
    fun `decode blank or garbage falls back to default`() {
        assertEquals(ReportTemplate.DEFAULT, ReportTemplate.decode(null))
        assertEquals(ReportTemplate.DEFAULT, ReportTemplate.decode(""))
        assertEquals(ReportTemplate.DEFAULT, ReportTemplate.decode("garbage"))
        assertEquals(ReportTemplate.DEFAULT, ReportTemplate.decode("NOPE,ALSO_NOPE|"))
    }

    @Test
    fun `decode ignores unknown sections and invalid filter values`() {
        val decoded = ReportTemplate.decode("SUMMARY,NOPE|type=BOGUS;min=abc")
        assertEquals(listOf(ReportSection.SUMMARY), decoded.sections)
        assertEquals(ReportFilter(), decoded.filter)
    }

    // ---- filter matching ----

    private val transferTx = ReportFilterTx(
        accountId = 1L,
        toAccountId = 2L,
        categoryId = 7L,
        type = "TRANSFER",
        amountMinor = 5_000L,
        dateEpochMillis = 1_000L
    )

    @Test
    fun `empty filter matches everything`() {
        assertTrue(ReportFilter().matches(transferTx))
    }

    @Test
    fun `account filter matches either side of a transfer`() {
        assertTrue(ReportFilter(accountId = 1L).matches(transferTx))
        assertTrue(ReportFilter(accountId = 2L).matches(transferTx))
        assertFalse(ReportFilter(accountId = 3L).matches(transferTx))
    }

    @Test
    fun `category and type filters`() {
        assertTrue(ReportFilter(categoryId = 7L).matches(transferTx))
        assertFalse(ReportFilter(categoryId = 8L).matches(transferTx))
        assertTrue(ReportFilter(type = "TRANSFER").matches(transferTx))
        assertFalse(ReportFilter(type = "INCOME").matches(transferTx))
    }

    @Test
    fun `date range filter is inclusive`() {
        assertTrue(ReportFilter(startMillis = 1_000L, endMillis = 1_000L).matches(transferTx))
        assertFalse(ReportFilter(startMillis = 1_001L).matches(transferTx))
        assertFalse(ReportFilter(endMillis = 999L).matches(transferTx))
    }

    @Test
    fun `amount range filter is inclusive`() {
        assertTrue(ReportFilter(minAmountMinor = 5_000L, maxAmountMinor = 5_000L).matches(transferTx))
        assertFalse(ReportFilter(minAmountMinor = 5_001L).matches(transferTx))
        assertFalse(ReportFilter(maxAmountMinor = 4_999L).matches(transferTx))
    }
}
