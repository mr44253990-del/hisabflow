package com.rakibul.hisabflow.data.repository

import com.rakibul.hisabflow.data.database.dao.AccountDao
import com.rakibul.hisabflow.data.database.dao.CategoryDao
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.Category
import kotlinx.coroutines.flow.Flow

class CategoryRepository(
    private val categoryDao: CategoryDao,
    private val accountDao: AccountDao
) {
    fun getAll(): Flow<List<Category>> = categoryDao.getAll()
    fun getByType(type: String): Flow<List<Category>> = categoryDao.getByType(type)
    fun getById(id: Long): Flow<Category?> = categoryDao.getById(id)
    fun search(query: String): Flow<List<Category>> = categoryDao.search(query)

    suspend fun add(category: Category): Long = categoryDao.insert(category)
    suspend fun update(category: Category) = categoryDao.update(category)
    suspend fun delete(category: Category) = categoryDao.delete(category)

    /**
     * Seeds default accounts and categories, but ONLY on first run —
     * when both tables are empty. Never overwrites user data.
     */
    suspend fun seedDefaults() {
        if (accountDao.count() == 0) {
            accountDao.insertAll(
                listOf(
                    Account(name = "Cash", type = "Cash", colorArgb = 0xFF4CAF50.toInt(), iconKey = "cash"),
                    Account(name = "Bank", type = "Bank", colorArgb = 0xFF2196F3.toInt(), iconKey = "bank"),
                    Account(name = "bKash", type = "Mobile Banking", colorArgb = 0xFFE2136E.toInt(), iconKey = "mobile"),
                    Account(name = "Nagad", type = "Mobile Banking", colorArgb = 0xFFF6921E.toInt(), iconKey = "mobile"),
                    Account(name = "Rocket", type = "Mobile Banking", colorArgb = 0xFF8C3494.toInt(), iconKey = "mobile"),
                    Account(name = "Card", type = "Card", colorArgb = 0xFF7C5CFF.toInt(), iconKey = "card")
                )
            )
        }
        if (categoryDao.count() == 0) {
            val income = listOf(
                "Salary", "Business", "Freelancing", "Gift",
                "Investment Return", "Interest", "Cashback", "Refund", "Other Income"
            ).map { Category(name = it, type = "INCOME", isDefault = true) }
            val expense = listOf(
                "Food", "Shopping", "Transport", "Fuel", "Education", "Health",
                "Medicine", "Entertainment", "Internet", "Mobile Recharge",
                "Electricity", "Rent", "House Expense", "Travel", "Clothes",
                "Personal Care", "Electronics", "Family", "Charity",
                "Subscription", "Other"
            ).map { Category(name = it, type = "EXPENSE", isDefault = true) }
            categoryDao.insertAll(income + expense)
        }
    }
}
