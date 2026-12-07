package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DeckId
import com.example.model.JogMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hardware-authentic Black Vinyl Turntable Platter modeled after edjing Mix:
 * - Matte brushed black vinyl grooves + specular platter rim
 * - Bright cyan (#00E5FF) rotating slipmat needle synced 1:1 with deck playback/scratch
 * - Centered rotating artwork / music emblem spindle
 * - Clickable ±8% / ±16% / ±50% pitch-range badge in the bottom-right corner
 */
@Composable
fun JogWheel(
    deckId: DeckId,
    angleDegrees: Float,
    progressFraction: Float,
    isPlaying: Boolean,
    jogMode: JogMode,
    accentColor: Color,
    artworkBitmap: Bitmap?,
    trackTitle: String,
    pitchRangePercent: Float = 8f,
    onCyclePitchRange: () -> Unit = {},
    onJogTouch: (Boolean) -> Unit,
    onJogDelta: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val haptic = LocalHapticFeedback.current
    var lastAngleRad by remember { mutableFloatStateOf(0f) }
    var isTouched by remember { mutableStateOf(false) }

    val imageBitmap = remember(artworkBitmap) {
        artworkBitmap?.asImageBitmap()
    }

    val needleCyan = Color(0xFF00E5FF)

    BoxWithConstraints(
        modifier = modifier.padding(1.dp),
        contentAlignment = Alignment.Center
    ) {
        val platterSizeDp = minOf(maxWidth, maxHeight).coerceAtLeast(64.dp)
        val hubSizeDp = (platterSizeDp * 0.25f).coerceIn(22.dp, 46.dp)

        Box(
            modifier = Modifier
                .size(platterSizeDp)
                .testTag("deck_${deckId.label.lowercase()}_jog_wheel")
                .semantics {
                    contentDescription = "Deck ${deckId.label} vinyl jog wheel in ${jogMode.label} mode"
                }
                .pointerInput(deckId, jogMode) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            lastAngleRad = atan2(offset.y - cy, offset.x - cx)
                            isTouched = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onJogTouch(true)
                        },
                        onDragEnd = {
                            isTouched = false
                            onJogTouch(false)
                        },
                        onDragCancel = {
                            isTouched = false
                            onJogTouch(false)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val currentRad = atan2(change.position.y - cy, change.position.x - cx)
                            var diff = currentRad - lastAngleRad
                            if (diff > PI.toFloat()) diff -= (2f * PI.toFloat())
                            if (diff < -PI.toFloat()) diff += (2f * PI.toFloat())
                            lastAngleRad = currentRad
                            val normalizedDelta = diff / (2f * PI.toFloat()) * 4f
                            onJogDelta(normalizedDelta)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = (size.minDimension / 2f).coerceAtLeast(1f)
                if (radius <= 4f) return@Canvas
                val center = Offset(size.width / 2f, size.height / 2f)

                // Outer brushed steel & matte black hardware bezel
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF28303E),
                            Color(0xFF101319),
                            Color(0xFF06080B)
                        ),
                        center = Offset(center.x - radius * 0.22f, center.y - radius * 0.25f),
                        radius = radius * 1.4f
                    ),
                    radius = radius,
                    center = center
                )

                // Outer metallic ring border + active play halo
                drawCircle(
                    color = when {
                        isTouched -> palette.warningAmber
                        isPlaying -> accentColor.copy(alpha = 0.72f)
                        else -> Color(0xFF313949)
                    },
                    radius = (radius - 1.dp.toPx()).coerceAtLeast(1f),
                    center = center,
                    style = Stroke(width = if (isPlaying || isTouched) 1.8.dp.toPx() else 1.4.dp.toPx())
                )

                // Deep matte black vinyl surface
                val vinylRadius = (radius - 5.dp.toPx()).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF191D26), Color(0xFF0A0C11), Color(0xFF131720)),
                        center = center,
                        radius = vinylRadius
                    ),
                    radius = vinylRadius,
                    center = center
                )

                // Rotating Technics/CDJ strobe dots along outer bezel
                val strobeRadius = (radius - 2.8.dp.toPx()).coerceAtLeast(1f)
                val strobeDotColor = if (isTouched) palette.warningAmber else accentColor
                for (dotIdx in 0 until 32) {
                    val dotAngleRad = Math.toRadians((angleDegrees + dotIdx * (360f / 32f)).toDouble())
                    val dx = center.x + (strobeRadius * cos(dotAngleRad)).toFloat()
                    val dy = center.y + (strobeRadius * sin(dotAngleRad)).toFloat()
                    drawCircle(
                        color = strobeDotColor.copy(alpha = if (isPlaying || isTouched) 0.78f else 0.28f),
                        radius = if (dotIdx % 4 == 0) 1.3.dp.toPx() else 0.75.dp.toPx(),
                        center = Offset(dx, dy)
                    )
                }

                // Subtle circular vinyl record sheen highlight
                drawArc(
                    color = Color.White.copy(alpha = 0.065f),
                    startAngle = -140f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = Offset(center.x - vinylRadius * 0.72f, center.y - vinylRadius * 0.72f),
                    size = Size(vinylRadius * 1.44f, vinylRadius * 1.44f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                )

                // Micro concentric vinyl grooves
                for (factor in listOf(0.88f, 0.78f, 0.68f, 0.58f, 0.48f, 0.38f)) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.06f),
                        radius = (vinylRadius * factor).coerceAtLeast(1f),
                        center = center,
                        style = Stroke(width = 0.7.dp.toPx())
                    )
                }

                // Subtle outer progress rim arc
                val ringRadius = (radius - 4.4.dp.toPx()).coerceAtLeast(1f)
                drawArc(
                    color = accentColor.copy(alpha = if (isPlaying || isTouched) 0.78f else 0.24f),
                    startAngle = -90f,
                    sweepAngle = 360f * progressFraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                    size = Size(ringRadius * 2f, ringRadius * 2f),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )

                // Glowing Cyan Rotating Turntable Needle (signature hardware look)
                val angleRad = Math.toRadians((angleDegrees - 90f).toDouble())
                val startR = vinylRadius * 0.12f
                val endR = vinylRadius * 0.86f
                val p1 = Offset(
                    center.x + (startR * cos(angleRad)).toFloat(),
                    center.y + (startR * sin(angleRad)).toFloat()
                )
                val p2 = Offset(
                    center.x + (endR * cos(angleRad)).toFloat(),
                    center.y + (endR * sin(angleRad)).toFloat()
                )

                val activeNeedleColor = if (isTouched) palette.warningAmber else needleCyan
                // Soft outer neon glow behind needle
                drawLine(
                    color = activeNeedleColor.copy(alpha = 0.38f),
                    start = p1,
                    end = p2,
                    strokeWidth = 7.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Crisp tapered cue marker line
                drawLine(
                    color = activeNeedleColor,
                    start = p1,
                    end = p2,
                    strokeWidth = 3.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Center Rotating Spindle / Artwork Hub
            Box(
                modifier = Modifier
                    .size(hubSizeDp)
                    .graphicsLayer { rotationZ = angleDegrees }
                    .clip(CircleShape)
                    .background(Color(0xFF1A1E26))
                    .border(
                        width = 1.8.dp,
                        color = if (isTouched) palette.warningAmber else needleCyan,
                        shape = CircleShape
                    )
                    .testTag("deck_${deckId.label.lowercase()}_jog_center_logo"),
                contentAlignment = Alignment.Center
            ) {
                if (imageBitmap != null) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "Song artwork for $trackTitle",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A0D12))
                            .border(1.5.dp, needleCyan, CircleShape)
                    )
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val r = size.minDimension / 2f
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawCircle(
                            color = needleCyan.copy(alpha = 0.18f),
                            radius = r * 0.72f,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.dp.toPx())
                        )
                        val noteColor = if (isTouched) palette.warningAmber else Color.White.copy(alpha = 0.9f)
                        val leftX = cx - r * 0.20f
                        val rightX = cx + r * 0.20f
                        val topY = cy - r * 0.24f
                        val beam = Path().apply {
                            moveTo(leftX, topY)
                            lineTo(rightX + r * 0.04f, topY - r * 0.08f)
                            lineTo(rightX + r * 0.04f, topY + r * 0.04f)
                            lineTo(leftX, topY + r * 0.12f)
                            close()
                        }
                        drawPath(path = beam, color = noteColor)
                        drawLine(
                            color = noteColor,
                            start = Offset(leftX + r * 0.02f, topY + r * 0.05f),
                            end = Offset(leftX + r * 0.02f, cy + r * 0.22f),
                            strokeWidth = (r * 0.10f).coerceAtLeast(1.8f),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = noteColor,
                            start = Offset(rightX + r * 0.01f, topY - r * 0.03f),
                            end = Offset(rightX + r * 0.01f, cy + r * 0.14f),
                            strokeWidth = (r * 0.10f).coerceAtLeast(1.8f),
                            cap = StrokeCap.Round
                        )
                        drawOval(
                            color = noteColor,
                            topLeft = Rect(
                                leftX - r * 0.13f,
                                cy + r * 0.14f,
                                leftX + r * 0.06f,
                                cy + r * 0.30f
                            ).topLeft,
                            size = Size(r * 0.20f, r * 0.15f)
                        )
                        drawOval(
                            color = noteColor,
                            topLeft = Offset(rightX - r * 0.14f, cy + r * 0.06f),
                            size = Size(r * 0.20f, r * 0.15f)
                        )
                    }
                }
            }
        }

        // Bottom-Right Clickable Pitch Range Badge (±8 / ±16 / ±50)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(2.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF151922))
                .border(1.dp, Color(0xFF394252), RoundedCornerShape(4.dp))
                .clickable(onClick = onCyclePitchRange)
                .padding(horizontal = 5.dp, vertical = 2.dp)
                .testTag("deck_${deckId.label.lowercase()}_pitch_range_badge"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "±${pitchRangePercent.toInt()}",
                color = palette.textPrimary,
                fontSize = 8.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFontFamily
            )
        }
    }
}
