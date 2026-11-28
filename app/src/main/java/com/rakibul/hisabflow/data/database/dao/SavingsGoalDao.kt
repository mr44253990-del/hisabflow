package com.rakibul.hisabflow.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.rakibul.hisabflow.data.database.entity.GoalContribution
import com.rakibul.hisabflow.data.database.entity.SavingsGoal
import kotlinx.coroutines.flow.Flow

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY startDate DESC")
    fun getAllGoals(): Flow<List<SavingsGoal>>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    fun getGoalById(id: Long): Flow<SavingsGoal?>

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM goal_contributions WHERE goalId = :goalId")
    fun sumContributions(goalId: Long): Flow<Long>

    @Query("SELECT * FROM goal_contributions WHERE goalId = :goalId ORDER BY dateEpochMillis DESC")
    fun getContributions(goalId: Long): Flow<List<GoalContribution>>

    @Insert
    suspend fun insertGoal(goal: SavingsGoal): Long

    @Update
    suspend fun updateGoal(goal: SavingsGoal)

    @Delete
    suspend fun deleteGoal(goal: SavingsGoal)

    @Insert
    suspend fun insertContribution(contribution: GoalContribution): Long

    @Delete
    suspend fun deleteContribution(contribution: GoalContribution)
}
