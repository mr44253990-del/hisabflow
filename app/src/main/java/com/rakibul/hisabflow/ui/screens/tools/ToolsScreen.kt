package com.rakibul.hisabflow.ui.screens.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.data.database.DatabaseProvider
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.navigation.Routes
import com.rakibul.hisabflow.ui.viewmodel.ToolsViewModel

private data class ToolItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val route: String,
    /** v1.3 tools rendered inside this screen (no NavHost route). */
    val localKey: String? = null
)

private val TOOLS = listOf(
    ToolItem("Expense Calculator", "Add up many expenses", Icons.Filled.TrendingDown, Routes.TOOL_EXPENSE),
    ToolItem("Income Calculator", "Add up many incomes", Icons.Filled.TrendingUp, Routes.TOOL_INCOME),
    ToolItem("Percentage", "X% of Y, and X is what % of Y", Icons.Filled.Percent, Routes.TOOL_PERCENT),
    ToolItem("Split Bill", "Share a bill with tip", Icons.Filled.Groups, Routes.TOOL_SPLIT),
    ToolItem("Savings", "Monthly saving x months", Icons.Filled.Savings, Routes.TOOL_SAVINGS),
    ToolItem("Daily Spending", "Budget / days left", Icons.Filled.Speed, Routes.TOOL_DAILY),
    ToolItem("Monthly Budget", "Income minus planned costs", Icons.Filled.Wallet, Routes.TOOL_BUDGET),
    ToolItem("Loan / EMI", "EMI, total interest", Icons.Filled.AccountBalance, Routes.TOOL_LOAN),
    ToolItem("Profit / Loss", "Cost vs selling price", Icons.Filled.Calculate, Routes.TOOL_PROFIT),
    ToolItem("Date Calculator", "Days between two dates", Icons.Filled.DateRange, Routes.TOOL_DATE),
    ToolItem("Currency Converter", "Offline last-known rates", Icons.Filled.CurrencyExchange, Routes.TOOL_CURRENCY),
    ToolItem("Quick Amount Entry", "Fast-add pad with total", Icons.Filled.Calculate, Routes.TOOL_QUICK),
    ToolItem("Balance Adjustment", "Correct an account balance", Icons.Filled.CalendarToday, Routes.TOOL_BALANCE),
    ToolItem("Zakat Calculator", "2.5% on wealth above nisab", Icons.Filled.AccountBalanceWallet, "", "zakat"),
    ToolItem("Salary Breakdown", "Gross to basic, allowances, tax, net", Icons.Filled.Work, "", "salary"),
    ToolItem("Compound Interest", "Maturity, interest earned, yearly growth", Icons.Filled.ShowChart, "", "compound"),
    ToolItem("Import from SMS", "Bank SMS to transactions — you choose", Icons.Filled.Sms, "", "sms")
)

/**
 * Hub screen: a grid of real calculator tools. The v1.3 tools (Zakat,
 * Salary, Compound Interest, SMS import) are rendered inside this screen
 * because the NavHost is owned by another workstream — they open with a
 * local state switch and the same back behaviour as the routed tools.
 */
@Composable
fun ToolsScreen(onBack: () -> Unit, onToolClick: (String) -> Unit) {
    // ToolsViewModel built in-screen (same pattern as SettingsScreen's
    // BackupManager): the v1.3 calculator screens need the currency symbol.
    val context = LocalContext.current
    val toolsViewModel = remember(context) {
        val db = DatabaseProvider.get(context.applicationContext)
        ToolsViewModel(
            AccountRepository(db.accountDao(), db.transactionDao()),
            TransactionRepository(db.transactionDao()),
            SettingsRepository(
                context.applicationContext, db.settingsDao(), db.userProfileDao()
            )
        )
    }
    var localTool by remember { mutableStateOf<String?>(null) }

    when (localTool) {
        "zakat" -> ZakatCalculatorScreen(toolsViewModel) { localTool = null }
        "salary" -> SalaryBreakdownScreen(toolsViewModel) { localTool = null }
        "compound" -> CompoundInterestScreen(toolsViewModel) { localTool = null }
        "sms" -> SmsImportScreen { localTool = null }
        else -> ToolsGrid(onBack = onBack) { tool ->
            if (tool.localKey != null) localTool = tool.localKey
            else onToolClick(tool.route)
        }
    }
}

@Composable
private fun ToolsGrid(onBack: () -> Unit, onToolClick: (ToolItem) -> Unit) {
    WaveBackground {
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Tools & Calculators", onBack)
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(TOOLS) { tool ->
                GlassCard(
                    Modifier.fillMaxWidth().clickable { onToolClick(tool) }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            tool.icon, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            tool.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            tool.subtitle, fontSize = 12.sp, textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
    }
}
