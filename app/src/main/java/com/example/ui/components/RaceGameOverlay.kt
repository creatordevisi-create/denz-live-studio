package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CommentsDisabled
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.game.ActiveExplosionEffect
import com.example.game.ActiveRocketProjectile
import com.example.game.ActiveSabotageEffect
import com.example.game.RACE_ROCKET_FLIGHT_SECONDS
import com.example.game.RACE_TOP_RENDER_LIMIT
import com.example.game.RACE_TOTAL_LAPS
import com.example.game.RACE_TRACK_METERS
import com.example.game.RaceGameUiState
import com.example.game.RaceLeaderboardEntry
import com.example.game.RaceParticipant
import com.example.game.RaceRegistrationMode
import com.example.game.RaceRoundPhase
import com.example.game.RaceStatus
import com.example.game.RunnerEffectPopupKind
import com.example.game.SabotageEffectKind
import com.example.game.TrackObstacle
import com.example.game.TrackObstacleKind
import com.example.game.TrailingDotSample
import com.example.game.computeCurrentLap
import com.example.game.computeLapFraction
import com.example.game.computeOvalTrackPoint
import com.example.model.TikTokComment
import com.example.model.WebSocketStatus
import com.example.voice.VoiceRoomUiState
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.LiveRed
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.TikTokRose
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val ScoreboardFrameDark = Color(0xFF283742)
private val ScoreboardFrameBorder = Color(0xFF172128)
private val ScoreboardScreenBg = Color(0xFF3E4F5A)
private val ScoreboardEarGold = Color(0xFFE0B44E)
private val TrackClayTop = Color(0xFFE97954)
private val TrackClayBottom = Color(0xFFD65A3C)
private val GrassTop = Color(0xFF79C656)
private val GrassBottom = Color(0xFF59A23E)
private val LoveOrangeColor = Color(0xFFFF8C32)
private val ControlPanelBg = Color(0xFF475C6B)
private val ControlBtnBg = Color(0xFF2C3E4A)

private const val AUTO_CAMERA_LEADER_HOLD_MS = 30_000L
private const val AUTO_CAMERA_MID_PACK_HOLD_MS = 6_000L
private const val AUTO_CAMERA_MIN_ACTIVE_RUNNERS = 4
private const val AUTO_CAMERA_SPRINT_LOCK_METERS = 200
private const val AUTO_CAMERA_SPRINT_LOCK_SECONDS = 15
private const val AUTO_CAMERA_PAN_DURATION_MS = 1000
private const val AUTO_CAMERA_CLUSTER_WINDOW = 0.06f

@Composable
fun RaceGameOverlay(
    state: RaceGameUiState,
    onStartRace: () -> Unit,
    onResetRace: () -> Unit,
    onStartNewRound: () -> Unit,
    onOpenSettings: () -> Unit,
    onHideGame: () -> Unit,
    onToggleTestPanel: () -> Unit = {},
    onToggleLeaderboardTicker: () -> Unit = {},
    onToggleCommentsPanel: () -> Unit = {},
    onToggleAutoTapTest: () -> Unit = {},
    onToggleSoundMute: () -> Unit = {},
    onToggleRegistrationMode: () -> Unit = {},
    onSimulateFollowOnly: () -> Unit = {},
    onSimulateRunnerJoin: () -> Unit = {},
    onSimulateTapLike: () -> Unit = {},
    onTapTrackLeader: () -> Unit = {},
    onSimulateBoost1: () -> Unit = {},
    onSimulateBoost2: () -> Unit = {},
    onSimulateRocket: () -> Unit = {},
    onSimulateFinish: () -> Unit = {},
    comments: List<TikTokComment> = emptyList(),
    wsStatus: WebSocketStatus = WebSocketStatus.DISCONNECTED,
    wsRawMessageCount: Int = 0,
    wsParsedEventCount: Int = 0,
    wsChatMessageCount: Int = 0,
    wsLastEventLabel: String = "",
    isCleanScreenMode: Boolean = false,
    onToggleCleanScreenMode: () -> Unit = {},
    isTtsGreetingEnabled: Boolean = true,
    onToggleTtsGreeting: (Boolean) -> Unit = {},
    voiceRoomState: VoiceRoomUiState = VoiceRoomUiState(),
    onToggleVoiceRoomOpen: (Boolean) -> Unit = {},
    onToggleMuteVoiceSpeaker: (String) -> Unit = {},
    onKickVoiceSpeaker: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showVoiceRoomPopup by remember { mutableStateOf(false) }
    val isRunning = state.status == RaceStatus.RUNNING
    val isCountdown = state.status == RaceStatus.COUNTDOWN
    val isFinished = state.status == RaceStatus.FINISHED

    // Beri jeda singkat (~1.15 detik) saat Final (Ronde 3) finis sebelum Podium Akhir muncul
    var showWinnerPodium by remember { mutableStateOf(false) }
    val isFinalPodiumPhase = isFinished && state.roundPhase == RaceRoundPhase.FINAL_PODIUM
    val isRoundResultPhase = isFinished && state.roundPhase == RaceRoundPhase.ROUND_RESULT
    LaunchedEffect(isFinalPodiumPhase) {
        if (isFinalPodiumPhase) {
            showWinnerPodium = false
            delay(1150L)
            showWinnerPodium = true
        } else {
            showWinnerPodium = false
        }
    }

    // Screen shake ~0,42 detik tepat saat bom roket / bom komentar meledak mengenai lintasan
    val shakeAnim = remember { Animatable(0f) }
    LaunchedEffect(state.screenShakeTrigger) {
        if (state.screenShakeTrigger <= 0L) return@LaunchedEffect
        val offsets = listOf(1f, -0.92f, 0.80f, -0.68f, 0.52f, -0.38f, 0.22f, -0.10f, 0f)
        for (target in offsets) {
            shakeAnim.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = 46, easing = LinearEasing)
            )
        }
    }

    val totalLaps = state.settings.totalLaps.coerceAtLeast(1)
    val leaderProgressForHeader = if (state.status == RaceStatus.LOBBY) {
        0f
    } else {
        state.participants.maxOfOrNull { it.progress }
            ?: state.top10Participants.firstOrNull()?.progress
            ?: 0f
    }
    val leaderMetersForHeader = (leaderProgressForHeader.coerceIn(0f, 1f) * RACE_TRACK_METERS).roundToInt()

    val isCommentsVisible = !isCleanScreenMode && state.settings.showCommentsPanel
    val showSideTicker = state.settings.showLeaderboardTicker && !isCleanScreenMode

    // Kamera Dinamis Otomatis: default kunci #1, pindah ke Rombongan Tengah tiap 30d selama 6d jika peserta aktif >= 4 & bukan Sprint Akhir
    val activeRunnerCount = remember(state.participants) {
        state.participants.count { !it.isFinished }
    }
    val isSprintFinalLocked = state.isSprintModeActive ||
        state.remainingSeconds <= AUTO_CAMERA_SPRINT_LOCK_SECONDS ||
        leaderMetersForHeader >= (RACE_TRACK_METERS - AUTO_CAMERA_SPRINT_LOCK_METERS)
    val hasEnoughForAutoCamera = activeRunnerCount >= AUTO_CAMERA_MIN_ACTIVE_RUNNERS
    var isShowingMidPackCamera by remember { mutableStateOf(false) }
    LaunchedEffect(isRunning, hasEnoughForAutoCamera, isSprintFinalLocked) {
        if (!isRunning || !hasEnoughForAutoCamera || isSprintFinalLocked) {
            isShowingMidPackCamera = false
            return@LaunchedEffect
        }
        while (true) {
            isShowingMidPackCamera = false
            delay(AUTO_CAMERA_LEADER_HOLD_MS)
            isShowingMidPackCamera = true
            delay(AUTO_CAMERA_MID_PACK_HOLD_MS)
        }
    }
    val isMidPackTargetActive = isRunning && hasEnoughForAutoCamera && !isSprintFinalLocked && isShowingMidPackCamera
    val cameraFocusBlend by animateFloatAsState(
        targetValue = if (isMidPackTargetActive) 1f else 0f,
        animationSpec = tween(
            durationMillis = AUTO_CAMERA_PAN_DURATION_MS,
            easing = FastOutSlowInEasing
        ),
        label = "race_auto_camera_blend"
    )

    // Full-screen Sport Broadcast Pro Night Stadium dengan semua panel melayang di atasnya
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BroadcastBgNight)
            .graphicsLayer {
                translationX = shakeAnim.value * 12f
                translationY = shakeAnim.value * 7f
            }
            .testTag("race_game_overlay")
    ) {
        // 1. Latar Penuh Panorama Stadion Malam + Lintasan + Pelari ber-avatar bulat asli + VFX Bom/Petir/Roket
        RaceTrackStadiumBoard(
            allParticipants = state.participants,
            top10Participants = state.top10Participants,
            leaderboardSnapshot = state.leaderboardSnapshot,
            waitingQueue = state.waitingQueue,
            tribuneSpectators = state.tribuneSpectators,
            totalParticipantCount = state.participants.size,
            trailingDotSamples = state.trailingDotSamples,
            trailingRunnerCount = state.trailingRunnerCount,
            rockets = state.activeRockets,
            explosions = state.activeExplosions,
            sabotages = state.activeSabotages,
            trackObstacles = state.trackObstacles,
            rocketCameraHoldSeconds = state.rocketCameraHoldSeconds,
            currentRound = state.currentRound,
            status = state.status,
            isPodiumVisible = showWinnerPodium || isRoundResultPhase,
            totalLaps = totalLaps,
            registrationMode = state.settings.registrationMode,
            entryGiftName = state.settings.entryGiftName,
            followedCount = state.followedUsers.size,
            isCommentsPanelVisible = isCommentsVisible,
            cameraFocusBlend = cameraFocusBlend,
            onTapTrackLeader = onTapTrackLeader,
            modifier = Modifier.fillMaxSize()
        )

        // 2. Bar Header Atas Melayang (Kiri: LIVE Ronde + Balap Lari, Tengah: Mulai | 05:00 | Reset, Kanan: WS + TTS + Mic + Clean Mode)
        RaceScoreboardHeader(
            remainingSeconds = state.remainingSeconds,
            participantCount = state.participants.size,
            maxParticipantsPerRound = state.settings.maxParticipantsPerRound,
            queueCount = state.waitingQueue.size + state.tribuneSpectators.size,
            leaderMeters = leaderMetersForHeader,
            totalMeters = RACE_TRACK_METERS,
            currentRound = state.currentRound,
            roundPhase = state.roundPhase,
            status = state.status,
            wsStatus = wsStatus,
            isCleanScreenMode = isCleanScreenMode,
            isTestPanelOpen = state.isTestPanelOpen,
            isLeaderboardTickerVisible = state.settings.showLeaderboardTicker,
            isCommentsPanelVisible = state.settings.showCommentsPanel,
            isSoundMuted = state.settings.isSoundMuted,
            isTtsGreetingEnabled = isTtsGreetingEnabled,
            voiceRoomState = voiceRoomState,
            onOpenVoiceRoom = { showVoiceRoomPopup = true },
            onStartRace = onStartRace,
            onStartNewRound = onStartNewRound,
            onResetRace = onResetRace,
            onOpenSettings = onOpenSettings,
            onToggleCleanScreenMode = onToggleCleanScreenMode,
            onToggleCommentsPanel = onToggleCommentsPanel,
            onToggleSoundMute = onToggleSoundMute,
            onToggleTtsGreeting = { onToggleTtsGreeting(!isTtsGreetingEnabled) },
            onToggleTestPanel = onToggleTestPanel,
            onToggleLeaderboardTicker = onToggleLeaderboardTicker,
            onHideGame = onHideGame,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )

        // 3. Banner Breaking Overtake / Sprint Akhir 2x / Roket / Boom / Notifikasi Event di tengah atas lintasan
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(
                    top = 64.dp,
                    start = if (showSideTicker) 160.dp else 16.dp,
                    end = if (isCommentsVisible) 168.dp else 16.dp
                )
        ) {
            AnimatedVisibility(
                visible = !state.breakingBannerText.isNullOrBlank() && !isFinished,
                enter = fadeIn(tween(160)) + slideInVertically { -it / 2 },
                exit = fadeOut(tween(180)) + slideOutVertically { -it / 2 }
            ) {
                state.breakingBannerText?.let { breakingText ->
                    BroadcastBreakingBanner(text = breakingText)
                }
            }

            AnimatedVisibility(
                visible = state.isSprintModeActive && state.breakingBannerText.isNullOrBlank() && isRunning,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(180))
            ) {
                val sprintPulse = rememberInfiniteTransition(label = "sprint_blink")
                val pulseAlpha by sprintPulse.animateFloat(
                    initialValue = 0.72f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 420, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "sprint_alpha"
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = BroadcastRedAccent.copy(alpha = 0.92f),
                    border = BorderStroke(1.4.dp, BroadcastGoldAccent),
                    modifier = Modifier
                        .graphicsLayer { alpha = pulseAlpha }
                        .testTag("race_sprint_akhir_banner")
                ) {
                    Text(
                        text = "⚡ SPRINT AKHIR (2x BOOST!) ⚡",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp,
                        color = Color(0xFFFFF8E1),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = !state.noticeMessage.isNullOrBlank() && state.breakingBannerText.isNullOrBlank() && !state.isSprintModeActive,
                enter = fadeIn(tween(160)) + slideInVertically { -it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically { -it / 2 }
            ) {
                state.noticeMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = BroadcastPanelDark.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, BroadcastGoldAccent.copy(alpha = 0.85f)),
                        modifier = Modifier.testTag("race_notice_banner")
                    ) {
                        Text(
                            text = msg,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFF3C4),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            val activeRocket = state.activeRockets.lastOrNull()
            AnimatedVisibility(
                visible = activeRocket != null && !isFinished,
                enter = scaleIn(initialScale = 0.8f) + fadeIn(tween(150)),
                exit = scaleOut(targetScale = 0.85f) + fadeOut(tween(180))
            ) {
                activeRocket?.let { rocket ->
                    val secsLeft = ceil(
                        (1f - rocket.flightProgress.coerceIn(0f, 1f)) * RACE_ROCKET_FLIGHT_SECONDS
                    ).toInt().coerceIn(1, 10)
                    val isUrgent = secsLeft <= 3
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isUrgent) BroadcastRedAccent.copy(alpha = 0.94f) else Color(0xFFBF360C).copy(alpha = 0.92f),
                        border = BorderStroke(1.5.dp, if (isUrgent) Color(0xFFFFEA00) else Color(0xFFFFB74D)),
                        modifier = Modifier.testTag("race_rocket_countdown_banner")
                    ) {
                        Text(
                            text = "🚀 ROKET MELUNCUR! ${secsLeft}s...",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFFFDE7),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !state.rocketBoomBanner.isNullOrBlank() && !isFinished,
                enter = scaleIn(initialScale = 0.6f) + fadeIn(tween(120)),
                exit = scaleOut(targetScale = 0.85f) + fadeOut(tween(220))
            ) {
                state.rocketBoomBanner?.let { boomText ->
                    RaceBoomPopupBanner(text = boomText)
                }
            }
        }

        // 4. Panel Kiri Melayang: KLASEMEN LIVE (~20% lebar layar)
        if (showSideTicker) {
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxSize()
                    .padding(top = 66.dp, bottom = 32.dp, start = 8.dp)
            ) {
                val leftPanelW = (maxWidth * 0.21f).coerceIn(146.dp, 206.dp)
                RaceLeaderboardTicker(
                    entries = state.leaderboardSnapshot,
                    modifier = Modifier
                        .width(leftPanelW)
                        .fillMaxHeight()
                )
            }
        }

        // 5. Panel Kanan Melayang: KOMENTAR LIVE (~21% lebar layar, bisa disembunyikan untuk Mode Hanya Klasemen)
        AnimatedVisibility(
            visible = isCommentsVisible,
            enter = fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 2 },
            exit = fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { it / 2 },
            modifier = Modifier.fillMaxSize()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 66.dp, bottom = 32.dp, end = 8.dp)
            ) {
                val rightPanelW = (maxWidth * 0.22f).coerceIn(150.dp, 218.dp)
                RaceLiveCommentsPanel(
                    comments = comments,
                    wsStatus = wsStatus,
                    wsRawMessageCount = wsRawMessageCount,
                    wsParsedEventCount = wsParsedEventCount,
                    wsChatMessageCount = wsChatMessageCount,
                    wsLastEventLabel = wsLastEventLabel,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(rightPanelW)
                        .fillMaxHeight()
                )
            }
        }

        // 5b. Indikator Kamera Dinamis Otomatis di pojok kiri atas arena lintasan
        if (!isCleanScreenMode && !showWinnerPodium && !isRoundResultPhase) {
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
            ) {
                val leftPanelW = (maxWidth * 0.21f).coerceIn(146.dp, 206.dp)
                val pillStartPad = if (showSideTicker) leftPanelW + 14.dp else 10.dp
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = BroadcastPanelDark.copy(alpha = 0.78f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isMidPackTargetActive) {
                            TikTokCyan.copy(alpha = 0.85f)
                        } else {
                            BroadcastGoldAccent.copy(alpha = 0.80f)
                        }
                    ),
                    modifier = Modifier
                        .padding(top = 92.dp, start = pillStartPad)
                        .testTag("race_camera_mode_pill")
                ) {
                    Text(
                        text = stringResource(
                            if (isMidPackTargetActive) R.string.race_camera_mid_pack else R.string.race_camera_leader
                        ),
                        fontSize = 7.8.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isMidPackTargetActive) Color(0xFFB2F5EA) else Color(0xFFFFF3C4),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // 5c. Indikator mini pojok arena saat penonton berbicara di Ruang Suara
        if (!showWinnerPodium && !isRoundResultPhase) {
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(bottom = 34.dp)
            ) {
                val leftPanelW = (maxWidth * 0.21f).coerceIn(146.dp, 206.dp)
                val pillStartPad = if (showSideTicker) leftPanelW + 14.dp else 10.dp
                VoiceSpeakingIndicatorPill(
                    activeSpeakerName = voiceRoomState.activeSpeakerName,
                    modifier = Modifier.padding(start = pillStartPad)
                )
            }
        }

        // 6. Countdown besar 3 - 2 - 1 - MULAI! di tengah arena
        if (isCountdown && !state.countdownLabel.isNullOrBlank()) {
            RaceCountdownBanner(
                label = state.countdownLabel,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 7. Panel Tes / Simulasi melayang (hanya bila Host membukanya lewat ikon Lab)
        if (!isCleanScreenMode && state.isTestPanelOpen) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 34.dp, start = 166.dp, end = 176.dp)
                    .fillMaxWidth()
            ) {
                RaceTestPanel(
                    entryGiftName = state.settings.entryGiftName,
                    boost1GiftName = state.settings.boost1GiftName,
                    boost2GiftName = state.settings.boost2GiftName,
                    isAutoTapEnabled = state.isAutoTapTestEnabled,
                    onToggleAutoTap = onToggleAutoTapTest,
                    onSimulateFollowOnly = onSimulateFollowOnly,
                    onSimulateFollowAndEntry = onSimulateRunnerJoin,
                    onSimulateTapLike = onSimulateTapLike,
                    onSimulateBoost1 = onSimulateBoost1,
                    onSimulateBoost2 = onSimulateBoost2,
                    onSimulateRocket = onSimulateRocket,
                    onSimulateFinish = onSimulateFinish,
                    onClose = onToggleTestPanel
                )
            }
        }

        // 8. Footer Ticker Bawah (ramping & tidak terpotong)
        RaceGuideMarqueeBar(
            registrationMode = state.settings.registrationMode,
            entryGiftName = state.settings.entryGiftName,
            boost1GiftName = state.settings.boost1GiftName,
            boost2GiftName = state.settings.boost2GiftName,
            rocketGiftName = state.settings.rocketGiftName,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp, start = 12.dp, end = 12.dp)
        )

        // 9. Banner jeda transisi antar-ronde (R1->R2 & R2->R3)
        AnimatedVisibility(
            visible = isRoundResultPhase && !state.roundResultBannerTitle.isNullOrBlank(),
            enter = fadeIn(tween(220)) + scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            RaceRoundTransitionOverlay(
                completedRound = state.currentRound,
                bannerTitle = state.roundResultBannerTitle.orEmpty(),
                bannerSubtitle = state.roundResultBannerSubtitle.orEmpty(),
                qualifiers = state.roundResultQualifiers,
                countdownSeconds = state.roundResultCountdownSec,
                onContinueNow = onStartNewRound,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 10. Overlay Podium Perayaan Pemenang Akhir (#1, #2, #3) setelah Ronde 3 Final selesai
        AnimatedVisibility(
            visible = isFinalPodiumPhase && showWinnerPodium,
            enter = fadeIn(tween(280)) + scaleIn(
                initialScale = 0.94f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            RaceWinnerOverlay(
                roundNumber = state.roundNumber,
                results = state.results,
                waitingQueueCount = state.waitingQueue.size + state.tribuneSpectators.size,
                onStartNewRound = onStartNewRound,
                onReset = onResetRace,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 11. Popup mini kontrol Host Ruang Suara Penonton (Mute / Unmute / Kick + Buka / Tutup)
        if (showVoiceRoomPopup) {
            VoiceRoomHostPopup(
                voiceState = voiceRoomState,
                onDismiss = { showVoiceRoomPopup = false },
                onToggleRoomOpen = onToggleVoiceRoomOpen,
                onToggleMuteSpeaker = onToggleMuteVoiceSpeaker,
                onKickSpeaker = onKickVoiceSpeaker
            )
        }
    }
}

@Composable
private fun RaceScoreboardHeader(
    remainingSeconds: Int,
    participantCount: Int,
    maxParticipantsPerRound: Int,
    queueCount: Int,
    leaderMeters: Int,
    totalMeters: Int,
    currentRound: Int,
    roundPhase: RaceRoundPhase,
    status: RaceStatus,
    wsStatus: WebSocketStatus,
    isCleanScreenMode: Boolean,
    isTestPanelOpen: Boolean,
    isLeaderboardTickerVisible: Boolean,
    isCommentsPanelVisible: Boolean,
    isSoundMuted: Boolean,
    isTtsGreetingEnabled: Boolean,
    voiceRoomState: VoiceRoomUiState,
    onOpenVoiceRoom: () -> Unit,
    onStartRace: () -> Unit,
    onStartNewRound: () -> Unit,
    onResetRace: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleCleanScreenMode: () -> Unit,
    onToggleCommentsPanel: () -> Unit,
    onToggleSoundMute: () -> Unit,
    onToggleTtsGreeting: () -> Unit,
    onToggleTestPanel: () -> Unit,
    onToggleLeaderboardTicker: () -> Unit,
    onHideGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "race_live_pulse")
    val liveAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(720), RepeatMode.Reverse),
        label = "race_live_dot_alpha"
    )
    val safeRound = currentRound.coerceIn(1, 3)
    val isRunning = status == RaceStatus.RUNNING
    val isCountdown = status == RaceStatus.COUNTDOWN
    val isFinished = status == RaceStatus.FINISHED
    val progressFrac = (leaderMeters.toFloat() / totalMeters.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    val wsColor = when (wsStatus) {
        WebSocketStatus.CONNECTED -> ConnectedGreen
        WebSocketStatus.CONNECTING, WebSocketStatus.RECONNECTING -> ConnectingAmber
        WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> BroadcastRedAccent
    }
    val wsLabel = when (wsStatus) {
        WebSocketStatus.CONNECTED -> "WS: Terhubung"
        WebSocketStatus.CONNECTING -> "WS: Menghubungkan"
        WebSocketStatus.RECONNECTING -> "Menyambung ulang..."
        WebSocketStatus.ERROR -> "WS: Terputus"
        WebSocketStatus.DISCONNECTED -> "WS: Terputus"
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // KIRI: Panel gelap beraksen merah-emas — ● LIVE • RONDE X/3 + BALAP LARI LIVE + Peserta/Antrean
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = BroadcastPanelDark.copy(alpha = 0.88f),
            border = BorderStroke(
                1.2.dp,
                Brush.horizontalGradient(listOf(BroadcastRedAccent, BroadcastGoldAccent))
            ),
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(1.5.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = BroadcastRedAccent,
                    modifier = Modifier.testTag("race_round_indicator_badge")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (isRunning) liveAlpha else 0.9f))
                        )
                        Text(
                            text = "LIVE • RONDE $safeRound/3",
                            fontSize = 7.6.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = BroadcastGoldAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "BALAP LARI LIVE",
                        fontSize = 11.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.4.sp,
                        color = Color.White,
                        maxLines = 1
                    )
                }
                Text(
                    text = if (maxParticipantsPerRound > 0) {
                        "Peserta: $participantCount/$maxParticipantsPerRound | Antrean: $queueCount"
                    } else {
                        "Peserta: $participantCount | Antrean: $queueCount"
                    },
                    fontSize = 7.4.sp,
                    lineHeight = 9.sp,
                    letterSpacing = 0.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(end = 2.dp)
                )
            }
        }

        // TENGAH: Modul Papan Skor Kompak — [▶ Mulai] [05:00] [↻ Reset] + progress bar & 0m / 2000m 🏁
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = BroadcastPanelDark.copy(alpha = 0.90f),
            border = BorderStroke(1.2.dp, Color(0xFF3A4A63)),
            shadowElevation = 8.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Tombol hijau Mulai
                    Button(
                        onClick = if (isFinished) onStartNewRound else onStartRace,
                        enabled = !isRunning && !isCountdown,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF16A34A),
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFF16A34A).copy(alpha = 0.38f),
                            disabledContentColor = Color.White.copy(alpha = 0.9f)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier
                            .heightIn(min = 30.dp)
                            .testTag("race_start_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = when {
                                isFinished && roundPhase == RaceRoundPhase.ROUND_RESULT ->
                                    "R${(safeRound + 1).coerceAtMost(3)}"
                                isFinished -> "R1"
                                isCountdown -> "Siap"
                                isRunning -> "Jalan"
                                else -> "Mulai"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }

                    // Kotak Timer LED Digital putih tajam
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0xFF0A0F18))
                            .border(1.2.dp, Color(0xFF475569), RoundedCornerShape(7.dp))
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = formatRaceTimer(remainingSeconds),
                            fontSize = 19.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.6.sp,
                            color = if (remainingSeconds <= 30 && isRunning) Color(0xFFFF6B6B) else Color.White,
                            modifier = Modifier.testTag("race_countdown_timer")
                        )
                    }

                    // Tombol biru/slate Reset
                    OutlinedButton(
                        onClick = onResetRace,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF233247),
                            contentColor = Color.White
                        ),
                        border = BorderStroke(1.dp, Color(0xFF4B6282)),
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 2.dp),
                        modifier = Modifier
                            .heightIn(min = 30.dp)
                            .testTag("race_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.race_btn_reset),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "Reset",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                // Slim progress track + teks jarak "0m / 2000m 🏁"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.width(210.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF263244))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progressFrac.coerceAtLeast(0.02f))
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(BroadcastRedAccent, BroadcastGoldAccent)
                                    )
                                )
                        )
                    }
                    Text(
                        text = "${leaderMeters}m / ${totalMeters}m 🏁",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE2E8F0),
                        maxLines = 1,
                        modifier = Modifier.testTag("race_lap_badge")
                    )
                }
            }
        }

        // KANAN: Panel pill ramping — ● WS: Terhubung | TTS | Mic | Clean Mode (plus Settings/Close saat tidak Clean Mode)
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = BroadcastPanelDark.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            shadowElevation = 6.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 10.dp, end = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .testTag("race_ws_event_counter")
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(wsColor)
                    )
                    Text(
                        text = wsLabel,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(Color.White.copy(alpha = 0.16f))
                )
                IconButton(
                    onClick = onToggleSoundMute,
                    modifier = Modifier.testTag("race_sound_mute_button")
                ) {
                    Icon(
                        imageVector = if (isSoundMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = stringResource(R.string.cd_toggle_race_sound),
                        tint = if (isSoundMuted) Color(0xFFFF8A80) else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onToggleTtsGreeting,
                    modifier = Modifier.testTag("race_mic_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isTtsGreetingEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        contentDescription = "Suara Komentator",
                        tint = if (isTtsGreetingEnabled) ConnectedGreen else Color(0xFF94A3B8),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onToggleCleanScreenMode,
                    modifier = Modifier.testTag(if (isCleanScreenMode) "clean_screen_exit_button" else "race_clean_screen_button")
                ) {
                    Icon(
                        imageVector = if (isCleanScreenMode) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = stringResource(
                            if (isCleanScreenMode) R.string.cd_disable_clean_screen else R.string.cd_enable_clean_screen
                        ),
                        tint = if (isCleanScreenMode) BroadcastGoldAccent else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (!isCleanScreenMode) {
                    IconButton(
                        onClick = onToggleCommentsPanel,
                        modifier = Modifier.testTag("race_comments_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isCommentsPanelVisible) Icons.Rounded.Forum else Icons.Rounded.CommentsDisabled,
                            contentDescription = stringResource(R.string.cd_toggle_comments_panel),
                            tint = if (isCommentsPanelVisible) TikTokCyan else Color(0xFF94A3B8),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleTestPanel,
                        modifier = Modifier.testTag("race_test_panel_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = stringResource(R.string.cd_toggle_race_test_panel),
                            tint = if (isTestPanelOpen) TikTokCyan else BroadcastGoldAccent,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    VoiceRoomHeaderButton(
                        voiceState = voiceRoomState,
                        onClick = onOpenVoiceRoom
                    )
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("race_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_race_settings),
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onHideGame,
                        modifier = Modifier.testTag("race_hide_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_hide_race_game),
                            tint = Color(0xFFFF8A80),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BroadcastBreakingBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "breaking_blink")
    val bannerAlpha by pulseTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breaking_alpha"
    )
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF141821).copy(alpha = 0.92f),
        border = BorderStroke(
            1.4.dp,
            Brush.horizontalGradient(listOf(BroadcastRedAccent, BroadcastGoldAccent, BroadcastRedAccent))
        ),
        shadowElevation = 8.dp,
        modifier = modifier
            .graphicsLayer { alpha = bannerAlpha }
            .testTag("race_breaking_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            BroadcastRedAccent.copy(alpha = 0.25f),
                            Color.Transparent,
                            BroadcastRedAccent.copy(alpha = 0.25f)
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            Text(
                text = text,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.5.sp,
                color = BroadcastGoldAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RaceCountdownBanner(
    label: String,
    modifier: Modifier = Modifier
) {
    val scaleAnim = remember(label) { Animatable(1.65f) }
    val alphaAnim = remember(label) { Animatable(0f) }

    LaunchedEffect(label) {
        alphaAnim.snapTo(1f)
        scaleAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    val isGo = label.equals("MULAI!", ignoreCase = true)
    val accent = when (label) {
        "3" -> LiveRed
        "2" -> LoveOrangeColor
        "1" -> GiftGold
        else -> ConnectedGreen
    }

    key(label) {
        Box(
            modifier = modifier
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    alpha = alphaAnim.value
                }
                .testTag("race_countdown_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = if (isGo) RoundedCornerShape(28.dp) else CircleShape,
                color = ScoreboardFrameDark.copy(alpha = 0.90f),
                border = BorderStroke(5.dp, accent),
                shadowElevation = 18.dp
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = if (isGo) {
                        Modifier.padding(horizontal = 36.dp, vertical = 18.dp)
                    } else {
                        Modifier.size(124.dp)
                    }
                ) {
                    Text(
                        text = label,
                        fontSize = if (isGo) 44.sp else 64.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = if (isGo) 3.sp else 0.sp,
                        color = accent
                    )
                }
            }
        }
    }
}

/**
 * Lintasan sinematik 10 detik: roket bermanuver menyapu lintasan (S-curve mencari target),
 * lalu menukik tajam langsung ke koordinat target ledakan (kontinu di p = 0.82f).
 */
private fun computeCinematicRocketPoint(
    rocket: ActiveRocketProjectile,
    p: Float
): Pair<Float, Float> {
    val clamped = p.coerceIn(0f, 1f)
    val sx = rocket.startNormalizedX
    val sy = rocket.startNormalizedY
    val tx = rocket.targetNormalizedX
    val ty = rocket.targetNormalizedY
    val preDiveX = (tx - 0.16f).coerceIn(0.18f, 0.78f)
    val preDiveY = (ty - 0.22f).coerceIn(0.14f, 0.45f)

    return if (clamped < 0.82f) {
        val t = clamped / 0.82f
        val cruiseX = (0.06f + 0.82f * t + 0.12f * sin(t * PI * 3.0).toFloat())
            .coerceIn(0.04f, 0.92f)
        val blendToTarget = ((t - 0.68f) / 0.32f).coerceIn(0f, 1f)
        val smoothBlend = blendToTarget * blendToTarget * (3f - 2f * blendToTarget)
        val x = cruiseX * (1f - smoothBlend) + preDiveX * smoothBlend

        val baseY = sy * (1f - t) + 0.30f * t
        val weaveY = sin(t * PI * 3.0).toFloat() * 0.24f
        val y = (baseY + weaveY).coerceIn(0.14f, 0.84f) * (1f - smoothBlend) + preDiveY * smoothBlend

        val startBlend = (t / 0.10f).coerceIn(0f, 1f)
        (sx * (1f - startBlend) + x * startBlend) to (sy * (1f - startBlend) + y * startBlend)
    } else {
        val d = (clamped - 0.82f) / 0.18f
        val eased = d * d
        val x = preDiveX + (tx - preDiveX) * eased
        val y = preDiveY + (ty - preDiveY) * eased
        x.coerceIn(0.04f, 0.96f) to y.coerceIn(0.10f, 0.90f)
    }
}

private data class CrowdRenderSlot(
    val runner: RaceParticipant,
    val userKey: String,
    val lane: Int,
    val yFraction: Float,
    val depthScale: Float,
    val lobbyStartOffset: Float,
    val color: Color,
    val isTop10: Boolean,
    val rankNumber: Int,
    val showHeadDot: Boolean
)

private fun computeDensestClusterProgress(
    runners: List<RaceParticipant>,
    smoothedProgressByKey: Map<String, Float>
): Float {
    if (runners.isEmpty()) return 0f
    val progresses = ArrayList<Float>(runners.size)
    for (i in runners.indices) {
        val r = runners[i]
        if (!r.isFinished) {
            progresses.add((smoothedProgressByKey[r.userKey] ?: r.progress).coerceIn(0f, 1f))
        }
    }
    if (progresses.isEmpty()) return 0f
    if (progresses.size == 1) return progresses[0]
    progresses.sort()

    val medianProgress = progresses[progresses.size / 2]
    var bestCount = 0
    var bestMean = medianProgress
    var bestCenterDistToMedian = Float.MAX_VALUE
    var right = 0

    for (left in progresses.indices) {
        val startP = progresses[left]
        while (right < progresses.size && progresses[right] - startP <= AUTO_CAMERA_CLUSTER_WINDOW) {
            right++
        }
        val count = right - left
        var sum = 0f
        for (k in left until right) sum += progresses[k]
        val mean = sum / count.coerceAtLeast(1)
        val distToMedian = abs(mean - medianProgress)
        if (count > bestCount || (count == bestCount && distToMedian < bestCenterDistToMedian)) {
            bestCount = count
            bestMean = mean
            bestCenterDistToMedian = distToMedian
        }
    }
    return bestMean.coerceIn(0f, 1f)
}

@Composable
private fun RaceTrackStadiumBoard(
    allParticipants: List<RaceParticipant>,
    top10Participants: List<RaceParticipant>,
    leaderboardSnapshot: List<RaceLeaderboardEntry> = emptyList(),
    waitingQueue: List<RaceParticipant>,
    tribuneSpectators: List<RaceParticipant> = emptyList(),
    totalParticipantCount: Int,
    trailingDotSamples: List<TrailingDotSample>,
    trailingRunnerCount: Int,
    rockets: List<ActiveRocketProjectile>,
    explosions: List<ActiveExplosionEffect>,
    sabotages: List<ActiveSabotageEffect> = emptyList(),
    trackObstacles: List<TrackObstacle> = emptyList(),
    rocketCameraHoldSeconds: Float,
    currentRound: Int = 1,
    status: RaceStatus,
    isPodiumVisible: Boolean = false,
    totalLaps: Int = RACE_TOTAL_LAPS,
    registrationMode: RaceRegistrationMode,
    entryGiftName: String,
    followedCount: Int,
    isCommentsPanelVisible: Boolean = true,
    cameraFocusBlend: Float = 0f,
    onTapTrackLeader: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunning = status == RaceStatus.RUNNING
    val isFinishedNow = status == RaceStatus.FINISHED
    val safeLaps = totalLaps.coerceAtLeast(1)
    val visibleLaneCount = 6

    // Top 10 dipakai khusus untuk badge peringkat lengkap + foto profil (maks 10 download avatar)
    val top10Runners = remember(top10Participants) {
        if (top10Participants.size > RACE_TOP_RENDER_LIMIT) {
            top10Participants.take(RACE_TOP_RENDER_LIMIT)
        } else {
            top10Participants
        }
    }

    // Slot boost/highlight tambahan di luar Top 10 (maks 6 label teks ringan tanpa avatar)
    val extraBoostedRunners = remember(allParticipants, top10Runners, isRunning) {
        if (!isRunning) {
            emptyList()
        } else {
            val topKeys = HashSet<String>(top10Runners.size * 2)
            for (i in top10Runners.indices) topKeys.add(top10Runners[i].userKey)
            allParticipants
                .asSequence()
                .filter { it.userKey !in topKeys && (it.isBoosted || it.isCrowdBoosted || it.isShielded || it.isStunned) }
                .take(6)
                .toList()
        }
    }

    // Precompute metadata lane & warna sekali per perubahan peserta (hemat GC di loop 60fps)
    val crowdSlots = remember(allParticipants, top10Runners, extraBoostedRunners, leaderboardSnapshot) {
        val total = allParticipants.size
        if (total == 0) {
            emptyList()
        } else {
            val rankByKey = HashMap<String, Int>(maxOf(top10Runners.size, leaderboardSnapshot.size) * 2)
            for (i in leaderboardSnapshot.indices) {
                val entry = leaderboardSnapshot[i]
                rankByKey[entry.userKey] = entry.rank
            }
            for (i in top10Runners.indices) rankByKey[top10Runners[i].userKey] = i + 1

            val extraBadgeKeys = HashSet<String>(extraBoostedRunners.size * 2)
            for (i in extraBoostedRunners.indices) extraBadgeKeys.add(extraBoostedRunners[i].userKey)

            val slots = ArrayList<CrowdRenderSlot>(total)
            for (i in allParticipants.indices) {
                val r = allParticipants[i]
                // Pisahkan posisi Y tiap pelari secara tegas per jalur agar tidak menumpuk di satu garis
                val lane = i % visibleLaneCount
                val rowsInLane = ((total - 1 - lane).coerceAtLeast(0) / visibleLaneCount) + 1
                val subRow = i / visibleLaneCount
                val subOffset = if (rowsInLane <= 1) {
                    0f
                } else {
                    (((subRow + 0.5f) / rowsInLane.toFloat()) - 0.5f) * 0.58f
                }
                val laneFrac = ((lane + 0.5f + subOffset) / visibleLaneCount.toFloat()).coerceIn(0.08f, 0.92f)
                val rankNum = rankByKey[r.userKey] ?: 0
                val isTop10 = rankNum in 1..RACE_TOP_RENDER_LIMIT
                val hasPill = isTop10 || r.userKey in extraBadgeKeys
                slots.add(
                    CrowdRenderSlot(
                        runner = r,
                        userKey = r.userKey,
                        lane = lane,
                        yFraction = laneFrac,
                        depthScale = 1f,
                        lobbyStartOffset = 0f,
                        color = Color(r.colorHex),
                        isTop10 = isTop10,
                        rankNumber = rankNum,
                        showHeadDot = !hasPill
                    )
                )
            }
            slots
        }
    }

    val slotByKey = remember(crowdSlots) {
        val map = HashMap<String, CrowdRenderSlot>(crowdSlots.size * 2)
        for (i in crowdSlots.indices) {
            val s = crowdSlots[i]
            map[s.userKey] = s
        }
        map
    }

    val leaderProgress = if (isRunning || isFinishedNow) {
        allParticipants.maxOfOrNull { it.progress } ?: 0f
    } else {
        0f
    }
    val hasHighSpeedLeader = isRunning && (
        rockets.isNotEmpty() || allParticipants.any {
            !it.isStunned && !it.isFinished && (it.isBoosted || it.strideIntensity >= 0.45f)
        }
    )

    val remainingMetersToFinish = ((1f - leaderProgress.coerceIn(0f, 1f)) * RACE_TRACK_METERS).roundToInt()
    val isFinal200mHype = isRunning && remainingMetersToFinish <= 200
    val hasActiveBoostHype = isRunning && allParticipants.any { it.isBoosted && !it.isStunned && !it.isFinished }
    val hasRocketHype = isRunning && (rockets.isNotEmpty() || explosions.isNotEmpty())
    val isTribuneHyped = isRunning && (hasActiveBoostHype || hasRocketHype || isFinal200mHype)
    val tribuneHypeLabel = when {
        hasRocketHype -> "🚀 ROKET!"
        isFinal200mHype -> "🏁 FINAL 200M!"
        hasActiveBoostHype -> "🔥 BOOST HEBOH!"
        else -> null
    }

    // Cache interpolasi posisi total (0f..1f), fase ayunan lari independen 60fps & phaseOffset acak per runner
    val smoothedProgressByKey = remember { HashMap<String, Float>(64) }
    val stridePhaseByKey = remember { HashMap<String, Float>(64) }
    val phaseOffsetByKey = remember { HashMap<String, Float>(64) }
    val runnerScratchPaths = remember { RunnerScratchPaths() }
    val latestAllParticipants by rememberUpdatedState(allParticipants)
    val latestStatus by rememberUpdatedState(status)
    val latestRockets by rememberUpdatedState(rockets)
    val latestExplosions by rememberUpdatedState(explosions)
    val latestHoldSeconds by rememberUpdatedState(rocketCameraHoldSeconds)
    val latestIsRunning by rememberUpdatedState(isRunning)
    val latestIsWaitingPodium by rememberUpdatedState(isFinishedNow && !isPodiumVisible)
    val latestWaitingQueueSize by rememberUpdatedState(waitingQueue.size + tribuneSpectators.size)
    val latestIsTribuneHyped by rememberUpdatedState(isTribuneHyped)
    val latestCameraFocusBlend by rememberUpdatedState(cameraFocusBlend)

    var camScrollProgress by remember { mutableFloatStateOf(0f) }
    var camZoom by remember { mutableFloatStateOf(1f) }
    var camFocusX by remember { mutableFloatStateOf(0.5f) }
    var camFocusY by remember { mutableFloatStateOf(0.5f) }
    var animClockSec by remember { mutableFloatStateOf(0f) }
    var spectatorPhaseSec by remember { mutableFloatStateOf(0f) }
    var frameTick by remember { mutableLongStateOf(0L) }

    val shouldAnimateFrameLoop = isRunning ||
        (isFinishedNow && !isPodiumVisible) ||
        rockets.isNotEmpty() ||
        explosions.isNotEmpty() ||
        rocketCameraHoldSeconds > 0f ||
        totalParticipantCount > 0 ||
        waitingQueue.isNotEmpty() ||
        tribuneSpectators.isNotEmpty()

    LaunchedEffect(shouldAnimateFrameLoop, status) {
        var lastFrameNs = 0L
        while (true) {
            var keepGoing = false
            withFrameNanos { frameNs ->
                val dtSec = if (lastFrameNs == 0L) {
                    1f / 60f
                } else {
                    (frameNs - lastFrameNs).coerceIn(0L, 50_000_000L) / 1_000_000_000f
                }
                lastFrameNs = frameNs
                animClockSec += dtSec
                val cheerSpeedMult = if (latestIsTribuneHyped) 2.15f else 1.0f
                spectatorPhaseSec += dtSec * cheerSpeedMult

                val runners = latestAllParticipants
                val statusNow = latestStatus
                val runningNow = latestIsRunning
                val alphaFwd = 1f - exp(-14f * dtSec)
                val alphaBack = 1f - exp(-16f * dtSec)
                var anyMoved = false
                var anyAnimating = false

                if (runners.isEmpty() || statusNow == RaceStatus.LOBBY || statusNow == RaceStatus.COUNTDOWN) {
                    smoothedProgressByKey.clear()
                    stridePhaseByKey.clear()
                    if (runners.isEmpty()) phaseOffsetByKey.clear()
                }

                for (i in runners.indices) {
                    val r = runners[i]
                    // Berikan fase awal acak (phaseOffset) unik untuk setiap runner agar langkah tidak kembar/robotik
                    if (!phaseOffsetByKey.containsKey(r.userKey)) {
                        phaseOffsetByKey[r.userKey] = if (r.runPhase > 0.001f) {
                            r.runPhase
                        } else {
                            Random.nextFloat() * (2f * PI.toFloat())
                        }
                    }

                    val target = if (statusNow == RaceStatus.LOBBY || statusNow == RaceStatus.COUNTDOWN) {
                        0f
                    } else {
                        r.progress.coerceIn(0f, 1f)
                    }
                    val prev = smoothedProgressByKey[r.userKey]
                    if (prev == null) {
                        smoothedProgressByKey[r.userKey] = target
                        if (target > 0f) anyMoved = true
                    } else {
                        val diff = target - prev
                        if (abs(diff) < 0.00003f) {
                            if (prev != target) {
                                smoothedProgressByKey[r.userKey] = target
                                anyMoved = true
                            }
                        } else {
                            val a = if (diff >= 0f) alphaFwd else alphaBack
                            smoothedProgressByKey[r.userKey] = (prev + diff * a).coerceIn(0f, 1f)
                            anyMoved = true
                        }
                    }

                    // Setiap objek runner dihitung animasi ayunan kaki & tangannya secara independen selama belum finis
                    var phase = stridePhaseByKey[r.userKey] ?: 0f
                    val activeRunner = runningNow && !r.isFinished && target < 1f
                    if (activeRunner) {
                        val effectiveIntensity = if (r.isStunned) {
                            0f
                        } else {
                            maxOf(r.strideIntensity, 0.58f).coerceIn(0.58f, 1.85f)
                        }
                        val angularSpeed = when {
                            r.isStunned -> 9.0f
                            r.isBoosted -> 48f + (r.boostMultiplier.coerceAtMost(4f) * 5.0f)
                            else -> 22f + effectiveIntensity * 28f
                        }
                        phase += angularSpeed * dtSec
                        anyAnimating = true
                    }
                    stridePhaseByKey[r.userKey] = phase
                }

                // Kamera side-scrolling mengikuti Pemimpin #1 (blend=0f) atau Rombongan Tengah terpadat (blend=1f) dengan lerp halus 60fps
                val targetCamDistance = if (statusNow == RaceStatus.LOBBY || statusNow == RaceStatus.COUNTDOWN) {
                    0f
                } else {
                    val leaderDistance = runners.maxOfOrNull {
                        smoothedProgressByKey[it.userKey] ?: it.progress
                    }?.coerceIn(0f, 1f) ?: 0f
                    val blendNow = latestCameraFocusBlend.coerceIn(0f, 1f)
                    if (blendNow <= 0.001f) {
                        leaderDistance
                    } else {
                        val clusterDistance = computeDensestClusterProgress(runners, smoothedProgressByKey)
                        (leaderDistance * (1f - blendNow) + clusterDistance * blendNow).coerceIn(0f, 1f)
                    }
                }
                if (statusNow == RaceStatus.LOBBY || statusNow == RaceStatus.COUNTDOWN) {
                    camScrollProgress = 0f
                } else {
                    val scrollDiff = targetCamDistance - camScrollProgress
                    if (abs(scrollDiff) > 0.00001f) {
                        val scrollAlpha = (1f - exp(-8.5f * dtSec)).coerceIn(0f, 1f)
                        camScrollProgress += scrollDiff * scrollAlpha
                        anyMoved = true
                    } else {
                        camScrollProgress = targetCamDistance
                    }
                }

                if (smoothedProgressByKey.size > runners.size + 24) {
                    val activeKeys = HashSet<String>(runners.size * 2)
                    for (i in runners.indices) activeKeys.add(runners[i].userKey)
                    smoothedProgressByKey.keys.retainAll(activeKeys)
                    stridePhaseByKey.keys.retainAll(activeKeys)
                    phaseOffsetByKey.keys.retainAll(activeKeys)
                }

                // Rocket Camera: zoom & pan halus ke roket / ledakan lalu kembali ke lintasan lurus
                val curRockets = latestRockets
                val curExplosions = latestExplosions
                val holdNow = latestHoldSeconds
                val targetZoom: Float
                val targetFocusX: Float
                val targetFocusY: Float
                when {
                    curRockets.isNotEmpty() -> {
                        val pt = computeCinematicRocketPoint(curRockets.last(), curRockets.last().flightProgress)
                        targetZoom = 1.22f
                        targetFocusX = pt.first
                        targetFocusY = pt.second
                    }
                    curExplosions.isNotEmpty() || holdNow > 0f -> {
                        val blast = curExplosions.lastOrNull()
                        targetZoom = 1.18f
                        targetFocusX = blast?.centerNormalizedX ?: camFocusX
                        targetFocusY = blast?.centerNormalizedY ?: camFocusY
                    }
                    else -> {
                        targetZoom = 1.0f
                        targetFocusX = 0.5f
                        targetFocusY = 0.5f
                    }
                }

                val camFollowRate = if (targetZoom > 1.05f) 4.2f else 3.0f
                val zoomAlpha = 1f - exp(-camFollowRate * dtSec)
                val zDiff = targetZoom - camZoom
                val fxDiff = targetFocusX - camFocusX
                val fyDiff = targetFocusY - camFocusY
                if (abs(zDiff) > 0.001f || abs(fxDiff) > 0.001f || abs(fyDiff) > 0.001f) {
                    camZoom += zDiff * zoomAlpha
                    camFocusX += fxDiff * zoomAlpha
                    camFocusY += fyDiff * zoomAlpha
                    anyMoved = true
                } else {
                    camZoom = targetZoom
                    camFocusX = targetFocusX
                    camFocusY = targetFocusY
                }

                val hasSpectators = latestWaitingQueueSize > 0
                val waitingPodium = latestIsWaitingPodium
                if (runningNow || waitingPodium || anyMoved || anyAnimating || curRockets.isNotEmpty() || curExplosions.isNotEmpty() || hasSpectators) {
                    frameTick++
                }
                keepGoing = runningNow ||
                    waitingPodium ||
                    statusNow == RaceStatus.COUNTDOWN ||
                    curRockets.isNotEmpty() ||
                    curExplosions.isNotEmpty() ||
                    holdNow > 0f ||
                    anyMoved ||
                    anyAnimating ||
                    hasSpectators ||
                    abs(camZoom - 1f) > 0.003f
            }
            if (!keepGoing) break
        }
    }

    val isFinalLapStretch = (isRunning || (isFinishedNow && !isPodiumVisible)) && leaderProgress >= 0.85f
    val crosshairStroke = remember { Stroke(width = 4.5f) }
    val crosshairInnerStroke = remember { Stroke(width = 2.6f) }

    Box(modifier = modifier.fillMaxSize()) {
        // Area stadion malam penuh (edge-to-edge) di belakang panel kiri/kanan/header/footer
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(BroadcastBgNight)
                .pointerInput(Unit) {
                    detectTapGestures {
                        onTapTrackLeader()
                    }
                }
                .graphicsLayer {
                    scaleX = camZoom
                    scaleY = camZoom
                    val maxTx = (size.width * (camZoom - 1f)) * 0.5f
                    val maxTy = (size.height * (camZoom - 1f)) * 0.5f
                    translationX = ((0.5f - camFocusX) * size.width * camZoom).coerceIn(-maxTx, maxTx)
                    translationY = ((0.5f - camFocusY) * size.height * camZoom).coerceIn(-maxTy, maxTy)
                }
        ) {
            val density = LocalDensity.current
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val trackHeightPx = with(density) { maxHeight.toPx() }

            // Geometri lintasan lari malam 6 jalur lebar & proporsional di bawah header + breaking banner
            val trackTopY = trackHeightPx * 0.44f
            val trackBottomY = trackHeightPx * 0.87f
            val trackH = (trackBottomY - trackTopY).coerceAtLeast(with(density) { 120.dp.toPx() })
            val laneH = trackH / visibleLaneCount.toFloat()
            val baseSpriteHeightDp = (with(density) { laneH.toDp() } * 1.48f).coerceIn(30.dp, 50.dp)

            val pixelsPerMeter = with(density) { 10.dp.toPx() }
            val startScreenOffsetPx = (totalWidthPx * 0.28f).coerceAtLeast(with(density) { 170.dp.toPx() })
            val totalDistanceMeters = RACE_TRACK_METERS.toFloat()
            val totalWorldTrackPx = totalDistanceMeters * pixelsPerMeter
            val finishMarginFraction by animateFloatAsState(
                targetValue = if (isCommentsPanelVisible) 0.28f else 0.10f,
                animationSpec = tween(durationMillis = 240),
                label = "finish_margin_frac"
            )
            val screenAnchorFraction by animateFloatAsState(
                targetValue = if (isCommentsPanelVisible) 0.50f else 0.60f,
                animationSpec = tween(durationMillis = 240),
                label = "screen_anchor_frac"
            )
            val finishRightMarginPx = (totalWidthPx * finishMarginFraction).coerceAtLeast(with(density) { 80.dp.toPx() })
            val screenAnchorX = totalWidthPx * screenAnchorFraction
            val maxCameraWorldX = (totalWorldTrackPx - (totalWidthPx - startScreenOffsetPx - finishRightMarginPx))
                .coerceAtLeast(0f)

            fun cameraWorldX(): Float {
                if (status == RaceStatus.LOBBY || status == RaceStatus.COUNTDOWN) return 0f
                val leaderDistanceMeters = camScrollProgress.coerceIn(0f, 1f) * totalDistanceMeters
                return ((leaderDistanceMeters * pixelsPerMeter) - (screenAnchorX - startScreenOffsetPx))
                    .coerceIn(0f, maxCameraWorldX)
            }

            fun distanceScreenX(distanceMeters: Float, camX: Float): Float {
                return startScreenOffsetPx + (distanceMeters * pixelsPerMeter) - camX
            }

            fun runnerScreenX(worldProgress: Float, camX: Float): Float {
                val p = if (status == RaceStatus.LOBBY || status == RaceStatus.COUNTDOWN) {
                    0f
                } else {
                    worldProgress.coerceIn(0f, 1f)
                }
                return distanceScreenX(p * totalDistanceMeters, camX)
            }

            fun runnerScreenY(laneFrac: Float): Float {
                return trackTopY + laneFrac.coerceIn(0.06f, 0.94f) * trackH
            }

            val laneNumberPaint = remember(density) {
                android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = android.graphics.Paint.Align.RIGHT
                    color = android.graphics.Color.argb(195, 255, 255, 255)
                    typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                }
            }

            // 1. Panorama Stadion Malam + Lintasan Merah-Terakota 6 Jalur + Kotak Misteri & Rintangan
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_EXPRESSION")
                frameTick
                val canvasW = size.width
                val camX = cameraWorldX()
                val startScreenX = distanceScreenX(0f, camX)
                val finishScreenX = distanceScreenX(totalDistanceMeters, camX)

                drawNightStadiumPanorama(
                    trackTopY = trackTopY,
                    trackBottomY = trackBottomY,
                    camX = camX,
                    spectatorPhaseSec = spectatorPhaseSec,
                    isHyped = isTribuneHyped
                )

                drawBroadcastRunningTrack(
                    trackTopY = trackTopY,
                    trackBottomY = trackBottomY,
                    visibleLaneCount = visibleLaneCount,
                    camX = camX,
                    finishScreenX = finishScreenX,
                    startScreenX = startScreenX,
                    distanceScreenXFn = ::distanceScreenX,
                    totalMeters = RACE_TRACK_METERS,
                    laneNumberPaint = laneNumberPaint
                )

                // Rintangan lintasan & Mystery Box (?): sinkron 100% dengan cameraWorldX
                if (trackObstacles.isNotEmpty() && (isRunning || status == RaceStatus.COUNTDOWN)) {
                    val trapSize = (laneH * 0.88f).coerceIn(14.dp.toPx(), 28.dp.toPx())
                    val boxSize = (laneH * 0.96f).coerceIn(16.dp.toPx(), 30.dp.toPx())
                    for (idx in trackObstacles.indices) {
                        val obs = trackObstacles[idx]
                        if (obs.isConsumed) continue
                        val ox = distanceScreenX(obs.distanceMeters, camX)
                        if (ox !in -90f..(canvasW + 90f)) continue
                        val oy = trackTopY + (obs.laneIndex.mod(visibleLaneCount) + 0.54f) * laneH
                        when (obs.kind) {
                            TrackObstacleKind.BANANA_PEEL -> drawTrackBananaPeel(
                                cx = ox,
                                cy = oy,
                                sizePx = trapSize,
                                scratch = runnerScratchPaths
                            )
                            TrackObstacleKind.MUD_PUDDLE -> drawTrackMudPuddle(
                                cx = ox,
                                cy = oy,
                                sizePx = trapSize,
                                animClockSec = animClockSec,
                                scratch = runnerScratchPaths
                            )
                            TrackObstacleKind.MYSTERY_BOX -> drawTrackMysteryBox(
                                cx = ox,
                                cy = oy,
                                boxSize = boxSize,
                                animClockSec = animClockSec,
                                scratch = runnerScratchPaths
                            )
                        }
                    }
                }

                // Garis angin layar saat pelari ngebut / Boost / Roket
                if (hasHighSpeedLeader) {
                    val streakCount = 10
                    for (k in 0 until streakCount) {
                        val yBand = trackTopY + (trackBottomY - trackTopY) * ((k + 0.5f) / streakCount.toFloat())
                        val speedOff = ((animClockSec * 1080f + k * 173f) % (canvasW + 240f))
                        val lineLen = (68f + (k % 3) * 38f)
                        val lxEnd = canvasW + 120f - speedOff
                        val lxStart = lxEnd - lineLen
                        drawLine(
                            color = Color.White.copy(alpha = 0.24f),
                            start = Offset(lxStart, yBand),
                            end = Offset(lxEnd, yBand),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Label papan jarak di rumput atas lintasan (START, 50m..1950m) bergerak real-time mengikuti cameraWorldX
            val markerTextPaint = remember(density) {
                android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                }
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_EXPRESSION")
                frameTick
                val camX = cameraWorldX()
                val pillTop = (trackTopY - 19.dp.toPx()).coerceAtLeast(3f)
                val pillH = 14.dp.toPx()
                val pillW = 44.dp.toPx()
                val cornerR = CornerRadius(pillH * 0.5f, pillH * 0.5f)
                val textBaselineY = pillTop + pillH * 0.72f

                // Label START
                val startScreenX = distanceScreenX(0f, camX)
                if (startScreenX in -200f..(size.width + 200f)) {
                    val pw = pillW * 1.08f
                    val left = startScreenX - pw * 0.5f
                    drawRoundRect(
                        color = Color(0xFF131A20).copy(alpha = 0.90f),
                        topLeft = Offset(left, pillTop),
                        size = Size(pw, pillH),
                        cornerRadius = cornerR
                    )
                    drawRoundRect(
                        color = GiftGold,
                        topLeft = Offset(left, pillTop),
                        size = Size(pw, pillH),
                        cornerRadius = cornerR,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    markerTextPaint.color = android.graphics.Color.rgb(255, 213, 79)
                    markerTextPaint.textSize = 8.2.sp.toPx()
                    drawContext.canvas.nativeCanvas.drawText("START", startScreenX, textBaselineY, markerTextPaint)
                }

                // Label 100m, 200m, ..., 1900m (hanya gambar yang terlihat di viewport)
                val step = 100
                var m = step
                while (m < RACE_TRACK_METERS) {
                    val mx = distanceScreenX(m.toFloat(), camX)
                    if (mx in -50f..(size.width + 50f)) {
                        val left = mx - pillW * 0.5f
                        drawRoundRect(
                            color = Color(0xFF131A20).copy(alpha = 0.88f),
                            topLeft = Offset(left, pillTop),
                            size = Size(pillW, pillH),
                            cornerRadius = cornerR
                        )
                        drawRoundRect(
                            color = GiftGold,
                            topLeft = Offset(left, pillTop),
                            size = Size(pillW, pillH),
                            cornerRadius = cornerR,
                            style = Stroke(width = 1.1.dp.toPx())
                        )
                        markerTextPaint.color = android.graphics.Color.rgb(255, 213, 79)
                        markerTextPaint.textSize = 8.0.sp.toPx()
                        drawContext.canvas.nativeCanvas.drawText("${m}m", mx, textBaselineY, markerTextPaint)
                    }
                    m += step
                }
            }

            // Tribun Penonton / Antrean Suporter di area rumput hijau tepat di ATAS lintasan (di bawah header melayang)
            val standOffsetYDp = with(density) { (trackTopY - 58.dp.toPx()).coerceAtLeast(62.dp.toPx()).toDp() }
            RaceTopSpectatorStand(
                waitingQueue = waitingQueue,
                tribuneSpectators = tribuneSpectators,
                currentRound = currentRound,
                spectatorPhaseSecProvider = { spectatorPhaseSec },
                frameTickProvider = { frameTick },
                isHyped = isTribuneHyped,
                hypeLabel = tribuneHypeLabel,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(
                        top = standOffsetYDp,
                        start = 170.dp,
                        end = if (isCommentsPanelVisible) 178.dp else 18.dp
                    )
                    .height(42.dp)
            )

            // Gerbang & banner tulisan FINISH 2000m (dua tiang papan catur + papan FINISH bergaya siaran TV)
            FinishArchBadge(
                modifier = Modifier.offset {
                    @Suppress("UNUSED_EXPRESSION")
                    frameTick
                    val fx = distanceScreenX(totalDistanceMeters, cameraWorldX())
                    val archW = 78.dp.toPx()
                    val xPx = if (fx in -(200f + archW)..(totalWidthPx + 200f + archW)) {
                        (fx - archW * 0.5f).roundToInt()
                    } else {
                        (-400.dp.toPx()).roundToInt()
                    }
                    val sy = (trackTopY - 54.dp.toPx()).coerceAtLeast(4.dp.toPx()).roundToInt()
                    IntOffset(x = xPx, y = sy)
                }
            )

            // Pesan lobby ramah saat belum ada peserta
            if (totalParticipantCount == 0) {
                val isAutoJoin = registrationMode == RaceRegistrationMode.AUTO_JOIN
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ScoreboardFrameDark.copy(alpha = 0.80f),
                    border = BorderStroke(
                        1.dp,
                        if (isAutoJoin) ConnectedGreen.copy(alpha = 0.85f) else LoveOrangeColor.copy(alpha = 0.8f)
                    ),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 36.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (isAutoJoin) {
                                stringResource(R.string.race_empty_auto_title)
                            } else {
                                stringResource(R.string.race_empty_title, entryGiftName)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isAutoJoin) Color(0xFFA7F3D0) else Color(0xFFFFD54F)
                        )
                        Text(
                            text = if (isAutoJoin) {
                                stringResource(R.string.race_empty_auto_subtitle)
                            } else {
                                stringResource(R.string.race_empty_subtitle, followedCount)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // 2. Render pelari di lintasan lurus horizontal (relatif terhadap cameraWorldX, sembunyikan yang tertinggal di luar layar)
            val crowdCount = crowdSlots.size
            val useCompactForCrowd = crowdCount > 120
            val crowdCountScale = when {
                crowdCount <= 12 -> 1.0f
                crowdCount <= 40 -> 0.90f
                crowdCount <= 120 -> 0.78f
                crowdCount <= 300 -> 0.68f
                else -> 0.60f
            }

            if (crowdCount > 0) {
                val drawOrder = remember(crowdCount) { IntArray(crowdCount) { it } }
                val runnerYs = remember(crowdCount) { FloatArray(crowdCount) }
                val runnerXs = remember(crowdCount) { FloatArray(crowdCount) }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    @Suppress("UNUSED_EXPRESSION")
                    frameTick
                    val baseH = baseSpriteHeightDp.toPx()
                    val camX = cameraWorldX()

                    for (i in 0 until crowdCount) {
                        val slot = crowdSlots[i]
                        val r = slot.runner
                        val worldP = if (status == RaceStatus.LOBBY || status == RaceStatus.COUNTDOWN) {
                            0f
                        } else {
                            (smoothedProgressByKey[slot.userKey] ?: r.progress).coerceIn(0f, 1f)
                        }
                        runnerXs[i] = runnerScreenX(worldP, camX)
                        runnerYs[i] = runnerScreenY(slot.yFraction)
                        drawOrder[i] = i
                    }

                    // Urutkan berdasarkan koordinat Y agar pelari jalur bawah tampil di depan jalur atas
                    for (i in 1 until crowdCount) {
                        val keyIdx = drawOrder[i]
                        val keyY = runnerYs[keyIdx]
                        var j = i - 1
                        while (j >= 0 && runnerYs[drawOrder[j]] > keyY) {
                            drawOrder[j + 1] = drawOrder[j]
                            j--
                        }
                        drawOrder[j + 1] = keyIdx
                    }

                    for (orderPos in 0 until crowdCount) {
                        val i = drawOrder[orderPos]
                        val slot = crowdSlots[i]
                        val r = slot.runner
                        val px = runnerXs[i]
                        val py = runnerYs[i]
                        // Sembunyikan pelari yang sudah tertinggal di belakang kamera atau jauh di luar layar kanan
                        if (px < -72f || px > totalWidthPx + 72f) continue

                        val roleBoostScale = if (slot.isTop10 || r.isBoosted || r.isCrowdBoosted) 1.08f else crowdCountScale
                        val spriteH = (baseH * roleBoostScale).coerceIn(22.dp.toPx(), baseH * 1.18f)
                        val spriteW = spriteH * 1.44f
                        val topY = (py - spriteH * 0.80f).coerceAtLeast(2f)
                        val leftX = px - spriteW * 0.50f

                        val basePhase = stridePhaseByKey[slot.userKey] ?: 0f
                        val phaseOffset = phaseOffsetByKey[slot.userKey] ?: r.runPhase
                        val effectiveRunnerPhase = basePhase + phaseOffset
                        val movingNow = isRunning && !r.isFinished && !r.isStunned && r.progress < 1f
                        val stridePow = if (movingNow) {
                            maxOf(r.strideIntensity, 0.58f)
                        } else {
                            0f
                        }
                        val isCompact = useCompactForCrowd && !slot.isTop10 && !r.isBoosted && !r.isCrowdBoosted && !r.isStunned

                        drawCartoonRunnerSprite(
                            left = leftX,
                            top = topY,
                            w = spriteW,
                            h = spriteH,
                            jerseyColor = slot.color,
                            laneIndex = slot.lane + (i % 5),
                            effectivePhase = effectiveRunnerPhase,
                            isMoving = movingNow,
                            isBoosted = r.isBoosted,
                            isStunned = r.isStunned,
                            isShielded = r.isShielded,
                            isCrowdBoosted = r.isCrowdBoosted,
                            boostKind = r.boostKind,
                            strideIntensity = stridePow,
                            compactMode = isCompact,
                            showHeadDot = slot.showHeadDot,
                            facingLeft = false,
                            skipHeadDraw = slot.isTop10,
                            scratch = runnerScratchPaths
                        )
                    }
                }
            }

            // Indikator panah kecil di tepi kiri untuk pelari Top-10 yang tertinggal di belakang kamera (runnerScreenX < 0)
            if (isRunning && top10Runners.isNotEmpty()) {
                val trailingTextPaint = remember(density) {
                    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = android.graphics.Paint.Align.LEFT
                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                    }
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    @Suppress("UNUSED_EXPRESSION")
                    frameTick
                    val camX = cameraWorldX()
                    val pillH = 15.dp.toPx()
                    val cornerR = CornerRadius(pillH * 0.5f, pillH * 0.5f)
                    val padX = 6.dp.toPx()
                    var shownCount = 0
                    for (rankIdx in top10Runners.indices) {
                        val runner = top10Runners[rankIdx]
                        val slot = slotByKey[runner.userKey] ?: continue
                        val worldP = (smoothedProgressByKey[runner.userKey] ?: runner.progress).coerceIn(0f, 1f)
                        val px = runnerScreenX(worldP, camX)
                        if (px < -16f) {
                            if (shownCount >= 4) {
                                // Hitung sisa pelari tertinggal
                                continue
                            }
                            val py = runnerScreenY(slot.yFraction)
                            val pillTop = (py - pillH * 0.5f).coerceIn(trackTopY + 2f, trackBottomY - pillH - 2f)
                            val meters = (runner.progress.coerceIn(0f, 1f) * RACE_TRACK_METERS).roundToInt()
                            val shortName = runner.username.removePrefix("@").take(9)
                            val label = "◀ #${rankIdx + 1} @$shortName ${meters}m"
                            trailingTextPaint.textSize = 7.4.sp.toPx()
                            val textW = trailingTextPaint.measureText(label)
                            val pillW = textW + padX * 2f
                            drawRoundRect(
                                color = Color(0xFF131A20).copy(alpha = 0.86f),
                                topLeft = Offset(4.dp.toPx(), pillTop),
                                size = Size(pillW, pillH),
                                cornerRadius = cornerR
                            )
                            drawRoundRect(
                                color = Color(runner.colorHex),
                                topLeft = Offset(4.dp.toPx(), pillTop),
                                size = Size(pillW, pillH),
                                cornerRadius = cornerR,
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                            trailingTextPaint.color = android.graphics.Color.WHITE
                            drawContext.canvas.nativeCanvas.drawText(
                                label,
                                4.dp.toPx() + padX,
                                pillTop + pillH * 0.72f,
                                trailingTextPaint
                            )
                            shownCount++
                        }
                    }
                }
            }

            // 3. Kepala Avatar Bulat Asli (Coil AsyncImage) di atas tubuh karakter Top 10 + Label Broadcast "#1 @nickname (805m)" + Mahkota HOST
            top10Runners.forEachIndexed { rankIdx, runner ->
                val rankNumber = rankIdx + 1
                val slot = slotByKey[runner.userKey] ?: return@forEachIndexed
                key(runner.userKey) {
                    val runnerColor = if (runner.isHost) BroadcastGoldAccent else Color(runner.colorHex)
                    val runnerMeters = (runner.progress.coerceIn(0f, 1f) * RACE_TRACK_METERS).roundToInt()
                    val headSizeDp = (baseSpriteHeightDp * 0.56f).coerceIn(22.dp, 30.dp)
                    val headRingColor = when {
                        runner.isStunned -> BroadcastRedAccent
                        runner.isHost || rankNumber == 1 -> BroadcastGoldAccent
                        rankNumber == 2 -> Color(0xFFD9E2EC)
                        rankNumber == 3 -> Color(0xFFE09F67)
                        else -> Color.White
                    }
                    val rankPillBg = when (rankNumber) {
                        1 -> BroadcastGoldAccent
                        2 -> Color(0xFFD9E2EC)
                        3 -> Color(0xFFE09F67)
                        else -> Color(0xFF1E293B)
                    }
                    val rankPillFg = if (rankNumber <= 3) Color(0xFF11161F) else BroadcastGoldAccent
                    val staggerY = if (!isRunning && rankIdx >= visibleLaneCount) (-((rankIdx % 2) * 10)).dp else 0.dp

                    // Foto profil bulat asli tepat menempel di atas leher karakter pelari
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier.offset {
                            @Suppress("UNUSED_EXPRESSION")
                            frameTick
                            val camX = cameraWorldX()
                            val worldP = if (status == RaceStatus.LOBBY || status == RaceStatus.COUNTDOWN) {
                                0f
                            } else {
                                (smoothedProgressByKey[runner.userKey] ?: runner.progress).coerceIn(0f, 1f)
                            }
                            val px = runnerScreenX(worldP, camX)
                            val py = runnerScreenY(slot.yFraction)
                            val spriteH = (baseSpriteHeightDp.toPx() * 1.08f).coerceIn(22.dp.toPx(), baseSpriteHeightDp.toPx() * 1.18f)
                            val spriteTopY = (py - spriteH * 0.80f).coerceAtLeast(2f)
                            val headPx = headSizeDp.toPx()
                            val crownExtra = if (runner.isHost) 10.dp.toPx() else 0f
                            val headX = if (px < -32f || px > totalWidthPx + 48f) {
                                -400.dp.toPx()
                            } else {
                                px + spriteH * 0.08f - headPx * 0.5f
                            }
                            val headY = spriteTopY + spriteH * 0.02f - crownExtra
                            IntOffset(x = headX.roundToInt(), y = headY.roundToInt())
                        }
                    ) {
                        val isTurboActive = runner.isBoosted || runner.isCrowdBoosted
                        val avatarRing = when {
                            runner.isShielded -> Color(0xFF80F2FF)
                            isTurboActive -> Color(0xFFFF6D00)
                            else -> headRingColor
                        }
                        Box(contentAlignment = Alignment.TopCenter) {
                            RunnerAvatarBadge(
                                avatarUrl = runner.avatarUrl,
                                username = runner.username,
                                fallbackColor = if (runner.isHost) Color(0xFF8C1D18) else runnerColor,
                                ringColor = if (runner.isFrozen) Color(0xFF81D4FA) else avatarRing,
                                ringWidth = if (runner.isHost || rankNumber == 1 || isTurboActive || runner.isFrozen) 2.4.dp else 1.6.dp,
                                sizeDp = headSizeDp,
                                modifier = Modifier
                                    .then(if (runner.isHost) Modifier.padding(top = 8.dp) else Modifier)
                                    .graphicsLayer {
                                        val s = if (isTurboActive) 1.12f else 1.0f
                                        scaleX = s
                                        scaleY = s
                                        if (runner.activeDebuffKind == SabotageEffectKind.BANANA && runner.isSlowed) {
                                            rotationZ = sin(animClockSec * 16f) * 16f
                                        }
                                    }
                            )
                            if (runner.isFrozen) {
                                Box(
                                    modifier = Modifier
                                        .then(if (runner.isHost) Modifier.padding(top = 8.dp) else Modifier)
                                        .size(headSizeDp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF4FC3F7).copy(alpha = 0.42f))
                                        .border(1.8.dp, Color(0xFFE1F5FE), CircleShape)
                                )
                            }
                            if (runner.isHost) {
                                BroadcastGoldCrown(modifier = Modifier.size(width = 18.dp, height = 11.dp))
                            }
                            if (runner.isShielded || isTurboActive) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (runner.isShielded) Color(0xFF006064) else Color(0xFFD84315),
                                    border = BorderStroke(1.dp, Color.White),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .offset(x = 4.dp, y = 2.dp)
                                        .size(14.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (runner.isShielded) "🛡" else "🔥",
                                            fontSize = 7.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Label kompak gelap melayang "#1 @nickname (805m)"
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF10151E).copy(alpha = 0.88f),
                        border = BorderStroke(
                            width = if (rankNumber == 1 || runner.isHost) 1.2.dp else 0.8.dp,
                            color = headRingColor.copy(alpha = 0.9f)
                        ),
                        shadowElevation = 4.dp,
                        modifier = Modifier.offset {
                            @Suppress("UNUSED_EXPRESSION")
                            frameTick
                            val camX = cameraWorldX()
                            val worldP = if (status == RaceStatus.LOBBY || status == RaceStatus.COUNTDOWN) {
                                0f
                            } else {
                                (smoothedProgressByKey[runner.userKey] ?: runner.progress).coerceIn(0f, 1f)
                            }
                            val px = runnerScreenX(worldP, camX)
                            val py = runnerScreenY(slot.yFraction)
                            val spriteH = (baseSpriteHeightDp.toPx() * 1.08f).coerceIn(22.dp.toPx(), baseSpriteHeightDp.toPx() * 1.18f)
                            val spriteTopY = (py - spriteH * 0.80f).coerceAtLeast(2f)
                            val crownOffset = if (runner.isHost) 12.dp.toPx() else 0f
                            val labelX = if (px < -16f || px > totalWidthPx + 80f) {
                                -400.dp.toPx()
                            } else {
                                (px - 44.dp.toPx()).coerceIn(6.dp.toPx(), (totalWidthPx - 118.dp.toPx()).coerceAtLeast(6.dp.toPx()))
                            }
                            val minLabelTopPx = maxOf(88.dp.toPx(), trackTopY - 52.dp.toPx())
                            val labelY = (spriteTopY - 16.dp.toPx() - crownOffset + staggerY.toPx())
                                .coerceIn(minLabelTopPx, (trackHeightPx - 18.dp.toPx()).coerceAtLeast(minLabelTopPx))
                            IntOffset(x = labelX.roundToInt(), y = labelY.roundToInt())
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(start = 2.dp, end = 5.dp, top = 1.dp, bottom = 1.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = rankPillBg
                            ) {
                                Text(
                                    text = "#$rankNumber",
                                    fontSize = 6.8.sp,
                                    fontWeight = FontWeight.Black,
                                    color = rankPillFg,
                                    modifier = Modifier.padding(horizontal = 3.5.dp, vertical = 0.5.dp)
                                )
                            }
                            Text(
                                text = "@${runner.username.removePrefix("@")} (${runnerMeters}m)",
                                fontSize = 6.8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (runner.isHost) Color(0xFFFFE082) else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 88.dp)
                            )
                            if (runner.winStreak >= 2) {
                                Text(
                                    text = "🔥 ${runner.winStreak}x",
                                    fontSize = 6.4.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFFAB40),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 4. Label ringan tanpa avatar untuk pelari boost/crowd-boost/stun di luar Top 10 (maks 6)
            extraBoostedRunners.forEach { runner ->
                val slot = slotByKey[runner.userKey] ?: return@forEach
                val rankPrefix = if (slot.rankNumber > 0) "#${slot.rankNumber} " else ""
                key("extra_${runner.userKey}") {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = when {
                            runner.isStunned -> LiveRed.copy(alpha = 0.90f)
                            runner.isShielded -> Color(0xFF006064).copy(alpha = 0.92f)
                            runner.isCrowdBoosted && !runner.isBoosted -> Color(0xFFFF6D00).copy(alpha = 0.94f)
                            else -> Color(0xFFE65100).copy(alpha = 0.92f)
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                runner.isShielded -> Color(0xFF80F2FF)
                                runner.isCrowdBoosted && !runner.isBoosted -> Color(0xFFFFEA00)
                                else -> Color(0xFFFFF176)
                            }
                        ),
                        modifier = Modifier.offset {
                            @Suppress("UNUSED_EXPRESSION")
                            frameTick
                            val camX = cameraWorldX()
                            val worldP = (smoothedProgressByKey[runner.userKey] ?: runner.progress).coerceIn(0f, 1f)
                            val px = runnerScreenX(worldP, camX)
                            val py = runnerScreenY(slot.yFraction)
                            val spriteH = (baseSpriteHeightDp.toPx() * 1.08f).coerceIn(22.dp.toPx(), baseSpriteHeightDp.toPx() * 1.18f)
                            val minPillTopPx = maxOf(88.dp.toPx(), trackTopY - 52.dp.toPx())
                            val pillTopY = (py - spriteH * 0.80f - 17.dp.toPx())
                                .coerceIn(minPillTopPx, (trackHeightPx - 18.dp.toPx()).coerceAtLeast(minPillTopPx))
                            val pillX = if (px < -16f || px > totalWidthPx + 80f) {
                                (-400.dp.toPx())
                            } else {
                                (px - 54.dp.toPx()).coerceIn(2f, (totalWidthPx - 114.dp.toPx()).coerceAtLeast(2f))
                            }
                            IntOffset(x = pillX.roundToInt(), y = pillTopY.roundToInt())
                        }
                    ) {
                        Text(
                            text = when {
                                runner.isStunned -> "${rankPrefix}💫 @${runner.username.removePrefix("@")}"
                                runner.isShielded && !runner.isBoosted && !runner.isCrowdBoosted -> {
                                    val secsLeft = ceil(runner.shieldRemainingSeconds.toDouble()).toInt().coerceAtLeast(1)
                                    "${rankPrefix}🛡️ ${secsLeft}d • @${runner.username.removePrefix("@")}"
                                }
                                runner.isCrowdBoosted && !runner.isBoosted -> {
                                    "${rankPrefix}⚡ +BOOST • @${runner.username.removePrefix("@")}"
                                }
                                else -> {
                                    val boostIcon = if (runner.boostKind == 2) "🌸" else "🌹"
                                    val crowdTag = if (runner.isCrowdBoosted) "⚡" else ""
                                    val shieldPrefix = if (runner.isShielded) "🛡️" else ""
                                    val secsLeft = ceil(runner.boostRemainingSeconds.toDouble()).toInt().coerceAtLeast(1)
                                    "$rankPrefix$crowdTag$shieldPrefix$boostIcon ${stringResource(R.string.race_speed_boost_badge, secsLeft)} • @${runner.username.removePrefix("@")}"
                                }
                            },
                            fontSize = 6.5.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFFFDE7),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                .widthIn(max = 122.dp)
                        )
                    }
                }
            }

            // 4b. Teks popup singkat di atas kepala pelari saat mendapat efek Mystery Box / terkena rintangan
            val activePopupRunners = remember(allParticipants, isRunning) {
                if (!isRunning) emptyList() else allParticipants.filter { it.hasEffectPopup }.take(10)
            }
            activePopupRunners.forEach { runner ->
                val slot = slotByKey[runner.userKey] ?: return@forEach
                val popupText = runner.effectPopupText ?: return@forEach
                key("popup_${runner.userKey}_${runner.effectPopupKind}") {
                    val bgColor = when (runner.effectPopupKind) {
                        RunnerEffectPopupKind.TURBO -> Color(0xFFFF6D00)
                        RunnerEffectPopupKind.SHIELD -> Color(0xFF006064)
                        RunnerEffectPopupKind.SLIP -> Color(0xFFC62828)
                        RunnerEffectPopupKind.BOOM -> BroadcastRedAccent
                        RunnerEffectPopupKind.ZAP -> Color(0xFF0288D1)
                        RunnerEffectPopupKind.BANANA -> Color(0xFFF9A825)
                        RunnerEffectPopupKind.ICE -> Color(0xFF0277BD)
                        RunnerEffectPopupKind.WIND -> Color(0xFF455A64)
                        RunnerEffectPopupKind.MUD -> Color(0xFF5D4037)
                        RunnerEffectPopupKind.ROCK -> Color(0xFF616161)
                        RunnerEffectPopupKind.GLUE -> Color(0xFF9E9D24)
                        RunnerEffectPopupKind.SMOKE -> Color(0xFF37474F)
                        RunnerEffectPopupKind.HAMMER -> Color(0xFFD50000)
                        RunnerEffectPopupKind.NONE -> Color(0xFF263238)
                    }
                    val borderColor = when (runner.effectPopupKind) {
                        RunnerEffectPopupKind.TURBO -> Color(0xFFFFEA00)
                        RunnerEffectPopupKind.SHIELD -> Color(0xFF80F2FF)
                        RunnerEffectPopupKind.SLIP -> Color(0xFFFFE082)
                        RunnerEffectPopupKind.BOOM -> Color(0xFFFFEA00)
                        RunnerEffectPopupKind.ZAP -> Color(0xFFE1F5FE)
                        RunnerEffectPopupKind.BANANA -> Color(0xFFFFF59D)
                        RunnerEffectPopupKind.ICE -> Color(0xFFE1F5FE)
                        RunnerEffectPopupKind.WIND -> Color(0xFFECEFF1)
                        RunnerEffectPopupKind.MUD -> Color(0xFFD7CCC8)
                        RunnerEffectPopupKind.ROCK -> Color(0xFFE0E0E0)
                        RunnerEffectPopupKind.GLUE -> Color(0xFFFFFDE7)
                        RunnerEffectPopupKind.SMOKE -> Color(0xFFCFD8DC)
                        RunnerEffectPopupKind.HAMMER -> Color(0xFFFFEA00)
                        RunnerEffectPopupKind.NONE -> Color.White
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = bgColor.copy(alpha = 0.96f),
                        border = BorderStroke(1.3.dp, borderColor),
                        shadowElevation = 6.dp,
                        modifier = Modifier.offset {
                            @Suppress("UNUSED_EXPRESSION")
                            frameTick
                            val camX = cameraWorldX()
                            val worldP = (smoothedProgressByKey[runner.userKey] ?: runner.progress).coerceIn(0f, 1f)
                            val px = runnerScreenX(worldP, camX)
                            val py = runnerScreenY(slot.yFraction)
                            val spriteH = (baseSpriteHeightDp.toPx() * 1.08f).coerceIn(22.dp.toPx(), baseSpriteHeightDp.toPx() * 1.18f)
                            val spriteTopY = (py - spriteH * 0.80f).coerceAtLeast(2f)
                            val hasPillBelow = slot.isTop10 || runner.isBoosted || runner.isShielded || runner.isStunned || runner.isCrowdBoosted
                            val clearancePx = if (hasPillBelow) 35.dp.toPx() else 18.dp.toPx()
                            val risePx = ((2.2f - runner.effectPopupRemainingSeconds.coerceIn(0f, 2.2f)) * 5.dp.toPx()).coerceAtLeast(0f)
                            val popupY = (spriteTopY - clearancePx - risePx)
                                .coerceIn(2f, (trackHeightPx - 18.dp.toPx()).coerceAtLeast(2f))
                            val popupX = if (px < -16f || px > totalWidthPx + 80f) {
                                (-400.dp.toPx())
                            } else {
                                (px - 52.dp.toPx()).coerceIn(2f, (totalWidthPx - 110.dp.toPx()).coerceAtLeast(2f))
                            }
                            IntOffset(x = popupX.roundToInt(), y = popupY.roundToInt())
                        }
                    ) {
                        Text(
                            text = popupText,
                            fontSize = 7.8.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFFFDE7),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp)
                        )
                    }
                }
            }

            // 5. Hujan konfeti meriah saat pelari terdepan memasuki 15% terakhir (Lap terakhir!)
            if (isFinalLapStretch) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    @Suppress("UNUSED_EXPRESSION")
                    frameTick
                    drawFinishConfettiShower(animClockSec = animClockSec, count = 24)
                }
            }

            // 6. Jejak asap roket & crosshair target merah berkedip saat roket menukik
            if (rockets.isNotEmpty()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val trackH = size.height
                    rockets.forEach { rocket ->
                        val p = rocket.flightProgress.coerceIn(0f, 1f)
                        val trailSteps = 22
                        for (s in 1..trailSteps) {
                            val tp = (p - s * 0.011f).coerceAtLeast(0f)
                            if (tp <= 0.004f || tp >= p) continue
                            val pt = computeCinematicRocketPoint(rocket, tp)
                            val px = pt.first * size.width
                            val py = pt.second * trackH
                            val age = s.toFloat() / trailSteps
                            val puffColor = if (s % 3 == 0) Color(0xFFCFD8DC) else Color.White
                            drawCircle(
                                color = puffColor.copy(alpha = (1f - age) * 0.78f),
                                radius = (6.dp.toPx() + age * 19.dp.toPx()),
                                center = Offset(px, py)
                            )
                        }

                        if (p >= 0.78f) {
                            val tx = rocket.targetNormalizedX * size.width
                            val ty = rocket.targetNormalizedY * trackH
                            val diveRatio = ((p - 0.78f) / 0.22f).coerceIn(0f, 1f)
                            val pulse = 0.85f + 0.18f * sin(diveRatio * PI * 6.0).toFloat()
                            val outerR = (38.dp.toPx() * (1.28f - 0.36f * diveRatio)) * pulse
                            val innerR = outerR * 0.48f
                            drawCircle(
                                color = LiveRed.copy(alpha = 0.22f + 0.18f * diveRatio),
                                radius = outerR,
                                center = Offset(tx, ty)
                            )
                            drawCircle(
                                color = LiveRed,
                                radius = outerR,
                                center = Offset(tx, ty),
                                style = crosshairStroke
                            )
                            drawCircle(
                                color = Color(0xFFFFEA00),
                                radius = innerR,
                                center = Offset(tx, ty),
                                style = crosshairInnerStroke
                            )
                            val tick = outerR * 1.28f
                            drawLine(LiveRed, Offset(tx - tick, ty), Offset(tx + tick, ty), strokeWidth = 3f)
                            drawLine(LiveRed, Offset(tx, ty - tick), Offset(tx, ty + tick), strokeWidth = 3f)
                        }
                    }
                }
            }

            // 7. Proyektil Bom Roket (Gift Donat)
            rockets.forEach { rocket ->
                val p = rocket.flightProgress.coerceIn(0f, 1f)
                val curPt = computeCinematicRocketPoint(rocket, p)
                val nextP = (p + 0.015f).coerceAtMost(1f)
                val nextPt = computeCinematicRocketPoint(rocket, nextP)

                val curX = curPt.first * totalWidthPx
                val curY = curPt.second * trackHeightPx
                val nextX = nextPt.first * totalWidthPx
                val nextY = nextPt.second * trackHeightPx
                val angleDeg = (atan2(nextY - curY, nextX - curX) * (180.0 / PI)).toFloat()

                val rocketW = 104.dp
                val rocketH = 54.dp
                RaceRocketProjectileView(
                    flightProgress = p,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (curX - (rocketW / 2).toPx()).roundToInt(),
                                y = (curY - (rocketH / 2).toPx()).roundToInt()
                            )
                        }
                        .size(width = rocketW, height = rocketH)
                        .graphicsLayer {
                            rotationZ = angleDeg
                        }
                )
            }

            // 8. Animasi ledakan besar saat roket mengenai lintasan lurus
            explosions.forEach { blast ->
                val blastSize = 220.dp
                val bx = blast.centerNormalizedX * totalWidthPx
                val by = blast.centerNormalizedY * trackHeightPx
                RaceExplosionEffectView(
                    progress = blast.progress,
                    seed = blast.seed,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (bx - (blastSize / 2).toPx()).roundToInt(),
                                y = (by - (blastSize / 2).toPx()).roundToInt()
                            )
                        }
                        .size(blastSize)
                )
            }
            // 8b. Animasi Sabotase Komentar "bom" (lempar bom + BOOM!) & "petir" (sambar petir + ZAP!)
            if (sabotages.isNotEmpty()) {
                val boomPaint = remember(density) {
                    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = android.graphics.Paint.Align.CENTER
                        color = android.graphics.Color.rgb(255, 253, 231)
                        setShadowLayer(4f, 0f, 2f, android.graphics.Color.BLACK)
                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                    }
                }
                val zapPaint = remember(density) {
                    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = android.graphics.Paint.Align.CENTER
                        color = android.graphics.Color.rgb(225, 245, 254)
                        setShadowLayer(6f, 0f, 0f, android.graphics.Color.rgb(0, 176, 255))
                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                    }
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    @Suppress("UNUSED_EXPRESSION")
                    frameTick
                    val camX = cameraWorldX()
                    sabotages.forEach { sab ->
                        val slot = slotByKey[sab.targetUserKey]
                        val targetProg = smoothedProgressByKey[sab.targetUserKey] ?: sab.targetProgress
                        val tx = runnerScreenX(targetProg, camX)
                        val ty = runnerScreenY(slot?.yFraction ?: ((sab.targetLaneIndex.mod(visibleLaneCount) + 0.5f) / visibleLaneCount))
                        when (sab.kind) {
                            SabotageEffectKind.BOMB -> drawBroadcastBombArc(
                                targetX = tx,
                                targetY = ty - 14.dp.toPx(),
                                progress = sab.progress,
                                boomPaint = boomPaint
                            )
                            SabotageEffectKind.LIGHTNING -> drawBroadcastLightningStrike(
                                targetX = tx,
                                targetY = ty,
                                progress = sab.progress,
                                zapPaint = zapPaint
                            )
                            SabotageEffectKind.BANANA -> drawBroadcastBananaPeel(
                                targetX = tx,
                                targetY = ty,
                                progress = sab.progress,
                                labelPaint = boomPaint
                            )
                            SabotageEffectKind.ICE -> drawBroadcastIceFreeze(
                                targetX = tx,
                                targetY = ty,
                                progress = sab.progress,
                                labelPaint = zapPaint
                            )
                            SabotageEffectKind.WIND -> drawBroadcastWindGust(
                                targetX = tx,
                                targetY = ty,
                                progress = sab.progress,
                                labelPaint = zapPaint
                            )
                            SabotageEffectKind.MUD -> drawBroadcastMudSplash(
                                targetX = tx,
                                targetY = ty,
                                progress = sab.progress,
                                labelPaint = boomPaint
                            )
                            SabotageEffectKind.ROCK -> drawBroadcastFallingRock(
                                targetX = tx,
                                targetY = ty,
                                progress = sab.progress,
                                labelPaint = boomPaint
                            )
                            SabotageEffectKind.GLUE -> drawBroadcastGlueSplash(
                                targetX = tx,
                                targetY = ty,
                                progress = sab.progress,
                                labelPaint = boomPaint
                            )
                            SabotageEffectKind.SMOKE -> drawBroadcastSmokeBomb(
                                targetX = tx,
                                targetY = ty,
                                progress = sab.progress,
                                labelPaint = zapPaint
                            )
                            SabotageEffectKind.HAMMER -> drawBroadcastCartoonHammer(
                                targetX = tx,
                                targetY = ty,
                                progress = sab.progress,
                                labelPaint = boomPaint
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RunnerAvatarBadge(
    avatarUrl: String,
    username: String,
    fallbackColor: Color,
    ringColor: Color = Color.White,
    ringWidth: Dp = 1.4.dp,
    sizeDp: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val initial = remember(username) {
        username.removePrefix("@").take(1).uppercase().ifBlank { "?" }
    }
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(fallbackColor)
            .border(ringWidth, ringColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            fontSize = (sizeDp.value * 0.42f).sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        if (avatarUrl.isNotBlank()) {
            val request = remember(avatarUrl, context) {
                buildAvatarImageRequest(
                    context = context,
                    avatarUrl = avatarUrl,
                    sizePx = 96,
                    crossfade = false
                )
            }
            AsyncImage(
                model = request,
                contentDescription = stringResource(R.string.cd_user_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun RacePackMinimapBar(
    top10Participants: List<RaceParticipant>,
    trailingDots: List<TrailingDotSample>,
    trailingCount: Int,
    totalLaps: Int = RACE_TOTAL_LAPS
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = ScoreboardFrameDark.copy(alpha = 0.70f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp)
            .testTag("race_pack_minimap_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.race_trailing_dots_hint, trailingCount),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFF3C4),
                maxLines = 1
            )
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
            ) {
                val trackY = size.height / 2f
                val padX = 4.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(10f)

                // Garis lintasan mini
                drawLine(
                    color = Color.White.copy(alpha = 0.25f),
                    start = Offset(padX, trackY),
                    end = Offset(padX + usableW, trackY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Garis pemisah tiap putaran (Lap 1..5)
                val safeLaps = totalLaps.coerceAtLeast(1)
                for (lapIdx in 1 until safeLaps) {
                    val lx = padX + (lapIdx.toFloat() / safeLaps) * usableW
                    drawLine(
                        color = Color.White.copy(alpha = 0.45f),
                        start = Offset(lx, 2.dp.toPx()),
                        end = Offset(lx, size.height - 2.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Garis finis mini di ujung kanan
                drawLine(
                    color = GiftGold.copy(alpha = 0.9f),
                    start = Offset(padX + usableW, 1.dp.toPx()),
                    end = Offset(padX + usableW, size.height - 1.dp.toPx()),
                    strokeWidth = 2.dp.toPx()
                )

                // Titik kecil untuk peserta di luar Top 10 (dibatasi maksimal 50 titik untuk 60fps)
                val smallRadius = 2.2.dp.toPx()
                for (i in trailingDots.indices) {
                    val sample = trailingDots[i]
                    val x = padX + sample.progress.coerceIn(0f, 1f) * usableW
                    val jitterY = ((i % 3) - 1) * 2.dp.toPx()
                    drawCircle(
                        color = Color(sample.colorHex).copy(alpha = 0.85f),
                        radius = smallRadius,
                        center = Offset(x, trackY + jitterY)
                    )
                }

                // Titik besar berbingkai putih untuk Top 10 agar posisi terdepan langsung terlihat
                val leaderRadius = 3.4.dp.toPx()
                for (i in top10Participants.indices.reversed()) {
                    val runner = top10Participants[i]
                    val x = padX + runner.progress.coerceIn(0f, 1f) * usableW
                    drawCircle(
                        color = Color.White,
                        radius = leaderRadius + 1.dp.toPx(),
                        center = Offset(x, trackY)
                    )
                    drawCircle(
                        color = if (i == 0) GiftGold else Color(runner.colorHex),
                        radius = leaderRadius,
                        center = Offset(x, trackY)
                    )
                }
            }
        }
    }
}

private val stadiumConfettiPalette = listOf(
    Color(0xFFFF5252),
    Color(0xFFFFD740),
    Color(0xFF40C4FF),
    Color(0xFF69F0AE),
    Color(0xFFFF80AB),
    Color(0xFFFFAB40)
)

@Composable
private fun StadiumGrandstandBackdropCanvas(
    animClockSec: Float,
    frameTick: Long,
    modifier: Modifier = Modifier
) {
    val flagPath = remember { Path() }
    val beamPath = remember { Path() }
    Canvas(modifier = modifier) {
        @Suppress("UNUSED_EXPRESSION")
        frameTick
        val w = size.width
        val h = size.height

        // 1. Langit & tribun stadion bertingkat semi-transparan agar tetap tembus kamera
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF456982).copy(alpha = 0.62f),
                    Color(0xFF60829A).copy(alpha = 0.68f)
                )
            )
        )
        // Tribun atas & tribun bawah
        drawRect(
            color = Color(0xFF344955).copy(alpha = 0.72f),
            topLeft = Offset(0f, h * 0.20f),
            size = Size(w, h * 0.42f)
        )
        drawRect(
            color = Color(0xFF263842).copy(alpha = 0.76f),
            topLeft = Offset(0f, h * 0.62f),
            size = Size(w, h * 0.38f)
        )
        // Garis pembatas pagar tribun putih
        drawLine(Color.White.copy(alpha = 0.55f), Offset(0f, h * 0.20f), Offset(w, h * 0.20f), strokeWidth = 1.6f)
        drawLine(Color.White.copy(alpha = 0.65f), Offset(0f, h * 0.62f), Offset(w, h * 0.62f), strokeWidth = 1.8f)

        // 2. Lampu sorot stadion kiri & kanan + berkas cahaya diagonal
        val towerPositions = floatArrayOf(w * 0.14f, w * 0.80f)
        for (idx in towerPositions.indices) {
            val tx = towerPositions[idx]
            val beamTargetX = if (idx == 0) tx + w * 0.18f else tx - w * 0.16f
            beamPath.reset()
            beamPath.moveTo(tx - 10f, h * 0.18f)
            beamPath.lineTo(tx + 10f, h * 0.18f)
            beamPath.lineTo(beamTargetX + 34f, h)
            beamPath.lineTo(beamTargetX - 34f, h)
            beamPath.close()
            drawPath(beamPath, Color(0xFFFFF9C4).copy(alpha = 0.14f))

            drawRoundRect(
                color = Color(0xFF1E2930),
                topLeft = Offset(tx - 13f, 2f),
                size = Size(26f, 11f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            for (b in 0..3) {
                drawCircle(
                    color = Color(0xFFFFF59D),
                    radius = 2.0f,
                    center = Offset(tx - 9f + b * 6f, 7.5f)
                )
            }
        }

        // 3. Penonton tribun warna-warni bersorak naik-turun
        val cols = (w / 11.dp.toPx()).toInt().coerceIn(18, 60)
        val colStep = w / cols.toFloat()
        for (row in 0..1) {
            val baseRowY = if (row == 0) h * 0.44f else h * 0.82f
            for (c in 0 until cols) {
                val color = stadiumConfettiPalette[(c * 3 + row * 2) % stadiumConfettiPalette.size]
                val cheerBob = sin(animClockSec * 7.5f + c * 0.9f + row) * 1.8f
                val cx = (c + 0.5f) * colStep
                val cy = baseRowY + cheerBob
                drawCircle(color = color, radius = 3.2f, center = Offset(cx, cy))
                drawCircle(color = Color(0xFFFFD8BD), radius = 1.9f, center = Offset(cx, cy - 3.6f))
            }
        }

        // 4. Bendera & spanduk warna-warni berkibar di pagar tribun
        val flagCount = 6
        for (f in 0 until flagCount) {
            val fx = w * (0.10f + f * 0.15f)
            val flagColor = stadiumConfettiPalette[f % stadiumConfettiPalette.size]
            val wave = sin(animClockSec * 6f + f) * 2.2f
            drawLine(Color.White, Offset(fx, h * 0.62f), Offset(fx, h * 0.28f), strokeWidth = 1.4f)
            flagPath.reset()
            flagPath.moveTo(fx, h * 0.28f)
            flagPath.lineTo(fx + 12f, h * 0.34f + wave)
            flagPath.lineTo(fx, h * 0.42f)
            flagPath.close()
            drawPath(flagPath, flagColor)
        }

        // 5. Konfeti tipis di bagian langit tribun
        drawFinishConfettiShower(animClockSec = animClockSec, count = 14)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFinishConfettiShower(
    animClockSec: Float,
    count: Int
) {
    val w = size.width
    val h = size.height
    for (i in 0 until count) {
        val seedX = ((i * 73 + 19) % 100) / 100f
        val speed = 0.22f + ((i * 29) % 10) * 0.032f
        val fallFrac = (animClockSec * speed + (i * 0.137f)) % 1f
        val sway = sin(animClockSec * 4.2f + i * 1.3f) * 8.dp.toPx()
        val cx = (seedX * w + sway).coerceIn(4f, (w - 4f).coerceAtLeast(4f))
        val cy = fallFrac * h
        val color = stadiumConfettiPalette[i % stadiumConfettiPalette.size]
        if (i % 2 == 0) {
            drawRect(
                color = color.copy(alpha = 0.90f),
                topLeft = Offset(cx - 2.5f, cy - 1.5f),
                size = Size(5.5f, 3.2f)
            )
        } else {
            drawCircle(
                color = color.copy(alpha = 0.88f),
                radius = 2.4f,
                center = Offset(cx, cy)
            )
        }
    }
}

@Composable
private fun FinishArchBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(width = 78.dp, height = 56.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pillarW = 9.dp.toPx()
            val topY = 14.dp.toPx()
            val rows = 8
            val rowH = (h - topY) / rows.toFloat()
            val cols = 2
            val colW = pillarW / cols.toFloat()

            // Tiang kiri & kanan bergaris papan catur hitam-putih
            listOf(4.dp.toPx(), w - 4.dp.toPx() - pillarW).forEach { px ->
                drawRect(
                    color = Color(0xFF0E141E),
                    topLeft = Offset(px - 1f, topY - 1f),
                    size = Size(pillarW + 2f, h - topY + 2f)
                )
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        drawRect(
                            color = if ((r + c) % 2 == 0) Color.White else Color(0xFF141B24),
                            topLeft = Offset(px + c * colW, topY + r * rowH),
                            size = Size(colW + 0.3f, rowH + 0.3f)
                        )
                    }
                }
            }

            // Palang atas papan FINISH
            drawLine(
                color = Color(0xFFCFD8DC),
                start = Offset(3.dp.toPx(), topY),
                end = Offset(w - 3.dp.toPx(), topY),
                strokeWidth = 2.dp.toPx()
            )
        }
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color(0xFF0F1622),
            border = BorderStroke(1.3.dp, Color(0xFFE2E8F0)),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 0.dp)
        ) {
            Text(
                text = stringResource(R.string.race_finish_arch),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.1.sp,
                color = GiftGold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun RaceBottomInfoAndControls(
    state: RaceGameUiState,
    isRunning: Boolean,
    isCountdown: Boolean,
    isFinished: Boolean,
    onToggleRegistrationMode: () -> Unit,
    onStartRace: () -> Unit,
    onStartNewRound: () -> Unit,
    onOpenSettings: () -> Unit,
    onResetRace: () -> Unit
) {
    val isAutoJoinMode = state.settings.registrationMode == RaceRegistrationMode.AUTO_JOIN

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Quick toggle mode + info pills berdampingan dalam 1 baris agar hemat ruang vertikal di landscape
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onToggleRegistrationMode,
                shape = RoundedCornerShape(8.dp),
                color = if (isAutoJoinMode) {
                    ConnectedGreen.copy(alpha = 0.24f)
                } else {
                    LoveOrangeColor.copy(alpha = 0.24f)
                },
                border = BorderStroke(
                    1.2.dp,
                    if (isAutoJoinMode) ConnectedGreen else LoveOrangeColor
                ),
                modifier = Modifier.testTag("race_quick_registration_mode_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HowToReg,
                        contentDescription = stringResource(R.string.cd_toggle_registration_mode),
                        tint = if (isAutoJoinMode) ConnectedGreen else LoveOrangeColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isAutoJoinMode) {
                            stringResource(R.string.race_quick_mode_auto)
                        } else {
                            stringResource(R.string.race_quick_mode_strict, state.settings.entryGiftName)
                        },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isAutoJoinMode) Color(0xFFA7F3D0) else Color(0xFFFFE0B2),
                        maxLines = 1
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ScoreboardFrameDark.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isAutoJoinMode) Icons.Rounded.Groups else Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = if (isAutoJoinMode) ConnectedGreen else LoveOrangeColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isAutoJoinMode) {
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = Color(0xFFA7F3D0), fontWeight = FontWeight.ExtraBold)) {
                                    append(stringResource(R.string.race_info_auto_entry))
                                }
                            }
                        } else {
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = Color.White)) {
                                    append("Follow + ")
                                    append(stringResource(R.string.race_info_entry_prefix))
                                }
                                withStyle(SpanStyle(color = LoveOrangeColor, fontWeight = FontWeight.ExtraBold)) {
                                    append("[${state.settings.entryGiftName}]")
                                }
                                withStyle(SpanStyle(color = Color.White)) {
                                    append(stringResource(R.string.race_info_entry_suffix))
                                }
                            }
                        },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ScoreboardFrameDark.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFlorist,
                        contentDescription = null,
                        tint = TikTokRose,
                        modifier = Modifier.size(13.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = GiftGold,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.race_info_boost,
                            state.settings.boost1GiftName,
                            state.settings.boost2GiftName,
                            state.settings.rocketGiftName
                        ),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Panel Kontrol Rapi: Mulai Lomba, Pengaturan Game, Reset
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ControlPanelBg.copy(alpha = 0.76f),
            border = BorderStroke(1.5.dp, ScoreboardFrameBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = if (isFinished) onStartNewRound else onStartRace,
                    enabled = !isRunning && !isCountdown,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isFinished) GiftGold else ControlBtnBg,
                        contentColor = if (isFinished) ScoreboardFrameDark else Color.White,
                        disabledContainerColor = if (isCountdown) {
                            GiftGold.copy(alpha = 0.35f)
                        } else {
                            ConnectedGreen.copy(alpha = 0.35f)
                        },
                        disabledContentColor = Color.White
                    ),
                    border = BorderStroke(
                        1.dp,
                        when {
                            isCountdown -> GiftGold
                            isRunning -> ConnectedGreen
                            else -> Color.White.copy(alpha = 0.25f)
                        }
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .heightIn(min = 48.dp)
                        .testTag("race_start_button")
                ) {
                    Icon(
                        imageVector = if (isFinished) Icons.Rounded.EmojiEvents else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when {
                            isFinished && state.roundPhase == RaceRoundPhase.ROUND_RESULT ->
                                "Lanjut Ronde ${(state.currentRound + 1).coerceAtMost(3)}"
                            isFinished ->
                                stringResource(R.string.race_btn_play_again)
                            isCountdown ->
                                stringResource(R.string.race_status_countdown)
                            isRunning ->
                                stringResource(R.string.race_status_running)
                            else ->
                                stringResource(R.string.race_btn_start)
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ControlBtnBg,
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.5f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1.15f)
                        .heightIn(min = 48.dp)
                        .testTag("race_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_race_settings),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.race_btn_settings_full),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onResetRace,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ControlBtnBg,
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("race_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.race_btn_reset),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = stringResource(R.string.race_btn_reset),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun RaceGuideMarqueeBar(
    registrationMode: RaceRegistrationMode,
    entryGiftName: String,
    boost1GiftName: String,
    boost2GiftName: String,
    rocketGiftName: String,
    modifier: Modifier = Modifier
) {
    val boost1Display = if (boost1GiftName.equals("Rose", ignoreCase = true)) {
        "Mawar"
    } else {
        boost1GiftName
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = BroadcastPanelDark.copy(alpha = 0.90f),
        border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.16f)),
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("race_guide_marquee_bar")
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                        append("🏃 Komen angka (1/2/3) = Dukung Pelari • Tap-tap layar = Lari Cepat • Ganggu Pelari: ketik \"bom\", \"petir\", \"pisang\", \"es\", \"angin\", \"lumpur\", \"batu\", \"lem\", \"asap\", \"palu\" • ")
                    }
                    withStyle(SpanStyle(color = BroadcastGoldAccent, fontWeight = FontWeight.ExtraBold)) {
                        append("$boost1Display = Turbo Api / Revive")
                    }
                    withStyle(SpanStyle(color = Color(0xFFB2F5EA), fontWeight = FontWeight.Bold)) {
                        append(" • Peserta baru masuk Tribun dulu sampai Ronde 3 selesai!")
                    }
                },
                fontSize = 9.5.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.basicMarquee(
                    iterations = Int.MAX_VALUE,
                    velocity = 42.dp
                )
            )
        }
    }
}

@Composable
private fun RaceBoomPopupBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFD50000).copy(alpha = 0.94f),
        border = BorderStroke(2.5.dp, Color(0xFFFFEA00)),
        shadowElevation = 14.dp,
        modifier = modifier.testTag("race_boom_popup_banner")
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFFB71C1C), Color(0xFFFF3D00), Color(0xFFFF6D00))
                    )
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = Color(0xFFFFF176),
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFFFFFDE7),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RaceRoundTransitionOverlay(
    completedRound: Int,
    bannerTitle: String,
    bannerSubtitle: String,
    qualifiers: List<RaceParticipant>,
    countdownSeconds: Int,
    onContinueNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nextRound = (completedRound + 1).coerceIn(2, 3)
    val accentColor = if (nextRound == 3) GiftGold else TikTokCyan
    val context = LocalContext.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF07111A).copy(alpha = 0.78f))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
            .testTag("race_round_transition_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF111D29).copy(alpha = 0.94f),
            border = BorderStroke(2.dp, Brush.horizontalGradient(listOf(GiftGold, accentColor, GiftGold))),
            shadowElevation = 20.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = GiftGold,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = bannerTitle,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        color = GiftGold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (bannerSubtitle.isNotBlank()) {
                    Text(
                        text = bannerSubtitle,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFE2E8F0),
                        textAlign = TextAlign.Center
                    )
                }

                Text(
                    text = stringResource(R.string.race_round_qualifiers_title, nextRound),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = accentColor
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    qualifiers.forEachIndexed { index, runner ->
                        val rank = index + 1
                        val runnerColor = if (runner.isHost) GiftGold else Color(runner.colorHex)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF1A2836),
                            border = BorderStroke(
                                1.1.dp,
                                if (rank <= 3) GiftGold.copy(alpha = 0.85f) else runnerColor.copy(alpha = 0.65f)
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "#$rank",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (rank == 1) GiftGold else accentColor
                                )
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(runnerColor.copy(alpha = 0.85f))
                                        .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = runner.username.removePrefix("@").take(1).uppercase().ifBlank { "?" },
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF0E1720)
                                    )
                                    if (runner.avatarUrl.isNotBlank()) {
                                        val req = remember(runner.avatarUrl, context) {
                                            buildAvatarImageRequest(
                                                context = context,
                                                avatarUrl = runner.avatarUrl,
                                                sizePx = 64,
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
                                Text(
                                    text = if (runner.isHost) {
                                        "👑 @${runner.username.removePrefix("@")}"
                                    } else {
                                        "@${runner.username.removePrefix("@")}"
                                    },
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 110.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accentColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = stringResource(
                                R.string.race_round_transition_next,
                                nextRound,
                                countdownSeconds.coerceAtLeast(1)
                            ),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFFF8E1),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Button(
                        onClick = onContinueNow,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ConnectedGreen,
                            contentColor = StudioCharcoal
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("race_round_continue_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.race_round_transition_btn_now),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

private fun formatRaceTimer(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
