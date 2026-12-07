package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import kotlin.math.roundToInt

@Composable
fun DjActionButton(
    label: String,
    active: Boolean,
    accentColor: Color,
    tag: String,
    accessibilityLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 28.dp,
    minWidth: Dp = 28.dp,
    fontSizeSp: Int = 10,
    subLabel: String? = null,
    showLedStrip: Boolean = false
) {
    val palette = LocalVdjPalette.current
    val haptic = LocalHapticFeedback.current
    val bgBrush = if (active) {
        Brush.verticalGradient(
            colors = listOf(accentColor, accentColor.copy(alpha = 0.78f))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF2C3446), Color(0xFF1A202D), Color(0xFF10141D))
        )
    }
    val contentColor = if (active) palette.background else palette.textPrimary
    val borderBrush = if (active) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), accentColor))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF0F131B)))
    }

    Box(
        modifier = modifier
            .sizeIn(minWidth = minWidth, minHeight = minHeight)
            .clip(RoundedCornerShape(7.dp))
            .background(bgBrush)
            .border(
                width = if (palette.isHighContrast || active) 1.4.dp else 1.1.dp,
                brush = borderBrush,
                shape = RoundedCornerShape(7.dp)
            )
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 5.dp, vertical = 3.dp)
            .testTag(tag)
            .semantics { contentDescription = accessibilityLabel },
        contentAlignment = Alignment.Center
    ) {
        // Subtle metallic top specular highlight rim
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(0.75f)
                .height(1.dp)
                .background(Color.White.copy(alpha = if (active) 0.35f else 0.14f))
        )
        if (showLedStrip) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 1.dp)
                    .fillMaxWidth(0.55f)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (active) palette.background.copy(alpha = 0.75f) else accentColor.copy(alpha = 0.82f))
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                color = contentColor,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp + 2).sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subLabel != null) {
                Text(
                    text = subLabel,
                    color = if (active) palette.background.copy(alpha = 0.85f) else palette.textSecondary,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun VerticalFader(
    value: Float, // 0f (bottom) .. 1f (top)
    onValueChange: (Float) -> Unit,
    accentColor: Color,
    label: String,
    valueText: String,
    tag: String,
    accessibilityLabel: String,
    modifier: Modifier = Modifier,
    inverted: Boolean = false,
    defaultValue: Float? = null,
    faderWidth: Dp = 42.dp,
    showRailFill: Boolean = true,
    centerDetentColor: Color? = null,
    capBorderColor: Color = accentColor,
    valueColor: Color? = null
) {
    val palette = LocalVdjPalette.current
    val haptic = LocalHapticFeedback.current
    var trackHeightPx by remember { mutableIntStateOf(1) }
    val density = LocalDensity.current

    Column(
        modifier = modifier.then(if (faderWidth != Dp.Unspecified) Modifier.width(faderWidth) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                color = palette.textSecondary,
                fontSize = 8.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFontFamily,
                maxLines = 1
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .sizeIn(minHeight = 20.dp)
                .onSizeChanged { trackHeightPx = it.height.coerceAtLeast(1) }
                .testTag(tag)
                .semantics { contentDescription = "$accessibilityLabel, $valueText" }
                .pointerInput(defaultValue, inverted) {
                    detectTapGestures(
                        onDoubleTap = if (defaultValue != null) {
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onValueChange(defaultValue)
                            }
                        } else null,
                        onTap = { offset ->
                            val h = trackHeightPx.toFloat().coerceAtLeast(1f)
                            val raw = 1f - (offset.y / h).coerceIn(0f, 1f)
                            val mapped = if (inverted) 1f - raw else raw
                            onValueChange(mapped.coerceIn(0f, 1f))
                        }
                    )
                }
                .pointerInput(inverted) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val h = trackHeightPx.toFloat().coerceAtLeast(1f)
                        val raw = 1f - (change.position.y / h).coerceIn(0f, 1f)
                        val mapped = if (inverted) 1f - raw else raw
                        onValueChange(mapped.coerceIn(0f, 1f))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val compactTrack = maxHeight < 60.dp
            val capHeight = if (compactTrack) 12.dp else 15.dp
            val capWidth = (maxWidth - 4.dp).coerceIn(18.dp, 28.dp)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(vertical = 5.dp)
            ) {
                if (size.height <= 2f) return@Canvas
                val centerX = size.width / 2f
                val h = size.height
                val steps = if (h < 90f) 4 else 8
                for (i in 0..steps) {
                    val y = h * (i / steps.toFloat())
                    val isCenter = i == steps / 2
                    val tickW = if (isCenter) 10.5.dp.toPx() else 5.5.dp.toPx()
                    val tickColor = if (isCenter) {
                        (centerDetentColor ?: accentColor).copy(alpha = 0.92f)
                    } else {
                        palette.border.copy(alpha = 0.85f)
                    }
                    drawLine(
                        color = tickColor,
                        start = Offset(centerX - tickW, y),
                        end = Offset(centerX + tickW, y),
                        strokeWidth = if (isCenter) 1.6.dp.toPx() else 0.9.dp.toPx()
                    )
                }
                // Deep recessed hardware slot track
                drawLine(
                    color = Color(0xFF04060A),
                    start = Offset(centerX, 0f),
                    end = Offset(centerX, h),
                    strokeWidth = 5.dp.toPx()
                )
                if (showRailFill) {
                    val displayFrac = if (inverted) 1f - value else value
                    val fillTopY = if (inverted) 0f else h * (1f - displayFrac.coerceIn(0f, 1f))
                    val fillBottomY = if (inverted) h * displayFrac.coerceIn(0f, 1f) else h
                    drawLine(
                        color = accentColor.copy(alpha = 0.82f),
                        start = Offset(centerX, fillTopY),
                        end = Offset(centerX, fillBottomY),
                        strokeWidth = 2.6.dp.toPx()
                    )
                } else if (centerDetentColor != null) {
                    // Clean center-zero detent dot (zero colored rail fill!)
                    drawCircle(
                        color = centerDetentColor.copy(alpha = 0.92f),
                        radius = 2.6.dp.toPx(),
                        center = Offset(centerX, h / 2f)
                    )
                }
            }

            // Brushed aluminum contoured fader cap with illuminated center slit
            val displayFrac = if (inverted) 1f - value else value
            val usablePx = (trackHeightPx - with(density) { (capHeight + 2.dp).toPx() }).coerceAtLeast(1f)
            val offsetY = ((0.5f - displayFrac) * usablePx).roundToInt()

            Box(
                modifier = Modifier
                    .offset { IntOffset(0, offsetY) }
                    .width(capWidth)
                    .height(capHeight)
                    .clip(RoundedCornerShape(3.5.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF434E63), Color(0xFF1A202C), Color(0xFF0A0D13))
                        )
                    )
                    .border(1.3.dp, capBorderColor.copy(alpha = 0.94f), RoundedCornerShape(3.5.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width((capWidth - 6.dp).coerceAtLeast(10.dp))
                        .height(2.2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(Color.White)
                )
            }
        }
        Text(
            text = valueText,
            color = valueColor ?: palette.textPrimary,
            fontSize = 8.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = JetBrainsMonoFontFamily,
            maxLines = 1
        )
    }
}

@Composable
fun EqBandRow(
    bandLabel: String,
    value: Float,
    isKilled: Boolean,
    accentColor: Color,
    sliderTag: String,
    killTag: String,
    onValueChange: (Float) -> Unit,
    onToggleKill: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 36.dp, minHeight = 28.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (isKilled) palette.cueRed else palette.surfaceElevated)
                .border(
                    1.dp,
                    if (isKilled) palette.cueRed else palette.border,
                    RoundedCornerShape(5.dp)
                )
                .clickable(onClick = onToggleKill)
                .testTag(killTag)
                .semantics {
                    contentDescription = "$bandLabel kill switch, ${if (isKilled) "active" else "off"}"
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isKilled) "KILL" else bandLabel,
                color = if (isKilled) palette.background else palette.textPrimary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFontFamily
            )
        }

        androidx.compose.material3.Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .testTag(sliderTag)
                .semantics { contentDescription = "$bandLabel level ${(value * 100).toInt()} percent" },
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = if (isKilled) palette.textSecondary else accentColor,
                activeTrackColor = if (isKilled) palette.textSecondary else accentColor,
                inactiveTrackColor = palette.border
            )
        )
    }
}
