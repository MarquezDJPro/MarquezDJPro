package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.components.MarquezBrandLogoMark
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.components.VerticalScrollWithArrows
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.ui.theme.SpaceGroteskFontFamily

private data class LegalClause(
    val code: String,
    val title: String,
    val details: String
)

private val LEGAL_CLAUSES = listOf(
    LegalClause(
        code = "CLAUSE 1 • 100% NO-COPYRIGHT ORIGINAL SOFTWARE",
        title = "Original App Code & Zero-Copyright Built-In Audio",
        details = "Marquez DJ Pro (${BuildConfig.VERSION_NAME}) ships with 100% original Kotlin source code, custom UI hardware graphics, and its own synthesized Concert Sound Check audio. Zero copyrighted third-party songs, samples, or trademarks are bundled inside the app."
    ),
    LegalClause(
        code = "CLAUSE 2 • INTELLECTUAL PROPERTY & MUSIC COPYRIGHT LAW",
        title = "User Music Ownership & Public Performance Compliance (RA 8293 / DMCA)",
        details = "You confirm that any MP3, WAV, FLAC, M4A, or MP4 files you import from your own device storage are legally owned or licensed by you. Marquez DJ Pro acts strictly as an offline audio/video performance mixer and does not host, pirate, or distribute copyrighted tracks."
    ),
    LegalClause(
        code = "CLAUSE 3 • LIVE SOUND & HEARING SAFETY COMPLIANCE",
        title = "Concert SPL Protection & Safe Output Monitoring",
        details = "This app includes a Concert Master brickwall limiter to reduce clipping distortion, but external PA speakers and headphones can reach high decibel levels. Always test volume with the built-in TEST AUDIO tool before live cueing."
    ),
    LegalClause(
        code = "CLAUSE 4 • OFFLINE-FIRST DATA PRIVACY ACT NOTICE",
        title = "Local Storage Privacy & Optional Google Cloud Sync",
        details = "Your song library metadata, BPM/Key/Energy analysis, WAV recordings, and custom SFX sampler pads stay locally on your device. Cloud synchronization only runs if you explicitly choose to sign in with Google."
    ),
    LegalClause(
        code = "CLAUSE 5 • COMMERCIAL LICENSE & ANTI-PIRACY TERMS",
        title = "Official Paid Distribution License & Fair Use",
        details = "Each authorized purchase grants a personal single-user DJ booth license. Unauthorized re-uploading, reverse engineering, or redistribution of paid builds outside official channels is strictly prohibited."
    )
)

/**
 * Mandatory User Laws, No-Copyright Guarantee & Acknowledgement Form.
 * Requires users to check all 5 compliance & legal disclosures (or use CHECK ALL)
 * and tap "I ACKNOWLEDGE & AGREE". Can also be reopened anytime from TopStatusBar ("LAWS").
 */
@Composable
fun LegalAcknowledgementDialog(
    alreadyAccepted: Boolean,
    onAcknowledgeAndContinue: () -> Unit,
    onDismissIfAlreadyAccepted: () -> Unit = {}
) {
    BackHandler(enabled = alreadyAccepted, onBack = onDismissIfAlreadyAccepted)
    val palette = LocalVdjPalette.current
    val scrollState = rememberScrollState()

    val checkedStates = remember(alreadyAccepted) {
        mutableStateListOf<Boolean>().apply {
            repeat(LEGAL_CLAUSES.size) { add(alreadyAccepted) }
        }
    }
    val allChecked = checkedStates.all { it }
    val checkedCount = checkedStates.count { it }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF005070B))
            .clickable(enabled = true, onClick = {})
            .padding(10.dp)
            .testTag("legal_acknowledgement_dialog"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF171D2A), Color(0xFF0A0D14))
                    )
                )
                .border(1.4.dp, palette.playGreen.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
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
                    MarquezBrandLogoMark(size = 24.dp, isPlayingPulse = allChecked)
                    Column {
                        Text(
                            text = "LAWS, NO-COPYRIGHT & ACKNOWLEDGEMENT FORM",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = SpaceGroteskFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Marquez DJ Pro ${BuildConfig.VERSION_NAME} • $checkedCount / ${LEGAL_CLAUSES.size} Clauses Checked",
                            color = if (allChecked) palette.playGreen else palette.warningAmber,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudioHardwareButton(
                        label = if (allChecked) "ALL CHECKED ✓" else "CHECK ALL",
                        tone = if (allChecked) StudioTone.PLAY_GREEN else StudioTone.PRIMARY_CYAN,
                        active = allChecked,
                        minHeight = 38.dp,
                        fontSizeSp = 10,
                        tag = "legal_check_all_btn",
                        accessibilityLabel = "Check all laws and copyright terms",
                        onClick = {
                            val target = !allChecked
                            for (i in checkedStates.indices) {
                                checkedStates[i] = target
                            }
                        }
                    )
                    if (alreadyAccepted) {
                        StudioHardwareButton(
                            label = "CLOSE",
                            tone = StudioTone.DANGER_RED,
                            active = true,
                            minHeight = 38.dp,
                            fontSizeSp = 10,
                            tag = "legal_close_btn",
                            onClick = onDismissIfAlreadyAccepted
                        )
                    }
                }
            }

            // Scrollable Legal Checklist Body with Up/Down Arrows
            VerticalScrollWithArrows(
                scrollState = scrollState,
                accentColor = palette.playGreen,
                tagPrefix = "legal_scroll",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.background)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    LEGAL_CLAUSES.forEachIndexed { idx, clause ->
                        val isChecked = checkedStates[idx]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (isChecked) palette.playGreen.copy(alpha = 0.12f)
                                    else palette.surfaceElevated
                                )
                                .border(
                                    width = 1.2.dp,
                                    color = if (isChecked) palette.playGreen else palette.border,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable { checkedStates[idx] = !checkedStates[idx] }
                                .padding(horizontal = 8.dp, vertical = 7.dp)
                                .testTag("legal_clause_$idx")
                                .semantics { contentDescription = "${clause.title}, ${if (isChecked) "checked" else "unchecked"}" },
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checkedStates[idx] = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = palette.playGreen,
                                    uncheckedColor = palette.textSecondary,
                                    checkmarkColor = palette.background
                                )
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = clause.code,
                                    color = if (isChecked) palette.playGreen else palette.warningAmber,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                                Text(
                                    text = clause.title,
                                    color = palette.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = clause.details,
                                    color = palette.textSecondary,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            // Footer Acknowledgement Confirmation Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (allChecked) {
                        "All 5 no-copyright & legal rules checked — ready to mix!"
                    } else {
                        "Please check all ${LEGAL_CLAUSES.size} items above (or tap CHECK ALL) to acknowledge."
                    },
                    color = if (allChecked) palette.playGreen else palette.textSecondary,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    modifier = Modifier.weight(1f).padding(end = 10.dp)
                )

                StudioHardwareButton(
                    label = "I ACKNOWLEDGE & AGREE ✓",
                    tone = StudioTone.PLAY_GREEN,
                    active = allChecked,
                    enabled = allChecked,
                    minHeight = 44.dp,
                    minWidth = 200.dp,
                    fontSizeSp = 11,
                    horizontalPadding = 16.dp,
                    tag = "legal_acknowledge_accept_btn",
                    accessibilityLabel = "Acknowledge and agree to all copyright and legal terms",
                    onClick = onAcknowledgeAndContinue
                )
            }
        }
    }
}
