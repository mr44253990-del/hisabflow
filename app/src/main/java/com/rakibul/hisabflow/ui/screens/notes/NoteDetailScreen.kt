package com.rakibul.hisabflow.ui.screens.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.ConfirmDialog
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.formatDateTime
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.NotesViewModel
import com.rakibul.hisabflow.util.formatMoney

@Composable
fun NoteDetailScreen(
    viewModel: NotesViewModel,
    noteId: Long,
    currencySymbol: String,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit
) {
    val note by viewModel.noteById(noteId).collectAsState(initial = null)
    var showDelete by remember { mutableStateOf(false) }

    if (showDelete && note != null) {
        ConfirmDialog(
            title = "Delete note?",
            message = "This note will be permanently deleted.",
            confirmText = "Delete",
            onConfirm = { viewModel.delete(note!!); showDelete = false; onBack() },
            onDismiss = { showDelete = false }
        )
    }

    WaveBackground {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                Row {
                    IconButton(onClick = { note?.let { viewModel.togglePin(it) } }) {
                        Icon(Icons.Filled.PushPin, contentDescription = "Pin", tint = if (note?.pinned == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                    IconButton(onClick = { note?.let { viewModel.toggleFavorite(it) } }) {
                        Icon(
                            if (note?.favorite == true) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = "Favourite"
                        )
                    }
                    IconButton(onClick = { onEdit(noteId) }) { Icon(Icons.Filled.Edit, contentDescription = "Edit note") }
                    IconButton(onClick = { showDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete note") }
                }
            }
        }
        val current = note
        if (current == null) {
            item { EmptyState("Note not found", "This note may have been deleted.") }
        } else {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(current.title.ifBlank { "Untitled note" }, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(formatDateTime(current.dateEpochMillis), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    Spacer(Modifier.height(12.dp))
                    Text(current.body, fontSize = 15.sp)
                    if (current.category.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Category: ${current.category}", fontSize = 14.sp)
                    }
                    if (current.tagsCsv.isNotBlank()) {
                        Text("Tags: ${current.tagsCsv}", fontSize = 14.sp)
                    }
                    if (current.amountMinor != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Amount (reference only): ${formatMoney(current.amountMinor, currencySymbol)}",
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "This amount is only written on the note — it never changed any balance.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(if (current.pinned) "Pinned" else "Not pinned", fontSize = 14.sp)
                            Text(if (current.favorite) "Favourite" else "Not a favourite", fontSize = 14.sp)
                            Text(if (current.archived) "Archived" else "Active", fontSize = 14.sp)
                        }
                        IconButton(onClick = {
                            if (current.archived) viewModel.unarchive(current) else viewModel.archive(current)
                        }) {
                            Icon(
                                if (current.archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                contentDescription = if (current.archived) "Unarchive" else "Archive"
                            )
                        }
                    }
                }
                Spacer(Modifier.height(80.dp))
            }
        }
    }
    }
}
