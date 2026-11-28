package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.SavingsGoal
import com.rakibul.hisabflow.data.repository.GoalRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.domain.FinanceCalculator
import com.rakibul.hisabflow.util.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GoalRow(
    val goal: SavingsGoal,
    val savedMinor: Long,
    val progressFraction: Float
)

data class GoalsUiState(
    val rows: List<GoalRow> = emptyList(),
    val currencySymbol: String = "৳",
    val totalSaved: Long = 0L,
    val totalTarget: Long = 0L
)

class GoalsViewModel(
    private val goalRepository: GoalRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val goals: Flow<List<SavingsGoal>> = goalRepository.getAllGoals()

    private val rows: Flow<List<GoalRow>> = goals.flatMapLatest { goalList ->
        if (goalList.isEmpty()) {
            kotlinx.coroutines.flow.flowOf(emptyList())
        } else {
            combine(goalList.map { goalRepository.sumContributions(it.id) }) { sums ->
                goalList.mapIndexed { index, goal ->
                    val saved = sums[index]
                    GoalRow(goal, saved, FinanceCalculator.progressFraction(saved, goal.targetMinor))
                }
            }
        }
    }

    val uiState: StateFlow<GoalsUiState> = combine(rows, settingsRepository.currencyCode) { rowList, currencyCode ->
        GoalsUiState(
            rows = rowList,
            currencySymbol = Currency.fromCode(currencyCode).symbol,
            totalSaved = rowList.sumOf { it.savedMinor },
            totalTarget = rowList.sumOf { it.goal.targetMinor }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalsUiState())

    fun saveGoal(goal: SavingsGoal, onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            if (!FinanceCalculator.isValidAmount(goal.targetMinor)) return@launch
            val id = if (goal.id == 0L) goalRepository.addGoal(goal) else {
                goalRepository.updateGoal(goal); goal.id
            }
            onDone(id)
        }
    }

    fun deleteGoal(goal: SavingsGoal) = viewModelScope.launch { goalRepository.deleteGoal(goal) }
}
