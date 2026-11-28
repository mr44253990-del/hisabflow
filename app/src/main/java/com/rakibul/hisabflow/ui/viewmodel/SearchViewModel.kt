package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.Category
import com.rakibul.hisabflow.data.database.entity.FinancialNote
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.NoteRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.util.Currency
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchResults(
    val transactions: List<Transaction> = emptyList(),
    val notes: List<FinancialNote> = emptyList(),
    val categories: List<Category> = emptyList(),
    val accounts: List<Account> = emptyList()
) {
    val isEmpty: Boolean
        get() = transactions.isEmpty() && notes.isEmpty() &&
            categories.isEmpty() && accounts.isEmpty()
    val totalCount: Int
        get() = transactions.size + notes.size + categories.size + accounts.size
}

/** Global search across transactions, notes, categories and accounts. */
class SearchViewModel(
    transactionRepository: TransactionRepository,
    noteRepository: NoteRepository,
    categoryRepository: CategoryRepository,
    accountRepository: AccountRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    val recentSearches: StateFlow<List<String>> = settingsRepository.recentSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currencySymbol: StateFlow<String> = settingsRepository.currencyCode
        .map { Currency.fromCode(it).symbol }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "৳")

    val results: StateFlow<SearchResults> = combine(
        _query,
        transactionRepository.getAll(),
        noteRepository.getAll(),
        categoryRepository.getAll(),
        accountRepository.getAll()
    ) { q, transactions, notes, categories, accounts ->
        val needle = q.trim().lowercase()
        if (needle.isEmpty()) return@combine SearchResults()
        SearchResults(
            transactions = transactions.filter { tx ->
                tx.title.lowercase().contains(needle) ||
                    tx.description.lowercase().contains(needle) ||
                    tx.merchant.lowercase().contains(needle) ||
                    tx.reference.lowercase().contains(needle)
            },
            notes = notes.filter { note ->
                note.title.lowercase().contains(needle) ||
                    note.body.lowercase().contains(needle) ||
                    note.tagsCsv.lowercase().contains(needle)
            },
            categories = categories.filter { it.name.lowercase().contains(needle) },
            accounts = accounts.filter { it.name.lowercase().contains(needle) }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults())

    fun onQueryChange(value: String) {
        _query.value = value
    }

    /** Called when the user submits a search (keyboard search action). */
    fun submitSearch() {
        viewModelScope.launch {
            settingsRepository.addRecentSearch(_query.value)
        }
    }

    fun useRecentSearch(value: String) {
        _query.value = value
    }

    fun clearRecentSearches() {
        viewModelScope.launch { settingsRepository.clearRecentSearches() }
    }
}
