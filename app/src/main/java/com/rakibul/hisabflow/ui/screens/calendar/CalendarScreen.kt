package com.rakibul.hisabflow.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.AppOutlineButton
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.MonthPickerRow
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.formatDate
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.components.NeonGlassCard
import com.rakibul.hisabflow.ui.viewmodel.CalendarViewModel
import com.rakibul.hisabflow.ui.viewmodel.DayFlags
import com.rakibul.hisabflow.util.DateUtils
import com.rakibul.hisabflow.util.formatMoney
import java.util.Calendar

@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel,
    onAddIncome: (Long) -> Unit,
    onAddExpense: (Long) -> Unit,
    onAddNote: (Long) -> Unit,
    onNoteClick: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val monthMillis by viewModel.selectedMonth.collectAsState()
    val dayMillis by viewModel.selectedDay.collectAsState()

    WaveBackground {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Calendar", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            NeonGlassCard(Modifier.fillMaxWidth()) {
                MonthPickerRow(monthMillis, onMonthChange = { viewModel.setMonth(it) })
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { weekday ->
                        Text(weekday, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                }
                Spacer(Modifier.height(4.dp))
                // Fixed-height grid so it composes inside the LazyColumn.
                val rows = (state.gridDays.size + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (row in 0 until rows) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            for (col in 0 until 7) {
                                val day = state.gridDays.getOrNull(row * 7 + col)
                                DayCell(
                                    dayMillis = day,
                                    flags = day?.let { state.dayFlags[DateUtils.startOfDay(it)] },
                                    selected = day != null && DateUtils.startOfDay(day) == DateUtils.startOfDay(dayMillis),
                                    isToday = day != null && DateUtils.startOfDay(day) == DateUtils.startOfDay(System.currentTimeMillis()),
                                    onClick = { if (day != null) viewModel.setDay(day) }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Legend(Color(0xFF4CAF50), "Income")
                    Legend(MaterialTheme.colorScheme.error, "Expense")
                    Legend(MaterialTheme.colorScheme.primary, "Note")
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(state.selectedDayLabel, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                DayTotalRow("Income", state.dayIncome, state.currencySymbol, Color(0xFF4CAF50))
                DayTotalRow("Expense", state.dayExpense, state.currencySymbol, MaterialTheme.colorScheme.error)
                DayTotalRow("Net", state.dayNet, state.currencySymbol, MaterialTheme.colorScheme.onSurface)
            }
        }
        item { SectionHeader("Notes on this day") }
        if (state.dayNotes.isEmpty()) {
            item { EmptyState("No notes", "No notes were written on this day.") }
        } else {
            items(state.dayNotes) { note ->
                GlassCard(Modifier.fillMaxWidth().clickable { onNoteClick(note.id) }) {
                    Text(note.title.ifBlank { "Untitled note" }, fontWeight = FontWeight.SemiBold)
                    if (note.body.isNotBlank()) Text(note.body.take(100), fontSize = 14.sp)
                }
            }
        }
        item { SectionHeader("Transactions on this day") }
        if (state.dayTransactions.isEmpty()) {
            item { EmptyState("No transactions", "Nothing was recorded on this day.") }
        } else {
            items(state.dayTransactions) { tx ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tx.title, fontWeight = FontWeight.SemiBold)
                        Text(
                            formatMoney(tx.amountMinor, state.currencySymbol),
                            color = if (tx.type == "EXPENSE") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(tx.type, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                AppButton("Add income on this day") { onAddIncome(dayMillis) }
                Spacer(Modifier.height(8.dp))
                AppButton("Add expense on this day") { onAddExpense(dayMillis) }
                Spacer(Modifier.height(8.dp))
                AppOutlineButton("Add note on this day") { onAddNote(dayMillis) }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
    }
}

@Composable
private fun DayCell(
    dayMillis: Long?,
    flags: DayFlags?,
    selected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit
) {
    val dayNumber = dayMillis?.let {
        Calendar.getInstance().apply { timeInMillis = it }.get(Calendar.DAY_OF_MONTH).toString()
    } ?: ""
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                when {
                    selected -> MaterialTheme.colorScheme.primary
                    isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    else -> Color.Transparent
                }
            )
            .then(if (isToday && !selected) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
            .clickable(enabled = dayMillis != null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                dayNumber,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (flags?.hasIncome == true) Dot(Color(0xFF4CAF50))
                if (flags?.hasExpense == true) Dot(MaterialTheme.colorScheme.error)
                if (flags?.hasNote == true) Dot(MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun Dot(color: Color) {
    Box(Modifier.size(5.dp).clip(CircleShape).background(color))
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(color)
        Spacer(Modifier.size(4.dp))
        Text(label, fontSize = 12.sp)
    }
}

@Composable
private fun DayTotalRow(label: String, amountMinor: Long, symbol: String, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Text(formatMoney(amountMinor, symbol), fontWeight = FontWeight.SemiBold, color = color)
    }
}
