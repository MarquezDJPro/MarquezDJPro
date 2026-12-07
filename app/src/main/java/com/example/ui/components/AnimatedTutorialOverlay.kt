package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.audio.MarquezEngineRegistry
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.cos
import kotlin.math.sin

private data class TutorialStep(
    val badge: String,
    val title: String,
    val subtitle: String,
    val highlights: List<String>,
    val accentKind: Int
)

private val TUTORIAL_STEPS = listOf(
    TutorialStep(
        badge = "STEP 1 / 5 • CONSOLE OVERVIEW",
        title = "Welcome to Marquez DJ Pro",
        subtitle = "Built for real mobile club performance with tactile titanium hardware buttons, arrow navigation on every scrollable bar, and 15 concert engines.",
        highlights = listOf(
            "Use ‹ › arrows on toolbars & crates or ▲ ▼ arrows on song lists anytime.",
            "Double-tap any knob or fader cap to snap back to neutral.",
            "Works 100% offline — optional Google Sign-In backs up your mixes & crates."
        ),
        accentKind = 0
    ),
    TutorialStep(
        badge = "STEP 2 / 5 • CENTERED TEMPO",
        title = "Center-Zero Neutral Tempo Fader",
        subtitle = "Your Tempo slider starts locked cleanly at exact center (0.0%) with a green center detent and zero colored rail fill — clear and distraction-free.",
        highlights = listOf(
            "Slide Up (-) to speed up or Down (+) to slow down smoothly.",
            "Tap the glowing 0% button below Tempo to snap straight back to center.",
            "Hit SYNC next to Play to beat-match Deck A & Deck B automatically."
        ),
        accentKind = 1
    ),
    TutorialStep(
        badge = "STEP 3 / 5 • AUTO SONG LIBRARY",
        title = "Zero-Folder Auto Song Finder + Pre-Play Info",
        subtitle = "No confusing manual folder setup! Tap FILES or CRATES and every song shows BPM, Camelot Key & Energy (E1–E10) before you hit Play.",
        highlights = listOf(
            "Tap AUTO-FIND to discover all audio & MP4 files across your device.",
            "Tap + ADD SONGS to pick multiple tracks directly into your permanent library.",
            "Tap ▶ CUE TEST on any song to audition it cleanly before loading to a deck."
        ),
        accentKind = 2
    ),
    TutorialStep(
        badge = "STEP 4 / 5 • STEMS 2.0 & CONCERT DSP",
        title = "Real-Time 4-Stem Separation & Concert Engine",
        subtitle = "Solo Vocals (Acapella), strip Drums/Bass, swap Bass across decks, and push club-ready Concert Arena mastering with 18Hz sub clarity.",
        highlights = listOf(
            "Tap STEMS on Deck A or B for instant Acapella, Instrumental & Drum Mute.",
            "Every audio waveform displays color-coded Sub-Bass, Mids, Vocals & Highs.",
            "Tap the center Concert badge to switch Arena, Club, Studio, or Midnight DSP."
        ),
        accentKind = 3
    ),
    TutorialStep(
        badge = "STEP 5 / 5 • ZERO-STATIC SAMPLER",
        title = "Zero-Static Custom Sampler + Test Audio",
        subtitle = "All 8 sampler pads start clean and empty. Check your speaker balance anytime with ▶ TEST AUDIO, then load your own SFX from the in-app picker.",
        highlights = listOf(
            "Tap SAMPLER or 'Edit pads' on the bottom dock to customize all 8 slots.",
            "Test audio runs a lossless click-free sound check before you place SFX.",
            "Tap GUIDE, CREDITS, or LAWS in the top bar anytime you want a refresher."
        ),
        accentKind = 4
    )
)

@Composable
fun AnimatedTutorialOverlay(
    onSkipIt: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    var currentIdx by rememberSaveable { mutableIntStateOf(0) }
    val step = TUTORIAL_STEPS[currentIdx]
    val bodyScroll = rememberScrollState()

    val infinite = rememberInfiniteTransition(label = "tutorial_anim")
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tut_spin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tut_pulse"
    )

    val stepAccent = when (step.accentKind) {
        0 -> palette.deckA
        1 -> palette.playGreen
        2 -> palette.warningAmber
        3 -> palette.fxPurple
        else -> palette.deckB
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xEE05070B))
            .clickable(enabled = true, onClick = {}) // Modal barrier
            .padding(12.dp)
            .testTag("animated_tutorial_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF171D2B), Color(0xFF0A0D14))
                    )
                )
                .border(1.4.dp, stepAccent.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Header Row: Logo + Badge + SKIP IT button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MarquezBrandLogoMark(size = 24.dp, isPlayingPulse = true)
                    Column {
                        Text(
                            text = "INTERACTIVE BOOTH TOUR • ${MarquezEngineRegistry.activeEngineVersion}",
                            color = stepAccent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            text = step.badge,
                            color = palette.textSecondary,
                            fontSize = 9.sp,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }

                StudioHardwareButton(
                    label = "SKIP IT ✕",
                    tone = StudioTone.WARN_AMBER,
                    active = true,
                    minHeight = 40.dp,
                    minWidth = 88.dp,
                    fontSizeSp = 11,
                    tag = "startup_intro_skip_btn",
                    accessibilityLabel = "Skip animated tutorial and continue",
                    onClick = onSkipIt
                )
            }

            // Middle Animated Stage: Left Visual Stage + Right Step Instructions
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Animated Graphic Stage
                Box(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF070A0F))
                        .border(1.dp, stepAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = step.accentKind,
                        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                        label = "tut_graphic"
                    ) { kind ->
                        TutorialStepVisual(
                            kind = kind,
                            spinDeg = spinDeg,
                            pulse = pulse,
                            accent = stepAccent,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Scrollable Instruction Card with Vertical Arrow Nav
                VerticalScrollWithArrows(
                    scrollState = bodyScroll,
                    accentColor = stepAccent,
                    tagPrefix = "tutorial_scroll",
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0E131D))
                        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            text = step.title,
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = SpaceGroteskFontFamily
                        )
                        Text(
                            text = step.subtitle,
                            color = palette.textSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                        step.highlights.forEachIndexed { idx, bullet ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Color(0xFF151B28))
                                    .border(1.dp, stepAccent.copy(alpha = 0.35f), RoundedCornerShape(7.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(stepAccent.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        color = stepAccent,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                                Text(
                                    text = bullet,
                                    color = palette.textPrimary,
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Step Dots + Prev / Next / Finish Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TUTORIAL_STEPS.forEachIndexed { idx, _ ->
                        val active = idx == currentIdx
                        Box(
                            modifier = Modifier
                                .width(if (active) 24.dp else 9.dp)
                                .height(9.dp)
                                .clip(CircleShape)
                                .background(if (active) stepAccent else palette.border)
                                .clickable { currentIdx = idx }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioHardwareButton(
                        label = "‹ PREV",
                        tone = StudioTone.TITANIUM,
                        enabled = currentIdx > 0,
                        minHeight = 40.dp,
                        tag = "tutorial_prev_btn",
                        onClick = { if (currentIdx > 0) currentIdx-- }
                    )
                    if (currentIdx < TUTORIAL_STEPS.lastIndex) {
                        StudioHardwareButton(
                            label = "NEXT ›",
                            tone = StudioTone.PRIMARY_CYAN,
                            active = true,
                            minHeight = 40.dp,
                            tag = "tutorial_next_btn",
                            onClick = { currentIdx++ }
                        )
                    } else {
                        StudioHardwareButton(
                            label = "START MIXING ✓",
                            tone = StudioTone.PLAY_GREEN,
                            active = true,
                            minHeight = 40.dp,
                            tag = "tutorial_finish_btn",
                            onClick = onFinish
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorialStepVisual(
    kind: Int,
    spinDeg: Float,
    pulse: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    when (kind) {
        0 -> {
            // Animated Jog Platter + LED ring
            Canvas(modifier = modifier) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * 0.36f
                drawCircle(color = Color(0xFF151B28), radius = r, center = c)
                drawCircle(
                    color = accent.copy(alpha = 0.35f + 0.5f * pulse),
                    radius = r,
                    center = c,
                    style = Stroke(width = 3.dp.toPx())
                )
                drawCircle(color = Color(0xFF0A0D13), radius = r * 0.55f, center = c)
                val rad = Math.toRadians(spinDeg.toDouble())
                val tip = Offset(
                    c.x + (r * 0.85f * cos(rad)).toFloat(),
                    c.y + (r * 0.85f * sin(rad)).toFloat()
                )
                drawLine(color = Color.White, start = c, end = tip, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(color = accent, radius = 6.dp.toPx(), center = c)
            }
        }
        1 -> {
            // Centered Zero-Blue Neutral Tempo Fader Animation
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "TEMPO",
                    color = Color(0xFF22C55E),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Canvas(modifier = Modifier.weight(1f).width(70.dp)) {
                    val cx = size.width / 2f
                    val h = size.height
                    for (i in 0..8) {
                        val y = h * (0.12f + 0.76f * (i / 8f))
                        val isCenter = i == 4
                        drawLine(
                            color = if (isCenter) Color(0xFF22C55E) else Color(0xFF475569),
                            start = Offset(cx - if (isCenter) 18.dp.toPx() else 9.dp.toPx(), y),
                            end = Offset(cx + if (isCenter) 18.dp.toPx() else 9.dp.toPx(), y),
                            strokeWidth = if (isCenter) 2.2.dp.toPx() else 1.1.dp.toPx()
                        )
                    }
                    // Dark recessed slot (ZERO blue fill!)
                    drawLine(
                        color = Color(0xFF04060A),
                        start = Offset(cx, h * 0.1f),
                        end = Offset(cx, h * 0.9f),
                        strokeWidth = 6.dp.toPx()
                    )
                    // Green center zero detent
                    drawCircle(
                        color = Color(0xFF22C55E),
                        radius = 4.dp.toPx(),
                        center = Offset(cx, h * 0.5f)
                    )
                    // Neutral silver cap centered
                    val capY = h * (0.5f + 0.04f * sin(spinDeg * 0.03f))
                    drawRoundRect(
                        color = Color(0xFF334155),
                        topLeft = Offset(cx - 18.dp.toPx(), capY - 8.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(36.dp.toPx(), 16.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(cx - 12.dp.toPx(), capY),
                        end = Offset(cx + 12.dp.toPx(), capY),
                        strokeWidth = 2.4.dp.toPx()
                    )
                }
                Text(
                    text = "0.0% CENTERED",
                    color = Color(0xFF22C55E),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }
        2 -> {
            // Auto Song Library & Pre-Play BPM/Key/Energy card preview
            Column(
                modifier = modifier.padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "PRE-PLAY SONG INFO",
                    color = accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF141A26))
                        .border(1.2.dp, accent.copy(alpha = 0.6f + 0.3f * pulse), RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Concert Sound Check",
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    TrackMetricsBadgeRow(
                        bpm = 124.0,
                        musicalKey = "8A",
                        energy = 8,
                        durationSeconds = 15
                    )
                }
                Text(
                    text = "BPM • CAMELOT KEY • ENERGY",
                    color = palette.textSecondary,
                    fontSize = 8.sp,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }
        3 -> {
            // Animated 4-Stem Concert Spectrum Visualizer
            Canvas(modifier = modifier) {
                val cols = 12
                val barW = size.width / (cols * 1.6f)
                val gap = barW * 0.6f
                val stemCols = listOf(
                    Color(0xFF38BDF8), // Vocal
                    Color(0xFFA855F7), // Inst
                    Color(0xFF22C55E), // Bass
                    Color(0xFFF59E0B)  // Drums
                )
                for (i in 0 until cols) {
                    val phase = spinDeg * 0.05f + i * 0.7f
                    val hFrac = (0.25f + 0.55f * ((sin(phase) + 1f) * 0.5f)).coerceIn(0.15f, 0.85f)
                    val x = gap + i * (barW + gap)
                    val h = size.height * hFrac
                    drawRoundRect(
                        color = stemCols[i % 4].copy(alpha = 0.85f),
                        topLeft = Offset(x, size.height * 0.88f - h),
                        size = androidx.compose.ui.geometry.Size(barW, h),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                    )
                }
            }
        }
        else -> {
            // Animated 8-Slot Zero-Static Sampler Preview
            Column(
                modifier = modifier.padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "▶ TEST AUDIO READY",
                    color = palette.playGreen,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily
                )
                for (r in 0..1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (c in 0..3) {
                            val idx = r * 4 + c + 1
                            val lit = ((spinDeg / 45f).toInt() % 8) + 1 == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (lit) accent.copy(alpha = 0.35f) else Color(0xFF141923))
                                    .border(1.dp, if (lit) accent else palette.border, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "S$idx",
                                    color = if (lit) Color.White else palette.textSecondary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Marquez DJ Pro ${BuildConfig.VERSION_NAME}",
                    color = palette.textSecondary,
                    fontSize = 8.sp,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }
    }
}
