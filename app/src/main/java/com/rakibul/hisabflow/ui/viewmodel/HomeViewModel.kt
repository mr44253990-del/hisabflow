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
import com.rakibul.hisabflow.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val totalBalance: Long = 0L,
    val monthIncome: Long = 0L,
    val monthExpense: Long = 0L,
    val todayExpense: Long = 0L,
    val savingsRate: Double = 0.0,
    val recentTransactions: List<Transaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val currencySymbol: String = "৳",
    val hasData: Boolean = false,
    /** Dashboard sections the user chose to show (Settings screen). */
    val visibleSections: Set<String> = setOf("monthSummary", "accounts", "recent")
)

class HomeViewModel(
    transactionRepository: TransactionRepository,
    accountRepository: AccountRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val now = System.currentTimeMillis()
    private val monthStart = DateUtils.startOfMonth(now)
    private val monthEnd = DateUtils.endOfMonth(now)
    private val dayStart = DateUtils.startOfDay(now)
    private val dayEnd = DateUtils.endOfDay(now)

    private val monthIncome: Flow<Long> =
        transactionRepository.sumByTypeAndRange("INCOME", monthStart, monthEnd)
    private val monthExpense: Flow<Long> =
        transactionRepository.sumByTypeAndRange("EXPENSE", monthStart, monthEnd)
    private val totalIncome: Flow<Long> =
        transactionRepository.sumByTypeAndRange("INCOME", 0L, Long.MAX_VALUE)
    private val totalExpense: Flow<Long> =
        transactionRepository.sumByTypeAndRange("EXPENSE", 0L, Long.MAX_VALUE)
    private val todayExpense: Flow<Long> =
        transactionRepository.sumByTypeAndRange("EXPENSE", dayStart, dayEnd)
    private val recent: Flow<List<Transaction>> =
        transactionRepository.getAll().map { it.take(10) }
    private val accounts: Flow<List<Account>> = accountRepository.getActive()

    private data class MoneyTotals(
        val monthIncome: Long,
        val monthExpense: Long,
        val totalIncome: Long,
        val totalExpense: Long,
        val todayExpense: Long
    )

    private val moneyTotals: Flow<MoneyTotals> = combine(
        monthIncome, monthExpense, totalIncome, totalExpense, todayExpense
    ) { income, expense, allIncome, allExpense, today ->
        MoneyTotals(income, expense, allIncome, allExpense, today)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        moneyTotals,
        recent,
        accounts,
        settingsRepository.currencyCode,
        settingsRepository.appSettings
    ) { totals, recentList, accountList, currencyCode, appSettings ->
        // Total balance = sum of opening balances + all-time income - expense.
        // Transfer legs net to zero across accounts, so they are excluded here.
        val opening = accountList.sumOf { it.openingBalanceMinor }
        val total = FinanceCalculator.accountBalance(
            opening = opening,
            income = totals.totalIncome,
            expense = totals.totalExpense,
            inTransfers = 0L,
            outTransfers = 0L
        )
        HomeUiState(
            totalBalance = total,
            monthIncome = totals.monthIncome,
            monthExpense = totals.monthExpense,
            todayExpense = totals.todayExpense,
            savingsRate = FinanceCalculator.savingsRate(totals.monthIncome, totals.monthExpense),
            recentTransactions = recentList,
            accounts = accountList,
            currencySymbol = Currency.fromCode(currencyCode).symbol,
            hasData = recentList.isNotEmpty() || accountList.any { it.openingBalanceMinor != 0L },
            visibleSections = dashboardSectionsFromCsv(
                appSettings?.dashboardSectionsCsv ?: ""
            )
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}
