package com.rakibul.hisabflow.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** One AI Assistant chat message (Agent D, HisabFlow v1.2). */
@Entity(tableName = "ai_chat_messages")
data class AiChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** "user" or "assistant" */
    val role: String,
    val text: String,
    /** "Local parser" or "Cloud model (Provider — model)" — shown on every reply. */
    val sourceLabel: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
