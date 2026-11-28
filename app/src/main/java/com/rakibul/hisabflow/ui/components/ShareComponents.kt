package com.rakibul.hisabflow.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rakibul.hisabflow.util.DateUtils
import com.rakibul.hisabflow.util.formatMoney
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Share UI for HisabFlow reports.
 *
 * WIRING (for the coordinator / callers):
 * - Put [ShareReportButton] wherever a report can be shared (Home, Analytics,
 *   Export). Its onClick only opens [ShareScopeDialog] — it loads no data.
 * - [ShareScopeDialog] only collects the user's choices and calls
 *   `onShare(scope, format, destination, customStartMillis, customEndMillis)`.
 *   It never touches the database.
 * - The caller (currently ExportScreen / NavHost) then loads the real numbers
 *   for the chosen scope from ExportViewModel.loadShareReportData(...) — Room
 *   data, Long minor units, totals via FinanceCalculator — builds the output
 *   with [com.rakibul.hisabflow.util.TextReportFormatter] (text) or
 *   [com.rakibul.hisabflow.util.PdfReportGenerator] (PDF), and hands it to
 *   [com.rakibul.hisabflow.util.ShareHelper] (share sheet or WhatsApp).
 * - For a custom range the dialog reuses the existing [DateField] picker;
 *   the returned millis are start-of-day / end-of-day via [DateUtils].
 * - WhatsApp: ShareHelper checks whether com.whatsapp is installed and
 *   falls back to the generic share sheet when it is not.
 * - PREVIEW: pass [ShareReportPreviewData] (loaded by the caller from the
 *   same real data) to show live totals + the first report lines inside the
 *   dialog. When it is null the preview card shows only what the current
 *   choices will produce (scope, dates, format, destination) — never
 *   invented numbers.
 */
enum class ShareScope { THIS_MONTH, ALL_TIME, CUSTOM }
enum class ShareFormat { PDF, TEXT }
enum class ShareDestination { SHEET, WHATSAPP }

/**
 * Real report numbers for the dialog preview, loaded by the caller from
 * Room via ExportViewModel.loadShareReportData. [topLines] are the first
 * pre-formatted lines of the report text (e.g. "24 Nov  ·  Groceries  −৳450").
 */
data class ShareReportPreviewData(
    val incomeMinor: Long,
    val expenseMinor: Long,
    val currencySymbol: String,
    val transactionCount: Int,
    val topLines: List<String> = emptyList()
)

/** Glass-styled button with a Material Share icon, labelled "Share". */
@Composable
fun ShareReportButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.35f),
            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
            Color.White.copy(alpha = 0.08f)
        )
    )
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                RoundedCornerShape(16.dp)
            ),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderBrush),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
        )
    ) {
        Icon(
            Icons.Filled.Share,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text("Share", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Compact circular glass share icon-button (~44dp) for tight spots such as
 * the top-right edge of the Home balance card, aligned with the eye toggle.
 * Opens the same share dialog as [ShareReportButton].
 */
@Composable
fun ShareIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.45f),
            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            Color.White.copy(alpha = 0.12f)
        )
    )
    Box(
        modifier = modifier
            .size(44.dp)
            .shadow(6.dp, CircleShape)
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                CircleShape
            )
            .border(1.dp, borderBrush, CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.Share,
            contentDescription = "Share report",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** Elegant segmented control: one row, selected segment tinted with primary. */
@Composable
private fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                RoundedCornerShape(14.dp)
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                RoundedCornerShape(14.dp)
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        else Color.Transparent,
                        RoundedCornerShape(10.dp)
                    )
                    .border(
                        if (selected) 1.dp else 0.dp,
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else Color.Transparent,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelect(index) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    )
}

private fun formatShortDate(millis: Long): String =
    SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(millis))

/**
 * Live mini-preview of the report inside the dialog. With real
 * [ShareReportPreviewData] it shows the actual totals, net and the first
 * report lines; without it, it shows exactly what the current choices
 * will produce (period, dates, format, destination, included sections)
 * and updates live as the user changes them. No invented numbers.
 */
@Composable
private fun SharePreviewCard(
    scope: ShareScope,
    format: ShareFormat,
    destination: ShareDestination,
    customStart: Long,
    customEnd: Long,
    preview: ShareReportPreviewData?
) {
    val periodText = when (scope) {
        ShareScope.THIS_MONTH -> "This month · " +
            formatShortDate(DateUtils.startOfMonth(System.currentTimeMillis())) +
            " – " + formatShortDate(DateUtils.endOfMonth(System.currentTimeMillis()))
        ShareScope.ALL_TIME -> "All time"
        ShareScope.CUSTOM -> "Custom · ${formatShortDate(customStart)} – ${formatShortDate(customEnd)}"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.07f),
                RoundedCornerShape(16.dp)
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                RoundedCornerShape(16.dp)
            )
            .padding(14.dp)
    ) {
        Text(
            "PREVIEW",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(6.dp))
        Text(periodText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(
            (if (format == ShareFormat.PDF) "PDF file" else "Formatted text") +
                " · " + if (destination == ShareDestination.SHEET) "Share sheet" else "WhatsApp",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        )
        if (preview != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PreviewTotal(
                    "Income",
                    "+${formatMoney(preview.incomeMinor, preview.currencySymbol)}",
                    Color(0xFF22C55E),
                    Modifier.weight(1f)
                )
                PreviewTotal(
                    "Expense",
                    "-${formatMoney(preview.expenseMinor, preview.currencySymbol)}",
                    Color(0xFFF43F5E),
                    Modifier.weight(1f)
                )
                PreviewTotal(
                    "Net",
                    formatMoney(
                        preview.incomeMinor - preview.expenseMinor,
                        preview.currencySymbol
                    ),
                    MaterialTheme.colorScheme.primary,
                    Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "${preview.transactionCount} transactions in this report",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            preview.topLines.take(3).forEach { line ->
                Text(
                    line,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        } else {
            Spacer(Modifier.height(6.dp))
            Text(
                "Includes income, expense and balance totals, top categories " +
                    "and the biggest transactions for the period above.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun PreviewTotal(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Text(
            label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
        Text(
            value,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Scope + format + destination picker in a glass dialog, with a live
 * preview card and a clear Customize entry. Collects choices only; the
 * caller loads the data and performs the share in [onShare].
 * When [onCustomize] is given, the Customize row opens the
 * report-template editor instead of sharing right away.
 * The [onShare] / [onCustomize] / [onDismiss] contract is unchanged, so
 * the NavHost wiring keeps working.
 */
@Composable
fun ShareScopeDialog(
    onDismiss: () -> Unit,
    onShare: (
        scope: ShareScope,
        format: ShareFormat,
        destination: ShareDestination,
        customStartMillis: Long,
        customEndMillis: Long
    ) -> Unit,
    onCustomize: (() -> Unit)? = null,
    preview: ShareReportPreviewData? = null,
    /**
     * v1.3 integration: when given, the dialog loads live preview totals for
     * the currently selected scope (reloaded whenever the scope or custom
     * dates change), so the numbers always match the chosen period.
     * Null = show the honest scope/format summary without numbers.
     */
    previewLoader: (suspend (ShareScope, Long, Long) -> ShareReportPreviewData?)? = null
) {
    var scope by remember { mutableStateOf(ShareScope.THIS_MONTH) }
    var format by remember { mutableStateOf(ShareFormat.PDF) }
    var destination by remember { mutableStateOf(ShareDestination.SHEET) }
    var customStart by remember { mutableStateOf(DateUtils.startOfMonth(System.currentTimeMillis())) }
    var customEnd by remember { mutableStateOf(System.currentTimeMillis()) }
    val customValid = customStart <= customEnd
    var livePreview by remember { mutableStateOf(preview) }
    LaunchedEffect(scope, customStart, customEnd) {
        val loader = previewLoader ?: return@LaunchedEffect
        delay(300) // debounce: date-picker drags restart this effect
        livePreview = runCatching { loader(scope, customStart, customEnd) }.getOrNull()
    }

    Dialog(onDismissRequest = onDismiss) {
        NeonGlassCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Share report", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                SharePreviewCard(scope, format, destination, customStart, customEnd, livePreview)

                SectionLabel("Period")
                SegmentedControl(
                    options = listOf("This month", "All time", "Custom"),
                    selectedIndex = scope.ordinal,
                    onSelect = { scope = ShareScope.entries[it] }
                )
                if (scope == ShareScope.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateField(
                            label = "From",
                            valueMillis = customStart,
                            onChange = { customStart = it },
                            modifier = Modifier.weight(1f)
                        )
                        DateField(
                            label = "To",
                            valueMillis = customEnd,
                            onChange = { customEnd = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!customValid) {
                        Text(
                            "\"From\" must be on or before \"To\".",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                SectionLabel("Format")
                SegmentedControl(
                    options = listOf("PDF file", "Formatted text"),
                    selectedIndex = format.ordinal,
                    onSelect = { format = ShareFormat.entries[it] }
                )

                SectionLabel("Send via")
                SegmentedControl(
                    options = listOf("Share sheet", "WhatsApp"),
                    selectedIndex = destination.ordinal,
                    onSelect = { destination = ShareDestination.entries[it] }
                )

                if (onCustomize != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                RoundedCornerShape(16.dp)
                            )
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onCustomize)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Customize report",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Choose which sections appear, their order, and filters.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                            )
                        }
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) { Text("Cancel") }
                    Button(
                        onClick = {
                            onShare(
                                scope, format, destination,
                                DateUtils.startOfDay(customStart),
                                DateUtils.endOfDay(customEnd)
                            )
                        },
                        enabled = customValid,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Share", fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}
