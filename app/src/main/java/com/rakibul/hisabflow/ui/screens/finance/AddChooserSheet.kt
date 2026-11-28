package com.rakibul.hisabflow.ui.screens.finance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.viewmodel.TransactionFormViewModel
import com.rakibul.hisabflow.util.parseAmountToMinorUnits

/**
 * Glass bottom sheet opened by the centre Add button: Add Income,
 * Add Expense, Transfer Money, Add Note, and Quick Entry — a fast expense
 * with just amount + title + category (today/now, default account).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddChooserSheet(
    formViewModel: TransactionFormViewModel,
    onDismiss: () -> Unit,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onTransfer: () -> Unit,
    onAddNote: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showQuickEntry by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Add", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            ChooserRow(
                icon = Icons.Filled.ArrowDownward,
                title = "Add Income",
                subtitle = "Salary, business, gift…",
                onClick = { onDismiss(); onAddIncome() }
            )
            ChooserRow(
                icon = Icons.Filled.ArrowUpward,
                title = "Add Expense",
                subtitle = "Food, shopping, transport…",
                onClick = { onDismiss(); onAddExpense() }
            )
            ChooserRow(
                icon = Icons.Filled.SwapHoriz,
                title = "Transfer Money",
                subtitle = "Move money between accounts",
                onClick = { onDismiss(); onTransfer() }
            )
            ChooserRow(
                icon = Icons.Filled.Note,
                title = "Add Note",
                subtitle = "A financial note",
                onClick = { onDismiss(); onAddNote() }
            )
            ChooserRow(
                icon = Icons.Filled.Bolt,
                title = "Quick Entry",
                subtitle = "Fast expense — amount, title, category only",
                onClick = { showQuickEntry = !showQuickEntry }
            )
            if (showQuickEntry) {
                Spacer(Modifier.height(8.dp))
                QuickEntryForm(
                    viewModel = formViewModel,
                    onSaved = onDismiss
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ChooserRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    GlassCard(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { onClick() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Column(Modifier.padding(start = 12.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(
                    subtitle,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
        }
    }
}

/** Fast expense: amount + title + category; defaults today/now + default account. */
@Composable
private fun QuickEntryForm(
    viewModel: TransactionFormViewModel,
    onSaved: () -> Unit
) {
    val expenseCategories by viewModel.expenseCategories.collectAsState()
    var amountText by remember { mutableStateOf("") }
    var titleText by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Quick Entry", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text("Amount") },
            singleLine = true,
            isError = amountText.isNotBlank() && parseAmountToMinorUnits(amountText) == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = titleText,
            onValueChange = { titleText = it },
            label = { Text("Title, e.g. Lunch") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        CategoryDropdown(
            categories = expenseCategories,
            selectedId = categoryId,
            onSelect = { categoryId = it },
            type = "EXPENSE",
            onCategoryCreated = { categoryId = it },
            onCreateCategory = { name, iconKey, colorArgb, onResult ->
                viewModel.createCategory(name, "EXPENSE", iconKey, colorArgb, onResult)
            }
        )
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
        }
        Spacer(Modifier.height(12.dp))
        AppButton(
            text = "Save Expense",
            onClick = {
                if (saving) return@AppButton
                saving = true
                viewModel.saveQuickExpense(amountText, titleText, categoryId) { resultError ->
                    saving = false
                    if (resultError == null) onSaved() else error = resultError
                }
            }
        )
    }
}
