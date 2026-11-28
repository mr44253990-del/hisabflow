package com.rakibul.hisabflow.ui.screens.finance

import com.rakibul.hisabflow.util.DateUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun format(epochMillis: Long, pattern: String): String =
    SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(epochMillis))

fun formatDate(epochMillis: Long): String = format(epochMillis, "dd MMM yyyy")

fun formatTime(epochMillis: Long): String = format(epochMillis, "hh:mm a")

fun formatDateTime(epochMillis: Long): String = format(epochMillis, "dd MMM yyyy, hh:mm a")

/** "Today", "Yesterday", or "EEE, dd MMM yyyy" — used as list group headers. */
fun dayHeaderLabel(epochMillis: Long): String {
    val now = System.currentTimeMillis()
    return when (DateUtils.startOfDay(epochMillis)) {
        DateUtils.startOfDay(now) -> "Today"
        DateUtils.startOfDay(now) - 86_400_000L -> "Yesterday"
        else -> format(epochMillis, "EEE, dd MMM yyyy")
    }
}

/** Merges a picked calendar day with a picked hour/minute into epoch millis. */
fun combineDateAndTime(dayEpochMillis: Long, hour: Int, minute: Int): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = dayEpochMillis
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

fun hourOf(epochMillis: Long): Int =
    Calendar.getInstance().apply { timeInMillis = epochMillis }.get(Calendar.HOUR_OF_DAY)

fun minuteOf(epochMillis: Long): Int =
    Calendar.getInstance().apply { timeInMillis = epochMillis }.get(Calendar.MINUTE)
