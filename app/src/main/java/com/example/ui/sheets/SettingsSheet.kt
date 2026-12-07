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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.audio.MarquezEngineRegistry
import com.example.model.AppSettings
import com.example.model.ExtensionItem
import com.example.ui.components.HorizontalScrollWithArrows
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.components.VerticalScrollWithArrows
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette

@Composable
fun SettingsSheet(
    settings: AppSettings,
    extensions: List<ExtensionItem>,
    onToggleNightMode: () -> Unit,
    onToggleHighContrast: () -> Unit,
    onToggleKeepAwake: () -> Unit,
    onToggleLeftHanded: () -> Unit,
    onToggleAutoReconnect: () -> Unit,
    onSelectPitchRange: (Float) -> Unit,
    onInstallExtension: (String) -> Unit,
    onUninstallExtension: (String) -> Unit,
    onDownloadCustomExtension: (String) -> Unit,
    onOpenFeedback: () -> Unit = {},
    onOpenTutorial: () -> Unit = {},
    onOpenCredits: () -> Unit = {},
    onOpenLaws: () -> Unit = {},
    onExitApp: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val palette = LocalVdjPalette.current
    var customUrl by remember { mutableStateOf("") }
    val bodyScrollState = rememberScrollState()
    val headerScrollState = rememberScrollState()
    val engines = remember { MarquezEngineRegistry.getAllEngines() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.surfaceElevated, palette.surface)
                )
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Booth Setup & Engine Registry • v${BuildConfig.VERSION_NAME}",
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(0.95f)
            )
            HorizontalScrollWithArrows(
                scrollState = headerScrollState,
                accentColor = palette.deckA,
                tagPrefix = "settings_hdr",
                modifier = Modifier.weight(1.05f)
            ) {
                StudioHardwareButton(
                    label = "GUIDE",
                    tone = StudioTone.PLAY_GREEN,
                    minHeight = 40.dp,
                    fontSizeSp = 10,
                    tag = "settings_guide_btn",
                    onClick = onOpenTutorial
                )
                StudioHardwareButton(
                    label = "CREDITS",
                    tone = StudioTone.STEM_PURPLE,
                    minHeight = 40.dp,
                    fontSizeSp = 10,
                    tag = "settings_credits_btn",
                    onClick = onOpenCredits
                )
                StudioHardwareButton(
                    label = "LAWS",
                    tone = StudioTone.WARN_AMBER,
                    minHeight = 40.dp,
                    fontSizeSp = 10,
                    tag = "settings_laws_btn",
                    onClick = onOpenLaws
                )
                StudioHardwareButton(
                    label = "EXIT APP",
                    tone = StudioTone.DANGER_RED,
                    active = true,
                    minHeight = 40.dp,
                    fontSizeSp = 10,
                    tag = "settings_exit_app_btn",
                    onClick = onExitApp
                )
                StudioHardwareButton(
                    label = "CLOSE",
                    tone = StudioTone.TITANIUM,
                    minHeight = 40.dp,
                    fontSizeSp = 10,
                    tag = "settings_close_btn",
                    onClick = onClose
                )
            }
        }

        VerticalScrollWithArrows(
            scrollState = bodyScrollState,
            accentColor = palette.deckA,
            tagPrefix = "settings_body",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // --- Beta Tester Feedback Banner ---
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.background)
                        .border(1.dp, palette.warningAmber.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "BETA TESTER FEEDBACK (v${BuildConfig.VERSION_NAME})",
                            color = palette.warningAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            text = "Test sound quality, stems, and console layout on your device and send feedback directly.",
                            color = palette.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    StudioHardwareButton(
                        label = "FEEDBACK",
                        tone = StudioTone.WARN_AMBER,
                        active = true,
                        minHeight = 42.dp,
                        fontSizeSp = 10,
                        tag = "settings_feedback_btn",
                        onClick = onOpenFeedback
                    )
                }

                // --- Live Synced Engines Inspector ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.background)
                        .border(1.dp, palette.playGreen.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SYNCHRONIZED ENGINE SUITE (${engines.size} ACTIVE)",
                            color = palette.playGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            text = MarquezEngineRegistry.activeEngineVersion,
                            color = palette.deckA,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                    engines.forEach { engine ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.border.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = engine.name,
                                    color = palette.textPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = engine.summary,
                                    color = palette.textSecondary,
                                    fontSize = 9.sp
                                )
                            }
                            Text(
                                text = engine.version,
                                color = palette.playGreen,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }
                }

                // --- Downloadable DJ Extensions Store ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.background)
                        .border(1.dp, palette.fxPurple.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "DJ EXTENSIONS & PACK DOWNLOADS",
                        color = palette.fxPurple,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = JetBrainsMonoFontFamily
                    )

                    extensions.forEach { ext ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.surfaceElevated)
                                .border(1.dp, if (ext.isInstalled) palette.playGreen else palette.border, RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "${ext.name} • v${ext.version}",
                                        color = palette.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${ext.category.label} • ${ext.sizeLabel} — ${ext.description}",
                                        color = palette.textSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                if (ext.isInstalled) {
                                    StudioHardwareButton(
                                        label = "INSTALLED ✓",
                                        tone = StudioTone.PLAY_GREEN,
                                        minHeight = 38.dp,
                                        fontSizeSp = 9,
                                        tag = "ext_remove_${ext.id}",
                                        onClick = { onUninstallExtension(ext.id) }
                                    )
                                } else {
                                    StudioHardwareButton(
                                        label = if (ext.isDownloading) "${(ext.progress * 100).toInt()}%" else "DOWNLOAD",
                                        tone = StudioTone.STEM_PURPLE,
                                        active = !ext.isDownloading,
                                        enabled = !ext.isDownloading,
                                        minHeight = 38.dp,
                                        fontSizeSp = 9,
                                        tag = "ext_download_${ext.id}",
                                        onClick = { onInstallExtension(ext.id) }
                                    )
                                }
                            }
                            if (ext.isDownloading) {
                                LinearProgressIndicator(
                                    progress = { ext.progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp),
                                    color = palette.fxPurple
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customUrl,
                            onValueChange = { customUrl = it },
                            placeholder = { Text("https://example.com/custom-mapping-or-extension.json", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ext_custom_url_input")
                        )
                        StudioHardwareButton(
                            label = "FETCH URL",
                            tone = StudioTone.PRIMARY_CYAN,
                            enabled = customUrl.isNotBlank(),
                            minHeight = 46.dp,
                            fontSizeSp = 10,
                            tag = "ext_custom_download_btn",
                            onClick = {
                                onDownloadCustomExtension(customUrl)
                                customUrl = ""
                            }
                        )
                    }
                }

                SettingToggleRow(
                    title = "Night Mode (Dark Club Red-Shift)",
                    subtitle = "Dims bright highlights to protect night vision in dark booths.",
                    checked = settings.nightMode,
                    tag = "settings_night_switch",
                    onCheckedChange = onToggleNightMode
                )

                SettingToggleRow(
                    title = "High-Contrast Mode",
                    subtitle = "Maximum contrast borders and bright neon accents for outdoor daylight or accessibility.",
                    checked = settings.highContrastMode,
                    tag = "settings_high_contrast_switch",
                    onCheckedChange = onToggleHighContrast
                )

                SettingToggleRow(
                    title = "Keep Screen Awake During Set",
                    subtitle = "Prevents screen timeout while performing.",
                    checked = settings.keepScreenAwake,
                    tag = "settings_keep_awake_switch",
                    onCheckedChange = onToggleKeepAwake
                )

                SettingToggleRow(
                    title = "Left-Handed Deck Mirroring",
                    subtitle = "Mirrors Deck B to the left and Deck A to the right, including mixer channels and crossfader.",
                    checked = settings.leftHandedLayout,
                    tag = "settings_left_handed_switch",
                    onCheckedChange = onToggleLeftHanded
                )

                SettingToggleRow(
                    title = "Auto-Reconnect to VirtualDJ",
                    subtitle = "Automatically retries the Wi-Fi Network Control link if dropped.",
                    checked = settings.autoReconnect,
                    tag = "settings_auto_reconnect_switch",
                    onCheckedChange = onToggleAutoReconnect
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tempo Fader Range", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(8f, 16f).forEach { range ->
                            val active = settings.pitchRangePercent == range
                            StudioHardwareButton(
                                label = "±${range.toInt()}%",
                                tone = if (active) StudioTone.PLAY_GREEN else StudioTone.TITANIUM,
                                active = active,
                                minWidth = 58.dp,
                                minHeight = 42.dp,
                                fontSizeSp = 11,
                                onClick = { onSelectPitchRange(range) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: () -> Unit
) {
    val palette = LocalVdjPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onCheckedChange)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(subtitle, color = palette.textSecondary, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onCheckedChange() },
            modifier = Modifier.testTag(tag)
        )
    }
}
