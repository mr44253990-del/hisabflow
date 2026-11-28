package com.rakibul.hisabflow.ui.screens.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AmountField
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.DateField
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.ResultRow
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.ToolsViewModel
import com.rakibul.hisabflow.util.Calculators
import com.rakibul.hisabflow.util.Currency
import com.rakibul.hisabflow.util.formatMoney
import com.rakibul.hisabflow.util.parseAmountToMinorUnits

@Composable
private fun ToolScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    WaveBackground {
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(title, onBack)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { content() }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
    }
}

/** Editable list of amounts with a live total — shared by several tools. */
@Composable
private fun AmountListEditor(
    title: String,
    amounts: MutableList<String>,
    symbol: String
) {
    var newAmount by remember { mutableStateOf("") }
    SectionHeader(title)
    if (amounts.isEmpty()) {
        EmptyState("No amounts yet", "Add your first amount below.")
    }
    amounts.forEachIndexed { index, value ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            AmountField(
                value = value,
                onValueChange = { amounts[index] = it },
                label = "Amount ${index + 1}",
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { amounts.removeAt(index) }) {
                Icon(Icons.Filled.Delete, contentDescription = "Remove amount")
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        AmountField(
            value = newAmount,
            onValueChange = { newAmount = it },
            label = "New amount",
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = {
            if (parseAmountToMinorUnits(newAmount) != null) {
                amounts.add(newAmount)
                newAmount = ""
            }
        }) { Text("Add") }
    }
    val valid = amounts.mapNotNull { parseAmountToMinorUnits(it) }
    Spacer(Modifier.height(12.dp))
    GlassCard(Modifier.fillMaxWidth()) {
        ResultRow("Items", valid.size.toString())
        ResultRow("Total", formatMoney(Calculators.sumAmounts(valid), symbol), highlight = true)
    }
}

@Composable
fun ExpenseCalculatorScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    val amounts = remember { mutableStateListOf<String>() }
    ToolScaffold("Expense Calculator", onBack) {
        AmountListEditor("Expenses", amounts, symbol)
    }
}

@Composable
fun IncomeCalculatorScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    val amounts = remember { mutableStateListOf<String>() }
    ToolScaffold("Income Calculator", onBack) {
        AmountListEditor("Incomes", amounts, symbol)
    }
}

@Composable
fun PercentageCalculatorScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    var percent by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var part by remember { mutableStateOf("") }
    var whole by remember { mutableStateOf("") }
    ToolScaffold("Percentage Calculator", onBack) {
        SectionHeader("X% of Y")
        AmountField(value = percent, onValueChange = { percent = it }, label = "Percentage (%)", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = amount, onValueChange = { amount = it }, label = "Amount (Y)", modifier = Modifier.fillMaxWidth())
        val pct = percent.toDoubleOrNull()
        val yMinor = parseAmountToMinorUnits(amount)
        if (pct != null && yMinor != null) {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                ResultRow(
                    "$pct% of ${formatMoney(yMinor, symbol)}",
                    formatMoney(Calculators.percentOf(pct, yMinor), symbol),
                    highlight = true
                )
            }
        }
        SectionHeader("X is what % of Y?")
        AmountField(value = part, onValueChange = { part = it }, label = "Part (X)", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = whole, onValueChange = { whole = it }, label = "Whole (Y)", modifier = Modifier.fillMaxWidth())
        val partMinor = parseAmountToMinorUnits(part)
        val wholeMinor = parseAmountToMinorUnits(whole)
        if (partMinor != null && wholeMinor != null) {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                ResultRow(
                    "Percentage",
                    "%.2f%%".format(Calculators.whatPercent(partMinor, wholeMinor)),
                    highlight = true
                )
            }
        }
    }
}

@Composable
fun SplitBillScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    var total by remember { mutableStateOf("") }
    var people by remember { mutableStateOf("2") }
    var tip by remember { mutableStateOf("0") }
    ToolScaffold("Split Bill", onBack) {
        AmountField(value = total, onValueChange = { total = it }, label = "Total bill", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = people, onValueChange = { people = it }, label = "Number of people", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = tip, onValueChange = { tip = it }, label = "Tip (%) — optional", modifier = Modifier.fillMaxWidth())
        val totalMinor = parseAmountToMinorUnits(total)
        val peopleCount = people.toIntOrNull() ?: 0
        val tipPct = tip.toDoubleOrNull() ?: 0.0
        if (totalMinor != null && peopleCount > 0) {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                ResultRow("Tip", formatMoney(Calculators.tipAmount(totalMinor, tipPct), symbol))
                ResultRow(
                    "Total with tip",
                    formatMoney(totalMinor + Calculators.tipAmount(totalMinor, tipPct), symbol)
                )
                ResultRow(
                    "Per person ($peopleCount people)",
                    formatMoney(Calculators.splitBill(totalMinor, peopleCount, tipPct), symbol),
                    highlight = true
                )
            }
        }
    }
}

@Composable
fun SavingsCalculatorScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    var monthly by remember { mutableStateOf("") }
    var months by remember { mutableStateOf("12") }
    var target by remember { mutableStateOf("") }
    ToolScaffold("Savings Calculator", onBack) {
        AmountField(value = monthly, onValueChange = { monthly = it }, label = "Monthly saving", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = months, onValueChange = { months = it }, label = "Number of months", modifier = Modifier.fillMaxWidth())
        val monthlyMinor = parseAmountToMinorUnits(monthly)
        val monthsCount = months.toIntOrNull() ?: 0
        if (monthlyMinor != null && monthsCount > 0) {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                ResultRow(
                    "Total saved in $monthsCount months",
                    formatMoney(Calculators.savingsTotal(monthlyMinor, monthsCount), symbol),
                    highlight = true
                )
            }
        }
        SectionHeader("How long to reach a target?")
        AmountField(value = target, onValueChange = { target = it }, label = "Target amount", modifier = Modifier.fillMaxWidth())
        val targetMinor = parseAmountToMinorUnits(target)
        if (monthlyMinor != null && targetMinor != null) {
            val needed = Calculators.monthsToReachTarget(targetMinor, monthlyMinor)
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                ResultRow("Months needed", needed.toString())
                ResultRow(
                    "Estimated date",
                    com.rakibul.hisabflow.ui.components.formatDate(
                        Calculators.dateAfterMonths(System.currentTimeMillis(), needed)
                    )
                )
            }
        }
    }
}

@Composable
fun DailySpendingScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    var budget by remember { mutableStateOf("") }
    var spent by remember { mutableStateOf("") }
    ToolScaffold("Daily Spending Calculator", onBack) {
        Text(
            "Your monthly budget divided by the days left in this month.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        )
        AmountField(value = budget, onValueChange = { budget = it }, label = "Monthly budget", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = spent, onValueChange = { spent = it }, label = "Already spent this month", modifier = Modifier.fillMaxWidth())
        val budgetMinor = parseAmountToMinorUnits(budget) ?: 0L
        val spentMinor = parseAmountToMinorUnits(spent) ?: 0L
        val remaining = (budgetMinor - spentMinor).coerceAtLeast(0L)
        val daysLeft = Calculators.daysLeftInMonth(System.currentTimeMillis())
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            ResultRow("Days left in month", daysLeft.toString())
            ResultRow("Remaining budget", formatMoney(remaining, symbol))
            ResultRow(
                "You can spend per day",
                formatMoney(Calculators.dailyAllowance(remaining, daysLeft), symbol),
                highlight = true
            )
        }
    }
}

@Composable
fun MonthlyBudgetScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    var income by remember { mutableStateOf("") }
    val planned = remember { mutableStateListOf<String>() }
    ToolScaffold("Monthly Budget Calculator", onBack) {
        AmountField(value = income, onValueChange = { income = it }, label = "Monthly income", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        AmountListEditor("Planned expenses", planned, symbol)
        val incomeMinor = parseAmountToMinorUnits(income)
        val plannedValid = planned.mapNotNull { parseAmountToMinorUnits(it) }
        if (incomeMinor != null) {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                ResultRow("Income", formatMoney(incomeMinor, symbol))
                ResultRow(
                    "Planned expenses",
                    formatMoney(Calculators.sumAmounts(plannedValid), symbol)
                )
                ResultRow(
                    "Remaining",
                    formatMoney(
                        Calculators.monthlyBudgetRemaining(incomeMinor, plannedValid), symbol
                    ),
                    highlight = true
                )
            }
        }
    }
}

@Composable
fun ProfitLossScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    var cost by remember { mutableStateOf("") }
    var selling by remember { mutableStateOf("") }
    ToolScaffold("Profit / Loss Calculator", onBack) {
        AmountField(value = cost, onValueChange = { cost = it }, label = "Cost price", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = selling, onValueChange = { selling = it }, label = "Selling price", modifier = Modifier.fillMaxWidth())
        val costMinor = parseAmountToMinorUnits(cost)
        val sellingMinor = parseAmountToMinorUnits(selling)
        if (costMinor != null && sellingMinor != null) {
            val result = Calculators.profitOrLoss(costMinor, sellingMinor)
            val pct = Calculators.profitOrLossPercent(costMinor, sellingMinor)
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                ResultRow(
                    if (result >= 0) "Profit" else "Loss",
                    formatMoney(kotlin.math.abs(result), symbol),
                    highlight = true
                )
                ResultRow("Percentage", "%.2f%%".format(pct))
            }
        }
    }
}

@Composable
fun DateCalculatorScreen(onBack: () -> Unit) {
    var start by remember { mutableStateOf(System.currentTimeMillis()) }
    var end by remember { mutableStateOf(System.currentTimeMillis()) }
    ToolScaffold("Date Calculator", onBack) {
        DateField(label = "Start date", valueMillis = start, onChange = { start = it })
        Spacer(Modifier.height(8.dp))
        DateField(label = "End date", valueMillis = end, onChange = { end = it })
        val days = Calculators.daysBetween(start, end)
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            ResultRow("Days between", days.toString(), highlight = true)
            ResultRow("Weeks", "%.1f".format(days / 7.0))
            ResultRow("Months (approx.)", "%.1f".format(days / 30.44))
        }
    }
}

@Composable
fun CurrencyConverterScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var from by remember { mutableStateOf(Currency.BDT) }
    var to by remember { mutableStateOf(Currency.USD) }
    ToolScaffold("Currency Converter", onBack) {
        Text(
            "Offline — last-known rate, not live. Rates are approximate and may be " +
                "out of date. No network is used.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.error
        )
        AmountField(value = amount, onValueChange = { amount = it }, label = "Amount", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        DropdownField(
            label = "From currency",
            options = Currency.ALL,
            selected = from,
            onSelected = { from = it },
            labelOf = { "${it.code} — ${it.name}" },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        DropdownField(
            label = "To currency",
            options = Currency.ALL,
            selected = to,
            onSelected = { to = it },
            labelOf = { "${it.code} — ${it.name}" },
            modifier = Modifier.fillMaxWidth()
        )
        val amountMinor = parseAmountToMinorUnits(amount)
        if (amountMinor != null) {
            val converted = Calculators.convertCurrency(amountMinor, from.code, to.code)
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                ResultRow(
                    "${formatMoney(amountMinor, from.symbol)} in ${to.code}",
                    formatMoney(converted, to.symbol),
                    highlight = true
                )
                ResultRow(
                    "Rate used (offline)",
                    "1 ${from.code} = %.4f ${to.code}".format(
                        (Calculators.STATIC_RATES_BDT_PER_UNIT[from.code] ?: 1.0) /
                            (Calculators.STATIC_RATES_BDT_PER_UNIT[to.code] ?: 1.0)
                    )
                )
            }
        }
    }
}

@Composable
fun QuickAmountScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val symbol by viewModel.currencySymbol.collectAsState()
    val entries = remember { mutableStateListOf<Long>() }
    var custom by remember { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }
    val quickValues = listOf(10L, 50L, 100L, 500L, 1000L, 5000L)
    ToolScaffold("Quick Amount Entry", onBack) {
        Text(
            "Tap amounts to add them up fast. Copy the total into any calculator.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickValues.take(3).forEach { value ->
                OutlinedButton(
                    onClick = { entries.add(value * 100L) },
                    modifier = Modifier.weight(1f)
                ) { Text(formatMoney(value * 100L, symbol)) }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickValues.drop(3).forEach { value ->
                OutlinedButton(
                    onClick = { entries.add(value * 100L) },
                    modifier = Modifier.weight(1f)
                ) { Text(formatMoney(value * 100L, symbol)) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AmountField(
                value = custom,
                onValueChange = { custom = it },
                label = "Custom amount",
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = {
                parseAmountToMinorUnits(custom)?.let { entries.add(it); custom = "" }
            }) { Text("Add") }
        }
        if (entries.isEmpty()) {
            EmptyState("Nothing added yet", "Tap a quick amount or add a custom one.")
        } else {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                entries.forEachIndexed { index, minor ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(formatMoney(minor, symbol))
                        IconButton(onClick = { entries.removeAt(index) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove entry")
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            ResultRow(
                "Total (${entries.size} entries)",
                formatMoney(Calculators.sumAmounts(entries.toList()), symbol),
                highlight = true
            )
        }
        Spacer(Modifier.height(12.dp))
        AppButton(
            text = if (copied) "Copied!" else "Copy total",
            onClick = {
                val total = formatMoney(Calculators.sumAmounts(entries.toList()), symbol)
                val clipboard =
                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("HisabFlow total", total))
                copied = true
            }
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { entries.clear(); copied = false },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Clear all") }
    }
}

@Composable
fun ZakatCalculatorScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    var cash by remember { mutableStateOf("") }
    var gold by remember { mutableStateOf("") }
    var silver by remember { mutableStateOf("") }
    var business by remember { mutableStateOf("") }
    var nisab by remember { mutableStateOf("80000") }
    ToolScaffold("Zakat Calculator", onBack) {
        Text(
            "Zakat is 2.5% of zakatable wealth held for a lunar year, due only " +
                "when your wealth reaches the nisab threshold. Enter the nisab " +
                "value for your area (default 80,000).",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        )
        AmountField(value = cash, onValueChange = { cash = it }, label = "Cash in hand / bank", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = gold, onValueChange = { gold = it }, label = "Gold (current value)", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = silver, onValueChange = { silver = it }, label = "Silver (current value)", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = business, onValueChange = { business = it }, label = "Business goods / stock", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = nisab, onValueChange = { nisab = it }, label = "Nisab threshold", modifier = Modifier.fillMaxWidth())
        val wealth = Calculators.zakatableWealth(
            parseAmountToMinorUnits(cash) ?: 0L,
            parseAmountToMinorUnits(gold) ?: 0L,
            parseAmountToMinorUnits(silver) ?: 0L,
            parseAmountToMinorUnits(business) ?: 0L
        )
        val nisabMinor = parseAmountToMinorUnits(nisab) ?: 0L
        val due = Calculators.zakatDue(wealth, nisabMinor)
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            ResultRow("Cash", formatMoney(parseAmountToMinorUnits(cash) ?: 0L, symbol))
            ResultRow("Gold", formatMoney(parseAmountToMinorUnits(gold) ?: 0L, symbol))
            ResultRow("Silver", formatMoney(parseAmountToMinorUnits(silver) ?: 0L, symbol))
            ResultRow("Business", formatMoney(parseAmountToMinorUnits(business) ?: 0L, symbol))
            ResultRow("Total zakatable wealth", formatMoney(wealth, symbol))
            ResultRow("Nisab", formatMoney(nisabMinor, symbol))
            if (wealth < nisabMinor) {
                ResultRow("Zakat due", "No zakat — below nisab", highlight = true)
            } else {
                ResultRow("Zakat due (2.5%)", formatMoney(due, symbol), highlight = true)
            }
        }
    }
}

@Composable
fun SalaryBreakdownScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    var gross by remember { mutableStateOf("") }
    ToolScaffold("Salary Breakdown", onBack) {
        Text(
            "Splits a monthly gross salary into the standard Bangladeshi pay " +
                "structure: basic 60% of gross, house rent 50% of basic, " +
                "medical 10% of basic, conveyance 5% of basic. The tax is a " +
                "rough estimate from the 350,000 annual tax-free threshold — " +
                "not your real payslip or tax return.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        )
        AmountField(value = gross, onValueChange = { gross = it }, label = "Monthly gross salary", modifier = Modifier.fillMaxWidth())
        val grossMinor = parseAmountToMinorUnits(gross)
        if (grossMinor != null) {
            val b = Calculators.salaryBreakdown(grossMinor)
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                ResultRow("Gross salary", formatMoney(b.grossMinor, symbol))
                ResultRow("Basic (60%)", formatMoney(b.basicMinor, symbol))
                ResultRow("House rent (50% of basic)", formatMoney(b.houseRentMinor, symbol))
                ResultRow("Medical (10% of basic)", formatMoney(b.medicalMinor, symbol))
                ResultRow("Conveyance (5% of basic)", formatMoney(b.conveyanceMinor, symbol))
                ResultRow("Other allowances", formatMoney(b.otherAllowancesMinor, symbol))
                ResultRow("Tax estimate (monthly)", formatMoney(b.taxMinor, symbol))
                ResultRow("Net salary", formatMoney(b.netMinor, symbol), highlight = true)
            }
        }
    }
}

@Composable
fun CompoundInterestScreen(viewModel: ToolsViewModel, onBack: () -> Unit) {
    val symbol by viewModel.currencySymbol.collectAsState()
    var principal by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("10") }
    var years by remember { mutableStateOf("5") }
    var frequency by remember { mutableStateOf("Yearly") }
    val frequencies = listOf("Yearly" to 1, "Half-yearly" to 2, "Quarterly" to 4, "Monthly" to 12)
    ToolScaffold("Compound Interest", onBack) {
        AmountField(value = principal, onValueChange = { principal = it }, label = "Principal amount", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = rate, onValueChange = { rate = it }, label = "Annual interest rate (%)", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AmountField(value = years, onValueChange = { years = it }, label = "Years", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        DropdownField(
            label = "Compounding",
            options = frequencies.map { it.first },
            selected = frequency,
            onSelected = { frequency = it },
            labelOf = { it },
            modifier = Modifier.fillMaxWidth()
        )
        val principalMinor = parseAmountToMinorUnits(principal)
        val ratePct = rate.toDoubleOrNull()
        val yearsCount = years.toIntOrNull() ?: 0
        val compounds = frequencies.firstOrNull { it.first == frequency }?.second ?: 1
        if (principalMinor != null && ratePct != null && yearsCount > 0) {
            val result = Calculators.compoundInterest(principalMinor, ratePct, yearsCount, compounds)
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                ResultRow("Principal", formatMoney(result.principalMinor, symbol))
                ResultRow("Maturity value", formatMoney(result.maturityMinor, symbol), highlight = true)
                ResultRow("Interest earned", formatMoney(result.interestMinor, symbol))
                ResultRow("Growth", "%.1f%%".format(
                    if (result.principalMinor > 0) {
                        result.interestMinor.toDouble() / result.principalMinor.toDouble() * 100.0
                    } else 0.0
                ))
            }
            if (result.yearlyBalancesMinor.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                SectionHeader("Balance at the end of each year")
                GlassCard(Modifier.fillMaxWidth()) {
                    result.yearlyBalancesMinor.forEachIndexed { index, balance ->
                        ResultRow("Year ${index + 1}", formatMoney(balance, symbol))
                    }
                }
            }
        }
    }
}
