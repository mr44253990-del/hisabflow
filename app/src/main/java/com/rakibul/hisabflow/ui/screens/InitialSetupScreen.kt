package com.rakibul.hisabflow.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.theme.AppThemes
import com.rakibul.hisabflow.ui.viewmodel.SetupViewModel
import com.rakibul.hisabflow.util.Currency
import com.rakibul.hisabflow.util.parseAmountToMinorUnits
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * First-run setup: name, currency (default BDT), initial balance,
 * start date, default account and theme. Saves the profile, seeds
 * defaults and marks setup complete.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InitialSetupScreen(viewModel: SetupViewModel, onDone: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(Currency.BDT) }
    var currencyExpanded by remember { mutableStateOf(false) }
    var balanceText by remember { mutableStateOf("") }
    var theme by remember { mutableStateOf("Midnight Black") }
    var themeExpanded by remember { mutableStateOf(false) }
    var selectedAccountId by remember { mutableStateOf<Long?>(null) }
    var accountExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val accounts by viewModel.accounts.collectAsState()
    val startDate = remember { System.currentTimeMillis() }
    val startDateLabel = remember {
        SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(startDate))
    }

    WaveBackground {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Spacer(Modifier.height(24.dp))
        Text("Set up HisabFlow", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Tell us a little about yourself. You can change everything later in Settings.",
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(20.dp))

        SectionHeader("Your name")
        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text("Name") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        SectionHeader("Currency")
        ExposedDropdownMenuBox(
            expanded = currencyExpanded,
            onExpandedChange = { currencyExpanded = !currencyExpanded }
        ) {
            OutlinedTextField(
                value = "${currency.symbol} ${currency.code} — ${currency.name}",
                onValueChange = {}, readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(currencyExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor()
            )
            ExposedDropdownMenu(expanded = currencyExpanded, onDismissRequest = { currencyExpanded = false }) {
                Currency.ALL.forEach { c ->
                    DropdownMenuItem(
                        text = { Text("${c.symbol} ${c.code} — ${c.name}") },
                        onClick = { currency = c; currencyExpanded = false }
                    )
                }
            }
        }

        SectionHeader("Initial balance (optional)")
        OutlinedTextField(
            value = balanceText,
            onValueChange = { balanceText = it },
            label = { Text("Amount, e.g. 5000") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        SectionHeader("Start date")
        Text(startDateLabel, fontSize = 16.sp)

        SectionHeader("Default account")
        ExposedDropdownMenuBox(
            expanded = accountExpanded,
            onExpandedChange = { accountExpanded = !accountExpanded }
        ) {
            val selected = accounts.firstOrNull { it.id == selectedAccountId }
            OutlinedTextField(
                value = selected?.name ?: if (accounts.isEmpty()) "Loading accounts…" else "Choose an account",
                onValueChange = {}, readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(accountExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor()
            )
            ExposedDropdownMenu(expanded = accountExpanded, onDismissRequest = { accountExpanded = false }) {
                accounts.forEach { account ->
                    DropdownMenuItem(
                        text = { Text("${account.name} (${account.type})") },
                        onClick = { selectedAccountId = account.id; accountExpanded = false }
                    )
                }
            }
        }

        SectionHeader("Theme")
        ExposedDropdownMenuBox(
            expanded = themeExpanded,
            onExpandedChange = { themeExpanded = !themeExpanded }
        ) {
            OutlinedTextField(
                value = theme, onValueChange = {}, readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(themeExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor()
            )
            ExposedDropdownMenu(expanded = themeExpanded, onDismissRequest = { themeExpanded = false }) {
                AppThemes.forEach { t ->
                    DropdownMenuItem(
                        text = { Text(t.name) },
                        onClick = { theme = t.name; themeExpanded = false }
                    )
                }
            }
        }

        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
        }
        Spacer(Modifier.height(28.dp))
        AppButton("Finish Setup", onClick = {
            if (name.isBlank()) {
                error = "Please enter your name."
                return@AppButton
            }
            val balanceMinor = if (balanceText.isBlank()) {
                0L
            } else {
                parseAmountToMinorUnits(balanceText) ?: run {
                    error = "Initial balance is not a valid amount."
                    return@AppButton
                }
            }
            error = null
            viewModel.completeSetup(
                name = name,
                currencyCode = currency.code,
                initialBalanceMinor = balanceMinor,
                startDateEpoch = startDate,
                defaultAccountId = selectedAccountId ?: accounts.firstOrNull()?.id,
                theme = theme,
                onDone = onDone
            )
        })
        Spacer(Modifier.height(16.dp))
    }
    }
}
