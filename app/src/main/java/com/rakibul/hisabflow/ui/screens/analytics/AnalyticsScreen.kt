package com.rakibul.hisabflow.ui.screens.analytics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.DateField
import com.rakibul.hisabflow.ui.components.DonutChart
import com.rakibul.hisabflow.ui.components.DonutSlice
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.LegendDot
import com.rakibul.hisabflow.ui.components.MonthPickerRow
import com.rakibul.hisabflow.ui.components.MonthlyBarChart
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.TrendLineChart
import com.rakibul.hisabflow.ui.viewmodel.AnalyticsViewModel
import com.rakibul.hisabflow.util.formatMoney
import java.util.Calendar
import kotlin.math.roundToInt

private enum class AnalyticsTab { MONTH, YEAR, CATEGORY, RANGE }

@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel) {
    val state by viewModel.uiState.collectAsState()
    val monthMillis by viewModel.selectedMonth.collectAsState()
    val dayMillis by viewModel.selectedDate.collectAsState()
    val rangeStart by viewModel.rangeStart.collectAsState()
    val rangeEnd by viewModel.rangeEnd.collectAsState()
    var tab by remember { mutableStateOf(AnalyticsTab.MONTH) }
    var selectedBar by remember { mutableStateOf<Int?>(null) }
    var selectedSlice by remember { mutableStateOf<Int?>(null) }
    var selectedTrend by remember { mutableStateOf<Int?>(null) }
    var categoryType by remember { mutableStateOf("EXPENSE") }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Analysis", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                AnalyticsTab.values().forEach { t ->
                    FilterChip(
                        selected = tab == t,
                        onClick = { tab = t },
                        label = { Text(t.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
        }

        when (tab) {
            AnalyticsTab.MONTH -> {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        MonthPickerRow(monthMillis, onMonthChange = { viewModel.setMonth(it) })
                        Spacer(Modifier.height(8.dp))
                        StatRow("Total income", state.income, state.currencySymbol, MaterialTheme.colorScheme.primary)
                        StatRow("Total expense", state.expense, state.currencySymbol, MaterialTheme.colorScheme.error)
                        StatRow("Net savings", state.netSavings, state.currencySymbol, MaterialTheme.colorScheme.onSurface)
                        Text(
                            "Savings rate: ${(state.savingsRate * 100).roundToInt()}%",
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                        )
                        Text("Avg daily expense: ${formatMoney(state.avgDailyExpense, state.currencySymbol)}", fontSize = 14.sp)
                        state.highestExpenseDayLabel?.let {
                            Text("Highest expense day: $it — ${formatMoney(state.highestExpenseDayAmount, state.currencySymbol)}", fontSize = 14.sp)
                        }
                        state.lowestExpenseDayLabel?.let {
                            Text("Lowest expense day: $it — ${formatMoney(state.lowestExpenseDayAmount, state.currencySymbol)}", fontSize = 14.sp)
                        }
                    }
                }
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        SectionHeader("Compared with last month")
                        Text("Income: ${changeText(state.incomeChangePct)} (was ${formatMoney(state.prevIncome, state.currencySymbol)})", fontSize = 14.sp)
                        Text("Expense: ${changeText(state.expenseChangePct)} (was ${formatMoney(state.prevExpense, state.currencySymbol)})", fontSize = 14.sp)
                        Spacer(Modifier.height(8.dp))
                        SectionHeader("Compared with the same month last year")
                        Text("Income: ${changeText(state.lastYearIncomeChangePct)} (was ${formatMoney(state.lastYearIncome, state.currencySymbol)})", fontSize = 14.sp)
                        Text("Expense: ${changeText(state.lastYearExpenseChangePct)} (was ${formatMoney(state.lastYearExpense, state.currencySymbol)})", fontSize = 14.sp)
                    }
                }
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        SectionHeader("Daily view")
                        DateField("Date", dayMillis, onChange = { viewModel.setDate(it) }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text("${state.dayLabel}", fontWeight = FontWeight.SemiBold)
                        StatRow("Income", state.dailyIncome, state.currencySymbol, MaterialTheme.colorScheme.primary)
                        StatRow("Expense", state.dailyExpense, state.currencySymbol, MaterialTheme.colorScheme.error)
                    }
                }
            }

            AnalyticsTab.YEAR -> {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("Year ${state.yearLabel} — income vs expense per month", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        MonthlyBarChart(
                            entries = state.yearBars,
                            selectedIndex = selectedBar,
                            onSelect = { selectedBar = it }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            LegendDot(MaterialTheme.colorScheme.primary, "Income")
                            LegendDot(MaterialTheme.colorScheme.error, "Expense")
                        }
                        selectedBar?.let { index ->
                            val bar = state.yearBars.getOrNull(index)
                            if (bar != null) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "${bar.label}: income ${formatMoney(bar.incomeMinor, state.currencySymbol)}, " +
                                        "expense ${formatMoney(bar.expenseMinor, state.currencySymbol)}",
                                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        SectionHeader("Expense trend (${state.yearLabel})")
                        val year = Calendar.getInstance().apply { timeInMillis = monthMillis }.get(Calendar.YEAR)
                        TrendLineChart(
                            points = state.yearBars.map { com.rakibul.hisabflow.ui.components.LinePoint(it.label, it.expenseMinor) },
                            selectedIndex = selectedTrend,
                            onSelect = { selectedTrend = it }
                        )
                        Text("Year: $year — tap a point to see that month's expense.", fontSize = 13.sp)
                        selectedTrend?.let { index ->
                            val bar = state.yearBars.getOrNull(index)
                            if (bar != null) {
                                Text("${bar.label} expense: ${formatMoney(bar.expenseMinor, state.currencySymbol)}", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            AnalyticsTab.CATEGORY -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = categoryType == "EXPENSE", onClick = { categoryType = "EXPENSE" }, label = { Text("Expense") })
                        FilterChip(selected = categoryType == "INCOME", onClick = { categoryType = "INCOME" }, label = { Text("Income") })
                    }
                }
                item {
                    val slices = if (categoryType == "EXPENSE") state.expenseSlices else state.incomeSlices
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("By category — ${state.monthLabel}", fontWeight = FontWeight.SemiBold)
                        if (slices.isEmpty()) {
                            EmptyState("No $categoryType data", "Add some ${categoryType.lowercase()} transactions in ${state.monthLabel} to see the breakdown.")
                        } else {
                            DonutChart(
                                slices = slices.map { DonutSlice(it.categoryName, it.valueMinor, Color(it.colorArgb)) },
                                selectedIndex = selectedSlice,
                                onSelect = { selectedSlice = it }
                            )
                            selectedSlice?.let { index ->
                                val slice = slices.getOrNull(index)
                                if (slice != null) {
                                    Text(
                                        "${slice.categoryName}: ${formatMoney(slice.valueMinor, state.currencySymbol)} " +
                                            "(${(slice.percent * 100).roundToInt()}%)",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            slices.forEachIndexed { index, slice ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { selectedSlice = index }.padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${slice.categoryName} — ${(slice.percent * 100).roundToInt()}%")
                                    Text(formatMoney(slice.valueMinor, state.currencySymbol), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            AnalyticsTab.RANGE -> {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        SectionHeader("Custom date range")
                        DateField("From", rangeStart, onChange = { viewModel.setRange(it, rangeEnd) }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        DateField("To", rangeEnd, onChange = { viewModel.setRange(rangeStart, it) }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text("${state.rangeStartLabel} — ${state.rangeEndLabel}", fontWeight = FontWeight.SemiBold)
                        StatRow("Income", state.rangeIncome, state.currencySymbol, MaterialTheme.colorScheme.primary)
                        StatRow("Expense", state.rangeExpense, state.currencySymbol, MaterialTheme.colorScheme.error)
                        StatRow("Net", state.rangeNet, state.currencySymbol, MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun StatRow(label: String, amountMinor: Long, symbol: String, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Text(formatMoney(amountMinor, symbol), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = color)
    }
}

private fun changeText(pct: Double?): String =
    if (pct == null) "— (no data for the comparison period)"
    else "${if (pct >= 0) "+" else ""}${(pct * 100).roundToInt()}%"
