package com.rakibul.hisabflow.ui.screens.tools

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AmountField
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.AppOutlineButton
import com.rakibul.hisabflow.ui.components.DateField
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.ToggleRow
import com.rakibul.hisabflow.ui.components.parseOptionalAmount
import com.rakibul.hisabflow.ui.viewmodel.ExportViewModel
import com.rakibul.hisabflow.util.DateUtils
import com.rakibul.hisabflow.util.PdfStyle
import com.rakibul.hisabflow.util.ReportFilter
import com.rakibul.hisabflow.util.ReportSection
import com.rakibul.hisabflow.util.ReportTemplate

/** Minor units as a plain input string ("1234.56") — no grouping commas. */
private fun minorToInput(minor: Long): String {
    val whole = minor / 100
    val fraction = (minor % 100).toString().padStart(2, '0')
    return "$whole.$fraction"
}

/**
 * Customize what a shared/exported report contains.
 *
 * Sections: every section can be switched on/off and moved up/down — the
 * order here is the order the PDF and the text report use. Filters mirror
 * the Transactions page (account, category, type, date range, amount
 * range) and apply to the numbers in the shared/exported report.
 *
 * Edits are local until "Save as default" — that persists the template in
 * DataStore (via ExportViewModel), so the next share uses it. The screen
 * is shown as an overlay from the Export screen and from the Share dialog;
 * it is not a navigation destination (no new route).
 */
@Composable
fun ShareCustomizeScreen(viewModel: ExportViewModel, onBack: () -> Unit) {
    val savedTemplate by viewModel.reportTemplate.collectAsState()
    val state by viewModel.uiState.collectAsState()
    val categories by viewModel.categories.collectAsState()

    var sections by remember(savedTemplate) { mutableStateOf(savedTemplate.sections) }
    var pdfStyle by remember(savedTemplate) { mutableStateOf(savedTemplate.pdfStyle) }
    var accountId by remember(savedTemplate) { mutableStateOf(savedTemplate.filter.accountId) }
    var categoryId by remember(savedTemplate) { mutableStateOf(savedTemplate.filter.categoryId) }
    var type by remember(savedTemplate) { mutableStateOf(savedTemplate.filter.type) }
    var useDateRange by remember(savedTemplate) {
        mutableStateOf(savedTemplate.filter.startMillis != null || savedTemplate.filter.endMillis != null)
    }
    var startMillis by remember(savedTemplate) {
        mutableStateOf(savedTemplate.filter.startMillis ?: DateUtils.startOfMonth(System.currentTimeMillis()))
    }
    var endMillis by remember(savedTemplate) {
        mutableStateOf(savedTemplate.filter.endMillis ?: System.currentTimeMillis())
    }
    var minAmountText by remember(savedTemplate) {
        mutableStateOf(savedTemplate.filter.minAmountMinor?.let { minorToInput(it) } ?: "")
    }
    var maxAmountText by remember(savedTemplate) {
        mutableStateOf(savedTemplate.filter.maxAmountMinor?.let { minorToInput(it) } ?: "")
    }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    val selectedAccount = state.accounts.firstOrNull { it.id == accountId }
    val selectedCategory = categories.firstOrNull { it.id == categoryId }
    val dateValid = !useDateRange || startMillis <= endMillis

    fun currentFilter(): ReportFilter = ReportFilter(
        accountId = accountId,
        categoryId = categoryId,
        type = type,
        startMillis = if (useDateRange) DateUtils.startOfDay(startMillis) else null,
        endMillis = if (useDateRange) DateUtils.endOfDay(endMillis) else null,
        minAmountMinor = parseOptionalAmount(minAmountText),
        maxAmountMinor = parseOptionalAmount(maxAmountText)
    )

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Customize report", onBack)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader("Sections in the report") }
            item {
                Text(
                    "Tick a section to include it. Use the arrows to change the order — " +
                        "the PDF and the text report follow this order.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            // Enabled sections first (in order), then the hidden ones.
            val orderedSections = sections +
                ReportSection.entries.filter { it !in sections }
            for (section in orderedSections) {
                val enabled = section in sections
                val index = sections.indexOf(section)
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = enabled,
                                onCheckedChange = {
                                    sections = ReportTemplate.toggleSection(sections, section)
                                }
                            )
                            Text(
                                section.label,
                                fontSize = 15.sp,
                                fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                enabled = enabled && index > 0,
                                onClick = {
                                    sections = ReportTemplate.moveSectionUp(sections, section)
                                }
                            ) {
                                Icon(
                                    Icons.Filled.KeyboardArrowUp,
                                    contentDescription = "Move ${section.label} up"
                                )
                            }
                            IconButton(
                                enabled = enabled && index >= 0 && index < sections.size - 1,
                                onClick = {
                                    sections = ReportTemplate.moveSectionDown(sections, section)
                                }
                            ) {
                                Icon(
                                    Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Move ${section.label} down"
                                )
                            }
                        }
                    }
                }
            }
            item { SectionHeader("PDF Style") }
            item {
                Text(
                    "How the shared PDF and text report look. The choice is saved " +
                        "with the template, so every share uses it.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            for (style in PdfStyle.entries) {
                val selected = style == pdfStyle
                item {
                    GlassCard(
                        Modifier.fillMaxWidth().clickable { pdfStyle = style }
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { pdfStyle = style }
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    style.label,
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                                Text(
                                    style.description,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
            }
            item { SectionHeader("Filters") }
            item {
                Text(
                    "These filters apply to the shared/exported report, " +
                        "like the filters on the Transactions page.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            item {
                DropdownField(
                    label = "Account",
                    options = listOf(null) + state.accounts,
                    selected = selectedAccount,
                    onSelected = { accountId = it?.id },
                    labelOf = { it?.name ?: "All accounts" },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                DropdownField(
                    label = "Category",
                    options = listOf(null) + categories,
                    selected = selectedCategory,
                    onSelected = { categoryId = it?.id },
                    labelOf = { it?.name ?: "All categories" },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                DropdownField(
                    label = "Type",
                    options = listOf(null, "INCOME", "EXPENSE", "TRANSFER"),
                    selected = type,
                    onSelected = { type = it },
                    labelOf = {
                        when (it) {
                            null -> "All types"
                            "INCOME" -> "Income"
                            "EXPENSE" -> "Expense"
                            else -> "Transfer"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                ToggleRow(
                    title = "Only a date range",
                    subtitle = "When off, the report covers the period you pick when sharing.",
                    checked = useDateRange,
                    onCheckedChange = { useDateRange = it }
                )
            }
            if (useDateRange) {
                item {
                    DateField(label = "From", valueMillis = startMillis, onChange = { startMillis = it })
                }
                item {
                    DateField(label = "To", valueMillis = endMillis, onChange = { endMillis = it })
                }
                if (!dateValid) {
                    item {
                        Text(
                            "\"From\" must be on or before \"To\".",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AmountField(
                        value = minAmountText,
                        onValueChange = { minAmountText = it },
                        label = "Min amount",
                        modifier = Modifier.weight(1f)
                    )
                    AmountField(
                        value = maxAmountText,
                        onValueChange = { maxAmountText = it },
                        label = "Max amount",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                AppButton(
                    text = "Save as default",
                    onClick = {
                        viewModel.updateTemplate(
                            ReportTemplate(
                                sections = sections,
                                filter = currentFilter(),
                                pdfStyle = pdfStyle
                            )
                        )
                        savedMessage = "Saved. The next shared report will use this template."
                    }
                )
            }
            item {
                AppOutlineButton(
                    text = "Reset to default",
                    onClick = {
                        sections = ReportTemplate.DEFAULT.sections
                        pdfStyle = ReportTemplate.DEFAULT.pdfStyle
                        accountId = null
                        categoryId = null
                        type = null
                        useDateRange = false
                        startMillis = DateUtils.startOfMonth(System.currentTimeMillis())
                        endMillis = System.currentTimeMillis()
                        minAmountText = ""
                        maxAmountText = ""
                        savedMessage = null
                    }
                )
            }
            if (savedMessage != null) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(savedMessage ?: "", fontSize = 14.sp)
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}
