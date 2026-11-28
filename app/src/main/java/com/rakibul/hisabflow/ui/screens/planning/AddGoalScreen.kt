package com.rakibul.hisabflow.ui.screens.planning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.data.database.entity.SavingsGoal
import com.rakibul.hisabflow.ui.components.AmountField
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.ColorPickerRow
import com.rakibul.hisabflow.ui.components.DateField
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.viewmodel.GoalsViewModel
import com.rakibul.hisabflow.util.parseAmountToMinorUnits

@Composable
fun AddGoalScreen(
    viewModel: GoalsViewModel,
    goalId: Long?,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var targetDate by remember { mutableStateOf<Long?>(null) }
    var colorArgb by remember { mutableStateOf(0xFF7C5CFF.toInt()) }
    var description by remember { mutableStateOf("") }
    var loadedId by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    // Edit mode: load the existing goal once. GoalsViewModel exposes the
    // goals flow through its uiState, so we read the matching row from it.
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(goalId, state.rows) {
        if (goalId != null && loadedId != goalId) {
            val existing = state.rows.firstOrNull { it.goal.id == goalId }?.goal
            if (existing != null) {
                loadedId = goalId
                name = existing.name
                val abs = kotlin.math.abs(existing.targetMinor)
                targetText = "${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
                startDate = existing.startDate
                targetDate = existing.targetDate
                colorArgb = existing.colorArgb
                description = existing.description
            }
        }
    }

    WaveBackground {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Row {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                Text(
                    if (goalId == null) "Add savings goal" else "Edit savings goal",
                    fontSize = 20.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Goal name") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                AmountField(targetText, onValueChange = { targetText = it }, label = "Target amount", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                DateField("Start date", startDate, onChange = { startDate = it }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                if (targetDate != null) {
                    DateField("Target date", targetDate!!, onChange = { targetDate = it }, modifier = Modifier.fillMaxWidth())
                } else {
                    AppButton("Set a target date (optional)") { targetDate = System.currentTimeMillis() }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description, onValueChange = { description = it },
                    label = { Text("Description (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2
                )
                Spacer(Modifier.height(8.dp))
                Text("Colour", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                ColorPickerRow(colorArgb, onSelect = { colorArgb = it })
            }
        }
        item {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            AppButton(if (goalId == null) "Save goal" else "Save changes") {
                val target = parseAmountToMinorUnits(targetText)
                when {
                    name.isBlank() -> error = "Give the goal a name."
                    target == null -> error = "Enter a valid target amount greater than zero."
                    else -> viewModel.saveGoal(
                        SavingsGoal(
                            id = goalId ?: 0L,
                            name = name.trim(),
                            targetMinor = target,
                            colorArgb = colorArgb,
                            startDate = startDate,
                            targetDate = targetDate,
                            description = description.trim()
                        ),
                        onDone = onSaved
                    )
                }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
    }
}
