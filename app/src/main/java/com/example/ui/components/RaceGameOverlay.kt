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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.game.RACE_TOP_RENDER_LIMIT
import com.example.game.RACE_TRACK_METERS
import com.example.game.RaceGameUiState
import com.example.game.RaceParticipant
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
import kotlin.math.atan2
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
    onSimulateFollowOnly: () -> Unit = {},
    onSimulateRunnerJoin: () -> Unit = {},
    onSimulateTapLike: () -> Unit = {},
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
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF3E6C8F).copy(alpha = 0.88f),
                        Color(0xFF28485F).copy(alpha = 0.86f),
                        Color(0xFF1F303B).copy(alpha = 0.90f)
                    )
                )
            )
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
                val tickerWidthDp = if (maxWidth < 620.dp) 118.dp else 142.dp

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
                            top10Participants = state.top10Participants,
                            totalParticipantCount = state.participants.size,
                            trailingDotSamples = state.trailingDotSamples,
                            trailingRunnerCount = state.trailingRunnerCount,
                            rockets = state.activeRockets,
                            explosions = state.activeExplosions,
                            status = state.status,
                            entryGiftName = state.settings.entryGiftName,
                            followedCount = state.followedUsers.size,
                            modifier = Modifier.fillMaxSize()
                        )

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
                onStartRace = onStartRace,
                onStartNewRound = onStartNewRound,
                onOpenSettings = onOpenSettings,
                onResetRace = onResetRace
            )
        }

        // 4. Banner Informasi Panduan Interaksi (Running Text / Marquee) — tetap tampil termasuk saat Mode Bersih
        RaceGuideMarqueeBar(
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
                color = ScoreboardFrameDark.copy(alpha = 0.88f),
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
                color = ScoreboardFrameDark.copy(alpha = 0.88f),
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
                    color = ScoreboardFrameDark,
                    border = BorderStroke(1.8.dp, ScoreboardFrameBorder)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = if (isCompactHeader) 4.dp else 6.dp, vertical = 3.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(ScoreboardScreenBg)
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
                    color = ScoreboardFrameDark,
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

@Composable
private fun RaceTrackStadiumBoard(
    top10Participants: List<RaceParticipant>,
    totalParticipantCount: Int,
    trailingDotSamples: List<TrailingDotSample>,
    trailingRunnerCount: Int,
    rockets: List<ActiveRocketProjectile>,
    explosions: List<ActiveExplosionEffect>,
    status: RaceStatus,
    entryGiftName: String,
    followedCount: Int,
    modifier: Modifier = Modifier
) {
    val isRunning = status == RaceStatus.RUNNING
    val visibleLaneCount = 6

    // Hanya Top 10 yang dikirim ke UI — nol proses sort di main thread Compose!
    val culledRunners = remember(top10Participants) {
        if (top10Participants.size > RACE_TOP_RENDER_LIMIT) {
            top10Participants.take(RACE_TOP_RENDER_LIMIT)
        } else {
            top10Participants
        }
    }

    // 6 jalur selalu tampil penuh di layar; hingga 10 pelari terdepan berbagi jalur secara rapi
    val displayLaneCount = visibleLaneCount
    val finishArchHeaderDp = 30.dp

    // Kamera side-scrolling mengikuti pelari #1:
    // - Jendela terlihat = 25% total lintasan (125m) agar sensasi lari cepat dan dinamis
    // - Garis & lengkungan FINISH disembunyikan di luar layar kanan sampai pelari #1 >= 85%
    val leaderProgress = if (isRunning) (culledRunners.firstOrNull()?.progress ?: 0f) else 0f
    val cameraSpan = 0.25f
    val targetCameraStart = (leaderProgress - 0.10f).coerceIn(0f, 1f - cameraSpan)
    val cameraStart by animateFloatAsState(
        targetValue = targetCameraStart,
        animationSpec = tween(durationMillis = 120),
        label = "race_camera_scroll"
    )
    val showFinishLine = isRunning && leaderProgress >= 0.85f

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
            // Baris atas rumput stadion bergerak (parallax) + lengkungan FINISH (muncul hanya saat #1 >= 85%)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(finishArchHeaderDp)
            ) {
                // Rumput hijau atas dengan strip terang-gelap yang bergulir ke kiri mengikuti kamera
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .align(Alignment.BottomCenter)
                ) {
                    drawRect(
                        brush = Brush.verticalGradient(listOf(GrassTop, GrassBottom))
                    )
                    val stripeWorldSpan = 0.03f // strip rumput setiap 15m
                    val stripeW = (stripeWorldSpan / cameraSpan) * size.width
                    val scrollOffsetPx = ((cameraStart % stripeWorldSpan) / cameraSpan) * size.width
                    var x = -scrollOffsetPx - stripeW
                    var stripeIdx = (cameraStart / stripeWorldSpan).toInt()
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
                    // Garis tepi putih tipis pembatas rumput-lintasan
                    drawLine(
                        color = Color.White.copy(alpha = 0.48f),
                        start = Offset(0f, size.height - 1f),
                        end = Offset(size.width, size.height - 1f),
                        strokeWidth = 1.6f
                    )
                }

                // Lengkungan FINISH hitam-putih hanya tampil saat pelari #1 >= 85% jarak
                if (showFinishLine) {
                    FinishArchBadge(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 4.dp)
                    )
                }
            }

            // Badan lintasan oranye-merah bernomor 1..6 (HANYA menggambar maksimal 10 pelari terdepan)
            Surface(
                shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp),
                color = TrackClayTop,
                border = BorderStroke(1.5.dp, Color(0xFF4B372E)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val availableHeight = maxHeight
                    val laneHeightDp = (availableHeight / visibleLaneCount).coerceAtLeast(32.dp)
                    val density = LocalDensity.current
                    val totalWidthPx = with(density) { maxWidth.toPx() }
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

                    // Posisi garis finis hanya dihitung & digambar saat #1 >= 85%
                    val finishLineX = worldToScreenX(1.0f)
                        .coerceIn(totalWidthPx - finishStripWidthPx - numberColWidthPx, totalWidthPx - finishStripWidthPx)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(TrackClayTop, TrackClayBottom)
                                )
                            )
                    ) {
                        // Latar garis lintasan putih, penanda jarak 50m/100m/... bergerak ke kiri, & garis FINISH kondisional
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            // Garis horizontal putih pemisah jalur (memenuhi lebar layar penuh)
                            for (i in 1 until displayLaneCount) {
                                val y = i * laneHeightPx
                                drawLine(
                                    color = Color.White.copy(alpha = 0.85f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 2.2f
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
                                // Strip tengah tipis (setiap +25m) supaya gerak scroll terasa makin cepat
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

                            // Garis FINISH papan catur hitam-putih HANYA muncul saat pelari #1 >= 85%
                            if (showFinishLine) {
                                val sqSize = finishStripWidthPx / 2f
                                val rows = (size.height / sqSize).toInt() + 1
                                for (row in 0 until rows) {
                                    for (col in 0..1) {
                                        val isWhite = (row + col) % 2 == 0
                                        drawRect(
                                            color = if (isWhite) Color.White else Color(0xFF1A1A1A),
                                            topLeft = Offset(finishLineX + col * sqSize, row * sqSize),
                                            size = Size(sqSize, sqSize)
                                        )
                                    }
                                }
                            }

                            // Strip rumput bawah bergerak ke kiri mengikuti kamera (parallax)
                            val botGrassH = 5.dp.toPx()
                            drawRect(
                                color = GrassBottom.copy(alpha = 0.85f),
                                topLeft = Offset(0f, size.height - botGrassH),
                                size = Size(size.width, botGrassH)
                            )
                            val turfWorldSpan = 0.04f // setiap 20m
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

                        // Nomor jalur putih 1..6 tetap rapi di tepi kanan
                        for (lane in 0 until displayLaneCount) {
                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            x = (totalWidthPx - numberColWidthPx - 2.dp.toPx()).roundToInt(),
                                            y = (lane * laneHeightPx).roundToInt()
                                        )
                                    }
                                    .width(30.dp)
                                    .height(laneHeightDp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${lane + 1}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }

                        // Jika belum ada peserta, tampilkan pesan lobby ramah di tengah lintasan
                        if (totalParticipantCount == 0) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ScoreboardFrameDark.copy(alpha = 0.84f),
                                border = BorderStroke(1.dp, LoveOrangeColor.copy(alpha = 0.8f)),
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
                                        text = stringResource(R.string.race_empty_title, entryGiftName),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFFD54F)
                                    )
                                    Text(
                                        text = stringResource(R.string.race_empty_subtitle, followedCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }

                        // Hitung slot tampilan hanya untuk Top 10 (ranks #1..#6 di depan, #7..#10 bertumpuk rapi di belakang)
                        val runnerHeightDp = (laneHeightDp * 0.58f).coerceIn(22.dp, 38.dp)
                        val runnerWidthDp = runnerHeightDp * 1.46f
                        val runnerBoxWidthDp = 114.dp
                        val avatarSizeDp = (laneHeightDp * 0.28f).coerceIn(13.dp, 18.dp)
                        val runnerBoxWidthPx = with(density) { runnerBoxWidthDp.toPx() }
                        val staggerStepPx = with(density) { 4.5.dp.toPx() }

                        val renderEntries = culledRunners.mapIndexed { rankIdx, runner ->
                            val laneIdx = rankIdx % visibleLaneCount
                            val subSlot = rankIdx / visibleLaneCount
                            val staggerY = if (subSlot == 0) 0f else -staggerStepPx
                            RunnerRenderEntry(
                                runner = runner,
                                rankNumber = rankIdx + 1,
                                displayLane = laneIdx,
                                subSlot = subSlot,
                                yOffsetPx = staggerY
                            )
                        }

                        val displayedLaneByKey = renderEntries.associate { it.runner.userKey to it.displayLane }
                        // Gambar #7..#10 lebih dulu agar pemimpin #1..#6 selalu tampil paling depan
                        val drawOrder = renderEntries.sortedByDescending { it.subSlot }

                        drawOrder.forEach { entry ->
                            val runner = entry.runner
                            key(runner.userKey) {
                                val runnerColor = Color(runner.colorHex)
                                val rawXPx = worldToScreenX(runner.progress.coerceIn(0f, 1f))
                                val isOffLeft = rawXPx < startXPaddingPx * 0.85f
                                val xPx = rawXPx.coerceIn(
                                    startXPaddingPx * 0.85f,
                                    totalWidthPx - numberColWidthPx - with(density) { 10.dp.toPx() }
                                )
                                val yPx = entry.displayLane * laneHeightPx + entry.yOffsetPx
                                val visualAlpha = when {
                                    isOffLeft -> 0.78f
                                    entry.subSlot == 0 -> 1f
                                    else -> 0.90f
                                }

                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                x = (xPx - runnerBoxWidthPx * 0.50f).roundToInt(),
                                                y = yPx.roundToInt()
                                            )
                                        }
                                        .width(runnerBoxWidthDp)
                                        .height(laneHeightDp)
                                        .alpha(visualAlpha)
                                ) {
                                    RaceCartoonRunner(
                                        jerseyColor = runnerColor,
                                        laneIndex = entry.displayLane + entry.subSlot,
                                        phase = runner.runPhase,
                                        isMoving = isRunning && runner.isMoving,
                                        isBoosted = runner.isBoosted,
                                        isStunned = runner.isStunned,
                                        strideIntensity = if (isRunning) runner.strideIntensity else 0f,
                                        modifier = Modifier
                                            .size(
                                                width = if (entry.subSlot == 0) runnerWidthDp else runnerWidthDp * 0.90f,
                                                height = if (entry.subSlot == 0) runnerHeightDp else runnerHeightDp * 0.90f
                                            )
                                            .align(Alignment.BottomCenter)
                                    )

                                    val badgeBorderColor = when {
                                        runner.isStunned -> LiveRed
                                        runner.isBoosted -> LoveOrangeColor
                                        isRunning && entry.rankNumber == 1 -> GiftGold
                                        isRunning && entry.rankNumber == 2 -> Color(0xFFD9E2EC)
                                        isRunning && entry.rankNumber == 3 -> Color(0xFFE09F67)
                                        else -> Color(0xFF2B2B2B).copy(alpha = 0.35f)
                                    }

                                    // Avatar HANYA dimuat untuk Top 10 dengan ukuran decode kecil (64px)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(top = 1.dp)
                                    ) {
                                        RunnerAvatarBadge(
                                            avatarUrl = runner.avatarUrl,
                                            username = runner.username,
                                            fallbackColor = runnerColor,
                                            sizeDp = avatarSizeDp
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (isRunning && entry.rankNumber == 1) {
                                                Color(0xFFFFF8E1)
                                            } else {
                                                Color.White.copy(alpha = 0.96f)
                                            },
                                            border = BorderStroke(
                                                width = if (isRunning && entry.rankNumber <= 3) 1.4.dp else 1.dp,
                                                color = badgeBorderColor
                                            )
                                        ) {
                                            Text(
                                                text = "#${entry.rankNumber} @${runner.username.removePrefix("@")}",
                                                fontSize = if (entry.subSlot == 0) 7.5.sp else 6.8.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF1A2228),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .padding(horizontal = 4.dp, vertical = 0.5.dp)
                                                    .widthIn(max = 84.dp)
                                            )
                                        }
                                    }

                                    if (runner.isBoosted && !runner.isStunned) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFFE65100),
                                            border = BorderStroke(1.dp, Color(0xFFFFF176)),
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .offset(x = (-8).dp, y = 4.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.race_speed_boost_badge),
                                                fontSize = 6.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color(0xFFFFF9C4),
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Jejak asap putih di belakang lintasan roket diagonal
                        if (rockets.isNotEmpty()) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val trackH = size.height
                                rockets.forEach { rocket ->
                                    val sx = rocket.startNormalizedX * size.width
                                    val sy = rocket.startNormalizedY * trackH
                                    val tx = rocket.targetNormalizedX * size.width
                                    val ty = rocket.targetNormalizedY * trackH
                                    val p = rocket.flightProgress.coerceIn(0f, 1f)
                                    val trailSteps = 10
                                    for (s in 1..trailSteps) {
                                        val tp = (p - s * 0.045f).coerceAtLeast(0f)
                                        if (tp <= 0.01f || tp >= p) continue
                                        val arc = -sin(tp * PI).toFloat() * (trackH * 0.14f)
                                        val px = sx + (tx - sx) * tp
                                        val py = sy + (ty - sy) * tp + arc
                                        val age = s.toFloat() / trailSteps
                                        drawCircle(
                                            color = Color.White.copy(alpha = (1f - age) * 0.72f),
                                            radius = (7.dp.toPx() + age * 14.dp.toPx()),
                                            center = Offset(px, py)
                                        )
                                    }
                                }
                            }
                        }

                        // Proyektil Bom Roket besar meluncur diagonal menuju area kerumunan pelari
                        rockets.forEach { rocket ->
                            val trackHeightPx = with(density) { availableHeight.toPx() }
                            val sx = rocket.startNormalizedX * totalWidthPx
                            val sy = rocket.startNormalizedY * trackHeightPx
                            val tx = rocket.targetNormalizedX * totalWidthPx
                            val ty = rocket.targetNormalizedY * trackHeightPx
                            val p = rocket.flightProgress.coerceIn(0f, 1f)
                            val arcY = -sin(p * PI).toFloat() * (trackHeightPx * 0.14f)
                            val nextP = (p + 0.03f).coerceAtMost(1f)
                            val nextArcY = -sin(nextP * PI).toFloat() * (trackHeightPx * 0.14f)

                            val curX = sx + (tx - sx) * p
                            val curY = sy + (ty - sy) * p + arcY
                            val nextX = sx + (tx - sx) * nextP
                            val nextY = sy + (ty - sy) * nextP + nextArcY
                            val angleDeg = (atan2(nextY - curY, nextX - curX) * (180.0 / PI)).toFloat()

                            val rocketW = 92.dp
                            val rocketH = 48.dp
                            RaceRocketProjectileView(
                                flightProgress = p,
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            x = (curX - with(density) { (rocketW / 2).toPx() }).roundToInt(),
                                            y = (curY - with(density) { (rocketH / 2).toPx() }).roundToInt()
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
                            val trackHeightPx = with(density) { availableHeight.toPx() }
                            val blastSize = 210.dp
                            val bx = blast.centerNormalizedX * totalWidthPx
                            val by = blast.centerNormalizedY * trackHeightPx
                            RaceExplosionEffectView(
                                progress = blast.progress,
                                seed = blast.seed,
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            x = (bx - with(density) { (blastSize / 2).toPx() }).roundToInt(),
                                            y = (by - with(density) { (blastSize / 2).toPx() }).roundToInt()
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
                                    .testTag("race_top10_culling_hint")
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.race_top10_showing_hint,
                                        culledRunners.size,
                                        totalParticipantCount
                                    ),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFF3C4),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                )
                            }
                        } else if (isRunning && totalParticipantCount > visibleLaneCount) {
                            val topThreeText = culledRunners.take(3).mapIndexed { i, r ->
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

        // Progress bar titik ringan untuk mewakili peserta di luar Top 10 (maks 80 titik via Canvas)
        if (trailingRunnerCount > 0) {
            RacePackMinimapBar(
                top10Participants = culledRunners,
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
        color = ScoreboardFrameDark.copy(alpha = 0.88f),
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

                // Titik kecil untuk peserta di luar Top 10 (dibatasi maksimal 80 titik untuk 60fps)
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

private data class RunnerRenderEntry(
    val runner: RaceParticipant,
    val rankNumber: Int,
    val displayLane: Int,
    val subSlot: Int,
    val yOffsetPx: Float
)

@Composable
private fun FinishArchBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(width = 86.dp, height = 36.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Lengkungan papan catur FINISH
            val archRectTop = h * 0.08f
            val archStroke = 10.dp.toPx()
            drawArc(
                color = Color(0xFF1A1A1A),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(archStroke * 0.7f, archRectTop),
                size = Size(w - archStroke * 1.4f, h * 1.6f),
                style = Stroke(width = archStroke, cap = StrokeCap.Butt)
            )
            // Motif kotak putih selang-seling pada lengkungan
            for (step in 0..7) {
                if (step % 2 == 0) {
                    drawArc(
                        color = Color.White,
                        startAngle = 180f + step * 22.5f,
                        sweepAngle = 22.5f,
                        useCenter = false,
                        topLeft = Offset(archStroke * 0.7f, archRectTop),
                        size = Size(w - archStroke * 1.4f, h * 1.6f),
                        style = Stroke(width = archStroke - 2f, cap = StrokeCap.Butt)
                    )
                }
            }
            // Dua kerucut lalu lintas oranye di sisi kaki lengkungan FINISH
            val conePathLeft = Path().apply {
                moveTo(8f, h)
                lineTo(13f, h - 10f)
                lineTo(18f, h)
                close()
            }
            val conePathRight = Path().apply {
                moveTo(w - 18f, h)
                lineTo(w - 13f, h - 10f)
                lineTo(w - 8f, h)
                close()
            }
            drawPath(conePathLeft, Color(0xFFFF7043))
            drawPath(conePathRight, Color(0xFFFF7043))
            drawLine(Color.White, Offset(11f, h - 4f), Offset(15f, h - 4f), strokeWidth = 1.6f)
            drawLine(Color.White, Offset(w - 15f, h - 4f), Offset(w - 11f, h - 4f), strokeWidth = 1.6f)
        }
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0xFF1A1A1A)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 1.dp)
        ) {
            Text(
                text = stringResource(R.string.race_finish_arch),
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = Color(0xFF1A1A1A),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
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
    onStartRace: () -> Unit,
    onStartNewRound: () -> Unit,
    onOpenSettings: () -> Unit,
    onResetRace: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Info pills berdampingan dalam 1 baris agar hemat ruang vertikal di landscape
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ScoreboardFrameDark.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = LoveOrangeColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = Color.White)) {
                                append(stringResource(R.string.race_info_entry_prefix))
                            }
                            withStyle(SpanStyle(color = LoveOrangeColor, fontWeight = FontWeight.ExtraBold)) {
                                append("[${state.settings.entryGiftName}]")
                            }
                            withStyle(SpanStyle(color = Color.White)) {
                                append(stringResource(R.string.race_info_entry_suffix))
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
                color = ScoreboardFrameDark.copy(alpha = 0.88f),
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
            color = ControlPanelBg.copy(alpha = 0.94f),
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
    entryGiftName: String,
    boost1GiftName: String,
    boost2GiftName: String,
    rocketGiftName: String,
    modifier: Modifier = Modifier
) {
    val guideText = remember(entryGiftName, boost1GiftName, boost2GiftName, rocketGiftName) {
        "🧡 Follow + $entryGiftName = Daftar Lomba   •   " +
            "👆 Tap-Tap Layar = Lari   •   " +
            "🌹 Gift $boost1GiftName = Lari Cepat (Boost)   •   " +
            "🍩 Gift $boost2GiftName = Super Boost   •   " +
            "🚀 Gift $rocketGiftName/Bom = Serang Lawan!        "
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF0D151B).copy(alpha = 0.82f),
        border = BorderStroke(0.9.dp, ScoreboardEarGold.copy(alpha = 0.65f)),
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
