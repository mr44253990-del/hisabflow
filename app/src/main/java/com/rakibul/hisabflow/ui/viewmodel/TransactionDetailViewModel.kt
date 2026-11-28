package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.Category
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.util.Currency
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TransactionDetailUiState(
    val transaction: Transaction? = null,
    /** The other leg of a transfer, so From/To can both be shown. */
    val counterpart: Transaction? = null,
    val account: Account? = null,
    val toAccount: Account? = null,
    val category: Category? = null,
    val currencySymbol: String = "৳",
    val loaded: Boolean = false
)

/**
 * Detail screen: full transaction, edit/delete/duplicate/share actions.
 * The id is supplied with [load] (the factory has no per-screen args).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TransactionDetailViewModel(
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val transactionId = MutableStateFlow<Long?>(null)

    fun load(id: Long) {
        transactionId.value = id
    }

    private val transaction: StateFlow<Transaction?> = transactionId
        .flatMapLatest { id ->
            if (id == null) kotlinx.coroutines.flow.flowOf<Transaction?>(null)
            else transactionRepository.getById(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val uiState: StateFlow<TransactionDetailUiState> = combine(
        transaction,
        transactionRepository.getAll(),
        accountRepository.getAll(),
        categoryRepository.getAll(),
        settingsRepository.currencyCode
    ) { tx, all, accounts, categories, currencyCode ->
        val counterpart = if (tx != null && tx.type == "TRANSFER") {
            // The matching leg: same amount/date/title, the other row.
            all.firstOrNull {
                it.id != tx.id && it.type == "TRANSFER" &&
                    it.amountMinor == tx.amountMinor &&
                    it.dateEpochMillis == tx.dateEpochMillis &&
                    it.title == tx.title
            }
        } else {
            null
        }
        // For a transfer, From/To come from the out-leg (toAccountId != null).
        val outLeg = if (tx?.type == "TRANSFER") {
            if (tx.toAccountId != null) tx else counterpart
        } else {
            null
        }
        TransactionDetailUiState(
            transaction = tx,
            counterpart = counterpart,
            account = accounts.firstOrNull { it.id == tx?.accountId },
            toAccount = outLeg?.toAccountId?.let { toId -> accounts.firstOrNull { it.id == toId } },
            category = categories.firstOrNull { it.id == tx?.categoryId },
            currencySymbol = Currency.fromCode(currencyCode).symbol,
            loaded = transactionId.value != null
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionDetailUiState())

    /** Soft-delete (moves to Recently Deleted); returns via [onDone]. */
    fun delete(onDone: () -> Unit) {
        val id = transactionId.value ?: return
        viewModelScope.launch {
            transactionRepository.softDelete(id)
            onDone()
        }
    }

    /** Duplicate as a brand-new transaction, dated now. */
    fun duplicate(onResult: (Long?, String?) -> Unit) {
        val tx = uiState.value.transaction ?: run {
            onResult(null, "Transaction not found.")
            return
        }
        viewModelScope.launch {
            try {
                if (tx.type == "TRANSFER") {
                    // Re-run the atomic transfer so both legs are recreated.
                    val outLeg = if (tx.toAccountId != null) tx else uiState.value.counterpart
                    if (outLeg?.toAccountId == null) {
                        onResult(null, "Could not duplicate this transfer.")
                        return@launch
                    }
                    transactionRepository.transfer(
                        amountMinor = tx.amountMinor,
                        fromAccountId = outLeg.accountId,
                        toAccountId = outLeg.toAccountId,
                        title = tx.title,
                        dateEpochMillis = System.currentTimeMillis(),
                        description = tx.description
                    )
                    onResult(-1L, null)
                } else {
                    val id = transactionRepository.add(
                        tx.copy(id = 0L, dateEpochMillis = System.currentTimeMillis())
                    )
                    onResult(id, null)
                }
            } catch (e: Exception) {
                onResult(null, "Could not duplicate: ${e.message ?: "unknown error"}")
            }
        }
    }
}
