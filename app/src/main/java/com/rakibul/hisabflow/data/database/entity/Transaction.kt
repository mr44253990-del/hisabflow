package com.rakibul.hisabflow.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** INCOME, EXPENSE or TRANSFER */
    val type: String,
    val amountMinor: Long,
    val title: String,
    val categoryId: Long? = null,
    val subCategory: String? = null,
    val accountId: Long,
    /** Destination account for transfers; null otherwise. */
    val toAccountId: Long? = null,
    val dateEpochMillis: Long,
    val description: String = "",
    val paymentMethod: String = "",
    val merchant: String = "",
    val reference: String = "",
    val attachmentUri: String? = null,
    /** Soft delete: set to mark recently-deleted; null = active. */
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
