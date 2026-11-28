package com.rakibul.hisabflow.data.ai

import com.rakibul.hisabflow.data.database.dao.AiChatMessageDao
import com.rakibul.hisabflow.data.database.entity.AiChatMessage
import kotlinx.coroutines.flow.Flow

/** Thin wrapper over [AiChatMessageDao]; the ViewModel never touches the DAO directly. */
class AiChatRepository(private val dao: AiChatMessageDao) {
    fun getAll(): Flow<List<AiChatMessage>> = dao.getAll()

    suspend fun addUserMessage(text: String): Long =
        dao.insert(AiChatMessage(role = "user", text = text))

    suspend fun addAssistantMessage(text: String, sourceLabel: String): Long =
        dao.insert(AiChatMessage(role = "assistant", text = text, sourceLabel = sourceLabel))

    suspend fun getRecent(limit: Int): List<AiChatMessage> = dao.getRecent(limit)
    suspend fun clearAll() = dao.clearAll()
}
