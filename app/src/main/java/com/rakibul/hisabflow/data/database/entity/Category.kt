package com.rakibul.hisabflow.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    /** INCOME or EXPENSE */
    val type: String,
    val iconKey: String = "tag",
    val colorArgb: Int = 0xFF7C5CFF.toInt(),
    val isDefault: Boolean = false
)
