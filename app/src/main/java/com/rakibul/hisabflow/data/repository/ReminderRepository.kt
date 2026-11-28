package com.rakibul.hisabflow.data.repository

import com.rakibul.hisabflow.data.database.dao.ReminderDao
import com.rakibul.hisabflow.data.database.entity.Reminder
import kotlinx.coroutines.flow.Flow

class ReminderRepository(private val dao: ReminderDao) {
    fun getAll(): Flow<List<Reminder>> = dao.getAll()
    fun getPending(): Flow<List<Reminder>> = dao.getPending()
    fun getById(id: Long): Flow<Reminder?> = dao.getById(id)
    fun search(query: String): Flow<List<Reminder>> = dao.search(query)

    suspend fun add(reminder: Reminder): Long = dao.insert(reminder)
    suspend fun update(reminder: Reminder) = dao.update(reminder)
    suspend fun delete(reminder: Reminder) = dao.delete(reminder)
    suspend fun markDone(id: Long) = dao.markDone(id)
}
