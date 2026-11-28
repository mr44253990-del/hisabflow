package com.rakibul.hisabflow.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: String,
    val openingBalanceMinor: Long = 0L,
    val colorArgb: Int = 0xFF7C5CFF.toInt(),
    val iconKey: String = "wallet",
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
