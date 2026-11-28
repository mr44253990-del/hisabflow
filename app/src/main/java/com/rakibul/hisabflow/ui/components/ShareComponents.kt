package com.rakibul.hisabflow.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.util.DateUtils

/**
 * Share UI for HisabFlow reports.
 *
 * WIRING (for the coordinator / callers):
 * - Put [ShareReportButton] wherever a report can be shared (Home, Analytics,
 *   Export). Its onClick only opens [ShareScopeDialog] — it loads no data.
 * - [ShareScopeDialog] only collects the user's choices and calls
 *   `onShare(scope, format, destination, customStartMillis, customEndMillis)`.
 *   It never touches the database.
 * - The caller (currently ExportScreen) then loads the real numbers for the
 *   chosen scope from ExportViewModel.loadShareReportData(...) — Room data,
 *   Long minor units, totals via FinanceCalculator — builds the output with
 *   [com.rakibul.hisabflow.util.TextReportFormatter] (text) or
 *   [com.rakibul.hisabflow.util.PdfReportGenerator] (PDF), and hands it to
 *   [com.rakibul.hisabflow.util.ShareHelper] (share sheet or WhatsApp).
 * - For a custom range the dialog reuses the existing [DateField] picker;
 *   the returned millis are start-of-day / end-of-day via [DateUtils].
 * - WhatsApp: ShareHelper checks whether com.whatsapp is installed and
 *   falls back to the generic share sheet when it is not.
 */
enum class ShareScope { THIS_MONTH, ALL_TIME, CUSTOM }
enum class ShareFormat { PDF, TEXT }
enum class ShareDestination { SHEET, WHATSAPP }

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

@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 15.sp)
    }
}

/**
 * Scope + format + destination picker. Collects choices only; the caller
 * loads the data and performs the share in [onShare].
 * When [onCustomize] is given, a "Customize sections and filters" button
 * opens the report-template editor instead of sharing right away.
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
    onCustomize: (() -> Unit)? = null
) {
    var scope by remember { mutableStateOf(ShareScope.THIS_MONTH) }
    var format by remember { mutableStateOf(ShareFormat.PDF) }
    var destination by remember { mutableStateOf(ShareDestination.SHEET) }
    var customStart by remember { mutableStateOf(DateUtils.startOfMonth(System.currentTimeMillis())) }
    var customEnd by remember { mutableStateOf(System.currentTimeMillis()) }
    val customValid = customStart <= customEnd

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share report") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Period", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                ChoiceRow("This month", scope == ShareScope.THIS_MONTH) { scope = ShareScope.THIS_MONTH }
                ChoiceRow("All time", scope == ShareScope.ALL_TIME) { scope = ShareScope.ALL_TIME }
                ChoiceRow("Custom range", scope == ShareScope.CUSTOM) { scope = ShareScope.CUSTOM }
                if (scope == ShareScope.CUSTOM) {
                    DateField(label = "From", valueMillis = customStart, onChange = { customStart = it })
                    Spacer(Modifier.height(8.dp))
                    DateField(label = "To", valueMillis = customEnd, onChange = { customEnd = it })
                    if (!customValid) {
                        Text(
                            "\"From\" must be on or before \"To\".",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Format", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                ChoiceRow("PDF file", format == ShareFormat.PDF) { format = ShareFormat.PDF }
                ChoiceRow("Formatted text", format == ShareFormat.TEXT) { format = ShareFormat.TEXT }
                Spacer(Modifier.height(8.dp))
                Text("Send via", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                ChoiceRow("Share sheet", destination == ShareDestination.SHEET) {
                    destination = ShareDestination.SHEET
                }
                ChoiceRow("WhatsApp", destination == ShareDestination.WHATSAPP) {
                    destination = ShareDestination.WHATSAPP
                }
                if (onCustomize != null) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onCustomize) {
                        Text("Customize sections and filters")
                    }
                    Text(
                        "Choose which sections appear, their order, and filters " +
                            "for the report.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = customValid,
                onClick = {
                    onShare(
                        scope, format, destination,
                        DateUtils.startOfDay(customStart),
                        DateUtils.endOfDay(customEnd)
                    )
                }
            ) { Text("Share") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
