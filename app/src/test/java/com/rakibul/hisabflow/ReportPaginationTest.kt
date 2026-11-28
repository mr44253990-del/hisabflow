package com.rakibul.hisabflow

import com.rakibul.hisabflow.util.ReportPagination
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportPaginationTest {

    // ---- row splitting ----

    @Test
    fun `empty run still gets one page`() {
        assertEquals(listOf(0), ReportPagination.splitRowCounts(0))
        assertEquals(1, ReportPagination.pageCountForRows(0))
    }

    @Test
    fun `rows within first page capacity stay on one page`() {
        assertEquals(listOf(10), ReportPagination.splitRowCounts(10))
        assertEquals(
            listOf(ReportPagination.FIRST_PAGE_ROWS),
            ReportPagination.splitRowCounts(ReportPagination.FIRST_PAGE_ROWS)
        )
        assertEquals(1, ReportPagination.pageCountForRows(ReportPagination.FIRST_PAGE_ROWS))
    }

    @Test
    fun `one row over capacity spills to a second page`() {
        assertEquals(
            listOf(ReportPagination.FIRST_PAGE_ROWS, 1),
            ReportPagination.splitRowCounts(ReportPagination.FIRST_PAGE_ROWS + 1)
        )
        assertEquals(2, ReportPagination.pageCountForRows(ReportPagination.FIRST_PAGE_ROWS + 1))
    }

    @Test
    fun `chunks never exceed capacities and sum back to total`() {
        val total = 100
        val chunks = ReportPagination.splitRowCounts(total)
        assertEquals(total, chunks.sum())
        assertEquals(ReportPagination.FIRST_PAGE_ROWS, chunks.first())
        for (rest in chunks.drop(1)) {
            assertEquals(ReportPagination.CONTINUATION_ROWS, rest)
        }
        assertEquals(listOf(32, 34, 34), chunks)
    }

    @Test
    fun `large run splits into first plus full continuation pages`() {
        val total = ReportPagination.FIRST_PAGE_ROWS +
            2 * ReportPagination.CONTINUATION_ROWS + 5
        val chunks = ReportPagination.splitRowCounts(total)
        assertEquals(
            listOf(
                ReportPagination.FIRST_PAGE_ROWS,
                ReportPagination.CONTINUATION_ROWS,
                ReportPagination.CONTINUATION_ROWS,
                5
            ),
            chunks
        )
        assertEquals(4, ReportPagination.pageCountForRows(total))
    }

    // ---- whole-report planning (months to pages) ----

    @Test
    fun `single quiet month is one page`() {
        val plan = ReportPagination.planReport(
            monthKeys = listOf("2026-11"),
            monthRowCounts = mapOf("2026-11" to 12),
            coverRows = 0,
            trendRows = 0,
            plansRows = 0
        )
        assertEquals(1, plan.totalPages)
        assertEquals(0, plan.coverPages)
        assertEquals(mapOf("2026-11" to 1), plan.monthPages)
        assertEquals(0, plan.trendPages)
        assertEquals(0, plan.plansPages)
    }

    @Test
    fun `multi-month report gets a cover plus one page per month`() {
        val plan = ReportPagination.planReport(
            monthKeys = listOf("2026-10", "2026-11"),
            monthRowCounts = mapOf("2026-10" to 10, "2026-11" to 15),
            coverRows = 20,
            trendRows = 4,
            plansRows = 6
        )
        assertEquals(1, plan.coverPages)
        assertEquals(mapOf("2026-10" to 1, "2026-11" to 1), plan.monthPages)
        assertEquals(1, plan.trendPages)
        assertEquals(1, plan.plansPages)
        assertEquals(5, plan.totalPages)
    }

    @Test
    fun `month with many transactions spans extra pages`() {
        val manyRows = ReportPagination.FIRST_PAGE_ROWS +
            ReportPagination.CONTINUATION_ROWS + 3
        val plan = ReportPagination.planReport(
            monthKeys = listOf("2026-09", "2026-10", "2026-11"),
            monthRowCounts = mapOf(
                "2026-09" to 8,
                "2026-10" to manyRows,
                "2026-11" to 9
            ),
            coverRows = 18,
            trendRows = 0,
            plansRows = 0
        )
        assertEquals(mapOf("2026-09" to 1, "2026-10" to 3, "2026-11" to 1), plan.monthPages)
        // 1 cover + 1 + 3 + 1 month pages = 6.
        assertEquals(6, plan.totalPages)
    }

    @Test
    fun `empty month still gets its own page`() {
        val plan = ReportPagination.planReport(
            monthKeys = listOf("2026-11"),
            monthRowCounts = mapOf("2026-11" to 0),
            coverRows = 0,
            trendRows = 0,
            plansRows = 0
        )
        assertEquals(1, plan.totalPages)
        assertEquals(mapOf("2026-11" to 1), plan.monthPages)
    }

    @Test
    fun `plan with no months still totals the other runs`() {
        val plan = ReportPagination.planReport(
            monthKeys = emptyList(),
            monthRowCounts = emptyMap(),
            coverRows = 0,
            trendRows = 5,
            plansRows = 40
        )
        assertEquals(1, plan.trendPages)
        assertEquals(2, plan.plansPages)
        assertEquals(3, plan.totalPages)
    }
}
