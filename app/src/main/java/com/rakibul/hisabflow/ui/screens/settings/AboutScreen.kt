package com.rakibul.hisabflow.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.NeonGlassCard
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.WalletArt
import com.rakibul.hisabflow.ui.components.WaveBackground

/** About screen: version, developer, privacy and open-source notes. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    // Real installed version straight from the package — never hardcoded,
    // so it stays correct when the version is bumped.
    val versionName = remember {
        try {
            @Suppress("DEPRECATION")
            context.packageManager
                .getPackageInfo(context.packageName, 0)
                .versionName ?: "Unknown"
        } catch (e: Exception) {
            "Unknown"
        }
    }

    // v1.2 visual polish: animated wave background + glowing hero card,
    // matching the rest of the redesigned app.
    WaveBackground {
        Column(Modifier.fillMaxSize()) {
            ScreenTopBar("About", onBack)
            LazyColumn(
                Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
            ) {
            item {
                NeonGlassCard(Modifier.fillMaxWidth()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        WalletArt(Modifier.size(84.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "HisabFlow",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Version $versionName",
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
            item { SectionHeader("About the developer") }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(
                        "Hi, I'm Rakibul — a college student who loves developing apps. " +
                            "I built HisabFlow because I wanted a simple, beautiful way " +
                            "to keep track of my own money: every taka in, every taka out, " +
                            "without accounts, ads or clutter. I keep improving it little " +
                            "by little, learning something new with every update.",
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Have feedback, a bug report, or an idea for the next feature? " +
                            "I'd love to hear from you:",
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "mr4425390@gmail.com",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable {
                            uriHandler.openUri("mailto:mr4425390@gmail.com")
                        }
                    )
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
}
