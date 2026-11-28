package com.rakibul.hisabflow.ui.screens.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.SearchViewModel
import com.rakibul.hisabflow.util.formatMoney

/**
 * Global search: live-filtered results grouped by type. Tapping a result
 * navigates to its detail screen (categories open the Categories list).
 */
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onTransactionClick: (Long) -> Unit,
    onNoteClick: (Long) -> Unit,
    onAccountClick: (Long) -> Unit,
    onCategoryClick: () -> Unit
) {
    val query by viewModel.query.collectAsState()
    val results by viewModel.results.collectAsState()
    val recent by viewModel.recentSearches.collectAsState()
    val symbol by viewModel.currencySymbol.collectAsState()

    WaveBackground {
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Search", onBack)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = viewModel::onQueryChange,
                    label = { Text("Search transactions, notes, categories, accounts") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onQueryChange("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.submitSearch() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (query.isBlank()) {
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SectionHeader("Recent searches")
                        if (recent.isNotEmpty()) {
                            TextButton(onClick = viewModel::clearRecentSearches) {
                                Text("Clear all")
                            }
                        }
                    }
                }
                if (recent.isEmpty()) {
                    item {
                        EmptyState(
                            "Search everything",
                            "Type to search transactions, notes, categories and accounts. " +
                                "Your last 10 searches appear here."
                        )
                    }
                } else {
                    items(recent) { term ->
                        AssistChip(
                            onClick = { viewModel.useRecentSearch(term) },
                            label = { Text(term) },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null)
                            }
                        )
                    }
                }
            } else if (results.isEmpty) {
                item {
                    EmptyState(
                        "No results",
                        "Nothing matched \"$query\". Try a different word."
                    )
                }
            } else {
                item {
                    Text(
                        "${results.totalCount} result(s) for \"$query\"",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                    Spacer(Modifier.height(4.dp))
                }
                if (results.transactions.isNotEmpty()) {
                    item { SectionHeader("Transactions (${results.transactions.size})") }
                    items(results.transactions) { tx ->
                        GlassCard(
                            Modifier.fillMaxWidth().clickable { onTransactionClick(tx.id) }
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(tx.title, fontWeight = FontWeight.SemiBold)
                                Text(
                                    formatMoney(tx.amountMinor, symbol),
                                    color = if (tx.type == "EXPENSE")
                                        MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                tx.type, fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
                if (results.notes.isNotEmpty()) {
                    item { SectionHeader("Notes (${results.notes.size})") }
                    items(results.notes) { note ->
                        GlassCard(
                            Modifier.fillMaxWidth().clickable { onNoteClick(note.id) }
                        ) {
                            Text(note.title, fontWeight = FontWeight.SemiBold)
                            if (note.body.isNotBlank()) {
                                Text(
                                    note.body.take(120), fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
                if (results.categories.isNotEmpty()) {
                    item { SectionHeader("Categories (${results.categories.size})") }
                    items(results.categories) { category ->
                        GlassCard(
                            Modifier.fillMaxWidth().clickable { onCategoryClick() }
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(category.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    category.type, fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
                if (results.accounts.isNotEmpty()) {
                    item { SectionHeader("Accounts (${results.accounts.size})") }
                    items(results.accounts) { account ->
                        GlassCard(
                            Modifier.fillMaxWidth().clickable { onAccountClick(account.id) }
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(account.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    account.type, fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
    }
}
