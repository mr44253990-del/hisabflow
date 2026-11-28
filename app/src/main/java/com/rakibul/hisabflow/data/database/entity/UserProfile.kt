package com.rakibul.hisabflow.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: Int = 1,
    val name: String,
    val currencyCode: String = "BDT",
    val initialBalanceMinor: Long = 0L,
    val startDateEpoch: Long = 0L,
    val defaultAccountId: Long? = null,
    val theme: String = "Midnight Black"
)
