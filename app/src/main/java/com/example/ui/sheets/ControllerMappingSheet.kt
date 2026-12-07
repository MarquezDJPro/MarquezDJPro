package com.example.ui.sheets

import android.bluetooth.BluetoothDevice
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.controller.MidiLearnTarget
import com.example.model.ControllerDeviceInfo
import com.example.model.ControllerMappingProfile
import com.example.model.DeckTarget
import com.example.model.MidiEventLog
import com.example.model.VdjAction
import com.example.ui.components.HorizontalScrollWithArrows
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.components.VerticalScrollWithArrows
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette

@Composable
fun ControllerMappingSheet(
    controllers: List<ControllerDeviceInfo>,
    bleScanResults: List<BluetoothDevice>,
    isBluetoothMidiSupported: Boolean,
    apiCompatibilityNotice: String?,
    statusMessage: String?,
    profiles: List<ControllerMappingProfile>,
    activeProfile: ControllerMappingProfile?,
    learnTarget: MidiLearnTarget?,
    recentMidiEvents: List<MidiEventLog>,
    onRefreshUsb: () -> Unit,
    onRequestUsbAccess: () -> Unit,
    onScanBleMidi: () -> Unit,
    onConnectBleMidi: (BluetoothDevice) -> Unit,
    onSelectProfile: (String) -> Unit,
    onImportJson: () -> Unit,
    onExportJson: () -> Unit,
    onDeleteCustomProfile: (String) -> Unit,
    onStartMidiLearn: (VdjAction, DeckTarget, Boolean) -> Unit,
    onCancelMidiLearn: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val palette = LocalVdjPalette.current
    val mainScrollState = rememberScrollState()
    val hwScrollState = rememberScrollState()
    val actionsScrollState = rememberScrollState()

    var selectedDeckTarget by remember { mutableStateOf(DeckTarget.DECK_A) }
    var selectedAction by remember { mutableStateOf(VdjAction.PLAY_PAUSE) }

    VerticalScrollWithArrows(
        scrollState = mainScrollState,
        accentColor = palette.fxPurple,
        tagPrefix = "ctrl_scroll",
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DJ Controllers & MIDI Mapping",
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                StudioHardwareButton(
                    label = "CLOSE ✕",
                    tone = StudioTone.DANGER,
                    minHeight = 44.dp,
                    tag = "ctrl_close_btn",
                    onClick = onClose
                )
            }

            if (apiCompatibilityNotice != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.warningAmber.copy(alpha = 0.16f))
                        .border(1.dp, palette.warningAmber, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Text(apiCompatibilityNotice, color = palette.warningAmber, fontSize = 12.sp)
                }
            }

            if (statusMessage != null) {
                Text(statusMessage, color = palette.deckA, fontSize = 12.sp)
            }

            // Hardware Connection Controls
            HorizontalScrollWithArrows(
                scrollState = hwScrollState,
                accentColor = palette.deckA,
                tagPrefix = "ctrl_hw",
                modifier = Modifier.fillMaxWidth()
            ) {
                StudioHardwareButton(
                    label = "SCAN USB OTG",
                    tone = StudioTone.PRIMARY,
                    accentColor = palette.deckA,
                    minHeight = 44.dp,
                    tag = "ctrl_refresh_usb_btn",
                    onClick = onRefreshUsb
                )
                StudioHardwareButton(
                    label = "GRANT USB ACCESS",
                    tone = StudioTone.NEUTRAL,
                    minHeight = 44.dp,
                    tag = "ctrl_grant_usb_btn",
                    onClick = onRequestUsbAccess
                )
                if (isBluetoothMidiSupported) {
                    StudioHardwareButton(
                        label = "SCAN BLUETOOTH MIDI",
                        tone = StudioTone.PURPLE,
                        minHeight = 44.dp,
                        tag = "ctrl_scan_ble_btn",
                        onClick = onScanBleMidi
                    )
                }
            }

            // Detected Controllers
            Text("Detected Hardware", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            if (controllers.isEmpty()) {
                Text(
                    text = "No USB OTG or MIDI controller detected. Plug in a class-compliant controller via USB-C/OTG adapter.",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            } else {
                controllers.forEach { dev ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceElevated)
                            .border(1.dp, if (dev.isConnected) palette.playGreen else palette.warningAmber, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(dev.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                "${dev.transport.label} • VID:${dev.vendorId} PID:${dev.productId}",
                                color = palette.textSecondary,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = when {
                                dev.isConnected -> "ACTIVE"
                                !dev.hasPermission -> "NEEDS USB PERMISSION"
                                else -> "STANDBY"
                            },
                            color = if (dev.isConnected) palette.playGreen else palette.warningAmber,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            if (bleScanResults.isNotEmpty()) {
                Text("Bluetooth MIDI Devices Found", color = palette.deckA, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                bleScanResults.forEach { btDev ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.deckA, RoundedCornerShape(8.dp))
                            .clickable { onConnectBleMidi(btDev) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val label = runCatching { btDev.name }.getOrNull() ?: btDev.address
                        Text(label, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("CONNECT BLE", color = palette.deckA, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // JSON Mapping Profile Selector + Import/Export
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Controller Mapping JSON", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudioHardwareButton(
                        label = "IMPORT JSON",
                        tone = StudioTone.NEUTRAL,
                        minHeight = 40.dp,
                        tag = "ctrl_import_json_btn",
                        onClick = onImportJson
                    )
                    StudioHardwareButton(
                        label = "EXPORT JSON",
                        tone = StudioTone.PRIMARY,
                        accentColor = palette.deckA,
                        minHeight = 40.dp,
                        tag = "ctrl_export_json_btn",
                        onClick = onExportJson
                    )
                }
            }

            profiles.forEach { profile ->
                val selected = profile.id == activeProfile?.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) palette.deckA.copy(alpha = 0.16f) else palette.surfaceElevated)
                        .border(1.dp, if (selected) palette.deckA else palette.border, RoundedCornerShape(8.dp))
                        .clickable { onSelectProfile(profile.id) }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            "${profile.entries.size} mapped controls • ${if (profile.isBuiltIn) "Built-in" else "Custom"}",
                            color = palette.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    if (!profile.isBuiltIn) {
                        StudioHardwareButton(
                            label = "DELETE",
                            tone = StudioTone.DANGER,
                            minHeight = 36.dp,
                            onClick = { onDeleteCustomProfile(profile.id) }
                        )
                    } else if (selected) {
                        Text("ACTIVE", color = palette.deckA, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }

            // MIDI Learn Mode
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.background)
                    .border(1.dp, palette.fxPurple, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "MIDI Learn Mode",
                    color = palette.fxPurple,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeckTarget.entries.forEach { target ->
                        val chosen = selectedDeckTarget == target
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .sizeIn(minHeight = 44.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (chosen) palette.fxPurple else palette.surfaceElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                                .clickable { selectedDeckTarget = target },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = target.label,
                                color = if (chosen) palette.background else palette.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                HorizontalScrollWithArrows(
                    scrollState = actionsScrollState,
                    accentColor = palette.fxPurple,
                    tagPrefix = "ctrl_actions",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    VdjAction.entries.forEach { action ->
                        val chosen = selectedAction == action
                        StudioHardwareButton(
                            label = action.label,
                            tone = if (chosen) StudioTone.PRIMARY else StudioTone.NEUTRAL,
                            accentColor = palette.deckA,
                            minHeight = 42.dp,
                            onClick = { selectedAction = action }
                        )
                    }
                }

                if (learnTarget != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Listening… Move any knob, fader, jog, or pad for ${learnTarget.deckTarget.label} ${learnTarget.action.label}",
                            color = palette.warningAmber,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        StudioHardwareButton(
                            label = "CANCEL",
                            tone = StudioTone.DANGER,
                            minHeight = 42.dp,
                            tag = "ctrl_cancel_learn_btn",
                            onClick = onCancelMidiLearn
                        )
                    }
                } else {
                    StudioHardwareButton(
                        label = "LEARN: ${selectedDeckTarget.label} ➔ ${selectedAction.label}",
                        tone = StudioTone.PURPLE,
                        minHeight = 48.dp,
                        tag = "ctrl_start_learn_btn",
                        onClick = {
                            onStartMidiLearn(
                                selectedAction,
                                selectedDeckTarget,
                                selectedAction == VdjAction.JOG_WHEEL
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Recent MIDI Events
            if (recentMidiEvents.isNotEmpty()) {
                Text("Live MIDI Monitor", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                recentMidiEvents.take(6).forEach { evt ->
                    Text(
                        text = "${evt.messageType.label} Ch${evt.channel + 1} #${evt.data1} val=${evt.data2} -> ${evt.mappedActionLabel ?: "Unmapped"}",
                        color = if (evt.mappedActionLabel != null) palette.playGreen else palette.textSecondary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
