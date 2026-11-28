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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.AppOutlineButton
import com.rakibul.hisabflow.ui.components.DateField
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.viewmodel.ExportRange
import com.rakibul.hisabflow.ui.viewmodel.ExportViewModel
import com.rakibul.hisabflow.util.DateUtils
import kotlinx.coroutines.launch

/**
 * Export screen. CSV files are UTF-8 with a BOM (Excel-compatible) and proper
 * escaping. The printable report is an HTML file — open it in a browser and
 * Print -> Save as PDF. HisabFlow has no PDF library, so no file here is
 * ever labelled PDF.
 */
@Composable
fun ExportScreen(viewModel: ExportViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsState()
    val message by viewModel.lastMessage.collectAsState()

    var range by remember { mutableStateOf(ExportRange.THIS_MONTH) }
    var customStart by remember { mutableStateOf(DateUtils.startOfMonth(System.currentTimeMillis())) }
    var customEnd by remember { mutableStateOf(System.currentTimeMillis()) }
    var account by remember { mutableStateOf<com.rakibul.hisabflow.data.database.entity.Account?>(null) }
    var type by remember { mutableStateOf<String?>(null) }

    // The pending file content is held until the user picks a location.
    var pending by remember { mutableStateOf<Pair<String, String>?>(null) }
    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val file = pending
        if (uri != null && file != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(file.second.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open the chosen file.")
                }.onSuccess { viewModel.onExportSaved(file.first) }
                    .onFailure { viewModel.onExportSaved("Failed to save: ${it.message}") }
            }
        }
        pending = null
    }

    fun saveFile(file: Pair<String, String>) {
        pending = file
        saveLauncher.launch(file.first)
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Export", onBack)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader("What to export") }
            item {
                DropdownField(
                    label = "Date range",
                    options = ExportRange.entries,
                    selected = range,
                    onSelected = { range = it },
                    labelOf = {
                        when (it) {
                            ExportRange.THIS_MONTH -> "This month"
                            ExportRange.THIS_YEAR -> "This year"
                            ExportRange.ALL_TIME -> "All time"
                            ExportRange.CUSTOM -> "Custom range"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (range == ExportRange.CUSTOM) {
                item {
                    DateField(label = "From", valueMillis = customStart, onChange = { customStart = it })
                }
                item {
                    DateField(label = "To", valueMillis = customEnd, onChange = { customEnd = it })
                }
            }
            item {
                DropdownField(
                    label = "Account",
                    options = listOf(null) + state.accounts,
                    selected = account,
                    onSelected = { account = it },
                    labelOf = { it?.name ?: "All accounts" },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                DropdownField(
                    label = "Type",
                    options = listOf(null, "INCOME", "EXPENSE", "TRANSFER"),
                    selected = type,
                    onSelected = { type = it },
                    labelOf = { it ?: "All types" },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item { SectionHeader("Transactions") }
            item {
                AppButton(
                    text = "Export CSV",
                    onClick = {
                        scope.launch {
                            saveFile(
                                viewModel.buildTransactionsCsv(
                                    range, customStart, customEnd, account?.id, type
                                )
                            )
                        }
                    }
                )
            }
            item {
                AppOutlineButton(
                    text = "Export Excel-compatible CSV",
                    onClick = {
                        scope.launch {
                            saveFile(
                                viewModel.buildTransactionsCsv(
                                    range, customStart, customEnd, account?.id, type
                                )
                            )
                        }
                    }
                )
                Text(
                    "Same CSV with a UTF-8 BOM, so Microsoft Excel opens it correctly.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            item { SectionHeader("Reports") }
            item {
                AppOutlineButton(
                    text = "Monthly report (CSV)",
                    onClick = { scope.launch { saveFile(viewModel.buildMonthlyReportCsv()) } }
                )
            }
            item {
                AppOutlineButton(
                    text = "Yearly report (CSV)",
                    onClick = { scope.launch { saveFile(viewModel.buildYearlyReportCsv()) } }
                )
            }
            item {
                AppOutlineButton(
                    text = "Printable HTML report",
                    onClick = {
                        scope.launch {
                            saveFile(
                                viewModel.buildHtmlReport(
                                    range, customStart, customEnd, account?.id, type
                                )
                            )
                        }
                    }
                )
                Text(
                    "A formatted HTML file. Open it in a browser and use Print → Save as PDF " +
                        "to make a PDF. This file itself is HTML, not a PDF.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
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
