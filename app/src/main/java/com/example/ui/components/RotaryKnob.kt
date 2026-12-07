package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hardware-style DJ rotary knob with glowing LED arc ring, pointer line,
 * vertical drag sensitivity, double-tap reset, and optional tap-to-kill/mute.
 */
@Composable
fun RotaryKnob(
    value: Float, // 0f..1f
    onValueChange: (Float) -> Unit,
    label: String,
    accentColor: Color,
    tag: String,
    accessibilityLabel: String,
    modifier: Modifier = Modifier,
    knobSize: Dp = 36.dp,
    defaultValue: Float = 0.5f,
    isKilled: Boolean = false,
    bipolar: Boolean = true,
    onToggleKill: (() -> Unit)? = null
) {
    val palette = LocalVdjPalette.current
    val effectiveAccent = if (isKilled) palette.cueRed else accentColor

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Box(
            modifier = Modifier
                .size(knobSize)
                .testTag(tag)
                .semantics {
                    contentDescription = "$accessibilityLabel ${(value * 100).toInt()} percent${if (isKilled) ", muted" else ""}"
                }
                .pointerInput(value, onToggleKill) {
                    detectTapGestures(
                        onDoubleTap = { onValueChange(defaultValue) },
                        onTap = { onToggleKill?.invoke() }
                    )
                }
                .pointerInput(value) {
                    var current = value
                    detectDragGestures(
                        onDragStart = { current = value },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val delta = (-dragAmount.y + dragAmount.x * 0.5f) / 140f
                            current = (current + delta).coerceIn(0f, 1f)
                            onValueChange(current)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(knobSize)) {
                val r = size.minDimension / 2f
                if (r <= 1f) return@Canvas
                val center = Offset(size.width / 2f, size.height / 2f)
                val arcRadius = (r - 2.5.dp.toPx()).coerceAtLeast(1f)
                val startAngle = 135f
                val totalSweep = 270f

                // Track arc background
                drawArc(
                    color = palette.border,
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                    size = Size(arcRadius * 2f, arcRadius * 2f),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )

                // Active LED arc (bipolar from 12 o'clock or unipolar from min)
                val clamped = value.coerceIn(0f, 1f)
                if (bipolar) {
                    val midAngle = 270f
                    val sweep = (clamped - 0.5f) * totalSweep
                    drawArc(
                        color = if (isKilled) palette.cueRed.copy(alpha = 0.5f) else effectiveAccent,
                        startAngle = midAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                        size = Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                } else {
                    drawArc(
                        color = if (isKilled) palette.cueRed.copy(alpha = 0.5f) else effectiveAccent,
                        startAngle = startAngle,
                        sweepAngle = clamped * totalSweep,
                        useCenter = false,
                        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                        size = Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Brushed aluminum knob cap
                val capRadius = (r * 0.68f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.surfaceElevated, palette.background),
                        center = Offset(center.x - capRadius * 0.25f, center.y - capRadius * 0.25f),
                        radius = (capRadius * 1.4f).coerceAtLeast(1f)
                    ),
                    radius = capRadius,
                    center = center
                )
                drawCircle(
                    color = if (isKilled) palette.cueRed else palette.border,
                    radius = capRadius,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Pointer notch
                val pointerAngleDeg = startAngle + clamped * totalSweep
                val pointerRad = Math.toRadians(pointerAngleDeg.toDouble())
                val pStart = Offset(
                    center.x + (capRadius * 0.28f * cos(pointerRad)).toFloat(),
                    center.y + (capRadius * 0.28f * sin(pointerRad)).toFloat()
                )
                val pEnd = Offset(
                    center.x + (capRadius * 0.88f * cos(pointerRad)).toFloat(),
                    center.y + (capRadius * 0.88f * sin(pointerRad)).toFloat()
                )
                drawLine(
                    color = if (isKilled) palette.cueRed else palette.textPrimary,
                    start = pStart,
                    end = pEnd,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Text(
            text = if (isKilled) "X $label" else label,
            color = if (isKilled) palette.cueRed else palette.textSecondary,
            fontSize = 9.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = JetBrainsMonoFontFamily,
            maxLines = 1
        )
    }
}
