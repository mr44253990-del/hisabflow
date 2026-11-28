package com.rakibul.hisabflow.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.backup.BackupManager
import com.rakibul.hisabflow.backup.RestoreMode
import com.rakibul.hisabflow.backup.formatFileSize
import com.rakibul.hisabflow.data.database.DatabaseProvider
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.AppOutlineButton
import com.rakibul.hisabflow.ui.components.ColorPickerRow
import com.rakibul.hisabflow.ui.components.ConfirmDialog
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.NavRow
import com.rakibul.hisabflow.ui.components.NeonGlassCard
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.ToggleRow
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.components.formatDateTime
import com.rakibul.hisabflow.ui.navigation.Routes
import com.rakibul.hisabflow.ui.theme.AppThemes
import com.rakibul.hisabflow.ui.viewmodel.BackupViewModel
import com.rakibul.hisabflow.ui.viewmodel.SettingsViewModel
import com.rakibul.hisabflow.util.Currency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Settings screen. Every control writes a real preference (DataStore or the
 * AppSettings Room row). Language is stored and applied where feasible —
 * full Bangla translation of every label is not faked here.
 *
 * The Backup & Restore section reuses the same BackupManager /
 * BackupViewModel as the Tools backup screen, so history and validation
 * are shared between the two places.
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

    // Backup wiring (created here so NavHost / AppViewModelFactory stay untouched).
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backupManager = remember(context) {
        BackupManager(
            context.applicationContext,
            DatabaseProvider.get(context.applicationContext)
        )
    }
    val backupViewModel = remember(backupManager) { BackupViewModel(backupManager) }
    val backupHistory by backupViewModel.history.collectAsState()
    val backupMessage by backupViewModel.message.collectAsState()
    val pendingRestore by backupViewModel.pendingRestore.collectAsState()
    val autoBackupEnabled by backupManager.autoBackupEnabled.collectAsState(initial = false)
    var pendingFile by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmMode by remember { mutableStateOf<RestoreMode?>(null) }

    // v1.3 data-management: real storage usage from the database file
    // (hisabflow.db + WAL/SHM) and the app cache directory.
    var storageSizeText by remember { mutableStateOf("Calculating…") }
    var cacheSizeText by remember { mutableStateOf("") }
    var cacheMessage by remember { mutableStateOf<String?>(null) }
    fun dirSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
    fun refreshStorageSizes() {
        scope.launch {
            val (dbSize, cacheSize) = withContext(Dispatchers.IO) {
                val dbFile = context.getDatabasePath("hisabflow.db")
                val dbTotal = dirSize(dbFile) +
                    dirSize(File(dbFile.path + "-wal")) +
                    dirSize(File(dbFile.path + "-shm"))
                dbTotal to dirSize(context.cacheDir)
            }
            storageSizeText = "Database: ${formatFileSize(dbSize)}"
            cacheSizeText = "Cache: ${formatFileSize(cacheSize)}"
        }
    }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.loadStorageCounts()
        refreshStorageSizes()
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val file = pendingFile
        if (uri != null && file != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(file.second.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open the chosen file.")
                }.onSuccess {
                    val size = formatFileSize(
                        file.second.toByteArray(Charsets.UTF_8).size.toLong()
                    )
                    backupViewModel.onBackupSaved(file.first, "JSON backup — $size")
                }.onFailure {
                    backupViewModel.showMessage("Failed to save backup: ${it.message}")
                }
            }
        }
        pendingFile = null
    }

    val openLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.readBytes().toString(Charsets.UTF_8)
                    } ?: error("Could not read the chosen file.")
                }.onSuccess { text -> backupViewModel.parseBackupText(text) }
                    .onFailure { backupViewModel.parseBackupText("") }
            }
        }
    }

    WaveBackground {
        Column(Modifier.fillMaxSize()) {
            // v1.3: no local top bar — the global HisabFlowTopBar provides
            // Back + menu on this route.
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
                        DropdownField(
                            label = "Default income category",
                            options = listOf(null) + state.categories.filter { it.type == "INCOME" },
                            selected = state.categories.firstOrNull {
                                it.id == state.defaultIncomeCategoryId
                            },
                            onSelected = { viewModel.setDefaultIncomeCategory(it?.id) },
                            labelOf = { it?.name ?: "None" },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        DropdownField(
                            label = "Default expense category",
                            options = listOf(null) + state.categories.filter { it.type == "EXPENSE" },
                            selected = state.categories.firstOrNull {
                                it.id == state.defaultExpenseCategoryId
                            },
                            onSelected = { viewModel.setDefaultExpenseCategory(it?.id) },
                            labelOf = { it?.name ?: "None" },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "The defaults are pre-filled on the Add Income / Add Expense " +
                                "forms. Categories themselves are managed on the " +
                                "Categories screen.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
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
                            title = "Export all data",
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
                        Text(storageSizeText, fontSize = 13.sp)
                        if (cacheSizeText.isNotEmpty()) {
                            Text(cacheSizeText, fontSize = 13.sp)
                        }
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
                        Spacer(Modifier.height(12.dp))
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val freed = withContext(Dispatchers.IO) {
                                        val cache = context.cacheDir
                                        val size = dirSize(cache)
                                        cache.listFiles()?.forEach { it.deleteRecursively() }
                                        size
                                    }
                                    cacheMessage = "Cache cleared — freed " +
                                        "${formatFileSize(freed)}."
                                    refreshStorageSizes()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Clear cache") }
                        if (cacheMessage != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(cacheMessage ?: "", fontSize = 13.sp)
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

                item { SectionHeader("AI Assistant") }
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        NavRow(
                            title = "AI Assistant",
                            subtitle = "Chat to add transactions and ask about your money",
                            onClick = { onNavigate(Routes.AI_ASSISTANT) }
                        )
                        NavRow(
                            title = "AI provider & API key",
                            subtitle = "OpenRouter, Google or custom — key stays on this device",
                            onClick = { onNavigate(Routes.AI_SETTINGS) }
                        )
                    }
                }

                item { SectionHeader("Backup & Restore") }
                item {
                    NeonGlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            "Full backup of accounts, transactions, categories, notes, " +
                                "budgets, goals, loans, reminders and settings as one JSON file.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                        )
                        Spacer(Modifier.height(12.dp))
                        AppButton(
                            text = "Create backup",
                            onClick = {
                                scope.launch {
                                    val file = backupViewModel.buildBackup()
                                    pendingFile = file
                                    saveLauncher.launch(file.first)
                                }
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        AppOutlineButton(
                            text = "Restore from backup",
                            onClick = { openLauncher.launch(arrayOf("application/json", "text/*")) }
                        )
                        Spacer(Modifier.height(12.dp))
                        ToggleRow(
                            title = "Auto local backup",
                            subtitle = "Save a daily backup in the app's private storage " +
                                "automatically (last 7 days kept)",
                            checked = autoBackupEnabled,
                            onCheckedChange = {
                                scope.launch { backupManager.setAutoBackupEnabled(it) }
                            }
                        )
                        if (backupMessage != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(backupMessage ?: "", fontSize = 14.sp)
                        }
                    }
                }
                if (pendingRestore != null) {
                    item {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Text("Backup found", fontWeight = FontWeight.SemiBold)
                            Text(
                                backupViewModel.summarizePending(),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                            )
                            Spacer(Modifier.height(12.dp))
                            AppButton(
                                text = "Replace — wipe current data, restore backup",
                                onClick = { confirmMode = RestoreMode.REPLACE }
                            )
                            Spacer(Modifier.height(8.dp))
                            AppOutlineButton(
                                text = "Merge — keep current data, add backup items",
                                onClick = { confirmMode = RestoreMode.MERGE }
                            )
                            Spacer(Modifier.height(8.dp))
                            AppOutlineButton(
                                text = "Cancel",
                                onClick = { backupViewModel.cancelPendingRestore() }
                            )
                        }
                    }
                }
                item { SectionHeader("Backup history") }
                if (backupHistory.isEmpty()) {
                    item {
                        EmptyState(
                            "No backups yet",
                            "Backups and restores you make will be listed here with their date and size."
                        )
                    }
                } else {
                    items(backupHistory.take(5)) { entry ->
                        GlassCard(Modifier.fillMaxWidth()) {
                            Text(
                                entry.kind, fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                formatDateTime(entry.dateEpochMillis),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                            Text(entry.detail, fontSize = 13.sp)
                        }
                    }
                    item {
                        NavRow(
                            title = "See full backup history",
                            subtitle = "Open the backup screen",
                            onClick = { onNavigate(Routes.BACKUP) }
                        )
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
                        Spacer(Modifier.height(12.dp))
                        DropdownField(
                            label = "Lock again after",
                            options = listOf(0, 1, 5, 15, 30),
                            selected = state.settings?.autoLockMinutes ?: 0,
                            onSelected = viewModel::setAutoLockMinutes,
                            labelOf = {
                                when (it) {
                                    0 -> "Never (only at app start)"
                                    1 -> "After 1 minute"
                                    else -> "After $it minutes"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "The PIN gate runs when the app opens. The timeout is " +
                                "stored and applies to background auto-lock in a later " +
                                "update. Full PIN setup lives on the Security screen.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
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
    val mode = confirmMode
    if (mode != null) {
        ConfirmDialog(
            title = if (mode == RestoreMode.REPLACE) "Replace all data?" else "Merge backup?",
            message = if (mode == RestoreMode.REPLACE) {
                "This wipes ALL current data in HisabFlow and replaces it with the " +
                    "backup. This cannot be undone."
            } else {
                "Backup items are added as new records alongside your current data. " +
                    "Goal contributions and loan payments from the backup are skipped " +
                    "on merge because their parent records get new ids."
            },
            confirmText = if (mode == RestoreMode.REPLACE) "Replace" else "Merge",
            onConfirm = {
                backupViewModel.confirmRestore(mode)
                confirmMode = null
            },
            onDismiss = { confirmMode = null }
        )
    }
}
