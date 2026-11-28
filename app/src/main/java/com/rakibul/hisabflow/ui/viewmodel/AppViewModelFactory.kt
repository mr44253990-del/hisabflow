package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.BudgetRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.GoalRepository
import com.rakibul.hisabflow.data.repository.LoanRepository
import com.rakibul.hisabflow.data.repository.NoteRepository
import com.rakibul.hisabflow.data.repository.ReminderRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository

/** Manual DI ViewModel factory (no Hilt). */
class AppViewModelFactory(
    private val settingsRepository: SettingsRepository,
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val budgetRepository: BudgetRepository,
    private val goalRepository: GoalRepository,
    private val loanRepository: LoanRepository,
    private val noteRepository: NoteRepository,
    private val reminderRepository: ReminderRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(MainViewModel::class.java) ->
                MainViewModel(settingsRepository) as T
            modelClass.isAssignableFrom(HomeViewModel::class.java) ->
                HomeViewModel(transactionRepository, accountRepository, settingsRepository) as T
            modelClass.isAssignableFrom(SetupViewModel::class.java) ->
                SetupViewModel(settingsRepository, categoryRepository, accountRepository) as T
            modelClass.isAssignableFrom(AnalyticsViewModel::class.java) ->
                AnalyticsViewModel(transactionRepository, categoryRepository, settingsRepository) as T
            modelClass.isAssignableFrom(NotesViewModel::class.java) ->
                NotesViewModel(noteRepository, accountRepository, settingsRepository) as T
            modelClass.isAssignableFrom(CalendarViewModel::class.java) ->
                CalendarViewModel(transactionRepository, noteRepository, settingsRepository) as T
            modelClass.isAssignableFrom(BudgetsViewModel::class.java) ->
                BudgetsViewModel(budgetRepository, categoryRepository, transactionRepository, settingsRepository) as T
            modelClass.isAssignableFrom(GoalsViewModel::class.java) ->
                GoalsViewModel(goalRepository, settingsRepository) as T
            modelClass.isAssignableFrom(GoalDetailViewModel::class.java) ->
                GoalDetailViewModel(goalRepository, transactionRepository, accountRepository, settingsRepository) as T
            modelClass.isAssignableFrom(LoansViewModel::class.java) ->
                LoansViewModel(loanRepository, settingsRepository) as T
            modelClass.isAssignableFrom(RemindersViewModel::class.java) ->
                RemindersViewModel(reminderRepository, settingsRepository) as T
            else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}
