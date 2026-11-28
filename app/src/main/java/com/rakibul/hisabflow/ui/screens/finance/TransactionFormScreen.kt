package com.rakibul.hisabflow.ui.screens.finance

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.AppOutlineButton
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.PAYMENT_METHODS
import com.rakibul.hisabflow.ui.viewmodel.TransactionFormViewModel
import com.rakibul.hisabflow.util.parseAmountToMinorUnits
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class TransactionFormMode { ADD_INCOME, ADD_EXPENSE, EDIT }

/**
 * Full income/expense form, also used for editing (prefilled from [existing]).
 * Amount is strictly validated (> 0, max 2 decimals) via
 * Money.parseAmountToMinorUnits; errors show inline and never crash.
 * Receipts use the Android Photo Picker — no storage permission needed —
 * and only the returned URI string is stored.
 */
@Composable
fun TransactionFormScreen(
    viewModel: TransactionFormViewModel,
    mode: TransactionFormMode,
    existing: Transaction? = null,
    prefillDateMillis: Long? = null,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val isIncome = when (mode) {
        TransactionFormMode.ADD_INCOME -> true
        TransactionFormMode.ADD_EXPENSE -> false
        TransactionFormMode.EDIT -> existing?.type == "INCOME"
    }
    val type = if (isIncome) "INCOME" else "EXPENSE"
    val title = when (mode) {
        TransactionFormMode.ADD_INCOME -> "Add Income"
        TransactionFormMode.ADD_EXPENSE -> "Add Expense"
        TransactionFormMode.EDIT -> "Edit ${if (isIncome) "Income" else "Expense"}"
    }

    val accounts by viewModel.accounts.collectAsState()
    val categories by if (isIncome) viewModel.incomeCategories.collectAsState()
    else viewModel.expenseCategories.collectAsState()
    val defaultAccountId by viewModel.defaultAccountId.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    var amountText by remember(existing) {
        mutableStateOf(
            // Plain "1234.56" (no grouping commas): parseAmountToMinorUnits
            // only accepts digits with an optional decimal point.
            existing?.let { "${it.amountMinor / 100}.${(it.amountMinor % 100).toString().padStart(2, '0')}" } ?: ""
        )
    }
    var titleText by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var categoryId by remember(existing) { mutableStateOf(existing?.categoryId) }
    var subCategory by remember(existing) { mutableStateOf(existing?.subCategory ?: "") }
    var accountId by remember(existing, accounts) {
        mutableStateOf(
            existing?.accountId
                ?: defaultAccountId
                ?: accounts.firstOrNull()?.id
        )
    }
    var dateEpochMillis by remember(existing) {
        mutableStateOf(existing?.dateEpochMillis ?: prefillDateMillis ?: System.currentTimeMillis())
    }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var paymentMethod by remember(existing) {
        mutableStateOf(existing?.paymentMethod?.takeIf { it.isNotBlank() } ?: "Cash")
    }
    var merchant by remember(existing) { mutableStateOf(existing?.merchant ?: "") }
    var reference by remember(existing) { mutableStateOf(existing?.reference ?: "") }
    var attachmentUri by remember(existing) { mutableStateOf(existing?.attachmentUri) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Photo Picker: returns a content URI, no storage permission needed.
    val pickReceipt = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) attachmentUri = uri.toString()
    }

    WaveBackground {
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))

            SectionHeader("Amount ($currencySymbol)")
            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    amountError = if (it.isBlank()) null
                    else if (parseAmountToMinorUnits(it) == null)
                        "Enter a valid amount greater than 0 (max 2 decimal places)."
                    else null
                },
                label = { Text("Amount, e.g. 500") },
                singleLine = true,
                isError = amountError != null,
                supportingText = amountError?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            SectionHeader("Title")
            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                label = { Text(if (isIncome) "e.g. Salary" else "e.g. Lunch") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            SectionHeader("Category")
            CategoryDropdown(
                categories = categories,
                selectedId = categoryId,
                onSelect = { categoryId = it },
                type = type,
                onCategoryCreated = { categoryId = it },
                onCreateCategory = { name, iconKey, colorArgb, onResult ->
                    viewModel.createCategory(name, type, iconKey, colorArgb, onResult)
                }
            )

            SectionHeader("Subcategory (optional)")
            OutlinedTextField(
                value = subCategory,
                onValueChange = { subCategory = it },
                label = { Text("e.g. Office lunch") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            SectionHeader("Account")
            AccountDropdown(
                accounts = accounts,
                selectedId = accountId,
                onSelect = { accountId = it }
            )

            SectionHeader("Date & time")
            DateTimeField(dateEpochMillis = dateEpochMillis, onChange = { dateEpochMillis = it })

            SectionHeader("Payment method")
            PickerDropdown(
                label = "Payment method",
                selectedText = paymentMethod,
                options = PAYMENT_METHODS,
                optionText = { it },
                onSelect = { paymentMethod = it }
            )

            if (!isIncome) {
                SectionHeader("Merchant / shop (optional)")
                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it },
                    label = { Text("e.g. Shwapno") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SectionHeader("Reference (optional)")
            OutlinedTextField(
                value = reference,
                onValueChange = { reference = it },
                label = { Text("e.g. Transaction ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            SectionHeader("Description (optional)")
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Note about this transaction") },
                modifier = Modifier.fillMaxWidth()
            )

            SectionHeader("Receipt (optional)")
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                AppOutlineButton(
                    text = if (attachmentUri == null) "Attach receipt photo" else "Change receipt photo",
                    onClick = {
                        pickReceipt.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                if (attachmentUri != null) {
                    IconButton(onClick = { attachmentUri = null }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove receipt")
                    }
                }
            }
            if (attachmentUri != null) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null)
                    Text(
                        "Receipt attached",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            }

            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
            }
            Spacer(Modifier.height(20.dp))
            AppButton(
                text = if (mode == TransactionFormMode.EDIT) "Save Changes" else "Save",
                onClick = {
                    if (saving) return@AppButton
                    saving = true
                    val onResult: (String?) -> Unit = { resultError ->
                        saving = false
                        if (resultError == null) {
                            error = null
                            scope.launch {
                                snackbarHostState.showSnackbar("Saved successfully")
                                delay(400)
                                onSaved()
                            }
                        } else {
                            error = resultError
                        }
                    }
                    if (mode == TransactionFormMode.EDIT && existing != null) {
                        viewModel.updateTransaction(
                            existing = existing,
                            amountText = amountText,
                            title = titleText,
                            categoryId = categoryId,
                            subCategory = subCategory,
                            accountId = accountId,
                            dateEpochMillis = dateEpochMillis,
                            description = description,
                            paymentMethod = paymentMethod,
                            merchant = merchant,
                            reference = reference,
                            attachmentUri = attachmentUri,
                            onResult = onResult
                        )
                    } else {
                        viewModel.saveTransaction(
                            type = type,
                            amountText = amountText,
                            title = titleText,
                            categoryId = categoryId,
                            subCategory = subCategory,
                            accountId = accountId,
                            dateEpochMillis = dateEpochMillis,
                            description = description,
                            paymentMethod = paymentMethod,
                            merchant = merchant,
                            reference = reference,
                            attachmentUri = attachmentUri,
                            onResult = onResult
                        )
                    }
                }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
    }
}
