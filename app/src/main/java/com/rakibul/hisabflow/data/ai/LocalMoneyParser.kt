package com.rakibul.hisabflow.data.ai

import java.util.Calendar

/**
 * Offline Bengali + English money parser (Agent D, HisabFlow v1.2).
 *
 * Pure Kotlin — no Android dependency — so it is fully unit-testable and
 * works end-to-end with NO API key. Money is Long minor units (1 Taka =
 * 100 minor); Double is never used for money.
 *
 * Understands, per amount in the message:
 * - Bengali digits ০-৯ (and Arabic-Indic ٠-٩), "টাকা"/"taka"/"tk"
 * - Dates: আজ/today, গতকাল/yesterday, গত পরশু (day before yesterday),
 *   weekday names (বাংলা + English), "গত <weekday>", dd/mm/yyyy
 * - Categories: খাবার/food, বেতন/salary, ভাড়া/rent, যাতায়াত/transport,
 *   বাজার/shopping, and more (see [CATEGORY_KEYWORDS])
 * - Income vs expense verbs: পেয়েছি/পেলাম/আয়/income/received vs
 *   খরচ/দিয়েছি/কিনেছি/spent/paid/bought
 *
 * One message may hold many entries ("আজ ৫০০ টাকা খাবারে খরচ হয়েছে,
 * গতকাল ১০০০ টাকা বেতন পেয়েছি") — every amount becomes its own entry.
 * Keywords are matched by NEAREST distance to the amount, so neighbouring
 * entries do not steal each other's category or date.
 *
 * Deliberate limits (not bugs): number words ("পাঁচশো টাকা") are not
 * parsed — digits are required; bare "পরশু" is read as the day before
 * yesterday when the sentence is past tense (see [resolveDate]).
 */
object LocalMoneyParser {

    private val BENGALI_DIGITS = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9',
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9'
    )

    /** Bengali digits (and Arabic-Indic) -> ASCII digits. */
    fun normalizeDigits(text: String): String =
        text.map { BENGALI_DIGITS[it] ?: it }.joinToString("")

    /**
     * "1234.56" Taka -> 123456 minor units, without Double.
     * Returns null for empty / zero / negative / >2 decimal places.
     */
    fun takaToMinor(takaText: String): Long? {
        val clean = takaText.trim().replace(",", "")
        if (clean.isEmpty()) return null
        val parts = clean.split(".")
        if (parts.size > 2) return null
        val whole = parts[0].toLongOrNull() ?: return null
        if (whole < 0) return null
        val fraction = when {
            parts.size == 1 -> 0L
            parts[1].length > 2 -> return null
            parts[1].isEmpty() -> 0L
            else -> {
                val f = parts[1].toLongOrNull() ?: return null
                if (parts[1].length == 1) f * 10 else f
            }
        }
        val minor = whole * 100 + fraction
        return if (minor > 0) minor else null
    }

    /** keyword (lowercase) -> canonical category name from the seeded defaults. */
    private val CATEGORY_KEYWORDS: List<Pair<String, String>> = listOf(
        // Food
        "খাবার" to "Food", "খাবারে" to "Food", "খাওয়া" to "Food", "খাওয়া-দাওয়া" to "Food",
        "food" to "Food", "lunch" to "Food", "dinner" to "Food", "breakfast" to "Food",
        "restaurant" to "Food", "রেস্টুরেন্ট" to "Food", "চা" to "Food", "নাস্তা" to "Food",
        "বাজার" to "Shopping", "বাজারে" to "Shopping",
        // Salary / income
        "বেতন" to "Salary", "salary" to "Salary", "বোনাস" to "Salary",
        "freelancing" to "Freelancing", "ফ্রিল্যান্সিং" to "Freelancing",
        "ব্যবসা" to "Business", "business" to "Business",
        "উপহার" to "Gift", "gift" to "Gift",
        // Transport
        "যাতায়াত" to "Transport", "যাতায়াতে" to "Transport", "transport" to "Transport",
        "ভাড়া" to "Rent", "বাসা ভাড়া" to "Rent", "rent" to "Rent",
        "রিকশা" to "Transport", "বাস" to "Transport", "bus" to "Transport",
        "ট্যাক্সি" to "Transport", "taxi" to "Transport", "উবার" to "Transport",
        "তেল" to "Fuel", "fuel" to "Fuel", "পেট্রোল" to "Fuel", "গ্যাস" to "Fuel",
        // Shopping / household
        "shopping" to "Shopping", "কেনাকাটা" to "Shopping", "জামা" to "Clothes",
        "clothes" to "Clothes", "জামাকাপড়" to "Clothes",
        "মোবাইল রিচার্জ" to "Mobile Recharge", "রিচার্জ" to "Mobile Recharge",
        "recharge" to "Mobile Recharge", "ইন্টারনেট" to "Internet", "internet" to "Internet",
        "বিদ্যুৎ" to "Electricity", "electricity" to "Electricity", "বিল" to "Electricity",
        "ওষুধ" to "Medicine", "medicine" to "Medicine", "ডাক্তার" to "Health",
        "doctor" to "Health", "health" to "Health", "চিকিৎসা" to "Health",
        "পড়াশোনা" to "Education", "education" to "Education", "বই" to "Education",
        "ভ্রমণ" to "Travel", "travel" to "Travel", "ঘুরতে" to "Travel",
        "বিনোদন" to "Entertainment", "entertainment" to "Entertainment",
        "সিনেমা" to "Entertainment", "movie" to "Entertainment",
        "দান" to "Charity", "charity" to "Charity", "যাকাত" to "Charity",
        "সাবস্ক্রিপশন" to "Subscription", "subscription" to "Subscription",
        "পরিবার" to "Family", "family" to "Family",
        "ব্যক্তিগত" to "Personal Care", "personal" to "Personal Care",
        "ইলেকট্রনিক্স" to "Electronics", "electronics" to "Electronics",
        "সুদের" to "Interest", "interest" to "Interest",
        "ক্যাশব্যাক" to "Cashback", "cashback" to "Cashback",
        "ফেরত" to "Refund", "refund" to "Refund"
    )

    /** Category name -> INCOME / EXPENSE (from the seeded defaults). */
    private val CATEGORY_TYPES: Map<String, String> = mapOf(
        "Salary" to "INCOME", "Business" to "INCOME", "Freelancing" to "INCOME",
        "Gift" to "INCOME", "Interest" to "INCOME", "Cashback" to "INCOME",
        "Refund" to "INCOME", "Investment Return" to "INCOME", "Other Income" to "INCOME"
    )

    private val INCOME_VERBS = listOf(
        "পেয়েছি", "পেলাম", "পেয়েছে", "পাওয়া", "আয়", "আয় হয়েছে", "জমা",
        "income", "received", "earned", "got paid", "salary পেলাম", "paid me"
    )
    private val EXPENSE_VERBS = listOf(
        "খরচ", "খরচ হয়েছে", "খরচ হলো", "দিয়েছি", "দিলাম", "কিনেছি", "কিনলাম",
        "spent", "paid", "bought", "purchase", "খরচ করেছি"
    )

    private val WEEKDAYS_BN = mapOf(
        "রবিবার" to Calendar.SUNDAY, "সোমবার" to Calendar.MONDAY,
        "মঙ্গলবার" to Calendar.TUESDAY, "বুধবার" to Calendar.WEDNESDAY,
        "বৃহস্পতিবার" to Calendar.THURSDAY, "শুক্রবার" to Calendar.FRIDAY,
        "শনিবার" to Calendar.SATURDAY
    )
    private val WEEKDAYS_EN = mapOf(
        "sunday" to Calendar.SUNDAY, "monday" to Calendar.MONDAY,
        "tuesday" to Calendar.TUESDAY, "wednesday" to Calendar.WEDNESDAY,
        "thursday" to Calendar.THURSDAY, "friday" to Calendar.FRIDAY,
        "saturday" to Calendar.SATURDAY
    )

    private val AMOUNT_REGEX = Regex("\\d[\\d,]*(?:\\.\\d{1,2})?")
    private val CLAUSE_SPLIT_REGEX =
        Regex("[,;।\\n]+|\\s+এবং\\s+|\\s+and\\s+", RegexOption.IGNORE_CASE)
    private val NUMERIC_DATE_REGEX =
        Regex("(\\d{1,2})[/\\-.](\\d{1,2})(?:[/\\-.](\\d{2,4}))?")
    private val HOUR_REGEX = Regex("(\\d{1,2})\\s*টা")

    data class KeywordHit(val keyword: String, val index: Int)

    /** All occurrences of [keywords] in [lowerText]; [index] is the char offset. */
    private fun findKeywords(lowerText: String, keywords: Collection<String>): List<KeywordHit> {
        val hits = mutableListOf<KeywordHit>()
        for (kw in keywords) {
            var from = 0
            while (true) {
                val idx = lowerText.indexOf(kw.lowercase(), from, ignoreCase = true)
                if (idx < 0) break
                hits.add(KeywordHit(kw, idx))
                from = idx + kw.length
            }
        }
        return hits
    }

    /** Entry point. [nowMillis] is injected so tests are deterministic. */
    fun parse(text: String, nowMillis: Long = System.currentTimeMillis()): ParseResult {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return ParseResult(clarifications = listOf("কত টাকা, কীসের জন্য — একটু জানালে যোগ করে দেব।"))
        }

        // A question about real data takes priority over entry parsing.
        detectQuestion(trimmed, nowMillis)?.let { return ParseResult(question = it) }

        val normalized = normalizeDigits(trimmed)
        val clauses = CLAUSE_SPLIT_REGEX.split(normalized)
            .map { it.trim() }.filter { it.isNotEmpty() }

        val entries = mutableListOf<ParsedEntry>()
        val clarifications = mutableListOf<String>()

        for (clause in clauses) {
            entries += parseClause(clause, nowMillis, clarifications)
        }

        // Note-only segment: "মনে রাখো ..." / "note ..." with no amount.
        if (entries.isEmpty()) {
            val lower = normalized.lowercase()
            if (lower.contains("মনে রাখ") || lower.contains("note") || lower.contains("নোট")) {
                val noteText = trimmed.removePrefix("মনে রাখো").removePrefix("মনে রাখ")
                    .trim().trimStart(':', '-', ' ').trim()
                if (noteText.isNotEmpty()) {
                    entries += ParsedEntry(
                        type = "EXPENSE", amountMinor = 0L, categoryName = null,
                        dateEpochMillis = startOfDay(nowMillis), title = "Note",
                        note = noteText, asNote = true
                    )
                }
            }
        }

        if (entries.isEmpty() && clarifications.isEmpty()) {
            clarifications += "এই মেসেজে কোনো টাকার অঙ্ক পেলাম না। যেমন লিখুন: \"আজ ৫০০ টাকা খাবারে খরচ হয়েছে\"।"
        }
        return ParseResult(entries = entries, clarifications = clarifications)
    }

    private fun parseClause(
        clause: String,
        nowMillis: Long,
        clarifications: MutableList<String>
    ): List<ParsedEntry> {
        // Amounts that are part of a numeric date (15/11/2026) are not
        // money: skip any amount match overlapping a date match, otherwise
        // "15/11/2026 500 টাকা" would create four entries (15, 11, 2026, 500).
        val dateRanges = NUMERIC_DATE_REGEX.findAll(clause).map { it.range }.toList()
        val amounts = AMOUNT_REGEX.findAll(clause).filter { m ->
            dateRanges.none { r -> m.range.first <= r.last && r.first <= m.range.last }
        }.toList()
        if (amounts.isEmpty()) return emptyList()
        val lowerClause = clause.lowercase()
        val out = mutableListOf<ParsedEntry>()
        for ((i, match) in amounts.withIndex()) {
            val minor = takaToMinor(match.value) ?: continue
            // Window for THIS amount: from the previous amount's end to the
            // next amount's start, so nearby entries do not leak keywords.
            val windowStart = if (i == 0) 0 else amounts[i - 1].range.last + 1
            val windowEnd = if (i == amounts.lastIndex) clause.length else amounts[i + 1].range.first
            val window = clause.substring(windowStart, windowEnd)
            val lowerWindow = window.lowercase()
            val amountStartInWindow = match.range.first - windowStart

            val category = nearestCategory(lowerWindow, amountStartInWindow)
            val type = resolveType(lowerWindow, amountStartInWindow, category)
            val dateMillis = resolveDate(window, lowerWindow, amountStartInWindow, nowMillis)
            val title = category ?: if (type == "INCOME") "Income" else "Expense"
            val note = clause.trim().take(120)

            if (category == null) {
                clarifications +=
                    "“${clause.trim().take(60)}” — এটার ক্যাটাগরি বুঝতে পারিনি; যোগ করার আগে ক্যাটাগরি ঠিক করে নিন।"
            }
            out += ParsedEntry(
                type = type, amountMinor = minor, categoryName = category,
                dateEpochMillis = dateMillis, title = title, note = note,
                categoryUncertain = category == null
            )
        }
        return out
    }

    /** Nearest category keyword to the amount (char distance); null if none. */
    private fun nearestCategory(lowerWindow: String, amountPos: Int): String? {
        val hits = findKeywords(lowerWindow, CATEGORY_KEYWORDS.map { it.first })
        if (hits.isEmpty()) return null
        val best = hits.minByOrNull { kotlin.math.abs(it.index - amountPos) } ?: return null
        return CATEGORY_KEYWORDS.firstOrNull { it.first.equals(best.keyword, ignoreCase = true) }?.second
    }

    private fun resolveType(lowerWindow: String, amountPos: Int, category: String?): String {
        val incomeHits = findKeywords(lowerWindow, INCOME_VERBS)
        val expenseHits = findKeywords(lowerWindow, EXPENSE_VERBS)
        val nearestIncome = incomeHits.minByOrNull { kotlin.math.abs(it.index - amountPos) }
        val nearestExpense = expenseHits.minByOrNull { kotlin.math.abs(it.index - amountPos) }
        if (nearestIncome != null && nearestExpense != null) {
            return if (kotlin.math.abs(nearestIncome.index - amountPos) <=
                kotlin.math.abs(nearestExpense.index - amountPos)
            ) "INCOME" else "EXPENSE"
        }
        if (nearestIncome != null) return "INCOME"
        if (nearestExpense != null) return "EXPENSE"
        // No verb: the category itself decides (বেতন -> income, খাবার -> expense).
        if (category != null) return CATEGORY_TYPES[category] ?: "EXPENSE"
        return "EXPENSE"
    }

    private fun resolveDate(
        window: String,
        lowerWindow: String,
        amountPos: Int,
        nowMillis: Long
    ): Long {
        val today = startOfDay(nowMillis)
        val oneDay = 86_400_000L
        // Explicit numeric date first: 15/11/2026, 15-11-26 ...
        NUMERIC_DATE_REGEX.find(window)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            val month = m.groupValues[2].toIntOrNull()
            val yearRaw = m.groupValues[3].toIntOrNull()
            if (day != null && month != null && day in 1..31 && month in 1..12) {
                val year = when {
                    yearRaw == null -> Calendar.getInstance().apply { timeInMillis = nowMillis }
                        .get(Calendar.YEAR)
                    yearRaw < 100 -> 2000 + yearRaw
                    else -> yearRaw
                }
                val cal = Calendar.getInstance().apply {
                    set(year, month - 1, day, 12, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                return cal.timeInMillis
            }
        }

        // Relative-day words, nearest to the amount wins.
        data class DateHit(val offsetDays: Int, val index: Int)
        val hits = mutableListOf<DateHit>()
        fun addWord(word: String, offset: Int) {
            var from = 0
            while (true) {
                val idx = lowerWindow.indexOf(word, from, ignoreCase = true)
                if (idx < 0) break
                hits.add(DateHit(offset, idx))
                from = idx + word.length
            }
        }
        addWord("গত পরশু", -2)
        addWord("গতকাল", -1)
        addWord("yesterday", -1)
        addWord("day before yesterday", -2)
        // Bare "পরশু" = day before yesterday in a past-tense sentence.
        addWord("পরশু", -2)
        addWord("আজ", 0)
        addWord("today", 0)
        if (hits.isNotEmpty()) {
            val best = hits.minByOrNull { kotlin.math.abs(it.index - amountPos) }!!
            return today + best.offsetDays * oneDay + noonMillis(best.offsetDays, nowMillis)
        }

        // Weekday names: most recent such weekday ("গত সোমবার" / "last Monday"
        // = strictly before today; bare weekday = most recent incl. today).
        val weekdayHits = mutableListOf<DateHit>()
        for ((name, calDay) in WEEKDAYS_BN + WEEKDAYS_EN) {
            var from = 0
            while (true) {
                val idx = lowerWindow.indexOf(name, from, ignoreCase = true)
                if (idx < 0) break
                val before = lowerWindow.substring(0, idx)
                val strictPast = before.contains("গত") || before.contains("last")
                weekdayHits.add(DateHit(-daysSinceWeekday(calDay, nowMillis, strictPast), idx))
                from = idx + name.length
            }
        }
        if (weekdayHits.isNotEmpty()) {
            val best = weekdayHits.minByOrNull { kotlin.math.abs(it.index - amountPos) }!!
            return today + best.offsetDays * oneDay + 12 * 3_600_000L
        }

        // Hour mentioned ("সকাল ১০টা" / "10টা") — today at that hour.
        HOUR_REGEX.find(window)?.let { m ->
            val hour = m.groupValues[1].toIntOrNull()
            if (hour != null && hour in 0..23) {
                return today + hour * 3_600_000L
            }
        }
        // Default: today, current time.
        return nowMillis
    }

    private fun noonMillis(offsetDays: Int, nowMillis: Long): Long =
        if (offsetDays == 0) nowMillis - startOfDay(nowMillis) else 12 * 3_600_000L

    /** Days back to the most recent [calDay]; [strictPast] excludes today. */
    private fun daysSinceWeekday(calDay: Int, nowMillis: Long, strictPast: Boolean): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val today = cal.get(Calendar.DAY_OF_WEEK)
        var diff = (today - calDay + 7) % 7
        if (diff == 0 && strictPast) diff = 7
        return diff
    }

    fun startOfDay(epochMillis: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /**
     * Detects questions about real data ("আমার এই মাসে মোট কত খরচ?",
     * "how much did I spend today?", "আমার কত টাকা আছে?").
     * Returns null when the text is not a question.
     */
    fun detectQuestion(text: String, nowMillis: Long = System.currentTimeMillis()): FinanceQuestion? {
        val lower = normalizeDigits(text).lowercase()
        val asksAmount = lower.contains("কত") || lower.contains("how much") ||
            lower.contains("how many") || lower.contains("মোট") || lower.contains("total") ||
            lower.contains("ব্যালেন্স") || lower.contains("balance")
        if (!asksAmount) return null

        val period = when {
            lower.contains("এই বছর") || lower.contains("this year") -> QuestionPeriod.THIS_YEAR
            lower.contains("এই সপ্তাহ") || lower.contains("this week") -> QuestionPeriod.THIS_WEEK
            lower.contains("এই মাস") || lower.contains("this month") -> QuestionPeriod.THIS_MONTH
            lower.contains("গতকাল") || lower.contains("yesterday") -> QuestionPeriod.YESTERDAY
            lower.contains("আজ") || lower.contains("today") -> QuestionPeriod.TODAY
            else -> QuestionPeriod.THIS_MONTH
        }
        val category = CATEGORY_KEYWORDS
            .firstOrNull { (kw, _) -> lower.contains(kw.lowercase()) }?.second
        val kind = when {
            lower.contains("ব্যালেন্স") || lower.contains("balance") ||
                lower.contains("কত টাকা আছে") || lower.contains("how much money do i have") ->
                QuestionKind.BALANCE
            lower.contains("আয়") || lower.contains("income") || lower.contains("বেতন") ->
                if (category != null) QuestionKind.CATEGORY_TOTAL else QuestionKind.TOTAL_INCOME
            lower.contains("খরচ") || lower.contains("spent") || lower.contains("spend") ||
                lower.contains("expense") ->
                if (category != null) QuestionKind.CATEGORY_TOTAL else QuestionKind.TOTAL_EXPENSE
            category != null -> QuestionKind.CATEGORY_TOTAL
            else -> QuestionKind.UNKNOWN
        }
        if (kind == QuestionKind.UNKNOWN) return null
        return FinanceQuestion(kind, period, category, rawText = text)
    }
}
