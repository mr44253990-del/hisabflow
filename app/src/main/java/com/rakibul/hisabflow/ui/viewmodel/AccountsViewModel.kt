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
import com.rakibul.hisabflow.util.parseAmountToMinorUnits
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountWithBalance(
    val account: Account,
    val balanceMinor: Long
)

data class AccountsUiState(
    val accounts: List<AccountWithBalance> = emptyList(),
    val archived: List<AccountWithBalance> = emptyList(),
    val totalBalance: Long = 0L,
    val currencySymbol: String = "৳"
)

data class AccountDetailUiState(
    val account: Account? = null,
    val balanceMinor: Long = 0L,
    val totalIncome: Long = 0L,
    val totalExpense: Long = 0L,
    val transfersIn: Long = 0L,
    val transfersOut: Long = 0L,
    val transactions: List<Transaction> = emptyList(),
    val hasTransactions: Boolean = false,
    val currencySymbol: String = "৳",
    val loaded: Boolean = false
)

/**
 * Accounts list + detail + add. Every balance is computed through
 * FinanceCalculator from opening balance + income/expense/transfer sums
 * (via AccountRepository.balanceOf) — never stored or hardcoded.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AccountsViewModel(
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    /** All accounts (active + archived) with live balances. */
    val uiState: StateFlow<AccountsUiState> = combine(
        accountRepository.getAll(),
        transactionRepository.getAll(),
        settingsRepository.currencyCode
    ) { accounts, transactions, currencyCode ->
        val withBalances = accounts.map { account ->
            AccountWithBalance(account, balanceOf(account, transactions))
        }
        AccountsUiState(
            accounts = withBalances.filter { !it.account.archived },
            archived = withBalances.filter { it.account.archived },
            totalBalance = FinanceCalculator.totalBalance(
                withBalances.filter { !it.account.archived }.map { it.balanceMinor }
            ),
            currencySymbol = Currency.fromCode(currencyCode).symbol
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountsUiState())

    private val detailAccountId = MutableStateFlow<Long?>(null)

    fun loadDetail(id: Long) {
        detailAccountId.value = id
    }

    val detailState: StateFlow<AccountDetailUiState> = detailAccountId
        .flatMapLatest { id ->
            if (id == null) {
                flowOf(AccountDetailUiState())
            } else {
                combine(
                    accountRepository.getById(id),
                    transactionRepository.getByAccount(id),
                    transactionRepository.getAll(),
                    settingsRepository.currencyCode
                ) { account, accountTx, allTx, currencyCode ->
                    if (account == null) {
                        AccountDetailUiState(loaded = true)
                    } else {
                        val income = accountTx.filter { it.type == "INCOME" }.sumOf { it.amountMinor }
                        val expense = accountTx.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor }
                        // Transfer legs for this account: out-leg has a
                        // destination, in-leg has none (see transfer()).
                        val transfersOut = accountTx.filter {
                            it.type == "TRANSFER" && it.toAccountId != null
                        }.sumOf { it.amountMinor }
                        val transfersIn = accountTx.filter {
                            it.type == "TRANSFER" && it.toAccountId == null
                        }.sumOf { it.amountMinor }
                        AccountDetailUiState(
                            account = account,
                            balanceMinor = FinanceCalculator.accountBalance(
                                opening = account.openingBalanceMinor,
                                income = income,
                                expense = expense,
                                inTransfers = transfersIn,
                                outTransfers = transfersOut
                            ),
                            totalIncome = income,
                            totalExpense = expense,
                            transfersIn = transfersIn,
                            transfersOut = transfersOut,
                            transactions = TransactionsViewModel.dedupeTransferLegs(accountTx),
                            hasTransactions = allTx.any {
                                it.accountId == id || it.toAccountId == id
                            },
                            currencySymbol = Currency.fromCode(currencyCode).symbol,
                            loaded = true
                        )
                    }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountDetailUiState())

    /** Balance of one account from one snapshot of all transactions. */
    private fun balanceOf(account: Account, transactions: List<Transaction>): Long {
        val income = transactions.filter { it.accountId == account.id && it.type == "INCOME" }
            .sumOf { it.amountMinor }
        val expense = transactions.filter { it.accountId == account.id && it.type == "EXPENSE" }
            .sumOf { it.amountMinor }
        val transfersIn = transactions.filter {
            it.accountId == account.id && it.type == "TRANSFER" && it.toAccountId == null
        }.sumOf { it.amountMinor }
        val transfersOut = transactions.filter {
            it.accountId == account.id && it.type == "TRANSFER" && it.toAccountId != null
        }.sumOf { it.amountMinor }
        return FinanceCalculator.accountBalance(
            opening = account.openingBalanceMinor,
            income = income,
            expense = expense,
            inTransfers = transfersIn,
            outTransfers = transfersOut
        )
    }

    /** Adds an account. Opening balance may be blank (= 0). */
    fun addAccount(
        name: String,
        type: String,
        openingBalanceText: String,
        colorArgb: Int,
        iconKey: String,
        onResult: (String?) -> Unit
    ) {
        if (name.isBlank()) {
            onResult("Enter an account name.")
            return
        }
        val openingMinor = if (openingBalanceText.isBlank()) {
            0L
        } else {
            parseAmountToMinorUnits(openingBalanceText) ?: run {
                onResult("Opening balance is not a valid amount.")
                return
            }
        }
        viewModelScope.launch {
            try {
                accountRepository.add(
                    Account(
                        name = name.trim(),
                        type = type,
                        openingBalanceMinor = openingMinor,
                        colorArgb = colorArgb,
                        iconKey = iconKey
                    )
                )
                onResult(null)
            } catch (e: Exception) {
                onResult("Could not add account: ${e.message ?: "unknown error"}")
            }
        }
    }

    /** Archive hides the account from pickers but keeps its full history. */
    fun setArchived(account: Account, archived: Boolean) {
        viewModelScope.launch {
            accountRepository.update(account.copy(archived = archived))
        }
    }

    /**
     * Hard-delete is only allowed when the account has no transactions at
     * all; otherwise the caller must archive instead (see the screen,
     * which explains this). Returns false when deletion was refused.
     */
    fun deleteIfEmpty(account: Account, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            // Room Flows never complete, so take only the first emission.
            val hasTransactions =
                transactionRepository.getByAccount(account.id).first().isNotEmpty()
            if (hasTransactions) {
                onResult(false, "This account has transactions, so it cannot be deleted. Archive it instead — its history is kept.")
            } else {
                accountRepository.delete(account)
                onResult(true, null)
            }
        }
    }
}
