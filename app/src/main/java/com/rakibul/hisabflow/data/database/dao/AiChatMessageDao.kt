package com.rakibul.hisabflow.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.rakibul.hisabflow.data.database.entity.AiChatMessage
import kotlinx.coroutines.flow.Flow

@Dao
interface AiChatMessageDao {
    @Query("SELECT * FROM ai_chat_messages ORDER BY timestamp ASC, id ASC")
    fun getAll(): Flow<List<AiChatMessage>>

    @Query("SELECT * FROM ai_chat_messages ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<AiChatMessage>

    @Insert
    suspend fun insert(message: AiChatMessage): Long

    @Query("DELETE FROM ai_chat_messages")
    suspend fun clearAll()
}
