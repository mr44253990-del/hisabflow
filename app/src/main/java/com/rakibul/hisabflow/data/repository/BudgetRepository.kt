package com.rakibul.hisabflow.data.repository

import com.rakibul.hisabflow.data.database.dao.BudgetDao
import com.rakibul.hisabflow.data.database.entity.Budget
import kotlinx.coroutines.flow.Flow

class BudgetRepository(private val dao: BudgetDao) {
    fun getByMonth(monthKey: String): Flow<List<Budget>> = dao.getByMonth(monthKey)
    fun getByCategoryAndMonth(categoryId: Long, monthKey: String): Flow<Budget?> =
        dao.getByCategoryAndMonth(categoryId, monthKey)
    fun getAll(): Flow<List<Budget>> = dao.getAll()

    suspend fun save(budget: Budget): Long = dao.insert(budget)
    suspend fun update(budget: Budget) = dao.update(budget)
    suspend fun delete(budget: Budget) = dao.delete(budget)
    suspend fun deleteById(id: Long) = dao.deleteById(id)
}
