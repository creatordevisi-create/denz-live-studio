package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.animation.slideInVertically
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
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalFlorist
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
import com.example.game.TrackObstacle
import com.example.game.TrackObstacleKind
import com.example.game.TrailingDotSample
import com.example.game.computeCurrentLap
import com.example.game.computeLapFraction
import com.example.game.computeOvalTrackPoint
import com.example.model.TikTokComment
import com.example.model.WebSocketStatus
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
    wsLastEventLabel: String = "",
    isCleanScreenMode: Boolean = false,
    onToggleCleanScreenMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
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

    // Screen shake ~0,42 detik tepat saat bom roket meledak mengenai lintasan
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF285D29),
                        Color(0xFF1E4921)
                    )
                )
            )
            .graphicsLayer {
                translationX = shakeAnim.value * 14f
                translationY = shakeAnim.value * 8f
            }
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("race_game_overlay"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // 1. Header kompak landscape: PESERTA/ANTREAN + LIVE + Jarak (m) (kiri), Timer 05:00 (tengah), Kontrol/Ikon Mata (kanan)
        val totalLaps = state.settings.totalLaps.coerceAtLeast(1)
        val leaderProgressForHeader = if (state.status == RaceStatus.LOBBY) {
            0f
        } else {
            state.participants.maxOfOrNull { it.progress }
                ?: state.top10Participants.firstOrNull()?.progress
                ?: 0f
        }
        val leaderMetersForHeader = (leaderProgressForHeader.coerceIn(0f, 1f) * RACE_TRACK_METERS).roundToInt()
        RaceScoreboardHeader(
            remainingSeconds = state.remainingSeconds,
            participantCount = state.participants.size,
            maxParticipantsPerRound = state.settings.maxParticipantsPerRound,
            queueCount = state.waitingQueue.size,
            leaderLap = leaderMetersForHeader,
            totalLaps = RACE_TRACK_METERS,
            currentRound = state.currentRound,
            status = state.status,
            isCleanScreenMode = isCleanScreenMode,
            isTestPanelOpen = state.isTestPanelOpen,
            isLeaderboardTickerVisible = state.settings.showLeaderboardTicker,
            isSoundMuted = state.settings.isSoundMuted,
            onToggleCleanScreenMode = onToggleCleanScreenMode,
            onToggleSoundMute = onToggleSoundMute,
            onToggleTestPanel = onToggleTestPanel,
            onToggleLeaderboardTicker = onToggleLeaderboardTicker,
            onHideGame = onHideGame
        )

        // Notifikasi event kecil (wajib Love Oren, boost, roket, antrean)
        AnimatedVisibility(
            visible = !state.noticeMessage.isNullOrBlank(),
            enter = fadeIn(tween(180)) + slideInVertically { -it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically { -it / 2 },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            state.noticeMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ScoreboardFrameDark.copy(alpha = 0.92f),
                    border = BorderStroke(1.2.dp, ScoreboardEarGold),
                    modifier = Modifier.testTag("race_notice_banner")
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFF3C4),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // 2. Arena utama 3 kolom seimbang (~1 : 2.6 : 1):
        //    Kolom Kiri = KLASEMEN LIVE (bersih peringkat), Kolom Tengah = Lintasan Balap (fokus penuh), Kolom Kanan = KOMENTAR LIVE
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val showSideTicker = state.settings.showLeaderboardTicker

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (showSideTicker) {
                    RaceLeaderboardTicker(
                        entries = state.leaderboardSnapshot,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(2.6f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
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
                        trackObstacles = state.trackObstacles,
                        rocketCameraHoldSeconds = state.rocketCameraHoldSeconds,
                        currentRound = state.currentRound,
                        status = state.status,
                        isPodiumVisible = showWinnerPodium || isRoundResultPhase,
                        totalLaps = totalLaps,
                        registrationMode = state.settings.registrationMode,
                        entryGiftName = state.settings.entryGiftName,
                        followedCount = state.followedUsers.size,
                        onTapTrackLeader = onTapTrackLeader,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Countdown dramatis saat roket meluncur menuju lintasan (10s .. 1s)
                    val activeRocket = state.activeRockets.lastOrNull()
                    androidx.compose.animation.AnimatedVisibility(
                        visible = activeRocket != null && !isFinished,
                        enter = scaleIn(initialScale = 0.8f) + fadeIn(tween(150)),
                        exit = scaleOut(targetScale = 0.85f) + fadeOut(tween(180)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp)
                    ) {
                        activeRocket?.let { rocket ->
                            val secsLeft = ceil(
                                (1f - rocket.flightProgress.coerceIn(0f, 1f)) * RACE_ROCKET_FLIGHT_SECONDS
                            ).toInt().coerceIn(1, 10)
                            val isUrgent = secsLeft <= 3
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isUrgent) {
                                    Color(0xFFD50000).copy(alpha = 0.94f)
                                } else {
                                    Color(0xFFBF360C).copy(alpha = 0.92f)
                                },
                                border = BorderStroke(
                                    width = if (isUrgent) 2.dp else 1.4.dp,
                                    color = if (isUrgent) Color(0xFFFFEA00) else Color(0xFFFFB74D)
                                ),
                                shadowElevation = 10.dp,
                                modifier = Modifier.testTag("race_rocket_countdown_banner")
                            ) {
                                Text(
                                    text = "🚀 ROKET MELUNCUR! ${secsLeft}s...",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.4.sp,
                                    color = Color(0xFFFFFDE7),
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Pop-up dramatis saat bom roket meledak: "BOOM! [Nama] menjatuhkan [X] pelari!"
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !state.rocketBoomBanner.isNullOrBlank() && !isFinished,
                        enter = scaleIn(
                            initialScale = 0.55f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ) + fadeIn(tween(120)),
                        exit = scaleOut(targetScale = 0.85f) + fadeOut(tween(240)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 18.dp)
                    ) {
                        state.rocketBoomBanner?.let { boomText ->
                            RaceBoomPopupBanner(text = boomText)
                        }
                    }

                    // Overlay Hitungan Mundur Besar 3 - 2 - 1 - MULAI! di tengah lintasan
                    if (isCountdown && !state.countdownLabel.isNullOrBlank()) {
                        RaceCountdownBanner(
                            label = state.countdownLabel,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                // Kolom Kanan: Panel Khusus "KOMENTAR LIVE"
                RaceLiveCommentsPanel(
                    comments = comments,
                    wsStatus = wsStatus,
                    wsRawMessageCount = wsRawMessageCount,
                    wsParsedEventCount = wsParsedEventCount,
                    wsLastEventLabel = wsLastEventLabel,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            // Banner jeda transisi antar-ronde (4-5 detik): "10 BESAR LOLOS KE RONDE 2!" / "5 BESAR MENUJU FINAL!"
            androidx.compose.animation.AnimatedVisibility(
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

            // Overlay Podium Perayaan Pemenang Akhir (#1, #2, #3) tampil setelah Ronde 3 Final selesai
            androidx.compose.animation.AnimatedVisibility(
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
        }

        // Daftar chip antrean ringkas (maks 20 chip agar tetap ringan untuk ratusan antrean)
        if (!isCleanScreenMode && state.waitingQueue.isNotEmpty() && !isFinished) {
            val previewQueue = state.waitingQueue.take(20)
            val overflowQueueCount = (state.waitingQueue.size - previewQueue.size).coerceAtLeast(0)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ScoreboardFrameDark.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, ConnectingAmber.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("race_queue_strip")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HourglassTop,
                        contentDescription = null,
                        tint = ConnectingAmber,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = stringResource(R.string.race_waiting_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = ConnectingAmber,
                        fontWeight = FontWeight.Bold
                    )
                    previewQueue.forEach { queued ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(queued.colorHex))
                        ) {
                            Text(
                                text = "@${queued.username.removePrefix("@")}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F2933),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (overflowQueueCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ConnectingAmber.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, ConnectingAmber)
                        ) {
                            Text(
                                text = stringResource(R.string.race_queue_more_count, overflowQueueCount),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFFF3C4),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2b. Panel Tes / Simulasi Balap Lari (disembunyikan saat Mode Bersih aktif)
        if (!isCleanScreenMode) {
            AnimatedVisibility(
                visible = state.isTestPanelOpen,
                enter = fadeIn(tween(180)) + slideInVertically { it / 3 },
                exit = fadeOut(tween(150)) + slideOutVertically { it / 3 }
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

            // 3. Bagian Bawah: Info Singkat & Tombol Kontrol Rapi (disembunyikan saat Mode Bersih aktif)
            RaceBottomInfoAndControls(
                state = state,
                isRunning = isRunning,
                isCountdown = isCountdown,
                isFinished = isFinished,
                onToggleRegistrationMode = onToggleRegistrationMode,
                onStartRace = onStartRace,
                onStartNewRound = onStartNewRound,
                onOpenSettings = onOpenSettings,
                onResetRace = onResetRace
            )
        }

        // 4. Banner Informasi Panduan Interaksi (Running Text / Marquee) — tetap tampil termasuk saat Mode Bersih
        RaceGuideMarqueeBar(
            registrationMode = state.settings.registrationMode,
            entryGiftName = state.settings.entryGiftName,
            boost1GiftName = state.settings.boost1GiftName,
            boost2GiftName = state.settings.boost2GiftName,
            rocketGiftName = state.settings.rocketGiftName
        )
    }
}

@Composable
private fun RaceScoreboardHeader(
    remainingSeconds: Int,
    participantCount: Int,
    maxParticipantsPerRound: Int,
    queueCount: Int,
    leaderLap: Int,
    totalLaps: Int,
    currentRound: Int,
    status: RaceStatus,
    isCleanScreenMode: Boolean,
    isTestPanelOpen: Boolean,
    isLeaderboardTickerVisible: Boolean,
    isSoundMuted: Boolean,
    onToggleCleanScreenMode: () -> Unit,
    onToggleSoundMute: () -> Unit,
    onToggleTestPanel: () -> Unit,
    onToggleLeaderboardTicker: () -> Unit,
    onHideGame: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "race_live_pulse")
    val liveAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "race_live_dot_alpha"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isCompactHeader = maxWidth < 620.dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
            // Kiri atas: PESERTA, ANTREAN & badge LIVE (kompak horizontal di landscape)
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (isCompactHeader) 4.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ScoreboardFrameDark.copy(alpha = 0.74f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (maxParticipantsPerRound > 0) {
                                stringResource(
                                    R.string.race_participants_quota_label,
                                    participantCount,
                                    maxParticipantsPerRound
                                )
                            } else {
                                stringResource(R.string.race_participants_label, participantCount)
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassTop,
                            contentDescription = null,
                            tint = Color(0xFFFFD54F),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = stringResource(R.string.race_queue_label, queueCount),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFFF3C4),
                            maxLines = 1
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ScoreboardFrameDark.copy(alpha = 0.74f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when (status) {
                                    RaceStatus.RUNNING -> LiveRed.copy(alpha = liveAlpha)
                                    RaceStatus.COUNTDOWN -> GiftGold.copy(alpha = liveAlpha)
                                    RaceStatus.LOBBY, RaceStatus.FINISHED -> ConnectingAmber
                                }
                            )
                    )
                    Text(
                        text = when (status) {
                            RaceStatus.RUNNING -> stringResource(R.string.race_banner_live)
                            RaceStatus.COUNTDOWN -> stringResource(R.string.race_status_countdown)
                            RaceStatus.FINISHED -> stringResource(R.string.race_status_finished)
                            RaceStatus.LOBBY -> stringResource(R.string.race_status_lobby)
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ScoreboardFrameDark.copy(alpha = 0.80f),
                border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.78f)),
                modifier = Modifier.testTag("race_lap_badge")
            ) {
                Text(
                    text = "${leaderLap}m / ${totalLaps}m",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = GiftGold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        // Tengah atas: Scoreboard digital 05:00 + label BALAP LARI LIVE (kompak untuk landscape)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompactHeader) 4.dp else 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 6.dp, height = 22.dp)
                        .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp))
                        .background(ScoreboardEarGold)
                        .border(1.5.dp, ScoreboardFrameBorder, RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp))
                )
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = ScoreboardFrameDark.copy(alpha = 0.84f),
                    border = BorderStroke(1.8.dp, ScoreboardFrameBorder)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = if (isCompactHeader) 4.dp else 6.dp, vertical = 3.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(ScoreboardScreenBg.copy(alpha = 0.82f))
                            .border(1.dp, Color(0xFF1E2930), RoundedCornerShape(5.dp))
                            .padding(horizontal = if (isCompactHeader) 8.dp else 12.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = formatRaceTimer(remainingSeconds),
                            fontSize = if (isCompactHeader) 18.sp else 22.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = if (isCompactHeader) 1.sp else 1.8.sp,
                            color = if (remainingSeconds <= 30 && status == RaceStatus.RUNNING) {
                                Color(0xFFFF8A80)
                            } else {
                                Color.White
                            },
                            modifier = Modifier.testTag("race_countdown_timer")
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(width = 6.dp, height = 22.dp)
                        .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                        .background(ScoreboardEarGold)
                        .border(1.5.dp, ScoreboardFrameBorder, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                )
            }

            // Label BALAP LARI LIVE di sebelah papan skor (disembunyikan saat lebar sangat sempit agar tidak tumpang tindih)
            if (!isCompactHeader) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ScoreboardFrameDark.copy(alpha = 0.78f),
                    border = BorderStroke(1.2.dp, ScoreboardFrameBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = GiftGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                                    append(stringResource(R.string.race_banner_title))
                                    append(" ")
                                }
                                withStyle(SpanStyle(color = TikTokRose, fontWeight = FontWeight.Black)) {
                                    append(stringResource(R.string.race_banner_live))
                                }
                            },
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Kanan atas: Saat Mode Bersih aktif tampil tombol Mute suara + tombol mata semi-transparan
        if (isCleanScreenMode) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isSoundMuted) LiveRed.copy(alpha = 0.36f) else Color.Black.copy(alpha = 0.42f),
                    border = BorderStroke(
                        1.dp,
                        if (isSoundMuted) LiveRed.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.25f)
                    )
                ) {
                    IconButton(
                        onClick = onToggleSoundMute,
                        modifier = Modifier.testTag("race_sound_mute_button")
                    ) {
                        Icon(
                            imageVector = if (isSoundMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.cd_toggle_race_sound),
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    IconButton(
                        onClick = onToggleCleanScreenMode,
                        modifier = Modifier.testTag("clean_screen_exit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = stringResource(R.string.cd_disable_clean_screen),
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onToggleTestPanel,
                    shape = RoundedCornerShape(999.dp),
                    color = if (isTestPanelOpen) {
                        TikTokCyan.copy(alpha = 0.28f)
                    } else {
                        ScoreboardFrameDark.copy(alpha = 0.88f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isTestPanelOpen) TikTokCyan else Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("race_test_panel_toggle_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = stringResource(R.string.cd_toggle_race_test_panel),
                            tint = if (isTestPanelOpen) TikTokCyan else GiftGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.race_btn_test_panel),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isTestPanelOpen) TikTokCyan else Color.White,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (isLeaderboardTickerVisible) {
                        GiftGold.copy(alpha = 0.24f)
                    } else {
                        ScoreboardFrameDark.copy(alpha = 0.88f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isLeaderboardTickerVisible) GiftGold else Color.White.copy(alpha = 0.22f)
                    )
                ) {
                    IconButton(
                        onClick = onToggleLeaderboardTicker,
                        modifier = Modifier.testTag("race_ticker_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Leaderboard,
                            contentDescription = stringResource(R.string.cd_toggle_leaderboard_ticker),
                            tint = if (isLeaderboardTickerVisible) GiftGold else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (isSoundMuted) {
                        LiveRed.copy(alpha = 0.30f)
                    } else {
                        ScoreboardFrameDark.copy(alpha = 0.88f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSoundMuted) LiveRed.copy(alpha = 0.72f) else TikTokCyan.copy(alpha = 0.48f)
                    )
                ) {
                    IconButton(
                        onClick = onToggleSoundMute,
                        modifier = Modifier.testTag("race_sound_mute_button")
                    ) {
                        Icon(
                            imageVector = if (isSoundMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.cd_toggle_race_sound),
                            tint = if (isSoundMuted) Color(0xFFFFB4AB) else TikTokCyan,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = ScoreboardFrameDark.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                ) {
                    IconButton(
                        onClick = onToggleCleanScreenMode,
                        modifier = Modifier.testTag("race_clean_screen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = stringResource(R.string.cd_enable_clean_screen),
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = ScoreboardFrameDark.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, LiveRed.copy(alpha = 0.55f))
                ) {
                    IconButton(
                        onClick = onHideGame,
                        modifier = Modifier.testTag("race_hide_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_hide_race_game),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        }
        }

        // Indikator babak aktif 3 Ronde Gugur di bawah bar skor agar selalu terbaca jelas
        val safeRound = currentRound.coerceIn(1, 3)
        val roundBadgeText = when (safeRound) {
            2 -> stringResource(R.string.race_round_badge_2)
            3 -> stringResource(R.string.race_round_badge_3)
            else -> stringResource(R.string.race_round_badge_1)
        }
        val roundAccent = when (safeRound) {
            2 -> ConnectingAmber
            3 -> GiftGold
            else -> TikTokCyan
        }
        val roundBg = when (safeRound) {
            2 -> Color(0xFF3E2723).copy(alpha = 0.86f)
            3 -> Color(0xFF4A1014).copy(alpha = 0.90f)
            else -> ScoreboardFrameDark.copy(alpha = 0.86f)
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = roundBg,
            border = BorderStroke(1.2.dp, roundAccent.copy(alpha = 0.88f)),
            shadowElevation = 4.dp,
            modifier = Modifier.testTag("race_round_indicator_badge")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = roundAccent,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = roundBadgeText,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.4.sp,
                    color = if (safeRound == 3) Color(0xFFFFF8E1) else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
    trackObstacles: List<TrackObstacle> = emptyList(),
    rocketCameraHoldSeconds: Float,
    currentRound: Int = 1,
    status: RaceStatus,
    isPodiumVisible: Boolean = false,
    totalLaps: Int = RACE_TOTAL_LAPS,
    registrationMode: RaceRegistrationMode,
    entryGiftName: String,
    followedCount: Int,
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

                // Kamera side-scrolling mengikuti pemimpin (#1) dengan lerp halus 60fps
                val leaderDistance = if (statusNow == RaceStatus.LOBBY || statusNow == RaceStatus.COUNTDOWN) {
                    0f
                } else {
                    runners.maxOfOrNull { smoothedProgressByKey[it.userKey] ?: it.progress }?.coerceIn(0f, 1f) ?: 0f
                }
                if (statusNow == RaceStatus.LOBBY || statusNow == RaceStatus.COUNTDOWN) {
                    camScrollProgress = 0f
                } else {
                    val scrollDiff = leaderDistance - camScrollProgress
                    if (abs(scrollDiff) > 0.00001f) {
                        val scrollAlpha = (1f - exp(-7.5f * dtSec)).coerceIn(0f, 1f)
                        camScrollProgress += scrollDiff * scrollAlpha
                        anyMoved = true
                    } else {
                        camScrollProgress = leaderDistance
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

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Area stadion lurus side-scrolling ditutup penuh rumput hijau stadion berpola garis (stripes) agar kotak kamera belakang tidak menembus
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(GrassBottom)
                .border(1.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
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

            // Geometri lintasan lari LURUS horizontal penuh 0m -> 2000m (6 jalur)
            val trackTopY = trackHeightPx * 0.27f
            val trackBottomY = trackHeightPx * 0.86f
            val trackH = (trackBottomY - trackTopY).coerceAtLeast(with(density) { 116.dp.toPx() })
            val laneH = trackH / visibleLaneCount.toFloat()
            val baseSpriteHeightDp = (with(density) { laneH.toDp() } * 1.48f).coerceIn(30.dp, 50.dp)

            // Sistem Koordinat Dunia (World Space) 2000m untuk Side-Scrolling Camera:
            // Semua objek (START, penanda jarak, pelari, dan garis FINISH) memakai rumus yang PERSIS SAMA:
            // screenX = startScreenOffsetPx + (distanceMeters * pixelsPerMeter) - cameraWorldX
            val pixelsPerMeter = with(density) { 10.dp.toPx() }
            val startScreenOffsetPx = with(density) { 48.dp.toPx() }.coerceAtMost(totalWidthPx * 0.22f)
            val totalDistanceMeters = RACE_TRACK_METERS.toFloat()
            val totalWorldTrackPx = totalDistanceMeters * pixelsPerMeter
            val finishRightMarginPx = with(density) { 88.dp.toPx() }.coerceAtMost(totalWidthPx * 0.28f)
            val screenAnchorX = totalWidthPx * 0.42f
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

            // 1. Gambar rumput hijau stadion bergaris + lintasan lurus terakota 6 jalur dengan PARALLAX side-scrolling
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_EXPRESSION")
                frameTick
                val canvasW = size.width
                val canvasH = size.height
                val camX = cameraWorldX()

                // Latar rumput hijau stadion penuh berpola garis vertikal (digeser modulo cameraWorldX)
                val turfLight = Color(0xFF5BB948)
                val turfDark = Color(0xFF479F37)
                drawRect(color = turfDark)
                val stripeW = (canvasW / 12f).coerceAtLeast(36f)
                val pairW = stripeW * 2f
                val shiftX = -(((camX % pairW) + pairW) % pairW)
                var sx = shiftX - pairW
                while (sx < canvasW + pairW) {
                    drawRect(
                        color = turfLight,
                        topLeft = Offset(sx, 0f),
                        size = Size(stripeW + 0.6f, canvasH)
                    )
                    sx += pairW
                }

                // Efek pencahayaan stadion halus
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.08f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.14f)
                        )
                    )
                )

                // Garis tepi putih tipis + bangku tribun, bendera & penonton stadion (ikut bergeser parallax camX)
                drawTribuneBleacherBackdrop(
                    trackTopY = trackTopY,
                    trackBottomY = trackBottomY,
                    camX = camX,
                    spectatorPhaseSec = spectatorPhaseSec,
                    isHyped = isTribuneHyped
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(0f, trackTopY - 5.dp.toPx()),
                    end = Offset(canvasW, trackTopY - 5.dp.toPx()),
                    strokeWidth = 1.4.dp.toPx()
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(0f, trackBottomY + 6.dp.toPx()),
                    end = Offset(canvasW, trackBottomY + 6.dp.toPx()),
                    strokeWidth = 1.4.dp.toPx()
                )

                // Bayangan lembut di atas & bawah bibir lintasan lurus
                drawRect(
                    color = Color.Black.copy(alpha = 0.20f),
                    topLeft = Offset(0f, trackTopY - 3.dp.toPx()),
                    size = Size(canvasW, trackH + 7.dp.toPx())
                )

                // Permukaan lintasan lari lurus terakota / merah-bata solid (6 jalur horizontal)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(TrackClayTop, TrackClayBottom),
                        startY = trackTopY,
                        endY = trackBottomY
                    ),
                    topLeft = Offset(0f, trackTopY),
                    size = Size(canvasW, trackH)
                )

                // Tekstur garis vertikal & marka putus-putus lintasan (digeser ke kiri dengan modulo camX agar efek kecepatan sangat terasa)
                val pebbleStep = 40.dp.toPx()
                val pebbleShift = -(((camX % pebbleStep) + pebbleStep) % pebbleStep)
                var gx = pebbleShift - pebbleStep
                while (gx < canvasW + pebbleStep) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(gx, trackTopY),
                        end = Offset(gx, trackBottomY),
                        strokeWidth = 1.2.dp.toPx()
                    )
                    // Marka putus-putus kecil di tengah tiap jalur
                    for (laneIdx in 0 until visibleLaneCount) {
                        val dashY = trackTopY + (laneIdx + 0.5f) * laneH
                        drawLine(
                            color = Color.White.copy(alpha = 0.14f),
                            start = Offset(gx + 6.dp.toPx(), dashY),
                            end = Offset(gx + 20.dp.toPx(), dashY),
                            strokeWidth = 1.3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    gx += pebbleStep
                }

                // 7 garis horizontal putih pemisah 6 jalur lari
                for (laneLine in 0..visibleLaneCount) {
                    val ly = trackTopY + laneLine * laneH
                    val isEdge = laneLine == 0 || laneLine == visibleLaneCount
                    drawLine(
                        color = Color.White.copy(alpha = if (isEdge) 0.96f else 0.78f),
                        start = Offset(0f, ly),
                        end = Offset(canvasW, ly),
                        strokeWidth = if (isEdge) 2.8.dp.toPx() else 1.5.dp.toPx()
                    )
                }

                // Penanda jarak setiap 50m & 100m (100m, 200m, ..., 1900m) relatif terhadap cameraWorldX
                val markerStepMeters = 50
                var m = markerStepMeters
                while (m < RACE_TRACK_METERS) {
                    val mx = distanceScreenX(m.toFloat(), camX)
                    if (mx in -40f..(canvasW + 40f)) {
                        val isHundred = m % 100 == 0
                        drawLine(
                            color = Color.White.copy(alpha = if (isHundred) 0.78f else 0.44f),
                            start = Offset(mx, trackTopY),
                            end = Offset(mx, trackBottomY),
                            strokeWidth = if (isHundred) 2.4.dp.toPx() else 1.3.dp.toPx()
                        )
                    }
                    m += markerStepMeters
                }

                // Garis START papan catur hitam-putih (0m) relatif terhadap cameraWorldX
                val startScreenX = distanceScreenX(0f, camX)
                val checkRows = 12
                val checkCols = 2
                val cellH = trackH / checkRows.toFloat()
                val cellW = 6.5.dp.toPx()
                if (startScreenX in -200f..(canvasW + 200f)) {
                    val stripLeft = startScreenX - cellW * checkCols
                    for (row in 0 until checkRows) {
                        for (col in 0 until checkCols) {
                            val isWhite = (row + col) % 2 == 0
                            drawRect(
                                color = if (isWhite) Color.White else Color(0xFF171C20),
                                topLeft = Offset(stripLeft + col * cellW, trackTopY + row * cellH),
                                size = Size(cellW, cellH)
                            )
                        }
                    }
                    drawLine(
                        color = GiftGold,
                        start = Offset(startScreenX, trackTopY),
                        end = Offset(startScreenX, trackBottomY),
                        strokeWidth = 2.dp.toPx()
                    )
                }

                // Garis FINISH papan catur hitam-putih ganda + tepi emas + pita finis (2000m) menggunakan rumus koordinat yang sama persis
                val finishScreenX = distanceScreenX(totalDistanceMeters, camX)
                if (finishScreenX in -200f..(canvasW + 200f)) {
                    val fCellW = 8.5.dp.toPx()
                    val fCols = 2
                    val fTotalW = fCellW * fCols
                    val fLeft = finishScreenX - fTotalW * 0.5f

                    // Sorotan cahaya lintasan tipis di sekitar garis finis
                    drawRect(
                        color = GiftGold.copy(alpha = 0.18f),
                        topLeft = Offset(fLeft - 8.dp.toPx(), trackTopY),
                        size = Size(fTotalW + 16.dp.toPx(), trackH)
                    )

                    for (row in 0 until checkRows) {
                        for (col in 0 until fCols) {
                            val isWhite = (row + col) % 2 == 0
                            drawRect(
                                color = if (isWhite) Color.White else Color(0xFF171C20),
                                topLeft = Offset(fLeft + col * fCellW, trackTopY + row * cellH),
                                size = Size(fCellW, cellH)
                            )
                        }
                    }
                    drawLine(
                        color = GiftGold,
                        start = Offset(fLeft, trackTopY),
                        end = Offset(fLeft, trackBottomY),
                        strokeWidth = 2.6.dp.toPx()
                    )
                    drawLine(
                        color = GiftGold,
                        start = Offset(fLeft + fTotalW, trackTopY),
                        end = Offset(fLeft + fTotalW, trackBottomY),
                        strokeWidth = 2.6.dp.toPx()
                    )

                    // Pita merah-putih garis finis melintang di bagian atas jalur agar makin jelas
                    val tapeY = trackTopY + laneH * 0.45f
                    drawLine(
                        color = Color(0xFFFF1744),
                        start = Offset(finishScreenX, trackTopY),
                        end = Offset(finishScreenX, tapeY),
                        strokeWidth = 3.dp.toPx()
                    )
                }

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

                // Garis angin layar (screen-edge speed lines) saat pelari ngebut / Boost / Roket
                if (hasHighSpeedLeader) {
                    val streakCount = 12
                    for (k in 0 until streakCount) {
                        val yBand = if (k % 2 == 0) {
                            (trackTopY * (0.16f + (k * 0.13f % 0.66f)))
                        } else {
                            trackBottomY + (canvasH - trackBottomY) * (0.18f + (k * 0.19f % 0.66f))
                        }
                        val speedOff = ((animClockSec * 1080f + k * 173f) % (canvasW + 240f))
                        val lineLen = (68f + (k % 3) * 38f)
                        val lxEnd = canvasW + 120f - speedOff
                        val lxStart = lxEnd - lineLen
                        drawLine(
                            color = Color.White.copy(alpha = 0.44f),
                            start = Offset(lxStart, yBand),
                            end = Offset(lxEnd, yBand),
                            strokeWidth = 2.2.dp.toPx(),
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

            // Tribun Penonton / Antrean Suporter di area rumput hijau ATAS lintasan (maks 14 terdepan)
            val standHeightDp = with(density) { (trackTopY - 20.dp.toPx()).coerceAtLeast(24.dp.toPx()).toDp() }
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
                    .height(standHeightDp)
            )

            // Gerbang & banner tulisan FINISH 2000m di atas permukaan lintasan (di depan tribun, tepat di belakang pelari)
            FinishArchBadge(
                modifier = Modifier.offset {
                    @Suppress("UNUSED_EXPRESSION")
                    frameTick
                    val fx = distanceScreenX(totalDistanceMeters, cameraWorldX())
                    val archW = 102.dp.toPx()
                    val xPx = if (fx in -(200f + archW)..(totalWidthPx + 200f + archW)) {
                        (fx - archW * 0.5f).roundToInt()
                    } else {
                        (-400.dp.toPx()).roundToInt()
                    }
                    val sy = (trackTopY - 34.dp.toPx()).coerceAtLeast(2f).roundToInt()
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

            // 3. Overlay Badge Top 10 (Avatar + #Rank + @username + meter) mengikuti posisi X relatif terhadap cameraWorldX
            val avatarSizeDp = 15.dp
            top10Runners.forEachIndexed { rankIdx, runner ->
                val rankNumber = rankIdx + 1
                val slot = slotByKey[runner.userKey] ?: return@forEachIndexed
                key(runner.userKey) {
                    val runnerColor = Color(runner.colorHex)
                    val isBoostBadgeShown = (runner.isBoosted || runner.isShielded) && !runner.isStunned
                    val isCrowdBoostShown = runner.isCrowdBoosted && !runner.isStunned
                    val runnerMeters = (runner.progress.coerceIn(0f, 1f) * RACE_TRACK_METERS).roundToInt()
                    val badgeBorderColor = when {
                        runner.isStunned -> LiveRed
                        runner.isHost -> GiftGold
                        runner.isShielded -> Color(0xFF00E5FF)
                        runner.isBoosted -> LoveOrangeColor
                        runner.isCrowdBoosted -> Color(0xFFFFEA00)
                        isRunning && rankNumber == 1 -> GiftGold
                        isRunning && rankNumber == 2 -> Color(0xFFD9E2EC)
                        isRunning && rankNumber == 3 -> Color(0xFFE09F67)
                        else -> Color(0xFF2B2B2B).copy(alpha = 0.45f)
                    }
                    val rankPillBg = when (rankNumber) {
                        1 -> GiftGold
                        2 -> Color(0xFFD9E2EC)
                        3 -> Color(0xFFE09F67)
                        else -> Color(0xFF1E2933)
                    }
                    val rankPillFg = if (rankNumber <= 3) Color(0xFF12181E) else GiftGold
                    // Stagger vertikal halus hanya bila lebih dari 6 pelari di garis Start
                    val staggerY = if (!isRunning && rankIdx >= visibleLaneCount) (-((rankIdx % 2) * 12)).dp else 0.dp
                    val hasTopPill = isBoostBadgeShown || isCrowdBoostShown || runner.isHost

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                        modifier = Modifier
                            .offset {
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
                                val estBadgeH = if (hasTopPill) 30.dp.toPx() else 17.dp.toPx()
                                val badgeX = if (px < -16f || px > totalWidthPx + 80f) {
                                    (-400.dp.toPx())
                                } else {
                                    (px - 70.dp.toPx()).coerceIn(2f, (totalWidthPx - 142.dp.toPx()).coerceAtLeast(2f))
                                }
                                val badgeY = (spriteTopY - estBadgeH - 2.dp.toPx() + staggerY.toPx())
                                    .coerceIn(1f, (trackHeightPx - estBadgeH - 2f).coerceAtLeast(1f))
                                IntOffset(x = badgeX.roundToInt(), y = badgeY.roundToInt())
                            }
                            .width(140.dp)
                    ) {
                        if (hasTopPill) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (runner.isHost) {
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = Color(0xFFD50000),
                                        border = BorderStroke(1.dp, GiftGold)
                                    ) {
                                        Text(
                                            text = "👑 HOST",
                                            fontSize = 6.2.sp,
                                            fontWeight = FontWeight.Black,
                                            color = GiftGold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                        )
                                    }
                                }
                                if (isCrowdBoostShown) {
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = Color(0xFFFF6D00),
                                        border = BorderStroke(0.9.dp, Color(0xFFFFEA00))
                                    ) {
                                        Text(
                                            text = "⚡ +BOOST",
                                            fontSize = 6.3.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFFFFFDE7),
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                        )
                                    }
                                }
                                if (runner.isBoosted && !runner.isStunned) {
                                    val boostIcon = if (runner.boostKind == 2) "🌸" else "🌹"
                                    val secsLeft = ceil(runner.boostRemainingSeconds.toDouble()).toInt().coerceAtLeast(1)
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = if (runner.boostKind == 2) Color(0xFFC2185B) else Color(0xFFE65100),
                                        border = BorderStroke(0.9.dp, Color(0xFFFFF176))
                                    ) {
                                        Text(
                                            text = "$boostIcon ${stringResource(R.string.race_speed_boost_badge, secsLeft)}",
                                            fontSize = 6.2.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFFFFF9C4),
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                        )
                                    }
                                }
                                if (runner.isShielded && !runner.isStunned) {
                                    val shieldSecs = ceil(runner.shieldRemainingSeconds.toDouble()).toInt().coerceAtLeast(1)
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = Color(0xFF006064),
                                        border = BorderStroke(0.9.dp, Color(0xFF80F2FF))
                                    ) {
                                        Text(
                                            text = "🛡️ ${shieldSecs}d",
                                            fontSize = 6.2.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFFE0F7FA),
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            RunnerAvatarBadge(
                                avatarUrl = runner.avatarUrl,
                                username = runner.username,
                                fallbackColor = if (runner.isHost) Color(0xFFD50000) else runnerColor,
                                sizeDp = avatarSizeDp
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = when {
                                    runner.isHost -> Color(0xFFFFF3E0)
                                    isRunning && rankNumber == 1 -> Color(0xFFFFF8E1)
                                    else -> Color.White.copy(alpha = 0.94f)
                                },
                                border = BorderStroke(
                                    width = if (runner.isHost || (isRunning && rankNumber <= 3)) 1.4.dp else 1.dp,
                                    color = badgeBorderColor
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(start = 2.dp, end = 5.dp, top = 0.5.dp, bottom = 0.5.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = rankPillBg
                                    ) {
                                        Text(
                                            text = "#$rankNumber",
                                            fontSize = 6.8.sp,
                                            fontWeight = FontWeight.Black,
                                            color = rankPillFg,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                        )
                                    }
                                    Text(
                                        text = "@${runner.username.removePrefix("@")} • ${runnerMeters}m",
                                        fontSize = 6.8.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (runner.isHost) Color(0xFFB71C1C) else Color(0xFF1A2228),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 86.dp)
                                    )
                                }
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
                            val pillTopY = (py - spriteH * 0.80f - 17.dp.toPx())
                                .coerceIn(1f, (trackHeightPx - 18.dp.toPx()).coerceAtLeast(1f))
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
                        RunnerEffectPopupKind.NONE -> Color(0xFF263238)
                    }
                    val borderColor = when (runner.effectPopupKind) {
                        RunnerEffectPopupKind.TURBO -> Color(0xFFFFEA00)
                        RunnerEffectPopupKind.SHIELD -> Color(0xFF80F2FF)
                        RunnerEffectPopupKind.SLIP -> Color(0xFFFFE082)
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
        }

        // Progress bar titik ringan untuk memantau progres total 2000m seluruh pelari
        if (trailingRunnerCount > 0) {
            RacePackMinimapBar(
                top10Participants = top10Runners,
                trailingDots = trailingDotSamples,
                trailingCount = trailingRunnerCount,
                totalLaps = safeLaps
            )
        }
    }
}

@Composable
private fun RunnerAvatarBadge(
    avatarUrl: String,
    username: String,
    fallbackColor: Color,
    sizeDp: Dp
) {
    val context = LocalContext.current
    val initial = remember(username) {
        username.removePrefix("@").take(1).uppercase().ifBlank { "?" }
    }
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(fallbackColor)
            .border(1.2.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            fontSize = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        if (avatarUrl.isNotBlank()) {
            val request = remember(avatarUrl, context) {
                buildAvatarImageRequest(
                    context = context,
                    avatarUrl = avatarUrl,
                    sizePx = 64,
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
        modifier = modifier.size(width = 102.dp, height = 44.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Lengkungan papan catur hitam-putih besar FINISH
            val archRectTop = h * 0.08f
            val archStroke = 11.dp.toPx()
            drawArc(
                color = Color(0xFF1A1A1A),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(archStroke * 0.7f, archRectTop),
                size = Size(w - archStroke * 1.4f, h * 1.62f),
                style = Stroke(width = archStroke, cap = StrokeCap.Butt)
            )
            for (step in 0..9) {
                if (step % 2 == 0) {
                    drawArc(
                        color = Color.White,
                        startAngle = 180f + step * 18f,
                        sweepAngle = 18f,
                        useCenter = false,
                        topLeft = Offset(archStroke * 0.7f, archRectTop),
                        size = Size(w - archStroke * 1.4f, h * 1.62f),
                        style = Stroke(width = archStroke - 2f, cap = StrokeCap.Butt)
                    )
                }
            }
            // Dua traffic cone oranye cerah di kaki lengkungan FINISH
            val conePathLeft = Path().apply {
                moveTo(7f, h)
                lineTo(13f, h - 12f)
                lineTo(19f, h)
                close()
            }
            val conePathRight = Path().apply {
                moveTo(w - 19f, h)
                lineTo(w - 13f, h - 12f)
                lineTo(w - 7f, h)
                close()
            }
            drawPath(conePathLeft, Color(0xFFFF6D00))
            drawPath(conePathRight, Color(0xFFFF6D00))
            drawLine(Color.White, Offset(10.5f, h - 4.5f), Offset(15.5f, h - 4.5f), strokeWidth = 1.8f)
            drawLine(Color.White, Offset(w - 15.5f, h - 4.5f), Offset(w - 10.5f, h - 4.5f), strokeWidth = 1.8f)
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color(0xFF1A1A1A),
            border = BorderStroke(1.5.dp, GiftGold),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 0.dp)
        ) {
            Text(
                text = "🏁 ${stringResource(R.string.race_finish_arch)}",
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
    val boost2Display = if (
        boost2GiftName.equals("Boba", ignoreCase = true) ||
        boost2GiftName.equals("Doughnut", ignoreCase = true) ||
        boost2GiftName.equals("Donut", ignoreCase = true)
    ) {
        "Rosa"
    } else {
        boost2GiftName
    }
    val rocketDisplay = if (rocketGiftName.equals("Rocket", ignoreCase = true) ||
        rocketGiftName.equals("Donut", ignoreCase = true) ||
        rocketGiftName.equals("Doughnut", ignoreCase = true)
    ) {
        "Donat"
    } else {
        rocketGiftName
    }

    val guideText = remember(registrationMode, entryGiftName, boost1Display, boost2Display, rocketDisplay) {
        val coreGuide = "3 Ronde Gugur: R1 Top 10 → R2 Top 5 → R3 Final! • Komen angka (1, 2, 3...) & Gift dari Tribun tetap bisa Boost pelari! • $boost1Display = Boost • $rocketDisplay = Roket"
        if (registrationMode == RaceRegistrationMode.AUTO_JOIN) {
            "$coreGuide • Ronde 1: Masuk/komen/tap otomatis ikut!        "
        } else {
            "$coreGuide • Ronde 1: Follow + [$entryGiftName] untuk ikut!        "
        }
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF0D151B).copy(alpha = 0.68f),
        border = BorderStroke(
            0.9.dp,
            if (registrationMode == RaceRegistrationMode.AUTO_JOIN) {
                ConnectedGreen.copy(alpha = 0.72f)
            } else {
                ScoreboardEarGold.copy(alpha = 0.65f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("race_guide_marquee_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = guideText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFF8DC),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        velocity = 34.dp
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
