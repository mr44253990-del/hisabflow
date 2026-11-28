package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.backup.BackupHistoryEntry
import com.rakibul.hisabflow.backup.BackupManager
import com.rakibul.hisabflow.backup.BackupParseResult
import com.rakibul.hisabflow.backup.RestoreMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Backup screen state: history plus the outcome of the last action. */
class BackupViewModel(
    private val backupManager: BackupManager
) : ViewModel() {

    val history: StateFlow<List<BackupHistoryEntry>> = backupManager.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    /** The parsed backup waiting for the user to pick Replace vs Merge. */
    private val _pendingRestore = MutableStateFlow<com.rakibul.hisabflow.backup.BackupData?>(null)
    val pendingRestore: StateFlow<com.rakibul.hisabflow.backup.BackupData?> = _pendingRestore

    fun clearMessage() {
        _message.value = null
    }

    fun showMessage(text: String) {
        _message.value = text
    }

    /** Builds the backup JSON. Returns (fileName, content) for the SAF saver. */
    suspend fun buildBackup(): Pair<String, String> {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
            .format(java.util.Date())
        return "hisabflow-backup-$stamp.json" to backupManager.buildBackupJson()
    }

    fun onBackupSaved(fileName: String, counts: String) {
        viewModelScope.launch {
            backupManager.recordHistory(
                BackupHistoryEntry("BACKUP", System.currentTimeMillis(), "$fileName — $counts")
            )
            _message.value = "Backup saved: $fileName"
        }
    }

    /** Parses pasted/opened backup text; invalid files surface a clear error. */
    fun parseBackupText(jsonText: String) {
        viewModelScope.launch {
            when (val result = backupManager.parseBackup(jsonText)) {
                is BackupParseResult.Ok -> _pendingRestore.value = result.data
                is BackupParseResult.Invalid -> _message.value = result.reason
            }
        }
    }

    fun cancelPendingRestore() {
        _pendingRestore.value = null
    }

    fun confirmRestore(mode: RestoreMode) {
        val data = _pendingRestore.value ?: return
        viewModelScope.launch {
            runCatching { backupManager.restore(data, mode) }
                .onSuccess {
                    backupManager.recordHistory(
                        BackupHistoryEntry(
                            "RESTORE", System.currentTimeMillis(),
                            "${if (mode == RestoreMode.REPLACE) "Replace" else "Merge"} — " +
                                backupManager.summarize(data)
                        )
                    )
                    _pendingRestore.value = null
                    _message.value = "Restore complete (" +
                        if (mode == RestoreMode.REPLACE) "replaced all data" else "merged" +
                        ")."
                }
                .onFailure {
                    _message.value = "Restore failed: ${it.message ?: "unknown error"}"
                }
        }
    }

    fun summarizePending(): String =
        _pendingRestore.value?.let { backupManager.summarize(it) } ?: ""
}
