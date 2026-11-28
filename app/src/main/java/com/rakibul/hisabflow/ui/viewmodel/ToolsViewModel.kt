package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.domain.FinanceCalculator
import com.rakibul.hisabflow.util.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Tools ViewModel. The calculators themselves are pure functions in
 * [com.rakibul.hisabflow.util.Calculators] and run in the screens; this
 * ViewModel owns the one tool that touches real data — Balance Adjustment —
 * plus the currency symbol and live account balances.
 */
class ToolsViewModel(
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    val accounts: StateFlow<List<Account>> = accountRepository.getActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currencySymbol: StateFlow<String> = settingsRepository.currencyCode
        .map { Currency.fromCode(it).symbol }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "৳")

    private val _adjustMessage = MutableStateFlow<String?>(null)
    val adjustMessage: StateFlow<String?> = _adjustMessage

    /** Live balance of one account, computed through FinanceCalculator. */
    fun balanceOf(account: Account): Flow<Long> = accountRepository.balanceOf(account)

    /**
     * Records a balance adjustment as a correcting transaction so the history
     * stays auditable: the account's opening balance is never rewritten.
     * A positive difference is an INCOME correction, a negative one EXPENSE.
     */
    fun adjustBalance(
        account: Account,
        currentBalanceMinor: Long,
        newBalanceMinor: Long,
        reason: String
    ) {
        val diff = FinanceCalculator.netSavings(newBalanceMinor, currentBalanceMinor)
        if (diff == 0L) {
            _adjustMessage.value = "Balance is already correct — nothing to adjust."
            return
        }
        viewModelScope.launch {
            val type = if (diff > 0) "INCOME" else "EXPENSE"
            transactionRepository.add(
                Transaction(
                    type = type,
                    amountMinor = kotlin.math.abs(diff),
                    title = "Balance adjustment",
                    accountId = account.id,
                    dateEpochMillis = System.currentTimeMillis(),
                    description = reason.trim().ifBlank { "Manual balance correction" },
                    reference = "Balance adjustment"
                )
            )
            _adjustMessage.value = "Adjustment saved as a \"Balance adjustment\" transaction."
        }
    }

    fun clearAdjustMessage() {
        _adjustMessage.value = null
    }
}
