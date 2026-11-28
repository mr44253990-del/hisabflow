package com.rakibul.hisabflow.ui.screens.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.data.database.entity.FinancialNote
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.formatDate
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.NotesDateFilter
import com.rakibul.hisabflow.ui.viewmodel.NotesViewMode
import com.rakibul.hisabflow.ui.viewmodel.NotesViewModel
import com.rakibul.hisabflow.util.formatMoney

@Composable
fun NotesScreen(
    viewModel: NotesViewModel,
    onNoteClick: (Long) -> Unit,
    onAddNote: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    WaveBackground {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Notes", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Row {
                IconButton(onClick = { viewModel.toggleViewMode() }) {
                    Icon(
                        if (state.viewMode == NotesViewMode.LIST) Icons.Filled.GridView else Icons.Filled.List,
                        contentDescription = "Toggle list/grid view"
                    )
                }
                FloatingActionButton(onClick = onAddNote) {
                    Icon(Icons.Filled.Add, contentDescription = "Add note")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = state.query,
            onValueChange = { viewModel.setQuery(it) },
            label = { Text("Search notes") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            FilterChip(selected = state.dateFilter == NotesDateFilter.ALL, onClick = { viewModel.setDateFilter(NotesDateFilter.ALL) }, label = { Text("All") })
            FilterChip(selected = state.dateFilter == NotesDateFilter.WEEK, onClick = { viewModel.setDateFilter(NotesDateFilter.WEEK) }, label = { Text("This week") })
            FilterChip(selected = state.dateFilter == NotesDateFilter.MONTH, onClick = { viewModel.setDateFilter(NotesDateFilter.MONTH) }, label = { Text("This month") })
            FilterChip(selected = state.showArchived, onClick = { viewModel.setShowArchived(!state.showArchived) }, label = { Text("Archived") })
        }
        if (state.categories.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            DropdownField(
                label = "Category",
                options = listOf("") + state.categories,
                selected = state.categoryFilter,
                onSelected = { viewModel.setCategoryFilter(it) },
                labelOf = { if (it.isBlank()) "All categories" else it },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))
        if (state.notes.isEmpty()) {
            EmptyState(
                if (state.showArchived) "No archived notes" else "No notes yet",
                "Tap + to write your first financial note."
            )
        } else if (state.viewMode == NotesViewMode.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.notes) { note ->
                    NoteCard(note, state.currencySymbol, viewModel, onNoteClick)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.notes) { note ->
                    NoteCard(note, state.currencySymbol, viewModel, onNoteClick)
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }
    }
}

@Composable
private fun NoteCard(
    note: FinancialNote,
    currencySymbol: String,
    viewModel: NotesViewModel,
    onNoteClick: (Long) -> Unit
) {
    GlassCard(
        Modifier.fillMaxWidth().clickable { onNoteClick(note.id) }
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                note.title.ifBlank { "Untitled note" },
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (note.pinned) Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = MaterialTheme.colorScheme.primary)
            IconButton(onClick = { viewModel.toggleFavorite(note) }) {
                Icon(
                    if (note.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = if (note.favorite) "Unfavourite" else "Favourite",
                    tint = if (note.favorite) Color(0xFFF9A825) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
        if (note.body.isNotBlank()) {
            Text(note.body.take(120), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDate(note.dateEpochMillis), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            if (note.amountMinor != null) {
                Text(formatMoney(note.amountMinor, currencySymbol), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (note.category.isNotBlank() || note.tagsCsv.isNotBlank()) {
            Text(
                listOf(note.category, note.tagsCsv).filter { it.isNotBlank() }.joinToString(" • "),
                fontSize = 12.sp,
                color = Color(note.colorArgb)
            )
        }
    }
}
