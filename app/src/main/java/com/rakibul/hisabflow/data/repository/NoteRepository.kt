package com.rakibul.hisabflow.data.repository

import com.rakibul.hisabflow.data.database.dao.FinancialNoteDao
import com.rakibul.hisabflow.data.database.entity.FinancialNote
import kotlinx.coroutines.flow.Flow

class NoteRepository(private val dao: FinancialNoteDao) {
    fun getAll(): Flow<List<FinancialNote>> = dao.getAll()
    fun getByDateRange(start: Long, end: Long): Flow<List<FinancialNote>> = dao.getByDateRange(start, end)
    fun getArchived(): Flow<List<FinancialNote>> = dao.getArchived()
    fun getById(id: Long): Flow<FinancialNote?> = dao.getById(id)
    fun getFavorites(): Flow<List<FinancialNote>> = dao.getFavorites()
    fun search(query: String): Flow<List<FinancialNote>> = dao.search(query)

    suspend fun add(note: FinancialNote): Long = dao.insert(note)
    suspend fun update(note: FinancialNote) = dao.update(note)
    suspend fun delete(note: FinancialNote) = dao.delete(note)
    suspend fun archive(id: Long) = dao.archive(id)
    suspend fun unarchive(id: Long) = dao.unarchive(id)
}
