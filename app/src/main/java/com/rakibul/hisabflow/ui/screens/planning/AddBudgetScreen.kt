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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.rakibul.hisabflow.data.database.entity.Budget
import com.rakibul.hisabflow.ui.components.AmountField
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.MonthPickerRow
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.BudgetsViewModel
import com.rakibul.hisabflow.util.DateUtils
import com.rakibul.hisabflow.util.parseAmountToMinorUnits
import java.util.Calendar

/**
 * Add a budget, or edit one when [budgetId] is given.
 * Saving a budget for a category+month that already exists UPDATES the
 * existing budget (upsert in BudgetRepository) instead of duplicating it.
 */
@Composable
fun AddBudgetScreen(
    viewModel: BudgetsViewModel,
    budgetId: Long?,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var monthMillis by remember { mutableStateOf(DateUtils.startOfMonth(System.currentTimeMillis())) }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var amountText by remember { mutableStateOf("") }
    var loadedId by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(budgetId) {
        if (budgetId != null && loadedId != budgetId) {
            val existing = viewModel.budgetByIdOnce(budgetId)
            if (existing != null) {
                loadedId = budgetId
                val parts = existing.monthKey.split("-")
                monthMillis = Calendar.getInstance().apply {
                    set(Calendar.YEAR, parts[0].toInt())
                    set(Calendar.MONTH, parts[1].toInt() - 1)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                categoryId = existing.categoryId
                val abs = kotlin.math.abs(existing.limitMinor)
                amountText = "${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
            }
        }
    }

    val selectedCategory = state.expenseCategories.firstOrNull { it.id == categoryId }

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
                    if (budgetId == null) "Add budget" else "Edit budget",
                    fontSize = 20.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                MonthPickerRow(monthMillis, onMonthChange = { monthMillis = DateUtils.startOfMonth(it) })
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "Category",
                    options = state.expenseCategories,
                    selected = selectedCategory,
                    onSelected = { categoryId = it.id },
                    labelOf = { it.name },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                AmountField(amountText, onValueChange = { amountText = it }, label = "Monthly limit", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text(
                    "If a budget already exists for this category and month, saving updates it instead of creating a duplicate.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
        }
        item {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            AppButton(if (budgetId == null) "Save budget" else "Save changes") {
                val limit = parseAmountToMinorUnits(amountText)
                when {
                    categoryId == null -> error = "Choose a category."
                    limit == null -> error = "Enter a valid limit greater than zero."
                    budgetId != null -> viewModel.updateBudget(
                        Budget(
                            id = budgetId,
                            categoryId = categoryId!!,
                            monthKey = DateUtils.monthKey(monthMillis),
                            limitMinor = limit
                        ),
                        onDone = onSaved
                    )
                    else -> viewModel.saveBudget(categoryId!!, DateUtils.monthKey(monthMillis), limit, onDone = onSaved)
                }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
    }
}
