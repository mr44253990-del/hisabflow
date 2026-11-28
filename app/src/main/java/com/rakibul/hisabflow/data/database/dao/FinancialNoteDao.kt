package com.rakibul.hisabflow.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.rakibul.hisabflow.data.database.entity.FinancialNote
import kotlinx.coroutines.flow.Flow

@Dao
interface FinancialNoteDao {
    @Query("SELECT * FROM financial_notes WHERE archived = 0 ORDER BY pinned DESC, dateEpochMillis DESC, id DESC")
    fun getAll(): Flow<List<FinancialNote>>

    @Query("SELECT * FROM financial_notes WHERE archived = 0 AND dateEpochMillis BETWEEN :start AND :end ORDER BY dateEpochMillis DESC, id DESC")
    fun getByDateRange(start: Long, end: Long): Flow<List<FinancialNote>>

    @Query("SELECT * FROM financial_notes WHERE archived = 1 ORDER BY pinned DESC, dateEpochMillis DESC, id DESC")
    fun getArchived(): Flow<List<FinancialNote>>

    @Query("SELECT * FROM financial_notes WHERE id = :id")
    fun getById(id: Long): Flow<FinancialNote?>

    @Query("SELECT * FROM financial_notes WHERE archived = 0 AND favorite = 1 ORDER BY dateEpochMillis DESC")
    fun getFavorites(): Flow<List<FinancialNote>>

    @Query("SELECT * FROM financial_notes WHERE archived = 0 AND (title LIKE '%' || :query || '%' OR body LIKE '%' || :query || '%' OR tagsCsv LIKE '%' || :query || '%') ORDER BY dateEpochMillis DESC")
    fun search(query: String): Flow<List<FinancialNote>>

    @Insert
    suspend fun insert(note: FinancialNote): Long

    @Update
    suspend fun update(note: FinancialNote)

    @Delete
    suspend fun delete(note: FinancialNote)

    @Query("UPDATE financial_notes SET archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("UPDATE financial_notes SET archived = 0 WHERE id = :id")
    suspend fun unarchive(id: Long)
}
