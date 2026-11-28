package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.GoalContribution
import com.rakibul.hisabflow.data.database.entity.SavingsGoal
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.GoalRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.domain.FinanceCalculator
import com.rakibul.hisabflow.util.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GoalDetailUiState(
    val goal: SavingsGoal? = null,
    val savedMinor: Long = 0L,
    val remainingMinor: Long = 0L,
    val progressFraction: Float = 0f,
    val contributions: List<GoalContribution> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val currencySymbol: String = "৳",
    val error: String? = null
)

/**
 * The goal id is supplied by the screen (via [loadGoal]) because the
 * ViewModel factory cannot pass navigation arguments into a constructor.
 */
class GoalDetailViewModel(
    private val goalRepository: GoalRepository,
    private val transactionRepository: TransactionRepository,
    accountRepository: AccountRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val goalIdFlow = MutableStateFlow(0L)
    fun loadGoal(id: Long) { goalIdFlow.value = id }

    val goal: Flow<SavingsGoal?> = goalIdFlow.flatMapLatest { goalRepository.getGoalById(it) }
    private val saved: Flow<Long> = goalIdFlow.flatMapLatest { goalRepository.sumContributions(it) }
    private val contributions: Flow<List<GoalContribution>> =
        goalIdFlow.flatMapLatest { goalRepository.getContributions(it) }
    private val accounts: Flow<List<Account>> = accountRepository.getActive()

    private val error = MutableStateFlow<String?>(null)
    fun clearError() { error.value = null }

    val uiState: StateFlow<GoalDetailUiState> = combine(
        goal, saved, contributions, accounts, error, settingsRepository.currencyCode
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val g = values[0] as SavingsGoal?
        val savedMinor = values[1] as Long
        val list = values[2] as List<GoalContribution>
        val accs = values[3] as List<Account>
        val err = values[4] as String?
        val currencyCode = values[5] as String
        GoalDetailUiState(
            goal = g,
            savedMinor = savedMinor,
            remainingMinor = if (g == null) 0L else FinanceCalculator.netSavings(g.targetMinor, savedMinor),
            progressFraction = if (g == null) 0f else FinanceCalculator.progressFraction(savedMinor, g.targetMinor),
            contributions = list,
            accounts = accs,
            currencySymbol = Currency.fromCode(currencyCode).symbol,
            error = err
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalDetailUiState())

    /**
     * Goal-contribution money rule (read before changing this):
     * A contribution is NEVER income — the money already belongs to the user,
     * it is only earmarked for the goal. So it is recorded twice, in two
     * matching records:
     *  1. GoalContribution — the source of truth for "saved towards this goal".
     *  2. ONE single TRANSFER leg out of the chosen account, with
     *     reference "Goal: <name> #<contributionId>". The leg's toAccountId
     *     is the source account itself (a goal is not an account, so no
     *     account receives it). Note on the two transfer-sum shapes: with
     *     the transfer-leg fix (sumTransfersOut counts toAccountId-set
     *     legs only) this leg reduces the source account's balance; on
     *     the foundation DAO the in/out sums cancel it on that account.
     *     Either way the app-wide total (opening + income - expense,
     *     transfers excluded) is unchanged — the overall balance is NOT
     *     double-counted.
     * Deleting a contribution deletes its matching TRANSFER leg too, found
     * by that reference.
     */
    fun addContribution(amountMinor: Long, accountId: Long, note: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val goalId = goalIdFlow.value
            val goalName = goalRepository.getGoalById(goalId).first()?.name
            if (!FinanceCalculator.isValidAmount(amountMinor)) {
                error.value = "Enter an amount greater than zero."
                return@launch
            }
            if (goalName == null) {
                error.value = "Goal not found."
                return@launch
            }
            val contributionId = goalRepository.addContribution(
                GoalContribution(
                    goalId = goalId,
                    amountMinor = amountMinor,
                    accountId = accountId,
                    dateEpochMillis = System.currentTimeMillis(),
                    note = note
                )
            )
            try {
                transactionRepository.add(
                    Transaction(
                        type = "TRANSFER",
                        amountMinor = amountMinor,
                        title = "Goal: $goalName",
                        accountId = accountId,
                        toAccountId = accountId,
                        dateEpochMillis = System.currentTimeMillis(),
                        description = "Contribution to savings goal \"$goalName\"",
                        reference = "Goal: $goalName #$contributionId"
                    )
                )
            } catch (e: Exception) {
                // Keep the books consistent: a contribution without its
                // TRANSFER leg must not survive on its own.
                goalRepository.deleteContribution(
                    GoalContribution(id = contributionId, goalId = goalId, amountMinor = amountMinor, accountId = accountId, dateEpochMillis = System.currentTimeMillis())
                )
                error.value = "Could not record the contribution. Please try again."
                return@launch
            }
            onDone()
        }
    }

    fun deleteContribution(contribution: GoalContribution) {
        viewModelScope.launch {
            goalRepository.deleteContribution(contribution)
            val goalName = uiState.value.goal?.name
            if (goalName != null) {
                val leg = transactionRepository.getByReferenceOnce("Goal: $goalName #${contribution.id}")
                if (leg != null) transactionRepository.deleteTransaction(leg)
            }
        }
    }
}
