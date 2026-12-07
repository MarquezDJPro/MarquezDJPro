package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.model.ConnectionState
import com.example.model.ControllerDeviceInfo
import com.example.model.RecordingState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily
import java.util.Locale

@Composable
fun TopStatusBar(
    connectionState: ConnectionState,
    controllers: List<ControllerDeviceInfo>,
    recordingState: RecordingState,
    setTimerSeconds: Long,
    isSetTimerRunning: Boolean,
    nightMode: Boolean,
    highContrastMode: Boolean,
    isAnyDeckPlaying: Boolean,
    hasVideoLoaded: Boolean,
    hasStemsActive: Boolean = false,
    hasSamplerLoaded: Boolean = false,
    hasGeniusActive: Boolean = false,
    cloudProjectCount: Int = 0,
    onOpenConnection: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenFileBrowser: () -> Unit,
    onOpenStems: () -> Unit = {},
    onOpenGenius: () -> Unit = {},
    onOpenSampler: () -> Unit = {},
    onOpenControllers: () -> Unit,
    onOpenRecording: () -> Unit,
    onOpenVideoMix: () -> Unit,
    onOpenCloud: () -> Unit = {},
    onOpenFeedback: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onOpenCredits: () -> Unit = {},
    onOpenLaws: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onToggleSetTimer: () -> Unit,
    onToggleNightMode: () -> Unit,
    onRequestExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val chipScrollState = rememberScrollState()

    val (connDotColor, connText) = when (connectionState) {
        is ConnectionState.Connected -> palette.playGreen to "VDJ ${connectionState.latencyMs}ms"
        is ConnectionState.Connecting -> palette.warningAmber to "LINKING…"
        is ConnectionState.Discovering -> palette.deckA to "SCAN…"
        is ConnectionState.Reconnecting -> palette.warningAmber to "RETRY #${connectionState.attempt}"
        is ConnectionState.Lost -> palette.cueRed to "LOST"
        is ConnectionState.Disconnected -> palette.textSecondary to "CONNECT"
    }

    val animatedConnColor by animateColorAsState(targetValue = connDotColor, label = "conn_dot")
    val isRecording = recordingState is RecordingState.RecordingPhone ||
        recordingState is RecordingState.RecordingComputer
    val connectedControllers = controllers.count { it.isConnected }

    val pulseTransition = rememberInfiniteTransition(label = "top_pulse")
    val beatAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beat_led_alpha"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.surfaceElevated, palette.surface)
                )
            )
            .border(width = 1.dp, color = palette.border)
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Brand Badge with custom Marquez Logo stacked right ABOVE MARQUEZ BETA
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.background, palette.surfaceElevated)
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(listOf(palette.deckA, palette.fxPurple)),
                    shape = RoundedCornerShape(7.dp)
                )
                .clickable(onClick = onOpenCredits)
                .padding(horizontal = 7.dp, vertical = 2.dp)
                .testTag("top_brand_logo_badge")
                .semantics { contentDescription = "Marquez DJ Pro Logo — tap for Credits" }
        ) {
            MarquezBrandLogoMark(
                size = 17.dp,
                isPlayingPulse = isAnyDeckPlaying
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "MARQUEZ",
                    color = palette.deckA,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = SpaceGroteskFontFamily,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.fxPurple.copy(alpha = 0.28f))
                        .padding(horizontal = 3.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = BuildConfig.APP_SHORT_BETA_BADGE,
                        color = palette.textPrimary,
                        fontSize = 6.5.sp,
                        lineHeight = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = JetBrainsMonoFontFamily,
                        maxLines = 1
                    )
                }
            }
        }

        HorizontalScrollWithArrows(
            scrollState = chipScrollState,
            accentColor = palette.deckA,
            stepPx = 240f,
            arrowSize = 26.dp,
            rowSpacing = 6.dp,
            tagPrefix = "top_bar",
            modifier = Modifier.weight(1f)
        ) {
            StatusChip(
                dotColor = palette.deckA,
                label = if (cloudProjectCount > 0) "CLOUD ($cloudProjectCount)" else "CLOUD",
                tag = "top_cloud_btn",
                accessibilityLabel = "Open Google Cloud Vault to save and restore DJ mixes and crates",
                onClick = onOpenCloud,
                highlightBorder = cloudProjectCount > 0
            )

            StatusChip(
                dotColor = animatedConnColor,
                label = connText,
                tag = "top_connection_btn",
                accessibilityLabel = "VirtualDJ connection status: $connText. Tap to configure.",
                onClick = onOpenConnection,
                highlightBorder = connectionState is ConnectionState.Connected || connectionState is ConnectionState.Lost
            )

            StatusChip(
                dotColor = palette.deckA,
                label = "CRATES",
                tag = "top_library_btn",
                accessibilityLabel = "Open track crates browser",
                onClick = onOpenLibrary
            )

            StatusChip(
                dotColor = palette.playGreen,
                label = "FILES",
                tag = "top_files_btn",
                accessibilityLabel = "Open custom in-app file browser and auto-finder",
                onClick = onOpenFileBrowser
            )

            StatusChip(
                dotColor = if (hasStemsActive) palette.fxPurple else palette.fxPurple.copy(alpha = 0.78f),
                label = "STEMS",
                tag = "top_stems_btn",
                accessibilityLabel = "Open real-time Stem Separation Studio and Stem Button Library",
                onClick = onOpenStems,
                highlightBorder = hasStemsActive
            )

            StatusChip(
                dotColor = if (hasGeniusActive) palette.playGreen else palette.warningAmber,
                label = if (hasGeniusActive) "GENIUS ●" else "GENIUS",
                tag = "top_genius_btn",
                accessibilityLabel = "Open Genius DJ Engine: Stem Morph, Harmonic Recommender, Step-Gate and Club Mic",
                onClick = onOpenGenius,
                highlightBorder = hasGeniusActive,
                dotAlpha = if (hasGeniusActive) beatAlpha else 1f
            )

            StatusChip(
                dotColor = if (hasSamplerLoaded) palette.fxPurple else palette.deckB,
                label = "SAMPLER",
                tag = "top_sampler_btn",
                accessibilityLabel = "Open custom user audio sampler rack",
                onClick = onOpenSampler,
                highlightBorder = hasSamplerLoaded
            )

            StatusChip(
                dotColor = if (hasVideoLoaded) palette.playGreen else palette.textSecondary,
                label = "VIDEO",
                tag = "top_video_btn",
                accessibilityLabel = "Open real-time MP4 Video Mix Studio",
                onClick = onOpenVideoMix,
                highlightBorder = hasVideoLoaded
            )

            StatusChip(
                dotColor = if (connectedControllers > 0) palette.playGreen else palette.textSecondary,
                label = if (connectedControllers > 0) "MIDI ($connectedControllers)" else "MIDI",
                tag = "top_controllers_btn",
                accessibilityLabel = "Open USB and Bluetooth MIDI controllers and mapping",
                onClick = onOpenControllers,
                highlightBorder = connectedControllers > 0
            )

            StatusChip(
                dotColor = if (isRecording) palette.cueRed else palette.textSecondary,
                label = if (isRecording) "REC ●" else "REC",
                tag = "top_recording_btn",
                accessibilityLabel = "Open recording and session log",
                onClick = onOpenRecording,
                highlightBorder = isRecording,
                dotAlpha = if (isRecording) beatAlpha else 1f
            )

            StatusChip(
                dotColor = palette.playGreen,
                label = "GUIDE",
                tag = "top_guide_btn",
                accessibilityLabel = "Replay animated interactive DJ booth tutorial",
                onClick = onOpenGuide
            )

            StatusChip(
                dotColor = palette.fxPurple,
                label = "CREDITS",
                tag = "top_credits_btn",
                accessibilityLabel = "Open auto-scrolling Credits, Feature List and Engines Showcase",
                onClick = onOpenCredits
            )

            StatusChip(
                dotColor = palette.warningAmber,
                label = "LAWS",
                tag = "top_laws_btn",
                accessibilityLabel = "View Laws, No-Copyright Policy and Acknowledgement Form",
                onClick = onOpenLaws
            )

            StatusChip(
                dotColor = if (isSetTimerRunning) palette.playGreen else palette.textSecondary,
                label = formatTimerClock(setTimerSeconds),
                tag = "top_set_timer_btn",
                accessibilityLabel = "Set timer ${formatTimerClock(setTimerSeconds)}. Tap to ${if (isSetTimerRunning) "pause" else "start"}.",
                onClick = onToggleSetTimer
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            StatusChip(
                dotColor = if (nightMode || highContrastMode) palette.warningAmber else palette.fxPurple,
                label = when {
                    highContrastMode -> "HI-CON"
                    nightMode -> "NIGHT"
                    else -> "CLUB"
                },
                tag = "top_night_mode_btn",
                accessibilityLabel = "Toggle night mode theme",
                onClick = onToggleNightMode
            )

            StatusChip(
                dotColor = palette.warningAmber,
                label = "FEEDBACK",
                tag = "top_feedback_btn",
                accessibilityLabel = "Send beta tester feedback or bug report",
                onClick = onOpenFeedback
            )

            StatusChip(
                dotColor = palette.textSecondary,
                label = "SETUP",
                tag = "top_settings_btn",
                accessibilityLabel = "Open settings and extensions store",
                onClick = onOpenSettings
            )

            StatusChip(
                dotColor = palette.cueRed,
                label = "EXIT",
                tag = "top_exit_btn",
                accessibilityLabel = "Exit Marquez DJ Pro",
                onClick = onRequestExit,
                highlightBorder = true
            )
        }
    }
}

@Composable
private fun StatusChip(
    dotColor: Color,
    label: String,
    tag: String,
    accessibilityLabel: String,
    onClick: () -> Unit,
    highlightBorder: Boolean = false,
    dotAlpha: Float = 1f
) {
    val palette = LocalVdjPalette.current
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(
                if (highlightBorder) {
                    Brush.verticalGradient(
                        colors = listOf(dotColor.copy(alpha = 0.34f), dotColor.copy(alpha = 0.14f))
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF283040), Color(0xFF171C26), Color(0xFF0E1219))
                    )
                }
            )
            .border(
                width = if (highlightBorder || palette.isHighContrast) 1.3.dp else 1.1.dp,
                brush = if (highlightBorder) {
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), dotColor))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF0B0E14)))
                },
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp)
            .testTag(tag)
            .semantics { contentDescription = accessibilityLabel },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(0.68f)
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.16f))
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .alpha(dotAlpha)
                    .shadow(elevation = if (highlightBorder) 4.dp else 0.dp, shape = CircleShape)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                color = if (highlightBorder) palette.textPrimary else palette.textPrimary.copy(alpha = 0.94f),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily,
                maxLines = 1
            )
        }
    }
}

fun formatTimerClock(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}
