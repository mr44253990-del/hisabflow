package com.rakibul.hisabflow.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

// HisabFlow brand blobs.
private val BlobBlue = Color(0xFF1E5BFF)
private val BlobPurple = Color(0xFF7B2FFF)
private val BlobPink = Color(0xFFFF2E9A)
private val WaveBase = Color(0xFF0B0B12)

/**
 * Full-screen dark background with 4 large translucent colour blobs that
 * drift slowly (translate/scale only — no blur, so it stays cheap on
 * low-end devices).
 *
 * There is no reduced-motion setting in SettingsRepository / AppSettings
 * (only `animationLevel`), so motion is controlled by [animate] alone:
 * pass false to render the blobs frozen in their resting positions.
 */
@Composable
fun WaveBackground(
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val transition = rememberInfiniteTransition(label = "wave")
    val drift1 by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16000), RepeatMode.Reverse),
        label = "drift1"
    )
    val drift2 by transition.animateFloat(
        initialValue = 1f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(21000), RepeatMode.Reverse),
        label = "drift2"
    )
    val drift3 by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(26000), RepeatMode.Reverse),
        label = "drift3"
    )
    // Frozen resting positions when animation is off.
    val d1 = if (animate) drift1 else 0.5f
    val d2 = if (animate) drift2 else 0.5f
    val d3 = if (animate) drift3 else 0.5f

    Box(modifier.background(WaveBase)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Each blob: a radial-gradient circle, drifting a little and
            // breathing in size. Alpha stays low so text stays readable.
            drawBlob(
                center = Offset(w * (0.18f + 0.10f * d1), h * (0.12f + 0.08f * d2)),
                radius = w * (0.55f + 0.08f * d3),
                color = BlobBlue
            )
            drawBlob(
                center = Offset(w * (0.88f - 0.12f * d2), h * (0.30f + 0.10f * d1)),
                radius = w * (0.48f + 0.07f * d1),
                color = BlobPurple
            )
            drawBlob(
                center = Offset(w * (0.30f + 0.14f * d3), h * (0.86f - 0.08f * d2)),
                radius = w * (0.52f + 0.08f * d2),
                color = BlobPink
            )
            drawBlob(
                center = Offset(w * (0.78f - 0.08f * d1), h * (0.82f + 0.06f * d3)),
                radius = w * (0.38f + 0.06f * d3),
                color = BlobBlue
            )
        }
        content()
    }
}

private fun DrawScope.drawBlob(
    center: Offset,
    radius: Float,
    color: Color
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = 0.38f), color.copy(alpha = 0f)),
            center = center,
            radius = radius
        ),
        center = center,
        radius = radius
    )
}
