package com.rakibul.hisabflow.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.GlassCard

@Composable
fun WelcomeScreen(onGetStarted: () -> Unit) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, tween(600)) }
    Column(
        Modifier.fillMaxSize().padding(24.dp).alpha(alpha.value),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("◆", fontSize = 64.sp, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(20.dp))
        Text("Welcome to HisabFlow", fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(
            "Track income, expenses, budgets, goals, loans and notes — all in one place, fully offline.",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(32.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            FeatureRow("💰", "Every taka accounted for")
            FeatureRow("📊", "Clear monthly analytics")
            FeatureRow("🔒", "PIN lock keeps it private")
            FeatureRow("🌙", "8 beautiful themes")
        }
        Spacer(Modifier.height(32.dp))
        AppButton("Get Started", onClick = onGetStarted)
    }
}

@Composable
private fun FeatureRow(icon: String, text: String) {
    Text("$icon  $text", fontSize = 15.sp, modifier = Modifier.padding(vertical = 6.dp))
}
