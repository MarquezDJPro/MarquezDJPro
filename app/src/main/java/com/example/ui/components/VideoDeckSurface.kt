package com.example.ui.components

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.DeckId
import com.example.model.DeckState
import com.example.model.VideoMixMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette

/**
 * Hardware-accelerated TextureView wrapper for real-time MP4 playback with sound.
 * Uses identity-matched detach so switching video mix layouts never clobbers a newly attached Surface.
 */
@Composable
fun DeckTextureSurface(
    deckId: DeckId,
    onAttachSurface: (DeckId, Surface?) -> Unit,
    onDetachSurface: (DeckId, Surface?) -> Unit = { d, _ -> onAttachSurface(d, null) },
    modifier: Modifier = Modifier
) {
    val ownedSurface = remember(deckId) { mutableStateOf<Surface?>(null) }

    DisposableEffect(deckId) {
        onDispose {
            val s = ownedSurface.value
            ownedSurface.value = null
            if (s != null) {
                onDetachSurface(deckId, s)
                runCatching { s.release() }
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        val old = ownedSurface.value
                        if (old != null) {
                            onDetachSurface(deckId, old)
                            runCatching { old.release() }
                        }
                        val next = Surface(st)
                        ownedSurface.value = next
                        onAttachSurface(deckId, next)
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) = Unit

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        val s = ownedSurface.value
                        ownedSurface.value = null
                        if (s != null) {
                            onDetachSurface(deckId, s)
                            runCatching { s.release() }
                        }
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        }
    )
}

/**
 * Real-time Dual MP4 Video Crossfade Monitor embedded in the Mixer Video mode.
 * Blends, wipes, or splits Deck A and Deck B live MP4 streams according to the video crossfader.
 */
@Composable
fun VideoMixMonitor(
    deckA: DeckState,
    deckB: DeckState,
    videoCrossfader: Float,
    mixMode: VideoMixMode,
    onAttachSurface: (DeckId, Surface?) -> Unit,
    onDetachSurface: (DeckId, Surface?) -> Unit = { d, _ -> onAttachSurface(d, null) },
    onPickVideoA: () -> Unit,
    onPickVideoB: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val xf = videoCrossfader.coerceIn(0f, 1f)
    val hasVideoA = deckA.isVideo && !deckA.mediaUri.isNullOrBlank()
    val hasVideoB = deckB.isVideo && !deckB.mediaUri.isNullOrBlank()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(palette.background)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            .clipToBounds()
            .testTag("video_mix_monitor")
    ) {
        when (mixMode) {
            VideoMixMode.SPLIT -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (hasVideoA) {
                            DeckTextureSurface(DeckId.A, onAttachSurface, onDetachSurface, Modifier.fillMaxSize())
                        } else {
                            EmptyVideoSlot(DeckId.A, palette.deckA, onPickVideoA, Modifier.fillMaxSize())
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (hasVideoB) {
                            DeckTextureSurface(DeckId.B, onAttachSurface, onDetachSurface, Modifier.fillMaxSize())
                        } else {
                            EmptyVideoSlot(DeckId.B, palette.deckB, onPickVideoB, Modifier.fillMaxSize())
                        }
                    }
                }
            }
            VideoMixMode.WIPE_LR -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (hasVideoB) {
                        DeckTextureSurface(DeckId.B, onAttachSurface, onDetachSurface, Modifier.fillMaxSize())
                    } else {
                        EmptyVideoSlot(DeckId.B, palette.deckB, onPickVideoB, Modifier.fillMaxSize())
                    }
                    val leftShare = (1f - xf).coerceIn(0f, 1f)
                    if (leftShare > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(leftShare)
                                .fillMaxHeight()
                                .clipToBounds()
                        ) {
                            if (hasVideoA) {
                                DeckTextureSurface(DeckId.A, onAttachSurface, onDetachSurface, Modifier.fillMaxSize())
                            } else {
                                EmptyVideoSlot(DeckId.A, palette.deckA, onPickVideoA, Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            }
            VideoMixMode.BLEND, VideoMixMode.ZOOM -> {
                val scaleA = if (mixMode == VideoMixMode.ZOOM) 1f + xf * 0.25f else 1f
                val scaleB = if (mixMode == VideoMixMode.ZOOM) 1f + (1f - xf) * 0.25f else 1f

                if (hasVideoA) {
                    DeckTextureSurface(
                        deckId = DeckId.A,
                        onAttachSurface = onAttachSurface,
                        onDetachSurface = onDetachSurface,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = (1f - xf).coerceIn(0f, 1f)
                                scaleX = scaleA
                                scaleY = scaleA
                            }
                    )
                }
                if (hasVideoB) {
                    DeckTextureSurface(
                        deckId = DeckId.B,
                        onAttachSurface = onAttachSurface,
                        onDetachSurface = onDetachSurface,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = xf.coerceIn(0f, 1f)
                                scaleX = scaleB
                                scaleY = scaleB
                            }
                    )
                }
                if (!hasVideoA && !hasVideoB) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        EmptyVideoSlot(DeckId.A, palette.deckA, onPickVideoA, Modifier.weight(1f).fillMaxHeight())
                        EmptyVideoSlot(DeckId.B, palette.deckB, onPickVideoB, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }

        // HUD Overlay
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(palette.background.copy(alpha = 0.65f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "A: ${if (hasVideoA) deckA.title else "LOAD MP4"}",
                color = palette.deckA,
                fontSize = 8.sp,
                fontFamily = JetBrainsMonoFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onPickVideoA)
            )
            Text(
                text = "${mixMode.label} ${(xf * 100).toInt()}%",
                color = palette.textPrimary,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFontFamily,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Text(
                text = "B: ${if (hasVideoB) deckB.title else "LOAD MP4"}",
                color = palette.deckB,
                fontSize = 8.sp,
                fontFamily = JetBrainsMonoFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onPickVideoB)
            )
        }
    }
}

@Composable
private fun EmptyVideoSlot(
    deckId: DeckId,
    accent: Color,
    onPickVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(palette.surfaceElevated.copy(alpha = 0.7f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .clickable(onClick = onPickVideo)
            .padding(4.dp)
            .testTag("pick_mp4_deck_${deckId.label.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "+ MP4 DECK ${deckId.label}",
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = JetBrainsMonoFontFamily
        )
        Text(
            text = "Realtime Video+Sound",
            color = palette.textSecondary,
            fontSize = 7.sp
        )
    }
}
