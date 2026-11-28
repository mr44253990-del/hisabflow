package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.DebtPayment
import com.rakibul.hisabflow.data.database.entity.Loan
import com.rakibul.hisabflow.data.repository.LoanRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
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

data class LoanRow(
    val loan: Loan,
    val paidMinor: Long,
    val remainingMinor: Long,
    val isSettled: Boolean,
    val isOverdue: Boolean
)

data class LoansUiState(
    val lent: List<LoanRow> = emptyList(),
    val borrowed: List<LoanRow> = emptyList(),
    val currencySymbol: String = "৳",
    val totalLentRemaining: Long = 0L,
    val totalBorrowedRemaining: Long = 0L,
    val paymentError: String? = null
)

class LoansViewModel(
    private val loanRepository: LoanRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val paymentError = MutableStateFlow<String?>(null)
    fun clearPaymentError() { paymentError.value = null }

    private val loans: Flow<List<Loan>> = loanRepository.getAll()

    /** Loans are kept separate from Transactions: loan money is NEVER counted as income/expense. */
    private val rows: Flow<List<LoanRow>> = loans.flatMapLatest { loanList ->
        if (loanList.isEmpty()) {
            kotlinx.coroutines.flow.flowOf(emptyList())
        } else {
            combine(loanList.map { loanRepository.sumPayments(it.id) }) { sums ->
                val todayStart = com.rakibul.hisabflow.util.DateUtils.startOfDay(System.currentTimeMillis())
                loanList.mapIndexed { index, loan ->
                    val paid = sums[index]
                    val remaining = FinanceCalculator.netSavings(loan.amountMinor, paid)
                    LoanRow(
                        loan = loan,
                        paidMinor = paid,
                        remainingMinor = remaining,
                        isSettled = remaining <= 0L,
                        isOverdue = remaining > 0L && loan.dueDate != null && loan.dueDate < todayStart
                    )
                }
            }
        }
    }

    val uiState: StateFlow<LoansUiState> = combine(rows, paymentError, settingsRepository.currencyCode) { rowList, err, currencyCode ->
        LoansUiState(
            lent = rowList.filter { it.loan.kind == "LENT" },
            borrowed = rowList.filter { it.loan.kind == "BORROWED" },
            currencySymbol = Currency.fromCode(currencyCode).symbol,
            totalLentRemaining = rowList.filter { it.loan.kind == "LENT" }.sumOf { it.remainingMinor },
            totalBorrowedRemaining = rowList.filter { it.loan.kind == "BORROWED" }.sumOf { it.remainingMinor },
            paymentError = err
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoansUiState())

    fun saveLoan(loan: Loan, onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            if (!FinanceCalculator.isValidAmount(loan.amountMinor)) return@launch
            val id = if (loan.id == 0L) loanRepository.addLoan(loan) else {
                loanRepository.updateLoan(loan); loan.id
            }
            onDone(id)
        }
    }

    fun deleteLoan(loan: Loan) = viewModelScope.launch { loanRepository.deleteLoan(loan) }

    /** Records a partial payment. The amount must be positive and not exceed the remaining balance. */
    fun addPayment(loan: Loan, amountMinor: Long, dateMillis: Long, note: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val paid = loanRepository.sumPayments(loan.id).first()
            val remaining = FinanceCalculator.netSavings(loan.amountMinor, paid)
            when {
                !FinanceCalculator.isValidAmount(amountMinor) -> paymentError.value = "Enter an amount greater than zero."
                amountMinor > remaining -> paymentError.value = "Payment is more than the remaining ${remaining}."
                else -> {
                    loanRepository.addPayment(
                        DebtPayment(loanId = loan.id, amountMinor = amountMinor, dateEpochMillis = dateMillis, note = note)
                    )
                    onDone()
                }
            }
        }
    }
}
