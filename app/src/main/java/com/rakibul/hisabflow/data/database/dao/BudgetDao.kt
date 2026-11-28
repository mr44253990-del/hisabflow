package com.rakibul.hisabflow.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.rakibul.hisabflow.data.database.entity.Budget
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE monthKey = :monthKey ORDER BY categoryId ASC")
    fun getByMonth(monthKey: String): Flow<List<Budget>>

    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId AND monthKey = :monthKey")
    fun getByCategoryAndMonth(categoryId: Long, monthKey: String): Flow<Budget?>

    /** One-shot lookup used by the budget upsert (no unique constraint on (categoryId, monthKey)). */
    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId AND monthKey = :monthKey LIMIT 1")
    suspend fun getByCategoryAndMonthOnce(categoryId: Long, monthKey: String): Budget?

    @Query("SELECT * FROM budgets ORDER BY monthKey DESC")
    fun getAll(): Flow<List<Budget>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: Budget): Long

    @Update
    suspend fun update(budget: Budget)

    @Delete
    suspend fun delete(budget: Budget)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteById(id: Long)
}
