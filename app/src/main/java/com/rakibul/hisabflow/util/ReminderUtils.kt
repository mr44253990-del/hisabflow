package com.rakibul.hisabflow.util

import java.util.Calendar

/**
 * Next occurrence of a reminder, computed from its repeat rule.
 * Leap-year and month-end safe: Calendar.add clamps the day (e.g. 31 Jan
 * monthly -> 28 Feb in a non-leap year) instead of overflowing into the
 * next month. Returns null for a done reminder, a one-off reminder whose
 * date has passed, or when no occurrence appears within the search window.
 */
object ReminderUtils {

    fun nextOccurrence(reminderDateMillis: Long, repeat: String, done: Boolean, fromMillis: Long = System.currentTimeMillis()): Long? {
        if (done) return null
        if (repeat == "NONE") {
            return if (reminderDateMillis >= fromMillis) reminderDateMillis else null
        }
        val cal = Calendar.getInstance().apply { timeInMillis = reminderDateMillis }
        // Step forward until we reach (or pass) "from". Bounded so a
        // far-past daily reminder cannot loop forever.
        var steps = 0
        while (cal.timeInMillis < fromMillis && steps < 4000) {
            when (repeat) {
                "DAILY" -> cal.add(Calendar.DAY_OF_YEAR, 1)
                "WEEKLY" -> cal.add(Calendar.DAY_OF_YEAR, 7)
                "MONTHLY" -> cal.add(Calendar.MONTH, 1)
                "YEARLY" -> cal.add(Calendar.YEAR, 1)
                else -> return null
            }
            steps++
        }
        return if (cal.timeInMillis >= fromMillis) cal.timeInMillis else null
    }

    fun repeatLabel(repeat: String): String = when (repeat) {
        "DAILY" -> "Daily"
        "WEEKLY" -> "Weekly"
        "MONTHLY" -> "Monthly"
        "YEARLY" -> "Yearly"
        else -> "Does not repeat"
    }
}
