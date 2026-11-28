package com.rakibul.hisabflow.util

import kotlin.math.roundToLong

/**
 * Money is stored as Long minor units (paisa / cents): 1 Taka = 100 minor units.
 * All money math in the app goes through here so there is exactly one
 * representation and one rounding rule.
 */

/** Format minor units as a human-readable amount, e.g. 123456 -> "1,234.56". */
fun formatMoney(minor: Long, currencySymbol: String = Currency.BDT.symbol): String {
    val negative = minor < 0
    val abs = kotlin.math.abs(minor)
    val whole = abs / 100
    val fraction = abs % 100
    val wholeStr = whole.toString()
        .reversed().chunked(3).joinToString(",").reversed()
    val sign = if (negative) "-" else ""
    return "$sign$currencySymbol$wholeStr.${fraction.toString().padStart(2, '0')}"
}

/**
 * Strictly parse a user-typed amount into minor units.
 * Returns null for empty, zero, negative, non-numeric input or more than
 * 2 decimal places. Never throws.
 */
fun parseAmountToMinorUnits(input: String): Long? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    // Only digits with an optional single decimal point, max 2 decimals.
    val regex = Regex("^\\d+(\\.\\d{1,2})?\$")
    if (!regex.matches(trimmed)) return null
    val value = trimmed.toDoubleOrNull() ?: return null
    if (value <= 0.0) return null
    val minor = (value * 100).roundToLong()
    if (minor <= 0) return null
    return minor
}
