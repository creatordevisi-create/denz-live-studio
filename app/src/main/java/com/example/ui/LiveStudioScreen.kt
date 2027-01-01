package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import com.example.audio.NeuralTtsStatus
import com.example.voice.VoiceRoomUiState
import com.example.ui.components.AudioMixerAndTtsSheet
import com.example.ui.components.CameraEffectsSheet
import com.example.ui.components.DenzHomeDashboard
import com.example.ui.components.GiftMappingSheet
import com.example.ui.components.GiftVideoOverlay
import com.example.ui.components.JoinGreetingBanner
import com.example.ui.components.NeuralTtsSettingsCard
import com.example.ui.components.WebGameActiveTopBar
import com.example.ui.components.WebGameBridgeGuideSheet
import com.example.ui.components.WebGameHubPanel
import com.example.ui.components.WebGameTestPanelCard
import com.example.ui.components.WebGameUrlDialog
import com.example.ui.components.WebLiveGameView
import com.example.ui.components.WsConnectionCornerBadge
import com.example.ui.components.WsConnectionStatusDialog
import com.example.ui.components.WsDisconnectWarningBanner
import com.example.webgame.WebGameBridge
import com.example.webgame.WebGameRegistry
import org.json.JSONObject
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.ui.components.buildAvatarImageRequest
import com.example.R
import com.example.model.CameraEffect
import com.example.model.LiveSettingField
import com.example.model.LiveStudioUiState
import com.example.model.ShareScreenOrientation
import com.example.model.StreamConnectionState
import com.example.model.StreamMode
import com.example.model.TikTokComment
import com.example.model.TikTokLikeEvent
import com.example.model.WebSocketStatus
import com.example.ui.theme.CommentUsernameGray
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.GiftAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.LiveRed
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.TikTokRose
import com.example.stream.SafeOpenGlView
import com.pedro.encoder.utils.gl.AspectRatioMode
import com.pedro.library.view.OpenGlView
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveStudioScreen(
    uiState: LiveStudioUiState,
    audioMixerState: AudioMixerUiState = AudioMixerUiState(),
    likeEvents: Flow<TikTokLikeEvent> = emptyFlow(),
    webGameEvents: Flow<JSONObject> = emptyFlow(),
    hasPermissions: Boolean,
    hasOverlayPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onAttachOpenGlView: (OpenGlView) -> Unit,
    onDetachOpenGlView: (OpenGlView) -> Unit = {},
    onHostResume: () -> Unit,
    onHostPause: () -> Unit,
    onToggleLive: () -> Unit,
    onSelectStreamMode: (StreamMode) -> Unit = {},
    onToggleStreamMode: () -> Unit,
    onSelectShareScreenOrientation: (ShareScreenOrientation) -> Unit = {},
    onSwitchCamera: () -> Unit,
    onToggleTextOverlay: () -> Unit,
    onToggleGiftOverlay: () -> Unit,
    onSimulateComment: () -> Unit,
    onSimulateGift: () -> Unit,
    onSimulateGiftRose: () -> Unit,
    onSimulateJoin: () -> Unit,
    onSimulateLike: () -> Unit,
    onSimulateFollow: () -> Unit = {},
    onGiftVideoFinished: () -> Unit,
    onOpenGiftMappingSheet: () -> Unit,
    onCloseGiftMappingSheet: () -> Unit,
    onAssignGiftVideo: (String, String?, String) -> Unit,
    onAddGiftMapping: (String) -> Unit,
    onToggleTtsGreeting: (Boolean) -> Unit,
    onToggleTtsGift: (Boolean) -> Unit = {},
    onToggleTtsChatReply: (Boolean) -> Unit = {},
    onToggleTtsReadComment: (Boolean) -> Unit = {},
    onToggleTtsCta: (Boolean) -> Unit = {},
    onTestCtaVoice: () -> Unit = {},
    onTestAiVoice: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onSaveSettings: (String, String, String, String, String, Boolean, Boolean, Boolean) -> Unit,
    onLiveSettingFieldChanged: (LiveSettingField, String) -> Unit = { _, _ -> },
    onConnectWebSocket: (String, String) -> Unit,
    onDisconnectWebSocket: () -> Unit,
    onForceReconnectWs: () -> Unit = {},
    openWsPanelSignal: Int = 0,
    onClearWsLogs: () -> Unit = {},
    onResetEventTelemetry: () -> Unit = {},
    onClearStatusMessage: () -> Unit,
    onOpenCameraEffects: () -> Unit = {},
    onCloseCameraEffects: () -> Unit = {},
    onSelectCameraEffect: (CameraEffect) -> Unit = {},
    onToggleCleanScreenMode: () -> Unit = {},
    onOpenWebGameUrl: (String) -> Unit = {},
    onOpenWebGameModule: (String) -> Unit = {},
    onOpenWebGameBridgeTester: () -> Unit = {},
    onOpenSavedWebGame: (com.example.model.SavedWebGame) -> Unit = {},
    onSaveWebGameBookmark: (String, String, Boolean, Boolean) -> Unit = { _, _, _, _ -> },
    onDeleteSavedWebGame: (String) -> Unit = {},
    onReturnToWebGameHub: () -> Unit = {},
    onReloadWebGame: () -> Unit = {},
    onToggleWebGameOrientation: () -> Unit = {},
    onToggleWebGameDesktopUa: (Boolean) -> Unit = {},
    onToggleWebGameAudioMuted: () -> Unit = {},
    onToggleWebGameCommentsHud: () -> Unit = {},
    onOpenWebGameUrlDialog: () -> Unit = {},
    onCloseWebGameUrlDialog: () -> Unit = {},
    onOpenWebGameBridgeGuide: () -> Unit = {},
    onCloseWebGameBridgeGuide: () -> Unit = {},
    onSnippetCopied: () -> Unit = {},
    onToggleWebGameTestPanel: () -> Unit = {},
    onWebGamePageLoading: (Int) -> Unit = {},
    onWebGamePageFinished: (String?) -> Unit = {},
    onRefreshApkGames: () -> Unit = {},
    onLaunchApkGame: (com.example.apkgames.InstalledGameApp, Boolean) -> Unit = { _, _ -> },
    onToggleApkFavorite: (String) -> Unit = {},
    onToggleApkHidden: (String) -> Unit = {},
    onRestoreApkHidden: () -> Unit = {},
    onAddManualApkPackage: (String, String) -> Unit = { _, _ -> },
    onToggleApkShowNonGames: (Boolean) -> Unit = {},
    onToggleApkKeepForegroundTts: (Boolean) -> Unit = {},
    onToggleApkShareScreenHint: (Boolean) -> Unit = {},
    onStopBackgroundTts: () -> Unit = {},
    onWebGamePageError: (String) -> Unit = {},
    onWebGameSpeakRequest: (String) -> Unit = {},
    neuralTtsStatus: NeuralTtsStatus = NeuralTtsStatus(),
    onToggleNeuralTts: (Boolean) -> Unit = {},
    onDownloadNeuralModel: () -> Unit = {},
    onRedownloadNeuralModel: () -> Unit = {},
    onCancelNeuralDownload: () -> Unit = {},
    onDeleteNeuralModel: () -> Unit = {},
    onTestNeuralTts: (Float) -> Unit = {},
    onNeuralTtsVolumeChange: (Float) -> Unit = {},
    onUpdateAudioMixer: (Float, Float, Float, Boolean) -> Unit = { _, _, _, _ -> },
    voiceRoomState: VoiceRoomUiState = VoiceRoomUiState(),
    onToggleVoiceRoomOpen: (Boolean) -> Unit = {},
    onToggleMuteVoiceSpeaker: (String) -> Unit = {},
    onKickVoiceSpeaker: (String) -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStudioScreenOpen by rememberSaveable { mutableStateOf(false) }
    var isWebGameScreenOpen by rememberSaveable { mutableStateOf(false) }
    var isAudioMixerSheetOpen by rememberSaveable { mutableStateOf(false) }
    var isWsStatusDialogOpen by rememberSaveable { mutableStateOf(false) }
    var showWsDisconnectWarning by remember { mutableStateOf(false) }

    LaunchedEffect(openWsPanelSignal) {
        if (openWsPanelSignal > 0) {
            isWsStatusDialogOpen = true
        }
    }

    LaunchedEffect(uiState.wsHealth.status, uiState.wsHealth.disconnectedSinceMs) {
        val disconnectedSince = uiState.wsHealth.disconnectedSinceMs
        if (uiState.wsHealth.status != WebSocketStatus.CONNECTED && disconnectedSince > 0L) {
            val elapsed = System.currentTimeMillis() - disconnectedSince
            val remaining = (com.example.network.WsConnectionResilience.DISCONNECT_WARNING_THRESHOLD_MS - elapsed)
                .coerceAtLeast(0L)
            if (remaining > 0L) {
                showWsDisconnectWarning = false
                delay(remaining)
            }
            showWsDisconnectWarning = uiState.wsHealth.status != WebSocketStatus.CONNECTED &&
                uiState.wsHealth.disconnectedSinceMs > 0L
        } else {
            showWsDisconnectWarning = false
        }
    }
    val isWebGamePageActive = isWebGameScreenOpen &&
        (!uiState.webGame.activeUrl.isNullOrBlank() || uiState.webGame.isBridgeTesterActive)

    BackHandler(
        enabled = uiState.isCleanScreenMode ||
            isWebGamePageActive ||
            isWebGameScreenOpen ||
            isStudioScreenOpen
    ) {
        when {
            uiState.isCleanScreenMode -> onToggleCleanScreenMode()
            isWebGamePageActive -> onReturnToWebGameHub()
            isWebGameScreenOpen -> isWebGameScreenOpen = false
            isStudioScreenOpen -> isStudioScreenOpen = false
        }
    }

    DisposableEffect(lifecycleOwner, hasPermissions) {
        val observer = LifecycleEventObserver { _, event ->
            if (!hasPermissions) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> onHostResume()
                Lifecycle.Event.ON_PAUSE -> onHostPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = StudioObsidian,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            )
        }
    ) { _ ->
        if (!hasPermissions) {
            PermissionPromptContent(
                onRequestPermissions = onRequestPermissions
            )
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioObsidian),
                contentAlignment = Alignment.Center
            ) {
                // 1. Layar Preview Kamera OpenGlView full-screen dengan AspectRatioMode.Fill (FILL_CENTER/centerCrop)
                // hanya dipasang saat masuk ke Mode Kamera Studio atau sedang LIVE agar layar pertama tetap Home Dashboard.
                val shouldAttachCameraView = uiState.streamMode == StreamMode.CAMERA &&
                    (isStudioScreenOpen || uiState.streamState == StreamConnectionState.LIVE)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .background(if (shouldAttachCameraView) Color.Black else Color(0xFF0E1117)),
                    contentAlignment = Alignment.Center
                ) {
                    if (shouldAttachCameraView) {
                        AndroidView(
                            factory = { ctx ->
                                SafeOpenGlView(ctx).also { glView ->
                                    glView.setAspectRatioMode(AspectRatioMode.Fill)
                                    onAttachOpenGlView(glView)
                                }
                            },
                            update = { glView ->
                                glView.setAspectRatioMode(AspectRatioMode.Fill)
                            },
                            onRelease = { glView ->
                                onDetachOpenGlView(glView)
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("opengl_preview")
                        )
                    }
                }

                // 2. Layer Home Dashboard, Mode Game, Video Gift & HUD Overlay memenuhi layar penuh
                Box(modifier = Modifier.fillMaxSize()) {

                    // Scrim atas & bawah hanya saat kontrol kamera utama tampil
                    if (isStudioScreenOpen &&
                        uiState.streamMode == StreamMode.CAMERA &&
                        !uiState.isCleanScreenMode &&
                        !isWebGameScreenOpen &&
                        isStudioScreenOpen
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.72f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(280.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.78f)
                                        )
                                    )
                                )
                        )
                    }

                    if (isWebGameScreenOpen) {
                        val hasActivePage = !uiState.webGame.activeUrl.isNullOrBlank() ||
                            uiState.webGame.isBridgeTesterActive
                        if (hasActivePage) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(StudioObsidian)
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                                    .displayCutoutPadding()
                            ) {
                                WebLiveGameView(
                                    activeUrl = uiState.webGame.activeUrl,
                                    isBridgeTesterActive = uiState.webGame.isBridgeTesterActive,
                                    reloadSignal = uiState.webGame.reloadSignal,
                                    useDesktopUserAgent = uiState.webGame.useDesktopUserAgent,
                                    isWebAudioMuted = uiState.webGame.isWebAudioMuted,
                                    isPageLoading = uiState.webGame.isPageLoading,
                                    loadProgress = uiState.webGame.loadProgress,
                                    pageError = uiState.webGame.pageError,
                                    outboundEvents = webGameEvents,
                                    onLoadingChanged = { loading, progress ->
                                        onWebGamePageLoading(progress)
                                        if (!loading) {
                                            onWebGamePageFinished(uiState.webGame.activeTitle.ifBlank { null })
                                        }
                                    },
                                    onPageError = { err -> onWebGamePageError(err.orEmpty()) },
                                    onPageTitleChanged = { title -> onWebGamePageFinished(title) },
                                    onJsSpeakRequest = onWebGameSpeakRequest,
                                    onProvideHostStatusJson = {
                                        val activeSnapshot = WebGameRegistry.buildActiveSnapshot(
                                            gameId = uiState.webGame.activeGameId,
                                            title = uiState.webGame.activeTitle,
                                            category = uiState.webGame.activeGameCategory,
                                            url = uiState.webGame.activeUrl,
                                            isCustom = uiState.webGame.activeGameIsCustom,
                                            isBridgeTesterActive = uiState.webGame.isBridgeTesterActive,
                                            orientation = uiState.webGame.orientation
                                        )
                                        WebGameBridge.buildStatusPayload(
                                            wsStatus = uiState.wsStatus,
                                            streamState = uiState.streamState,
                                            viewerCount = uiState.viewerCount,
                                            likeCount = uiState.likeCount,
                                            tiktokUsername = uiState.config.tiktokUsername,
                                            activeGame = activeSnapshot
                                        ).toString()
                                    },
                                    onRetryLoad = onReloadWebGame,
                                    onBackToHub = onReturnToWebGameHub,
                                    activeGameKey = "${uiState.webGame.activeGameId}|${uiState.webGame.lastSwitchCount}|${uiState.webGame.activeUrl.orEmpty()}",
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (!uiState.isCleanScreenMode) {
                                    WebGameActiveTopBar(
                                        uiState = uiState,
                                        onBackToHub = onReturnToWebGameHub,
                                        onReload = onReloadWebGame,
                                        onEditUrl = onOpenWebGameUrlDialog,
                                        onToggleOrientation = onToggleWebGameOrientation,
                                        onToggleMute = onToggleWebGameAudioMuted,
                                        onToggleCommentsHud = onToggleWebGameCommentsHud,
                                        onToggleTestPanel = onToggleWebGameTestPanel,
                                        onToggleLive = onToggleLive,
                                        onToggleCleanScreen = onToggleCleanScreenMode,
                                        onOpenSettings = onOpenSettings,
                                        onOpenWsStatusPanel = { isWsStatusDialogOpen = true },
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(8.dp)
                                    )

                                    if (showWsDisconnectWarning) {
                                        WsDisconnectWarningBanner(
                                            health = uiState.wsHealth,
                                            onRetry = onForceReconnectWs,
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .padding(start = 12.dp, end = 12.dp, top = 114.dp)
                                        )
                                    }

                                    if (uiState.webGame.showCommentsHud && uiState.comments.isNotEmpty()) {
                                        TikTokCommentOverlay(
                                            comments = uiState.comments,
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(start = 12.dp, bottom = 12.dp)
                                                .fillMaxWidth(0.58f)
                                                .height(160.dp)
                                        )
                                    }

                                    if (uiState.webGame.isTestPanelOpen) {
                                        WebGameTestPanelCard(
                                            onSimulateComment = onSimulateComment,
                                            onSimulateGift = onSimulateGift,
                                            onSimulateGiftRose = onSimulateGiftRose,
                                            onSimulateJoin = onSimulateJoin,
                                            onSimulateLike = onSimulateLike,
                                            onSimulateFollow = onSimulateFollow,
                                            onTestAiVoice = onTestAiVoice,
                                            onOpenBridgeGuide = onOpenWebGameBridgeGuide,
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                        )
                                    }
                                } else {
                                    // Clean Screen Mode: tetap tampilkan badge koneksi WS mini di pojok kiri atas & tombol mata di kanan atas
                                    WsConnectionCornerBadge(
                                        health = uiState.wsHealth,
                                        waitingForRoomEvents = uiState.eventTelemetry.isWaitingForRoomEvents,
                                        onClick = { isWsStatusDialogOpen = true },
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(12.dp)
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.42f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(12.dp)
                                    ) {
                                        IconButton(
                                            onClick = onToggleCleanScreenMode,
                                            modifier = Modifier.testTag("clean_screen_exit_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Visibility,
                                                contentDescription = stringResource(R.string.cd_disable_clean_screen),
                                                tint = Color.White.copy(alpha = 0.9f),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    if (showWsDisconnectWarning) {
                                        WsDisconnectWarningBanner(
                                            health = uiState.wsHealth,
                                            onRetry = onForceReconnectWs,
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .padding(start = 12.dp, end = 12.dp, top = 66.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(StudioObsidian)
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                                    .displayCutoutPadding()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { isWebGameScreenOpen = false },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Home,
                                            contentDescription = stringResource(R.string.cd_back_to_home),
                                            tint = TikTokCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.home_nav_home),
                                            color = TikTokCyan
                                        )
                                    }
                                    IconButton(onClick = onOpenSettings) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = stringResource(R.string.cd_open_settings),
                                            tint = TextPrimary
                                        )
                                    }
                                }

                                WebGameHubPanel(
                                    uiState = uiState,
                                    onOpenUrl = onOpenWebGameUrl,
                                    onOpenRegistryModule = onOpenWebGameModule,
                                    onOpenBridgeTester = onOpenWebGameBridgeTester,
                                    onOpenSavedGame = onOpenSavedWebGame,
                                    onDeleteSavedGame = onDeleteSavedWebGame,
                                    onOpenSaveBookmarkDialog = onOpenWebGameUrlDialog,
                                    onOpenBridgeGuide = onOpenWebGameBridgeGuide,
                                    onToggleOrientation = onToggleWebGameOrientation,
                                    onToggleDesktopUa = onToggleWebGameDesktopUa,
                                    onToggleTtsGreeting = onToggleTtsGreeting,
                                    onToggleTtsGift = onToggleTtsGift,
                                    onToggleTtsChatReply = onToggleTtsChatReply,
                                    onToggleTtsReadComment = onToggleTtsReadComment,
                                    onToggleTtsCta = onToggleTtsCta,
                                    onTestCtaVoice = onTestCtaVoice,
                                    onTestAiVoice = onTestAiVoice,
                                    neuralTtsStatus = neuralTtsStatus,
                                    onToggleNeuralTts = onToggleNeuralTts,
                                    onDownloadNeuralModel = onDownloadNeuralModel,
                                    onRedownloadNeuralModel = onRedownloadNeuralModel,
                                    onCancelNeuralDownload = onCancelNeuralDownload,
                                    onDeleteNeuralModel = onDeleteNeuralModel,
                                    onRefreshApkGames = onRefreshApkGames,
                                    onLaunchApkGame = onLaunchApkGame,
                                    onToggleApkFavorite = onToggleApkFavorite,
                                    onToggleApkHidden = onToggleApkHidden,
                                    onRestoreApkHidden = onRestoreApkHidden,
                                    onAddManualApkPackage = onAddManualApkPackage,
                                    onToggleApkShowNonGames = onToggleApkShowNonGames,
                                    onToggleApkKeepForegroundTts = onToggleApkKeepForegroundTts,
                                    onToggleApkShareScreenHint = onToggleApkShareScreenHint,
                                    onStopBackgroundTts = onStopBackgroundTts,
                                    onOpenWsStatusPanel = { isWsStatusDialogOpen = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = uiState.activeGiftEvent != null,
                            enter = scaleIn(
                                initialScale = 0.85f,
                                animationSpec = spring(dampingRatio = 0.65f)
                            ) + fadeIn(tween(220)) + slideInVertically { -it / 2 },
                            exit = scaleOut(targetScale = 0.9f) + fadeOut(tween(250)) + slideOutVertically { -it / 2 },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(top = 60.dp, start = 20.dp, end = 20.dp)
                        ) {
                            uiState.activeGiftEvent?.let { gift ->
                                GiftTriggerBanner(gift = gift, display = uiState.activeGiftDisplay)
                            }
                        }
                    } else if (uiState.isCleanScreenMode) {
                        // MODE BERSIH LAYAR (Normal Portrait): hanya 1 tombol mata semi-transparan di pojok kanan atas
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.42f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .displayCutoutPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            IconButton(
                                onClick = onToggleCleanScreenMode,
                                modifier = Modifier.testTag("clean_screen_exit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = stringResource(R.string.cd_disable_clean_screen),
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    } else if (!isStudioScreenOpen) {
                        // LAYAR UTAMA PERTAMA: HOME DASHBOARD DENZ LIVE STUDIO
                        DenzHomeDashboard(
                            uiState = uiState,
                            onOpenLiveCamera = {
                                onSelectStreamMode(StreamMode.CAMERA)
                                isWebGameScreenOpen = false
                                isStudioScreenOpen = true
                            },
                            onOpenWebGame = {
                                onSelectStreamMode(StreamMode.WEB_GAME)
                                isStudioScreenOpen = false
                                isWebGameScreenOpen = true
                            },
                            onOpenOverlayGiftSheet = onOpenGiftMappingSheet,
                            onOpenAudioMixerSheet = { isAudioMixerSheetOpen = true },
                            onOpenSettingsSheet = onOpenSettings,
                            onConnectWebSocket = onConnectWebSocket,
                            onDisconnectWebSocket = onDisconnectWebSocket,
                            onLiveSettingFieldChanged = onLiveSettingFieldChanged,
                            onSimulateComment = onSimulateComment,
                            onSimulateGift = onSimulateGift,
                            onSimulateLike = onSimulateLike,
                            onSimulateJoin = onSimulateJoin,
                            onRefreshApkGames = onRefreshApkGames,
                            onLaunchApkGame = onLaunchApkGame,
                            onToggleApkFavorite = onToggleApkFavorite,
                            onToggleApkHidden = onToggleApkHidden,
                            onRestoreApkHidden = onRestoreApkHidden,
                            onAddManualApkPackage = onAddManualApkPackage,
                            onToggleApkShowNonGames = onToggleApkShowNonGames,
                            onToggleApkKeepForegroundTts = onToggleApkKeepForegroundTts,
                            onToggleApkShareScreenHint = onToggleApkShareScreenHint,
                            onStopBackgroundTts = onStopBackgroundTts
                        )

                        AnimatedVisibility(
                            visible = uiState.activeGiftEvent != null,
                            enter = scaleIn(
                                initialScale = 0.85f,
                                animationSpec = spring(dampingRatio = 0.65f)
                            ) + fadeIn(tween(220)) + slideInVertically { -it / 2 },
                            exit = scaleOut(targetScale = 0.9f) + fadeOut(tween(250)) + slideOutVertically { -it / 2 },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(top = 68.dp, start = 20.dp, end = 20.dp)
                        ) {
                            uiState.activeGiftEvent?.let { gift ->
                                GiftTriggerBanner(gift = gift, display = uiState.activeGiftDisplay)
                            }
                        }
                    } else if (uiState.streamMode == StreamMode.GAME_SCREEN) {
                        // MODE SHARE SCREEN — Tata letak Column scrollable rapi tanpa tumpang tindih
                        ShareScreenStudioLayout(
                            uiState = uiState,
                            likeEvents = likeEvents,
                            onBackToHome = { isStudioScreenOpen = false },
                            onSelectOrientation = onSelectShareScreenOrientation,
                            onSwitchCamera = onSwitchCamera,
                            onOpenSettings = onOpenSettings,
                            onToggleCleanScreenMode = onToggleCleanScreenMode,
                            onToggleStreamMode = onToggleStreamMode,
                            onToggleLive = onToggleLive,
                            onToggleTextOverlay = onToggleTextOverlay,
                            onToggleGiftOverlay = onToggleGiftOverlay,
                            onOpenCameraEffects = onOpenCameraEffects,
                            onOpenWebGame = {
                                onSelectStreamMode(StreamMode.WEB_GAME)
                                isStudioScreenOpen = false
                                isWebGameScreenOpen = true
                            },
                            onOpenGiftMappingSheet = onOpenGiftMappingSheet,
                            onSimulateComment = onSimulateComment,
                            onSimulateGift = onSimulateGift,
                            onSimulateGiftRose = onSimulateGiftRose,
                            onSimulateJoin = onSimulateJoin,
                            onSimulateLike = onSimulateLike
                        )

                        AnimatedVisibility(
                            visible = uiState.activeGiftEvent != null,
                            enter = scaleIn(
                                initialScale = 0.85f,
                                animationSpec = spring(dampingRatio = 0.65f)
                            ) + fadeIn(tween(220)) + slideInVertically { -it / 2 },
                            exit = scaleOut(targetScale = 0.9f) + fadeOut(tween(250)) + slideOutVertically { -it / 2 },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(top = 84.dp, start = 20.dp, end = 20.dp)
                        ) {
                            uiState.activeGiftEvent?.let { gift ->
                                GiftTriggerBanner(gift = gift, display = uiState.activeGiftDisplay)
                            }
                        }
                    } else {
                        // MODE STUDIO NORMAL (PORTRAIT KAMERA)
                        TopBroadcastBar(
                            uiState = uiState,
                            onSwitchCamera = onSwitchCamera,
                            onOpenSettings = onOpenSettings,
                            onToggleCleanScreenMode = onToggleCleanScreenMode,
                            onBackToHome = { isStudioScreenOpen = false },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        )

                        // Banner Animasi Gift (Tampil 4 detik saat event gift diterima)
                        AnimatedVisibility(
                            visible = uiState.activeGiftEvent != null,
                            enter = scaleIn(
                                initialScale = 0.85f,
                                animationSpec = spring(dampingRatio = 0.65f)
                            ) + fadeIn(tween(220)) + slideInVertically { -it / 2 },
                            exit = scaleOut(targetScale = 0.9f) + fadeOut(tween(250)) + slideOutVertically { -it / 2 },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(top = 84.dp, start = 20.dp, end = 20.dp)
                        ) {
                            uiState.activeGiftEvent?.let { gift ->
                                GiftTriggerBanner(gift = gift, display = uiState.activeGiftDisplay)
                            }
                        }

                        // Notifikasi Penonton Masuk + Overlay Komentar, Animasi Like & Kontrol Bawah
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            FloatingHeartsOverlay(
                                likeEvents = likeEvents,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(bottom = 136.dp, end = 4.dp)
                                    .width(110.dp)
                                    .height(220.dp)
                            )

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                JoinGreetingBanner(
                                    viewerName = uiState.activeJoinGreeting,
                                    avatarUrl = uiState.activeJoinAvatarUrl,
                                    modifier = Modifier.align(Alignment.Start)
                                )

                                TikTokCommentOverlay(
                                    comments = uiState.comments,
                                    modifier = Modifier
                                        .fillMaxWidth(0.68f)
                                        .height(220.dp)
                                )

                                BottomControlDock(
                                    uiState = uiState,
                                    onToggleLive = onToggleLive,
                                    onToggleStreamMode = onToggleStreamMode,
                                    onToggleTextOverlay = onToggleTextOverlay,
                                    onToggleGiftOverlay = onToggleGiftOverlay,
                                    onOpenCameraEffects = onOpenCameraEffects,
                                    onOpenWebGame = {
                                        onSelectStreamMode(StreamMode.WEB_GAME)
                                        isStudioScreenOpen = false
                                        isWebGameScreenOpen = true
                                    },
                                    onOpenGiftMappingSheet = onOpenGiftMappingSheet,
                                    onSimulateComment = onSimulateComment,
                                    onSimulateGift = onSimulateGift,
                                    onSimulateGiftRose = onSimulateGiftRose,
                                    onSimulateJoin = onSimulateJoin,
                                    onSimulateLike = onSimulateLike
                                )
                            }
                        }
                    }

                    // Layer Video Hantu Otomatis Full-Screen (Antrean FIFO) — dirender di atas konten studio & game
                    GiftVideoOverlay(
                        currentVideo = uiState.currentGiftVideo,
                        remainingQueueCount = uiState.giftVideoQueue.size,
                        onVideoFinished = onGiftVideoFinished
                    )
                }
            }
        }

        if (uiState.isSettingsSheetOpen) {
            StreamSettingsBottomSheet(
                uiState = uiState,
                hasOverlayPermission = hasOverlayPermission,
                onRequestOverlayPermission = onRequestOverlayPermission,
                onDismiss = onCloseSettings,
                onSave = onSaveSettings,
                onFieldChanged = onLiveSettingFieldChanged,
                onConnectWs = onConnectWebSocket,
                onDisconnectWs = onDisconnectWebSocket,
                onClearWsLogs = onClearWsLogs,
                neuralTtsStatus = neuralTtsStatus,
                onToggleNeuralTts = onToggleNeuralTts,
                onDownloadNeuralModel = onDownloadNeuralModel,
                onRedownloadNeuralModel = onRedownloadNeuralModel,
                onCancelNeuralDownload = onCancelNeuralDownload,
                onDeleteNeuralModel = onDeleteNeuralModel
            )
        }

        if (uiState.isGiftMappingSheetOpen) {
            GiftMappingSheet(
                mappings = uiState.giftVideoMappings,
                isTtsGreetingEnabled = uiState.isTtsGreetingEnabled,
                onDismiss = onCloseGiftMappingSheet,
                onAssignVideo = onAssignGiftVideo,
                onAddGiftMapping = onAddGiftMapping,
                onToggleTtsGreeting = onToggleTtsGreeting,
                onTestGiftRose = onSimulateGiftRose,
                onTestJoinViewer = onSimulateJoin
            )
        }

        if (uiState.isCameraEffectsSheetOpen) {
            CameraEffectsSheet(
                activeEffect = uiState.activeCameraEffect,
                isGameMode = uiState.streamMode == StreamMode.GAME_SCREEN,
                onSelectEffect = onSelectCameraEffect,
                onDismiss = onCloseCameraEffects
            )
        }

        if (isAudioMixerSheetOpen) {
            AudioMixerAndTtsSheet(
                initialMuted = audioMixerState.isMuted,
                initialBgmVolume = audioMixerState.bgmVolume,
                initialSfxVolume = audioMixerState.sfxVolume,
                initialTtsVolume = audioMixerState.ttsVolume,
                isTtsGreetingEnabled = uiState.isTtsGreetingEnabled,
                isTtsGiftEnabled = uiState.isTtsGiftEnabled,
                neuralTtsStatus = neuralTtsStatus,
                onDismiss = { isAudioMixerSheetOpen = false },
                onUpdateAudioMixer = onUpdateAudioMixer,
                onToggleTtsGreeting = onToggleTtsGreeting,
                onToggleTtsGift = onToggleTtsGift,
                isTtsChatReplyEnabled = uiState.isTtsChatReplyEnabled,
                onToggleTtsChatReply = onToggleTtsChatReply,
                isTtsReadCommentEnabled = uiState.isTtsReadCommentEnabled,
                onToggleTtsReadComment = onToggleTtsReadComment,
                isTtsCtaEnabled = uiState.isTtsCtaEnabled,
                onToggleTtsCta = onToggleTtsCta,
                onTestCtaVoice = onTestCtaVoice,
                onToggleNeuralTts = onToggleNeuralTts,
                onDownloadNeuralModel = onDownloadNeuralModel,
                onRedownloadNeuralModel = onRedownloadNeuralModel,
                onCancelNeuralDownload = onCancelNeuralDownload,
                onDeleteNeuralModel = onDeleteNeuralModel,
                onTestNeuralTts = onTestNeuralTts,
                onNeuralTtsVolumeChange = onNeuralTtsVolumeChange
            )
        }

        if (uiState.webGame.isUrlDialogOpen) {
            WebGameUrlDialog(
                initialUrl = uiState.webGame.activeUrl.orEmpty(),
                initialTitle = uiState.webGame.activeTitle,
                initialLandscape = uiState.webGame.orientation == com.example.model.WebGameOrientation.LANDSCAPE,
                onDismiss = onCloseWebGameUrlDialog,
                onConfirmSaveAndOpen = onSaveWebGameBookmark
            )
        }

        if (uiState.webGame.isBridgeGuideOpen) {
            WebGameBridgeGuideSheet(
                onDismiss = onCloseWebGameBridgeGuide,
                onSnippetCopied = onSnippetCopied
            )
        }

        if (isWsStatusDialogOpen) {
            WsConnectionStatusDialog(
                health = uiState.wsHealth,
                logs = uiState.wsLogs,
                telemetry = uiState.eventTelemetry,
                onResetTelemetry = onResetEventTelemetry,
                onRetry = onForceReconnectWs,
                onOpenSettings = onOpenSettings,
                onDismiss = { isWsStatusDialogOpen = false }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LandscapeStudioStatusHeader(
    uiState: LiveStudioUiState,
    onSwitchCamera: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleCleanScreenMode: () -> Unit
) {
    val isLive = uiState.streamState == StreamConnectionState.LIVE
    val isConnecting = uiState.streamState == StreamConnectionState.CONNECTING

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                color = when {
                    isLive -> LiveRed.copy(alpha = 0.92f)
                    isConnecting -> ConnectingAmber.copy(alpha = 0.9f)
                    else -> Color.Black.copy(alpha = 0.55f)
                },
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    1.dp,
                    if (isLive) Color.White.copy(alpha = 0.28f) else StudioOutline
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        tint = if (isLive) Color.White else if (isConnecting) StudioObsidian else TextSecondary,
                        modifier = Modifier.size(9.dp)
                    )
                    Text(
                        text = when (uiState.streamState) {
                            StreamConnectionState.LIVE -> stringResource(R.string.status_live)
                            StreamConnectionState.CONNECTING -> stringResource(R.string.status_connecting)
                            StreamConnectionState.ERROR -> stringResource(R.string.status_error)
                            StreamConnectionState.OFFLINE -> stringResource(R.string.status_offline)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isConnecting) StudioObsidian else Color.White
                    )
                    if (isLive) {
                        Text(
                            text = formatElapsedTime(uiState.liveElapsedSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.95f)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.58f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        when (uiState.wsStatus) {
                            WebSocketStatus.CONNECTED -> ConnectedGreen.copy(alpha = 0.65f)
                            WebSocketStatus.CONNECTING, WebSocketStatus.RECONNECTING -> ConnectingAmber.copy(alpha = 0.65f)
                            WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> LiveRed.copy(alpha = 0.55f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when (uiState.wsStatus) {
                                        WebSocketStatus.CONNECTED -> ConnectedGreen
                                        WebSocketStatus.CONNECTING, WebSocketStatus.RECONNECTING -> ConnectingAmber
                                        WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> LiveRed
                                    }
                                )
                        )
                        Text(
                            text = when (uiState.wsStatus) {
                                WebSocketStatus.CONNECTED -> stringResource(R.string.tiktok_ws_connected)
                                WebSocketStatus.CONNECTING -> stringResource(R.string.tiktok_ws_connecting)
                                WebSocketStatus.RECONNECTING -> stringResource(R.string.tiktok_ws_reconnecting)
                                WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> stringResource(R.string.tiktok_ws_disconnected)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when (uiState.wsStatus) {
                                WebSocketStatus.CONNECTED -> ConnectedGreen
                                WebSocketStatus.CONNECTING, WebSocketStatus.RECONNECTING -> ConnectingAmber
                                WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> TextPrimary
                            }
                        )
                    }
                }

                if (isLive) {
                    SmallLiveWsSettingsButton(
                        onClick = onOpenSettings,
                        testTag = "live_ws_settings_button_landscape"
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = uiState.viewerCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = TikTokRose,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = uiState.likeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onToggleCleanScreenMode,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.52f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("clean_screen_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = stringResource(R.string.cd_enable_clean_screen),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onSwitchCamera,
                    enabled = uiState.streamMode == StreamMode.CAMERA,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.52f),
                        contentColor = Color.White,
                        disabledContainerColor = Color.Black.copy(alpha = 0.25f),
                        disabledContentColor = TextSecondary.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.testTag("switch_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = stringResource(R.string.cd_switch_camera),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.52f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_open_settings),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallLiveWsSettingsButton(
    onClick: () -> Unit,
    testTag: String = "live_ws_settings_button",
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.62f),
            border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.55f)),
            modifier = Modifier.size(26.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_open_settings),
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TopBroadcastBar(
    uiState: LiveStudioUiState,
    onSwitchCamera: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleCleanScreenMode: () -> Unit = {},
    onBackToHome: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isLive = uiState.streamState == StreamConnectionState.LIVE
    val isConnecting = uiState.streamState == StreamConnectionState.CONNECTING

    val pulseTransition = rememberInfiniteTransition(label = "live_dot_pulse")
    val liveDotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_alpha"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBackToHome != null) {
            IconButton(
                onClick = onBackToHome,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.52f),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .padding(end = 6.dp)
                    .testTag("studio_back_to_home_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = stringResource(R.string.cd_back_to_home),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                // Pill Status LIVE / OFFLINE
                Surface(
                    color = when {
                        isLive -> LiveRed.copy(alpha = 0.92f)
                        isConnecting -> ConnectingAmber.copy(alpha = 0.9f)
                        else -> Color.Black.copy(alpha = 0.55f)
                    },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (isLive) Color.White.copy(alpha = 0.28f) else StudioOutline
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FiberManualRecord,
                            contentDescription = null,
                            tint = if (isLive) Color.White.copy(alpha = liveDotAlpha)
                            else if (isConnecting) StudioObsidian
                            else TextSecondary,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = when (uiState.streamState) {
                                StreamConnectionState.LIVE -> stringResource(R.string.status_live)
                                StreamConnectionState.CONNECTING -> stringResource(R.string.status_connecting)
                                StreamConnectionState.ERROR -> stringResource(R.string.status_error)
                                StreamConnectionState.OFFLINE -> stringResource(R.string.status_offline)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isConnecting) StudioObsidian else Color.White
                        )
                        if (isLive) {
                            Text(
                                text = formatElapsedTime(uiState.liveElapsedSeconds),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.95f)
                            )
                        }
                    }
                }

                // Pill Indikator Status Koneksi TikTok + tombol gir kecil saat LIVE
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            when (uiState.wsStatus) {
                                WebSocketStatus.CONNECTED -> ConnectedGreen.copy(alpha = 0.65f)
                                WebSocketStatus.CONNECTING, WebSocketStatus.RECONNECTING -> ConnectingAmber.copy(alpha = 0.65f)
                                WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> LiveRed.copy(alpha = 0.55f)
                            }
                        ),
                        modifier = Modifier.testTag("tiktok_connection_status_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (uiState.wsStatus) {
                                            WebSocketStatus.CONNECTED -> ConnectedGreen
                                            WebSocketStatus.CONNECTING, WebSocketStatus.RECONNECTING -> ConnectingAmber
                                            WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> LiveRed
                                        }
                                    )
                            )
                            Text(
                                text = when (uiState.wsStatus) {
                                    WebSocketStatus.CONNECTED -> stringResource(R.string.tiktok_ws_connected)
                                    WebSocketStatus.CONNECTING -> stringResource(R.string.tiktok_ws_connecting)
                                    WebSocketStatus.RECONNECTING -> stringResource(R.string.tiktok_ws_reconnecting)
                                    WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> stringResource(R.string.tiktok_ws_disconnected)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when (uiState.wsStatus) {
                                    WebSocketStatus.CONNECTED -> ConnectedGreen
                                    WebSocketStatus.CONNECTING, WebSocketStatus.RECONNECTING -> ConnectingAmber
                                    WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> TextPrimary
                                }
                            )
                        }
                    }

                    if (isLive) {
                        SmallLiveWsSettingsButton(
                            onClick = onOpenSettings,
                            testTag = "live_ws_settings_button"
                        )
                    }
                }
            }

            // Sub-info penonton, total like, resolusi & bitrate RTMP
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.48f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = uiState.viewerCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = TikTokRose,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = uiState.likeCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.testTag("like_counter_text")
                            )
                        }
                    }
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isLive && uiState.bitrateKbps > 0) {
                            "${uiState.resolutionLabel} • ${uiState.bitrateKbps} kbps"
                        } else {
                            "${uiState.resolutionLabel} • 30fps"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TikTokCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Tombol Mode Bersih (ikon mata), Ganti Kamera & Settings (min 48.dp touch target)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(
                onClick = onToggleCleanScreenMode,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.52f),
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("clean_screen_toggle_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = stringResource(R.string.cd_enable_clean_screen),
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onSwitchCamera,
                enabled = uiState.streamMode == StreamMode.CAMERA,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.52f),
                    contentColor = Color.White,
                    disabledContainerColor = Color.Black.copy(alpha = 0.25f),
                    disabledContentColor = TextSecondary.copy(alpha = 0.45f)
                ),
                modifier = Modifier.testTag("switch_camera_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Cameraswitch,
                    contentDescription = stringResource(R.string.cd_switch_camera),
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = onOpenSettings,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.52f),
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_open_settings),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun TikTokCommentOverlay(
    comments: List<TikTokComment>,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(comments.size, comments.lastOrNull()?.id) {
        if (comments.isNotEmpty()) {
            listState.animateScrollToItem(comments.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.22f to Color.Black,
                        1.0f to Color.Black
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    ) {
        if (comments.isEmpty()) {
            Surface(
                color = Color.Black.copy(alpha = 0.4f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.align(Alignment.BottomStart)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.empty_comments_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
                contentPadding = PaddingValues(top = 24.dp, bottom = 2.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(comments, key = { it.id }) { item ->
                    CommentCapsuleItem(item = item)
                }
            }
        }
    }
}

@Composable
private fun CommentCapsuleItem(item: TikTokComment) {
    val cleanUser = item.username.trim().removePrefix("@")
        .takeIf { it.isNotBlank() && !it.equals("Penonton", ignoreCase = true) }
        ?: item.uniqueId.trim().removePrefix("@").takeIf { it.isNotBlank() && !it.equals("Penonton", ignoreCase = true) }
        ?: "User"
    val initialChar = cleanUser.firstOrNull()?.uppercaseChar()
    val context = LocalContext.current

    val backgroundColor = when {
        item.isGift -> Color(0xFF2B1D06).copy(alpha = 0.72f)
        item.isJoin -> Color(0xFF0E2C36).copy(alpha = 0.72f)
        else -> Color.Black.copy(alpha = 0.44f)
    }

    val borderStroke = when {
        item.isGift -> BorderStroke(1.dp, GiftGold.copy(alpha = 0.65f))
        item.isJoin -> BorderStroke(0.9.dp, TikTokCyan.copy(alpha = 0.52f))
        else -> null
    }

    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(14.dp),
        border = borderStroke
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            item.isGift -> GiftAmber
                            item.isJoin -> Color(0xFF134857)
                            else -> StudioSurfaceElevated
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = when {
                            item.isGift -> GiftGold
                            item.isJoin -> TikTokCyan
                            else -> Color.White.copy(alpha = 0.25f)
                        },
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (initialChar != null && initialChar.isLetterOrDigit()) {
                    Text(
                        text = initialChar.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.isGift) StudioObsidian else TextPrimary,
                        fontSize = 10.sp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = if (item.isGift) StudioObsidian else TextPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (item.avatarUrl.isNotBlank()) {
                    val req = remember(item.avatarUrl, context) {
                        buildAvatarImageRequest(
                            context = context,
                            avatarUrl = item.avatarUrl,
                            sizePx = 72,
                            crossfade = true
                        )
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = stringResource(R.string.cd_user_avatar),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            if (item.isJoin) {
                Text(
                    text = "$cleanUser ${item.comment.ifBlank { "bergabung" }}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = Color(0xFFD9F7FA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            } else {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = cleanUser,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (item.isGift) GiftGold else CommentUsernameGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.isGift) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = stringResource(R.string.cd_gift_icon),
                                tint = GiftGold,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = item.comment,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.isGift) Color(0xFFFFF8E1) else Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun GiftTriggerBanner(
    gift: TikTokComment,
    display: com.example.overlay.ActiveGiftDisplay? = null
) {
    val context = LocalContext.current
    val tier = display?.tier ?: com.example.overlay.GiftTierEngine.tierForCoins(
        com.example.overlay.GiftTierEngine.resolveEffectiveCoins(
            giftName = gift.giftName ?: "Gift",
            rawCoinPerGift = gift.coinValue,
            comboCount = gift.repeatCount
        ).second
    )
    val comboCount = display?.comboCount ?: gift.repeatCount.coerceAtLeast(1)
    val effectiveCoins = display?.effectiveCoins ?: com.example.overlay.GiftTierEngine.resolveEffectiveCoins(
        giftName = gift.giftName ?: "Gift",
        rawCoinPerGift = gift.coinValue,
        comboCount = comboCount
    ).second
    val giftLabel = display?.giftName ?: gift.giftName ?: "Gift"
    val avatarUrl = display?.avatarUrl?.takeIf { it.isNotBlank() } ?: gift.avatarUrl
    val initialChar = gift.username.trim().removePrefix("@").firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    val (gradientColors, borderAccent) = when (tier) {
        com.example.overlay.GiftTier.LITE -> listOf(
            StudioSurfaceElevated.copy(alpha = 0.94f),
            StudioCharcoal.copy(alpha = 0.94f)
        ) to TikTokCyan
        com.example.overlay.GiftTier.GLOW -> listOf(
            StudioCharcoal.copy(alpha = 0.94f),
            TikTokCyan.copy(alpha = 0.55f)
        ) to TikTokCyan
        com.example.overlay.GiftTier.HYPE -> listOf(
            TikTokRose.copy(alpha = 0.88f),
            GiftAmber.copy(alpha = 0.82f)
        ) to GiftGold
        com.example.overlay.GiftTier.SULTAN_MYTHIC -> listOf(
            GiftAmber.copy(alpha = 0.94f),
            TikTokRose.copy(alpha = 0.94f)
        ) to GiftGold
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, borderAccent),
        shadowElevation = 8.dp,
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gift_trigger_banner")
    ) {
        Row(
            modifier = Modifier
                .background(Brush.horizontalGradient(colors = gradientColors))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Circular real profile photo with clean initial fallback
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(StudioObsidian)
                    .border(1.5.dp, borderAccent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initialChar,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1
                )
                if (avatarUrl.isNotBlank() && !avatarUrl.contains("dicebear.com", ignoreCase = true)) {
                    val req = remember(avatarUrl, context) {
                        buildAvatarImageRequest(
                            context = context,
                            avatarUrl = avatarUrl,
                            sizePx = 96,
                            crossfade = false
                        )
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = stringResource(R.string.cd_user_avatar),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "@${gift.username}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = StudioObsidian.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, borderAccent.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = tier.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = borderAccent,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${stringResource(R.string.gift_banner_subtitle)} $giftLabel • ${stringResource(R.string.gift_coins_label, effectiveCoins)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (comboCount > 1) {
                Surface(
                    color = StudioObsidian.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.5.dp, GiftGold),
                    modifier = Modifier.testTag("gift_combo_badge")
                ) {
                    Text(
                        text = "x$comboCount",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = GiftGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = stringResource(R.string.cd_gift_icon),
                    tint = borderAccent,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BottomControlDock(
    uiState: LiveStudioUiState,
    onToggleLive: () -> Unit,
    onToggleStreamMode: () -> Unit,
    onToggleTextOverlay: () -> Unit,
    onToggleGiftOverlay: () -> Unit,
    onOpenCameraEffects: () -> Unit = {},
    onOpenWebGame: () -> Unit = {},
    onOpenGiftMappingSheet: () -> Unit,
    onSimulateComment: () -> Unit,
    onSimulateGift: () -> Unit,
    onSimulateGiftRose: () -> Unit,
    onSimulateJoin: () -> Unit,
    onSimulateLike: () -> Unit
) {
    val isLive = uiState.streamState == StreamConnectionState.LIVE
    val isConnecting = uiState.streamState == StreamConnectionState.CONNECTING
    val isGameMode = uiState.streamMode == StreamMode.GAME_SCREEN

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = isGameMode,
                onClick = onToggleStreamMode,
                label = {
                    Text(
                        stringResource(
                            if (isGameMode) R.string.mode_game else R.string.mode_camera
                        )
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isGameMode) Icons.Rounded.ScreenShare else Icons.Rounded.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Black.copy(alpha = 0.55f),
                    labelColor = TextPrimary,
                    iconColor = TextSecondary,
                    selectedContainerColor = TikTokCyan.copy(alpha = 0.24f),
                    selectedLabelColor = TikTokCyan,
                    selectedLeadingIconColor = TikTokCyan
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isGameMode,
                    borderColor = StudioOutline,
                    selectedBorderColor = TikTokCyan
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("toggle_stream_mode_button")
            )

            FilterChip(
                selected = uiState.config.isTextOverlayEnabled,
                onClick = onToggleTextOverlay,
                label = { Text(stringResource(R.string.btn_overlay_text)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.TextFields,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Black.copy(alpha = 0.55f),
                    labelColor = TextPrimary,
                    iconColor = TextSecondary,
                    selectedContainerColor = TikTokCyan.copy(alpha = 0.22f),
                    selectedLabelColor = TikTokCyan,
                    selectedLeadingIconColor = TikTokCyan
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = uiState.config.isTextOverlayEnabled,
                    borderColor = StudioOutline,
                    selectedBorderColor = TikTokCyan
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("toggle_text_overlay_button")
            )

            FilterChip(
                selected = uiState.config.isGiftOverlayEnabled,
                onClick = onToggleGiftOverlay,
                label = { Text(stringResource(R.string.btn_overlay_gift)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.CardGiftcard,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Black.copy(alpha = 0.55f),
                    labelColor = TextPrimary,
                    iconColor = TextSecondary,
                    selectedContainerColor = GiftGold.copy(alpha = 0.22f),
                    selectedLabelColor = GiftGold,
                    selectedLeadingIconColor = GiftGold
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = uiState.config.isGiftOverlayEnabled,
                    borderColor = StudioOutline,
                    selectedBorderColor = GiftGold
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("toggle_gift_overlay_button")
            )

            val isEffectActive = uiState.activeCameraEffect != CameraEffect.NORMAL
            val effectShortLabel = when (uiState.activeCameraEffect) {
                CameraEffect.NORMAL -> stringResource(R.string.btn_camera_effects)
                CameraEffect.BEAUTY -> "${stringResource(R.string.btn_camera_effects)}: ${stringResource(R.string.effect_beauty_title)}"
                CameraEffect.HORROR_DARK -> "${stringResource(R.string.btn_camera_effects)}: ${stringResource(R.string.effect_horror_short)}"
                CameraEffect.SEPIA -> "${stringResource(R.string.btn_camera_effects)}: ${stringResource(R.string.effect_sepia_title)}"
                CameraEffect.BLACK_WHITE -> "${stringResource(R.string.btn_camera_effects)}: ${stringResource(R.string.effect_bw_short)}"
                CameraEffect.GLITCH_NOISE -> "${stringResource(R.string.btn_camera_effects)}: ${stringResource(R.string.effect_glitch_short)}"
            }
            FilterChip(
                selected = isEffectActive,
                onClick = onOpenCameraEffects,
                label = { Text(effectShortLabel) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = stringResource(R.string.cd_camera_effects),
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Black.copy(alpha = 0.55f),
                    labelColor = TextPrimary,
                    iconColor = TextSecondary,
                    selectedContainerColor = TikTokRose.copy(alpha = 0.24f),
                    selectedLabelColor = TikTokRose,
                    selectedLeadingIconColor = TikTokRose
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isEffectActive,
                    borderColor = StudioOutline,
                    selectedBorderColor = TikTokRose
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("open_camera_effects_button")
            )

            FilterChip(
                selected = uiState.streamMode == StreamMode.WEB_GAME,
                onClick = onOpenWebGame,
                label = { Text(stringResource(R.string.mode_web_game)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Black.copy(alpha = 0.55f),
                    labelColor = TextPrimary,
                    iconColor = TextSecondary,
                    selectedContainerColor = TikTokCyan.copy(alpha = 0.24f),
                    selectedLabelColor = TikTokCyan,
                    selectedLeadingIconColor = TikTokCyan
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = uiState.streamMode == StreamMode.WEB_GAME,
                    borderColor = StudioOutline,
                    selectedBorderColor = TikTokCyan
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("open_web_game_button")
            )

            OutlinedButton(
                onClick = onOpenGiftMappingSheet,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.52f),
                    contentColor = TikTokCyan
                ),
                border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("open_gift_video_panel_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = stringResource(R.string.cd_gift_video_panel),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.btn_gift_video_panel),
                    style = MaterialTheme.typography.labelSmall
                )
            }

            OutlinedButton(
                onClick = onSimulateComment,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.52f),
                    contentColor = TextPrimary
                ),
                border = BorderStroke(1.dp, StudioOutline),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("test_comment_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_test_comment),
                    style = MaterialTheme.typography.labelSmall
                )
            }

            OutlinedButton(
                onClick = onSimulateGift,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.52f),
                    contentColor = GiftGold
                ),
                border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("test_gift_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_test_gift),
                    style = MaterialTheme.typography.labelSmall
                )
            }

            OutlinedButton(
                onClick = onSimulateGiftRose,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.52f),
                    contentColor = TikTokRose
                ),
                border = BorderStroke(1.dp, TikTokRose.copy(alpha = 0.65f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("test_gift_rose_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_test_gift_rose),
                    style = MaterialTheme.typography.labelSmall
                )
            }

            OutlinedButton(
                onClick = onSimulateJoin,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.52f),
                    contentColor = TikTokCyan
                ),
                border = BorderStroke(1.dp, StudioOutline),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("test_join_viewer_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_test_join),
                    style = MaterialTheme.typography.labelSmall
                )
            }

            OutlinedButton(
                onClick = onSimulateLike,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.52f),
                    contentColor = TikTokRose
                ),
                border = BorderStroke(1.dp, TikTokRose.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("test_like_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_test_like),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        // Tombol utama GO LIVE / STOP LIVE
        Button(
            onClick = onToggleLive,
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isLive || isConnecting) StudioSurfaceElevated else TikTokRose,
                contentColor = Color.White
            ),
            border = if (isLive || isConnecting) BorderStroke(1.5.dp, LiveRed) else null,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("go_live_button")
        ) {
            Icon(
                imageVector = if (isLive || isConnecting) Icons.Rounded.Stop else Icons.Rounded.Videocam,
                contentDescription = null,
                tint = if (isLive || isConnecting) LiveRed else Color.White,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isLive || isConnecting) {
                    stringResource(R.string.btn_stop_live)
                } else {
                    stringResource(R.string.btn_go_live)
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun ShareScreenStudioLayout(
    uiState: LiveStudioUiState,
    likeEvents: Flow<TikTokLikeEvent>,
    onSelectOrientation: (ShareScreenOrientation) -> Unit,
    onSwitchCamera: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleCleanScreenMode: () -> Unit,
    onToggleStreamMode: () -> Unit,
    onToggleLive: () -> Unit,
    onToggleTextOverlay: () -> Unit,
    onToggleGiftOverlay: () -> Unit,
    onOpenCameraEffects: () -> Unit,
    onOpenWebGame: () -> Unit,
    onOpenGiftMappingSheet: () -> Unit,
    onSimulateComment: () -> Unit,
    onSimulateGift: () -> Unit,
    onSimulateGiftRose: () -> Unit,
    onSimulateJoin: () -> Unit,
    onSimulateLike: () -> Unit,
    onBackToHome: (() -> Unit)? = null
) {
    val isLive = uiState.streamState == StreamConnectionState.LIVE
    val isConnecting = uiState.streamState == StreamConnectionState.CONNECTING
    val selectedOrientation = uiState.shareScreenOrientation
    val orientationLabel = if (selectedOrientation.isLandscape) "Landscape 16:9" else "Portrait 9:16"
    val targetBitrateLabel = if (selectedOrientation.isLandscape) "3500 kbps" else "3000 kbps"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(StudioObsidian, StudioCharcoal, StudioObsidian)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1) Header status (OFFLINE, Terputus/Terhubung, Resolusi aktif)
                TopBroadcastBar(
                    uiState = uiState,
                    onSwitchCamera = onSwitchCamera,
                    onOpenSettings = onOpenSettings,
                    onToggleCleanScreenMode = onToggleCleanScreenMode,
                    onBackToHome = onBackToHome
                )

                // 2) Kartu status komentar & greeting penonton masuk
                JoinGreetingBanner(
                    viewerName = uiState.activeJoinGreeting,
                    avatarUrl = uiState.activeJoinAvatarUrl,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    color = StudioSurfaceElevated.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_screen_comments_card")
                ) {
                    if (uiState.comments.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.empty_comments_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    } else {
                        TikTokCommentOverlay(
                            comments = uiState.comments,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }

                // 3) Kartu "Mode Game (Share Screen)" + Pilihan Orientasi Layar
                Surface(
                    color = StudioSurfaceElevated.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.2.dp, TikTokCyan.copy(alpha = 0.50f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_screen_mode_card")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(TikTokCyan.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ScreenShare,
                                    contentDescription = null,
                                    tint = TikTokCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.mode_game),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${selectedOrientation.resolutionLabel} • 30 fps • $targetBitrateLabel ($orientationLabel)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TikTokCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.share_screen_card_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.share_orientation_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OrientationOptionCard(
                                    selected = selectedOrientation == ShareScreenOrientation.PORTRAIT,
                                    icon = Icons.Rounded.StayCurrentPortrait,
                                    label = stringResource(R.string.share_orientation_portrait),
                                    onClick = { onSelectOrientation(ShareScreenOrientation.PORTRAIT) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("orientation_portrait_button")
                                )
                                OrientationOptionCard(
                                    selected = selectedOrientation == ShareScreenOrientation.LANDSCAPE,
                                    icon = Icons.Rounded.StayCurrentLandscape,
                                    label = stringResource(R.string.share_orientation_landscape),
                                    onClick = { onSelectOrientation(ShareScreenOrientation.LANDSCAPE) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("orientation_landscape_button")
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onToggleStreamMode,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.28f),
                                contentColor = TextPrimary
                            ),
                            border = BorderStroke(1.dp, StudioOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("toggle_stream_mode_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.share_screen_switch_to_camera),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // 4) Baris tombol kontrol: Text Overlay | Gift Overlay
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ShareControlToggleButton(
                        selected = uiState.config.isTextOverlayEnabled,
                        icon = Icons.Rounded.TextFields,
                        label = stringResource(R.string.btn_overlay_text),
                        accentColor = TikTokCyan,
                        onClick = onToggleTextOverlay,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toggle_text_overlay_button")
                    )
                    ShareControlToggleButton(
                        selected = uiState.config.isGiftOverlayEnabled,
                        icon = Icons.Rounded.CardGiftcard,
                        label = stringResource(R.string.btn_overlay_gift),
                        accentColor = GiftGold,
                        onClick = onToggleGiftOverlay,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toggle_gift_overlay_button")
                    )
                }

                // 5) Baris tombol mode: Efek Kamera | Game Web
                val isEffectActive = uiState.activeCameraEffect != CameraEffect.NORMAL
                val effectShortLabel = when (uiState.activeCameraEffect) {
                    CameraEffect.NORMAL -> stringResource(R.string.btn_camera_effects)
                    CameraEffect.BEAUTY -> stringResource(R.string.effect_beauty_title)
                    CameraEffect.HORROR_DARK -> stringResource(R.string.effect_horror_short)
                    CameraEffect.SEPIA -> stringResource(R.string.effect_sepia_title)
                    CameraEffect.BLACK_WHITE -> stringResource(R.string.effect_bw_short)
                    CameraEffect.GLITCH_NOISE -> stringResource(R.string.effect_glitch_short)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ShareControlToggleButton(
                        selected = isEffectActive,
                        icon = Icons.Rounded.AutoFixHigh,
                        label = effectShortLabel,
                        accentColor = TikTokRose,
                        onClick = onOpenCameraEffects,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_camera_effects_button")
                    )
                    ShareControlToggleButton(
                        selected = uiState.streamMode == StreamMode.WEB_GAME,
                        icon = Icons.Rounded.Language,
                        label = stringResource(R.string.mode_web_game),
                        accentColor = TikTokCyan,
                        onClick = onOpenWebGame,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_web_game_button")
                    )
                }

                // 6) Grid tombol tes (2 kolom x 3 baris)
                Text(
                    text = stringResource(R.string.share_screen_test_section_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ShareTestActionButton(
                            label = stringResource(R.string.btn_gift_video_panel),
                            contentColor = TikTokCyan,
                            borderColor = TikTokCyan.copy(alpha = 0.55f),
                            leadingIcon = Icons.Rounded.Movie,
                            onClick = onOpenGiftMappingSheet,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_gift_video_panel_button")
                        )
                        ShareTestActionButton(
                            label = stringResource(R.string.btn_test_comment),
                            contentColor = TextPrimary,
                            borderColor = StudioOutline,
                            onClick = onSimulateComment,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_comment_button")
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ShareTestActionButton(
                            label = stringResource(R.string.btn_test_gift),
                            contentColor = GiftGold,
                            borderColor = GiftGold.copy(alpha = 0.55f),
                            onClick = onSimulateGift,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_gift_button")
                        )
                        ShareTestActionButton(
                            label = stringResource(R.string.btn_test_gift_rose),
                            contentColor = TikTokRose,
                            borderColor = TikTokRose.copy(alpha = 0.60f),
                            onClick = onSimulateGiftRose,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_gift_rose_button")
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ShareTestActionButton(
                            label = stringResource(R.string.btn_test_join),
                            contentColor = TikTokCyan,
                            borderColor = StudioOutline,
                            onClick = onSimulateJoin,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_join_viewer_button")
                        )
                        ShareTestActionButton(
                            label = stringResource(R.string.btn_test_like),
                            contentColor = TikTokRose,
                            borderColor = TikTokRose.copy(alpha = 0.50f),
                            onClick = onSimulateLike,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_like_button")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            // 7) Tombol besar GO LIVE / STOP LIVE tetap menempel di bawah
            Surface(
                color = StudioObsidian.copy(alpha = 0.96f),
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 1.dp, color = StudioOutline.copy(alpha = 0.6f))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Button(
                            onClick = onToggleLive,
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isLive || isConnecting) StudioSurfaceElevated else TikTokRose,
                                contentColor = Color.White
                            ),
                            border = if (isLive || isConnecting) BorderStroke(1.5.dp, LiveRed) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("go_live_button")
                        ) {
                            Icon(
                                imageVector = if (isLive || isConnecting) Icons.Rounded.Stop else Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = if (isLive || isConnecting) LiveRed else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isLive || isConnecting) {
                                    stringResource(R.string.btn_stop_live)
                                } else {
                                    stringResource(R.string.btn_go_live)
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        FloatingHeartsOverlay(
            likeEvents = likeEvents,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(bottom = 84.dp, end = 8.dp)
                .width(100.dp)
                .height(200.dp)
        )
    }
}

@Composable
private fun OrientationOptionCard(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) TikTokCyan.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.32f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) TikTokCyan else StudioOutline
        ),
        modifier = modifier.heightIn(min = 56.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) TikTokCyan else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) TikTokCyan else TextPrimary,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun ShareControlToggleButton(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accentColor.copy(alpha = 0.20f) else StudioSurfaceElevated.copy(alpha = 0.80f),
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = if (selected) accentColor else StudioOutline
        ),
        modifier = modifier.heightIn(min = 50.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = if (selected) accentColor else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ShareTestActionButton(
    label: String,
    contentColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = StudioSurfaceElevated.copy(alpha = 0.72f),
            contentColor = contentColor
        ),
        border = BorderStroke(1.dp, borderColor),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StreamSettingsBottomSheet(
    uiState: LiveStudioUiState,
    hasOverlayPermission: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Boolean, Boolean, Boolean) -> Unit,
    onFieldChanged: (LiveSettingField, String) -> Unit = { _, _ -> },
    onConnectWs: (String, String) -> Unit,
    onDisconnectWs: () -> Unit,
    onClearWsLogs: () -> Unit = {},
    neuralTtsStatus: NeuralTtsStatus = NeuralTtsStatus(),
    onToggleNeuralTts: (Boolean) -> Unit = {},
    onDownloadNeuralModel: () -> Unit = {},
    onRedownloadNeuralModel: () -> Unit = {},
    onCancelNeuralDownload: () -> Unit = {},
    onDeleteNeuralModel: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var rtmpUrl by rememberSaveable { mutableStateOf(uiState.config.rtmpUrl) }
    var streamKey by rememberSaveable { mutableStateOf(uiState.config.streamKey) }
    var wsUrl by rememberSaveable { mutableStateOf(uiState.config.wsUrl) }
    var tiktokUsername by rememberSaveable { mutableStateOf(uiState.config.tiktokUsername) }
    var overlayText by rememberSaveable { mutableStateOf(uiState.config.overlayText) }
    var showStreamKey by rememberSaveable { mutableStateOf(false) }
    var gameModeEnabled by rememberSaveable(uiState.streamMode) {
        mutableStateOf(uiState.streamMode == StreamMode.GAME_SCREEN)
    }
    var floatingInteractionEnabled by rememberSaveable(uiState.config.isFloatingInteractionEnabled) {
        mutableStateOf(uiState.config.isFloatingInteractionEnabled)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = TikTokCyan,
        unfocusedBorderColor = StudioOutline,
        focusedLabelColor = TikTokCyan,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = TikTokCyan
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioCharcoal,
        contentColor = TextPrimary,
        modifier = Modifier.testTag("settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )

            OutlinedTextField(
                value = rtmpUrl,
                onValueChange = {
                    rtmpUrl = it
                    onFieldChanged(LiveSettingField.RTMP_URL, it)
                },
                label = { Text(stringResource(R.string.label_rtmp_url)) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rtmp_url_input")
            )

            OutlinedTextField(
                value = streamKey,
                onValueChange = {
                    streamKey = it
                    onFieldChanged(LiveSettingField.STREAM_KEY, it)
                },
                label = { Text(stringResource(R.string.label_stream_key)) },
                singleLine = true,
                visualTransformation = if (showStreamKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(
                        onClick = { showStreamKey = !showStreamKey },
                        modifier = Modifier.testTag("toggle_stream_key_visibility")
                    ) {
                        Icon(
                            imageVector = if (showStreamKey) {
                                Icons.Rounded.VisibilityOff
                            } else {
                                Icons.Rounded.Visibility
                            },
                            contentDescription = stringResource(R.string.cd_toggle_stream_key),
                            tint = TextSecondary
                        )
                    }
                },
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stream_key_input")
            )

            OutlinedTextField(
                value = tiktokUsername,
                onValueChange = {
                    tiktokUsername = it
                    onFieldChanged(LiveSettingField.TIKTOK_USERNAME, it)
                },
                label = { Text(stringResource(R.string.label_tiktok_username)) },
                placeholder = { Text(stringResource(R.string.placeholder_tiktok_username)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AlternateEmail,
                        contentDescription = null,
                        tint = TikTokCyan
                    )
                },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tiktok_username_input")
            )

            OutlinedTextField(
                value = wsUrl,
                onValueChange = {
                    wsUrl = it
                    onFieldChanged(LiveSettingField.WS_URL, it)
                },
                label = { Text(stringResource(R.string.label_ws_url)) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ws_url_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onConnectWs(wsUrl, tiktokUsername) },
                    border = BorderStroke(1.dp, TikTokCyan),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TikTokCyan),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("connect_ws_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_connect_ws))
                }

                OutlinedButton(
                    onClick = onDisconnectWs,
                    border = BorderStroke(1.dp, StudioOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("disconnect_ws_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LinkOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_disconnect_ws))
                }
            }

            // Kartu Diagnosa Status & Log Koneksi WebSocket
            val wsStatusColor = when (uiState.wsStatus) {
                WebSocketStatus.DISCONNECTED -> TextSecondary
                WebSocketStatus.CONNECTING, WebSocketStatus.RECONNECTING -> ConnectingAmber
                WebSocketStatus.CONNECTED -> ConnectedGreen
                WebSocketStatus.ERROR -> LiveRed
            }
            val cleanConnectedUser = uiState.wsConnectedUsername
                .trim()
                .trimStart { it == '@' || it.isWhitespace() }
            val wsStatusLabel = when (uiState.wsStatus) {
                WebSocketStatus.DISCONNECTED -> stringResource(R.string.ws_diag_status_disconnected)
                WebSocketStatus.CONNECTING -> stringResource(R.string.ws_diag_status_connecting)
                WebSocketStatus.RECONNECTING -> stringResource(R.string.ws_diag_status_reconnecting)
                WebSocketStatus.CONNECTED -> {
                    if (cleanConnectedUser.isNotBlank()) {
                        stringResource(R.string.ws_diag_status_connected, cleanConnectedUser)
                    } else {
                        stringResource(R.string.ws_diag_status_connected_plain)
                    }
                }
                WebSocketStatus.ERROR -> stringResource(R.string.ws_diag_status_error)
            }
            val logScrollState = rememberScrollState()
            LaunchedEffect(uiState.wsLogs.size) {
                logScrollState.animateScrollTo(logScrollState.maxValue)
            }

            Surface(
                color = StudioObsidian.copy(alpha = 0.72f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, wsStatusColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ws_diagnostics_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.ws_diag_card_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onClearWsLogs,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("clear_ws_logs_button")
                        ) {
                            Text(
                                text = stringResource(R.string.ws_diag_clear_logs),
                                style = MaterialTheme.typography.labelMedium,
                                color = TikTokCyan
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(wsStatusColor)
                        )
                        Text(
                            text = wsStatusLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = wsStatusColor,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("ws_status_indicator_text")
                        )
                    }

                    HorizontalDivider(color = StudioOutline.copy(alpha = 0.5f))

                    if (uiState.wsLogs.isEmpty()) {
                        Text(
                            text = stringResource(R.string.ws_diag_empty_logs),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 148.dp)
                                .verticalScroll(logScrollState),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            uiState.wsLogs.forEach { entry ->
                                key(entry.id) {
                                    Text(
                                        text = "${entry.time} • ${entry.message}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp
                                        ),
                                        color = if (entry.isError) LiveRed else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = overlayText,
                onValueChange = {
                    overlayText = it
                    onFieldChanged(LiveSettingField.OVERLAY_TEXT, it)
                },
                label = { Text(stringResource(R.string.label_overlay_text)) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("overlay_text_input")
            )

            // Bagian Pengaturan Berbagi Layar (Mode Game)
            Surface(
                color = StudioSurfaceElevated.copy(alpha = 0.72f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_game_mode_section")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenShare,
                            contentDescription = null,
                            tint = TikTokCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_game_mode_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))

                    // 1. Switch Mode Berbagi Layar (Live Game Portrait)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.label_switch_screen_share_mode),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(R.string.label_switch_screen_share_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = gameModeEnabled,
                            onCheckedChange = { gameModeEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioObsidian,
                                checkedTrackColor = TikTokCyan,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = StudioObsidian
                            ),
                            modifier = Modifier.testTag("settings_game_mode_switch")
                        )
                    }

                    // 2. Tombol Berikan Izin Overlay + Indikator Status Aktif / Belum Aktif
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Status Izin Overlay",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            Surface(
                                color = if (hasOverlayPermission) {
                                    ConnectedGreen.copy(alpha = 0.18f)
                                } else {
                                    ConnectingAmber.copy(alpha = 0.18f)
                                },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    if (hasOverlayPermission) ConnectedGreen else ConnectingAmber
                                ),
                                modifier = Modifier.testTag("overlay_permission_status_badge")
                            ) {
                                Text(
                                    text = stringResource(
                                        if (hasOverlayPermission) R.string.overlay_status_active
                                        else R.string.overlay_status_inactive
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (hasOverlayPermission) ConnectedGreen else ConnectingAmber,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onRequestOverlayPermission,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (hasOverlayPermission) ConnectedGreen.copy(alpha = 0.65f) else TikTokCyan
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (hasOverlayPermission) ConnectedGreen else TikTokCyan
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("grant_overlay_permission_button")
                        ) {
                            Text(
                                text = stringResource(R.string.btn_grant_overlay_permission),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // 3. Switch Tampilkan Komentar & Animasi Like/Gift Mengambang
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.label_switch_floating_interaction),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(R.string.label_switch_floating_interaction_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = floatingInteractionEnabled,
                            onCheckedChange = { floatingInteractionEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioObsidian,
                                checkedTrackColor = TikTokRose,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = StudioObsidian
                            ),
                            modifier = Modifier.testTag("settings_floating_overlay_switch")
                        )
                    }
                }
            }

            NeuralTtsSettingsCard(
                neuralTtsStatus = neuralTtsStatus,
                onToggleNeuralTts = onToggleNeuralTts,
                onDownloadNeuralModel = onDownloadNeuralModel,
                onRedownloadNeuralModel = onRedownloadNeuralModel,
                onCancelNeuralDownload = onCancelNeuralDownload,
                onDeleteNeuralModel = onDeleteNeuralModel,
                modifier = Modifier.testTag("stream_settings_neural_tts_card")
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    onSave(
                        rtmpUrl,
                        streamKey,
                        wsUrl,
                        tiktokUsername,
                        overlayText,
                        true,
                        gameModeEnabled,
                        floatingInteractionEnabled
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ConnectedGreen,
                    contentColor = StudioCharcoal
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.btn_save_settings),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private data class FloatingHeartItem(
    val id: String = UUID.randomUUID().toString(),
    val color: Color,
    val startXOffsetDp: Float,
    val swayXDeltaDp: Float,
    val sizeDp: Float
)

@Composable
private fun FloatingHeartsOverlay(
    likeEvents: Flow<TikTokLikeEvent>,
    modifier: Modifier = Modifier
) {
    val hearts = remember { mutableStateListOf<FloatingHeartItem>() }
    val palette = remember { listOf(TikTokRose, TikTokCyan, GiftGold) }

    LaunchedEffect(likeEvents) {
        likeEvents.collect { event ->
            val burst = event.count.coerceIn(1, 5)
            repeat(burst) { idx ->
                launch {
                    delay(idx * 90L)
                    hearts += FloatingHeartItem(
                        color = palette.random(),
                        startXOffsetDp = (-36..8).random().toFloat(),
                        swayXDeltaDp = (-18..18).random().toFloat(),
                        sizeDp = (20..28).random().toFloat()
                    )
                }
            }
        }
    }

    Box(modifier = modifier) {
        hearts.forEach { heart ->
            key(heart.id) {
                SingleFloatingHeart(
                    heart = heart,
                    onFinished = { hearts.removeAll { it.id == heart.id } },
                    modifier = Modifier.align(Alignment.BottomEnd)
                )
            }
        }
    }
}

@Composable
private fun SingleFloatingHeart(
    heart: FloatingHeartItem,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(heart.id) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1350)
        )
        onFinished()
    }
    val density = LocalDensity.current
    val yPx = with(density) { (-200f * progress.value).dp.toPx() }
    val xPx = with(density) { (heart.startXOffsetDp + heart.swayXDeltaDp * progress.value).dp.toPx() }
    val alpha = (1f - progress.value).coerceIn(0f, 1f)

    Icon(
        imageVector = Icons.Rounded.Favorite,
        contentDescription = null,
        tint = heart.color,
        modifier = modifier
            .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
            .graphicsLayer { this.alpha = alpha }
            .size(heart.sizeDp.dp)
    )
}

@Composable
private fun PermissionPromptContent(
    onRequestPermissions: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = StudioCharcoal,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, StudioOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(TikTokRose.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = TikTokRose,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.permission_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )

                Text(
                    text = stringResource(R.string.permission_desc),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )

                Button(
                    onClick = onRequestPermissions,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TikTokRose,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("grant_permissions_button")
                ) {
                    Text(
                        text = stringResource(R.string.btn_grant_permissions),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private fun formatElapsedTime(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
