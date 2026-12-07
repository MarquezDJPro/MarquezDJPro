package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * Animated segmented club LED VU meter reacting to deck playback, channel volume,
 * stem activity, and master output.
 */
@Composable
fun VuMeterBar(
    isPlaying: Boolean,
    channelGain: Float,
    label: String,
    modifier: Modifier = Modifier,
    meterWidth: androidx.compose.ui.unit.Dp = 9.dp,
    ledWidth: androidx.compose.ui.unit.Dp = 6.dp
) {
    val palette = LocalVdjPalette.current
    var targetPeak by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, channelGain) {
        if (!isPlaying || channelGain <= 0.02f) {
            targetPeak = 0f
        } else {
            while (true) {
                val base = (channelGain * 0.78f).coerceIn(0f, 0.92f)
                val jitter = (Random.nextFloat() - 0.35f) * 0.25f
                targetPeak = (base + jitter).coerceIn(0.08f, 1f)
                delay(90L)
            }
        }
    }

    val smoothLevel by animateFloatAsState(
        targetValue = targetPeak,
        animationSpec = tween(durationMillis = 85),
        label = "vu_level"
    )

    Column(
        modifier = modifier.width(meterWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .width(ledWidth)
                .fillMaxHeight()
        ) {
            val segments = 12
            val gap = 2.dp.toPx()
            val segH = ((size.height - gap * (segments - 1)) / segments).coerceAtLeast(2f)
            val litCount = (smoothLevel * segments).toInt()

            for (i in 0 until segments) {
                val segFromBottom = segments - 1 - i
                val y = i * (segH + gap)
                val isLit = segFromBottom < litCount
                val segColor = when {
                    segFromBottom >= 10 -> palette.cueRed
                    segFromBottom >= 7 -> palette.warningAmber
                    else -> palette.playGreen
                }
                drawRoundRect(
                    color = if (isLit) segColor else palette.border.copy(alpha = 0.45f),
                    topLeft = Offset(0f, y),
                    size = Size(size.width, segH),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
        Text(
            text = label,
            color = palette.textSecondary,
            fontSize = 7.sp,
            fontFamily = JetBrainsMonoFontFamily
        )
    }
}
