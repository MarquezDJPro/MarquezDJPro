package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.auth.onGoogleSignInClicked
import com.example.ui.components.MarquezBrandLogoMark
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.components.VerticalScrollWithArrows
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.Job

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onCancelToOffline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val scrollState = rememberScrollState()

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var activeAuthJob by remember { mutableStateOf<Job?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.background, palette.surface)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        VerticalScrollWithArrows(
            scrollState = scrollState,
            accentColor = palette.deckA,
            tagPrefix = "auth_scroll",
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surfaceElevated)
                .border(1.dp, palette.deckA.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MarquezBrandLogoMark(
                    size = 56.dp,
                    isPlayingPulse = true
                )

                Text(
                    text = "MARQUEZ DJ PRO",
                    color = palette.deckA,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = SpaceGroteskFontFamily
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.fxPurple.copy(alpha = 0.2f))
                        .border(1.dp, palette.fxPurple.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = BuildConfig.APP_SHORT_BETA_BADGE,
                        color = palette.textPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }

                Text(
                    text = "Mag-sign in gamit ang iyong Google account upang ma-save ang iyong mga DJ mix projects, cue settings, at custom crates sa cloud.",
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        color = palette.cueRed,
                        fontSize = 12.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.cueRed.copy(alpha = 0.14f))
                            .padding(10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                StudioHardwareButton(
                    label = if (isLoading) "SIGNING IN…" else "SIGN IN WITH GOOGLE",
                    tone = StudioTone.PRIMARY_CYAN,
                    active = true,
                    enabled = !isLoading,
                    minHeight = 50.dp,
                    fontSizeSp = 14,
                    tag = "google_sign_in_button",
                    accessibilityLabel = "Sign in with Google account",
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        activeAuthJob?.cancel()
                        activeAuthJob = onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                activeAuthJob = null
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                activeAuthJob = null
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                                activeAuthJob = null
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                StudioHardwareButton(
                    label = if (isLoading) "CANCEL SIGN-IN" else "CANCEL / OFFLINE BOOTH",
                    tone = StudioTone.TITANIUM,
                    minHeight = 48.dp,
                    fontSizeSp = 12,
                    tag = "auth_cancel_btn",
                    accessibilityLabel = "Cancel Google sign-in and open Offline DJ Booth",
                    onClick = {
                        activeAuthJob?.cancel()
                        activeAuthJob = null
                        isLoading = false
                        onCancelToOffline()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
