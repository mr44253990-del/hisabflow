package com.rakibul.hisabflow.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "loans")
data class Loan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val personName: String,
    /** LENT or BORROWED */
    val kind: String,
    val amountMinor: Long,
    val dateEpochMillis: Long,
    val dueDate: Long? = null,
    val description: String = ""
)
