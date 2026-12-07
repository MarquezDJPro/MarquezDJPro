package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.audio.MarquezEngineRegistry
import com.example.ui.components.MarquezBrandLogoMark
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.components.VerticalScrollWithArrows
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Auto-Scrolling Credits & Complete Feature Showcase Modal for Marquez DJ Pro.
 * Lists creator credits, live app/engine version stamps, all built DJ capabilities,
 * and every upgraded audio/DSP/MIR engine in MarquezEngineRegistry.
 */
@Composable
fun CreditsShowcaseSheet(
    onOpenLawsForm: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val palette = LocalVdjPalette.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    var autoScrollActive by remember { mutableStateOf(true) }
    var speedMultiplier by remember { mutableFloatStateOf(1f) }
    val allEngines = remember { MarquezEngineRegistry.getAllEngines() }

    LaunchedEffect(autoScrollActive, speedMultiplier) {
        while (autoScrollActive) {
            delay(32L)
            if (!scrollState.isScrollInProgress) {
                if (scrollState.value < scrollState.maxValue) {
                    val next = (scrollState.value + (1.6f * speedMultiplier).toInt().coerceAtLeast(1))
                        .coerceAtMost(scrollState.maxValue)
                    scrollState.scrollTo(next)
                } else if (scrollState.maxValue > 0) {
                    delay(1800L)
                    if (autoScrollActive) {
                        scrollState.animateScrollTo(0)
                    }
                }
            }
        }
    }

    val builtFeatureGroups = remember {
        listOf(
            "Dual Flagship DJ Console & Vinyl Decks" to
                "Zero-latency dual jog wheels with scratch/nudge physics, Album Art platters, Dual-Deck Parallel Waveforms, AutoMix Crossfader, and Centered Zero-Blue Neutral Tempo Fader with 0% center lock.",
            "Concert Master Audio & 4-Stem Separation Studio" to
                "Real-time LR4 24dB/oct 4-Stem isolation (Vocal, Instruments, Bass, Drums), one-tap Acapella & Instrumental, Bass Swap across decks, Vocal Echo-Out, and 18Hz sub-clean Arena/Club/Studio Mastering Bus.",
            "Zero-Folder Auto Song Library & Pre-Play Analyzer" to
                "Automatic song finder across MediaStore, Downloads, Music, and added tracks—displaying BPM, Camelot Harmonic Key, Energy rating (E1–E10), and CUE TEST before you ever press Play.",
            "Zero-Static Custom Sampler + Built-In Test Audio" to
                "8 completely clean customizable SFX pads with soft anti-click envelopes plus an original 100% no-copyright Concert Sound Check generator to test speaker clarity anytime.",
            "Genius Studio, Step-Gate & Live Club Mic" to
                "Autonomous phrase-synced Stem Morph transitions, Camelot Energy Flow track recommender, programmable 1/8 Trance Step-Gate slicer, Vinyl Brake FX, and Club Mic Talkover Auto-Ducker.",
            "Dual MP4 Video DJ, MIDI Hardware & Cloud Vault" to
                "Side-by-side MP4 video mixing (Blend, Wipe, Split, Zoom), USB OTG & Bluetooth LE MIDI controllers with live MIDI Learn, WAV Set Recording, Animated Tour, and optional Google Cloud Sync."
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.surfaceElevated, palette.surface)
                )
            )
            .padding(10.dp)
            .testTag("credits_showcase_sheet"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header Controls with Play/Pause Auto-Scroll, Speed, Restart, Laws & Exit
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                MarquezBrandLogoMark(size = 24.dp, isPlayingPulse = autoScrollActive)
                Column {
                    Text(
                        text = "CREDITS & FEATURES • v${BuildConfig.VERSION_NAME}",
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = SpaceGroteskFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${allEngines.size} Live Concert & DJ Engines Active • Auto-Scroll Showcase",
                        color = palette.deckA,
                        fontSize = 9.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                StudioHardwareButton(
                    label = if (autoScrollActive) "⏸ PAUSE" else "▶ SCROLL",
                    tone = if (autoScrollActive) StudioTone.WARN_AMBER else StudioTone.PLAY_GREEN,
                    active = autoScrollActive,
                    minHeight = 38.dp,
                    fontSizeSp = 9,
                    tag = "credits_toggle_autoscroll_btn",
                    onClick = { autoScrollActive = !autoScrollActive }
                )
                StudioHardwareButton(
                    label = if (speedMultiplier > 1.5f) "2x SPEED" else "1x SPEED",
                    tone = StudioTone.PRIMARY_CYAN,
                    minHeight = 38.dp,
                    fontSizeSp = 9,
                    onClick = { speedMultiplier = if (speedMultiplier > 1.5f) 1f else 2f }
                )
                StudioHardwareButton(
                    label = "↺ TOP",
                    tone = StudioTone.TITANIUM,
                    minHeight = 38.dp,
                    fontSizeSp = 9,
                    onClick = { scope.launch { scrollState.animateScrollTo(0) } }
                )
                StudioHardwareButton(
                    label = "LAWS",
                    tone = StudioTone.STEM_PURPLE,
                    minHeight = 38.dp,
                    fontSizeSp = 9,
                    onClick = onOpenLawsForm
                )
                StudioHardwareButton(
                    label = "EXIT",
                    tone = StudioTone.DANGER_RED,
                    active = true,
                    minHeight = 38.dp,
                    fontSizeSp = 9,
                    tag = "credits_close_btn",
                    onClick = onClose
                )
            }
        }

        // Scrollable Credits Body with Up/Down Arrows
        VerticalScrollWithArrows(
            scrollState = scrollState,
            accentColor = palette.deckA,
            tagPrefix = "credits_scroll",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.background)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Hero Creator Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    palette.deckA.copy(alpha = 0.16f),
                                    palette.fxPurple.copy(alpha = 0.16f)
                                )
                            )
                        )
                        .border(1.2.dp, palette.deckA.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "MARQUEZ DJ PRO • OFFICIAL RELEASE",
                        color = palette.deckA,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = SpaceGroteskFontFamily
                    )
                    Text(
                        text = "Build ${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE}) • ${MarquezEngineRegistry.activeEngineVersion}",
                        color = palette.warningAmber,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    Text(
                        text = "Created & Directed by Marquez Studio • Engineered for Mobile Performers, Event DJs & Bedroom Producers",
                        color = palette.textPrimary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "100% Original App Architecture • Zero Copyrighted Built-In Audio • Play-Compliant Privacy First",
                        color = palette.playGreen,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }

                Text(
                    text = "COMPLETE FEATURE CATALOG",
                    color = palette.warningAmber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily
                )

                builtFeatureGroups.forEachIndexed { idx, (title, desc) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "${idx + 1}. $title",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = desc,
                            color = palette.textSecondary,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "UPGRADED ENGINE ARCHITECTURE (${allEngines.size} ENGINES SYNCHRONIZED TO v${BuildConfig.VERSION_NAME})",
                    color = palette.fxPurple,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily
                )

                allEngines.forEachIndexed { idx, eng ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.fxPurple.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${idx + 1}. ${eng.name}",
                                color = palette.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = eng.summary,
                                color = palette.textSecondary,
                                fontSize = 9.5.sp,
                                lineHeight = 13.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.playGreen.copy(alpha = 0.18f))
                                    .border(1.dp, palette.playGreen.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = eng.version,
                                    color = palette.playGreen,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            }
                            Text(
                                text = eng.category,
                                color = palette.textSecondary,
                                fontSize = 8.sp,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Thank you for supporting independent DJ software! • End of Credits",
                        color = palette.deckA,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }
        }
    }
}
