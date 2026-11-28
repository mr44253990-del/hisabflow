package com.rakibul.hisabflow.ui.screens.finance

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.AppOutlineButton
import com.rakibul.hisabflow.ui.components.ConfirmDialog
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.components.NeonGlassCard
import com.rakibul.hisabflow.ui.viewmodel.TransactionDetailViewModel
import com.rakibul.hisabflow.ui.viewmodel.TransactionFormViewModel
import com.rakibul.hisabflow.util.formatMoney
import kotlinx.coroutines.launch

/**
 * Full transaction details. Edit opens the same form prefilled (saves via
 * the repository; balances recalc automatically via Flow). Delete is a
 * soft-delete into Recently Deleted. Duplicate copies the transaction as
 * new; Share sends a plain-text summary.
 */
@Composable
fun TransactionDetailScreen(
    detailViewModel: TransactionDetailViewModel,
    formViewModel: TransactionFormViewModel,
    transactionId: Long,
    onBack: () -> Unit,
    onDuplicated: (Long) -> Unit
) {
    LaunchedEffect(transactionId) { detailViewModel.load(transactionId) }
    val state by detailViewModel.uiState.collectAsState()
    val context = LocalContext.current
    var editMode by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val tx = state.transaction

    if (editMode && tx != null) {
        TransactionFormScreen(
            viewModel = formViewModel,
            mode = TransactionFormMode.EDIT,
            existing = tx,
            onBack = { editMode = false },
            onSaved = { editMode = false }
        )
        return
    }

    WaveBackground {
    Scaffold(containerColor = Color.Transparent, snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Transaction", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                if (tx != null) {
                    IconButton(onClick = { editMode = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            if (!state.loaded) {
                Text("Loading…", modifier = Modifier.padding(16.dp))
            } else if (tx == null) {
                EmptyState("Transaction not found", "It may have been permanently deleted.")
            } else {
                NeonGlassCard(Modifier.fillMaxWidth()) {
                    Text(
                        text = when (tx.type) {
                            "INCOME" -> "+${formatMoney(tx.amountMinor, state.currencySymbol)}"
                            "EXPENSE" -> "-${formatMoney(tx.amountMinor, state.currencySymbol)}"
                            else -> formatMoney(tx.amountMinor, state.currencySymbol)
                        },
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (tx.type) {
                            "INCOME" -> Color(0xFF2E7D32)
                            "EXPENSE" -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Text(tx.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    LabeledRow("Type", tx.type.lowercase().replaceFirstChar { it.uppercase() })
                    LabeledRow("Date", formatDateTime(tx.dateEpochMillis))
                    LabeledRow("Account", state.account?.name ?: "—")
                    if (tx.type == "TRANSFER") {
                        LabeledRow("To account", state.toAccount?.name ?: "—")
                    }
                    LabeledRow("Category", state.category?.name ?: "—")
                    tx.subCategory?.let { LabeledRow("Subcategory", it) }
                    if (tx.paymentMethod.isNotBlank()) LabeledRow("Payment method", tx.paymentMethod)
                    if (tx.merchant.isNotBlank()) LabeledRow("Merchant", tx.merchant)
                    if (tx.reference.isNotBlank()) LabeledRow("Reference", tx.reference)
                    if (tx.description.isNotBlank()) LabeledRow("Description", tx.description)
                    if (tx.attachmentUri != null) LabeledRow("Receipt", "Attached")
                }

                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppOutlineButton(
                        text = "Duplicate",
                        onClick = {
                            detailViewModel.duplicate { newId, err ->
                                if (err != null) {
                                    error = err
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Duplicated")
                                        if (newId != null && newId > 0) onDuplicated(newId)
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    AppOutlineButton(
                        text = "Share",
                        onClick = {
                            val text = buildString {
                                append("HisabFlow — ${tx.title}\n")
                                append("Amount: ${formatMoney(tx.amountMinor, state.currencySymbol)}\n")
                                append("Type: ${tx.type}\n")
                                append("Date: ${formatDateTime(tx.dateEpochMillis)}\n")
                                append("Account: ${state.account?.name ?: "—"}\n")
                                if (tx.type == "TRANSFER") append("To: ${state.toAccount?.name ?: "—"}\n")
                                state.category?.let { append("Category: ${it.name}\n") }
                                if (tx.description.isNotBlank()) append("Note: ${tx.description}")
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(
                                Intent.createChooser(intent, "Share transaction")
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                error?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                }
                Spacer(Modifier.height(16.dp))
                AppButton(text = "Back to Transactions", onClick = onBack)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete transaction?",
            message = "This transaction will be moved to Recently Deleted, where you can restore it. Balances update right away.",
            confirmText = "Delete",
            onConfirm = {
                confirmDelete = false
                detailViewModel.delete { onBack() }
            },
            onDismiss = { confirmDelete = false }
        )
    }
}
