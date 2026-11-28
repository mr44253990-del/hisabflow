package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.domain.FinanceCalculator
import com.rakibul.hisabflow.util.Currency
import com.rakibul.hisabflow.util.parseAmountToMinorUnits
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Account types offered when adding an account. */
val ACCOUNT_TYPES = listOf("Cash", "Bank", "bKash", "Nagad", "Rocket", "Card", "Other")

/** Transfer screen: from/to pickers, amount, date/time, description. */
class TransferViewModel(
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    /** Non-archived accounts only — archived accounts never appear in pickers. */
    val accounts: StateFlow<List<Account>> = accountRepository.getActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currencySymbol: StateFlow<String> = settingsRepository.currencyCode
        .combine(accounts) { code, _ -> Currency.fromCode(code).symbol }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Currency.BDT.symbol)

    /**
     * Runs the atomic two-leg transfer. Calls [onResult] with null on
     * success, or an error message. Transfers are type TRANSFER and are
     * excluded from income/expense sums everywhere (DAO sums filter by
     * type), so they never inflate income or expense totals.
     */
    fun transfer(
        amountText: String,
        fromAccountId: Long?,
        toAccountId: Long?,
        dateEpochMillis: Long,
        description: String,
        onResult: (String?) -> Unit
    ) {
        val amountMinor = parseAmountToMinorUnits(amountText)
        if (amountMinor == null || !FinanceCalculator.isValidAmount(amountMinor)) {
            onResult("Enter a valid amount greater than 0 (max 2 decimal places).")
            return
        }
        if (fromAccountId == null || toAccountId == null) {
            onResult("Choose both accounts.")
            return
        }
        if (fromAccountId == toAccountId) {
            onResult("Source and destination accounts must be different.")
            return
        }
        viewModelScope.launch {
            try {
                transactionRepository.transfer(
                    amountMinor = amountMinor,
                    fromAccountId = fromAccountId,
                    toAccountId = toAccountId,
                    title = "Transfer",
                    dateEpochMillis = dateEpochMillis,
                    description = description.trim()
                )
                onResult(null)
            } catch (e: Exception) {
                onResult("Could not transfer: ${e.message ?: "unknown error"}")
            }
        }
    }
}
