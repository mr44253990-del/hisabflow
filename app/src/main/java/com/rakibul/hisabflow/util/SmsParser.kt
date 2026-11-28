package com.rakibul.hisabflow.util

import kotlin.math.roundToLong

/**
 * Pure SMS parsing for the optional SMS import tool (v1.3).
 *
 * Only bank / mobile-banking senders are considered — bKash, Nagad, Rocket
 * and Bangladeshi bank short codes. Nothing here touches the SMS content
 * provider; [SmsImportScreen] does the reading, this file only parses
 * text. All sample formats in the unit tests are realistic Bangladeshi
 * bank SMS formats, never real user data.
 *
 * Money is Long minor units (paisa). Amounts are parsed from the SMS body;
 * the SMS received timestamp is used as the transaction date because
 * bank SMS bodies do not carry a reliable parseable date.
 */
object SmsParser {

    /** One parsed bank SMS, ready for the user to review before importing. */
    data class ParsedSms(
        val amountMinor: Long,
        /** "INCOME" for money in, "EXPENSE" for money out. */
        val type: String,
        val merchant: String,
        val sender: String,
        val dateEpochMillis: Long,
        val rawBody: String,
        /** Stable reference so the same SMS is never imported twice. */
        val reference: String
    )

    /** Sender-name keywords that mark a message as bank / mobile banking. */
    private val BANK_SENDER_KEYWORDS = listOf(
        "bkash", "nagad", "rocket", "dbbl", "dutch", "brac", "ebl", "eastern",
        "city bank", "citybank", "ific", "islami", "ibbl", "ab bank", "abbank",
        "bank", "upay", "surecash", "mycash", "nexuspay", "ssl"
    )

    /** Well-known Bangladeshi mobile-banking / bank short codes. */
    private val BANK_SHORT_CODES = setOf(
        "16216", // bKash
        "16247", // Nagad
        "16277", // Rocket (DBBL)
        "16236", // Upay
        "16259", // SureCash
        "16497", // IFIC
        "16246"  // EBL
    )

    /** True when [sender] (name or number) looks like a bank / MFS sender. */
    fun isBankSender(sender: String): Boolean {
        val normalized = sender.trim().lowercase()
        if (normalized.isEmpty()) return false
        val digits = normalized.filter { it.isDigit() }
        if (digits in BANK_SHORT_CODES) return true
        return BANK_SENDER_KEYWORDS.any { normalized.contains(it) }
    }

    private val BENGALI_DIGITS = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )

    /** Converts Bengali digits in [text] to ASCII digits so amounts parse. */
    fun normalizeDigits(text: String): String =
        text.map { BENGALI_DIGITS[it] ?: it }.joinToString("")

    /**
     * Extracts the transaction amount (minor units) from an SMS body.
     * Matches "Tk 1,250.00", "BDT 500", "Tk.500", "Rs 250" and bare
     * amounts after "amount". Amounts inside a numeric date (e.g.
     * 12/03/2026) are ignored: a candidate must be preceded by a money
     * marker or the word "amount", or be the largest bare number that is
     * not part of a date. Returns null when no amount can be found.
     */
    fun parseAmountMinor(body: String): Long? {
        val text = normalizeDigits(body)
        // Money-marker amounts first: Tk / BDT / Rs followed by a number.
        val marked = Regex("""(?i)(?:tk|bdt|rs\.?)\s*\.?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
            .findAll(text)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .toList()
        if (marked.isNotEmpty()) return (marked.first() * 100).roundToLong()
        // "amount: 1,250" / "amount of 1,250" fallback.
        val amountWord = Regex("""(?i)amount(?:\s+of)?\s*:?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
            .find(text)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
        if (amountWord != null) return (amountWord * 100).roundToLong()
        return null
    }

    /** "INCOME" when the SMS describes money coming in, else "EXPENSE". */
    fun parseType(body: String): String {
        val text = normalizeDigits(body).lowercase()
        val incomeMarkers = listOf(
            "cash in", "received", "credited", "refund", "cash-in",
            "money received", "payment received", "salary credited"
        )
        val expenseMarkers = listOf(
            "cash out", "sent", "debited", "paid", "payment to", "withdraw",
            "cash-out", "purchase", "bill paid"
        )
        if (incomeMarkers.any { text.contains(it) }) return "INCOME"
        if (expenseMarkers.any { text.contains(it) }) return "EXPENSE"
        // "Tk X debited" / "Tk X credited" word order variants.
        if (text.contains("credit")) return "INCOME"
        if (text.contains("debit")) return "EXPENSE"
        return "EXPENSE"
    }

    /**
     * Best-effort merchant / counterparty name from the body.
     * Tries "to <Name>", "from <Name>", "at <Name>", "merchant: <Name>",
     * "payment to <Name>" in order; falls back to the sender name.
     * Names are cut at the first sentence end, comma or "Tk"/"BDT".
     */
    fun parseMerchant(body: String, sender: String): String {
        val text = normalizeDigits(body)
        val patterns = listOf(
            Regex("""(?i)(?:payment\s+to|paid\s+to|sent\s+to|cash\s+out\s+to)\s+([A-Za-z][A-Za-z .&'-]{1,40})"""),
            Regex("""(?i)(?:received\s+from|cash\s+in\s+from|from)\s+([A-Za-z][A-Za-z .&'-]{1,40})"""),
            // Generic "to <Name>" — real bKash format is "sent Tk 850.00 to
            // Daraz Online Shopping", where the amount sits between "sent"
            // and "to", so the "sent to" pattern above never matches it.
            // Tried after "from" so a sender still wins when both exist.
            Regex("""(?i)\bto\s+([A-Za-z][A-Za-z .&'-]{1,40})"""),
            Regex("""(?i)(?:\bat|merchant:?)\s+([A-Za-z][A-Za-z .&'-]{1,40})""")
        )
        for (pattern in patterns) {
            val raw = pattern.find(text)?.groupValues?.getOrNull(1) ?: continue
            // Cut at the first trailing keyword (" Fee", " Balance", " TrxID",
            // " Tk", ...) or comma — but keep periods inside names
            // ("Md. Rahim").
            var cleaned = raw.trim()
            val cutMarkers = listOf(
                " Fee", " Balance", " TrxID", " Ref", " Tk", " BDT", " Rs", ", "
            )
            for (marker in cutMarkers) {
                val idx = cleaned.indexOf(marker)
                if (idx >= 0) cleaned = cleaned.substring(0, idx)
            }
            cleaned = cleaned.trim().trim('.', ' ', '-')
            // "from your A/C ..." is not a counterparty name.
            if (cleaned.equals("your", ignoreCase = true) ||
                cleaned.startsWith("your ", ignoreCase = true)
            ) {
                continue
            }
            if (cleaned.length >= 2) return cleaned
        }
        return sender.trim().ifBlank { "SMS import" }
    }

    /**
     * Parses one SMS. Returns null when the sender is not a bank sender or
     * no amount can be found — such messages are simply not offered for
     * import. [dateEpochMillis] is the SMS received timestamp.
     */
    fun parseSms(
        body: String,
        sender: String,
        dateEpochMillis: Long
    ): ParsedSms? {
        if (!isBankSender(sender)) return null
        val amountMinor = parseAmountMinor(body) ?: return null
        if (amountMinor <= 0L) return null
        val type = parseType(body)
        val merchant = parseMerchant(body, sender)
        val reference = "SMS-$dateEpochMillis-$amountMinor"
        return ParsedSms(
            amountMinor = amountMinor,
            type = type,
            merchant = merchant,
            sender = sender.trim(),
            dateEpochMillis = dateEpochMillis,
            rawBody = body,
            reference = reference
        )
    }
}
