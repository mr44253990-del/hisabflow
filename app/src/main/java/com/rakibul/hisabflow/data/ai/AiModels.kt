package com.rakibul.hisabflow.data.ai

/**
 * Shared models for the AI Assistant (Agent D, HisabFlow v1.2).
 * Money is always Long minor units (1 Taka = 100) — never Double.
 */

enum class AiProvider(val id: String, val displayName: String) {
    OPENROUTER("openrouter", "OpenRouter"),
    GOOGLE("google", "Google (Gemini)"),
    CUSTOM("custom", "Custom (OpenAI-compatible)");

    companion object {
        fun fromId(id: String?): AiProvider =
            values().firstOrNull { it.id == id } ?: OPENROUTER
    }
}

/** Non-secret provider configuration. The API key is stored separately in [AiSecureStore]. */
data class AiConfig(
    val provider: AiProvider = AiProvider.OPENROUTER,
    val model: String = "",
    /** Only used for CUSTOM: base URL such as https://api.example.com/v1 */
    val baseUrl: String = "",
    val hasKey: Boolean = false
) {
    /** Model actually used for cloud calls; empty means "provider default". */
    fun effectiveModel(): String = model.trim().ifEmpty { defaultModelFor(provider) }

    companion object {
        fun defaultModelFor(provider: AiProvider): String = when (provider) {
            AiProvider.OPENROUTER -> "meta-llama/llama-3.3-70b-instruct:free"
            AiProvider.GOOGLE -> "gemini-2.0-flash"
            AiProvider.CUSTOM -> ""
        }
    }
}

data class OpenRouterModel(
    val id: String,
    val name: String,
    val promptPrice: String,
    val completionPrice: String
) {
    /** Free = both prices exactly "0", or an id ending in ":free". */
    val isFree: Boolean
        get() = (promptPrice == "0" && completionPrice == "0") || id.endsWith(":free")
}

/** One money entry parsed from the user's message. Amount is Long minor units. */
data class ParsedEntry(
    val type: String, // "INCOME" or "EXPENSE"
    val amountMinor: Long,
    val categoryName: String?,
    val dateEpochMillis: Long,
    val title: String,
    val note: String = "",
    /** True when the category was guessed / unknown and the user should confirm it. */
    val categoryUncertain: Boolean = false,
    /** True for a note-only segment (no amount): saved as a FinancialNote, not a transaction. */
    val asNote: Boolean = false
)

/** What the local parser found in one message. */
data class ParseResult(
    val entries: List<ParsedEntry> = emptyList(),
    /** Clarifying questions for the user, e.g. missing amount or category. */
    val clarifications: List<String> = emptyList(),
    val question: FinanceQuestion? = null
)

enum class QuestionPeriod { TODAY, YESTERDAY, THIS_WEEK, THIS_MONTH, THIS_YEAR, ALL_TIME }
enum class QuestionKind { TOTAL_EXPENSE, TOTAL_INCOME, BALANCE, CATEGORY_TOTAL, UNKNOWN }

/** A follow-up question about real data, e.g. "আমার এই মাসে মোট কত খরচ?" */
data class FinanceQuestion(
    val kind: QuestionKind,
    val period: QuestionPeriod,
    val categoryName: String? = null,
    val rawText: String = ""
)

/** Aggregates ONLY — never individual transactions — sent to a cloud model as context. */
data class FinanceContextSummary(
    val currencyCode: String,
    val totalBalanceMinor: Long,
    val accounts: List<Pair<String, Long>>, // name to balance
    val monthIncomeMinor: Long,
    val monthExpenseMinor: Long,
    val categoryNames: List<Pair<String, String>>, // name to INCOME/EXPENSE
    val budgets: List<Triple<String, Long, Long>>, // category, limit, spent this month
    val goals: List<Triple<String, Long, Long>> // name, target, saved
) {
    /** Plain-text summary for the model prompt. Contains no transaction history. */
    fun toPromptText(): String {
        val sb = StringBuilder()
        sb.append("Finance summary (currency $currencyCode, aggregates only):\n")
        sb.append("Total balance: ${totalBalanceMinor / 100} Taka.\n")
        sb.append("Accounts: ")
        sb.append(accounts.joinToString(", ") { (n, b) -> "$n: ${b / 100}" })
        sb.append(".\n")
        sb.append("This month income: ${monthIncomeMinor / 100}, expense: ${monthExpenseMinor / 100}.\n")
        sb.append("Categories: ")
        sb.append(categoryNames.joinToString(", ") { (n, t) -> "$n ($t)" })
        sb.append(".\n")
        if (budgets.isNotEmpty()) {
            sb.append("Budgets this month: ")
            sb.append(budgets.joinToString(", ") { (c, l, s) -> "$c limit ${l / 100}, spent ${s / 100}" })
            sb.append(".\n")
        }
        if (goals.isNotEmpty()) {
            sb.append("Savings goals: ")
            sb.append(goals.joinToString(", ") { (n, t, s) -> "$n target ${t / 100}, saved ${s / 100}" })
            sb.append(".\n")
        }
        return sb.toString()
    }
}

/** How an assistant reply was produced — shown on every reply. */
sealed class ReplySource(val label: String) {
    object LocalParser : ReplySource("Local parser")
    class Cloud(val provider: AiProvider, val model: String) :
        ReplySource("Cloud model (${provider.displayName} — $model)")
    class LocalParserFallback(val reason: String) :
        ReplySource("Local parser (cloud failed: $reason)")
}
