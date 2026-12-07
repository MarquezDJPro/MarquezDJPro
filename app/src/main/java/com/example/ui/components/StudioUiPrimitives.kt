package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.launch
import java.util.Locale

enum class StudioTone {
    PRIMARY_CYAN,
    ACTION_MAGENTA,
    PLAY_GREEN,
    WARN_AMBER,
    DANGER_RED,
    STEM_PURPLE,
    TITANIUM,
    GHOST
}

/**
 * Flagship beveled hardware button for Marquez DJ Pro.
 * Features anodized machined shell gradient, top specular sheen, recessed socket border,
 * active LED strip, tactile press compression, and >= 40-48dp accessible hit targets.
 */
@Composable
fun StudioHardwareButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: StudioTone = StudioTone.TITANIUM,
    active: Boolean = false,
    enabled: Boolean = true,
    subLabel: String? = null,
    minHeight: Dp = 40.dp,
    minWidth: Dp = 48.dp,
    fontSizeSp: Int = 10,
    horizontalPadding: Dp = 10.dp,
    cornerRadius: Dp = 8.dp,
    showLedStrip: Boolean = true,
    tag: String? = null,
    accessibilityLabel: String? = null
) {
    val palette = LocalVdjPalette.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = tween(durationMillis = 70),
        label = "studio_btn_scale"
    )

    val accentColor = when (tone) {
        StudioTone.PRIMARY_CYAN -> palette.deckA
        StudioTone.ACTION_MAGENTA -> palette.deckB
        StudioTone.PLAY_GREEN -> palette.playGreen
        StudioTone.WARN_AMBER -> palette.warningAmber
        StudioTone.DANGER_RED -> palette.cueRed
        StudioTone.STEM_PURPLE -> palette.fxPurple
        StudioTone.TITANIUM -> Color(0xFF94A3B8)
        StudioTone.GHOST -> palette.border
    }

    val isSolidFill = active || (tone != StudioTone.TITANIUM && tone != StudioTone.GHOST)
    val bgBrush = when {
        !enabled -> Brush.verticalGradient(
            colors = listOf(Color(0xFF1A1E28), Color(0xFF10131B))
        )
        tone == StudioTone.GHOST && !active -> Brush.verticalGradient(
            colors = listOf(palette.surfaceElevated.copy(alpha = 0.72f), palette.background.copy(alpha = 0.92f))
        )
        tone == StudioTone.TITANIUM && !active -> Brush.verticalGradient(
            colors = listOf(Color(0xFF2D3546), Color(0xFF1A202C), Color(0xFF11151E))
        )
        active -> Brush.verticalGradient(
            colors = listOf(accentColor, accentColor.copy(alpha = 0.80f))
        )
        else -> Brush.verticalGradient(
            colors = listOf(accentColor.copy(alpha = 0.28f), accentColor.copy(alpha = 0.14f))
        )
    }

    val borderBrush = if (active) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.65f), accentColor))
    } else if (!enabled) {
        Brush.verticalGradient(listOf(palette.border.copy(alpha = 0.35f), palette.border.copy(alpha = 0.25f)))
    } else {
        Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.78f), Color(0xFF0A0D13)))
    }

    val textColor = when {
        !enabled -> palette.textSecondary.copy(alpha = 0.55f)
        active -> palette.background
        else -> palette.textPrimary
    }

    val shape = RoundedCornerShape(cornerRadius)
    var boxMod = modifier
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .sizeIn(minWidth = minWidth, minHeight = minHeight)
        .clip(shape)
        .background(bgBrush)
        .border(width = if (active) 1.4.dp else 1.1.dp, brush = borderBrush, shape = shape)
        .drawWithContent {
            drawContent()
            // Top metallic specular rim
            drawLine(
                color = Color.White.copy(alpha = if (enabled) 0.18f else 0.05f),
                start = Offset(6f, 1.5f),
                end = Offset(size.width - 6f, 1.5f),
                strokeWidth = 1.2f
            )
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null
        ) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
        .padding(horizontal = horizontalPadding, vertical = 4.dp)

    if (!tag.isNullOrBlank()) {
        boxMod = boxMod.testTag(tag)
    }
    if (!accessibilityLabel.isNullOrBlank()) {
        boxMod = boxMod.semantics { contentDescription = accessibilityLabel }
    }

    Box(modifier = boxMod, contentAlignment = Alignment.Center) {
        if (showLedStrip) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.55f)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(
                        when {
                            !enabled -> Color.Transparent
                            active -> palette.background.copy(alpha = 0.68f)
                            else -> accentColor.copy(alpha = 0.85f)
                        }
                    )
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                color = textColor,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp + 2).sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = SpaceGroteskFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subLabel.isNullOrBlank()) {
                Text(
                    text = subLabel,
                    color = if (active) palette.background.copy(alpha = 0.82f) else palette.textSecondary,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Wraps any horizontally scrollable row with clear clickable ‹ and › arrow navigation buttons
 * so users visually see that more controls exist off-screen and can tap arrows to scroll smoothly.
 */
@Composable
fun HorizontalScrollWithArrows(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalVdjPalette.current.deckA,
    stepPx: Float = 220f,
    arrowSize: Dp = 28.dp,
    rowSpacing: Dp = 5.dp,
    tagPrefix: String = "hscroll",
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalVdjPalette.current
    val scope = rememberCoroutineScope()
    val canBack by remember(scrollState) { derivedStateOf { scrollState.value > 2 } }
    val canFwd by remember(scrollState) { derivedStateOf { scrollState.value < scrollState.maxValue - 2 } }
    val hasOverflow by remember(scrollState) { derivedStateOf { scrollState.maxValue > 4 } }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        ScrollArrowButton(
            symbol = "‹",
            enabled = canBack,
            visibleCue = hasOverflow,
            accentColor = accentColor,
            width = arrowSize,
            height = arrowSize,
            tag = "${tagPrefix}_left_arrow",
            accessibilityLabel = "Scroll left",
            onClick = { scope.launch { scrollState.animateScrollBy(-stepPx) } }
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(rowSpacing),
            content = content
        )

        ScrollArrowButton(
            symbol = "›",
            enabled = canFwd,
            visibleCue = hasOverflow,
            accentColor = accentColor,
            width = arrowSize,
            height = arrowSize,
            tag = "${tagPrefix}_right_arrow",
            accessibilityLabel = "Scroll right",
            onClick = { scope.launch { scrollState.animateScrollBy(stepPx) } }
        )
    }
}

/**
 * Wraps a vertical Column scroll area with sleek Up/Down navigation arrows and an interactive
 * scroll progress bar so users immediately know content can be scrolled vertically.
 */
@Composable
fun VerticalScrollWithArrows(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalVdjPalette.current.deckA,
    stepPx: Float = 240f,
    tagPrefix: String = "vscroll",
    content: @Composable () -> Unit
) {
    val palette = LocalVdjPalette.current
    val scope = rememberCoroutineScope()
    val canUp by remember(scrollState) { derivedStateOf { scrollState.value > 2 } }
    val canDown by remember(scrollState) { derivedStateOf { scrollState.value < scrollState.maxValue - 2 } }
    val hasOverflow by remember(scrollState) { derivedStateOf { scrollState.maxValue > 4 } }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(scrollState)
        ) {
            content()
        }

        Column(
            modifier = Modifier
                .width(30.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .background(palette.background.copy(alpha = 0.72f))
                .border(1.dp, palette.border.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .padding(vertical = 3.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            ScrollArrowButton(
                symbol = "▲",
                enabled = canUp,
                visibleCue = hasOverflow,
                accentColor = accentColor,
                width = 26.dp,
                height = 36.dp,
                tag = "${tagPrefix}_up_arrow",
                accessibilityLabel = "Scroll up",
                onClick = { scope.launch { scrollState.animateScrollBy(-stepPx) } }
            )

            // Vertical scroll rail indicator
            Box(
                modifier = Modifier
                    .weight(1f)
                    .width(4.dp)
                    .padding(vertical = 4.dp)
                    .clip(CircleShape)
                    .background(palette.border.copy(alpha = 0.45f)),
                contentAlignment = Alignment.TopCenter
            ) {
                val frac = if (scrollState.maxValue > 0) {
                    (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.22f + frac * 0.78f)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = if (hasOverflow) 0.85f else 0.25f))
                )
            }

            ScrollArrowButton(
                symbol = "▼",
                enabled = canDown,
                visibleCue = hasOverflow,
                accentColor = accentColor,
                width = 26.dp,
                height = 36.dp,
                tag = "${tagPrefix}_down_arrow",
                accessibilityLabel = "Scroll down",
                onClick = { scope.launch { scrollState.animateScrollBy(stepPx) } }
            )
        }
    }
}

/**
 * Wraps a LazyColumn with a docked Up/Down arrow navigation rail so large file/track lists
 * clearly expose scroll controls and allow instant step-scrolling.
 */
@Composable
fun LazyColumnScrollArrows(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalVdjPalette.current.deckA,
    tagPrefix: String = "lazyscroll",
    content: @Composable () -> Unit
) {
    val palette = LocalVdjPalette.current
    val scope = rememberCoroutineScope()
    val canUp by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val canDown by remember(listState) { derivedStateOf { listState.canScrollForward } }
    val hasOverflow by remember(listState) { derivedStateOf { canUp || canDown } }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            content()
        }

        Column(
            modifier = Modifier
                .width(30.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .background(palette.background.copy(alpha = 0.78f))
                .border(1.dp, palette.border.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                .padding(vertical = 3.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            ScrollArrowButton(
                symbol = "▲",
                enabled = canUp,
                visibleCue = hasOverflow,
                accentColor = accentColor,
                width = 26.dp,
                height = 36.dp,
                tag = "${tagPrefix}_up_arrow",
                accessibilityLabel = "Scroll list up",
                onClick = {
                    scope.launch {
                        val target = (listState.firstVisibleItemIndex - 3).coerceAtLeast(0)
                        listState.animateScrollToItem(target)
                    }
                }
            )

            Text(
                text = "↕",
                color = if (hasOverflow) accentColor else palette.textSecondary.copy(alpha = 0.4f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            ScrollArrowButton(
                symbol = "▼",
                enabled = canDown,
                visibleCue = hasOverflow,
                accentColor = accentColor,
                width = 26.dp,
                height = 36.dp,
                tag = "${tagPrefix}_down_arrow",
                accessibilityLabel = "Scroll list down",
                onClick = {
                    scope.launch {
                        val total = listState.layoutInfo.totalItemsCount
                        if (total > 0) {
                            val target = (listState.firstVisibleItemIndex + 3).coerceAtMost(total - 1)
                            listState.animateScrollToItem(target)
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun ScrollArrowButton(
    symbol: String,
    enabled: Boolean,
    visibleCue: Boolean,
    accentColor: Color,
    width: Dp,
    height: Dp,
    tag: String,
    accessibilityLabel: String,
    onClick: () -> Unit
) {
    val palette = LocalVdjPalette.current
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .sizeIn(minWidth = width, minHeight = height)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (enabled) Brush.verticalGradient(listOf(Color(0xFF283142), Color(0xFF141923)))
                else Brush.verticalGradient(listOf(palette.surface, palette.background))
            )
            .border(
                width = 1.dp,
                color = when {
                    enabled -> accentColor.copy(alpha = 0.85f)
                    visibleCue -> palette.border.copy(alpha = 0.55f)
                    else -> palette.border.copy(alpha = 0.28f)
                },
                shape = RoundedCornerShape(6.dp)
            )
            .alpha(if (enabled) 1f else if (visibleCue) 0.48f else 0.30f)
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .testTag(tag)
            .semantics { contentDescription = accessibilityLabel },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = if (enabled) accentColor else palette.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

/**
 * Reusable Pre-Play Track Metadata Pills showing BPM, Camelot Key, Energy level meter (E1..E10),
 * and Duration so DJs can inspect a song's full mix readiness before pressing Play.
 */
@Composable
fun TrackMetricsBadgeRow(
    bpm: Double,
    musicalKey: String,
    energy: Int,
    durationSeconds: Int = 0,
    isPreAnalyzed: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val clampedEnergy = energy.coerceIn(1, 10)
    val energyColor = when {
        clampedEnergy >= 8 -> palette.cueRed
        clampedEnergy >= 6 -> palette.warningAmber
        clampedEnergy >= 4 -> palette.playGreen
        else -> palette.deckA
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // BPM Pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(palette.warningAmber.copy(alpha = 0.16f))
                .border(1.dp, palette.warningAmber.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = if (bpm > 0.0) String.format(Locale.US, "%.1f BPM", bpm) else "-- BPM",
                color = palette.warningAmber,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily,
                maxLines = 1
            )
        }

        // Camelot Key Pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(palette.fxPurple.copy(alpha = 0.18f))
                .border(1.dp, palette.fxPurple.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = "KEY ${musicalKey.ifBlank { "--" }}",
                color = palette.fxPurple,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily,
                maxLines = 1
            )
        }

        // Energy Pill + 5-segment mini bar (E1..E10)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(energyColor.copy(alpha = 0.14f))
                .border(1.dp, energyColor.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "E$clampedEnergy",
                color = energyColor,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily,
                maxLines = 1
            )
            Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                val activeBars = ((clampedEnergy + 1) / 2).coerceIn(1, 5)
                for (bar in 1..5) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height((4 + bar).dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(if (bar <= activeBars) energyColor else palette.border.copy(alpha = 0.4f))
                    )
                }
            }
        }

        if (durationSeconds > 0) {
            Text(
                text = formatSeconds(durationSeconds.toDouble()),
                color = palette.textSecondary,
                fontSize = 8.5.sp,
                fontFamily = JetBrainsMonoFontFamily,
                maxLines = 1
            )
        }

        if (!isPreAnalyzed) {
            Text(
                text = "SCANNING…",
                color = palette.playGreen,
                fontSize = 7.5.sp,
                fontFamily = JetBrainsMonoFontFamily,
                maxLines = 1
            )
        }
    }
}
