package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Crisp custom vector/Canvas brand emblem for Marquez DJ Pro.
 * Renders a dark metallic vinyl disc ringed with cyan-to-magenta neon energy,
 * a waveform "M" monogram in the center, and beat-reactive outer glow when playing.
 */
@Composable
fun MarquezBrandLogoMark(
    size: Dp,
    isPlayingPulse: Boolean = false,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "marquez_logo_pulse")
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_glow"
    )

    val ringAlpha = if (isPlayingPulse) glowAlpha else 0.88f

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w / 2f, h / 2f)
        val radius = minOf(w, h) / 2f

        // Brushed titanium outer rim shadow/bevel
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF475569), Color(0xFF090D16)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            radius = radius * 0.98f,
            center = center
        )

        // Deep charcoal vinyl disc body
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF232B3D), Color(0xFF090C13)),
                center = center,
                radius = radius * 0.90f
            ),
            radius = radius * 0.90f,
            center = center
        )

        // Neon split platter rim (Cyan + Magenta + Amber accent)
        val rimStroke = (radius * 0.16f).coerceAtLeast(1.3.dp.toPx())
        drawArc(
            color = Color(0xFF00EEFF).copy(alpha = ringAlpha),
            startAngle = 140f,
            sweepAngle = 155f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.84f, center.y - radius * 0.84f),
            size = Size(radius * 1.68f, radius * 1.68f),
            style = Stroke(width = rimStroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color(0xFFFF2A85).copy(alpha = ringAlpha),
            startAngle = -35f,
            sweepAngle = 145f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.84f, center.y - radius * 0.84f),
            size = Size(radius * 1.68f, radius * 1.68f),
            style = Stroke(width = rimStroke, cap = StrokeCap.Round)
        )

        // Subtle inner groove ring
        drawCircle(
            color = Color(0xFF475569).copy(alpha = 0.72f),
            radius = radius * 0.60f,
            center = center,
            style = Stroke(width = (radius * 0.05f).coerceAtLeast(0.7.dp.toPx()))
        )

        // Center "M" waveform monogram
        val mPath = Path().apply {
            moveTo(center.x - radius * 0.42f, center.y + radius * 0.28f)
            lineTo(center.x - radius * 0.25f, center.y - radius * 0.30f)
            lineTo(center.x, center.y + radius * 0.10f)
            lineTo(center.x + radius * 0.25f, center.y - radius * 0.30f)
            lineTo(center.x + radius * 0.42f, center.y + radius * 0.28f)
        }
        drawPath(
            path = mPath,
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF00EEFF), Color(0xFFFFFFFF), Color(0xFFFF2A85))
            ),
            style = Stroke(
                width = (radius * 0.18f).coerceAtLeast(1.4.dp.toPx()),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        // Center gold micro spindle glint
        drawCircle(
            color = Color(0xFFFFC125).copy(alpha = ringAlpha),
            radius = (radius * 0.075f).coerceAtLeast(0.9.dp.toPx()),
            center = Offset(center.x, center.y + radius * 0.10f)
        )
    }
}
