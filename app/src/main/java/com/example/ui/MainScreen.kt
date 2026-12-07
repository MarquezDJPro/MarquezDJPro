package com.example.ui

import android.bluetooth.BluetoothDevice
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.DjSamplerEngine
import com.example.library.FilePickerMode
import com.example.model.BottomPadDockMode
import com.example.model.CenterBayMode
import com.example.model.DeckId
import com.example.model.DeckState
import com.example.model.DjProject
import com.example.model.RecordingInfo
import com.example.model.SamplerPadInfo
import com.example.model.SavedCrate
import com.example.ui.components.AnimatedTutorialOverlay
import com.example.ui.components.CenterMixerPanel
import com.example.ui.components.DeckPanel
import com.example.ui.components.HardwareCrossfader
import com.example.ui.components.StudioHardwareButton
import com.example.ui.components.StudioTone
import com.example.ui.components.TopStatusBar
import com.example.ui.components.TrackHeaderCard
import com.example.ui.sheets.CloudProjectsSheet
import com.example.ui.sheets.ConnectionSheet
import com.example.ui.sheets.ControllerMappingSheet
import com.example.ui.sheets.CreditsShowcaseSheet
import com.example.ui.sheets.DeckToolsSheet
import com.example.ui.sheets.DeckToolsTab
import com.example.ui.sheets.FeedbackSheet
import com.example.ui.sheets.GeniusStudioSheet
import com.example.ui.sheets.InAppFilePickerSheet
import com.example.ui.sheets.LegalAcknowledgementDialog
import com.example.ui.sheets.LibraryDrawer
import com.example.ui.sheets.RecordingSessionSheet
import com.example.ui.sheets.SamplerSheet
import com.example.ui.sheets.SettingsSheet
import com.example.ui.sheets.StemSeparationSheet
import com.example.ui.sheets.StemStudioScope
import com.example.ui.sheets.VideoMixSheet
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVdjPalette
import com.example.viewmodel.CloudUiState
import com.example.viewmodel.VdjViewModel

enum class ActiveOverlay {
    NONE,
    CLOUD,
    CONNECTION,
    LIBRARY,
    FILE_PICKER,
    STEMS,
    SAMPLER,
    GENIUS,
    VIDEO_MIX,
    DECK_TOOLS,
    CONTROLLERS,
    RECORDING,
    FEEDBACK,
    CREDITS,
    LAWS,
    SETTINGS
}

@Composable
fun MainScreen(
    viewModel: VdjViewModel,
    isSignedIn: Boolean,
    userDisplayName: String,
    userEmail: String?,
    projectsState: CloudUiState<List<DjProject>>,
    cratesState: CloudUiState<List<SavedCrate>>,
    cloudStatus: String?,
    onClearCloudStatus: () -> Unit,
    onSaveCloudProject: (DjProject) -> Unit,
    onDeleteCloudProject: (String) -> Unit,
    onSaveCloudCrate: (String, List<String>) -> Unit,
    onDeleteCloudCrate: (String) -> Unit,
    onRequestSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onRequestExportMappingJson: () -> Unit,
    onRequestMountFolder: () -> Unit,
    onRequestPickSystemMedia: (DeckId?, Int?) -> Unit,
    onRequestExportRecording: (RecordingInfo) -> Unit,
    onRequestStartPhoneRecording: () -> Unit,
    onRequestBleScanWithPermissions: () -> Unit,
    onRequestToggleClubMic: () -> Unit = {},
    onExitApp: () -> Unit
) {
    val palette = LocalVdjPalette.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val deckA by viewModel.deckA.collectAsStateWithLifecycle()
    val deckB by viewModel.deckB.collectAsStateWithLifecycle()
    val deckAArtwork by viewModel.deckAArtwork.collectAsStateWithLifecycle()
    val deckBArtwork by viewModel.deckBArtwork.collectAsStateWithLifecycle()
    val mixer by viewModel.mixer.collectAsStateWithLifecycle()
    val samplerPads by viewModel.samplerPads.collectAsStateWithLifecycle()
    val extensions by viewModel.extensions.collectAsStateWithLifecycle()
    val tapBpm by viewModel.tapBpmDisplay.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val discoveredHosts by viewModel.discoveredHosts.collectAsStateWithLifecycle()
    val controllers by viewModel.controllers.collectAsStateWithLifecycle()
    val bleScanResults by viewModel.bleScanResults.collectAsStateWithLifecycle()
    val controllerStatus by viewModel.controllerStatus.collectAsStateWithLifecycle()
    val mappingProfiles by viewModel.mappingProfiles.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val learnTarget by viewModel.learnTarget.collectAsStateWithLifecycle()
    val recentMidiEvents by viewModel.recentMidiEvents.collectAsStateWithLifecycle()
    val libraryTracks by viewModel.libraryTracks.collectAsStateWithLifecycle()
    val libraryCrates by viewModel.libraryCrates.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCrate by viewModel.selectedCrate.collectAsStateWithLifecycle()
    val sortMode by viewModel.sortMode.collectAsStateWithLifecycle()
    val recordingState by viewModel.recordingState.collectAsStateWithLifecycle()
    val recordingTarget by viewModel.recordingTarget.collectAsStateWithLifecycle()
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val sessionLogs by viewModel.sessionLogs.collectAsStateWithLifecycle()
    val setTimerSeconds by viewModel.setTimerSeconds.collectAsStateWithLifecycle()
    val isSetTimerRunning by viewModel.isSetTimerRunning.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val pickerFiles by viewModel.pickerFiles.collectAsStateWithLifecycle()
    val pickerFolders by viewModel.pickerFolders.collectAsStateWithLifecycle()
    val isScanningMedia by viewModel.isScanningMedia.collectAsStateWithLifecycle()
    val pickerScanSummary by viewModel.pickerScanSummary.collectAsStateWithLifecycle()
    val pickerMode by viewModel.pickerMode.collectAsStateWithLifecycle()
    val pickerTargetDeck by viewModel.pickerTargetDeck.collectAsStateWithLifecycle()
    val pickerTargetSamplerSlot by viewModel.pickerTargetSamplerSlot.collectAsStateWithLifecycle()
    val linkedFolderCount by viewModel.linkedFolderCount.collectAsStateWithLifecycle()
    val feedbackEntries by viewModel.feedbackEntries.collectAsStateWithLifecycle()
    val geniusState by viewModel.geniusState.collectAsStateWithLifecycle()
    val geniusRecommendations by viewModel.geniusRecommendations.collectAsStateWithLifecycle()
    val masterScope by viewModel.masterScopeSnapshot.collectAsStateWithLifecycle()
    val previewingAudioId by viewModel.previewingAudioId.collectAsStateWithLifecycle()

    var activeOverlay by rememberSaveable { mutableStateOf(ActiveOverlay.NONE) }
    var returnOverlayAfterPicker by rememberSaveable { mutableStateOf(ActiveOverlay.NONE) }
    var stemStudioScope by rememberSaveable { mutableStateOf(StemStudioScope.DUAL) }
    var toolsDeckId by rememberSaveable { mutableStateOf(DeckId.A) }
    var toolsInitialTab by rememberSaveable { mutableStateOf(DeckToolsTab.PADS) }
    var activeCueDeck by rememberSaveable { mutableStateOf(DeckId.A) }
    var showExitConfirm by rememberSaveable { mutableStateOf(false) }
    var showTutorialReplay by rememberSaveable { mutableStateOf(false) }

    val tutorialVisible = !settings.hasSeenTutorial || showTutorialReplay
    val mandatoryLegalVisible = settings.hasSeenTutorial && !settings.legalAcknowledged && !tutorialVisible

    fun openInAppPicker(
        mode: FilePickerMode,
        targetDeck: DeckId?,
        targetSamplerSlot: Int? = null,
        returnTo: ActiveOverlay = ActiveOverlay.NONE
    ) {
        returnOverlayAfterPicker = returnTo
        viewModel.openFilePicker(mode, targetDeck, targetSamplerSlot)
        activeOverlay = ActiveOverlay.FILE_PICKER
    }

    fun openStemsStudio(scope: StemStudioScope = StemStudioScope.DUAL) {
        stemStudioScope = scope
        activeOverlay = ActiveOverlay.STEMS
    }

    fun openDeckTools(deckId: DeckId, tab: DeckToolsTab) {
        toolsDeckId = deckId
        toolsInitialTab = tab
        activeOverlay = ActiveOverlay.DECK_TOOLS
    }

    BackHandler(enabled = showExitConfirm || (showTutorialReplay && settings.hasSeenTutorial) || activeOverlay != ActiveOverlay.NONE) {
        viewModel.stopAudioPreview()
        when {
            showExitConfirm -> showExitConfirm = false
            showTutorialReplay && settings.hasSeenTutorial -> showTutorialReplay = false
            activeOverlay == ActiveOverlay.FILE_PICKER -> activeOverlay = returnOverlayAfterPicker
            activeOverlay != ActiveOverlay.NONE -> activeOverlay = ActiveOverlay.NONE
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }
    LaunchedEffect(cloudStatus) {
        val msg = cloudStatus
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearCloudStatus()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07090D)),
        containerColor = Color(0xFF07090D),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val compactHeight = maxHeight < 370.dp
                val transportRowH = if (compactHeight) 42.dp else 50.dp
                val padDockH = if (compactHeight) 38.dp else 44.dp
                val rowSpacing = if (compactHeight) 2.dp else 3.dp

                val leftDeck = if (settings.leftHandedLayout) deckB else deckA
                val rightDeck = if (settings.leftHandedLayout) deckA else deckB
                val leftArt = if (settings.leftHandedLayout) deckBArtwork else deckAArtwork
                val rightArt = if (settings.leftHandedLayout) deckAArtwork else deckBArtwork
                val leftAccent = if (leftDeck.deckId == DeckId.A) palette.deckA else palette.deckB
                val rightAccent = if (rightDeck.deckId == DeckId.A) palette.deckA else palette.deckB

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("landscape_console_layout"),
                    verticalArrangement = Arrangement.spacedBy(rowSpacing)
                ) {
                    val hasAnyStemsActive = deckA.stems.vocalMuted || deckA.stems.instrumentsMuted ||
                        deckA.stems.bassMuted || deckA.stems.drumsMuted ||
                        deckB.stems.vocalMuted || deckB.stems.instrumentsMuted ||
                        deckB.stems.bassMuted || deckB.stems.drumsMuted

                    val hasGeniusActive = geniusState.morphActive ||
                        geniusState.micEnabled ||
                        deckA.stepGatePreset != com.example.audio.StepGatePreset.OFF ||
                        deckB.stepGatePreset != com.example.audio.StepGatePreset.OFF

                    val savedCloudCount = (projectsState as? CloudUiState.Success)?.data?.size ?: 0

                    // 1. Slim Top Studio Utility Bar
                    TopStatusBar(
                        connectionState = connectionState,
                        controllers = controllers,
                        recordingState = recordingState,
                        setTimerSeconds = setTimerSeconds,
                        isSetTimerRunning = isSetTimerRunning,
                        nightMode = settings.nightMode,
                        highContrastMode = settings.highContrastMode,
                        isAnyDeckPlaying = deckA.isPlaying || deckB.isPlaying,
                        hasVideoLoaded = deckA.isVideo || deckB.isVideo,
                        hasStemsActive = hasAnyStemsActive,
                        hasSamplerLoaded = samplerPads.any { it.isLoaded },
                        hasGeniusActive = hasGeniusActive,
                        cloudProjectCount = savedCloudCount,
                        onOpenCloud = { activeOverlay = ActiveOverlay.CLOUD },
                        onOpenConnection = { activeOverlay = ActiveOverlay.CONNECTION },
                        onOpenLibrary = { activeOverlay = ActiveOverlay.LIBRARY },
                        onOpenFileBrowser = { openInAppPicker(FilePickerMode.MEDIA_FOR_DECK, null) },
                        onOpenStems = { openStemsStudio(StemStudioScope.DUAL) },
                        onOpenGenius = {
                            viewModel.refreshGeniusRecommendations()
                            activeOverlay = ActiveOverlay.GENIUS
                        },
                        onOpenSampler = { activeOverlay = ActiveOverlay.SAMPLER },
                        onOpenControllers = { activeOverlay = ActiveOverlay.CONTROLLERS },
                        onOpenRecording = { activeOverlay = ActiveOverlay.RECORDING },
                        onOpenVideoMix = { activeOverlay = ActiveOverlay.VIDEO_MIX },
                        onOpenFeedback = { activeOverlay = ActiveOverlay.FEEDBACK },
                        onOpenGuide = { showTutorialReplay = true },
                        onOpenCredits = { activeOverlay = ActiveOverlay.CREDITS },
                        onOpenLaws = { activeOverlay = ActiveOverlay.LAWS },
                        onOpenSettings = { activeOverlay = ActiveOverlay.SETTINGS },
                        onToggleSetTimer = {
                            if (isSetTimerRunning) viewModel.pauseSetTimer() else viewModel.startSetTimer()
                        },
                        onToggleNightMode = { viewModel.toggleNightMode() },
                        onRequestExit = { showExitConfirm = true }
                    )

                    // 2. Dual Track Header Strip + Center Metallic DJ Hub Emblem
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackHeaderCard(
                            deck = leftDeck,
                            artworkBitmap = leftArt,
                            accent = leftAccent,
                            mirroredRight = false,
                            onSeek = { viewModel.seekDeck(leftDeck.deckId, it) },
                            onOpenLibrary = { activeOverlay = ActiveOverlay.LIBRARY },
                            modifier = Modifier.weight(1f)
                        )

                        // Center Metallic DJ Emblem Button (opens Genius Morph Studio)
                        Box(
                            modifier = Modifier
                                .size(if (compactHeight) 34.dp else 38.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(Color(0xFF282E3A), Color(0xFF0E1117))
                                    )
                                )
                                .border(1.5.dp, Color(0xFF475166), CircleShape)
                                .clickable {
                                    viewModel.refreshGeniusRecommendations()
                                    activeOverlay = ActiveOverlay.GENIUS
                                }
                                .testTag("center_hub_emblem_btn")
                                .semantics { contentDescription = "Open Genius Morph DJ Studio" },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val c = Offset(size.width / 2f, size.height / 2f)
                                val r = size.minDimension * 0.34f
                                drawCircle(
                                    color = Color(0xFF00E5FF).copy(alpha = 0.65f),
                                    radius = r,
                                    center = c,
                                    style = Stroke(width = 1.6.dp.toPx())
                                )
                                drawLine(
                                    color = Color(0xFFFF9F1C),
                                    start = Offset(c.x - r * 0.55f, c.y + r * 0.25f),
                                    end = Offset(c.x + r * 0.55f, c.y - r * 0.25f),
                                    strokeWidth = 2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        TrackHeaderCard(
                            deck = rightDeck,
                            artworkBitmap = rightArt,
                            accent = rightAccent,
                            mirroredRight = true,
                            onSeek = { viewModel.seekDeck(rightDeck.deckId, it) },
                            onOpenLibrary = { activeOverlay = ActiveOverlay.LIBRARY },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 3. Middle 3-Column Console Stage (Deck A Platter | Center 4-Mode Bay | Deck B Platter)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        DeckPanel(
                            deck = leftDeck,
                            artworkBitmap = leftArt,
                            pitchRangePercent = settings.pitchRangePercent,
                            mirroredLayout = false,
                            fxActiveForDeck = mixer.effectActive || mixer.centerBayMode == CenterBayMode.FX_CROSSOVER,
                            onPitchChange = { viewModel.setPitchPercent(leftDeck.deckId, it) },
                            onCyclePitchRange = { viewModel.cyclePitchRange() },
                            onVolumeChange = { viewModel.setVolume(leftDeck.deckId, it) },
                            onToggleDeckFx = {
                                if (mixer.centerBayMode != CenterBayMode.FX_CROSSOVER) {
                                    viewModel.setCenterBayMode(CenterBayMode.FX_CROSSOVER)
                                } else {
                                    viewModel.toggleEffect()
                                }
                            },
                            onJogTouch = { viewModel.onJogTouch(leftDeck.deckId, it) },
                            onJogDelta = { viewModel.onJogDelta(leftDeck.deckId, it) },
                            modifier = Modifier
                                .weight(1.06f)
                                .fillMaxHeight()
                        )

                        CenterMixerPanel(
                            deckA = deckA,
                            deckB = deckB,
                            mixer = mixer,
                            tapBpm = tapBpm,
                            leftHandedLayout = settings.leftHandedLayout,
                            masterScope = masterScope,
                            onCycleConcertProfile = { viewModel.cycleConcertProfile() },
                            onSelectCenterBayMode = { viewModel.setCenterBayMode(it) },
                            onSelectChannelMode = { viewModel.setMixerChannelMode(it) },
                            onSeekDeck = { d, f -> viewModel.seekDeck(d, f) },
                            onNudgeBeatPhase = { d, deltaSec -> viewModel.nudgeBeatPhase(d, deltaSec) },
                            onToggleLoop = { d, beats -> viewModel.toggleLoop(d, beats) },
                            onLoopIn = { viewModel.setLoopIn(it) },
                            onLoopOut = { viewModel.setLoopOut(it) },
                            onBeatJump = { d, b -> viewModel.beatJump(d, b) },
                            onToggleSlip = { viewModel.toggleSlipMode(it) },
                            onToggleKeyLock = { viewModel.toggleKeyLock(it) },
                            onTriggerBrake = { viewModel.triggerVinylBrake(it) },
                            onTogglePfl = { viewModel.togglePfl(it) },
                            onTapBpm = { viewModel.onTapBpm() },
                            onCrossoverMode = { viewModel.setCrossoverMode(it) },
                            onCrossoverLowHz = { viewModel.setCrossoverLowHz(it) },
                            onCrossoverHighHz = { viewModel.setCrossoverHighHz(it) },
                            onEqHigh = { d, v -> viewModel.setEqHigh(d, v) },
                            onEqMid = { d, v -> viewModel.setEqMid(d, v) },
                            onEqLow = { d, v -> viewModel.setEqLow(d, v) },
                            onToggleEqKill = { d, band -> viewModel.toggleEqKill(d, band) },
                            onFilter = { d, v -> viewModel.setFilter(d, v) },
                            onGain = { d, v -> viewModel.setGain(d, v) },
                            onVolume = { d, v -> viewModel.setVolume(d, v) },
                            onMasterVolume = { viewModel.setMasterVolume(it) },
                            onSelectEffect = { viewModel.selectEffect(it) },
                            onSelectEffectStemTarget = { viewModel.selectEffectStemTarget(it) },
                            onToggleEffect = { viewModel.toggleEffect() },
                            onEffectXy = { x, y, active -> viewModel.setEffectXy(x, y, active) },
                            onEffectBeatSync = { viewModel.setEffectBeatSync(it) },
                            modifier = Modifier
                                .weight(1.12f)
                                .fillMaxHeight()
                        )

                        DeckPanel(
                            deck = rightDeck,
                            artworkBitmap = rightArt,
                            pitchRangePercent = settings.pitchRangePercent,
                            mirroredLayout = true,
                            fxActiveForDeck = mixer.effectActive || mixer.centerBayMode == CenterBayMode.FX_CROSSOVER,
                            onPitchChange = { viewModel.setPitchPercent(rightDeck.deckId, it) },
                            onCyclePitchRange = { viewModel.cyclePitchRange() },
                            onVolumeChange = { viewModel.setVolume(rightDeck.deckId, it) },
                            onToggleDeckFx = {
                                if (mixer.centerBayMode != CenterBayMode.FX_CROSSOVER) {
                                    viewModel.setCenterBayMode(CenterBayMode.FX_CROSSOVER)
                                } else {
                                    viewModel.toggleEffect()
                                }
                            },
                            onJogTouch = { viewModel.onJogTouch(rightDeck.deckId, it) },
                            onJogDelta = { viewModel.onJogDelta(rightDeck.deckId, it) },
                            modifier = Modifier
                                .weight(1.06f)
                                .fillMaxHeight()
                        )
                    }

                    // 4. Lower Transport & Center Crossfader + AutoMix Console Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(transportRowH)
                            .padding(horizontal = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0E1118))
                            .border(1.dp, Color(0xFF252B37), RoundedCornerShape(8.dp))
                            .padding(horizontal = 5.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Transport Cluster
                        TransportCluster(
                            deck = leftDeck,
                            mirrored = false,
                            compact = compactHeight,
                            onOpenStems = {
                                openStemsStudio(if (leftDeck.deckId == DeckId.A) StemStudioScope.DECK_A else StemStudioScope.DECK_B)
                            },
                            onTogglePlay = {
                                activeCueDeck = leftDeck.deckId
                                viewModel.togglePlayPause(leftDeck.deckId)
                            },
                            onCue = {
                                activeCueDeck = leftDeck.deckId
                                viewModel.triggerCue(leftDeck.deckId)
                            },
                            onSync = { viewModel.toggleSync(leftDeck.deckId) },
                            onLoopToggle = { viewModel.toggleLoop(leftDeck.deckId) },
                            modifier = Modifier
                                .weight(1.12f)
                                .fillMaxHeight()
                        )

                        // Center Hardware Crossfader + AutoMix Switch
                        Column(
                            modifier = Modifier
                                .weight(0.92f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            HardwareCrossfader(
                                value = if (settings.leftHandedLayout) 1f - mixer.crossfader else mixer.crossfader,
                                onValueChange = { uiVal ->
                                    viewModel.setCrossfader(if (settings.leftHandedLayout) 1f - uiVal else uiVal)
                                },
                                leftColor = leftAccent,
                                rightColor = rightAccent,
                                tag = "mixer_crossfader",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }

                        // Right Transport Cluster (Mirrored)
                        TransportCluster(
                            deck = rightDeck,
                            mirrored = true,
                            compact = compactHeight,
                            onOpenStems = {
                                openStemsStudio(if (rightDeck.deckId == DeckId.A) StemStudioScope.DECK_A else StemStudioScope.DECK_B)
                            },
                            onTogglePlay = {
                                activeCueDeck = rightDeck.deckId
                                viewModel.togglePlayPause(rightDeck.deckId)
                            },
                            onCue = {
                                activeCueDeck = rightDeck.deckId
                                viewModel.triggerCue(rightDeck.deckId)
                            },
                            onSync = { viewModel.toggleSync(rightDeck.deckId) },
                            onLoopToggle = { viewModel.toggleLoop(rightDeck.deckId) },
                            modifier = Modifier
                                .weight(1.12f)
                                .fillMaxHeight()
                        )
                    }

                    // 5. Bottom Performance Pad Dock (Sampler + AutoMix Toggle + Colored Cue Pads)
                    BottomPerformancePadDock(
                        samplerPads = samplerPads,
                        deckA = deckA,
                        deckB = deckB,
                        activeCueDeck = activeCueDeck,
                        dockMode = mixer.bottomPadDockMode,
                        autoMixEnabled = mixer.autoMixEnabled,
                        isAutoFading = mixer.isAutoFading,
                        dockHeight = padDockH,
                        onToggleAutoMix = { viewModel.toggleAutoMix() },
                        onTriggerSampler = { slot ->
                            val pad = samplerPads.firstOrNull { it.slot == slot }
                            if (pad?.isLoaded == true) {
                                viewModel.triggerSamplerSlot(slot)
                            } else {
                                activeOverlay = ActiveOverlay.SAMPLER
                            }
                        },
                        onTriggerHotCue = { d, idx -> viewModel.triggerHotCue(d, idx) },
                        onOpenSamplerSheet = { activeOverlay = ActiveOverlay.SAMPLER },
                        onSelectSamplerDockMode = { viewModel.setBottomPadDockMode(BottomPadDockMode.SAMPLER_8) },
                        onCycleCueDockMode = { viewModel.cycleBottomPadDockMode() },
                        onToggleActiveCueDeck = {
                            activeCueDeck = if (activeCueDeck == DeckId.A) DeckId.B else DeckId.A
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 4.dp, bottom = 3.dp)
                    )
                }
            }

            // Animated Overlay Sheets (Adaptive sizing for real phones and tablets)
            AnimatedVisibility(
                visible = activeOverlay != ActiveOverlay.NONE,
                enter = fadeIn() + scaleIn(initialScale = 0.96f),
                exit = fadeOut() + scaleOut(targetScale = 0.96f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background.copy(alpha = 0.78f))
                        .clickable {
                            viewModel.stopAudioPreview()
                            activeOverlay = ActiveOverlay.NONE
                        }
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(if (activeOverlay == ActiveOverlay.VIDEO_MIX) 0.96f else 0.93f)
                            .fillMaxHeight(0.92f)
                            .widthIn(max = 860.dp)
                            .clickable(enabled = false) {},
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        when (activeOverlay) {
                            ActiveOverlay.CLOUD -> CloudProjectsSheet(
                                isSignedIn = isSignedIn,
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                projectsState = projectsState,
                                cratesState = cratesState,
                                deckA = deckA,
                                deckB = deckB,
                                mixer = mixer,
                                setTimerSeconds = setTimerSeconds,
                                libraryTracks = libraryTracks,
                                selectedCrate = selectedCrate,
                                onSaveProject = onSaveCloudProject,
                                onLoadProject = { proj ->
                                    viewModel.applyCloudProjectSnapshot(proj)
                                    activeOverlay = ActiveOverlay.NONE
                                },
                                onDeleteProject = onDeleteCloudProject,
                                onSaveCurrentCrate = onSaveCloudCrate,
                                onDeleteCrate = onDeleteCloudCrate,
                                onRequestSignIn = {
                                    activeOverlay = ActiveOverlay.NONE
                                    onRequestSignIn()
                                },
                                onSignOut = {
                                    activeOverlay = ActiveOverlay.NONE
                                    onSignOut()
                                },
                                onClose = { activeOverlay = ActiveOverlay.NONE }
                            )
                            ActiveOverlay.CONNECTION -> ConnectionSheet(
                                connectionState = connectionState,
                                discoveredHosts = discoveredHosts,
                                initialHost = settings.lastHostIp,
                                initialPort = settings.lastHostPort,
                                initialToken = settings.bearerToken,
                                onStartDiscovery = { viewModel.startDiscovery() },
                                onConnect = { h, p, t -> viewModel.connectToHost(h, p, t) },
                                onDisconnect = { viewModel.disconnectHost() },
                                onClose = { activeOverlay = ActiveOverlay.NONE }
                            )
                            ActiveOverlay.LIBRARY -> LibraryDrawer(
                                tracks = libraryTracks,
                                crates = libraryCrates,
                                selectedCrate = selectedCrate,
                                searchQuery = searchQuery,
                                sortMode = sortMode,
                                activeDeckAKey = deckA.musicalKey,
                                activeDeckBKey = deckB.musicalKey,
                                isScanningMedia = isScanningMedia,
                                previewingTrackId = previewingAudioId,
                                onTogglePreviewTrack = { viewModel.toggleLibraryTrackPreview(it) },
                                onLoadTestAudioToDeck = { d ->
                                    viewModel.loadTestAudioToDeck(d)
                                    activeOverlay = ActiveOverlay.NONE
                                },
                                onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                onSelectCrate = { viewModel.selectCrate(it) },
                                onSelectSort = { viewModel.setSortMode(it) },
                                onLoadToDeck = { trk, deck ->
                                    viewModel.stopAudioPreview()
                                    viewModel.loadTrackToDeck(trk, deck)
                                    activeOverlay = ActiveOverlay.NONE
                                },
                                onSyncFromVdj = { viewModel.syncCurrentDeckInfoToLibraryCache() },
                                onAutoFindMedia = { viewModel.autoScanLocalMedia(importToVault = true, showToastOnComplete = true) },
                                onImportPlaylist = {
                                    viewModel.stopAudioPreview()
                                    openInAppPicker(FilePickerMode.PLAYLIST_CRATE, null, returnTo = ActiveOverlay.LIBRARY)
                                },
                                onPickMp4VideoToLibrary = {
                                    viewModel.stopAudioPreview()
                                    openInAppPicker(FilePickerMode.VIDEO_FOR_DECK, null, returnTo = ActiveOverlay.LIBRARY)
                                },
                                onPickLocalAudioToLibrary = {
                                    viewModel.stopAudioPreview()
                                    openInAppPicker(FilePickerMode.MEDIA_FOR_DECK, null, returnTo = ActiveOverlay.LIBRARY)
                                },
                                onPickSystemMediaFile = {
                                    viewModel.stopAudioPreview()
                                    onRequestPickSystemMedia(null, null)
                                },
                                onClose = {
                                    viewModel.stopAudioPreview()
                                    activeOverlay = ActiveOverlay.NONE
                                }
                            )
                            ActiveOverlay.FILE_PICKER -> InAppFilePickerSheet(
                                mode = pickerMode,
                                targetDeck = pickerTargetDeck,
                                targetSamplerSlot = pickerTargetSamplerSlot,
                                files = pickerFiles,
                                folders = pickerFolders,
                                isScanning = isScanningMedia,
                                scanSummary = pickerScanSummary,
                                linkedFolderCount = linkedFolderCount,
                                activeDeckAKey = deckA.musicalKey,
                                activeDeckBKey = deckB.musicalKey,
                                previewingAudioId = previewingAudioId,
                                isTestingBuiltInAudio = previewingAudioId == DjSamplerEngine.BUILTIN_TEST_ID,
                                onToggleBuiltInTestAudio = { viewModel.toggleSamplerTestAudioPreview() },
                                onTogglePreviewFile = { viewModel.toggleFilePreview(it) },
                                onAutoScan = { viewModel.autoScanLocalMedia(importToVault = true, showToastOnComplete = true) },
                                onMountFolder = onRequestMountFolder,
                                onPickSystemMediaFile = {
                                    viewModel.stopAudioPreview()
                                    onRequestPickSystemMedia(pickerTargetDeck, pickerTargetSamplerSlot)
                                },
                                onPickFileForDeck = { file, deck ->
                                    viewModel.stopAudioPreview()
                                    viewModel.selectFileFromPicker(file, deck) {
                                        activeOverlay = when {
                                            pickerMode == FilePickerMode.SAMPLER_AUDIO_FOR_SLOT -> returnOverlayAfterPicker
                                            deck != null -> ActiveOverlay.NONE
                                            else -> returnOverlayAfterPicker
                                        }
                                    }
                                },
                                onAddFileToVault = { file -> viewModel.addPickedMediaToVault(file) },
                                onClose = {
                                    viewModel.stopAudioPreview()
                                    activeOverlay = returnOverlayAfterPicker
                                }
                            )
                            ActiveOverlay.STEMS -> StemSeparationSheet(
                                deckA = deckA,
                                deckB = deckB,
                                initialScope = stemStudioScope,
                                onStemLevel = { d, s, v -> viewModel.setStemLevel(d, s, v) },
                                onToggleStemMute = { d, s -> viewModel.toggleStemMute(d, s) },
                                onIsolateAcapella = { viewModel.isolateAcapella(it) },
                                onIsolateInstrumental = { viewModel.isolateInstrumental(it) },
                                onIsolateDrumsAndBass = { viewModel.isolateDrumsAndBass(it) },
                                onMuteDrumsOnly = { viewModel.muteDrumsOnly(it) },
                                onVocalEchoOut = { viewModel.vocalEchoOut(it) },
                                onSwapBassAcrossDecks = { viewModel.swapBassAcrossDecks() },
                                onAcapellaOverInstrumentalSwap = { viewModel.acapellaOverInstrumentalSwap() },
                                onResetDeckStems = { viewModel.resetStems(it) },
                                onResetAllStems = { viewModel.resetAllDecksStems() },
                                onClose = { activeOverlay = ActiveOverlay.NONE }
                            )
                            ActiveOverlay.GENIUS -> GeniusStudioSheet(
                                deckA = deckA,
                                deckB = deckB,
                                geniusState = geniusState,
                                recommendations = geniusRecommendations,
                                onSetMorphStyle = { viewModel.setMorphStyle(it) },
                                onSetMorphFromDeck = { viewModel.setMorphFromDeck(it) },
                                onLaunchMorph = { viewModel.launchMorphTransition() },
                                onCancelMorph = { viewModel.cancelMorphTransition() },
                                onTriggerVinylBrake = { viewModel.triggerVinylBrake(it) },
                                onSelectEnergyTarget = { viewModel.setEnergyFlowTarget(it) },
                                onLoadGeniusTrack = { rec, deck, harm ->
                                    viewModel.loadGeniusTrackToDeck(rec, deck, harm)
                                    activeOverlay = ActiveOverlay.NONE
                                },
                                onSetStepGate = { d, preset -> viewModel.setDeckStepGate(d, preset) },
                                onToggleCustomGateStep = { d, idx -> viewModel.toggleCustomGateStep(d, idx) },
                                onSetStepGateDepth = { d, depth -> viewModel.setStepGateDepth(d, depth) },
                                onToggleClubMic = onRequestToggleClubMic,
                                onToggleMicAutoDuck = { viewModel.toggleMicAutoDuck() },
                                onSetMicGain = { viewModel.setMicGain(it) },
                                onClose = { activeOverlay = ActiveOverlay.NONE }
                            )
                            ActiveOverlay.SAMPLER -> SamplerSheet(
                                samplerPads = samplerPads,
                                samplerVolume = mixer.samplerVolume,
                                isTestingAudio = previewingAudioId == DjSamplerEngine.BUILTIN_TEST_ID,
                                onToggleTestAudio = { viewModel.toggleSamplerTestAudioPreview() },
                                onSamplerVolumeChange = { viewModel.setSamplerVolume(it) },
                                onTriggerPad = { viewModel.triggerSamplerSlot(it) },
                                onPickAudioForSlot = { slot ->
                                    viewModel.stopAudioPreview()
                                    openInAppPicker(
                                        mode = FilePickerMode.SAMPLER_AUDIO_FOR_SLOT,
                                        targetDeck = null,
                                        targetSamplerSlot = slot,
                                        returnTo = ActiveOverlay.SAMPLER
                                    )
                                },
                                onPickSystemAudioForSlot = { slot ->
                                    viewModel.stopAudioPreview()
                                    onRequestPickSystemMedia(null, slot)
                                },
                                onClearSlot = { viewModel.clearSamplerSlot(it) },
                                onClose = {
                                    viewModel.stopAudioPreview()
                                    activeOverlay = ActiveOverlay.NONE
                                }
                            )
                            ActiveOverlay.VIDEO_MIX -> VideoMixSheet(
                                deckA = deckA,
                                deckB = deckB,
                                mixer = mixer,
                                onVideoMixMode = { viewModel.setVideoMixMode(it) },
                                onToggleLinkCrossfader = { viewModel.toggleVideoLinkCrossfader() },
                                onVideoCrossfaderChange = { viewModel.setVideoCrossfader(it) },
                                onAttachSurface = { d, s -> viewModel.attachVideoSurface(d, s) },
                                onDetachSurface = { d, s -> viewModel.detachVideoSurface(d, s) },
                                onPickVideoForDeck = { d ->
                                    openInAppPicker(
                                        mode = FilePickerMode.VIDEO_FOR_DECK,
                                        targetDeck = d,
                                        returnTo = ActiveOverlay.VIDEO_MIX
                                    )
                                },
                                onTogglePlayDeck = { viewModel.togglePlayPause(it) },
                                onClose = { activeOverlay = ActiveOverlay.NONE }
                            )
                            ActiveOverlay.DECK_TOOLS -> {
                                val targetDeckState = if (toolsDeckId == DeckId.A) deckA else deckB
                                DeckToolsSheet(
                                    deck = targetDeckState,
                                    initialTab = toolsInitialTab,
                                    onSelectPadMode = { viewModel.setPadMode(toolsDeckId, it) },
                                    onTriggerPad = { viewModel.triggerPad(toolsDeckId, it) },
                                    onLoopIn = { viewModel.setLoopIn(toolsDeckId) },
                                    onLoopOut = { viewModel.setLoopOut(toolsDeckId) },
                                    onLoopToggle = { viewModel.toggleLoop(toolsDeckId) },
                                    onLoopSelectSize = { viewModel.toggleLoop(toolsDeckId, it) },
                                    onHalveLoop = { viewModel.halveLoop(toolsDeckId) },
                                    onDoubleLoop = { viewModel.doubleLoop(toolsDeckId) },
                                    onBeatJump = { viewModel.beatJump(toolsDeckId, it) },
                                    onToggleKeyLock = { viewModel.toggleKeyLock(toolsDeckId) },
                                    onShiftKey = { viewModel.shiftKey(toolsDeckId, it) },
                                    onToggleSlipMode = { viewModel.toggleSlipMode(toolsDeckId) },
                                    onNudge = { viewModel.nudgeDeck(toolsDeckId, it) },
                                    onInstantDouble = { viewModel.instantDouble(toolsDeckId) },
                                    onOpenStemsForDeck = {
                                        openStemsStudio(if (toolsDeckId == DeckId.A) StemStudioScope.DECK_A else StemStudioScope.DECK_B)
                                    },
                                    onPickMp4Video = { openInAppPicker(FilePickerMode.VIDEO_FOR_DECK, toolsDeckId, returnTo = ActiveOverlay.DECK_TOOLS) },
                                    onVinylBrake = { viewModel.triggerVinylBrake(toolsDeckId) },
                                    onClose = { activeOverlay = ActiveOverlay.NONE }
                                )
                            }
                            ActiveOverlay.CONTROLLERS -> ControllerMappingSheet(
                                controllers = controllers,
                                bleScanResults = bleScanResults,
                                isBluetoothMidiSupported = viewModel.isBluetoothMidiSupported,
                                apiCompatibilityNotice = viewModel.apiCompatibilityNotice,
                                statusMessage = controllerStatus,
                                profiles = mappingProfiles,
                                activeProfile = activeProfile,
                                learnTarget = learnTarget,
                                recentMidiEvents = recentMidiEvents,
                                onRefreshUsb = { viewModel.refreshControllers() },
                                onRequestUsbAccess = { viewModel.requestUsbAccess() },
                                onScanBleMidi = onRequestBleScanWithPermissions,
                                onConnectBleMidi = { dev: BluetoothDevice -> viewModel.connectBleMidiDevice(dev) },
                                onSelectProfile = { viewModel.selectMappingProfile(it) },
                                onImportJson = { openInAppPicker(FilePickerMode.MIDI_JSON, null, returnTo = ActiveOverlay.CONTROLLERS) },
                                onExportJson = onRequestExportMappingJson,
                                onDeleteCustomProfile = { viewModel.deleteCustomMapping(it) },
                                onStartMidiLearn = { action, target, rel ->
                                    viewModel.startMidiLearn(action, target, rel)
                                },
                                onCancelMidiLearn = { viewModel.cancelMidiLearn() },
                                onClose = { activeOverlay = ActiveOverlay.NONE }
                            )
                            ActiveOverlay.RECORDING -> RecordingSessionSheet(
                                recordingTarget = recordingTarget,
                                recordingState = recordingState,
                                recordings = recordings,
                                sessionLogs = sessionLogs,
                                setTimerSeconds = setTimerSeconds,
                                isSetTimerRunning = isSetTimerRunning,
                                onSelectTarget = { viewModel.setRecordingTarget(it) },
                                onStartRecording = onRequestStartPhoneRecording,
                                onStopRecording = { viewModel.stopRecording() },
                                onExportRecording = onRequestExportRecording,
                                onToggleSetTimer = {
                                    if (isSetTimerRunning) viewModel.pauseSetTimer() else viewModel.startSetTimer()
                                },
                                onResetSetTimer = { viewModel.resetSetTimer() },
                                onClearSessionLogs = { viewModel.clearSessionLogs() },
                                onClose = { activeOverlay = ActiveOverlay.NONE }
                            )
                            ActiveOverlay.FEEDBACK -> FeedbackSheet(
                                feedbackEntries = feedbackEntries,
                                deviceDiagnostics = viewModel.buildDeviceDiagnostics(),
                                onSubmitFeedback = { stars, cat, msg ->
                                    viewModel.submitBetaFeedback(stars, cat, msg)
                                },
                                onClearHistory = { viewModel.clearBetaFeedback() },
                                onShowMessage = { viewModel.showToast(it) },
                                onClose = { activeOverlay = ActiveOverlay.NONE }
                            )
                            ActiveOverlay.CREDITS -> CreditsShowcaseSheet(
                                onOpenLawsForm = { activeOverlay = ActiveOverlay.LAWS },
                                onClose = { activeOverlay = ActiveOverlay.NONE }
                            )
                            ActiveOverlay.LAWS -> LegalAcknowledgementDialog(
                                alreadyAccepted = settings.legalAcknowledged,
                                onAcknowledgeAndContinue = {
                                    viewModel.acknowledgeLegalTerms()
                                    activeOverlay = ActiveOverlay.NONE
                                },
                                onDismissIfAlreadyAccepted = { activeOverlay = ActiveOverlay.NONE }
                            )
                            ActiveOverlay.SETTINGS -> SettingsSheet(
                                settings = settings,
                                extensions = extensions,
                                onToggleNightMode = { viewModel.toggleNightMode() },
                                onToggleHighContrast = { viewModel.toggleHighContrastMode() },
                                onToggleKeepAwake = { viewModel.toggleKeepScreenAwake() },
                                onToggleLeftHanded = { viewModel.toggleLeftHandedLayout() },
                                onToggleAutoReconnect = { viewModel.toggleAutoReconnect() },
                                onSelectPitchRange = { viewModel.setPitchRange(it) },
                                onInstallExtension = { viewModel.installExtension(it) },
                                onUninstallExtension = { viewModel.uninstallExtension(it) },
                                onDownloadCustomExtension = { viewModel.downloadCustomExtension(it) },
                                onOpenFeedback = { activeOverlay = ActiveOverlay.FEEDBACK },
                                onOpenTutorial = {
                                    activeOverlay = ActiveOverlay.NONE
                                    showTutorialReplay = true
                                },
                                onOpenCredits = { activeOverlay = ActiveOverlay.CREDITS },
                                onOpenLaws = { activeOverlay = ActiveOverlay.LAWS },
                                onExitApp = {
                                    activeOverlay = ActiveOverlay.NONE
                                    showExitConfirm = true
                                },
                                onClose = { activeOverlay = ActiveOverlay.NONE }
                            )
                            ActiveOverlay.NONE -> Unit
                        }
                    }
                }
            }

            // Animated Walkthrough Tutorial with "SKIP IT" button (first launch or via GUIDE)
            AnimatedVisibility(
                visible = tutorialVisible,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                AnimatedTutorialOverlay(
                    onSkipIt = {
                        viewModel.markTutorialCompleted()
                        showTutorialReplay = false
                    },
                    onFinish = {
                        viewModel.markTutorialCompleted()
                        showTutorialReplay = false
                    }
                )
            }

            // Mandatory Laws, No-Copyright & Acknowledgement Form (after tutorial until accepted)
            AnimatedVisibility(
                visible = mandatoryLegalVisible,
                enter = fadeIn() + scaleIn(initialScale = 0.96f),
                exit = fadeOut() + scaleOut(targetScale = 0.96f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background.copy(alpha = 0.85f))
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(0.93f)
                            .fillMaxHeight(0.92f)
                            .widthIn(max = 860.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.7f))
                    ) {
                        LegalAcknowledgementDialog(
                            alreadyAccepted = false,
                            onAcknowledgeAndContinue = {
                                viewModel.acknowledgeLegalTerms()
                            }
                        )
                    }
                }
            }

            // Safe Exit Confirmation Dialog
            if (showExitConfirm) {
                AlertDialog(
                    onDismissRequest = { showExitConfirm = false },
                    title = { Text("Exit Marquez DJ Pro?", fontWeight = FontWeight.Bold) },
                    text = { Text("Your decks, faders, and booth session are auto-saved. Active video feeds or live connection to VirtualDJ will close.") },
                    confirmButton = {
                        StudioHardwareButton(
                            label = "EXIT APP",
                            tone = StudioTone.DANGER_RED,
                            active = true,
                            minHeight = 44.dp,
                            tag = "confirm_exit_btn",
                            onClick = onExitApp
                        )
                    },
                    dismissButton = {
                        StudioHardwareButton(
                            label = "STAY IN BOOTH",
                            tone = StudioTone.TITANIUM,
                            minHeight = 44.dp,
                            tag = "cancel_exit_btn",
                            onClick = { showExitConfirm = false }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun TransportCluster(
    deck: DeckState,
    mirrored: Boolean,
    compact: Boolean,
    onOpenStems: () -> Unit,
    onTogglePlay: () -> Unit,
    onCue: () -> Unit,
    onSync: () -> Unit,
    onLoopToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val deckTag = deck.deckId.label.lowercase()
    val hasStemsMod = deck.stems.vocalMuted || deck.stems.instrumentsMuted ||
        deck.stems.bassMuted || deck.stems.drumsMuted ||
        deck.stems.vocalLevel < 0.99f || deck.stems.instrumentsLevel < 0.99f ||
        deck.stems.bassLevel < 0.99f || deck.stems.drumsLevel < 0.99f

    val playSize = if (compact) 36.dp else 42.dp
    val roundSize = if (compact) 32.dp else 36.dp

    val stemsBtn: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .width(if (compact) 54.dp else 62.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(7.dp))
                .background(
                    if (hasStemsMod) Color(0xFF3E225C) else Color(0xFF171B24)
                )
                .border(
                    1.dp,
                    if (hasStemsMod) Color(0xFFC084FC) else Color(0xFF323949),
                    RoundedCornerShape(7.dp)
                )
                .clickable(onClick = onOpenStems)
                .padding(vertical = 2.dp)
                .testTag("deck_${deckTag}_stems_btn")
                .semantics { contentDescription = "Open Deck ${deck.deckId.label} Stems" },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Triple inverted triangle stem EQ icon matching reference
                Canvas(modifier = Modifier.size(16.dp, 8.dp)) {
                    val w = size.width
                    val h = size.height
                    drawLine(Color(0xFFFF9F1C), Offset(w * 0.1f, h * 0.2f), Offset(w * 0.9f, h * 0.2f), 1.5.dp.toPx(), StrokeCap.Round)
                    drawLine(Color.White, Offset(w * 0.22f, h * 0.55f), Offset(w * 0.78f, h * 0.55f), 1.5.dp.toPx(), StrokeCap.Round)
                    drawLine(Color(0xFFEF4444), Offset(w * 0.35f, h * 0.9f), Offset(w * 0.65f, h * 0.9f), 1.5.dp.toPx(), StrokeCap.Round)
                }
                Text(
                    text = "STEMS",
                    color = if (hasStemsMod) Color(0xFFE9D5FF) else Color.White,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }
    }

    val playBtn: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(playSize + 4.dp)
                .clip(CircleShape)
                .background(Color(0xFF05070B))
                .border(1.dp, Color(0xFF273042), CircleShape)
                .padding(2.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        if (deck.isPlaying) {
                            Brush.radialGradient(colors = listOf(Color(0xFF5BF294), Color(0xFF159944)))
                        } else {
                            Brush.radialGradient(colors = listOf(Color(0xFFFFC15A), Color(0xFFFF6B00)))
                        }
                    )
                    .border(
                        1.6.dp,
                        if (deck.isPlaying) Color(0xFF9DF7C0) else Color(0xFFFFDF99),
                        CircleShape
                    )
                    .clickable(onClick = onTogglePlay)
                    .testTag("deck_${deckTag}_play_btn")
                    .semantics { contentDescription = "Deck ${deck.deckId.label} ${if (deck.isPlaying) "Pause" else "Play"}" },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(14.dp)) {
                    if (deck.isPlaying) {
                        val barW = size.width * 0.28f
                        drawRect(Color.White, topLeft = Offset(size.width * 0.18f, size.height * 0.15f), size = androidx.compose.ui.geometry.Size(barW, size.height * 0.7f))
                        drawRect(Color.White, topLeft = Offset(size.width * 0.54f, size.height * 0.15f), size = androidx.compose.ui.geometry.Size(barW, size.height * 0.7f))
                    } else {
                        val p = Path().apply {
                            moveTo(size.width * 0.25f, size.height * 0.12f)
                            lineTo(size.width * 0.88f, size.height * 0.5f)
                            lineTo(size.width * 0.25f, size.height * 0.88f)
                            close()
                        }
                        drawPath(p, color = Color.White)
                    }
                }
            }
        }
    }

    val cueBtn: @Composable () -> Unit = {
        CircularTransportButton(
            label = "CUE",
            active = deck.isCueing,
            activeBg = Color(0xFFDC2626),
            activeBorder = Color(0xFFFCA5A5),
            size = roundSize,
            tag = "deck_${deckTag}_cue_btn",
            onClick = onCue
        )
    }

    val syncBtn: @Composable () -> Unit = {
        CircularTransportButton(
            label = "SYNC",
            active = deck.isSyncEnabled,
            activeBg = Color(0xFF0284C7),
            activeBorder = Color(0xFF38BDF8),
            size = roundSize,
            tag = "deck_${deckTag}_sync_btn",
            onClick = onSync
        )
    }

    val loopBtn: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(roundSize + 3.dp)
                .clip(CircleShape)
                .background(Color(0xFF05070B))
                .border(1.dp, Color(0xFF252D3D), CircleShape)
                .padding(1.5.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        if (deck.loopActive) {
                            Brush.verticalGradient(listOf(Color(0xFF22C55E), Color(0xFF15803D)))
                        } else {
                            Brush.verticalGradient(listOf(Color(0xFF1F2534), Color(0xFF11151E)))
                        }
                    )
                    .border(
                        1.2.dp,
                        if (deck.loopActive) Color(0xFF86EFAC) else Color(0xFF3A4459),
                        CircleShape
                    )
                    .clickable(onClick = onLoopToggle)
                    .testTag("deck_${deckTag}_loop_toggle")
                    .semantics { contentDescription = "Deck ${deck.deckId.label} Loop Toggle" },
                contentAlignment = Alignment.Center
            ) {
                if (deck.loopActive) {
                    Text(
                        text = "${deck.loopSizeBeats.toInt()}B",
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                } else {
                    Canvas(modifier = Modifier.size(13.dp)) {
                        drawArc(
                            color = Color.White,
                            startAngle = 35f,
                            sweepAngle = 285f,
                            useCenter = false,
                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 1.6.dp.toPx(),
                            center = Offset(size.width * 0.86f, size.height * 0.5f)
                        )
                    }
                }
            }
        }
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!mirrored) {
            stemsBtn()
            playBtn()
            cueBtn()
            syncBtn()
            loopBtn()
        } else {
            loopBtn()
            syncBtn()
            cueBtn()
            playBtn()
            stemsBtn()
        }
    }
}

@Composable
private fun CircularTransportButton(
    label: String,
    active: Boolean,
    activeBg: Color,
    activeBorder: Color,
    size: Dp,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size + 3.dp)
            .clip(CircleShape)
            .background(Color(0xFF05070B))
            .border(1.dp, Color(0xFF252D3D), CircleShape)
            .padding(1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    if (active) {
                        Brush.verticalGradient(listOf(activeBg.copy(alpha = 0.95f), activeBg.copy(alpha = 0.72f)))
                    } else {
                        Brush.verticalGradient(listOf(Color(0xFF1F2534), Color(0xFF11151E)))
                    }
                )
                .border(1.2.dp, if (active) activeBorder else Color(0xFF3A4459), CircleShape)
                .clickable(onClick = onClick)
                .testTag(tag),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 8.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BottomPerformancePadDock(
    samplerPads: List<SamplerPadInfo>,
    deckA: DeckState,
    deckB: DeckState,
    activeCueDeck: DeckId,
    dockMode: BottomPadDockMode,
    autoMixEnabled: Boolean,
    isAutoFading: Boolean,
    dockHeight: Dp,
    onToggleAutoMix: () -> Unit,
    onTriggerSampler: (Int) -> Unit,
    onTriggerHotCue: (DeckId, Int) -> Unit,
    onOpenSamplerSheet: () -> Unit,
    onSelectSamplerDockMode: () -> Unit,
    onCycleCueDockMode: () -> Unit,
    onToggleActiveCueDeck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVdjPalette.current
    val samplerPadColors = listOf(
        Color(0xFF5D3FD3) to Color(0xFF9F84FF), // Pad 1 Purple
        Color(0xFF4932B8) to Color(0xFF8C74FF), // Pad 2 Indigo
        Color(0xFF1565C0) to Color(0xFF60A5FA), // Pad 3 Cobalt Blue
        Color(0xFF8D6E23) to Color(0xFFEAB308), // Pad 4 Metallic Bronze-Gold
        Color(0xFF7E22CE) to Color(0xFFD8B4FE), // Pad 5 Violet
        Color(0xFF0F766E) to Color(0xFF5EEAD4), // Pad 6 Teal
        Color(0xFFB45309) to Color(0xFFFBBF24), // Pad 7 Amber
        Color(0xFF9F1239) to Color(0xFFFB7185)  // Pad 8 Rose
    )
    val cueColors = listOf(
        Color(0xFFB91C1C) to Color(0xFFFCA5A5), // CUE 1 Red
        Color(0xFFB45309) to Color(0xFFFCD34D), // CUE 2 Amber
        Color(0xFF1D4ED8) to Color(0xFF93C5FD), // CUE 3 Blue
        Color(0xFF15803D) to Color(0xFF86EFAC)  // CUE 4 Green
    )
    val focusedDeck = if (activeCueDeck == DeckId.A) deckA else deckB

    Row(
        modifier = modifier
            .height(dockHeight)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0A0D12))
            .border(1.dp, Color(0xFF232934), RoundedCornerShape(8.dp))
            .padding(horizontal = 4.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Pad Mode & Edit Pads Anchor
        Column(
            modifier = Modifier
                .width(74.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (dockMode == BottomPadDockMode.SAMPLER_8) Color(0xFF3E225C) else Color(0xFF171B24)
                    )
                    .border(
                        1.dp,
                        if (dockMode == BottomPadDockMode.SAMPLER_8) Color(0xFFC084FC) else Color(0xFF2D3544),
                        RoundedCornerShape(4.dp)
                    )
                    .clickable(onClick = onSelectSamplerDockMode)
                    .testTag("dock_pads_sampler_mode_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "PADS SAMPLER",
                    color = Color.White,
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.85f)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF1D222D))
                    .border(1.dp, Color(0xFF343D4F), RoundedCornerShape(4.dp))
                    .clickable(onClick = onOpenSamplerSheet)
                    .testTag("dock_edit_pads_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Edit pads",
                    color = palette.textPrimary,
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        when (dockMode) {
            BottomPadDockMode.SPLIT -> {
                // Left 4 Colored User Sampler Pads
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    for (slot in 1..4) {
                        val pad = samplerPads.firstOrNull { it.slot == slot }
                        val (bg, borderCol) = samplerPadColors[slot - 1]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            bg.copy(alpha = if (pad?.isPlaying == true) 1f else 0.78f),
                                            bg.copy(alpha = 0.36f)
                                        )
                                    )
                                )
                                .border(1.2.dp, borderCol.copy(alpha = 0.90f), RoundedCornerShape(6.dp))
                                .clickable { onTriggerSampler(slot) }
                                .padding(horizontal = 3.dp, vertical = 2.dp)
                                .testTag("dock_sampler_pad_$slot"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth(0.72f)
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(borderCol)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (pad?.isLoaded == true) pad.name else "+ ADD SFX",
                                    color = Color.White,
                                    fontSize = 8.sp,
                                    lineHeight = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (pad?.isLoaded == true) {
                                        if (pad.isPlaying) "PLAYING" else "Play"
                                    } else {
                                        "Slot $slot"
                                    },
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontSize = 7.sp,
                                    lineHeight = 8.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Center AutoMix Switch Box matching edjing Mix reference
                AutoMixDockSwitch(
                    enabled = autoMixEnabled,
                    isFading = isAutoFading,
                    onToggle = onToggleAutoMix,
                    modifier = Modifier
                        .width(74.dp)
                        .fillMaxHeight()
                )

                // Right 4 Colored Hot Cue Pads (Red, Amber, Blue, Green)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    for (cueIdx in 1..4) {
                        val cue = focusedDeck.hotCues.firstOrNull { it.index == cueIdx }
                        val (bg, borderCol) = cueColors[cueIdx - 1]
                        val isSet = cue?.isSet == true
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            bg.copy(alpha = if (isSet) 0.96f else 0.60f),
                                            bg.copy(alpha = 0.32f)
                                        )
                                    )
                                )
                                .border(1.2.dp, borderCol.copy(alpha = if (isSet) 1f else 0.80f), RoundedCornerShape(6.dp))
                                .clickable { onTriggerHotCue(activeCueDeck, cueIdx) }
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                                .testTag("dock_hotcue_$cueIdx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth(0.72f)
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(if (isSet) borderCol else borderCol.copy(alpha = 0.45f))
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "CUE $cueIdx",
                                    color = Color.White,
                                    fontSize = 8.sp,
                                    lineHeight = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (isSet) "DECK ${activeCueDeck.label} ●" else "DECK ${activeCueDeck.label}",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 6.sp,
                                    lineHeight = 7.sp,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            BottomPadDockMode.SAMPLER_8 -> {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    for (slot in 1..8) {
                        val pad = samplerPads.firstOrNull { it.slot == slot }
                        val (bg, borderCol) = samplerPadColors[slot - 1]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(5.dp))
                                .background(bg.copy(alpha = if (pad?.isPlaying == true) 1f else 0.62f))
                                .border(1.dp, borderCol, RoundedCornerShape(5.dp))
                                .clickable { onTriggerSampler(slot) }
                                .padding(horizontal = 2.dp)
                                .testTag("dock_sampler_pad_$slot"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (pad?.isLoaded == true) pad.name else "+ SFX $slot",
                                    color = Color.White,
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (pad?.isLoaded == true) "Play" else "Empty",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 6.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                AutoMixDockSwitch(
                    enabled = autoMixEnabled,
                    isFading = isAutoFading,
                    onToggle = onToggleAutoMix,
                    modifier = Modifier
                        .width(72.dp)
                        .fillMaxHeight()
                )
            }

            BottomPadDockMode.HOT_CUES_8 -> {
                // 4 Hot Cues Deck A + AutoMix + 4 Hot Cues Deck B
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    for (cueIdx in 1..4) {
                        val cue = deckA.hotCues.firstOrNull { it.index == cueIdx }
                        val (bg, borderCol) = cueColors[cueIdx - 1]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(5.dp))
                                .background(bg.copy(alpha = if (cue?.isSet == true) 0.92f else 0.52f))
                                .border(1.dp, borderCol, RoundedCornerShape(5.dp))
                                .clickable { onTriggerHotCue(DeckId.A, cueIdx) }
                                .testTag("dock_a_cue_$cueIdx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "A C$cueIdx",
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }
                }

                AutoMixDockSwitch(
                    enabled = autoMixEnabled,
                    isFading = isAutoFading,
                    onToggle = onToggleAutoMix,
                    modifier = Modifier
                        .width(72.dp)
                        .fillMaxHeight()
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    for (cueIdx in 1..4) {
                        val cue = deckB.hotCues.firstOrNull { it.index == cueIdx }
                        val (bg, borderCol) = cueColors[cueIdx - 1]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(5.dp))
                                .background(bg.copy(alpha = if (cue?.isSet == true) 0.92f else 0.52f))
                                .border(1.dp, borderCol, RoundedCornerShape(5.dp))
                                .clickable { onTriggerHotCue(DeckId.B, cueIdx) }
                                .testTag("dock_b_cue_$cueIdx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "B C$cueIdx",
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }
                }
            }
        }

        // Right Pad Mode & Cue Deck Selector Anchor
        Column(
            modifier = Modifier
                .width(74.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (dockMode == BottomPadDockMode.HOT_CUES_8) Color(0xFF1E3A8A) else Color(0xFF171B24)
                    )
                    .border(
                        1.dp,
                        if (dockMode == BottomPadDockMode.HOT_CUES_8) Color(0xFF60A5FA) else Color(0xFF2D3544),
                        RoundedCornerShape(4.dp)
                    )
                    .clickable(onClick = onCycleCueDockMode)
                    .testTag("dock_pads_hotcues_mode_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "PADS HOT CUES",
                    color = Color.White,
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.85f)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (activeCueDeck == DeckId.A) palette.deckA.copy(alpha = 0.2f) else palette.deckB.copy(alpha = 0.2f))
                    .border(
                        1.dp,
                        if (activeCueDeck == DeckId.A) palette.deckA else palette.deckB,
                        RoundedCornerShape(4.dp)
                    )
                    .clickable(onClick = onToggleActiveCueDeck)
                    .testTag("dock_cue_deck_toggle_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "CUE: ${activeCueDeck.label} (${dockMode.label})",
                    color = palette.textPrimary,
                    fontSize = 6.sp,
                    lineHeight = 7.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AutoMixDockSwitch(
    enabled: Boolean,
    isFading: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (enabled) {
                    Brush.verticalGradient(listOf(Color(0xFF173D27), Color(0xFF0C1E14)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFF1A202E), Color(0xFF0E121B)))
                }
            )
            .border(
                1.2.dp,
                if (enabled) Color(0xFF22C55E) else Color(0xFF333C4F),
                RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("automix_toggle_btn")
            .semantics { contentDescription = "Toggle AutoMix ${if (enabled) "on" else "off"}" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "AUTOMIX",
                color = Color.White,
                fontSize = 7.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isFading -> Color(0xFFFFB347)
                            enabled -> Color(0xFF22C55E)
                            else -> Color(0xFF4B5563)
                        }
                    )
            )
        }
        Text(
            text = when {
                isFading -> "FADING"
                enabled -> "ACTIVE"
                else -> "OFF"
            },
            color = if (enabled) Color(0xFF86EFAC) else Color(0xFF9CA3AF),
            fontSize = 6.5.sp,
            lineHeight = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = JetBrainsMonoFontFamily
        )
    }
}
