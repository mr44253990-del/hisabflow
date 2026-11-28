package com.rakibul.hisabflow.util

/**
 * Report template: which sections a shared/exported report contains, in
 * which order, and which filters apply to the numbers in it.
 *
 * Pure Kotlin — no Android classes — so the ordering, filtering and
 * encode/decode logic is unit-testable on the JVM (see ReportTemplateTest).
 * Persistence lives in SettingsRepository, which stores [ReportTemplate.encode]
 * as one DataStore string.
 */
enum class ReportSection(val label: String) {
    SUMMARY("Summary"),
    INCOME_EXPENSE("Income vs Expense"),
    CATEGORY_BREAKDOWN("Category breakdown"),
    TOP_TRANSACTIONS("Top transactions"),
    BUDGETS("Budgets"),
    GOALS("Goals"),
    MONTHLY_TREND("Monthly trend"),
    NOTES("Notes")
}

/**
 * PDF / text report style. Saved in the template (see [ReportTemplate])
 * and used by every PDF / text share — the share flow passes the saved
 * template straight through, so picking a style here changes all shares.
 *
 * - NORMAL: the v1.2 colourful multi-page PDF (gradient header, income
 *   green / expense pink / savings cyan, category and trend bars, diagonal
 *   "Rakibul" watermark, one page per month).
 * - ADVANCED: a detailed Bengali report in the style of the reference PDF
 *   the user supplied — Bengali digits, month and weekday names, summary
 *   cards, daily analysis, the full transaction list newest-first with a
 *   running balance per row, and "হিসাব মিলিয়ে দেখা" verification.
 * - MINIMAL: plain black-on-white — title, totals and a simple transaction
 *   list, no colours, no charts, no watermark.
 */
enum class PdfStyle(val label: String, val description: String) {
    NORMAL(
        "Normal",
        "Colourful report with charts and bars, like the Analytics screen."
    ),
    ADVANCED(
        "Advanced",
        "Detailed Bengali report: daily analysis, full transaction list and verification."
    ),
    MINIMAL(
        "Minimal",
        "Plain black-on-white report: totals and a simple transaction list."
    )
}

/**
 * Filters for a shared/exported report, mirroring the Transactions page:
 * account, category, type (INCOME / EXPENSE / TRANSFER), date range and
 * amount range (Long minor units — never Double).
 */
data class ReportFilter(
    val accountId: Long? = null,
    val categoryId: Long? = null,
    val type: String? = null,
    val startMillis: Long? = null,
    val endMillis: Long? = null,
    val minAmountMinor: Long? = null,
    val maxAmountMinor: Long? = null
)

/** Minimal transaction shape the filter works on (pure JVM). */
data class ReportFilterTx(
    val accountId: Long,
    val toAccountId: Long?,
    val categoryId: Long?,
    val type: String,
    val amountMinor: Long,
    val dateEpochMillis: Long
)

/**
 * True when [tx] passes every set field of this filter. An account filter
 * matches either side of a transfer (same rule as the Transactions page).
 * An inverted range (start after end, min above max) matches nothing.
 */
fun ReportFilter.matches(tx: ReportFilterTx): Boolean {
    if (accountId != null && tx.accountId != accountId && tx.toAccountId != accountId) {
        return false
    }
    if (categoryId != null && tx.categoryId != categoryId) return false
    if (type != null && tx.type != type) return false
    if (startMillis != null && tx.dateEpochMillis < startMillis) return false
    if (endMillis != null && tx.dateEpochMillis > endMillis) return false
    if (minAmountMinor != null && tx.amountMinor < minAmountMinor) return false
    if (maxAmountMinor != null && tx.amountMinor > maxAmountMinor) return false
    return true
}

data class ReportTemplate(
    /** Enabled sections, in display order. Never empty — at least Summary. */
    val sections: List<ReportSection> = ReportSection.entries,
    val filter: ReportFilter = ReportFilter(),
    /** PDF / text report style; NORMAL is the v1.2 output. */
    val pdfStyle: PdfStyle = PdfStyle.NORMAL
) {
    fun isEnabled(section: ReportSection): Boolean = section in sections

    /**
     * One-line encoding for DataStore:
     * `SUMMARY,INCOME_EXPENSE,...|accountId=12;type=EXPENSE;min=50000|style=ADVANCED`.
     * Null filter fields are omitted. The style segment is new in v1.3:
     * templates saved by v1.2 have no third segment and decode as NORMAL,
     * and an unknown style name also falls back to NORMAL — never throws.
     */
    fun encode(): String {
        val sectionPart = sections.joinToString(",") { it.name }
        val filterPart = buildList {
            filter.accountId?.let { add("accountId=$it") }
            filter.categoryId?.let { add("categoryId=$it") }
            filter.type?.let { add("type=$it") }
            filter.startMillis?.let { add("start=$it") }
            filter.endMillis?.let { add("end=$it") }
            filter.minAmountMinor?.let { add("min=$it") }
            filter.maxAmountMinor?.let { add("max=$it") }
        }.joinToString(";")
        return "$sectionPart|$filterPart|style=${pdfStyle.name}"
    }

    companion object {
        val DEFAULT = ReportTemplate()

        /** Decodes [raw]; any garbage falls back to [DEFAULT] (never throws). */
        fun decode(raw: String?): ReportTemplate {
            if (raw.isNullOrBlank()) return DEFAULT
            return runCatching {
                val parts = raw.split("|")
                val sections = parts[0].split(",")
                    .mapNotNull { runCatching { ReportSection.valueOf(it.trim()) }.getOrNull() }
                    .distinct()
                val filterPart = if (parts.size > 1) parts[1] else ""
                val values = filterPart.split(";")
                    .mapNotNull {
                        val kv = it.split("=", limit = 2)
                        if (kv.size == 2) kv[0] to kv[1] else null
                    }.toMap()
                val filter = ReportFilter(
                    accountId = values["accountId"]?.toLongOrNull(),
                    categoryId = values["categoryId"]?.toLongOrNull(),
                    type = values["type"]?.takeIf { it in setOf("INCOME", "EXPENSE", "TRANSFER") },
                    startMillis = values["start"]?.toLongOrNull(),
                    endMillis = values["end"]?.toLongOrNull(),
                    minAmountMinor = values["min"]?.toLongOrNull(),
                    maxAmountMinor = values["max"]?.toLongOrNull()
                )
                // Style lives in a third "|style=NAME" segment (new in v1.3).
                // Old saved templates have no such segment -> NORMAL. An
                // unknown name also falls back to NORMAL, never throws.
                val styleRaw = if (parts.size > 2) {
                    parts.drop(2).joinToString("|")
                        .split(";")
                        .mapNotNull {
                            val kv = it.split("=", limit = 2)
                            if (kv.size == 2) kv[0] to kv[1] else null
                        }.toMap()["style"]
                } else {
                    values["style"]
                }
                val pdfStyle = runCatching {
                    PdfStyle.valueOf(styleRaw?.trim() ?: "")
                }.getOrDefault(PdfStyle.NORMAL)
                ReportTemplate(
                    sections = sections.ifEmpty { ReportSection.entries },
                    filter = filter,
                    pdfStyle = pdfStyle
                )
            }.getOrDefault(DEFAULT)
        }

        /** Moves [section] one step up; the first section stays put. */
        fun moveSectionUp(sections: List<ReportSection>, section: ReportSection): List<ReportSection> {
            val index = sections.indexOf(section)
            if (index <= 0) return sections
            return sections.toMutableList().also {
                it[index] = it[index - 1]
                it[index - 1] = section
            }
        }

        /** Moves [section] one step down; the last section stays put. */
        fun moveSectionDown(sections: List<ReportSection>, section: ReportSection): List<ReportSection> {
            val index = sections.indexOf(section)
            if (index < 0 || index >= sections.size - 1) return sections
            return sections.toMutableList().also {
                it[index] = it[index + 1]
                it[index + 1] = section
            }
        }

        /**
         * Toggles [section]: removing it when enabled, or inserting it back
         * at its default position (relative to the other enabled sections)
         * when disabled. The result is never empty — Summary cannot be
         * removed when it is the only enabled section.
         */
        fun toggleSection(sections: List<ReportSection>, section: ReportSection): List<ReportSection> {
            if (section in sections) {
                if (sections.size <= 1) return sections
                return sections - section
            }
            val defaultOrder = ReportSection.entries
            val result = sections.toMutableList()
            val insertAt = result.indexOfFirst { defaultOrder.indexOf(it) > defaultOrder.indexOf(section) }
            if (insertAt < 0) result.add(section) else result.add(insertAt, section)
            return result
        }
    }
}
