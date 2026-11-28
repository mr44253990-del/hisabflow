package com.rakibul.hisabflow.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val id: Int = 1,
    val language: String = "en",
    val dateFormat: String = "dd MMM yyyy",
    val timeFormat: String = "12h",
    val firstDayOfWeek: Int = 0,
    val theme: String = "Midnight Black",
    val accentArgb: Int = 0xFF7C5CFF.toInt(),
    val glassStrength: Float = 0.5f,
    val animationLevel: String = "full",
    val defaultAccountId: Long? = null,
    val notificationsEnabled: Boolean = true,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val biometricEnabled: Boolean = false,
    val hideBalance: Boolean = false,
    val autoLockMinutes: Int = 0,
    val dashboardSectionsCsv: String = ""
)
