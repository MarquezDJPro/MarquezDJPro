package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutFromGoogle
import com.example.data.CloudDjRepository
import com.example.model.DeckId
import com.example.model.RecordingInfo
import com.example.model.RecordingTarget
import com.example.ui.MainScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.VdjMobileTheme
import com.example.viewmodel.CloudUiState
import com.example.viewmodel.CloudWorkspaceViewModel
import com.example.viewmodel.VdjViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: VdjViewModel by viewModels()
    private var pendingWavExportFile: File? = null
    private var pendingSystemPickerDeck: DeckId? = null
    private var pendingSystemPickerSamplerSlot: Int? = null

    private val systemMediaPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val deck = pendingSystemPickerDeck
        val slot = pendingSystemPickerSamplerSlot
        pendingSystemPickerDeck = null
        pendingSystemPickerSamplerSlot = null
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.importSystemMediaUri(uri, targetDeck = deck, samplerSlot = slot)
        }
    }

    private val multiMediaPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val deck = pendingSystemPickerDeck
        pendingSystemPickerDeck = null
        pendingSystemPickerSamplerSlot = null
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            viewModel.importMultipleSystemMediaUris(uris, targetDeck = deck)
        }
    }

    private val mountFolderTreeLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.onMountFolderTree(treeUri)
        }
    }

    private val exportMappingLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(viewModel.exportActiveMappingJson())
                }
                viewModel.showToast("Exported controller mapping JSON.")
            }.onFailure {
                viewModel.showToast("Failed to export mapping JSON.")
            }
        }
    }

    private val exportWavLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        val src = pendingWavExportFile
        if (uri != null && src != null && src.exists()) {
            runCatching {
                contentResolver.openOutputStream(uri)?.use { out ->
                    src.inputStream().use { inp -> inp.copyTo(out) }
                }
                viewModel.showToast("Saved WAV recording copy.")
            }.onFailure {
                viewModel.showToast("Could not export WAV recording.")
            }
        }
        pendingWavExportFile = null
    }

    private val recordAudioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startRecording()
        } else {
            viewModel.showToast("Microphone permission is needed for Phone WAV recording. You can still record on Computer.")
        }
    }

    private val clubMicPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleClubMic()
        } else {
            viewModel.showToast("Microphone permission is needed for Live Club Mic & Talkover Auto-Ducker.")
        }
    }

    private val blePermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val anyDenied = results.values.any { !it }
        if (anyDenied) {
            viewModel.showToast("Bluetooth permission is required to scan for wireless MIDI controllers.")
        } else {
            viewModel.startBleMidiScan()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onPause(owner: LifecycleOwner) {
                viewModel.onAppBackgrounded()
            }

            override fun onStop(owner: LifecycleOwner) {
                viewModel.onAppBackgrounded()
            }

            override fun onResume(owner: LifecycleOwner) {
                viewModel.onAppResumed()
            }
        })

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            LaunchedEffect(settings.keepScreenAwake) {
                if (settings.keepScreenAwake) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            VdjMobileTheme(
                nightMode = settings.nightMode,
                highContrastMode = settings.highContrastMode
            ) {
                AppContent(
                    viewModel = viewModel,
                    onRequestExportMappingJson = {
                        val name = (viewModel.activeProfile.value?.id ?: "marquez_mapping") + ".json"
                        runCatching {
                            exportMappingLauncher.launch(name)
                        }.onFailure {
                            viewModel.showToast("No file saver available to export JSON.")
                        }
                    },
                    onRequestMountFolder = {
                        runCatching {
                            mountFolderTreeLauncher.launch(null)
                        }.onFailure {
                            viewModel.showToast("Folder mounting is unavailable on this device.")
                        }
                    },
                    onRequestPickSystemMedia = { targetDeck, samplerSlot ->
                        pendingSystemPickerDeck = targetDeck
                        pendingSystemPickerSamplerSlot = samplerSlot
                        runCatching {
                            if (samplerSlot != null) {
                                systemMediaPickerLauncher.launch(arrayOf("audio/*"))
                            } else {
                                multiMediaPickerLauncher.launch(arrayOf("audio/*", "video/*"))
                            }
                        }.onFailure {
                            pendingSystemPickerDeck = null
                            pendingSystemPickerSamplerSlot = null
                            viewModel.showToast("Song picker is unavailable on this device.")
                        }
                    },
                    onRequestExportRecording = { info: RecordingInfo ->
                        pendingWavExportFile = File(info.filePath)
                        runCatching {
                            exportWavLauncher.launch(info.fileName)
                        }.onFailure {
                            pendingWavExportFile = null
                            viewModel.showToast("No file saver available to export WAV.")
                        }
                    },
                    onRequestStartPhoneRecording = {
                        if (viewModel.recordingTarget.value == RecordingTarget.PHONE && !viewModel.hasRecordPermission()) {
                            runCatching {
                                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        } else {
                            viewModel.startRecording()
                        }
                    },
                    onRequestBleScanWithPermissions = {
                        requestBleMidiScan()
                    },
                    onRequestToggleClubMic = {
                        if (!viewModel.hasMicPermission()) {
                            runCatching {
                                clubMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        } else {
                            viewModel.toggleClubMic()
                        }
                    },
                    onExitApp = {
                        viewModel.autoSaveSession(synchronous = true)
                        finishAffinity()
                    }
                )
            }
        }
    }

    @Composable
    private fun AppContent(
        viewModel: VdjViewModel,
        onRequestExportMappingJson: () -> Unit,
        onRequestMountFolder: () -> Unit,
        onRequestPickSystemMedia: (DeckId?, Int?) -> Unit,
        onRequestExportRecording: (RecordingInfo) -> Unit,
        onRequestStartPhoneRecording: () -> Unit,
        onRequestBleScanWithPermissions: () -> Unit,
        onRequestToggleClubMic: () -> Unit,
        onExitApp: () -> Unit
    ) {
        val context = LocalContext.current
        val appContext = context.applicationContext
        val credentialManager = remember(context) { CredentialManager.create(context) }
        val authScope = rememberCoroutineScope()
        val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(
            initialValue = Firebase.auth.currentUser
        )
        var offlineModeRequested by rememberSaveable { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            if (!offlineModeRequested) {
                attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {},
                    onUnauthenticated = {},
                    scope = authScope
                )
            }
        }

        LaunchedEffect(currentUser?.uid) {
            if (currentUser != null) {
                offlineModeRequested = false
            }
        }

        val user = currentUser
        if (user == null && !offlineModeRequested) {
            AuthScreen(
                onAuthSuccess = { offlineModeRequested = false },
                onCancelToOffline = { offlineModeRequested = true }
            )
        } else if (user == null) {
            // Offline Booth Mode: 100% local, zero Firestore reads/writes
            MainScreen(
                viewModel = viewModel,
                isSignedIn = false,
                userDisplayName = "Offline Booth",
                userEmail = null,
                projectsState = CloudUiState.Success(emptyList()),
                cratesState = CloudUiState.Success(emptyList()),
                cloudStatus = null,
                onClearCloudStatus = {},
                onSaveCloudProject = {},
                onDeleteCloudProject = {},
                onSaveCloudCrate = { _, _ -> },
                onDeleteCloudCrate = {},
                onRequestSignIn = { offlineModeRequested = false },
                onSignOut = { offlineModeRequested = false },
                onRequestExportMappingJson = onRequestExportMappingJson,
                onRequestMountFolder = onRequestMountFolder,
                onRequestPickSystemMedia = onRequestPickSystemMedia,
                onRequestExportRecording = onRequestExportRecording,
                onRequestStartPhoneRecording = onRequestStartPhoneRecording,
                onRequestBleScanWithPermissions = onRequestBleScanWithPermissions,
                onRequestToggleClubMic = onRequestToggleClubMic,
                onExitApp = onExitApp
            )
        } else {
            key(user.uid) {
                val cloudViewModel: CloudWorkspaceViewModel = viewModel(
                    key = "cloud_${user.uid}",
                    factory = viewModelFactory {
                        initializer {
                            val databaseId = appContext.getString(R.string.firestore_database_id)
                            val firestore = FirebaseFirestore.getInstance(databaseId)
                            CloudWorkspaceViewModel(
                                repository = CloudDjRepository(firestore),
                                currentUserId = user.uid
                            )
                        }
                    }
                )

                val projectsState by cloudViewModel.projectsState.collectAsStateWithLifecycle()
                val cratesState by cloudViewModel.cratesState.collectAsStateWithLifecycle()
                val cloudStatus by cloudViewModel.statusMessage.collectAsStateWithLifecycle()

                LaunchedEffect(user.uid) {
                    cloudViewModel.syncProfile(
                        displayName = user.displayName ?: "DJ User",
                        email = user.email
                    )
                }

                MainScreen(
                    viewModel = viewModel,
                    isSignedIn = true,
                    userDisplayName = user.displayName ?: "DJ User",
                    userEmail = user.email,
                    projectsState = projectsState,
                    cratesState = cratesState,
                    cloudStatus = cloudStatus,
                    onClearCloudStatus = { cloudViewModel.clearStatus() },
                    onSaveCloudProject = { cloudViewModel.saveProject(it) },
                    onDeleteCloudProject = { cloudViewModel.deleteProject(it) },
                    onSaveCloudCrate = { name, titles -> cloudViewModel.saveCrate(name, titles) },
                    onDeleteCloudCrate = { cloudViewModel.deleteCrate(it) },
                    onRequestSignIn = {},
                    onSignOut = {
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = authScope
                        )
                    },
                    onRequestExportMappingJson = onRequestExportMappingJson,
                    onRequestMountFolder = onRequestMountFolder,
                    onRequestPickSystemMedia = onRequestPickSystemMedia,
                    onRequestExportRecording = onRequestExportRecording,
                    onRequestStartPhoneRecording = onRequestStartPhoneRecording,
                    onRequestBleScanWithPermissions = onRequestBleScanWithPermissions,
                    onRequestToggleClubMic = onRequestToggleClubMic,
                    onExitApp = onExitApp
                )
            }
        }
    }

    private fun requestBleMidiScan() {
        val requiredPermissions = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION
            )
            else -> emptyArray()
        }
        if (requiredPermissions.isEmpty()) {
            viewModel.startBleMidiScan()
        } else {
            runCatching {
                blePermissionsLauncher.launch(requiredPermissions)
            }
        }
    }
}
