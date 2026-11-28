package com.rakibul.hisabflow.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.GlassPill
import com.rakibul.hisabflow.ui.components.ShareIconButton
import com.rakibul.hisabflow.ui.components.WalletArt
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.HomeViewModel
import com.rakibul.hisabflow.util.DateUtils
import com.rakibul.hisabflow.util.formatMoney
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private val NeonCyan = Color(0xFF22D3EE)
private val NeonPink = Color(0xFFF472B6)
private val NeonPurple = Color(0xFF8B5CF6)
private val NeonGreen = Color(0xFF22C55E)

/**
 * Dark neon liquid-glass home. Balances and totals come only from Room via
 * HomeViewModel. The accounts list was removed: home shows one compact
 * summary strip that navigates to the full Accounts screen instead.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    userName: String,
    hideBalance: Boolean = false,
    /** Navigates to the full Accounts screen (Routes.ACCOUNTS). Wired in the NavHost. */
    onNavigateToAccounts: () -> Unit = {},
    /** Opens the share-report dialog (PDF / formatted text, sheet or WhatsApp). */
    onShareClick: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    var balanceHiddenLocally by remember { mutableStateOf(false) }
    // The Settings privacy toggle always wins; the eye icon hides locally.
    val balanceHidden = hideBalance || balanceHiddenLocally
    val clockText = rememberLiveClock()

    WaveBackground(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                // Greeting top-left, live clock top-right with a green dot.
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${DateUtils.greeting(hour)}, $userName",
                        fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Row(
                        Modifier
                            .background(
                                Color.White.copy(alpha = 0.12f),
                                RoundedCornerShape(20.dp)
                            )
                            .border(
                                1.dp,
                                Color.White.copy(alpha = 0.25f),
                                RoundedCornerShape(20.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            clockText, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            Modifier.size(8.dp).background(NeonGreen, CircleShape)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                // Big glowing Total Balance glass card.
                NeonCard(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Total Balance",
                                    fontSize = 14.sp,
                                    color = Color.White.copy(alpha = 0.75f)
                                )
                                IconButton(
                                    onClick = { balanceHiddenLocally = !balanceHiddenLocally },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = if (balanceHidden) Icons.Filled.VisibilityOff
                                        else Icons.Filled.Visibility,
                                        contentDescription = if (balanceHidden) "Show balance"
                                        else "Hide balance",
                                        tint = Color.White.copy(alpha = 0.75f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                // Small circular share button at the top-right
                                // edge of the balance card, aligned with the
                                // eye toggle. Opens the same share dialog.
                                ShareIconButton(onClick = onShareClick)
                            }
                            if (balanceHidden) {
                                Text(
                                    "••••••", fontSize = 32.sp, fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            } else {
                                // Plain white text (not AmountText): the neon card is
                                // dark blue in every theme, so onSurface would be unreadable.
                                Text(
                                    formatMoney(state.totalBalance, state.currencySymbol),
                                    fontSize = 32.sp, fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                        WalletArt(Modifier.size(104.dp))
                    }
                    if ("monthSummary" in state.visibleSections) {
                        Spacer(Modifier.height(16.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NeonPill(
                                accent = NeonCyan,
                                label = "Income (this month)",
                                amount = if (balanceHidden) "••••••"
                                else formatMoney(state.monthIncome, state.currencySymbol),
                                modifier = Modifier.weight(1f)
                            )
                            NeonPill(
                                accent = NeonPink,
                                label = "Expense (this month)",
                                amount = if (balanceHidden) "••••••"
                                else formatMoney(state.monthExpense, state.currencySymbol),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            // Compact accounts summary (the full list lives on the Accounts screen).
            if ("accounts" in state.visibleSections) {
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Accounts",
                            fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                        GlassPill(
                            text = "View All",
                            leadingIcon = Icons.Filled.ArrowForward,
                            onClick = onNavigateToAccounts
                        )
                    }
                    GlassCard(
                        Modifier.fillMaxWidth().clickable(onClick = onNavigateToAccounts)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.AccountBalanceWallet,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${state.accounts.size} accounts",
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Total " + if (balanceHidden) "••••••"
                                    else formatMoney(state.totalBalance, state.currencySymbol),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                            Icon(
                                Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }
            // Smart Insights, computed from real Room data in HomeViewModel.
            item {
                Text(
                    "Smart Insights",
                    fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                if (!state.hasData && state.topCategoryName == null) {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            "Add transactions to see insights",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InsightChip(
                                icon = Icons.Filled.Category,
                                accent = NeonPurple,
                                label = "Top spending",
                                value = state.topCategoryName ?: "—",
                                subValue = if (state.topCategoryName == null) null
                                else formatMoney(state.topCategoryAmountMinor, state.currencySymbol),
                                modifier = Modifier.weight(1f)
                            )
                            InsightChip(
                                icon = Icons.Filled.Today,
                                accent = NeonCyan,
                                label = "Daily average spend",
                                value = formatMoney(state.dailyAverageSpendMinor, state.currencySymbol),
                                subValue = "Day ${state.daysElapsedThisMonth} of this month",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InsightChip(
                                icon = Icons.Filled.Savings,
                                accent = NeonGreen,
                                label = "Savings rate",
                                value = "${(state.savingsRate * 100).roundToInt()}%",
                                subValue = "of this month's income",
                                modifier = Modifier.weight(1f)
                            )
                            InsightChip(
                                icon = Icons.Filled.TrendingUp,
                                accent = NeonCyan,
                                label = "Income vs last month",
                                value = formatChangePct(state.incomeChangePct),
                                subValue = formatMoney(state.monthIncome, state.currencySymbol),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InsightChip(
                                icon = Icons.Filled.TrendingDown,
                                accent = NeonPink,
                                label = "Expense vs last month",
                                value = formatChangePct(state.expenseChangePct),
                                subValue = formatMoney(state.monthExpense, state.currencySymbol),
                                modifier = Modifier.weight(1f)
                            )
                            InsightChip(
                                icon = Icons.Filled.BarChart,
                                accent = NeonPurple,
                                label = "Projected this month",
                                value = formatMoney(state.projectedMonthSpendMinor, state.currencySymbol),
                                subValue = "at the current daily pace",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (state.budgetAlerts.isEmpty()) {
                            GlassCard(Modifier.fillMaxWidth()) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = NeonGreen,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        "All budgets on track",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        } else {
                            state.budgetAlerts.forEach { alert ->
                                GlassCard(Modifier.fillMaxWidth()) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = NeonPink,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(alert, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if ("recent" in state.visibleSections) {
                item {
                    Text(
                        "Recent transactions",
                        fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                if (state.recentTransactions.isEmpty()) {
                    item {
                        EmptyState(
                            "No transactions yet",
                            "Add your first income or expense with the + button below."
                        )
                    }
                } else {
                    items(state.recentTransactions) { tx ->
                        GlassCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(tx.title, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (balanceHidden) "••••••"
                                    else formatMoney(tx.amountMinor, state.currencySymbol),
                                    color = if (tx.type == "EXPENSE") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(tx.type, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

/** HH:mm clock text, refreshed every minute on the minute. */
@Composable
private fun rememberLiveClock(): String {
    val format = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var clockText by remember { mutableStateOf(format.format(Date())) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
            clockText = format.format(Date())
        }
    }
    return clockText
}

private fun formatChangePct(pct: Double?): String {
    if (pct == null) return "—"
    val rounded = (pct * 100).roundToInt()
    return if (rounded >= 0) "+$rounded%" else "$rounded%"
}

/**
 * Deep blue-purple glowing glass card, matching the neon reference design.
 * Kept private here (instead of the shared NeonGlassCard) so the card
 * stays dark navy in every app theme, like the reference image.
 */
@Composable
private fun NeonCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .shadow(16.dp, RoundedCornerShape(28.dp), spotColor = NeonPurple)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0A1B4D), Color(0xFF1B0B4B), Color(0xFF3D0B5E))
                ),
                RoundedCornerShape(28.dp)
            )
            .border(
                1.5.dp,
                Brush.linearGradient(listOf(NeonCyan, NeonPurple, NeonPink)),
                RoundedCornerShape(28.dp)
            )
    ) {
        Column(Modifier.padding(20.dp), content = content)
    }
}

/** Side-by-side income/expense pill with a vertical accent bar. */
@Composable
private fun NeonPill(
    accent: Color,
    label: String,
    amount: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(40.dp)
                .background(accent, RoundedCornerShape(2.dp))
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, fontSize = 12.sp, color = Color.White.copy(alpha = 0.75f))
            Text(amount, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

/** One insight as a small glass chip with an icon, label, value and sub-value. */
@Composable
private fun InsightChip(
    icon: ImageVector,
    accent: Color,
    label: String,
    value: String,
    subValue: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                RoundedCornerShape(20.dp)
            )
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                label, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (subValue != null) {
            Text(
                subValue, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}
