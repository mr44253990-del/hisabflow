package com.rakibul.hisabflow.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val amountMinor: Long = 0L,
    val dateEpochMillis: Long,
    /** NONE, DAILY, WEEKLY, MONTHLY or YEARLY */
    val repeat: String = "NONE",
    val description: String = "",
    val done: Boolean = false
)
