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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * v1.3 in-app logo: the same friendly smiling coin character as the new
 * launcher icon — a gold coin with a mint-teal ring, eyes and a smile —
 * on a dark squircle, drawn purely with vector shapes. No emoji, no
 * raster asset. Replaces the v1.2 neon wallet.
 */
@Composable
fun WalletArt(modifier: Modifier = Modifier.size(120.dp)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f

        val bgGradient = Brush.linearGradient(
            colors = listOf(Color(0xFF12333A), Color(0xFF0D1F22), Color(0xFF0A1A1C)),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
        val coinGradient = Brush.linearGradient(
            colors = listOf(Color(0xFFFFE9A8), Color(0xFFF5B81D), Color(0xFFD98E04)),
            start = Offset(w * 0.28f, h * 0.28f),
            end = Offset(w * 0.72f, h * 0.72f)
        )
        val mint = Color(0xFF2FA08C)
        val darkBrown = Color(0xFF5A3A00)

        // Dark squircle background.
        drawRoundRect(
            brush = bgGradient,
            topLeft = Offset(w * 0.03f, h * 0.03f),
            size = Size(w * 0.94f, h * 0.94f),
            cornerRadius = CornerRadius(w * 0.24f)
        )

        // Soft mint glow, top-left, and gold glow, bottom-right.
        drawCircle(
            color = mint.copy(alpha = 0.20f),
            center = Offset(w * 0.24f, h * 0.22f),
            radius = w * 0.30f
        )
        drawCircle(
            color = Color(0xFFF5B81D).copy(alpha = 0.16f),
            center = Offset(w * 0.78f, h * 0.80f),
            radius = w * 0.30f
        )

        // Soft mint halo behind the coin.
        drawCircle(
            color = Color(0xFF38E0B0).copy(alpha = 0.18f),
            center = Offset(cx, cy),
            radius = w * 0.32f
        )

        // Coin body.
        drawCircle(
            brush = coinGradient,
            center = Offset(cx, cy),
            radius = w * 0.26f
        )
        // Coin rim.
        drawCircle(
            color = Color(0xFFB97F06),
            center = Offset(cx, cy),
            radius = w * 0.26f,
            style = Stroke(width = w * 0.018f)
        )
        // Inner mint-teal ring.
        drawCircle(
            color = mint,
            center = Offset(cx, cy),
            radius = w * 0.205f,
            style = Stroke(width = w * 0.014f)
        )

        // Gloss highlight on the top-left of the coin.
        drawArc(
            color = Color.White.copy(alpha = 0.55f),
            startAngle = 200f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.22f, cy - w * 0.22f),
            size = Size(w * 0.44f, h * 0.44f),
            style = Stroke(width = w * 0.028f, cap = StrokeCap.Round)
        )

        // Eyes.
        drawCircle(color = darkBrown, center = Offset(w * 0.415f, h * 0.455f), radius = w * 0.026f)
        drawCircle(color = darkBrown, center = Offset(w * 0.585f, h * 0.455f), radius = w * 0.026f)

        // Smile.
        drawArc(
            color = darkBrown,
            startAngle = 25f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(w * 0.40f, h * 0.47f),
            size = Size(w * 0.20f, h * 0.20f),
            style = Stroke(width = w * 0.028f, cap = StrokeCap.Round)
        )

        // Blush cheeks.
        drawCircle(
            color = Color(0xFFFF8A65).copy(alpha = 0.45f),
            center = Offset(w * 0.375f, h * 0.535f),
            radius = w * 0.022f
        )
        drawCircle(
            color = Color(0xFFFF8A65).copy(alpha = 0.45f),
            center = Offset(w * 0.625f, h * 0.535f),
            radius = w * 0.022f
        )

        // Sparkles.
        drawCircle(color = Color.White, center = Offset(w * 0.86f, h * 0.16f), radius = w * 0.016f)
        drawCircle(
            color = Color(0xFF7FE3CF),
            center = Offset(w * 0.13f, h * 0.80f),
            radius = w * 0.013f
        )
    }
}
