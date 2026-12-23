package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.ActiveRocketProjectile
import com.example.game.RaceGameUiState
import com.example.game.RaceParticipant
import com.example.game.RaceStatus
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
    val isFinished = state.status == RaceStatus.FINISHED

    Column(
        modifier = modifier
            .fillMaxSize()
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
            queueCount = state.waitingQueue.size,
            status = state.status,
            isCleanScreenMode = isCleanScreenMode,
            isTestPanelOpen = state.isTestPanelOpen,
            onToggleCleanScreenMode = onToggleCleanScreenMode,
            onToggleTestPanel = onToggleTestPanel,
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

        // 2. Arena utama memenuhi seluruh sisa ruang landscape (6 jalur memanjang ke kanan ke garis FINISH)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            if (!isFinished) {
                RaceTrackStadiumBoard(
                    participants = state.participants,
                    rockets = state.activeRockets,
                    isRunning = isRunning,
                    entryGiftName = state.settings.entryGiftName,
                    followedCount = state.followedUsers.size,
                    modifier = Modifier.fillMaxSize()
                )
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

        // Daftar chip antrean ringkas jika ada peserta menunggu ronde berikutnya (saat bukan Mode Bersih)
        if (!isCleanScreenMode && state.waitingQueue.isNotEmpty() && !isFinished) {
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
                    state.waitingQueue.forEach { queued ->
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
                isFinished = isFinished,
                onStartRace = onStartRace,
                onStartNewRound = onStartNewRound,
                onOpenSettings = onOpenSettings,
                onResetRace = onResetRace
            )
        }
    }
}

@Composable
private fun RaceScoreboardHeader(
    remainingSeconds: Int,
    participantCount: Int,
    queueCount: Int,
    status: RaceStatus,
    isCleanScreenMode: Boolean,
    isTestPanelOpen: Boolean,
    onToggleCleanScreenMode: () -> Unit,
    onToggleTestPanel: () -> Unit,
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
                            text = stringResource(R.string.race_participants_label, participantCount),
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
                                if (status == RaceStatus.RUNNING) {
                                    LiveRed.copy(alpha = liveAlpha)
                                } else {
                                    ConnectingAmber
                                }
                            )
                    )
                    Text(
                        text = when (status) {
                            RaceStatus.RUNNING -> stringResource(R.string.race_banner_live)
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

        // Kanan atas: Saat Mode Bersih aktif hanya tampil SATU tombol mata semi-transparan
        if (isCleanScreenMode) {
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
private fun RaceTrackStadiumBoard(
    participants: List<RaceParticipant>,
    rockets: List<ActiveRocketProjectile>,
    isRunning: Boolean,
    entryGiftName: String,
    followedCount: Int,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "race_mockup_cycle")
    val runPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "runner_bob_phase"
    )

    val displayLaneCount = maxOf(6, participants.size)
    val finishArchHeaderDp = 30.dp

    Column(modifier = modifier.fillMaxSize()) {
        // Baris atas rumput + lengkungan FINISH papan catur hitam-putih
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(finishArchHeaderDp)
        ) {
            // Rumput hijau tipis di atas lintasan
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(listOf(GrassTop, GrassBottom))
                    )
                    .border(
                        width = 0.8.dp,
                        color = Color.White.copy(alpha = 0.35f)
                    )
            )

            // Lengkungan FINISH hitam-putih di kanan atas
            FinishArchBadge(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp)
            )
        }

        // Badan lintasan oranye-merah bernomor 1..6+ memenuhi seluruh tinggi & lebar layar landscape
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
                val visibleLaneCount = 6
                val laneHeightDp = (availableHeight / visibleLaneCount).coerceAtLeast(36.dp)
                val totalTrackHeightDp = laneHeightDp * displayLaneCount
                val needsScroll = displayLaneCount > visibleLaneCount
                val density = LocalDensity.current
                val totalWidthPx = with(density) { maxWidth.toPx() }
                val laneHeightPx = with(density) { laneHeightDp.toPx() }
                val startXPaddingPx = with(density) { 50.dp.toPx() }
                val finishStripWidthPx = with(density) { 30.dp.toPx() }
                val numberColWidthPx = with(density) { 32.dp.toPx() }
                val finishX = totalWidthPx - finishStripWidthPx
                val usableTrackWidthPx = (finishX - numberColWidthPx - startXPaddingPx)
                    .coerceAtLeast(64f)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (needsScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(totalTrackHeightDp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(TrackClayTop, TrackClayBottom)
                                )
                            )
                    ) {

                    // Latar garis lintasan putih, garis FINISH catur, dan batas pinggir
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Garis putih pemisah jalur
                        for (i in 1 until displayLaneCount) {
                            val y = i * laneHeightPx
                            drawLine(
                                color = Color.White.copy(alpha = 0.85f),
                                start = Offset(0f, y),
                                end = Offset(finishX, y),
                                strokeWidth = 2.2f
                            )
                        }

                        // Garis START putih-cyan di kiri
                        drawLine(
                            color = Color.White.copy(alpha = 0.72f),
                            start = Offset(startXPaddingPx, 0f),
                            end = Offset(startXPaddingPx, size.height),
                            strokeWidth = 3f
                        )

                        // Garis batas sebelum angka jalur
                        drawLine(
                            color = Color.White.copy(alpha = 0.65f),
                            start = Offset(finishX - numberColWidthPx, 0f),
                            end = Offset(finishX - numberColWidthPx, size.height),
                            strokeWidth = 1.6f
                        )

                        // Garis FINISH motif papan catur hitam-putih
                        val sqSize = finishStripWidthPx / 2f
                        val rows = (size.height / sqSize).toInt() + 1
                        for (row in 0 until rows) {
                            for (col in 0..1) {
                                val isWhite = (row + col) % 2 == 0
                                drawRect(
                                    color = if (isWhite) Color.White else Color(0xFF1A1A1A),
                                    topLeft = Offset(finishX + col * sqSize, row * sqSize),
                                    size = Size(sqSize, sqSize)
                                )
                            }
                        }

                        // Garis tepi hijau bawah tipis
                        drawRect(
                            color = GrassBottom.copy(alpha = 0.65f),
                            topLeft = Offset(0f, size.height - 4.dp.toPx()),
                            size = Size(size.width, 4.dp.toPx())
                        )
                    }

                    // Nomor jalur putih 1..6+ di sebelah kiri garis finis
                    for (lane in 0 until displayLaneCount) {
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = (finishX - numberColWidthPx).roundToInt(),
                                        y = (lane * laneHeightPx).roundToInt()
                                    )
                                }
                                .width(32.dp)
                                .height(laneHeightDp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${lane + 1}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }

                    // Jika belum ada peserta, tampilkan pesan lobby ramah di tengah lintasan oranye-merah
                    if (participants.isEmpty()) {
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

                    // Karakter pelari 2D animasi + foto profil bulat + label @username di atas kepala
                    val runnerHeightDp = (laneHeightDp * 0.60f).coerceIn(22.dp, 38.dp)
                    val runnerWidthDp = runnerHeightDp * 1.46f
                    val runnerBoxWidthDp = 96.dp
                    val avatarSizeDp = (laneHeightDp * 0.30f).coerceIn(13.dp, 18.dp)
                    participants.forEachIndexed { idx, runner ->
                        val runnerColor = Color(runner.colorHex)
                        val xPx = startXPaddingPx + (runner.progress.coerceIn(0f, 1f) * usableTrackWidthPx)
                        val yPx = idx * laneHeightPx
                        val runnerBoxWidthPx = with(density) { runnerBoxWidthDp.toPx() }
                        val runnerTopOffsetPx = yPx

                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = (xPx - runnerBoxWidthPx * 0.50f).roundToInt(),
                                        y = runnerTopOffsetPx.roundToInt()
                                    )
                                }
                                .width(runnerBoxWidthDp)
                                .height(laneHeightDp)
                        ) {
                            // Karakter pelari 2D chibi animasi (digambar di bawah label)
                            RaceCartoonRunner(
                                jerseyColor = runnerColor,
                                laneIndex = idx,
                                phase = if (isRunning) runPhase + (idx * 1.1f) else 0.1f,
                                isMoving = isRunning && !runner.isStunned && !runner.isFinished,
                                isBoosted = runner.isBoosted,
                                isStunned = runner.isStunned,
                                modifier = Modifier
                                    .size(width = runnerWidthDp, height = runnerHeightDp)
                                    .align(Alignment.BottomCenter)
                            )

                            // Avatar bulat + label @username sejajar tepat di atas kepala karakter
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 1.dp)
                            ) {
                                if (runner.avatarUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = runner.avatarUrl,
                                        contentDescription = stringResource(R.string.cd_user_avatar),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(avatarSizeDp)
                                            .clip(CircleShape)
                                            .border(1.2.dp, Color.White, CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(avatarSizeDp)
                                            .clip(CircleShape)
                                            .background(runnerColor)
                                            .border(1.2.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = runner.username.removePrefix("@").take(1).uppercase(),
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.96f),
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = when {
                                            runner.isStunned -> LiveRed
                                            runner.isBoosted -> LoveOrangeColor
                                            else -> Color(0xFF2B2B2B).copy(alpha = 0.35f)
                                        }
                                    )
                                ) {
                                    Text(
                                        text = "@${runner.username.removePrefix("@")}",
                                        fontSize = 7.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF1A2228),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp, vertical = 0.5.dp)
                                            .widthIn(max = 68.dp)
                                    )
                                }
                            }

                            // Label SPEED BOOST! saat mendapat boost Rose / Doughnut
                            if (runner.isBoosted && !runner.isStunned) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFE65100),
                                    border = BorderStroke(1.dp, Color(0xFFFFF176)),
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .offset(x = (-10).dp, y = 4.dp)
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

                    // Proyektil Bom Roket dengan jejak asap meluncur menuju target
                    rockets.forEach { rocket ->
                        val curProgress = rocket.startProgress +
                            (rocket.targetProgress - rocket.startProgress) * rocket.flightProgress
                        val rocketXPx = startXPaddingPx + (curProgress.coerceIn(0f, 1f) * usableTrackWidthPx)
                        val laneIdx = rocket.targetLaneIndex.coerceIn(0, (displayLaneCount - 1).coerceAtLeast(0))
                        val arcOffsetY = sin(rocket.flightProgress * PI).toFloat() * -20f
                        val rocketYPx = laneIdx * laneHeightPx + (laneHeightPx * 0.25f) + arcOffsetY

                        RaceRocketProjectileView(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = (rocketXPx - with(density) { 26.dp.toPx() }).roundToInt(),
                                        y = rocketYPx.roundToInt()
                                    )
                                }
                                .size(width = 52.dp, height = 28.dp)
                        )
                    }
                    }
                }
            }
        }
    }
}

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
                    enabled = !isRunning,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isFinished) GiftGold else ControlBtnBg,
                        contentColor = if (isFinished) ScoreboardFrameDark else Color.White,
                        disabledContainerColor = ConnectedGreen.copy(alpha = 0.35f),
                        disabledContentColor = Color.White
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isRunning) ConnectedGreen else Color.White.copy(alpha = 0.25f)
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

private fun formatRaceTimer(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
