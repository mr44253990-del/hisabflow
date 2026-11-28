package com.rakibul.hisabflow.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.components.WalletArt
import com.rakibul.hisabflow.ui.components.WaveBackground
import kotlinx.coroutines.delay

/** Animated logo splash. Waits for the real persisted setup state
 * (null = DataStore/Room still loading) and only then decides the next
 * destination, after a short beat. Never navigates on a stale default. */
@Composable
fun SplashScreen(onFinished: (setupComplete: Boolean) -> Unit, setupComplete: Boolean?) {
    val scale = remember { Animatable(0.6f) }
    val alpha = remember { Animatable(0f) }
    // Gentle glow pulse on the logo once it has revealed.
    val glowTransition = rememberInfiniteTransition(label = "splashGlow")
    val glow by glowTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "glow"
    )
    LaunchedEffect(setupComplete) {
        // Wait for the real persisted value: while setupComplete is null
        // DataStore/Room have not loaded yet, and a stale default must
        // never send a returning user back to Welcome.
        val done = setupComplete ?: return@LaunchedEffect
        scale.animateTo(1f, tween(700))
        alpha.animateTo(1f, tween(500))
        delay(900)
        onFinished(done)
    }
    WaveBackground(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WalletArt(
                    modifier = Modifier
                        .size(140.dp)
                        .scale(scale.value)
                        .alpha(alpha.value * glow)
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "HisabFlow",
                    style = TextStyle(
                        brush = Brush.linearGradient(
                            listOf(
                                Color(0xFF6EA8FF),
                                Color(0xFF9D86FF),
                                Color(0xFFFF7AC0)
                            )
                        ),
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.alpha(alpha.value)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Your money, in flow.",
                    fontSize = 15.sp,
                    color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.alpha(alpha.value)
                )
            }
        }
    }
}
