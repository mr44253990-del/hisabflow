package com.rakibul.hisabflow.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.AppOutlineButton
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.WaveBackground

/**
 * Explains the optional permissions. Nothing is requested here —
 * each permission is asked only when its feature is actually used,
 * and the user can continue without granting anything.
 */
@Composable
fun PermissionSetupScreen(onContinue: () -> Unit) {
    WaveBackground {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("A few permissions", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "HisabFlow works fully offline. These are only used when you turn the feature on.",
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(24.dp))
        GlassCard {
            PermissionRow(Icons.Filled.Notifications, "Notifications", "Only for bill and goal reminders you set.")
            PermissionRow(Icons.Filled.Image, "Photo picker", "Only when you attach a receipt to a transaction.")
            PermissionRow(Icons.Filled.Fingerprint, "Biometric", "Only if you enable fingerprint unlock in Security.")
        }
        Spacer(Modifier.height(28.dp))
        AppButton("Continue", onClick = onContinue)
        Spacer(Modifier.height(12.dp))
        AppOutlineButton("Skip for now", onClick = onContinue)
    }
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, body: String) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(body, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
    }
}
