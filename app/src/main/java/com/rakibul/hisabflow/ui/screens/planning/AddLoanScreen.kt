package com.rakibul.hisabflow.ui.screens.planning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.FilterChip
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
import com.rakibul.hisabflow.data.database.entity.Loan
import com.rakibul.hisabflow.ui.components.AmountField
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.DateField
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.LoansViewModel
import com.rakibul.hisabflow.util.parseAmountToMinorUnits

@Composable
fun AddLoanScreen(
    viewModel: LoansViewModel,
    loanId: Long?,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit
) {
    var person by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("LENT") }
    var amountText by remember { mutableStateOf("") }
    var dateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var dueDate by remember { mutableStateOf<Long?>(null) }
    var description by remember { mutableStateOf("") }
    var loadedId by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(loanId, state.lent, state.borrowed) {
        if (loanId != null && loadedId != loanId) {
            val existing = (state.lent + state.borrowed).firstOrNull { it.loan.id == loanId }?.loan
            if (existing != null) {
                loadedId = loanId
                person = existing.personName
                kind = existing.kind
                val abs = kotlin.math.abs(existing.amountMinor)
                amountText = "${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
                dateMillis = existing.dateEpochMillis
                dueDate = existing.dueDate
                description = existing.description
            }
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
                    if (loanId == null) "Add loan" else "Edit loan",
                    fontSize = 20.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = person, onValueChange = { person = it },
                    label = { Text("Person name") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = kind == "LENT", onClick = { kind = "LENT" }, label = { Text("I lent money") })
                    FilterChip(selected = kind == "BORROWED", onClick = { kind = "BORROWED" }, label = { Text("I borrowed money") })
                }
                Spacer(Modifier.height(8.dp))
                AmountField(amountText, onValueChange = { amountText = it }, label = "Amount", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                DateField("Date", dateMillis, onChange = { dateMillis = it }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                if (dueDate != null) {
                    DateField("Due date", dueDate!!, onChange = { dueDate = it }, modifier = Modifier.fillMaxWidth())
                } else {
                    AppButton("Set a due date (optional)") { dueDate = System.currentTimeMillis() }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description, onValueChange = { description = it },
                    label = { Text("Description (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Loans are kept separate — they are never counted as income or expense.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
        }
        item {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            AppButton(if (loanId == null) "Save loan" else "Save changes") {
                val amount = parseAmountToMinorUnits(amountText)
                when {
                    person.isBlank() -> error = "Enter the person's name."
                    amount == null -> error = "Enter a valid amount greater than zero."
                    else -> viewModel.saveLoan(
                        Loan(
                            id = loanId ?: 0L,
                            personName = person.trim(),
                            kind = kind,
                            amountMinor = amount,
                            dateEpochMillis = dateMillis,
                            dueDate = dueDate,
                            description = description.trim()
                        ),
                        onDone = onSaved
                    )
                }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
    }
}
