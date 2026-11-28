package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.FinancialNote
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.NoteRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.util.Currency
import com.rakibul.hisabflow.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class NotesViewMode { LIST, GRID }
enum class NotesDateFilter { ALL, WEEK, MONTH }

data class NotesUiState(
    val notes: List<FinancialNote> = emptyList(),
    val categories: List<String> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val currencySymbol: String = "৳",
    val query: String = "",
    val categoryFilter: String = "",
    val dateFilter: NotesDateFilter = NotesDateFilter.ALL,
    val viewMode: NotesViewMode = NotesViewMode.LIST,
    val showArchived: Boolean = false
)

class NotesViewModel(
    private val noteRepository: NoteRepository,
    accountRepository: AccountRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val categoryFilter = MutableStateFlow("")
    private val dateFilter = MutableStateFlow(NotesDateFilter.ALL)
    private val viewMode = MutableStateFlow(NotesViewMode.LIST)
    private val showArchived = MutableStateFlow(false)

    fun setQuery(value: String) { query.value = value }
    fun setCategoryFilter(value: String) { categoryFilter.value = value }
    fun setDateFilter(value: NotesDateFilter) { dateFilter.value = value }
    fun toggleViewMode() {
        viewMode.value = if (viewMode.value == NotesViewMode.LIST) NotesViewMode.GRID else NotesViewMode.LIST
    }
    fun setShowArchived(value: Boolean) { showArchived.value = value }

    private val baseNotes: Flow<List<FinancialNote>> = combine(query, showArchived) { q, archived -> q to archived }
        .flatMapLatest { (q, archived) ->
            when {
                archived -> noteRepository.getArchived()
                q.isBlank() -> noteRepository.getAll()
                else -> noteRepository.search(q.trim())
            }
        }

    val uiState: StateFlow<NotesUiState> = combine(
        baseNotes, query, categoryFilter, dateFilter, viewMode, showArchived,
        accountRepository.getActive(), settingsRepository.currencyCode
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val all = values[0] as List<FinancialNote>
        val q = values[1] as String
        val cat = values[2] as String
        val dateF = values[3] as NotesDateFilter
        val mode = values[4] as NotesViewMode
        val archived = values[5] as Boolean
        val accs = values[6] as List<Account>
        val currencyCode = values[7] as String
        val now = System.currentTimeMillis()
        val filtered = all.filter { note ->
            (cat.isBlank() || note.category == cat) &&
                when (dateF) {
                    NotesDateFilter.ALL -> true
                    NotesDateFilter.WEEK -> note.dateEpochMillis >= now - 7 * 86_400_000L
                    NotesDateFilter.MONTH -> note.dateEpochMillis >= DateUtils.startOfMonth(now)
                }
        }
        NotesUiState(
            notes = filtered,
            categories = all.map { it.category }.filter { it.isNotBlank() }.distinct().sorted(),
            accounts = accs,
            currencySymbol = Currency.fromCode(currencyCode).symbol,
            query = q,
            categoryFilter = cat,
            dateFilter = dateF,
            viewMode = mode,
            showArchived = archived
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    fun noteById(id: Long): Flow<FinancialNote?> = noteRepository.getById(id)

    fun save(note: FinancialNote, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            if (note.id == 0L) noteRepository.add(note) else noteRepository.update(note)
            onDone()
        }
    }

    fun delete(note: FinancialNote) = viewModelScope.launch { noteRepository.delete(note) }
    fun togglePin(note: FinancialNote) = viewModelScope.launch { noteRepository.update(note.copy(pinned = !note.pinned)) }
    fun toggleFavorite(note: FinancialNote) = viewModelScope.launch { noteRepository.update(note.copy(favorite = !note.favorite)) }
    fun archive(note: FinancialNote) = viewModelScope.launch { noteRepository.archive(note.id) }
    fun unarchive(note: FinancialNote) = viewModelScope.launch { noteRepository.unarchive(note.id) }
}
