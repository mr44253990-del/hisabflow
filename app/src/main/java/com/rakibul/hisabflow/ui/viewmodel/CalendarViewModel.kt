package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.FinancialNote
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.repository.NoteRepository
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar

data class DayFlags(val hasIncome: Boolean = false, val hasExpense: Boolean = false, val hasNote: Boolean = false)

data class CalendarUiState(
    val monthLabel: String = "",
    val dayFlags: Map<Long, DayFlags> = emptyMap(),
    val selectedDayLabel: String = "",
    val dayIncome: Long = 0L,
    val dayExpense: Long = 0L,
    val dayNet: Long = 0L,
    val dayTransactions: List<Transaction> = emptyList(),
    val dayNotes: List<FinancialNote> = emptyList(),
    val currencySymbol: String = "৳",
    /** Days of the visible month grid (null = blank cell before the 1st). */
    val gridDays: List<Long?> = emptyList(),
    val daysInMonth: Int = 30
)

class CalendarViewModel(
    transactionRepository: TransactionRepository,
    noteRepository: NoteRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val now = System.currentTimeMillis()
    val selectedMonth = MutableStateFlow(DateUtils.startOfMonth(now))
    val selectedDay = MutableStateFlow(DateUtils.startOfDay(now))

    fun setMonth(millis: Long) { selectedMonth.value = DateUtils.startOfMonth(millis) }
    fun setDay(millis: Long) { selectedDay.value = DateUtils.startOfDay(millis) }

    private val monthTx: Flow<List<Transaction>> = selectedMonth.flatMapLatest { month ->
        transactionRepository.getByDateRange(DateUtils.startOfMonth(month), DateUtils.endOfMonth(month))
    }
    private val monthNotes: Flow<List<FinancialNote>> = selectedMonth.flatMapLatest { month ->
        noteRepository.getByDateRange(DateUtils.startOfMonth(month), DateUtils.endOfMonth(month))
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        monthTx, monthNotes, selectedMonth, selectedDay, settingsRepository.currencyCode
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val txList = values[0] as List<Transaction>
        val notes = values[1] as List<FinancialNote>
        val month = values[2] as Long
        val day = values[3] as Long
        val currencyCode = values[4] as String

        val flags = mutableMapOf<Long, DayFlags>()
        txList.forEach { tx ->
            val d = DateUtils.startOfDay(tx.dateEpochMillis)
            val prev = flags[d] ?: DayFlags()
            flags[d] = when (tx.type) {
                "INCOME" -> prev.copy(hasIncome = true)
                "EXPENSE" -> prev.copy(hasExpense = true)
                else -> prev
            }
        }
        notes.forEach { note ->
            val d = DateUtils.startOfDay(note.dateEpochMillis)
            flags[d] = (flags[d] ?: DayFlags()).copy(hasNote = true)
        }

        val dayTx = txList.filter { DateUtils.startOfDay(it.dateEpochMillis) == day }
        val dayIncome = dayTx.filter { it.type == "INCOME" }.sumOf { it.amountMinor }
        val dayExpense = dayTx.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor }
        val dayNotes = notes.filter { DateUtils.startOfDay(it.dateEpochMillis) == day }

        val cal = Calendar.getInstance().apply { timeInMillis = month }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstWeekday = Calendar.getInstance().apply {
            timeInMillis = month
            set(Calendar.DAY_OF_MONTH, 1)
        }.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sunday
        val grid = mutableListOf<Long?>()
        repeat(firstWeekday) { grid.add(null) }
        for (d in 1..daysInMonth) {
            grid.add(Calendar.getInstance().apply {
                timeInMillis = month
                set(Calendar.DAY_OF_MONTH, d)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis)
        }

        CalendarUiState(
            monthLabel = com.rakibul.hisabflow.ui.components.formatMonthYear(month),
            dayFlags = flags,
            selectedDayLabel = com.rakibul.hisabflow.ui.components.formatDate(day),
            dayIncome = dayIncome,
            dayExpense = dayExpense,
            dayNet = FinanceCalculator.netSavings(dayIncome, dayExpense),
            dayTransactions = dayTx,
            dayNotes = dayNotes,
            currencySymbol = Currency.fromCode(currencyCode).symbol,
            gridDays = grid,
            daysInMonth = daysInMonth
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState())
}
