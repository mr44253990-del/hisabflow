package com.rakibul.hisabflow.util

/** A currency the user can pick. Amounts are always stored in minor units. */
data class Currency(val code: String, val symbol: String, val name: String) {
    companion object {
        val BDT = Currency("BDT", "৳", "Bangladeshi Taka")
        val USD = Currency("USD", "$", "US Dollar")
        val EUR = Currency("EUR", "€", "Euro")
        val INR = Currency("INR", "₹", "Indian Rupee")

        val ALL: List<Currency> = listOf(BDT, USD, EUR, INR)

        fun fromCode(code: String): Currency =
            ALL.firstOrNull { it.code == code } ?: BDT
    }
}
