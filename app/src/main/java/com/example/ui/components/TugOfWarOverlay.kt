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
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.game.TugOfWarUiState
import com.example.game.TugPlayer
import com.example.game.TugStatus
import com.example.game.TugTeam
import com.example.model.TikTokComment
import com.example.model.WebSocketStatus
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.GiftGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TikTokCyan
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val HudNavyBg = Color(0xFF1B2838)
private val HudSlateBg = Color(0xFF233244)
private val HudBorder = Color(0xFF475569)
private val TeamRedColor = Color(0xFFFF3D57)
private val TeamRedDeep = Color(0xFFB71C1C)
private val TeamBlueColor = Color(0xFF2979FF)
private val TeamBlueDeep = Color(0xFF0D47A1)

@Composable
fun TugOfWarOverlay(
    state: TugOfWarUiState,
    comments: List<TikTokComment> = emptyList(),
    wsStatus: WebSocketStatus = WebSocketStatus.DISCONNECTED,
    wsRawMessageCount: Int = 0,
    wsParsedEventCount: Int = 0,
    wsLastEventLabel: String = "",
    isCleanScreenMode: Boolean = false,
    onToggleCleanScreenMode: () -> Unit = {},
    onStartMatch: () -> Unit = {},
    onResetSession: () -> Unit = {},
    onStartNewRound: () -> Unit = {},
    onToggleSoundMute: () -> Unit = {},
    onToggleTestPanel: () -> Unit = {},
    onSwitchToRaceGame: () -> Unit = {},
    onHideGame: () -> Unit = {},
    onSimulatePullRed: () -> Unit = {},
    onSimulatePullBlue: () -> Unit = {},
    onSimulateGiftRed: () -> Unit = {},
    onSimulateGiftBlue: () -> Unit = {},
    onSimulateJoinCrowd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isRunning = state.status == TugStatus.RUNNING
    val isCountdown = state.status == TugStatus.COUNTDOWN
    val isFinished = state.status == TugStatus.FINISHED

    // Screen shake saat ada gift besar masuk atau saat tali hampir menyentuh garis batas (>75%)
    val shakeAnim = remember { Animatable(0f) }
    LaunchedEffect(state.screenShakeTriggerMs) {
        if (state.screenShakeTriggerMs <= 0L) return@LaunchedEffect
        val steps = listOf(1f, -0.88f, 0.72f, -0.55f, 0.38f, -0.20f, 0f)
        for (target in steps) {
            shakeAnim.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = 42, easing = LinearEasing)
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "tug_hud_tension")
    val criticalShakePhase by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 90, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "critical_shake"
    )
    val isNearBoundary = isRunning && abs(state.ropePosition) >= 0.75f
    val tensionShakeX = if (isNearBoundary) criticalShakePhase * 3.5f else 0f

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF162230),
                        Color(0xFF121C28)
                    )
                )
            )
            .graphicsLayer {
                translationX = shakeAnim.value * 13f + tensionShakeX
                translationY = shakeAnim.value * 7f
            }
            .padding(horizontal = 6.dp, vertical = 5.dp)
            .testTag("tug_of_war_overlay"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Tata letak 2 kolom besar: Kiri (HUD Arcade + Arena Stadion 2D), Kanan (Toolbar Aksi + KOMENTAR LIVE)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Kolom Kiri: Header Arcade + Arena 2D Tarik Tambang
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .weight(2.6f)
                        .fillMaxHeight()
                ) {
                    TugOfWarArcadeHeader(
                        state = state,
                        onStartMatch = onStartMatch
                    )

                    // Notifikasi singkat
                    AnimatedVisibility(
                        visible = !state.noticeBanner.isNullOrBlank(),
                        enter = fadeIn(tween(180)) + slideInVertically { -it / 2 },
                        exit = fadeOut(tween(180)) + slideOutVertically { -it / 2 },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        state.noticeBanner?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = HudNavyBg.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, GiftGold)
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFF8E1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        TugOfWarArenaStage(
                            state = state,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Countdown 3 - 2 - 1 - TARIK!
                        if ((isCountdown || isRunning) && !state.countdownLabel.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.Black.copy(alpha = 0.78f),
                                border = BorderStroke(2.5.dp, GiftGold),
                                shadowElevation = 12.dp,
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                Text(
                                    text = state.countdownLabel,
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Black,
                                    color = GiftGold,
                                    modifier = Modifier.padding(horizontal = 26.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                // Kolom Kanan: Toolbar Kontrol Atas + Panel KOMENTAR LIVE
                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    TugOfWarRightToolbar(
                        state = state,
                        isCleanScreenMode = isCleanScreenMode,
                        onStartMatch = onStartMatch,
                        onResetSession = onResetSession,
                        onSwitchToRaceGame = onSwitchToRaceGame,
                        onToggleSoundMute = onToggleSoundMute,
                        onToggleTestPanel = onToggleTestPanel,
                        onToggleCleanScreenMode = onToggleCleanScreenMode,
                        onHideGame = onHideGame
                    )

                    RaceLiveCommentsPanel(
                        comments = comments,
                        wsStatus = wsStatus,
                        wsRawMessageCount = wsRawMessageCount,
                        wsParsedEventCount = wsParsedEventCount,
                        wsLastEventLabel = wsLastEventLabel,
                        supportHintText = stringResource(R.string.tug_comments_support_hint),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }

            // Overlay Kemenangan + Konfeti + Sorotan MVP
            androidx.compose.animation.AnimatedVisibility(
                visible = isFinished && state.winnerTeam != null,
                enter = fadeIn(tween(240)) + scaleIn(
                    initialScale = 0.90f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                ),
                exit = fadeOut(tween(180)),
                modifier = Modifier.fillMaxSize()
            ) {
                state.winnerTeam?.let { winner ->
                    TugOfWarVictoryOverlay(
                        winnerTeam = winner,
                        roundNumber = state.roundNumber,
                        mvpPlayer = state.mvpPlayer,
                        redScore = state.redPowerScore.roundToInt(),
                        blueScore = state.bluePowerScore.roundToInt(),
                        countdownSeconds = state.postWinCountdownSeconds,
                        onStartNewRound = onStartNewRound,
                        onResetSession = onResetSession,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Panel Tes Simulasi Ringkas (saat dibuka)
        AnimatedVisibility(visible = state.isTestPanelOpen && !isCleanScreenMode) {
            TugOfWarTestStrip(
                onSimulatePullRed = onSimulatePullRed,
                onSimulatePullBlue = onSimulatePullBlue,
                onSimulateGiftRed = onSimulateGiftRed,
                onSimulateGiftBlue = onSimulateGiftBlue,
                onSimulateJoinCrowd = onSimulateJoinCrowd
            )
        }
    }
}

@Composable
private fun TugOfWarArcadeHeader(
    state: TugOfWarUiState,
    onStartMatch: () -> Unit
) {
    val animatedRopePos by animateFloatAsState(
        targetValue = state.ropePosition.coerceIn(-1f, 1f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "hud_power_bar"
    )
    val redFraction = (0.5f - animatedRopePos * 0.45f).coerceIn(0.08f, 0.92f)
    val mins = (state.remainingSeconds / 60).coerceAtLeast(0)
    val secs = (state.remainingSeconds % 60).coerceAtLeast(0)
    val timerText = String.format(Locale.US, "%02d:%02d", mins, secs)
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val redPowerFmt = "${numberFmt.format(state.redPowerScore.roundToInt())} PWR"
    val bluePowerFmt = "${numberFmt.format(state.bluePowerScore.roundToInt())} PWR"

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Baris 1: Pelat Judul Tengah "TARIK TAMBANG • RONDE #X" + Tombol Mulai saat Lobby + Timer
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp, topStart = 6.dp, topEnd = 6.dp),
                color = HudNavyBg,
                border = BorderStroke(1.4.dp, Brush.horizontalGradient(listOf(TeamRedColor, GiftGold, TeamBlueColor))),
                shadowElevation = 4.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.tug_hud_title, state.roundNumber),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF0F172A),
                        border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.75f))
                    ) {
                        Text(
                            text = timerText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            color = if (state.remainingSeconds <= 15 && state.status == TugStatus.RUNNING) {
                                TeamRedColor
                            } else {
                                Color.White
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.5.dp)
                        )
                    }
                    if (state.status == TugStatus.LOBBY || state.status == TugStatus.FINISHED) {
                        Button(
                            onClick = onStartMatch,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ConnectedGreen,
                                contentColor = Color.Black
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tug_start_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = stringResource(R.string.tug_btn_start),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        // Baris 2: Banner MERAH (N) <--- Power Bar Merah vs Biru dengan spark tengah ---> BIRU (N)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // Shield Tim Merah
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TeamRedDeep,
                border = BorderStroke(1.4.dp, Color(0xFFFF8A80)),
                shadowElevation = 4.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.28f))
                            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.tug_team_red_count, state.redTeamCount),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Text(
                            text = redPowerFmt,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFE4E6)
                        )
                    }
                }
            }

            // Arcade Power Bar Merah vs Biru dengan penanda emas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(18.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0F172A))
                    .border(1.3.dp, Color(0xFF94A3B8), RoundedCornerShape(6.dp))
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(redFraction)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(TeamRedDeep, TeamRedColor, Color(0xFFFF8A65))
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f - redFraction)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF38BDF8), TeamBlueColor, TeamBlueDeep)
                                )
                            )
                    )
                }
                // Pembagi tengah berkilau emas
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(redFraction)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = 3.dp)
                            .width(6.dp)
                            .fillMaxHeight()
                            .background(GiftGold)
                            .border(1.dp, Color.White, RoundedCornerShape(2.dp))
                    )
                }
            }

            // Shield Tim Biru
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TeamBlueDeep,
                border = BorderStroke(1.4.dp, Color(0xFF80D8FF)),
                shadowElevation = 4.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.tug_team_blue_count, state.blueTeamCount),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Text(
                            text = bluePowerFmt,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE0F2FE)
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.28f))
                            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TugOfWarRightToolbar(
    state: TugOfWarUiState,
    isCleanScreenMode: Boolean,
    onStartMatch: () -> Unit,
    onResetSession: () -> Unit,
    onSwitchToRaceGame: () -> Unit,
    onToggleSoundMute: () -> Unit,
    onToggleTestPanel: () -> Unit,
    onToggleCleanScreenMode: () -> Unit,
    onHideGame: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = HudSlateBg.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, HudBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 2.dp, vertical = 1.dp)
        ) {
            if (state.status == TugStatus.LOBBY || state.status == TugStatus.FINISHED) {
                IconButton(
                    onClick = onStartMatch,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = ConnectedGreen.copy(alpha = 0.22f),
                        contentColor = ConnectedGreen
                    ),
                    modifier = Modifier.testTag("tug_toolbar_start_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.tug_btn_start),
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onResetSession,
                    colors = IconButtonDefaults.iconButtonColors(contentColor = TextPrimary),
                    modifier = Modifier.testTag("tug_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.tug_cd_reset),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            IconButton(
                onClick = onSwitchToRaceGame,
                colors = IconButtonDefaults.iconButtonColors(contentColor = GiftGold),
                modifier = Modifier.testTag("tug_switch_to_race_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DirectionsRun,
                    contentDescription = stringResource(R.string.tug_cd_switch_to_race),
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onToggleSoundMute,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = if (state.isSoundMuted) TeamRedColor else TextPrimary
                ),
                modifier = Modifier.testTag("tug_mute_button")
            ) {
                Icon(
                    imageVector = if (state.isSoundMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.cd_toggle_race_sound),
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onToggleTestPanel,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = if (state.isTestPanelOpen) TikTokCyan else TextPrimary
                ),
                modifier = Modifier.testTag("tug_test_panel_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Science,
                    contentDescription = stringResource(R.string.tug_cd_test_panel),
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onToggleCleanScreenMode,
                colors = IconButtonDefaults.iconButtonColors(contentColor = TextPrimary),
                modifier = Modifier.testTag("tug_clean_screen_button")
            ) {
                Icon(
                    imageVector = if (isCleanScreenMode) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = stringResource(
                        if (isCleanScreenMode) R.string.cd_disable_clean_screen else R.string.cd_enable_clean_screen
                    ),
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onHideGame,
                colors = IconButtonDefaults.iconButtonColors(contentColor = TextPrimary),
                modifier = Modifier.testTag("tug_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.tug_cd_close),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun TugOfWarVictoryOverlay(
    winnerTeam: TugTeam,
    roundNumber: Int,
    mvpPlayer: TugPlayer?,
    redScore: Int,
    blueScore: Int,
    countdownSeconds: Int,
    onStartNewRound: () -> Unit,
    onResetSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRedWin = winnerTeam == TugTeam.RED
    val teamColor = if (isRedWin) TeamRedColor else TeamBlueColor
    val teamBannerText = stringResource(
        if (isRedWin) R.string.tug_winner_red_banner else R.string.tug_winner_blue_banner
    )

    val confettiAnim = rememberInfiniteTransition(label = "tug_confetti")
    val confettiPhase by confettiAnim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confetti_fall"
    )
    val confettiParticles = remember {
        val rng = Random(2026)
        val palette = listOf(TeamRedColor, TeamBlueColor, GiftGold, ConnectedGreen, TikTokCyan, Color.White)
        List(44) { idx ->
            Triple(
                rng.nextFloat(),
                rng.nextFloat(),
                palette[idx % palette.size]
            )
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.68f))
            .testTag("tug_victory_overlay")
    ) {
        // Konfeti warna-warni
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            confettiParticles.forEachIndexed { idx, (xRatio, yOffset, col) ->
                val y = ((yOffset + confettiPhase) % 1f) * h
                val sway = sin((confettiPhase * 4f + idx) * PI.toFloat()) * 14f
                val x = xRatio * w + sway
                drawRect(
                    color = col.copy(alpha = 0.90f),
                    topLeft = Offset(x, y),
                    size = Size(9f, 5f)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = HudNavyBg.copy(alpha = 0.96f),
            border = BorderStroke(2.2.dp, teamColor),
            shadowElevation = 16.dp,
            modifier = Modifier.padding(16.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = GiftGold,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = teamBannerText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = GiftGold
                    )
                }

                Text(
                    text = "Ronde #$roundNumber  •  Merah $redScore PWR vs Biru $blueScore PWR",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.85f)
                )

                // Kartu Sorotan MVP dengan Foto Profil Asli
                if (mvpPlayer != null) {
                    val context = LocalContext.current
                    val mvpName = mvpPlayer.username.trim().removePrefix("@").ifBlank { "Penonton" }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.42f),
                        border = BorderStroke(1.2.dp, GiftGold.copy(alpha = 0.85f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (mvpPlayer.team == TugTeam.RED) TeamRedDeep else TeamBlueDeep)
                                    .border(2.dp, GiftGold, CircleShape)
                            ) {
                                Text(
                                    text = mvpName.firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                                if (mvpPlayer.avatarUrl.isNotBlank()) {
                                    val req = remember(mvpPlayer.avatarUrl, context) {
                                        buildAvatarImageRequest(
                                            context = context,
                                            avatarUrl = mvpPlayer.avatarUrl,
                                            sizePx = 128,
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
                            Column {
                                Text(
                                    text = "MVP RONDE INI",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = GiftGold
                                )
                                Text(
                                    text = "@$mvpName",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Total Kontribusi: ${mvpPlayer.totalPullPower.roundToInt()} PWR",
                                    fontSize = 10.sp,
                                    color = TikTokCyan
                                )
                            }
                        }
                    }
                }

                if (countdownSeconds > 0) {
                    Text(
                        text = stringResource(R.string.tug_next_round_countdown, countdownSeconds),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GiftGold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onStartNewRound,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ConnectedGreen,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tug_play_again_button")
                    ) {
                        Text(
                            text = stringResource(R.string.race_btn_play_again),
                            fontWeight = FontWeight.Black
                        )
                    }
                    OutlinedButton(
                        onClick = onResetSession,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tug_victory_reset_button")
                    ) {
                        Text(text = stringResource(R.string.race_btn_reset))
                    }
                }
            }
        }
    }
}

@Composable
private fun TugOfWarTestStrip(
    onSimulatePullRed: () -> Unit,
    onSimulatePullBlue: () -> Unit,
    onSimulateGiftRed: () -> Unit,
    onSimulateGiftBlue: () -> Unit,
    onSimulateJoinCrowd: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = HudNavyBg.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tug_test_strip")
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            OutlinedButton(
                onClick = onSimulateJoinCrowd,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, TikTokCyan),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TikTokCyan),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.tug_sim_join), fontSize = 10.sp)
            }
            OutlinedButton(
                onClick = onSimulatePullRed,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, TeamRedColor),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TeamRedColor),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.tug_sim_pull_red), fontSize = 10.sp)
            }
            OutlinedButton(
                onClick = onSimulatePullBlue,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, TeamBlueColor),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TeamBlueColor),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.tug_sim_pull_blue), fontSize = 10.sp)
            }
            OutlinedButton(
                onClick = onSimulateGiftRed,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, GiftGold),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = GiftGold),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(stringResource(R.string.tug_sim_gift_red), fontSize = 10.sp)
            }
            OutlinedButton(
                onClick = onSimulateGiftBlue,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, GiftGold),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = GiftGold),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(stringResource(R.string.tug_sim_gift_blue), fontSize = 10.sp)
            }
        }
    }
}
