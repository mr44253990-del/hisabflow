package com.rakibul.hisabflow.ui.screens.tools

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
import com.rakibul.hisabflow.backup.RestoreMode
import com.rakibul.hisabflow.backup.formatFileSize
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.AppOutlineButton
import com.rakibul.hisabflow.ui.components.ConfirmDialog
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.formatDateTime
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.BackupViewModel
import kotlinx.coroutines.launch

/**
 * Backup & restore. Backups are versioned JSON files saved with the Storage
 * Access Framework. Restore validates the file and asks Replace vs Merge.
 */
@Composable
fun BackupScreen(viewModel: BackupViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val history by viewModel.history.collectAsState()
    val message by viewModel.message.collectAsState()
    val pending by viewModel.pendingRestore.collectAsState()
    var pendingFile by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmMode by remember { mutableStateOf<RestoreMode?>(null) }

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
                    viewModel.onBackupSaved(file.first, "JSON backup — $size")
                }.onFailure {
                    viewModel.showMessage("Failed to save backup: ${it.message}")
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
                }.onSuccess { text -> viewModel.parseBackupText(text) }
                    .onFailure { viewModel.parseBackupText("") }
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
            item {
                Text(
                    "Backups are JSON files with all your accounts, transactions, " +
                        "categories, notes, budgets, goals, loans and reminders. " +
                        "Keep the file safe — it contains your full financial data.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            item {
                AppButton(
                    text = "Create backup",
                    onClick = {
                        scope.launch {
                            val file = viewModel.buildBackup()
                            pendingFile = file
                            saveLauncher.launch(file.first)
                        }
                    }
                )
            }
            item {
                AppOutlineButton(
                    text = "Restore from backup",
                    onClick = { openLauncher.launch(arrayOf("application/json", "text/*")) }
                )
            }
            if (pending != null) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("Backup found", fontWeight = FontWeight.SemiBold)
                        Text(
                            viewModel.summarizePending(),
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
                            onClick = { viewModel.cancelPendingRestore() }
                        )
                    }
                }
            }
            if (message != null) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(message ?: "", fontSize = 14.sp)
                    }
                }
            }
            item { SectionHeader("Backup history") }
            if (history.isEmpty()) {
                item {
                    EmptyState(
                        "No backups yet",
                        "Backups and restores you make will be listed here with their date."
                    )
                }
            } else {
                items(history) { entry ->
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
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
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
                viewModel.confirmRestore(mode)
                confirmMode = null
            },
            onDismiss = { confirmMode = null }
        )
    }
}
