package com.rakibul.hisabflow.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.SectionHeader

/** About screen: version, developer, privacy and open-source notes. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("About", onBack)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "HisabFlow",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Version 1.0.0",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Developed by Rakibul",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "I love developing apps.",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                        )
                    }
                }
            }
            item { SectionHeader("Privacy") }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(
                        "HisabFlow works fully offline. No account is needed, no data " +
                            "leaves your device, and nothing is sent to any server. " +
                            "Your money records live only in the app's local database " +
                            "on your phone, plus any backup or export file you choose " +
                            "to save yourself.",
                        fontSize = 14.sp
                    )
                }
            }
            item { SectionHeader("Open-source libraries") }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(
                        "HisabFlow is built with open-source software, including:",
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        "Jetpack Compose & Material 3 (Apache 2.0)",
                        "Room Persistence Library (Apache 2.0)",
                        "DataStore Preferences (Apache 2.0)",
                        "Navigation Compose (Apache 2.0)",
                        "Kotlin Coroutines (Apache 2.0)",
                        "AndroidX Lifecycle (Apache 2.0)"
                    ).forEach { lib ->
                        Text("• $lib", fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Full licence texts are available from each project's repository.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}
