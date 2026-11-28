package com.rakibul.hisabflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.Category
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.domain.FinanceCalculator
import com.rakibul.hisabflow.util.Currency
import com.rakibul.hisabflow.util.parseAmountToMinorUnits
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Payment methods offered on the income/expense forms. */
val PAYMENT_METHODS = listOf("Cash", "bKash", "Nagad", "Bank", "Card", "Other")

/**
 * Backing ViewModel for the add/edit income & expense forms and for Quick
 * Entry. Field state lives in the composable (same pattern as
 * InitialSetupScreen); this VM owns the repository data and the save.
 * Amounts are validated with Money.parseAmountToMinorUnits — never parsed
 * inline — and every save goes through FinanceCalculator.isValidAmount.
 */
class TransactionFormViewModel(
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    /** Non-archived accounts only — archived accounts never appear in pickers. */
    val accounts: StateFlow<List<Account>> = accountRepository.getActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val incomeCategories: StateFlow<List<Category>> =
        categoryRepository.getByType("INCOME")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val expenseCategories: StateFlow<List<Category>> =
        categoryRepository.getByType("EXPENSE")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Default account from the setup profile, if one was chosen. */
    val defaultAccountId: StateFlow<Long?> =
        settingsRepository.profile
            .combine(accounts) { profile, _ -> profile?.defaultAccountId }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val currencySymbol: StateFlow<String> = settingsRepository.currencyCode
        .combine(accounts) { code, _ -> Currency.fromCode(code).symbol }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Currency.BDT.symbol)

    /**
     * Validates and saves a new income/expense transaction.
     * Calls [onResult] with null on success, or an error message to show inline.
     */
    fun saveTransaction(
        type: String,
        amountText: String,
        title: String,
        categoryId: Long?,
        subCategory: String,
        accountId: Long?,
        dateEpochMillis: Long,
        description: String,
        paymentMethod: String,
        merchant: String,
        reference: String,
        attachmentUri: String?,
        onResult: (String?) -> Unit
    ) {
        val amountMinor = parseAmountToMinorUnits(amountText)
        if (amountMinor == null || !FinanceCalculator.isValidAmount(amountMinor)) {
            onResult("Enter a valid amount greater than 0 (max 2 decimal places).")
            return
        }
        if (title.isBlank()) {
            onResult("Enter a title.")
            return
        }
        if (accountId == null) {
            onResult("Choose an account first (add one from Accounts if needed).")
            return
        }
        viewModelScope.launch {
            try {
                transactionRepository.add(
                    Transaction(
                        type = type,
                        amountMinor = amountMinor,
                        title = title.trim(),
                        categoryId = categoryId,
                        subCategory = subCategory.trim().takeIf { it.isNotBlank() },
                        accountId = accountId,
                        dateEpochMillis = dateEpochMillis,
                        description = description.trim(),
                        paymentMethod = paymentMethod,
                        merchant = merchant.trim(),
                        reference = reference.trim(),
                        attachmentUri = attachmentUri
                    )
                )
                onResult(null)
            } catch (e: Exception) {
                onResult("Could not save: ${e.message ?: "unknown error"}")
            }
        }
    }

    /** Same as [saveTransaction] but updates an existing row (edit form). */
    fun updateTransaction(
        existing: Transaction,
        amountText: String,
        title: String,
        categoryId: Long?,
        subCategory: String,
        accountId: Long?,
        dateEpochMillis: Long,
        description: String,
        paymentMethod: String,
        merchant: String,
        reference: String,
        attachmentUri: String?,
        onResult: (String?) -> Unit
    ) {
        val amountMinor = parseAmountToMinorUnits(amountText)
        if (amountMinor == null || !FinanceCalculator.isValidAmount(amountMinor)) {
            onResult("Enter a valid amount greater than 0 (max 2 decimal places).")
            return
        }
        if (title.isBlank()) {
            onResult("Enter a title.")
            return
        }
        if (accountId == null) {
            onResult("Choose an account.")
            return
        }
        viewModelScope.launch {
            try {
                transactionRepository.update(
                    existing.copy(
                        amountMinor = amountMinor,
                        title = title.trim(),
                        categoryId = categoryId,
                        subCategory = subCategory.trim().takeIf { it.isNotBlank() },
                        accountId = accountId,
                        dateEpochMillis = dateEpochMillis,
                        description = description.trim(),
                        paymentMethod = paymentMethod,
                        merchant = merchant.trim(),
                        reference = reference.trim(),
                        attachmentUri = attachmentUri
                    )
                )
                onResult(null)
            } catch (e: Exception) {
                onResult("Could not save: ${e.message ?: "unknown error"}")
            }
        }
    }

    /**
     * Quick Entry: a fast expense with just amount + title + category.
     * Defaults to today/now and the default (or first) account.
     */
    fun saveQuickExpense(
        amountText: String,
        title: String,
        categoryId: Long?,
        onResult: (String?) -> Unit
    ) {
        val amountMinor = parseAmountToMinorUnits(amountText)
        if (amountMinor == null || !FinanceCalculator.isValidAmount(amountMinor)) {
            onResult("Enter a valid amount greater than 0.")
            return
        }
        if (title.isBlank()) {
            onResult("Enter a title.")
            return
        }
        val accountId = defaultAccountId.value ?: accounts.value.firstOrNull()?.id
        if (accountId == null) {
            onResult("No account yet — add one from Accounts first.")
            return
        }
        viewModelScope.launch {
            try {
                transactionRepository.add(
                    Transaction(
                        type = "EXPENSE",
                        amountMinor = amountMinor,
                        title = title.trim(),
                        categoryId = categoryId,
                        accountId = accountId,
                        dateEpochMillis = System.currentTimeMillis(),
                        paymentMethod = "Cash"
                    )
                )
                onResult(null)
            } catch (e: Exception) {
                onResult("Could not save: ${e.message ?: "unknown error"}")
            }
        }
    }

    /** Creates a category inline from the picker; returns its new id. */
    fun createCategory(
        name: String,
        type: String,
        iconKey: String,
        colorArgb: Int,
        onResult: (Long?, String?) -> Unit
    ) {
        if (name.isBlank()) {
            onResult(null, "Enter a category name.")
            return
        }
        viewModelScope.launch {
            try {
                val id = categoryRepository.add(
                    Category(name = name.trim(), type = type, iconKey = iconKey, colorArgb = colorArgb)
                )
                onResult(id, null)
            } catch (e: Exception) {
                onResult(null, "Could not create category: ${e.message ?: "unknown error"}")
            }
        }
    }
}
