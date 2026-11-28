package com.rakibul.hisabflow.ui.screens.finance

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.ACCOUNT_TYPES
import com.rakibul.hisabflow.ui.viewmodel.AccountsViewModel
import com.rakibul.hisabflow.util.parseAmountToMinorUnits

/** Add a new account: name, type, opening balance, colour + icon. */
@Composable
fun AddAccountScreen(
    viewModel: AccountsViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("Cash") }
    var openingBalanceText by remember { mutableStateOf("") }
    var colorArgb by remember { mutableStateOf(FINANCE_COLORS[5]) }
    var iconKey by remember { mutableStateOf("wallet") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    WaveBackground {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Add Account", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))

        SectionHeader("Account name")
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("e.g. Cash, DBBL, bKash Personal") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        SectionHeader("Account type")
        PickerDropdown(
            label = "Type",
            selectedText = type,
            options = ACCOUNT_TYPES,
            optionText = { it },
            onSelect = { type = it }
        )

        SectionHeader("Opening balance (optional)")
        OutlinedTextField(
            value = openingBalanceText,
            onValueChange = { openingBalanceText = it },
            label = { Text("Amount, e.g. 5000") },
            singleLine = true,
            isError = openingBalanceText.isNotBlank() &&
                parseAmountToMinorUnits(openingBalanceText) == null,
            supportingText = {
                if (openingBalanceText.isNotBlank() &&
                    parseAmountToMinorUnits(openingBalanceText) == null
                ) Text("Enter a valid amount greater than 0 (max 2 decimal places).")
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )

        SectionHeader("Icon")
        IconPickerRow(selected = iconKey, onSelect = { iconKey = it }, keys = ACCOUNT_ICON_KEYS)

        Spacer(Modifier.height(16.dp))
        SectionHeader("Colour")
        ColorPickerRow(selected = colorArgb, onSelect = { colorArgb = it })

        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
        }
        Spacer(Modifier.height(20.dp))
        AppButton(
            text = "Add Account",
            onClick = {
                if (saving) return@AppButton
                saving = true
                viewModel.addAccount(
                    name = name,
                    type = type,
                    openingBalanceText = openingBalanceText,
                    colorArgb = colorArgb,
                    iconKey = iconKey
                ) { resultError ->
                    saving = false
                    if (resultError == null) onSaved() else error = resultError
                }
            }
        )
        Spacer(Modifier.height(24.dp))
    }
    }
}
