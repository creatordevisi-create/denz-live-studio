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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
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
import com.example.game.RACE_TRACK_METERS
import com.example.game.RaceGameUiState
import com.example.game.RaceParticipant
import com.example.game.RaceRegistrationMode
import com.example.game.RaceStatus
import com.example.game.TrailingDotSample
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
    isCleanScreenMode: Boolean = false,
    onToggleCleanScreenMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isRunning = state.status == RaceStatus.RUNNING
    val isCountdown = state.status == RaceStatus.COUNTDOWN
    val isFinished = state.status == RaceStatus.FINISHED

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
            .graphicsLayer {
                translationX = shakeAnim.value * 14f
                translationY = shakeAnim.value * 8f
            }
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("race_game_overlay"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // 1. Header kompak landscape: PESERTA/ANTREAN + LIVE (kiri), Timer 05:00 (tengah), Kontrol/Ikon Mata (kanan)
        RaceScoreboardHeader(
            remainingSeconds = state.remainingSeconds,
            participantCount = state.participants.size,
            maxParticipantsPerRound = state.settings.maxParticipantsPerRound,
            queueCount = state.waitingQueue.size,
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

        // 2. Arena utama memenuhi seluruh sisa ruang landscape (panel Klasemen Live di sisi kiri tanpa menutup lintasan)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            if (!isFinished) {
                val showSideTicker = state.settings.showLeaderboardTicker &&
                    state.leaderboardSnapshot.isNotEmpty()
                val tickerWidthDp = if (maxWidth < 620.dp) 120.dp else 136.dp

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showSideTicker) {
                        RaceLeaderboardTicker(
                            entries = state.leaderboardSnapshot,
                            modifier = Modifier
                                .width(tickerWidthDp)
                                .fillMaxHeight()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        RaceTrackStadiumBoard(
                            allParticipants = state.participants,
                            top10Participants = state.top10Participants,
                            totalParticipantCount = state.participants.size,
                            trailingDotSamples = state.trailingDotSamples,
                            trailingRunnerCount = state.trailingRunnerCount,
                            rockets = state.activeRockets,
                            explosions = state.activeExplosions,
                            rocketCameraHoldSeconds = state.rocketCameraHoldSeconds,
                            status = state.status,
                            registrationMode = state.settings.registrationMode,
                            entryGiftName = state.settings.entryGiftName,
                            followedCount = state.followedUsers.size,
                            onTapTrackLeader = onTapTrackLeader,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Countdown dramatis saat roket meluncur menuju lintasan (10s .. 1s)
                        val activeRocket = state.activeRockets.lastOrNull()
                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeRocket != null,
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
                            visible = !state.rocketBoomBanner.isNullOrBlank(),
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
                }
            } else {
                RaceWinnerOverlay(
                    roundNumber = state.roundNumber,
                    results = state.results,
                    waitingQueueCount = state.waitingQueue.size,
                    onStartNewRound = onStartNewRound,
                    onReset = onResetRace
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
    totalParticipantCount: Int,
    trailingDotSamples: List<TrailingDotSample>,
    trailingRunnerCount: Int,
    rockets: List<ActiveRocketProjectile>,
    explosions: List<ActiveExplosionEffect>,
    rocketCameraHoldSeconds: Float,
    status: RaceStatus,
    registrationMode: RaceRegistrationMode,
    entryGiftName: String,
    followedCount: Int,
    onTapTrackLeader: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunning = status == RaceStatus.RUNNING
    val visibleLaneCount = 6

    // Top 10 tetap dipakai khusus untuk badge peringkat lengkap + foto profil (maks 10 download avatar!)
    val top10Runners = remember(top10Participants) {
        if (top10Participants.size > RACE_TOP_RENDER_LIMIT) {
            top10Participants.take(RACE_TOP_RENDER_LIMIT)
        } else {
            top10Participants
        }
    }

    // Slot boost/highlight tambahan (maks 6 label teks tanpa download avatar)
    val extraBoostedRunners = remember(allParticipants, top10Runners, isRunning) {
        if (!isRunning) {
            emptyList()
        } else {
            val topKeys = HashSet<String>(top10Runners.size * 2)
            for (i in top10Runners.indices) topKeys.add(top10Runners[i].userKey)
            allParticipants
                .asSequence()
                .filter { it.userKey !in topKeys && (it.isBoosted || it.isStunned) }
                .take(6)
                .toList()
        }
    }

    // Bangun & urutkan SEMUA peserta berdasarkan posisi Y (kedalaman) sekali per perubahan state,
    // sehingga draw loop 60fps di Canvas hanya melakukan iterasi linear tanpa sorting/alokasi ulang.
    val ySortedCrowd = remember(allParticipants, top10Runners, extraBoostedRunners) {
        val total = allParticipants.size
        if (total == 0) {
            emptyList()
        } else {
            val rankByKey = HashMap<String, Int>(top10Runners.size * 2)
            for (i in top10Runners.indices) rankByKey[top10Runners[i].userKey] = i + 1

            val extraBadgeKeys = HashSet<String>(extraBoostedRunners.size * 2)
            for (i in extraBoostedRunners.indices) extraBadgeKeys.add(extraBoostedRunners[i].userKey)

            val subRowCount = (total / visibleLaneCount).coerceAtLeast(1)
            val jitterSpan = when {
                subRowCount <= 1 -> 0.10f
                subRowCount <= 4 -> 0.34f
                else -> 0.56f
            }
            val slots = ArrayList<CrowdRenderSlot>(total)
            for (i in allParticipants.indices) {
                val r = allParticipants[i]
                val lane = r.laneIndex.mod(visibleLaneCount)
                val hash = r.userKey.hashCode() and 0x7FFFFFFF
                val rawJitter = ((hash % 1000) / 1000f - 0.5f) * jitterSpan
                val yFrac = ((lane + 0.5f + rawJitter) / visibleLaneCount.toFloat()).coerceIn(0.08f, 0.96f)
                val depthScale = 0.92f + 0.14f * yFrac
                val lobbyOffset = if (total > 6) {
                    -((hash / 1000 % 100) / 100f) * (0.045f * (total / 40f).coerceIn(0.25f, 1.0f))
                } else {
                    0f
                }
                val rankNum = rankByKey[r.userKey] ?: 0
                val isTop10 = rankNum in 1..RACE_TOP_RENDER_LIMIT
                val hasPill = isTop10 || r.userKey in extraBadgeKeys
                slots.add(
                    CrowdRenderSlot(
                        runner = r,
                        userKey = r.userKey,
                        lane = lane,
                        yFraction = yFrac,
                        depthScale = depthScale,
                        lobbyStartOffset = lobbyOffset,
                        color = Color(r.colorHex),
                        isTop10 = isTop10,
                        rankNumber = rankNum,
                        showHeadDot = !hasPill
                    )
                )
            }
            slots.sortBy { it.yFraction }
            slots
        }
    }

    val slotByKey = remember(ySortedCrowd) {
        val map = HashMap<String, CrowdRenderSlot>(ySortedCrowd.size * 2)
        for (i in ySortedCrowd.indices) {
            val s = ySortedCrowd[i]
            map[s.userKey] = s
        }
        map
    }

    val displayLaneCount = visibleLaneCount
    val leaderProgress = if (isRunning) (top10Runners.firstOrNull()?.progress ?: 0f) else 0f

    // Loop 60fps tunggal berbasis withFrameNanos yang menggerakkan:
    // 1. Posisi X halus (lerp/damping) SEMUA peserta
    // 2. Fase animasi lari (stridePhase) SEMUA peserta sekaligus
    // 3. Kamera dinamis otomatis menyesuaikan jumlah & sebaran peserta (auto zoom & pan)
    // 4. Rocket Camera zoom/pan selama 10 detik penerbangan + jeda ledakan
    val smoothedProgressByKey = remember { HashMap<String, Float>(64) }
    val stridePhaseByKey = remember { HashMap<String, Float>(64) }
    val runnerScratchPaths = remember { RunnerScratchPaths() }
    val finishCellPath = remember { Path() }
    val latestAllParticipants by rememberUpdatedState(allParticipants)
    val latestRockets by rememberUpdatedState(rockets)
    val latestExplosions by rememberUpdatedState(explosions)
    val latestHoldSeconds by rememberUpdatedState(rocketCameraHoldSeconds)
    val latestIsRunning by rememberUpdatedState(isRunning)

    val initialSpan = when {
        totalParticipantCount <= 6 -> 0.25f
        totalParticipantCount <= 18 -> 0.30f
        totalParticipantCount <= 50 -> 0.36f
        else -> 0.42f
    }
    var smoothedCameraSpan by remember { mutableFloatStateOf(initialSpan) }
    var smoothedCameraStart by remember { mutableFloatStateOf(0f) }
    var camZoom by remember { mutableFloatStateOf(1f) }
    var camFocusX by remember { mutableFloatStateOf(0.5f) }
    var camFocusY by remember { mutableFloatStateOf(0.5f) }
    var animClockSec by remember { mutableFloatStateOf(0f) }
    var frameTick by remember { mutableLongStateOf(0L) }

    val shouldAnimateFrameLoop = isRunning ||
        rockets.isNotEmpty() ||
        explosions.isNotEmpty() ||
        rocketCameraHoldSeconds > 0f ||
        totalParticipantCount > 0

    LaunchedEffect(shouldAnimateFrameLoop) {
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

                val runners = latestAllParticipants
                val runningNow = latestIsRunning
                val alphaFwd = 1f - exp(-11f * dtSec)
                val alphaBack = 1f - exp(-14f * dtSec)
                var anyMoved = false
                var anyAnimating = false
                var leaderP = 0f
                var packBackP = 1f

                for (i in runners.indices) {
                    val r = runners[i]
                    val target = r.progress.coerceIn(0f, 1f)
                    val prev = smoothedProgressByKey[r.userKey]
                    val currentP: Float
                    if (prev == null) {
                        currentP = target
                        smoothedProgressByKey[r.userKey] = target
                    } else {
                        val diff = target - prev
                        if (abs(diff) < 0.00015f) {
                            currentP = target
                            smoothedProgressByKey[r.userKey] = target
                        } else {
                            val a = if (diff >= 0f) alphaFwd else alphaBack
                            currentP = prev + diff * a
                            smoothedProgressByKey[r.userKey] = currentP
                            anyMoved = true
                        }
                    }

                    if (currentP > leaderP) leaderP = currentP
                    if (currentP < packBackP) packBackP = currentP

                    // Satu loop stridePhase untuk SEMUA peserta sekaligus
                    var phase = stridePhaseByKey[r.userKey] ?: r.runPhase
                    val activeRunner = runningNow && (r.isMoving || r.isBoosted || r.isStunned || r.strideIntensity > 0.05f)
                    if (activeRunner) {
                        val angularSpeed = when {
                            r.isStunned -> 7.5f
                            r.isBoosted -> 24f
                            else -> 4.8f + r.strideIntensity.coerceIn(0f, 1.5f) * 14f
                        }
                        phase += angularSpeed * dtSec
                        anyAnimating = true
                    }
                    stridePhaseByKey[r.userKey] = phase
                }

                // Pangkas cache hanya bila ada peserta terhapus (reset/ronde baru)
                if (smoothedProgressByKey.size > runners.size + 24) {
                    val activeKeys = HashSet<String>(runners.size * 2)
                    for (i in runners.indices) activeKeys.add(runners[i].userKey)
                    smoothedProgressByKey.keys.retainAll(activeKeys)
                    stridePhaseByKey.keys.retainAll(activeKeys)
                }

                // Hitung target kamera dinamis berdasarkan jumlah & sebaran peserta
                val total = runners.size
                val targetSpan: Float
                val targetStart: Float
                if (!runningNow || total == 0) {
                    targetSpan = when {
                        total <= 6 -> 0.25f
                        total <= 18 -> 0.30f
                        total <= 50 -> 0.36f
                        else -> 0.42f
                    }
                    targetStart = 0f
                } else {
                    val spread = (leaderP - packBackP).coerceAtLeast(0f)
                    val countFloorSpan = when {
                        total <= 6 -> 0.25f
                        total <= 15 -> 0.30f
                        total <= 40 -> 0.38f
                        total <= 100 -> 0.48f
                        else -> 0.56f
                    }
                    targetSpan = maxOf(countFloorSpan, spread + 0.14f).coerceIn(0.25f, 0.88f)
                    targetStart = (leaderP + 0.08f - targetSpan).coerceIn(0f, 1f - targetSpan)
                }

                val spanDiff = targetSpan - smoothedCameraSpan
                if (abs(spanDiff) < 0.0003f) {
                    smoothedCameraSpan = targetSpan
                } else {
                    smoothedCameraSpan += spanDiff * (1f - exp(-4.5f * dtSec))
                    anyMoved = true
                }

                val camDiff = targetStart - smoothedCameraStart
                if (abs(camDiff) < 0.0002f) {
                    smoothedCameraStart = targetStart
                } else {
                    smoothedCameraStart += camDiff * (1f - exp(-7.5f * dtSec))
                    anyMoved = true
                }

                // Rocket Camera: zoom & pan mengikuti roket 10 detik, tahan saat ledakan, lalu kembali mulus ke kamera kerumunan
                val curRockets = latestRockets
                val curExplosions = latestExplosions
                val holdNow = latestHoldSeconds
                val targetZoom: Float
                val targetFocusX: Float
                val targetFocusY: Float
                when {
                    curRockets.isNotEmpty() -> {
                        val pt = computeCinematicRocketPoint(curRockets.last(), curRockets.last().flightProgress)
                        targetZoom = 1.24f
                        targetFocusX = pt.first
                        targetFocusY = pt.second
                    }
                    curExplosions.isNotEmpty() || holdNow > 0f -> {
                        val blast = curExplosions.lastOrNull()
                        targetZoom = 1.20f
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

                if (anyMoved || anyAnimating || curRockets.isNotEmpty() || curExplosions.isNotEmpty()) {
                    frameTick++
                }
                keepGoing = runningNow ||
                    curRockets.isNotEmpty() ||
                    curExplosions.isNotEmpty() ||
                    holdNow > 0f ||
                    anyMoved ||
                    anyAnimating ||
                    abs(camZoom - 1f) > 0.003f
            }
            if (!keepGoing) break
        }
    }

    val cameraStart = smoothedCameraStart
    val cameraSpan = smoothedCameraSpan
    val showFinishLine = isRunning && (cameraStart + cameraSpan >= 0.94f || leaderProgress >= 0.85f)
    val finishArchHeaderDp = if (showFinishLine) 48.dp else 26.dp
    val crosshairStroke = remember { Stroke(width = 4.5f) }
    val crosshairInnerStroke = remember { Stroke(width = 2.6f) }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
            // Area atas lintasan: rumput stadion parallax, plus Tribun Stadion + Lampu Sorot + Konfeti + Lengkungan FINISH saat sisa 15%
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(finishArchHeaderDp)
                    .clipToBounds()
            ) {
                if (showFinishLine) {
                    StadiumGrandstandBackdropCanvas(
                        animClockSec = animClockSec,
                        frameTick = frameTick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .align(Alignment.TopCenter)
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .align(Alignment.BottomCenter)
                ) {
                    @Suppress("UNUSED_EXPRESSION")
                    frameTick
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(
                                GrassTop.copy(alpha = 0.72f),
                                GrassBottom.copy(alpha = 0.72f)
                            )
                        )
                    )
                    val curSpan = smoothedCameraSpan.coerceAtLeast(0.15f)
                    val curStart = smoothedCameraStart
                    val stripeWorldSpan = 0.03f
                    val stripeW = (stripeWorldSpan / curSpan) * size.width
                    val scrollOffsetPx = ((curStart % stripeWorldSpan) / curSpan) * size.width
                    var x = -scrollOffsetPx - stripeW
                    var stripeIdx = (curStart / stripeWorldSpan).toInt()
                    while (x < size.width + stripeW) {
                        if (stripeIdx % 2 == 0) {
                            drawRect(
                                color = Color.White.copy(alpha = 0.16f),
                                topLeft = Offset(x, 0f),
                                size = Size(stripeW * 0.55f, size.height)
                            )
                        }
                        x += stripeW
                        stripeIdx++
                    }
                    drawLine(
                        color = Color.White.copy(alpha = 0.55f),
                        start = Offset(0f, size.height - 1f),
                        end = Offset(size.width, size.height - 1f),
                        strokeWidth = 1.6f
                    )
                }

                if (showFinishLine) {
                    FinishArchBadge(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 1.dp)
                    )
                }
            }

            // Badan lintasan oranye-merah semi-transparan bernomor 1..6 agar kamera di belakang tetap terlihat
            Surface(
                shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp),
                color = Color.Transparent,
                border = BorderStroke(1.5.dp, Color(0xFF4B372E).copy(alpha = 0.82f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val availableHeight = maxHeight
                    val topHeadroomDp = 22.dp
                    val laneAreaHeightDp = (availableHeight - topHeadroomDp).coerceAtLeast(150.dp)
                    val laneHeightDp = (laneAreaHeightDp / visibleLaneCount).coerceAtLeast(25.dp)
                    val density = LocalDensity.current
                    val totalWidthPx = with(density) { maxWidth.toPx() }
                    val topHeadroomPx = with(density) { topHeadroomDp.toPx() }
                    val laneHeightPx = with(density) { laneHeightDp.toPx() }
                    val startXPaddingPx = with(density) { 48.dp.toPx() }
                    val finishStripWidthPx = with(density) { 30.dp.toPx() }
                    val numberColWidthPx = with(density) { 32.dp.toPx() }
                    val usableTrackWidthPx = (totalWidthPx - numberColWidthPx - startXPaddingPx - finishStripWidthPx)
                        .coerceAtLeast(64f)

                    // Konversi posisi dunia (0f..1f) ke piksel layar berdasarkan kamera side-scrolling
                    fun worldToScreenX(progress: Float): Float {
                        val rel = (progress - cameraStart) / cameraSpan
                        return startXPaddingPx + rel * usableTrackWidthPx
                    }

                    // Posisi garis finis & kemiringan perspektif rapi menuju garis finis papan catur
                    val perspectiveSkewPx = if (showFinishLine) with(density) { 20.dp.toPx() } else 0f
                    val finishLineX = worldToScreenX(1.0f)
                        .coerceIn(totalWidthPx - finishStripWidthPx - numberColWidthPx, totalWidthPx - finishStripWidthPx)

                    val trackHeightPx = with(density) { availableHeight.toPx() }
                    val runnerTrackPx = (trackHeightPx - topHeadroomPx).coerceAtLeast(64f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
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
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        TrackClayTop.copy(alpha = 0.48f),
                                        TrackClayBottom.copy(alpha = 0.56f)
                                    )
                                )
                            )
                    ) {
                        // Latar garis lintasan putih, penanda jarak 50m/100m/... bergerak ke kiri, & garis FINISH perspektif miring
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            // Garis horizontal putih pemisah jalur (mulai di bawah ruang kepala jalur 1 agar badge Top 10 bebas overlap)
                            for (i in 0 until displayLaneCount) {
                                val y = topHeadroomPx + i * laneHeightPx
                                drawLine(
                                    color = Color.White.copy(alpha = if (i == 0) 0.55f else 0.88f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = if (i == 0) 1.6f else 2.4f
                                )
                            }

                            // Garis-garis vertikal penanda jarak setiap 50m (0m, 50m, 100m, ..., 450m)
                            val markerStepMeters = 50
                            var m = 0
                            while (m < RACE_TRACK_METERS) {
                                val markerProgress = m.toFloat() / RACE_TRACK_METERS
                                val mx = worldToScreenX(markerProgress)
                                if (mx in -8f..(size.width + 8f)) {
                                    drawLine(
                                        color = Color.White.copy(alpha = if (m == 0) 0.88f else 0.42f),
                                        start = Offset(mx, 0f),
                                        end = Offset(mx, size.height),
                                        strokeWidth = if (m == 0) 3.4f else 2.0f
                                    )
                                }
                                val midProgress = (m + 25).toFloat() / RACE_TRACK_METERS
                                val midX = worldToScreenX(midProgress)
                                if (midX in -8f..(size.width + 8f) && m + 25 < RACE_TRACK_METERS) {
                                    val dashH = 12.dp.toPx()
                                    var dy = 4.dp.toPx()
                                    while (dy < size.height) {
                                        drawLine(
                                            color = Color.White.copy(alpha = 0.22f),
                                            start = Offset(midX, dy),
                                            end = Offset(midX, (dy + dashH).coerceAtMost(size.height)),
                                            strokeWidth = 1.4f
                                        )
                                        dy += dashH * 2f
                                    }
                                }
                                m += markerStepMeters
                            }

                            // Garis FINISH papan catur hitam-putih miring/perspektif rapi saat pelari terdepan >= 85%
                            if (showFinishLine) {
                                val rows = 12
                                val rowH = size.height / rows.toFloat()
                                val colW = finishStripWidthPx / 2f
                                val topBaseX = finishLineX + perspectiveSkewPx * 0.45f
                                val botBaseX = finishLineX - perspectiveSkewPx * 0.55f

                                // Efek bayangan lembut di tepi garis finis
                                finishCellPath.reset()
                                finishCellPath.moveTo(topBaseX - 3f, 0f)
                                finishCellPath.lineTo(topBaseX + finishStripWidthPx + 3f, 0f)
                                finishCellPath.lineTo(botBaseX + finishStripWidthPx + 3f, size.height)
                                finishCellPath.lineTo(botBaseX - 3f, size.height)
                                finishCellPath.close()
                                drawPath(finishCellPath, Color(0xFF1A1A1A).copy(alpha = 0.35f))

                                for (row in 0 until rows) {
                                    val t0 = row.toFloat() / rows
                                    val t1 = (row + 1).toFloat() / rows
                                    val y0 = row * rowH
                                    val y1 = (row + 1) * rowH
                                    val base0 = topBaseX + (botBaseX - topBaseX) * t0
                                    val base1 = topBaseX + (botBaseX - topBaseX) * t1
                                    for (col in 0..1) {
                                        val isWhite = (row + col) % 2 == 0
                                        val x00 = base0 + col * colW
                                        val x01 = x00 + colW
                                        val x10 = base1 + col * colW
                                        val x11 = x10 + colW
                                        finishCellPath.reset()
                                        finishCellPath.moveTo(x00, y0)
                                        finishCellPath.lineTo(x01, y0)
                                        finishCellPath.lineTo(x11, y1)
                                        finishCellPath.lineTo(x10, y1)
                                        finishCellPath.close()
                                        drawPath(
                                            path = finishCellPath,
                                            color = if (isWhite) Color.White else Color(0xFF1A1A1A)
                                        )
                                    }
                                }
                                drawLine(
                                    color = Color.White,
                                    start = Offset(topBaseX, 0f),
                                    end = Offset(botBaseX, size.height),
                                    strokeWidth = 2.0f
                                )
                            }

                            // Strip rumput bawah bergerak ke kiri mengikuti kamera (parallax)
                            val botGrassH = 5.dp.toPx()
                            drawRect(
                                color = GrassBottom.copy(alpha = 0.85f),
                                topLeft = Offset(0f, size.height - botGrassH),
                                size = Size(size.width, botGrassH)
                            )
                            val turfWorldSpan = 0.04f
                            val turfW = (turfWorldSpan / cameraSpan) * size.width
                            val turfOffset = ((cameraStart % turfWorldSpan) / cameraSpan) * size.width
                            var tx = -turfOffset - turfW
                            var turfIdx = (cameraStart / turfWorldSpan).toInt()
                            while (tx < size.width + turfW) {
                                if (turfIdx % 2 == 0) {
                                    drawRect(
                                        color = GrassTop.copy(alpha = 0.9f),
                                        topLeft = Offset(tx, size.height - botGrassH),
                                        size = Size(turfW * 0.5f, botGrassH)
                                    )
                                }
                                tx += turfW
                                turfIdx++
                            }
                        }

                        // Label jarak yang bergulir ke kiri (START, 50m, 100m, ..., 450m)
                        var labelMeters = 0
                        while (labelMeters < RACE_TRACK_METERS) {
                            val mx = worldToScreenX(labelMeters.toFloat() / RACE_TRACK_METERS)
                            if (mx in -20f..(totalWidthPx - 20f)) {
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                x = (mx + 4.dp.toPx()).roundToInt(),
                                                y = 2.dp.toPx().roundToInt()
                                            )
                                        }
                                        .background(
                                            Color.Black.copy(alpha = if (labelMeters == 0) 0.48f else 0.28f),
                                            RoundedCornerShape(4.dp)
                                        )
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = if (labelMeters == 0) {
                                            stringResource(R.string.race_start_marker)
                                        } else {
                                            "${labelMeters}m"
                                        },
                                        fontSize = 7.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (labelMeters == 0) GiftGold else Color.White.copy(alpha = 0.92f)
                                    )
                                }
                            }
                            labelMeters += 50
                        }

                        // Nomor jalur putih 1..6 tercetak tegas & miring perspektif rapi menuju garis finis
                        for (lane in 0 until displayLaneCount) {
                            val laneMidFrac = (lane + 0.5f) / displayLaneCount.toFloat()
                            val laneNumX = if (showFinishLine) {
                                val slantShift = perspectiveSkewPx * (0.45f - laneMidFrac)
                                (finishLineX + slantShift - numberColWidthPx + 2f)
                                    .coerceIn(totalWidthPx - finishStripWidthPx - numberColWidthPx - 14f, totalWidthPx - numberColWidthPx)
                            } else {
                                totalWidthPx - numberColWidthPx - 2f
                            }
                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            x = laneNumX.roundToInt(),
                                            y = (topHeadroomPx + lane * laneHeightPx).roundToInt()
                                        )
                                    }
                                    .width(30.dp)
                                    .height(laneHeightDp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${lane + 1}",
                                    fontSize = if (showFinishLine) 15.sp else 14.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White.copy(alpha = if (showFinishLine) 0.95f else 0.85f)
                                )
                            }
                        }

                        // Jika belum ada peserta, tampilkan pesan lobby ramah sesuai mode pendaftaran
                        if (totalParticipantCount == 0) {
                            val isAutoJoin = registrationMode == RaceRegistrationMode.AUTO_JOIN
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ScoreboardFrameDark.copy(alpha = 0.84f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isAutoJoin) ConnectedGreen.copy(alpha = 0.85f) else LoveOrangeColor.copy(alpha = 0.8f)
                                ),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 24.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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

                        // === RENDER SEMUA PESERTA (Y-DEPTH SORTED) DI DALAM SATU CANVAS 60FPS ===
                        val crowdCount = ySortedCrowd.size
                        val compactCrowdThreshold = 120
                        val useCompactForCrowd = crowdCount > compactCrowdThreshold
                        val baseSpriteHeightDp = (laneHeightDp * 1.04f).coerceIn(32.dp, 56.dp)
                        val crowdCountScale = when {
                            crowdCount <= 12 -> 1.0f
                            crowdCount <= 40 -> 0.90f
                            crowdCount <= 120 -> 0.78f
                            crowdCount <= 300 -> 0.68f
                            else -> 0.60f
                        }

                        if (crowdCount > 0) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                @Suppress("UNUSED_EXPRESSION")
                                frameTick
                                val curStart = smoothedCameraStart
                                val curSpan = smoothedCameraSpan.coerceAtLeast(0.15f)
                                val zoomSpriteFactor = (0.25f / curSpan).coerceIn(0.72f, 1.0f)
                                val baseH = baseSpriteHeightDp.toPx()
                                val maxX = size.width - numberColWidthPx - 6.dp.toPx()
                                val minX = 10.dp.toPx()
                                val minTopY = topHeadroomPx * 0.88f

                                for (i in ySortedCrowd.indices) {
                                    val slot = ySortedCrowd[i]
                                    val r = slot.runner
                                    val worldP = if (isRunning) {
                                        smoothedProgressByKey[slot.userKey] ?: r.progress.coerceIn(0f, 1f)
                                    } else {
                                        (r.progress + slot.lobbyStartOffset).coerceIn(0f, 1f)
                                    }
                                    val rel = (worldP - curStart) / curSpan
                                    val centerX = (startXPaddingPx + rel * usableTrackWidthPx).coerceIn(minX, maxX)

                                    val roleBoostScale = if (slot.isTop10 || r.isBoosted) 1.12f else crowdCountScale
                                    val spriteH = (baseH * roleBoostScale * zoomSpriteFactor * slot.depthScale)
                                        .coerceIn(18.dp.toPx(), baseH * 1.18f)
                                    val spriteW = spriteH * 1.44f
                                    val footY = topHeadroomPx + slot.yFraction * runnerTrackPx + spriteH * 0.44f
                                    val topY = (footY - spriteH)
                                        .coerceIn(minTopY, (size.height - spriteH - 3.dp.toPx()).coerceAtLeast(minTopY))
                                    val leftX = centerX - spriteW * 0.54f

                                    val phase = stridePhaseByKey[slot.userKey] ?: r.runPhase
                                    val movingNow = isRunning && r.isMoving
                                    val stridePow = if (isRunning) r.strideIntensity else 0f
                                    val isCompact = useCompactForCrowd && !slot.isTop10 && !r.isBoosted && !r.isStunned

                                    drawCartoonRunnerSprite(
                                        left = leftX,
                                        top = topY,
                                        w = spriteW,
                                        h = spriteH,
                                        jerseyColor = slot.color,
                                        laneIndex = slot.lane + (i % 5),
                                        effectivePhase = phase,
                                        isMoving = movingNow,
                                        isBoosted = r.isBoosted,
                                        isStunned = r.isStunned,
                                        boostKind = r.boostKind,
                                        strideIntensity = stridePow,
                                        compactMode = isCompact,
                                        showHeadDot = slot.showHeadDot,
                                        scratch = runnerScratchPaths
                                    )
                                }
                            }
                        }

                        // === OVERLAY LABEL USERNAME + AVATAR DI ATAS KEPALA (TANPA MENUTUPI WAJAH/TUBUH) ===
                        val avatarSizeDp = (laneHeightDp * 0.34f).coerceIn(13.dp, 18.dp)
                        val laneBadgeCount = IntArray(visibleLaneCount)

                        top10Runners.forEachIndexed { rankIdx, runner ->
                            val rankNumber = rankIdx + 1
                            val slot = slotByKey[runner.userKey] ?: return@forEachIndexed
                            val slotIdxInLane = laneBadgeCount[slot.lane]
                            laneBadgeCount[slot.lane] = slotIdxInLane + 1

                            key(runner.userKey) {
                                val runnerColor = Color(runner.colorHex)
                                val isBoostBadgeShown = runner.isBoosted && !runner.isStunned
                                val badgeBorderColor = when {
                                    runner.isStunned -> LiveRed
                                    runner.isBoosted -> LoveOrangeColor
                                    isRunning && rankNumber == 1 -> GiftGold
                                    isRunning && rankNumber == 2 -> Color(0xFFD9E2EC)
                                    isRunning && rankNumber == 3 -> Color(0xFFE09F67)
                                    else -> Color(0xFF2B2B2B).copy(alpha = 0.45f)
                                }
                                // Stagger horizontal + ke ATAS (tidak pernah turun menutupi wajah)
                                val pillStaggerX = when {
                                    slotIdxInLane == 0 -> 0.dp
                                    slotIdxInLane % 2 == 1 -> (-28).dp
                                    else -> 28.dp
                                }
                                val pillStaggerY = if (slotIdxInLane == 0) 0.dp else (-15).dp

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(1.dp),
                                    modifier = Modifier
                                        .offset {
                                            @Suppress("UNUSED_EXPRESSION")
                                            frameTick
                                            val curStart = smoothedCameraStart
                                            val curSpan = smoothedCameraSpan.coerceAtLeast(0.15f)
                                            val worldP = if (isRunning) {
                                                smoothedProgressByKey[runner.userKey] ?: runner.progress.coerceIn(0f, 1f)
                                            } else {
                                                (runner.progress + slot.lobbyStartOffset).coerceIn(0f, 1f)
                                            }
                                            val rel = (worldP - curStart) / curSpan
                                            val centerX = (startXPaddingPx + rel * usableTrackWidthPx)
                                                .coerceIn(18.dp.toPx(), totalWidthPx - numberColWidthPx - 14.dp.toPx())
                                            val zoomSpriteFactor = (0.25f / curSpan).coerceIn(0.72f, 1.0f)
                                            val spriteH = (baseSpriteHeightDp.toPx() * 1.12f * zoomSpriteFactor * slot.depthScale)
                                                .coerceIn(18.dp.toPx(), baseSpriteHeightDp.toPx() * 1.18f)
                                            val minTopY = topHeadroomPx * 0.88f
                                            val footY = topHeadroomPx + slot.yFraction * runnerTrackPx + spriteH * 0.44f
                                            val topY = (footY - spriteH)
                                                .coerceIn(minTopY, (trackHeightPx - spriteH - 3.dp.toPx()).coerceAtLeast(minTopY))
                                            val estBadgeHeightPx = if (isBoostBadgeShown) 31.dp.toPx() else 17.dp.toPx()
                                            val badgeY = (topY - estBadgeHeightPx - 3.dp.toPx() + pillStaggerY.toPx())
                                                .coerceIn(1f, (trackHeightPx - estBadgeHeightPx - 2f).coerceAtLeast(1f))
                                            IntOffset(
                                                x = (centerX - 58.dp.toPx() + pillStaggerX.toPx()).roundToInt(),
                                                y = badgeY.roundToInt()
                                            )
                                        }
                                        .width(116.dp)
                                ) {
                                    if (isBoostBadgeShown) {
                                        val boostIcon = if (runner.boostKind == 2) "🍩" else "🌹"
                                        val secsLeft = ceil(runner.boostRemainingSeconds.toDouble()).toInt().coerceAtLeast(1)
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = if (runner.boostKind == 2) Color(0xFFD84315) else Color(0xFFE65100),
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

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        RunnerAvatarBadge(
                                            avatarUrl = runner.avatarUrl,
                                            username = runner.username,
                                            fallbackColor = runnerColor,
                                            sizeDp = avatarSizeDp
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (isRunning && rankNumber == 1) {
                                                Color(0xFFFFF8E1)
                                            } else {
                                                Color.White.copy(alpha = 0.94f)
                                            },
                                            border = BorderStroke(
                                                width = if (isRunning && rankNumber <= 3) 1.4.dp else 1.dp,
                                                color = badgeBorderColor
                                            )
                                        ) {
                                            Text(
                                                text = "#$rankNumber @${runner.username.removePrefix("@")}",
                                                fontSize = if (slotIdxInLane == 0) 7.5.sp else 6.8.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF1A2228),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .padding(horizontal = 4.dp, vertical = 0.5.dp)
                                                    .widthIn(max = 82.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // === LABEL RINGAN (TANPA AVATAR) UNTUK PELARI BOOST/STUN DI LUAR TOP 10 (MAKS 6) ===
                        extraBoostedRunners.forEach { runner ->
                            val slot = slotByKey[runner.userKey] ?: return@forEach
                            key("extra_${runner.userKey}") {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (runner.isStunned) {
                                        LiveRed.copy(alpha = 0.90f)
                                    } else {
                                        Color(0xFFE65100).copy(alpha = 0.92f)
                                    },
                                    border = BorderStroke(1.dp, Color(0xFFFFF176)),
                                    modifier = Modifier.offset {
                                        @Suppress("UNUSED_EXPRESSION")
                                        frameTick
                                        val curStart = smoothedCameraStart
                                        val curSpan = smoothedCameraSpan.coerceAtLeast(0.15f)
                                        val worldP = smoothedProgressByKey[runner.userKey] ?: runner.progress.coerceIn(0f, 1f)
                                        val rel = (worldP - curStart) / curSpan
                                        val centerX = (startXPaddingPx + rel * usableTrackWidthPx)
                                            .coerceIn(18.dp.toPx(), totalWidthPx - numberColWidthPx - 14.dp.toPx())
                                        val zoomSpriteFactor = (0.25f / curSpan).coerceIn(0.72f, 1.0f)
                                        val spriteH = (baseSpriteHeightDp.toPx() * 1.12f * zoomSpriteFactor * slot.depthScale)
                                            .coerceIn(18.dp.toPx(), baseSpriteHeightDp.toPx() * 1.18f)
                                        val minTopY = topHeadroomPx * 0.88f
                                        val footY = topHeadroomPx + slot.yFraction * runnerTrackPx + spriteH * 0.44f
                                        val spriteTopY = (footY - spriteH)
                                            .coerceIn(minTopY, (trackHeightPx - spriteH - 3.dp.toPx()).coerceAtLeast(minTopY))
                                        val pillTopY = (spriteTopY - 17.dp.toPx())
                                            .coerceIn(1f, (trackHeightPx - 18.dp.toPx()).coerceAtLeast(1f))
                                        IntOffset(
                                            x = (centerX - 46.dp.toPx()).roundToInt(),
                                            y = pillTopY.roundToInt()
                                        )
                                    }
                                ) {
                                    Text(
                                        text = if (runner.isStunned) {
                                            "💫 @${runner.username.removePrefix("@")}"
                                        } else {
                                            val boostIcon = if (runner.boostKind == 2) "🍩" else "🌹"
                                            val secsLeft = ceil(runner.boostRemainingSeconds.toDouble()).toInt().coerceAtLeast(1)
                                            "$boostIcon ${stringResource(R.string.race_speed_boost_badge, secsLeft)} • @${runner.username.removePrefix("@")}"
                                        },
                                        fontSize = 6.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFFFFFDE7),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                            .widthIn(max = 112.dp)
                                    )
                                }
                            }
                        }

                        // Hujan konfeti warna-warni meriah saat pelari terdepan memasuki 15% area FINISH
                        if (showFinishLine) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                @Suppress("UNUSED_EXPRESSION")
                                frameTick
                                drawFinishConfettiShower(animClockSec = animClockSec, count = 26)
                            }
                        }

                        // Jejak asap tebal panjang & crosshair merah target saat roket menukik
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

                                    // Lingkaran crosshair merah berkedip di area target saat menukik (p >= 0.78)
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

                        // Proyektil Bom Roket metalik besar mengikuti lintasan S-curve 10 detik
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

                        // Animasi ledakan besar (fireball, shockwave, percikan api)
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

                        // Badge informasi kecil saat peserta > 10 atau ringkasan Top 3 saat lomba aktif
                        if (trailingRunnerCount > 0 && !isRunning) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ScoreboardFrameDark.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 5.dp)
                                    .testTag("race_all_runners_hint")
                            ) {
                                Text(
                                    text = "Semua $totalParticipantCount pelari tampil • Label & avatar: Top 10",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFF3C4),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                )
                            }
                        } else if (isRunning && totalParticipantCount > visibleLaneCount) {
                            val topThreeText = top10Runners.take(3).mapIndexed { i, r ->
                                "#${i + 1} @${r.username.removePrefix("@")}"
                            }.joinToString(" • ")
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ScoreboardFrameDark.copy(alpha = 0.84f),
                                border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 5.dp)
                                    .testTag("race_live_top_leaders_pill")
                            ) {
                                Text(
                                    text = "$topThreeText  ($totalParticipantCount pelari)",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFF3C4),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Progress bar titik ringan untuk melihat sebaran seluruh pelari di lintasan 500m (maks 50 titik)
        if (trailingRunnerCount > 0) {
            RacePackMinimapBar(
                top10Participants = top10Runners,
                trailingDots = trailingDotSamples,
                trailingCount = trailingRunnerCount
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
                ImageRequest.Builder(context)
                    .data(avatarUrl)
                    .size(64)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = stringResource(R.string.cd_user_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun RacePackMinimapBar(
    top10Participants: List<RaceParticipant>,
    trailingDots: List<TrailingDotSample>,
    trailingCount: Int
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
            shape = RoundedCornerShape(5.dp),
            color = Color.White,
            border = BorderStroke(1.2.dp, Color(0xFF1A1A1A)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 1.dp)
        ) {
            Text(
                text = stringResource(R.string.race_finish_arch),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.1.sp,
                color = Color(0xFF1A1A1A),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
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
                            state.settings.boost2GiftName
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
                        text = stringResource(
                            when {
                                isFinished -> R.string.race_btn_new_round
                                isCountdown -> R.string.race_status_countdown
                                isRunning -> R.string.race_status_running
                                else -> R.string.race_btn_start
                            }
                        ),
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
    val boost2Display = if (boost2GiftName.equals("Doughnut", ignoreCase = true) ||
        boost2GiftName.equals("Donut", ignoreCase = true)
    ) {
        "Donat"
    } else {
        boost2GiftName
    }
    val rocketDisplay = if (rocketGiftName.equals("Rocket", ignoreCase = true)) {
        "Roket"
    } else {
        rocketGiftName
    }

    val guideText = remember(registrationMode, entryGiftName, boost1GiftName, boost2Display, rocketDisplay) {
        if (registrationMode == RaceRegistrationMode.AUTO_JOIN) {
            "🟢 LIVE GRATIS: Masuk / Komen / Tap-Tap langsung ikut balap! • " +
                "🌹 Gift $boost1GiftName/$boost2Display = Boost • " +
                "🚀 $rocketDisplay = Serang Lawan        "
        } else {
            "🧡 Follow + Kirim [$entryGiftName] untuk ikut balap! • " +
                "👆 Tap-Tap = Lari • " +
                "🌹 Gift $boost1GiftName/$boost2Display = Boost • " +
                "🚀 $rocketDisplay = Serang Lawan        "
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

private fun formatRaceTimer(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
