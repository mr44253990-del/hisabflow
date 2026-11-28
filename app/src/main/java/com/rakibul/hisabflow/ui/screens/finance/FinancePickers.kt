package com.rakibul.hisabflow.ui.screens.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Money
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.Category

/** Maps a stored iconKey to a Material icon. Unknown keys fall back to Label. */
fun iconForKey(key: String): ImageVector = when (key) {
    "cash", "money" -> Icons.Filled.Money
    "bank" -> Icons.Filled.AccountBalance
    "mobile" -> Icons.Filled.PhoneAndroid
    "card" -> Icons.Filled.CreditCard
    "wallet" -> Icons.Filled.AccountBalanceWallet
    "food" -> Icons.Filled.Restaurant
    "shopping" -> Icons.Filled.ShoppingBag
    "transport", "car" -> Icons.Filled.DirectionsCar
    "health" -> Icons.Filled.LocalHospital
    "education" -> Icons.Filled.School
    "entertainment" -> Icons.Filled.Flight
    "internet" -> Icons.Filled.Wifi
    "subscription" -> Icons.Filled.Subscriptions
    "gift" -> Icons.Filled.CardGiftcard
    "investment" -> Icons.Filled.TrendingUp
    "business" -> Icons.Filled.Business
    "home", "rent" -> Icons.Filled.Home
    "salary" -> Icons.Filled.AttachMoney
    "receipt" -> Icons.Filled.Receipt
    "heart" -> Icons.Filled.Favorite
    else -> Icons.Filled.Label
}

val CATEGORY_ICON_KEYS = listOf(
    "tag", "food", "shopping", "transport", "health", "education",
    "entertainment", "internet", "subscription", "gift", "investment",
    "business", "home", "salary", "receipt", "heart", "money", "car"
)

val ACCOUNT_ICON_KEYS = listOf("cash", "bank", "mobile", "card", "wallet")

/** Small fixed colour palette for categories and accounts (stored as ARGB). */
val FINANCE_COLORS = listOf(
    0xFF4CAF50.toInt(), 0xFF2196F3.toInt(), 0xFFE2136E.toInt(),
    0xFFF6921E.toInt(), 0xFF8C3494.toInt(), 0xFF7C5CFF.toInt(),
    0xFFFF5722.toInt(), 0xFF009688.toInt(), 0xFF795548.toInt(),
    0xFF607D8B.toInt()
)

/** Generic single-select dropdown built on ExposedDropdownMenuBox. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> PickerDropdown(
    label: String,
    selectedText: String,
    options: List<T>,
    optionText: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    extraItems: @Composable (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionText(option)) },
                    onClick = { onSelect(option); expanded = false }
                )
            }
            extraItems?.invoke()
        }
    }
}

/** Account picker (non-archived accounts only — the VM already filters). */
@Composable
fun AccountDropdown(
    accounts: List<Account>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    label: String = "Account"
) {
    val selected = accounts.firstOrNull { it.id == selectedId }
    PickerDropdown(
        label = label,
        selectedText = selected?.let { "${it.name} (${it.type})" }
            ?: if (accounts.isEmpty()) "No accounts yet" else "Choose an account",
        options = accounts,
        optionText = { "${it.name} (${it.type})" },
        onSelect = { onSelect(it.id) }
    )
}

/**
 * Category picker with an inline "+ New category" entry that opens
 * [NewCategoryDialog]; the new id is handed back via [onCategoryCreated].
 */
@Composable
fun CategoryDropdown(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    type: String,
    onCategoryCreated: (Long) -> Unit,
    onCreateCategory: (name: String, iconKey: String, colorArgb: Int, onResult: (Long?, String?) -> Unit) -> Unit
) {
    var showNewDialog by remember { mutableStateOf(false) }
    val selected = categories.firstOrNull { it.id == selectedId }
    PickerDropdown(
        label = "Category",
        selectedText = selected?.name ?: if (categories.isEmpty()) "No categories yet" else "Choose a category",
        options = categories,
        optionText = { it.name },
        onSelect = { onSelect(it.id) },
        extraItems = {
            DropdownMenuItem(
                text = { Text("+ New category…") },
                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                onClick = { showNewDialog = true }
            )
        }
    )
    if (showNewDialog) {
        NewCategoryDialog(
            type = type,
            onDismiss = { showNewDialog = false },
            onCreate = { name, iconKey, colorArgb, onResult ->
                onCreateCategory(name, iconKey, colorArgb) { id, error ->
                    if (id != null) {
                        onCategoryCreated(id)
                        showNewDialog = false
                    }
                    onResult(id, error)
                }
            }
        )
    }
}

@Composable
fun NewCategoryDialog(
    type: String,
    onDismiss: () -> Unit,
    onCreate: (name: String, iconKey: String, colorArgb: Int, onResult: (Long?, String?) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var iconKey by remember { mutableStateOf("tag") }
    var colorArgb by remember { mutableStateOf(FINANCE_COLORS[5]) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New ${if (type == "INCOME") "income" else "expense"} category") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("Icon", style = MaterialTheme.typography.labelMedium)
                IconPickerRow(selected = iconKey, onSelect = { iconKey = it }, keys = CATEGORY_ICON_KEYS)
                Spacer(Modifier.height(12.dp))
                Text("Colour", style = MaterialTheme.typography.labelMedium)
                ColorPickerRow(selected = colorArgb, onSelect = { colorArgb = it })
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onCreate(name.trim(), iconKey, colorArgb) { _, err -> error = err }
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun IconPickerRow(
    selected: String,
    onSelect: (String) -> Unit,
    keys: List<String>
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        keys.take(9).forEach { key ->
            val isSelected = key == selected
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .border(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        CircleShape
                    )
                    .clickable { onSelect(key) },
                contentAlignment = Alignment.Center
            ) {
                Icon(iconForKey(key), contentDescription = key, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun ColorPickerRow(selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FINANCE_COLORS.forEach { colorArgb ->
            val isSelected = colorArgb == selected
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(colorArgb))
                    .border(
                        if (isSelected) 3.dp else 1.dp,
                        if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                        CircleShape
                    )
                    .clickable { onSelect(colorArgb) }
            )
        }
    }
}

/** Date + time field: tap to pick a day, then a time. Past dates allowed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeField(
    dateEpochMillis: Long,
    onChange: (Long) -> Unit,
    label: String = "Date & time"
) {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var pendingDay by remember { mutableStateOf<Long?>(null) }

    // Wrapped in a clickable Box: a read-only text field alone does not
    // reliably forward taps to open the picker.
    Box(Modifier.fillMaxWidth().clickable { showDate = true }) {
        OutlinedTextField(
            value = formatDateTime(dateEpochMillis),
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth()
        )
    }
    if (showDate) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = dateEpochMillis)
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pendingDay = dateState.selectedDateMillis
                    showDate = false
                    showTime = true
                }) { Text("Next") }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = dateState) }
    }
    if (showTime) {
        val timeState = rememberTimePickerState(
            initialHour = hourOf(dateEpochMillis),
            initialMinute = minuteOf(dateEpochMillis),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTime = false },
            title = { Text("Pick a time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val day = pendingDay ?: dateEpochMillis
                    onChange(combineDateAndTime(day, timeState.hour, timeState.minute))
                    showTime = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTime = false }) { Text("Cancel") }
            }
        )
    }
}

/** Small coloured dot + label used for account/category chips in rows. */
@Composable
fun ColorDot(colorArgb: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(Color(colorArgb))
    )
}

@Composable
fun LabeledRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
        Text(value, modifier = Modifier.padding(start = 16.dp))
    }
}
