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
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.ShareDestination
import com.rakibul.hisabflow.ui.components.ShareFormat
import com.rakibul.hisabflow.ui.components.ShareReportButton
import com.rakibul.hisabflow.ui.components.ShareReportPreviewData
import com.rakibul.hisabflow.ui.components.ShareScope
import com.rakibul.hisabflow.ui.components.ShareScopeDialog
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.ExportRange
import com.rakibul.hisabflow.ui.viewmodel.ExportViewModel
import com.rakibul.hisabflow.util.DateUtils
import com.rakibul.hisabflow.util.PdfReportGenerator
import com.rakibul.hisabflow.util.ShareHelper
import com.rakibul.hisabflow.util.TextReportFormatter
import com.rakibul.hisabflow.util.formatMoney
import kotlinx.coroutines.launch

/**
 * Export screen. CSV files are UTF-8 with a BOM (Excel-compatible) and proper
 * escaping. The printable report is an HTML file — open it in a browser and
 * Print -> Save as PDF. The "Share report" section below is different: it
 * generates a REAL PDF with android.graphics.pdf.PdfDocument (no library)
 * or a formatted text report, and shares it via the system share sheet or
 * WhatsApp — that PDF is a genuine PDF file.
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
    var showShareDialog by remember { mutableStateOf(false) }
    var showCustomize by remember { mutableStateOf(false) }
    val template by viewModel.reportTemplate.collectAsState()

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

    // Report-template editor (sections, order, filters) as an overlay —
    // no new navigation route.
    if (showCustomize) {
        ShareCustomizeScreen(viewModel) { showCustomize = false }
        return
    }

    WaveBackground {
    Column(Modifier.fillMaxSize()) {
        // v1.3: no local top bar — the global HisabFlowTopBar provides
        // Back + menu on this route.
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
            item { SectionHeader("Share report") }
            item {
                ShareReportButton(onClick = { showShareDialog = true })
                Text(
                    "Share a summary report (income, expense, savings, spending by " +
                        "category, top transactions) as a real PDF or formatted text, " +
                        "via the share sheet or WhatsApp.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            item {
                AppOutlineButton(
                    text = "Customize report",
                    onClick = { showCustomize = true }
                )
                Text(
                    "Choose which sections appear in the report, their order, " +
                        "and filters (account, category, type, date and amount range). " +
                        "The choice is saved as the default template.",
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

    if (showShareDialog) {
        ShareScopeDialog(
            onDismiss = { showShareDialog = false },
            onCustomize = {
                showShareDialog = false
                showCustomize = true
            },
            // v1.3: live preview totals for the selected scope.
            previewLoader = { dialogScope, dialogStart, dialogEnd ->
                runCatching {
                    val shareRange = when (dialogScope) {
                        ShareScope.THIS_MONTH -> ExportRange.THIS_MONTH
                        ShareScope.ALL_TIME -> ExportRange.ALL_TIME
                        ShareScope.CUSTOM -> ExportRange.CUSTOM
                    }
                    val data = viewModel.loadShareReportData(
                        shareRange, dialogStart, dialogEnd, template
                    )
                    val symbol = state.currencySymbol
                    ShareReportPreviewData(
                        incomeMinor = data.incomeMinor,
                        expenseMinor = data.expenseMinor,
                        currencySymbol = symbol,
                        transactionCount = data.monthPages.sumOf { it.transactions.size },
                        topLines = data.topTransactions.take(3).map { row ->
                            val sign = when (row.type) {
                                "INCOME" -> "+"
                                "EXPENSE" -> "−"
                                else -> ""
                            }
                            "${row.dateLabel} · ${row.title} $sign${formatMoney(kotlin.math.abs(row.amountMinor), symbol)}"
                        }
                    )
                }.getOrNull()
            },
            onShare = { shareScope, format, destination, dialogStart, dialogEnd ->
                showShareDialog = false
                scope.launch {
                    runCatching {
                        val shareRange = when (shareScope) {
                            ShareScope.THIS_MONTH -> ExportRange.THIS_MONTH
                            ShareScope.ALL_TIME -> ExportRange.ALL_TIME
                            ShareScope.CUSTOM -> ExportRange.CUSTOM
                        }
                        val data = viewModel.loadShareReportData(
                            shareRange, dialogStart, dialogEnd, template
                        )
                        val symbol = state.currencySymbol
                        val ok = when (format) {
                            ShareFormat.PDF -> {
                                val file = PdfReportGenerator.generateCustomReportPdf(
                                    context = context,
                                    report = data,
                                    template = template,
                                    currencySymbol = symbol
                                )
                                when (destination) {
                                    ShareDestination.WHATSAPP -> ShareHelper.shareViaWhatsApp(
                                        context, "${data.title} - ${data.periodLabel}", file
                                    )
                                    ShareDestination.SHEET -> ShareHelper.sharePdf(
                                        context, file, "Share report"
                                    )
                                }
                            }
                            ShareFormat.TEXT -> {
                                val text = TextReportFormatter.formatCustomReport(
                                    report = data,
                                    template = template,
                                    currencySymbol = symbol
                                )
                                when (destination) {
                                    ShareDestination.WHATSAPP -> ShareHelper.shareViaWhatsApp(
                                        context, text, null
                                    )
                                    ShareDestination.SHEET -> ShareHelper.shareText(
                                        context, text, "Share report"
                                    )
                                }
                            }
                        }
                        if (ok) "Report shared." else "Could not share — no app available."
                    }.onSuccess { viewModel.onExportSaved(it) }
                        .onFailure { viewModel.onExportSaved("Could not build the report: ${it.message}") }
                }
            }
        )
    }
}
