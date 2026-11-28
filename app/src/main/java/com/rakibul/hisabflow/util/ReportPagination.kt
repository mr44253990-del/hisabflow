package com.rakibul.hisabflow.util

/**
 * Pure-JVM pagination for multi-page PDF reports (see ReportPaginationTest).
 *
 * A report is built as runs of rows — cover, one run per month, monthly
 * trend, plans (budgets / goals / notes). Every row is one line of the PDF
 * (see PdfReportGenerator), so a run of N rows needs a known number of
 * pages: the first page of a run holds fewer rows (gradient header band +
 * footer), continuation pages hold more. [PdfReportGenerator] chunks its
 * real row lists with [splitRowCounts], so the planned page count and the
 * pages actually drawn always agree — that is what makes "Page X of Y"
 * in the footer correct.
 */
object ReportPagination {

    /** Rows that fit on the first page of a run (header band + footer). */
    const val FIRST_PAGE_ROWS = 32

    /** Rows that fit on a continuation page (footer only). */
    const val CONTINUATION_ROWS = 34

    /**
     * Splits [totalRows] into per-page row counts. The first page holds up
     * to [firstPageCapacity] rows, later pages up to [continuationCapacity].
     * Always returns at least one page, even for 0 rows (an empty run still
     * gets its header page).
     */
    fun splitRowCounts(
        totalRows: Int,
        firstPageCapacity: Int = FIRST_PAGE_ROWS,
        continuationCapacity: Int = CONTINUATION_ROWS
    ): List<Int> {
        require(firstPageCapacity > 0 && continuationCapacity > 0) {
            "Page capacities must be positive"
        }
        val rows = totalRows.coerceAtLeast(0)
        if (rows <= firstPageCapacity) return listOf(rows)
        val pages = mutableListOf(firstPageCapacity)
        var remaining = rows - firstPageCapacity
        while (remaining > 0) {
            val take = minOf(continuationCapacity, remaining)
            pages.add(take)
            remaining -= take
        }
        return pages
    }

    /** Number of pages [totalRows] needs. */
    fun pageCountForRows(
        totalRows: Int,
        firstPageCapacity: Int = FIRST_PAGE_ROWS,
        continuationCapacity: Int = CONTINUATION_ROWS
    ): Int = splitRowCounts(totalRows, firstPageCapacity, continuationCapacity).size

    /** How a whole report splits into pages. */
    data class ReportPagePlan(
        val totalPages: Int,
        /** Cover/summary pages (0 for a single-month report). */
        val coverPages: Int,
        /** Pages per month, keyed by month key "yyyy-MM", in scope order. */
        val monthPages: Map<String, Int>,
        val trendPages: Int,
        val plansPages: Int
    )

    /**
     * Plans the pages of a report from the row count of each run.
     *
     * @param monthKeys months in scope, in order
     * @param monthRowCounts rows of each month's run (fixed blocks + its
     *   transaction rows), keyed by month key
     * @param coverRows rows of the cover run (0 = no cover, single month)
     * @param trendRows rows of the monthly-trend run (0 = section disabled)
     * @param plansRows rows of the budgets/goals/notes run (0 = none enabled)
     */
    fun planReport(
        monthKeys: List<String>,
        monthRowCounts: Map<String, Int>,
        coverRows: Int,
        trendRows: Int,
        plansRows: Int
    ): ReportPagePlan {
        val coverPages = if (coverRows > 0) pageCountForRows(coverRows) else 0
        val monthPages = monthKeys.associateWith { key ->
            pageCountForRows(monthRowCounts[key] ?: 0)
        }
        val trendPages = if (trendRows > 0) pageCountForRows(trendRows) else 0
        val plansPages = if (plansRows > 0) pageCountForRows(plansRows) else 0
        return ReportPagePlan(
            totalPages = coverPages + monthPages.values.sum() + trendPages + plansPages,
            coverPages = coverPages,
            monthPages = monthPages,
            trendPages = trendPages,
            plansPages = plansPages
        )
    }
}
