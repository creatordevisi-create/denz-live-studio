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
import com.example.model.WebGameOrientation
import com.example.overlay.ConnectionOverlayPillController
import com.example.ui.LiveStudioScreen
import com.example.ui.LiveStudioViewModel
import com.example.ui.components.installTikTokAvatarImageLoader
import com.example.ui.theme.DenzLiveStudioTheme

class MainActivity : ComponentActivity() {

    private var openWsPanelSignal by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(ConnectionOverlayPillController.EXTRA_OPEN_WS_PANEL, false) == true) {
            openWsPanelSignal++
        }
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
                val audioMixerState by studioViewModel.audioMixerState.collectAsStateWithLifecycle()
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

                val requiredCameraPermissions = remember {
                    buildList {
                        add(Manifest.permission.CAMERA)
                        add(Manifest.permission.RECORD_AUDIO)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }.toTypedArray()
                }

                fun checkCameraPermissions(): Boolean {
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

                var hasPermissions by remember { mutableStateOf(checkCameraPermissions()) }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { _ ->
                    val granted = checkCameraPermissions()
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
                        val showExternalOverlay = uiState.streamMode == StreamMode.GAME_SCREEN
                        studioViewModel.startGameModeLive(
                            resultCode = result.resultCode,
                            projectionData = data,
                            startFloatingOverlay = showExternalOverlay
                        )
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

                // Sinkronkan orientasi layar dengan orientasi Live Game Web saat halaman web sedang dibuka
                val isWebGamePageLandscape = uiState.streamMode == StreamMode.WEB_GAME &&
                    (!uiState.webGame.activeUrl.isNullOrBlank() || uiState.webGame.isBridgeTesterActive) &&
                    uiState.webGame.orientation == WebGameOrientation.LANDSCAPE

                LaunchedEffect(isWebGamePageLandscape) {
                    val targetOrientation = if (isWebGamePageLandscape) {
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
                    audioMixerState = audioMixerState,
                    likeEvents = studioViewModel.likeEvents,
                    webGameEvents = studioViewModel.webGameEvents,
                    hasPermissions = hasPermissions,
                    hasOverlayPermission = hasOverlayPermission,
                    onRequestPermissions = { permissionLauncher.launch(requiredCameraPermissions) },
                    onRequestOverlayPermission = launchOverlaySettings,
                    onAttachOpenGlView = studioViewModel::attachOpenGlView,
                    onDetachOpenGlView = studioViewModel::detachOpenGlView,
                    onHostResume = studioViewModel::onHostResume,
                    onHostPause = studioViewModel::onHostPause,
                    onToggleLive = {
                        when (uiState.streamMode) {
                            StreamMode.CAMERA -> {
                                if (!hasPermissions) {
                                    permissionLauncher.launch(requiredCameraPermissions)
                                } else {
                                    studioViewModel.toggleLive()
                                }
                            }
                            StreamMode.WEB_GAME -> {
                                val isActive = uiState.streamState == StreamConnectionState.LIVE ||
                                    uiState.streamState == StreamConnectionState.CONNECTING
                                if (isActive) {
                                    studioViewModel.stopGameModeLive()
                                } else if (studioViewModel.validateRtmpConfigOrOpenSettings()) {
                                    projectionManager?.createScreenCaptureIntent()?.let { intent ->
                                        mediaProjectionLauncher.launch(intent)
                                    }
                                }
                            }
                            StreamMode.GAME_SCREEN -> {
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
                        }
                    },
                    onSelectStreamMode = studioViewModel::selectStreamMode,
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
                    onSimulateFollow = studioViewModel::simulateFollowForWebGame,
                    onGiftVideoFinished = studioViewModel::onGiftVideoFinished,
                    onOpenGiftMappingSheet = studioViewModel::openGiftMappingSheet,
                    onCloseGiftMappingSheet = studioViewModel::closeGiftMappingSheet,
                    onAssignGiftVideo = studioViewModel::assignGiftVideo,
                    onAddGiftMapping = studioViewModel::addGiftMapping,
                    onToggleTtsGreeting = studioViewModel::toggleTtsGreeting,
                    onToggleTtsGift = studioViewModel::toggleTtsGift,
                    onToggleTtsChatReply = studioViewModel::toggleTtsChatReply,
                    onToggleTtsReadComment = studioViewModel::toggleTtsReadComment,
                    onToggleTtsCta = studioViewModel::toggleTtsCta,
                    onTestCtaVoice = studioViewModel::testCtaVoice,
                    onTestAiVoice = studioViewModel::testAiVoice,
                    onOpenSettings = studioViewModel::openSettings,
                    onCloseSettings = studioViewModel::closeSettings,
                    onSaveSettings = studioViewModel::saveSettings,
                    onLiveSettingFieldChanged = studioViewModel::onLiveSettingFieldChanged,
                    onConnectWebSocket = studioViewModel::connectWebSocket,
                    onDisconnectWebSocket = studioViewModel::disconnectWebSocket,
                    onForceReconnectWs = studioViewModel::forceReconnectWebSocket,
                    openWsPanelSignal = openWsPanelSignal,
                    onClearWsLogs = studioViewModel::clearWebSocketLogs,
                    onResetEventTelemetry = studioViewModel::resetEventTelemetry,
                    onClearStatusMessage = studioViewModel::clearStatusMessage,
                    onOpenCameraEffects = studioViewModel::openCameraEffectsSheet,
                    onCloseCameraEffects = studioViewModel::closeCameraEffectsSheet,
                    onSelectCameraEffect = studioViewModel::selectCameraEffect,
                    onToggleCleanScreenMode = studioViewModel::toggleCleanScreenMode,
                    // Live Game Web callbacks
                    onOpenWebGameUrl = studioViewModel::openWebGameUrl,
                    onOpenWebGameModule = studioViewModel::openRegistryWebGame,
                    onOpenWebGameBridgeTester = studioViewModel::openWebGameBridgeTester,
                    onOpenSavedWebGame = studioViewModel::openSavedWebGame,
                    onSaveWebGameBookmark = studioViewModel::saveWebGameBookmark,
                    onDeleteSavedWebGame = studioViewModel::deleteSavedWebGame,
                    onReturnToWebGameHub = studioViewModel::returnToWebGameHub,
                    onReloadWebGame = studioViewModel::reloadWebGame,
                    onToggleWebGameOrientation = studioViewModel::toggleWebGameOrientation,
                    onToggleWebGameDesktopUa = studioViewModel::toggleWebGameDesktopUa,
                    onToggleWebGameAudioMuted = studioViewModel::toggleWebGameAudioMuted,
                    onToggleWebGameCommentsHud = studioViewModel::toggleWebGameCommentsHud,
                    onOpenWebGameUrlDialog = studioViewModel::openWebGameUrlDialog,
                    onCloseWebGameUrlDialog = studioViewModel::closeWebGameUrlDialog,
                    onOpenWebGameBridgeGuide = studioViewModel::openWebGameBridgeGuide,
                    onCloseWebGameBridgeGuide = studioViewModel::closeWebGameBridgeGuide,
                    onSnippetCopied = studioViewModel::notifySnippetCopied,
                    onToggleWebGameTestPanel = studioViewModel::toggleWebGameTestPanel,
                    onWebGamePageLoading = studioViewModel::onWebGamePageLoading,
                    onWebGamePageFinished = studioViewModel::onWebGamePageFinished,
                    onRefreshApkGames = studioViewModel::refreshInstalledApkGames,
                    onLaunchApkGame = studioViewModel::launchApkGame,
                    onToggleApkFavorite = studioViewModel::toggleApkFavorite,
                    onToggleApkHidden = studioViewModel::toggleApkHidden,
                    onRestoreApkHidden = studioViewModel::restoreHiddenApkGames,
                    onAddManualApkPackage = studioViewModel::addManualApkPackage,
                    onToggleApkShowNonGames = studioViewModel::toggleApkShowNonGames,
                    onToggleApkKeepForegroundTts = studioViewModel::toggleApkKeepForegroundTts,
                    onToggleApkShareScreenHint = studioViewModel::toggleApkShowShareScreenHint,
                    onStopBackgroundTts = studioViewModel::stopBackgroundTtsService,
                    onWebGamePageError = studioViewModel::onWebGamePageError,
                    onWebGameSpeakRequest = studioViewModel::onWebGameSpeakRequest,
                    // Neural TTS & Voice Room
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(ConnectionOverlayPillController.EXTRA_OPEN_WS_PANEL, false)) {
            openWsPanelSignal++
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
