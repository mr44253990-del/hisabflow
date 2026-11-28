package com.rakibul.hisabflow.data.repository

import com.rakibul.hisabflow.data.database.dao.SavingsGoalDao
import com.rakibul.hisabflow.data.database.entity.GoalContribution
import com.rakibul.hisabflow.data.database.entity.SavingsGoal
import kotlinx.coroutines.flow.Flow

class GoalRepository(private val dao: SavingsGoalDao) {
    fun getAllGoals(): Flow<List<SavingsGoal>> = dao.getAllGoals()
    fun getGoalById(id: Long): Flow<SavingsGoal?> = dao.getGoalById(id)
    fun sumContributions(goalId: Long): Flow<Long> = dao.sumContributions(goalId)
    fun getContributions(goalId: Long): Flow<List<GoalContribution>> = dao.getContributions(goalId)

    suspend fun addGoal(goal: SavingsGoal): Long = dao.insertGoal(goal)
    suspend fun updateGoal(goal: SavingsGoal) = dao.updateGoal(goal)
    suspend fun deleteGoal(goal: SavingsGoal) = dao.deleteGoal(goal)
    suspend fun addContribution(contribution: GoalContribution): Long = dao.insertContribution(contribution)
    suspend fun deleteContribution(contribution: GoalContribution) = dao.deleteContribution(contribution)
}
