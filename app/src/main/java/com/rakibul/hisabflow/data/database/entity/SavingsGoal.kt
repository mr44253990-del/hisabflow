package com.rakibul.hisabflow.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "savings_goals")
data class SavingsGoal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val targetMinor: Long,
    val colorArgb: Int = 0xFF7C5CFF.toInt(),
    val iconKey: String = "target",
    val startDate: Long = System.currentTimeMillis(),
    val targetDate: Long? = null,
    val description: String = ""
)
