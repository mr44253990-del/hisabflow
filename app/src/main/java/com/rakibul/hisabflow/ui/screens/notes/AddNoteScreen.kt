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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.FinancialNote
import com.rakibul.hisabflow.ui.components.AmountField
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.ColorPickerRow
import com.rakibul.hisabflow.ui.components.DateField
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.parseOptionalAmount
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.NotesViewModel

/**
 * Add a new note, or edit an existing one when [noteId] is given.
 * A note's optional amount NEVER changes any balance — it is only a
 * reference figure written on the note. This is stated on the screen.
 */
@Composable
fun AddNoteScreen(
    viewModel: NotesViewModel,
    noteId: Long?,
    prefillDateMillis: Long? = null,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val existing by if (noteId != null) viewModel.noteById(noteId).collectAsState(initial = null)
    else remember { mutableStateOf<FinancialNote?>(null) }
    val notesState by viewModel.uiState.collectAsState()
    val accounts = notesState.accounts

    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var dateMillis by remember { mutableStateOf(prefillDateMillis ?: System.currentTimeMillis()) }
    var category by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var accountId by remember { mutableStateOf<Long?>(null) }
    var colorArgb by remember { mutableStateOf(0xFF7C5CFF.toInt()) }
    var loadedId by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(existing) {
        val note = existing
        if (note != null && loadedId != note.id) {
            loadedId = note.id
            title = note.title
            body = note.body
            dateMillis = note.dateEpochMillis
            category = note.category
            tags = note.tagsCsv
            amountText = note.amountMinor?.let {
                // Plain "1234.56" (no grouping commas) so it parses back cleanly.
                val abs = kotlin.math.abs(it)
                "${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
            } ?: ""
            accountId = note.accountId
            colorArgb = note.colorArgb
        }
    }

    WaveBackground {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Row {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                Text(
                    if (noteId == null) "Add note" else "Edit note",
                    fontSize = 20.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = body, onValueChange = { body = it },
                    label = { Text("Note") }, modifier = Modifier.fillMaxWidth(), minLines = 5
                )
                Spacer(Modifier.height(8.dp))
                DateField("Date", dateMillis, onChange = { dateMillis = it }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = category, onValueChange = { category = it },
                    label = { Text("Category (e.g. Rent, Salary)") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = tags, onValueChange = { tags = it },
                    label = { Text("Tags, comma-separated") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Text("Colour", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                ColorPickerRow(colorArgb, onSelect = { colorArgb = it })
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Optional amount", fontWeight = FontWeight.SemiBold)
                Text(
                    "An amount on a note is only a reference — it never changes any account balance.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
                Spacer(Modifier.height(8.dp))
                AmountField(amountText, onValueChange = { amountText = it }, label = "Amount (optional)", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "Linked account (optional)",
                    options = listOf<Account?>(null) + accounts,
                    selected = accounts.firstOrNull { it.id == accountId },
                    onSelected = { accountId = it?.id },
                    labelOf = { it?.name ?: "No account" },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            AppButton(if (noteId == null) "Save note" else "Save changes") {
                if (title.isBlank() && body.isBlank()) {
                    error = "Write a title or some text for the note."
                    return@AppButton
                }
                val amount = parseOptionalAmount(amountText)
                if (amountText.isNotBlank() && amount == null) {
                    error = "Enter a valid amount (e.g. 500 or 500.50), or leave it blank."
                    return@AppButton
                }
                viewModel.save(
                    FinancialNote(
                        id = noteId ?: 0L,
                        title = title.trim(),
                        body = body.trim(),
                        dateEpochMillis = dateMillis,
                        category = category.trim(),
                        tagsCsv = tags.trim(),
                        amountMinor = amount,
                        accountId = accountId,
                        pinned = existing?.pinned ?: false,
                        favorite = existing?.favorite ?: false,
                        colorArgb = colorArgb,
                        archived = existing?.archived ?: false,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis()
                    ),
                    onDone = onSaved
                )
            }
            Spacer(Modifier.height(80.dp))
        }
    }
    }
}
