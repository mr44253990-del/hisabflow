package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Reminder
import com.rakibul.hisabflow.data.repository.ReminderRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.util.Currency
import com.rakibul.hisabflow.util.ReminderUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ReminderFilter { ALL, PENDING, DONE }

data class ReminderRow(
    val reminder: Reminder,
    /** Next occurrence from the repeat rule; null when it will not occur again. */
    val nextOccurrenceMillis: Long?
)

data class RemindersUiState(
    val rows: List<ReminderRow> = emptyList(),
    val currencySymbol: String = "৳",
    val filter: ReminderFilter = ReminderFilter.ALL
)

class RemindersViewModel(
    private val reminderRepository: ReminderRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val filter = MutableStateFlow(ReminderFilter.ALL)
    fun setFilter(value: ReminderFilter) { filter.value = value }

    val uiState: StateFlow<RemindersUiState> = combine(
        reminderRepository.getAll(), filter, settingsRepository.currencyCode
    ) { reminders, currentFilter, currencyCode ->
        val now = System.currentTimeMillis()
        val filtered = reminders.filter {
            when (currentFilter) {
                ReminderFilter.ALL -> true
                ReminderFilter.PENDING -> !it.done
                ReminderFilter.DONE -> it.done
            }
        }
        RemindersUiState(
            rows = filtered.map { reminder ->
                ReminderRow(
                    reminder = reminder,
                    nextOccurrenceMillis = ReminderUtils.nextOccurrence(
                        reminder.dateEpochMillis, reminder.repeat, reminder.done, now
                    )
                )
            },
            currencySymbol = Currency.fromCode(currencyCode).symbol,
            filter = currentFilter
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RemindersUiState())

    fun saveReminder(reminder: Reminder, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            if (reminder.id == 0L) reminderRepository.add(reminder) else reminderRepository.update(reminder)
            onDone()
        }
    }

    fun toggleDone(reminder: Reminder) {
        viewModelScope.launch { reminderRepository.update(reminder.copy(done = !reminder.done)) }
    }

    fun deleteReminder(reminder: Reminder) = viewModelScope.launch { reminderRepository.delete(reminder) }
}
