package com.rakibul.hisabflow.ui.screens.tools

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AmountField
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.ResultRow
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.ToolsViewModel
import com.rakibul.hisabflow.util.Calculators
import com.rakibul.hisabflow.util.formatMoney
import com.rakibul.hisabflow.util.parseAmountToMinorUnits

/**
 * Loan / EMI calculator. The EMI formula uses Double only for the rate math;
 * the EMI itself is rounded to minor units and every total goes through
 * FinanceCalculator via [Calculators].
 */
@Composable
fun LoanCalculatorScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    var principal by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("12") }
    var months by remember { mutableStateOf("12") }

    WaveBackground {
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Loan / EMI Calculator", onBack)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    "EMI = P × r × (1+r)^n / ((1+r)^n − 1), where r is the monthly rate.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            item {
                AmountField(
                    value = principal, onValueChange = { principal = it },
                    label = "Loan amount (principal)",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                AmountField(
                    value = rate, onValueChange = { rate = it },
                    label = "Annual interest rate (%)",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                AmountField(
                    value = months, onValueChange = { months = it },
                    label = "Duration (months)",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                val principalMinor = parseAmountToMinorUnits(principal)
                val ratePct = rate.toDoubleOrNull()
                val monthsCount = months.toIntOrNull() ?: 0
                if (principalMinor != null && ratePct != null && monthsCount > 0) {
                    val emi = Calculators.emi(principalMinor, ratePct, monthsCount)
                    val totalPaid = Calculators.loanTotalPaid(emi, monthsCount)
                    val totalInterest = Calculators.loanTotalInterest(totalPaid, principalMinor)
                    GlassCard(Modifier.fillMaxWidth()) {
                        ResultRow("Monthly EMI", formatMoney(emi, symbol), highlight = true)
                        ResultRow("Total you will pay", formatMoney(totalPaid, symbol))
                        ResultRow("Total interest", formatMoney(totalInterest, symbol))
                        ResultRow("Principal", formatMoney(principalMinor, symbol))
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
    }
}
