package com.rakibul.hisabflow.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/**
 * A glowing wallet drawn purely with vector shapes (rounded rects,
 * circles, arcs) in a blue/purple gradient with a neon ring.
 * No emoji, no raster asset.
 */
@Composable
fun WalletArt(modifier: Modifier = Modifier.size(120.dp)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height

        val bodyGradient = Brush.linearGradient(
            colors = listOf(Color(0xFF1E5BFF), Color(0xFF7B2FFF), Color(0xFFFF2E9A)),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
        val ringGradient = Brush.linearGradient(
            colors = listOf(Color(0xFF7B2FFF), Color(0xFFFF2E9A), Color(0xFF1E5BFF)),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )

        // Neon ring around the wallet.
        drawArc(
            brush = ringGradient,
            startAngle = -30f,
            sweepAngle = 300f,
            useCenter = false,
            topLeft = Offset(w * 0.04f, h * 0.04f),
            size = Size(w * 0.92f, h * 0.92f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = w * 0.025f,
                cap = StrokeCap.Round
            )
        )

        // Soft glow behind the wallet body (layered translucent rects).
        val bodyTopLeft = Offset(w * 0.20f, h * 0.28f)
        val bodySize = Size(w * 0.60f, h * 0.44f)
        drawRoundRect(
            color = Color(0xFF7B2FFF).copy(alpha = 0.22f),
            topLeft = bodyTopLeft - Offset(w * 0.03f, h * 0.03f),
            size = Size(bodySize.width + w * 0.06f, bodySize.height + h * 0.06f),
            cornerRadius = CornerRadius(w * 0.10f)
        )

        // Wallet body.
        drawRoundRect(
            brush = bodyGradient,
            topLeft = bodyTopLeft,
            size = bodySize,
            cornerRadius = CornerRadius(w * 0.08f)
        )

        // Gloss highlight across the top of the wallet — the same liquid-
        // glass shine as the new launcher icon.
        drawRoundRect(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = Offset(w * 0.24f, h * 0.31f),
            size = Size(w * 0.52f, h * 0.05f),
            cornerRadius = CornerRadius(w * 0.025f)
        )

        // Inner flap line.
        drawRoundRect(
            color = Color.White.copy(alpha = 0.22f),
            topLeft = Offset(w * 0.20f, h * 0.40f),
            size = Size(w * 0.60f, h * 0.02f),
            cornerRadius = CornerRadius(w * 0.01f)
        )

        // Card peeking out of the top.
        drawRoundRect(
            color = Color.White.copy(alpha = 0.92f),
            topLeft = Offset(w * 0.28f, h * 0.20f),
            size = Size(w * 0.30f, h * 0.12f),
            cornerRadius = CornerRadius(w * 0.03f)
        )
        drawRoundRect(
            color = Color(0xFFFF2E9A),
            topLeft = Offset(w * 0.30f, h * 0.22f),
            size = Size(w * 0.12f, h * 0.03f),
            cornerRadius = CornerRadius(w * 0.015f)
        )

        // Clasp: pink dot with a white ring on the wallet front.
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            center = Offset(w * 0.68f, h * 0.56f),
            radius = w * 0.075f
        )
        drawCircle(
            color = Color(0xFFFF2E9A),
            center = Offset(w * 0.68f, h * 0.56f),
            radius = w * 0.05f
        )

        // Small sparkle dots on the ring.
        drawCircle(
            color = Color.White,
            center = Offset(w * 0.88f, h * 0.18f),
            radius = w * 0.018f
        )
        drawCircle(
            color = Color(0xFFFF2E9A).copy(alpha = 0.9f),
            center = Offset(w * 0.10f, h * 0.72f),
            radius = w * 0.015f
        )
    }
}
