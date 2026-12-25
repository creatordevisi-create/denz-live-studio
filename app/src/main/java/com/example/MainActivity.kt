package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.StreamConnectionState
import com.example.model.StreamMode
import com.example.ui.LiveStudioScreen
import com.example.ui.LiveStudioViewModel
import com.example.ui.components.installTikTokAvatarImageLoader
import com.example.ui.theme.DenzLiveStudioTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installTikTokAvatarImageLoader(applicationContext)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        applyImmersiveFullscreen()

        setContent {
            DenzLiveStudioTheme {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current
                val studioViewModel: LiveStudioViewModel = viewModel()
                val uiState by studioViewModel.uiState.collectAsStateWithLifecycle()
                val raceGameState by studioViewModel.raceGameState.collectAsStateWithLifecycle()
                val tugOfWarState by studioViewModel.tugOfWarState.collectAsStateWithLifecycle()
                val neuralTtsStatus by studioViewModel.neuralTtsStatus.collectAsStateWithLifecycle()
                val voiceRoomState by studioViewModel.voiceRoomState.collectAsStateWithLifecycle()

                val projectionManager = remember(context) {
                    context.getSystemService(MediaProjectionManager::class.java)
                }
                var pendingGameLiveStart by remember { mutableStateOf(false) }
                var hasOverlayPermission by remember {
                    mutableStateOf(Settings.canDrawOverlays(context))
                }

                DisposableEffect(lifecycleOwner, context) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            hasOverlayPermission = Settings.canDrawOverlays(context)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                val requiredPermissions = remember {
                    buildList {
                        add(Manifest.permission.CAMERA)
                        add(Manifest.permission.RECORD_AUDIO)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }.toTypedArray()
                }

                fun checkMandatoryPermissions(): Boolean {
                    val camGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    val micGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    return camGranted && micGranted
                }

                var hasPermissions by remember { mutableStateOf(checkMandatoryPermissions()) }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { _ ->
                    val granted = checkMandatoryPermissions()
                    hasPermissions = granted
                    if (granted) {
                        studioViewModel.onPermissionsGranted()
                    }
                }

                val mediaProjectionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    val data = result.data
                    if (result.resultCode == Activity.RESULT_OK && data != null) {
                        studioViewModel.startGameModeLive(result.resultCode, data)
                    } else {
                        studioViewModel.notifyScreenCaptureDenied()
                    }
                }

                val overlayPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { _ ->
                    val granted = Settings.canDrawOverlays(context)
                    hasOverlayPermission = granted
                    if (pendingGameLiveStart) {
                        pendingGameLiveStart = false
                        if (granted) {
                            projectionManager?.createScreenCaptureIntent()?.let { intent ->
                                mediaProjectionLauncher.launch(intent)
                            }
                        } else {
                            studioViewModel.notifyOverlayPermissionRequired()
                        }
                    }
                }

                val launchOverlaySettings = remember(context, overlayPermissionLauncher) {
                    {
                        val overlayIntent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        overlayPermissionLauncher.launch(overlayIntent)
                    }
                }

                LaunchedEffect(Unit) {
                    if (!hasPermissions) {
                        permissionLauncher.launch(requiredPermissions)
                    }
                }

                // Putar layar ke Landscape penuh saat Mode Game Balap Lari atau Tarik Tambang aktif,
                // dan kembalikan ke Portrait saat ditutup.
                val isAnyLandscapeGameVisible =
                    raceGameState.isGameModeVisible || tugOfWarState.isGameModeVisible
                LaunchedEffect(isAnyLandscapeGameVisible) {
                    val targetOrientation = if (isAnyLandscapeGameVisible) {
                        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }
                    if (requestedOrientation != targetOrientation) {
                        requestedOrientation = targetOrientation
                    }
                    applyImmersiveFullscreen()
                }

                LiveStudioScreen(
                    uiState = uiState,
                    likeEvents = studioViewModel.likeEvents,
                    hasPermissions = hasPermissions,
                    hasOverlayPermission = hasOverlayPermission,
                    onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
                    onRequestOverlayPermission = launchOverlaySettings,
                    onAttachOpenGlView = studioViewModel::attachOpenGlView,
                    onDetachOpenGlView = studioViewModel::detachOpenGlView,
                    onHostResume = studioViewModel::onHostResume,
                    onHostPause = studioViewModel::onHostPause,
                    onToggleLive = {
                        if (uiState.streamMode == StreamMode.CAMERA) {
                            studioViewModel.toggleLive()
                        } else {
                            val isActive = uiState.streamState == StreamConnectionState.LIVE ||
                                uiState.streamState == StreamConnectionState.CONNECTING
                            if (isActive) {
                                studioViewModel.stopGameModeLive()
                            } else if (studioViewModel.validateRtmpConfigOrOpenSettings()) {
                                if (!Settings.canDrawOverlays(context)) {
                                    pendingGameLiveStart = true
                                    studioViewModel.notifyOverlayPermissionRequired()
                                    launchOverlaySettings()
                                } else {
                                    projectionManager?.createScreenCaptureIntent()?.let { intent ->
                                        mediaProjectionLauncher.launch(intent)
                                    }
                                }
                            }
                        }
                    },
                    onToggleStreamMode = studioViewModel::toggleStreamMode,
                    onSelectShareScreenOrientation = studioViewModel::setShareScreenOrientation,
                    onSwitchCamera = studioViewModel::switchCamera,
                    onToggleTextOverlay = studioViewModel::toggleTextOverlay,
                    onToggleGiftOverlay = studioViewModel::toggleGiftOverlay,
                    onSimulateComment = studioViewModel::simulateComment,
                    onSimulateGift = studioViewModel::simulateGift,
                    onSimulateGiftRose = studioViewModel::simulateGiftRose,
                    onSimulateJoin = studioViewModel::simulateJoin,
                    onSimulateLike = studioViewModel::simulateLike,
                    onGiftVideoFinished = studioViewModel::onGiftVideoFinished,
                    onOpenGiftMappingSheet = studioViewModel::openGiftMappingSheet,
                    onCloseGiftMappingSheet = studioViewModel::closeGiftMappingSheet,
                    onAssignGiftVideo = studioViewModel::assignGiftVideo,
                    onAddGiftMapping = studioViewModel::addGiftMapping,
                    onToggleTtsGreeting = studioViewModel::toggleTtsGreeting,
                    onOpenSettings = studioViewModel::openSettings,
                    onCloseSettings = studioViewModel::closeSettings,
                    onSaveSettings = studioViewModel::saveSettings,
                    onLiveSettingFieldChanged = studioViewModel::onLiveSettingFieldChanged,
                    onConnectWebSocket = studioViewModel::connectWebSocket,
                    onDisconnectWebSocket = studioViewModel::disconnectWebSocket,
                    onClearWsLogs = studioViewModel::clearWebSocketLogs,
                    onClearStatusMessage = studioViewModel::clearStatusMessage,
                    onOpenCameraEffects = studioViewModel::openCameraEffectsSheet,
                    onCloseCameraEffects = studioViewModel::closeCameraEffectsSheet,
                    onSelectCameraEffect = studioViewModel::selectCameraEffect,
                    raceGameState = raceGameState,
                    onToggleRaceGame = studioViewModel::toggleRaceGameVisibility,
                    onStartRaceGame = studioViewModel::startRaceGame,
                    onResetRaceGame = studioViewModel::resetRaceGame,
                    onStartNewRaceRound = studioViewModel::startNewRaceRound,
                    onOpenRaceGameSettings = studioViewModel::openRaceGameSettings,
                    onCloseRaceGameSettings = studioViewModel::closeRaceGameSettings,
                    onSaveRaceGameSettings = studioViewModel::saveRaceGameSettings,
                    onSimulateRaceFollowOnly = studioViewModel::simulateRaceFollowOnly,
                    onSimulateRaceRunnerJoin = studioViewModel::simulateRaceRunnerJoin,
                    onSimulateRaceTapLike = studioViewModel::simulateRaceTapLike,
                    onTapRaceTrackLeader = studioViewModel::tapRaceTrackLeader,
                    onSimulateRaceBoost1 = studioViewModel::simulateRaceBoost1,
                    onSimulateRaceBoost2 = studioViewModel::simulateRaceBoost2,
                    onSimulateRaceRocket = studioViewModel::simulateRaceRocket,
                    onToggleRaceTestPanel = studioViewModel::toggleRaceTestPanel,
                    onToggleRaceLeaderboardTicker = studioViewModel::toggleRaceLeaderboardTicker,
                    onToggleRaceCommentsPanel = studioViewModel::toggleRaceCommentsPanel,
                    onToggleRaceAutoTapTest = studioViewModel::toggleRaceAutoTapTest,
                    onToggleRaceSoundMute = studioViewModel::toggleRaceSoundMute,
                    onToggleRaceRegistrationMode = studioViewModel::toggleRaceRegistrationMode,
                    onSimulateRaceFinish = studioViewModel::simulateRaceFinish,
                    tugOfWarState = tugOfWarState,
                    onToggleTugOfWarGame = studioViewModel::toggleTugOfWarGameVisibility,
                    onStartTugOfWar = studioViewModel::startTugOfWarMatch,
                    onResetTugOfWar = studioViewModel::resetTugOfWarSession,
                    onStartNewTugOfWarRound = studioViewModel::startNewTugOfWarRound,
                    onToggleTugOfWarTestPanel = studioViewModel::toggleTugOfWarTestPanel,
                    onToggleTugOfWarSoundMute = studioViewModel::toggleTugOfWarSoundMute,
                    onSimulateTugPullRed = studioViewModel::simulateTugPullRed,
                    onSimulateTugPullBlue = studioViewModel::simulateTugPullBlue,
                    onSimulateTugGiftRed = studioViewModel::simulateTugGiftRed,
                    onSimulateTugGiftBlue = studioViewModel::simulateTugGiftBlue,
                    onSimulateTugJoinCrowd = studioViewModel::simulateTugJoinCrowd,
                    onToggleCleanScreenMode = studioViewModel::toggleCleanScreenMode,
                    neuralTtsStatus = neuralTtsStatus,
                    onToggleNeuralTts = studioViewModel::toggleNeuralTts,
                    onDownloadNeuralModel = studioViewModel::downloadNeuralTtsModel,
                    onRedownloadNeuralModel = studioViewModel::redownloadNeuralTtsModel,
                    onCancelNeuralDownload = studioViewModel::cancelNeuralTtsDownload,
                    onDeleteNeuralModel = studioViewModel::deleteNeuralTtsModel,
                    onTestNeuralTts = studioViewModel::testNeuralTtsVoice,
                    onNeuralTtsVolumeChange = studioViewModel::updateNeuralTtsVolumeLive,
                    onUpdateAudioMixer = studioViewModel::updateAudioMixer,
                    voiceRoomState = voiceRoomState,
                    onToggleVoiceRoomOpen = studioViewModel::toggleVoiceRoomOpen,
                    onToggleMuteVoiceSpeaker = studioViewModel::toggleMuteVoiceSpeaker,
                    onKickVoiceSpeaker = studioViewModel::kickVoiceSpeaker
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveFullscreen()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveFullscreen()
        }
    }

    private fun applyImmersiveFullscreen() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attrs = window.attributes
            if (attrs.layoutInDisplayCutoutMode !=
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            ) {
                attrs.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = attrs
            }
        }
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.systemBars())
    }
}
