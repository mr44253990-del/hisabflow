package com.rakibul.hisabflow.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "financial_notes")
data class FinancialNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val body: String = "",
    val dateEpochMillis: Long,
    val category: String = "",
    val tagsCsv: String = "",
    val amountMinor: Long? = null,
    val accountId: Long? = null,
    val pinned: Boolean = false,
    val favorite: Boolean = false,
    val colorArgb: Int = 0xFF7C5CFF.toInt(),
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
