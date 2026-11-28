package com.rakibul.hisabflow.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.theme.AppTheme
import com.rakibul.hisabflow.ui.theme.AppThemes

/**
 * Theme picker: one row per theme with a live gradient preview swatch
 * built from that theme's own light-scheme colours (primary, secondary,
 * tertiary), so the swatch shows exactly what the theme looks like.
 * Tapping a row selects the theme immediately.
 */
@Composable
fun ThemePicker(
    selectedName: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppThemes.forEach { theme ->
            ThemePickerRow(
                theme = theme,
                selected = theme.name == selectedName,
                onClick = { onSelected(theme.name) }
            )
        }
    }
}

@Composable
private fun ThemePickerRow(
    theme: AppTheme,
    selected: Boolean,
    onClick: () -> Unit
) {
    val swatchBrush = Brush.linearGradient(
        listOf(theme.light.primary, theme.light.secondary, theme.light.tertiary)
    )
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.5.dp, borderColor, RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Live gradient preview swatch.
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(swatchBrush)
                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
        )
        Text(
            text = theme.name,
            fontSize = 15.sp,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected theme",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
