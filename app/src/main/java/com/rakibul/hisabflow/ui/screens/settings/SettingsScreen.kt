package com.rakibul.hisabflow.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.ColorPickerRow
import com.rakibul.hisabflow.ui.components.ConfirmDialog
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.NavRow
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.ToggleRow
import com.rakibul.hisabflow.ui.navigation.Routes
import com.rakibul.hisabflow.ui.theme.AppThemes
import com.rakibul.hisabflow.ui.viewmodel.SettingsViewModel
import com.rakibul.hisabflow.util.Currency

/**
 * Settings screen. Every control writes a real preference (DataStore or the
 * AppSettings Room row). Language is stored and applied where feasible —
 * full Bangla translation of every label is not faked here.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    onDataCleared: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val counts by viewModel.storageCounts.collectAsState()
    val message by viewModel.message.collectAsState()
    var showClearStep1 by remember { mutableStateOf(false) }
    var showClearStep2 by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.loadStorageCounts() }

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Settings", onBack)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader("General") }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    DropdownField(
                        label = "Language",
                        options = listOf("en", "bn"),
                        selected = state.language,
                        onSelected = viewModel::setLanguage,
                        labelOf = { if (it == "bn") "বাংলা (Bangla)" else "English" },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Language preference is saved. Full Bangla labels for every " +
                            "screen arrive in a later update.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                    Spacer(Modifier.height(12.dp))
                    DropdownField(
                        label = "Currency",
                        options = Currency.ALL,
                        selected = Currency.fromCode(state.currencyCode),
                        onSelected = { viewModel.setCurrency(it.code) },
                        labelOf = { "${it.code} — ${it.name} (${it.symbol})" },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    DropdownField(
                        label = "Date format",
                        options = listOf("dd MMM yyyy", "dd/MM/yyyy", "yyyy-MM-dd"),
                        selected = state.settings?.dateFormat ?: "dd MMM yyyy",
                        onSelected = viewModel::setDateFormat,
                        labelOf = { it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    DropdownField(
                        label = "Time format",
                        options = listOf("12h", "24h"),
                        selected = state.settings?.timeFormat ?: "12h",
                        onSelected = viewModel::setTimeFormat,
                        labelOf = { if (it == "12h") "12-hour" else "24-hour" },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    DropdownField(
                        label = "First day of week",
                        options = listOf(0, 1),
                        selected = state.settings?.firstDayOfWeek ?: 0,
                        onSelected = viewModel::setFirstDayOfWeek,
                        labelOf = { if (it == 0) "Sunday" else "Monday" },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item { SectionHeader("Appearance") }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    DropdownField(
                        label = "Theme",
                        options = AppThemes.map { it.name },
                        selected = state.theme,
                        onSelected = viewModel::setTheme,
                        labelOf = { it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Accent colour", fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    ColorPickerRow(
                        selectedArgb = state.settings?.accentArgb ?: 0xFF7C5CFF.toInt(),
                        onSelect = viewModel::setAccentArgb
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Glass strength: ${"%.0f".format((state.settings?.glassStrength ?: 0.5f) * 100)}%",
                        fontSize = 14.sp
                    )
                    Slider(
                        value = state.settings?.glassStrength ?: 0.5f,
                        onValueChange = viewModel::setGlassStrength,
                        valueRange = 0f..1f
                    )
                    Text(
                        "Glass strength is stored. The glass cards currently use a " +
                            "fixed translucency; the slider value applies in a later update.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                    Spacer(Modifier.height(12.dp))
                    DropdownField(
                        label = "Animations",
                        options = listOf("full", "reduced", "off"),
                        selected = state.settings?.animationLevel ?: "full",
                        onSelected = viewModel::setAnimationLevel,
                        labelOf = {
                            when (it) {
                                "full" -> "Full"
                                "reduced" -> "Reduced"
                                else -> "Off"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Home dashboard sections", fontSize = 15.sp)
                    ToggleRow(
                        title = "Month summary",
                        subtitle = "Income and expense for this month",
                        checked = viewModel.isDashboardSectionVisible("monthSummary"),
                        onCheckedChange = { viewModel.setDashboardSection("monthSummary", it) }
                    )
                    ToggleRow(
                        title = "Accounts",
                        subtitle = "Your accounts list on Home",
                        checked = viewModel.isDashboardSectionVisible("accounts"),
                        onCheckedChange = { viewModel.setDashboardSection("accounts", it) }
                    )
                    ToggleRow(
                        title = "Recent transactions",
                        subtitle = "Latest transactions on Home",
                        checked = viewModel.isDashboardSectionVisible("recent"),
                        onCheckedChange = { viewModel.setDashboardSection("recent", it) }
                    )
                }
            }

            item { SectionHeader("Finance") }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    DropdownField(
                        label = "Default account",
                        options = listOf(null) + state.accounts,
                        selected = state.accounts.firstOrNull {
                            it.id == state.settings?.defaultAccountId
                        },
                        onSelected = { viewModel.setDefaultAccount(it?.id) },
                        labelOf = { it?.name ?: "None" },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    DropdownField(
                        label = "Financial month starts on day",
                        options = (1..28).toList(),
                        selected = state.monthStartDay,
                        onSelected = viewModel::setMonthStartDay,
                        labelOf = { "Day $it" },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Default categories: ${state.defaultIncomeCategories} income, " +
                            "${state.defaultExpenseCategories} expense. " +
                            "Categories are managed on the Categories screen.",
                        fontSize = 14.sp
                    )
                }
            }

            item { SectionHeader("Notifications") }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    ToggleRow(
                        title = "Daily summary",
                        subtitle = "A daily in-app summary of your spending",
                        checked = state.dailySummary,
                        onCheckedChange = viewModel::setDailySummary
                    )
                    ToggleRow(
                        title = "Budget alerts",
                        subtitle = "Warn when a budget is close to its limit",
                        checked = state.budgetAlerts,
                        onCheckedChange = viewModel::setBudgetAlerts
                    )
                    ToggleRow(
                        title = "Payment reminders",
                        subtitle = "Remind about upcoming payments",
                        checked = state.paymentReminders,
                        onCheckedChange = viewModel::setPaymentReminders
                    )
                    Text(
                        "These toggles are stored and shown in-app. System notification " +
                            "delivery is not wired yet.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
            }

            item { SectionHeader("Data") }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    NavRow(
                        title = "Export data",
                        subtitle = "CSV, Excel-compatible CSV and reports",
                        onClick = { onNavigate(Routes.EXPORT) }
                    )
                    NavRow(
                        title = "Backup & restore",
                        subtitle = "JSON backup of all your data",
                        onClick = { onNavigate(Routes.BACKUP) }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Storage", fontSize = 15.sp)
                    if (counts.isEmpty()) {
                        Text(
                            "Loading counts…",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    } else {
                        counts.forEach { (label, count) ->
                            Text("$label: $count", fontSize = 13.sp)
                        }
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Clear all data", fontSize = 15.sp)
                    Text(
                        "Deletes every transaction, account, note, budget, goal, loan " +
                            "and reminder, plus all settings. This cannot be undone.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedButton(
                        onClick = { showClearStep1 = true },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Clear all data", color = MaterialTheme.colorScheme.error) }
                }
            }

            item { SectionHeader("Security") }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    NavRow(
                        title = "PIN & biometrics",
                        subtitle = "Lock, auto-lock, hide balance",
                        onClick = { onNavigate(Routes.SECURITY) }
                    )
                    ToggleRow(
                        title = "Hide balance",
                        subtitle = "Hide amounts on the Home screen",
                        checked = state.hideBalance,
                        onCheckedChange = viewModel::setHideBalance
                    )
                }
            }

            item { SectionHeader("About") }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    NavRow(
                        title = "About HisabFlow",
                        subtitle = "Version, developer and privacy",
                        onClick = { onNavigate(Routes.ABOUT) }
                    )
                }
            }
            if (message != null) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(message ?: "", fontSize = 14.sp)
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }

    if (showClearStep1) {
        ConfirmDialog(
            title = "Clear all data?",
            message = "This deletes ALL your data in HisabFlow — transactions, accounts, " +
                "notes, budgets, goals, loans, reminders and settings. " +
                "Make a backup first if you want to keep anything.",
            confirmText = "Continue",
            onConfirm = { showClearStep1 = false; showClearStep2 = true },
            onDismiss = { showClearStep1 = false }
        )
    }
    if (showClearStep2) {
        ConfirmDialog(
            title = "Are you really sure?",
            message = "This is the last step. Everything will be wiped and HisabFlow " +
                "will return to the welcome screen.",
            confirmText = "Delete everything",
            onConfirm = {
                showClearStep2 = false
                viewModel.clearAllData(onDataCleared)
            },
            onDismiss = { showClearStep2 = false }
        )
    }
}
