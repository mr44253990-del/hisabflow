package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Budget
import com.rakibul.hisabflow.data.database.entity.Category
import com.rakibul.hisabflow.data.repository.BudgetRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.domain.FinanceCalculator
import com.rakibul.hisabflow.util.Currency
import com.rakibul.hisabflow.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BudgetRow(
    val budget: Budget,
    val categoryName: String,
    val usedMinor: Long,
    val remainingMinor: Long,
    /** Raw fraction (can exceed 1.0 when over budget); clamp only for the bar. */
    val usageFraction: Double
)

data class BudgetsUiState(
    val rows: List<BudgetRow> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val currencySymbol: String = "৳",
    val monthKey: String = "",
    val monthLabel: String = "",
    val totalBudget: Long = 0L,
    val totalUsed: Long = 0L
)

class BudgetsViewModel(
    private val budgetRepository: BudgetRepository,
    categoryRepository: CategoryRepository,
    transactionRepository: TransactionRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val now = System.currentTimeMillis()
    val selectedMonth = MutableStateFlow(DateUtils.startOfMonth(now))
    fun setMonth(millis: Long) { selectedMonth.value = DateUtils.startOfMonth(millis) }

    private val monthKeyFlow: Flow<String> = selectedMonth.map { DateUtils.monthKey(it) }
    private val budgets: Flow<List<Budget>> = monthKeyFlow.flatMapLatest { budgetRepository.getByMonth(it) }
    private val monthTx = selectedMonth.flatMapLatest { month ->
        transactionRepository.getByDateRange(DateUtils.startOfMonth(month), DateUtils.endOfMonth(month))
    }

    val uiState: StateFlow<BudgetsUiState> = combine(
        budgets, monthTx, categoryRepository.getByType("EXPENSE"),
        selectedMonth, settingsRepository.currencyCode
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val budgetList = values[0] as List<Budget>
        val txList = values[1] as List<com.rakibul.hisabflow.data.database.entity.Transaction>
        val cats = values[2] as List<Category>
        val month = values[3] as Long
        val currencyCode = values[4] as String
        val catNames = cats.associate { it.id to it.name }
        val usedByCategory = txList.filter { it.type == "EXPENSE" && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
        val rows = budgetList.map { budget ->
            val used = usedByCategory[budget.categoryId] ?: 0L
            BudgetRow(
                budget = budget,
                categoryName = catNames[budget.categoryId] ?: "Category",
                usedMinor = used,
                remainingMinor = FinanceCalculator.netSavings(budget.limitMinor, used),
                usageFraction = FinanceCalculator.usageFraction(used, budget.limitMinor)
            )
        }.sortedByDescending { it.usageFraction }
        BudgetsUiState(
            rows = rows,
            expenseCategories = cats,
            currencySymbol = Currency.fromCode(currencyCode).symbol,
            monthKey = DateUtils.monthKey(month),
            monthLabel = com.rakibul.hisabflow.ui.components.formatMonthYear(month),
            totalBudget = budgetList.sumOf { it.limitMinor },
            totalUsed = rows.sumOf { it.usedMinor }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetsUiState())

    /** Save (upsert) a budget; returns an error message or null on success. */
    fun saveBudget(categoryId: Long, monthKey: String, limitMinor: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            if (!FinanceCalculator.isValidAmount(limitMinor)) return@launch
            budgetRepository.saveUpsert(Budget(categoryId = categoryId, monthKey = monthKey, limitMinor = limitMinor))
            onDone()
        }
    }

    fun updateBudget(budget: Budget, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            if (!FinanceCalculator.isValidAmount(budget.limitMinor)) return@launch
            budgetRepository.update(budget)
            onDone()
        }
    }

    fun deleteBudget(budget: Budget) = viewModelScope.launch { budgetRepository.delete(budget) }

    suspend fun budgetByIdOnce(id: Long): Budget? =
        budgetRepository.getAll().first().firstOrNull { it.id == id }
}
