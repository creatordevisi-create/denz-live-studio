package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.game.TugOfWarUiState
import com.example.game.TugPlayer
import com.example.game.TugStatus
import com.example.game.TugTeam
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val ArenaRedGlow = Color(0xFFFF3D57)
private val ArenaRedSolid = Color(0xFFD32F2F)
private val ArenaBlueGlow = Color(0xFF2979FF)
private val ArenaGold = Color(0xFFFFD54F)

@Composable
fun TugOfWarArenaStage(
    state: TugOfWarUiState,
    modifier: Modifier = Modifier
) {
    var frameClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.isGameModeVisible, state.status) {
        if (!state.isGameModeVisible) return@LaunchedEffect
        while (true) {
            withFrameNanos {
                frameClockMs = System.currentTimeMillis()
            }
        }
    }

    // Pergerakan halus pita tengah & formasi mengikuti Power Bar (spring physics)
    val animatedRopePos by animateFloatAsState(
        targetValue = state.ropePosition.coerceIn(-1f, 1f),
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 240f),
        label = "rope_position"
    )

    // Goyangan/sentakan tarikan halus pada keseluruhan tali + karakter setiap ada komentar/like/gift baru
    val pullBurstSurge = remember { Animatable(0f) }
    LaunchedEffect(state.lastPullBurstMs) {
        if (state.lastPullBurstMs <= 0L) return@LaunchedEffect
        val dir = if (state.lastPullTeam == TugTeam.RED) -1f else 1f
        pullBurstSurge.animateTo(
            targetValue = dir,
            animationSpec = tween(durationMillis = 85, easing = FastOutSlowInEasing)
        )
        pullBurstSurge.animateTo(
            targetValue = 0f,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = 280f)
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "arena_fx")
    val flagFlutter by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flag_flutter"
    )
    val borderPulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 360, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "danger_border_pulse"
    )
    val crowdHopPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 920, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "crowd_hop"
    )

    val isCriticalTension = state.status == TugStatus.RUNNING && abs(animatedRopePos) >= 0.75f
    val leadingTeam = if (animatedRopePos < 0f) TugTeam.RED else TugTeam.BLUE
    val hasRecentGiftFlash = (frameClockMs - state.giftFlashTriggerMs) in 0L..1200L
    val hasRecentPullAura = (frameClockMs - state.lastPullBurstMs) in 0L..900L

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clipToBounds()
            .border(
                width = if (isCriticalTension) 3.dp else 1.5.dp,
                color = when {
                    isCriticalTension && leadingTeam == TugTeam.RED -> ArenaRedGlow.copy(alpha = borderPulse)
                    isCriticalTension && leadingTeam == TugTeam.BLUE -> ArenaBlueGlow.copy(alpha = borderPulse)
                    else -> Color(0xFF475569).copy(alpha = 0.85f)
                },
                shape = RoundedCornerShape(14.dp)
            )
            .testTag("tug_arena_stage")
    ) {
        val density = LocalDensity.current
        val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // Jalur tanah di drawable arena_tarik_tambang berada di ~74%-77% tinggi gambar
        val feetY = stageH * 0.772f
        val baseSpritePx = (stageH * 0.475f).coerceIn(
            with(density) { 80.dp.toPx() },
            with(density) { 132.dp.toPx() }
        )
        val hostSpritePx = baseSpritePx * 1.115f
        val ropeY = feetY - (TUG_SPRITE_FEET_BOTTOM_FRACTION - TUG_SPRITE_ROPE_Y_FRACTION) * baseSpritePx

        val centerX = stageW * 0.50f
        val halfWinSpan = stageW * 0.28f
        val surgePx = pullBurstSurge.value * with(density) { 5.5.dp.toPx() }
        val knotX = centerX + animatedRopePos * halfWinSpan + surgePx

        // =========================================================================
        // LAPISAN PALING BELAKANG (zIndex 0..1): Arena Stadion & Penonton Tribun
        // =========================================================================
        Image(
            painter = painterResource(id = R.drawable.arena_tarik_tambang),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(0f)
        )

        if (state.tribuneSpectators.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth(0.50f)
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, (stageH * 0.485f).roundToInt()) }
                    .zIndex(1f)
            ) {
                state.tribuneSpectators.take(12).forEachIndexed { idx, spec ->
                    key(spec.userKey) {
                        val hop = abs(sin((crowdHopPhase + idx * 0.19f) * 2f * PI.toFloat())) * -3.5f
                        TribuneAvatarBadge(
                            player = spec,
                            modifier = Modifier.graphicsLayer { translationY = hop }
                        )
                    }
                }
            }
        }

        if (isCriticalTension) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
            ) {
                val targetBoundaryX = if (leadingTeam == TugTeam.RED) centerX - halfWinSpan else centerX + halfWinSpan
                val sparkColor = if (leadingTeam == TugTeam.RED) ArenaGold else Color(0xFF80D8FF)
                val lineTop = stageH * 0.60f
                val lineBottom = stageH * 0.88f
                drawLine(
                    color = sparkColor.copy(alpha = borderPulse * 0.45f),
                    start = Offset(targetBoundaryX, lineTop),
                    end = Offset(targetBoundaryX, lineBottom),
                    strokeWidth = 8f,
                    cap = StrokeCap.Round
                )
                for (k in 0..4) {
                    val sy = lineTop + ((lineBottom - lineTop) / 5f) * (k + 0.5f)
                    val dx = sin((frameClockMs / 90f) + k) * 8f
                    drawCircle(
                        color = sparkColor.copy(alpha = borderPulse),
                        radius = 3.5f + (k % 2) * 1.8f,
                        center = Offset(targetBoundaryX + dx, sy)
                    )
                }
            }
        }

        // =========================================================================
        // PERHITUNGAN FORMASI BARISAN PEMAIN (Rapi, kepala tidak saling menutupi)
        // =========================================================================
        val redCount = state.topRedPullers.size
        val blueCount = state.topBluePullers.size
        val maxSideSpan = stageW * 0.33f
        val spacingRed = if (redCount > 1) {
            (maxSideSpan / (redCount - 1).coerceAtLeast(1)).coerceIn(baseSpritePx * 0.33f, baseSpritePx * 0.43f)
        } else {
            baseSpritePx * 0.38f
        }
        val spacingBlue = if (blueCount > 1) {
            (maxSideSpan / (blueCount - 1).coerceAtLeast(1)).coerceIn(baseSpritePx * 0.33f, baseSpritePx * 0.43f)
        } else {
            baseSpritePx * 0.38f
        }

        val centerHandGap = stageW * 0.095f
        val redFrontHandX = knotX - centerHandGap
        val blueFrontHandX = knotX + centerHandGap

        val redPlacements = state.topRedPullers.mapIndexed { index, player ->
            val spritePx = if (player.isHost) hostSpritePx else baseSpritePx
            val desiredHandX = redFrontHandX - index * spacingRed
            val rawLeftX = desiredHandX - spritePx * TUG_SPRITE_HAND_X_RED
            val clampedLeftX = rawLeftX.coerceIn(-spritePx * 0.16f, stageW - spritePx * 0.84f)
            val topY = ropeY - spritePx * TUG_SPRITE_ROPE_Y_FRACTION
            PlayerSpritePlacement(player, index, spritePx, clampedLeftX, topY)
        }

        val bluePlacements = state.topBluePullers.mapIndexed { index, player ->
            val spritePx = if (player.isHost) hostSpritePx else baseSpritePx
            val desiredHandX = blueFrontHandX + index * spacingBlue
            val rawLeftX = desiredHandX - spritePx * TUG_SPRITE_HAND_X_BLUE
            val clampedLeftX = rawLeftX.coerceIn(-spritePx * 0.16f, stageW - spritePx * 0.84f)
            val topY = ropeY - spritePx * TUG_SPRITE_ROPE_Y_FRACTION
            PlayerSpritePlacement(player, index, spritePx, clampedLeftX, topY)
        }

        // Ujung kiri & kanan SATU tali tambang utama memanjang hingga melewati pemain paling belakang kedua tim
        val ropeLeftEndX = if (redPlacements.isNotEmpty()) {
            val back = redPlacements.last()
            (back.leftX + back.spritePx * 0.14f).coerceAtLeast(6f)
        } else {
            (knotX - stageW * 0.28f).coerceAtLeast(6f)
        }
        val ropeRightEndX = if (bluePlacements.isNotEmpty()) {
            val back = bluePlacements.last()
            (back.leftX + back.spritePx * 0.86f).coerceAtMost(stageW - 6f)
        } else {
            (knotX + stageW * 0.28f).coerceAtMost(stageW - 6f)
        }

        // =========================================================================
        // LAPISAN TENGAH (zIndex 10f): SATU Tali Tambang Utama + Pita Tengah Merah-Emas
        // =========================================================================
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(10f)
        ) {
            val ropeCoreW = (baseSpritePx * TUG_SPRITE_ROPE_THICKNESS_FRACTION).coerceIn(7.5f, 13.5f)
            val ropeOutlineW = ropeCoreW + 4.4f

            // Bayangan tali di atas permukaan lapangan tanah
            drawLine(
                color = Color.Black.copy(alpha = 0.20f),
                start = Offset(ropeLeftEndX, feetY - 2f),
                end = Offset(ropeRightEndX, feetY - 2f),
                strokeWidth = ropeCoreW * 0.78f,
                cap = StrokeCap.Round
            )

            // Aura cahaya energi saat ada dorongan komentar/like/gift baru
            if (hasRecentPullAura || hasRecentGiftFlash) {
                val auraColor = when {
                    hasRecentGiftFlash -> ArenaGold
                    state.lastPullTeam == TugTeam.RED -> ArenaRedGlow
                    else -> ArenaBlueGlow
                }
                drawLine(
                    color = auraColor.copy(alpha = if (hasRecentGiftFlash) 0.56f else 0.34f),
                    start = Offset(ropeLeftEndX, ropeY),
                    end = Offset(ropeRightEndX, ropeY),
                    strokeWidth = ropeOutlineW + 7f,
                    cap = StrokeCap.Round
                )
            }

            // Outline gelap kartun tali tambang utama
            drawLine(
                color = Color(0xFF3E2723),
                start = Offset(ropeLeftEndX, ropeY),
                end = Offset(ropeRightEndX, ropeY),
                strokeWidth = ropeOutlineW,
                cap = StrokeCap.Round
            )
            // Badan tali tambang warna cokelat hangat + bayangan bawah + kilap atas
            drawLine(
                color = Color(0xFFA9743E),
                start = Offset(ropeLeftEndX, ropeY),
                end = Offset(ropeRightEndX, ropeY),
                strokeWidth = ropeCoreW,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFF7E5126),
                start = Offset(ropeLeftEndX, ropeY + ropeCoreW * 0.24f),
                end = Offset(ropeRightEndX, ropeY + ropeCoreW * 0.24f),
                strokeWidth = ropeCoreW * 0.34f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFDEB072),
                start = Offset(ropeLeftEndX, ropeY - ropeCoreW * 0.20f),
                end = Offset(ropeRightEndX, ropeY - ropeCoreW * 0.20f),
                strokeWidth = ropeCoreW * 0.36f,
                cap = StrokeCap.Round
            )

            // Tekstur pilinan diagonal tali tambang sepanjang satu garis utuh
            val twistStep = (ropeCoreW * 1.10f).coerceAtLeast(8.5f)
            var tx = ropeLeftEndX + 5f
            while (tx < ropeRightEndX - 5f) {
                drawLine(
                    color = Color(0xFF4E3117),
                    start = Offset(tx, ropeY - ropeCoreW * 0.48f),
                    end = Offset(tx + twistStep * 0.54f, ropeY + ropeCoreW * 0.48f),
                    strokeWidth = (ropeCoreW * 0.25f).coerceIn(2.0f, 3.2f),
                    cap = StrokeCap.Round
                )
                tx += twistStep
            }

            // Rumbai serat ujung tali kiri & kanan di belakang pemain paling belakang
            for (strand in -1..1) {
                val dy = strand * ropeCoreW * 0.28f
                drawLine(
                    color = Color(0xFF5D3A1A),
                    start = Offset(ropeLeftEndX, ropeY + dy * 0.4f),
                    end = Offset(ropeLeftEndX - 7f, ropeY + dy * 1.4f),
                    strokeWidth = 2.4f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF5D3A1A),
                    start = Offset(ropeRightEndX, ropeY + dy * 0.4f),
                    end = Offset(ropeRightEndX + 7f, ropeY + dy * 1.4f),
                    strokeWidth = 2.4f,
                    cap = StrokeCap.Round
                )
            }

            // Pita penanda merah-emas di tengah tali (berkibar & bergerak mulus mengikuti Power Bar)
            val sway = (state.ropeVelocity * 15f + flagFlutter * 4.5f + pullBurstSurge.value * 8f).coerceIn(-24f, 24f)
            val tailBottomY = ropeY + ropeCoreW * 2.95f
            val leftTail = Path().apply {
                moveTo(knotX - 4f, ropeY + 2f)
                lineTo(knotX + 1f, ropeY + 2f)
                lineTo(knotX - 7f + sway * 0.42f, tailBottomY)
                lineTo(knotX - 12f + sway * 0.42f, tailBottomY - 5f)
                lineTo(knotX - 16f + sway * 0.42f, tailBottomY)
                close()
            }
            val rightTail = Path().apply {
                moveTo(knotX - 1f, ropeY + 2f)
                lineTo(knotX + 4f, ropeY + 2f)
                lineTo(knotX + 15f + sway * 0.48f, tailBottomY - 1f)
                lineTo(knotX + 10f + sway * 0.48f, tailBottomY - 6f)
                lineTo(knotX + 5f + sway * 0.48f, tailBottomY)
                close()
            }
            drawPath(leftTail, brush = Brush.verticalGradient(listOf(ArenaRedGlow, Color(0xFFB71C1C))))
            drawPath(leftTail, color = ArenaGold, style = Stroke(width = 1.6f, join = StrokeJoin.Round))
            drawPath(rightTail, brush = Brush.verticalGradient(listOf(ArenaRedGlow, Color(0xFFB71C1C))))
            drawPath(rightTail, color = ArenaGold, style = Stroke(width = 1.6f, join = StrokeJoin.Round))

            drawRoundRect(
                color = ArenaRedSolid,
                topLeft = Offset(knotX - 6f, ropeY - ropeCoreW * 0.72f),
                size = Size(12f, ropeCoreW * 1.44f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = ArenaGold,
                topLeft = Offset(knotX - 6f, ropeY - ropeCoreW * 0.72f),
                size = Size(12f, ropeCoreW * 1.44f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 2.0f)
            )
        }

        // =========================================================================
        // LAPISAN DEPAN (zIndex 30..50): Tubuh Pemain + Kepala Coil + Mahkota Host + @nickname
        // Pemain paling depan (index 0: HOST / kontributor terbesar) memiliki zIndex tertinggi (50f)
        // =========================================================================
        val redThreatened = state.status == TugStatus.RUNNING && animatedRopePos >= 0.75f
        val blueThreatened = state.status == TugStatus.RUNNING && animatedRopePos <= -0.75f

        redPlacements.asReversed().forEach { item ->
            key("red_${item.player.userKey}") {
                TugOfWarAvatarNode(
                    player = item.player,
                    slotIndex = item.slotIndex,
                    nowMs = frameClockMs,
                    isThreatenedLosingSide = redThreatened,
                    isMatchRunning = state.status == TugStatus.RUNNING,
                    spriteSize = with(density) { item.spritePx.toDp() },
                    modifier = Modifier
                        .zIndex(50f - item.slotIndex.toFloat())
                        .offset { IntOffset(item.leftX.roundToInt(), item.topY.roundToInt()) }
                )
            }
        }

        bluePlacements.asReversed().forEach { item ->
            key("blue_${item.player.userKey}") {
                TugOfWarAvatarNode(
                    player = item.player,
                    slotIndex = item.slotIndex,
                    nowMs = frameClockMs,
                    isThreatenedLosingSide = blueThreatened,
                    isMatchRunning = state.status == TugStatus.RUNNING,
                    spriteSize = with(density) { item.spritePx.toDp() },
                    modifier = Modifier
                        .zIndex(50f - item.slotIndex.toFloat())
                        .offset { IntOffset(item.leftX.roundToInt(), item.topY.roundToInt()) }
                )
            }
        }

        // =========================================================================
        // LAPISAN EFEK HUD ATAS (zIndex 80f): Kilatan Gift, Popup +PWR, Petunjuk Lobby
        // =========================================================================
        if (hasRecentGiftFlash) {
            val flashProgress = ((frameClockMs - state.giftFlashTriggerMs) / 1200f).coerceIn(0f, 1f)
            val flashAlpha = (1f - flashProgress) * 0.30f
            val alignX = if (state.giftFlashTeam == TugTeam.RED) Alignment.CenterStart else Alignment.CenterEnd
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .fillMaxSize()
                    .align(alignX)
                    .zIndex(80f)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(ArenaGold.copy(alpha = flashAlpha), Color.Transparent)
                        )
                    )
            )
        }

        state.activePowerPopups.forEachIndexed { idx, popup ->
            key(popup.id) {
                val ageFraction = ((frameClockMs - popup.createdAtMs) / 1800f).coerceIn(0f, 1f)
                val risePx = -ageFraction * with(density) { 34.dp.toPx() }
                val alpha = (1f - ageFraction * 0.85f).coerceIn(0f, 1f)
                val spreadOffset = ((idx % 3) - 1) * with(density) { 26.dp.toPx() }
                val xCenter = (if (popup.team == TugTeam.RED) stageW * 0.27f else stageW * 0.73f) + spreadOffset
                val yBase = feetY - baseSpritePx * 0.88f

                Text(
                    text = popup.amountText,
                    fontSize = if (popup.isGift) 13.sp else 10.5.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(
                        color = if (popup.isGift) ArenaGold else Color(0xFFFFE082),
                        shadow = Shadow(
                            color = Color.Black,
                            offset = Offset(1.5f, 2f),
                            blurRadius = 3f
                        )
                    ),
                    modifier = Modifier
                        .zIndex(80f)
                        .offset {
                            IntOffset(
                                x = (xCenter - with(density) { 28.dp.toPx() }).roundToInt(),
                                y = (yBase + risePx).roundToInt()
                            )
                        }
                        .graphicsLayer { this.alpha = alpha }
                )
            }
        }

        if (state.status == TugStatus.LOBBY) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.70f),
                border = BorderStroke(1.2.dp, ArenaGold.copy(alpha = 0.85f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(80f)
                    .padding(top = 8.dp, start = 12.dp, end = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.tug_lobby_hint),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFF8E1),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

private data class PlayerSpritePlacement(
    val player: TugPlayer,
    val slotIndex: Int,
    val spritePx: Float,
    val leftX: Float,
    val topY: Float
)

@Composable
private fun TribuneAvatarBadge(
    player: TugPlayer,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val teamBorder = if (player.team == TugTeam.RED) ArenaRedGlow else ArenaBlueGlow
    val cleanNick = player.username.trim().removePrefix("@").ifBlank { "P" }
    val initial = cleanNick.firstOrNull()?.uppercaseChar()?.toString() ?: "P"

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(if (player.team == TugTeam.RED) Color(0xFF7F1D1D) else Color(0xFF1E3A8A))
            .border(1.2.dp, teamBorder, CircleShape)
    ) {
        Text(
            text = initial,
            fontSize = 6.5.sp,
            fontWeight = FontWeight.Black,
            color = Color.White
        )
        if (player.avatarUrl.isNotBlank()) {
            val req = remember(player.avatarUrl, context) {
                buildAvatarImageRequest(
                    context = context,
                    avatarUrl = player.avatarUrl,
                    sizePx = 48,
                    crossfade = true
                )
            }
            AsyncImage(
                model = req,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    }
}
