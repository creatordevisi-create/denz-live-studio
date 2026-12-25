package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.game.RACE_TOP_ADVANCE_LIMIT
import com.example.game.RACE_TRACK_METERS
import com.example.game.RaceParticipant
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.GiftAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val RACE_CELEBRATION_HOLD_SECONDS = 7

private val SilverRankColor = Color(0xFFE2E8F0)
private val BronzeRankColor = Color(0xFFE59856)

private val CelebrationConfettiColors = listOf(
    Color(0xFFFFD54F),
    Color(0xFFFF5252),
    Color(0xFF00F2EA),
    Color(0xFF4ADE80),
    Color(0xFFFF80AB),
    Color(0xFFFFAB40),
    Color(0xFFA78BFA),
    Color(0xFFFFFFFF)
)

@Composable
fun RaceWinnerOverlay(
    roundNumber: Int,
    results: List<RaceParticipant>,
    waitingQueueCount: Int,
    onStartNewRound: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showRanksList by rememberSaveable(roundNumber) { mutableStateOf(false) }
    var showAllResults by rememberSaveable(roundNumber) { mutableStateOf(false) }
    var celebrationSecondsLeft by rememberSaveable(roundNumber) {
        mutableIntStateOf(RACE_CELEBRATION_HOLD_SECONDS)
    }
    var isHoldPaused by rememberSaveable(roundNumber) { mutableStateOf(false) }
    var hasTriggeredAutoAdvance by remember(roundNumber) { mutableStateOf(false) }

    val first = results.getOrNull(0)
    val second = results.getOrNull(1)
    val third = results.getOrNull(2)
    val allOthers = remember(results) {
        if (results.size > 3) results.drop(3) else emptyList()
    }
    val hasMoreThan20 = results.size > 20
    val visibleOthers = remember(allOthers, showAllResults) {
        if (showAllResults) allOthers else allOthers.take(17) // #4..#20
    }

    // Jam animasi 60fps untuk confetti berjatuhan, kilauan bintang piala, dan lompatan pemenang
    var celebrationClockSec by remember(roundNumber) { mutableFloatStateOf(0f) }
    LaunchedEffect(roundNumber) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val dt = ((frameNs - lastNs).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
                    celebrationClockSec += dt
                }
                lastNs = frameNs
            }
        }
    }

    // Tahan posisi & selebrasi pemenang selama 7 detik sebelum pindah ronde otomatis
    LaunchedEffect(roundNumber, isHoldPaused) {
        if (isHoldPaused) return@LaunchedEffect
        while (celebrationSecondsLeft > 0) {
            delay(1000L)
            celebrationSecondsLeft = (celebrationSecondsLeft - 1).coerceAtLeast(0)
        }
        if (!isHoldPaused && !hasTriggeredAutoAdvance) {
            hasTriggeredAutoAdvance = true
            onStartNewRound()
        }
    }

    // Animasi muncul bertahap 3 tangga podium (#3 -> #2 -> #1)
    val tier3Reveal = remember(roundNumber) { Animatable(0f) }
    val tier2Reveal = remember(roundNumber) { Animatable(0f) }
    val tier1Reveal = remember(roundNumber) { Animatable(0f) }
    LaunchedEffect(roundNumber, results.size) {
        tier3Reveal.snapTo(0f)
        tier2Reveal.snapTo(0f)
        tier1Reveal.snapTo(0f)
        launch {
            delay(70L)
            tier3Reveal.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            delay(180L)
            tier2Reveal.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            delay(300L)
            tier1Reveal.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.56f,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
    }

    val scratchPaths = remember { RunnerScratchPaths() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Cegah sentuhan pada overlay tembus ke lintasan di bawahnya
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
            .testTag("race_winner_overlay"),
        contentAlignment = Alignment.Center
    ) {
        val isCompactHeight = maxHeight < 345.dp
        val isWideViewport = maxWidth >= 560.dp

        // 1. Latar gelap transparan + sorotan emas hangat agar lintasan samar terlihat & fokus ke podium
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF33260B).copy(alpha = 0.62f),
                            Color(0xFF0A121C).copy(alpha = 0.76f),
                            Color(0xFF05080E).copy(alpha = 0.84f)
                        )
                    )
                )
        )

        // 2. Efek partikel confetti warna-warni berjatuhan & kilauan bintang di atas area podium
        if (results.isNotEmpty()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                drawPodiumConfettiAndSparkles(
                    clockSec = celebrationClockSec,
                    scratch = scratchPaths
                )
            }
        }

        // 3. Panel Podium Selebrasi Juara
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF101924).copy(alpha = 0.88f),
            border = BorderStroke(
                width = 1.6.dp,
                brush = Brush.horizontalGradient(listOf(GiftGold, TikTokCyan, GiftAmber))
            ),
            shadowElevation = 18.dp,
            modifier = Modifier
                .padding(horizontal = if (isCompactHeight) 12.dp else 14.dp, vertical = 4.dp)
                .fillMaxWidth()
                .widthIn(max = if (isWideViewport) 680.dp else 540.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = if (isCompactHeight) 12.dp else 16.dp,
                        vertical = if (isCompactHeight) 8.dp else 12.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 5.dp else 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Meriah
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = GiftGold,
                        modifier = Modifier.size(if (isCompactHeight) 20.dp else 24.dp)
                    )
                    Text(
                        text = stringResource(R.string.race_celebration_title, roundNumber),
                        fontSize = if (isCompactHeight) 13.5.sp else 16.sp,
                        fontWeight = FontWeight.Black,
                        color = GiftGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFFFFF59D),
                        modifier = Modifier.size(if (isCompactHeight) 16.dp else 19.dp)
                    )
                }

                if (results.isEmpty()) {
                    // Tangani kondisi waktu habis dengan 0 peserta secara aman
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioSurfaceElevated.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, StudioOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.race_celebration_empty_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ConnectingAmber,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.race_celebration_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    // Panggung 3 Tangga Podium: Kiri = #2 Perak, Tengah = #1 Emas (Paling Tinggi), Kanan = #3 Perunggu
                    val sprite1Height = if (isCompactHeight) 62.dp else 86.dp
                    val spriteSideHeight = if (isCompactHeight) 46.dp else 62.dp
                    val podium1Height = if (isCompactHeight) 48.dp else 68.dp
                    val podium2Height = if (isCompactHeight) 34.dp else 48.dp
                    val podium3Height = if (isCompactHeight) 24.dp else 36.dp

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (isCompactHeight) 2.dp else 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // Juara #2 (Kiri, Perak)
                        if (second != null) {
                            PodiumTierColumn(
                                rank = 2,
                                participant = second,
                                accentColor = SilverRankColor,
                                pedestalBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFFF8FAFC),
                                        Color(0xFFCBD5E1),
                                        Color(0xFF94A3B8),
                                        Color(0xFF475569)
                                    )
                                ),
                                pedestalRimColor = Color.White,
                                spriteHeight = spriteSideHeight,
                                pedestalHeight = podium2Height,
                                revealScale = tier2Reveal.value,
                                clockSecProvider = { celebrationClockSec },
                                isCompact = isCompactHeight,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        // Juara #1 (Tengah, Emas Paling Tinggi + Animasi Mengangkat Piala)
                        if (first != null) {
                            PodiumTierColumn(
                                rank = 1,
                                participant = first,
                                accentColor = GiftGold,
                                pedestalBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFFFFF9C4),
                                        Color(0xFFFFD54F),
                                        Color(0xFFF59E0B),
                                        Color(0xFFB45309)
                                    )
                                ),
                                pedestalRimColor = Color(0xFFFFFDE7),
                                spriteHeight = sprite1Height,
                                pedestalHeight = podium1Height,
                                revealScale = tier1Reveal.value,
                                clockSecProvider = { celebrationClockSec },
                                isCompact = isCompactHeight,
                                modifier = Modifier.weight(1.22f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1.22f))
                        }

                        // Juara #3 (Kanan, Perunggu)
                        if (third != null) {
                            PodiumTierColumn(
                                rank = 3,
                                participant = third,
                                accentColor = BronzeRankColor,
                                pedestalBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFFFED7AA),
                                        Color(0xFFE09F67),
                                        Color(0xFFC26A2B),
                                        Color(0xFF7C2D12)
                                    )
                                ),
                                pedestalRimColor = Color(0xFFFFEDD5),
                                spriteHeight = spriteSideHeight,
                                pedestalHeight = podium3Height,
                                revealScale = tier3Reveal.value,
                                clockSecProvider = { celebrationClockSec },
                                isCompact = isCompactHeight,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Ringkasan Top 10 & Tribun + tombol buka/tutup daftar peringkat #4..#N
                if (results.isNotEmpty()) {
                    val eliminatedCount = (results.count { !it.isHost } - RACE_TOP_ADVANCE_LIMIT).coerceAtLeast(0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (eliminatedCount > 0) {
                                "Top 10 otomatis lanjut • $eliminatedCount ke Tribun"
                            } else {
                                "Semua Top 10 otomatis lanjut ke babak berikutnya!"
                            },
                            fontSize = if (isCompactHeight) 10.sp else 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (eliminatedCount > 0) ConnectingAmber else ConnectedGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (allOthers.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = TikTokCyan.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        val nextOpen = !showRanksList
                                        showRanksList = nextOpen
                                        if (nextOpen) isHoldPaused = true
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (showRanksList) {
                                            stringResource(R.string.race_winner_hide_ranks)
                                        } else {
                                            stringResource(R.string.race_winner_show_ranks, results.size, allOthers.size)
                                        },
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TikTokCyan
                                    )
                                    Icon(
                                        imageVector = if (showRanksList) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = TikTokCyan,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Daftar peringkat #4..#N (collapsible agar panggung podium utama & tombol langsung terlihat di landscape)
                AnimatedVisibility(
                    visible = showRanksList && visibleOthers.isNotEmpty(),
                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HorizontalDivider(color = StudioOutline)
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = if (isCompactHeight) 96.dp else 128.dp)
                                .testTag("race_winner_list"),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            itemsIndexed(
                                items = visibleOthers,
                                key = { _, runner -> runner.userKey }
                            ) { index, runner ->
                                val rankNumber = index + 4
                                val runnerMeters = (runner.progress.coerceIn(0f, 1f) * RACE_TRACK_METERS).roundToInt()
                                val viewerRank = results.take(rankNumber).count { !it.isHost }
                                val advances = !runner.isHost && viewerRank <= RACE_TOP_ADVANCE_LIMIT
                                val pillLabel = when {
                                    runner.isHost -> "👑 HOST"
                                    advances -> "LOLOS"
                                    else -> "TRIBUN"
                                }
                                val pillColor = when {
                                    runner.isHost -> GiftGold
                                    advances -> ConnectedGreen
                                    else -> ConnectingAmber
                                }
                                val pillBg = when {
                                    runner.isHost -> Color(0xFFD50000).copy(alpha = 0.85f)
                                    advances -> ConnectedGreen.copy(alpha = 0.22f)
                                    else -> ConnectingAmber.copy(alpha = 0.22f)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            StudioSurfaceElevated.copy(alpha = 0.72f),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "#$rankNumber",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = TextSecondary
                                        )
                                        Text(
                                            text = "@${runner.username.removePrefix("@")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = formatRunnerResultMetric(runner, runnerMeters),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            fontSize = 10.sp
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = pillBg,
                                            border = BorderStroke(0.8.dp, pillColor)
                                        ) {
                                            Text(
                                                text = pillLabel,
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = pillColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (hasMoreThan20) {
                            TextButton(
                                onClick = {
                                    showAllResults = !showAllResults
                                    isHoldPaused = true
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .heightIn(min = 48.dp)
                                    .testTag("race_winner_toggle_all_button")
                            ) {
                                Icon(
                                    imageVector = if (showAllResults) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = TikTokCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (showAllResults) {
                                        stringResource(R.string.race_winner_show_top20)
                                    } else {
                                        stringResource(R.string.race_winner_show_all, results.size)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TikTokCyan
                                )
                            }
                        }
                    }
                }

                if (waitingQueueCount > 0 && !isCompactHeight) {
                    Text(
                        text = stringResource(R.string.race_winner_queue_hint, waitingQueueCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = TikTokCyan,
                        textAlign = TextAlign.Center
                    )
                }

                // Indikator timer selebrasi 7 detik sebelum lanjut ronde otomatis (bisa diketuk untuk tahan/lanjut)
                val targetProgress = celebrationSecondsLeft.toFloat() / RACE_CELEBRATION_HOLD_SECONDS.toFloat()
                val animatedHoldProgress by animateFloatAsState(
                    targetValue = targetProgress.coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
                    label = "celebrationHoldProgress"
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isHoldPaused) {
                        ConnectingAmber.copy(alpha = 0.16f)
                    } else {
                        GiftGold.copy(alpha = 0.12f)
                    },
                    border = BorderStroke(
                        0.9.dp,
                        if (isHoldPaused) ConnectingAmber.copy(alpha = 0.65f) else GiftGold.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            isHoldPaused = !isHoldPaused
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isHoldPaused) Icons.Rounded.PlayCircle else Icons.Rounded.PauseCircle,
                                contentDescription = null,
                                tint = if (isHoldPaused) ConnectingAmber else GiftGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isHoldPaused) {
                                    stringResource(R.string.race_celebration_paused)
                                } else {
                                    stringResource(R.string.race_celebration_auto_next, celebrationSecondsLeft)
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isHoldPaused) ConnectingAmber else Color(0xFFFFF3C4),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        LinearProgressIndicator(
                            progress = { animatedHoldProgress },
                            color = if (isHoldPaused) ConnectingAmber else GiftGold,
                            trackColor = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }

                // Tombol Aksi: Reset Sesi & Mulai Lagi (Ronde Baru)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            hasTriggeredAutoAdvance = true
                            onReset()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                        border = BorderStroke(1.dp, StudioOutline),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("race_winner_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.race_btn_reset),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    Button(
                        onClick = {
                            hasTriggeredAutoAdvance = true
                            onStartNewRound()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ConnectedGreen,
                            contentColor = StudioCharcoal
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("race_new_round_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.race_btn_play_again),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PodiumTierColumn(
    rank: Int,
    participant: RaceParticipant,
    accentColor: Color,
    pedestalBrush: Brush,
    pedestalRimColor: Color,
    spriteHeight: Dp,
    pedestalHeight: Dp,
    revealScale: Float,
    clockSecProvider: () -> Float,
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    val isChampion = rank == 1
    val meters = (participant.progress.coerceIn(0f, 1f) * RACE_TRACK_METERS).roundToInt()

    Column(
        modifier = modifier.graphicsLayer {
            val s = revealScale.coerceIn(0f, 1.15f)
            scaleX = 0.84f + 0.16f * s.coerceAtMost(1f)
            scaleY = s.coerceAtLeast(0.05f)
            transformOrigin = TransformOrigin(0.5f, 1f)
            alpha = revealScale.coerceIn(0f, 1f)
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        // Karakter pemenang berdiri di atas puncak podium
        RaceCelebrationPodiumRunner(
            jerseyColor = if (participant.isHost) Color(0xFFD50000) else Color(participant.colorHex),
            laneIndex = participant.laneIndex,
            rank = rank,
            isHost = participant.isHost,
            clockSecProvider = clockSecProvider,
            modifier = Modifier.size(
                width = spriteHeight * 1.05f,
                height = spriteHeight
            )
        )

        // Blok Tangga Podium 3D (Emas / Perak / Perunggu)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(pedestalHeight)
                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                .background(pedestalBrush)
                .border(
                    width = if (isChampion) 1.8.dp else 1.2.dp,
                    color = pedestalRimColor.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            // Garis kilau bibir atas podium
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(if (isChampion) 5.dp else 3.5.dp)
                    .background(pedestalRimColor.copy(alpha = 0.72f))
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "#$rank",
                    fontSize = when {
                        isChampion && isCompact -> 16.sp
                        isChampion -> 22.sp
                        isCompact -> 12.sp
                        else -> 15.sp
                    },
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF1A1408),
                    lineHeight = 20.sp
                )
                if (!isCompact || isChampion) {
                    Text(
                        text = if (isChampion) "JUARA 1" else "JUARA $rank",
                        fontSize = if (isChampion) 8.5.sp else 7.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF231807).copy(alpha = 0.85f),
                        letterSpacing = 0.4.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Kartu identitas di bawah podium: Avatar + @username + Total jarak/waktu
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = accentColor.copy(alpha = if (isChampion) 0.22f else 0.12f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.75f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 5.dp, vertical = if (isCompact) 3.dp else 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PodiumMiniAvatar(
                        participant = participant,
                        accentColor = accentColor,
                        sizeDp = if (isChampion) 22.dp else 18.dp
                    )
                    Text(
                        text = "@${participant.username.removePrefix("@")}",
                        fontSize = if (isChampion) 11.sp else 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (participant.isHost) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFD50000),
                            border = BorderStroke(0.7.dp, GiftGold)
                        ) {
                            Text(
                                text = "👑 HOST",
                                fontSize = 6.5.sp,
                                fontWeight = FontWeight.Black,
                                color = GiftGold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                            )
                        }
                    }
                    Text(
                        text = formatRunnerResultMetric(participant, meters),
                        fontSize = if (isChampion) 9.5.sp else 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PodiumMiniAvatar(
    participant: RaceParticipant,
    accentColor: Color,
    sizeDp: Dp
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(Color(participant.colorHex))
            .border(1.4.dp, accentColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = participant.username.removePrefix("@").take(1).uppercase().ifBlank { "?" },
            fontSize = (sizeDp.value * 0.48f).sp,
            fontWeight = FontWeight.ExtraBold,
            color = StudioCharcoal
        )
        if (participant.avatarUrl.isNotBlank()) {
            val request = remember(participant.avatarUrl, context) {
                buildAvatarImageRequest(
                    context = context,
                    avatarUrl = participant.avatarUrl,
                    sizePx = 72,
                    crossfade = false
                )
            }
            AsyncImage(
                model = request,
                contentDescription = stringResource(R.string.cd_user_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape)
            )
        }
    }
}

private fun formatRunnerResultMetric(participant: RaceParticipant, meters: Int): String {
    val finishMs = participant.finishTimeMs
    return if (finishMs != null && finishMs > 0L && participant.isFinished) {
        val totalSecs = finishMs / 1000.0
        val mins = (totalSecs / 60.0).toInt()
        val secs = totalSecs % 60.0
        val timeLabel = if (mins > 0) {
            String.format(Locale.US, "%d:%04.1f", mins, secs)
        } else {
            String.format(Locale.US, "%.1fd", secs)
        }
        "${meters}m • $timeLabel"
    } else {
        "${meters}m • ${(participant.progress * 100).toInt()}%"
    }
}

/**
 * Menggambar partikel confetti warna-warni berjatuhan & kilauan bintang podium 60fps.
 */
private fun DrawScope.drawPodiumConfettiAndSparkles(
    clockSec: Float,
    scratch: RunnerScratchPaths
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    // 48 partikel confetti pita + lingkaran warna-warni berjatuhan dari atas layar
    val confettiCount = 48
    for (i in 0 until confettiCount) {
        val baseX = ((i * 67 + 13) % 100) / 100f
        val fallSpeed = 0.16f + ((i * 23) % 12) * 0.022f
        val progressY = (clockSec * fallSpeed + i * 0.097f) % 1f
        val sway = sin(clockSec * (2.6f + (i % 4) * 0.6f) + i * 1.1f) * 14.dp.toPx()
        val cx = (baseX * w + sway).coerceIn(4f, (w - 4f).coerceAtLeast(4f))
        val cy = progressY * (h + 24.dp.toPx()) - 12.dp.toPx()
        val color = CelebrationConfettiColors[i % CelebrationConfettiColors.size]
        val flutter = abs(cos(clockSec * (4.5f + (i % 5)) + i))
        val tiltDeg = (clockSec * (75f + (i % 3) * 35f) + i * 29f) % 360f

        when (i % 3) {
            0 -> {
                val rectW = (7.dp.toPx() * (0.35f + 0.65f * flutter)).coerceAtLeast(2.2f)
                val rectH = 4.2.dp.toPx()
                rotate(degrees = tiltDeg, pivot = Offset(cx, cy)) {
                    drawRect(
                        color = color.copy(alpha = 0.90f),
                        topLeft = Offset(cx - rectW * 0.5f, cy - rectH * 0.5f),
                        size = Size(rectW, rectH)
                    )
                }
            }
            1 -> {
                drawCircle(
                    color = color.copy(alpha = 0.85f),
                    radius = (2.6.dp.toPx() * (0.65f + 0.35f * flutter)),
                    center = Offset(cx, cy)
                )
            }
            else -> {
                val ribbonW = 3.dp.toPx()
                val ribbonH = (8.5.dp.toPx() * (0.4f + 0.6f * flutter)).coerceAtLeast(3f)
                rotate(degrees = -tiltDeg, pivot = Offset(cx, cy)) {
                    drawRect(
                        color = color.copy(alpha = 0.88f),
                        topLeft = Offset(cx - ribbonW * 0.5f, cy - ribbonH * 0.5f),
                        size = Size(ribbonW, ribbonH)
                    )
                }
            }
        }
    }

    // 10 kilauan bintang (sparkle) berkilau di sekitar area podium atas & tengah
    for (s in 0 until 10) {
        val sx = w * (0.14f + ((s * 37 + 11) % 72) / 100f)
        val sy = h * (0.10f + ((s * 29 + 5) % 48) / 100f)
        val pulse = 0.25f + 0.75f * abs(sin(clockSec * 3.8f + s * 0.95f))
        val starR = (5.5.dp.toPx() * pulse).coerceAtLeast(2f)
        drawSparkleFourPoint(
            center = Offset(sx, sy),
            outerR = starR,
            color = if (s % 2 == 0) Color(0xFFFFF59D) else Color.White,
            alpha = (0.35f + 0.65f * pulse).coerceIn(0.25f, 1f),
            scratch = scratch
        )
    }
}
