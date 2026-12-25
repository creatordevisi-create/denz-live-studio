package com.example.ui.components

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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.game.TugOfWarUiState
import com.example.game.TugPlayer
import com.example.game.TugStatus
import com.example.game.TugTeam
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val ArenaRedGlow = Color(0xFFFF3D57)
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

    val animatedRopePos by animateFloatAsState(
        targetValue = state.ropePosition.coerceIn(-1f, 1f),
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 240f),
        label = "rope_position"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "arena_fx")
    val cloudDrift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 26000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cloud_drift"
    )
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
                    else -> Color(0xFF81C784).copy(alpha = 0.55f)
                },
                shape = RoundedCornerShape(14.dp)
            )
            .testTag("tug_arena_stage")
    ) {
        val density = LocalDensity.current
        val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val skyHeight = stageH * 0.28f
        val fenceY = skyHeight + stageH * 0.08f
        val ropeY = stageH * 0.65f
        val winBoundaryOffsetRatio = 0.37f // garis menang di 13% (Merah) dan 87% (Biru)
        val centerX = stageW * 0.5f
        val halfWinSpan = stageW * winBoundaryOffsetRatio
        val knotX = centerX + animatedRopePos * halfWinSpan

        // 1. Latar Langit Sore + Awan + Garis Rumput Stadion + Garis Batas + Tali Tambang Realistis
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Langit cerah / sore bergradasi hangat
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF29B6F6),
                        Color(0xFF81D4FA),
                        Color(0xFFFFECB3)
                    ),
                    startY = 0f,
                    endY = skyHeight + 18f
                ),
                topLeft = Offset.Zero,
                size = Size(w, skyHeight + 18f)
            )

            // Matahari lembut di cakrawala
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF59D).copy(alpha = 0.9f), Color.Transparent),
                    center = Offset(w * 0.84f, skyHeight * 0.42f),
                    radius = h * 0.18f
                ),
                radius = h * 0.18f,
                center = Offset(w * 0.84f, skyHeight * 0.42f)
            )

            // Awan kartun bergerak pelan
            val cloudSpots = listOf(0.15f to 0.26f, 0.48f to 0.18f, 0.78f to 0.32f)
            cloudSpots.forEachIndexed { idx, (baseXRatio, yRatio) ->
                val cx = ((baseXRatio + cloudDrift + idx * 0.08f) % 1.2f - 0.1f) * w
                val cy = skyHeight * yRatio
                val r = h * (0.042f + (idx % 2) * 0.012f)
                val cloudColor = Color.White.copy(alpha = 0.86f)
                drawCircle(color = cloudColor, radius = r, center = Offset(cx, cy))
                drawCircle(color = cloudColor, radius = r * 0.82f, center = Offset(cx - r * 0.9f, cy + r * 0.2f))
                drawCircle(color = cloudColor, radius = r * 0.78f, center = Offset(cx + r * 0.9f, cy + r * 0.22f))
            }

            // Bendera festival segitiga kecil di bagian atas stadion
            val flagCount = 16
            val flagStep = w / flagCount
            val flagColors = listOf(ArenaRedGlow, ArenaGold, ArenaBlueGlow, Color(0xFF4CAF50))
            drawLine(
                color = Color(0xFF5D4037).copy(alpha = 0.65f),
                start = Offset(0f, 8f),
                end = Offset(w, 8f),
                strokeWidth = 2f
            )
            for (i in 0 until flagCount) {
                val fx = i * flagStep
                val path = Path().apply {
                    moveTo(fx + 2f, 8f)
                    lineTo(fx + flagStep - 2f, 8f)
                    lineTo(fx + flagStep * 0.5f, 22f + sin((flagFlutter + i) * 0.8f) * 2f)
                    close()
                }
                drawPath(path = path, color = flagColors[i % flagColors.size].copy(alpha = 0.85f))
            }

            // Area tribun & pagar pembatas stadion
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF334155), Color(0xFF1E293B)),
                    startY = skyHeight * 0.65f,
                    endY = fenceY
                ),
                topLeft = Offset(0f, skyHeight * 0.65f),
                size = Size(w, fenceY - skyHeight * 0.65f)
            )
            // Siluet penonton bersorak di belakang pagar
            val silCount = 26
            val silStep = w / silCount
            for (i in 0 until silCount) {
                val sx = i * silStep + silStep * 0.5f
                val bounce = abs(sin((crowdHopPhase + i * 0.17f) * 2f * PI.toFloat())) * 4f
                val sy = fenceY - 6f - bounce
                drawCircle(
                    color = if (i % 2 == 0) Color(0xFF475569) else Color(0xFF64748B),
                    radius = 7.5f,
                    center = Offset(sx, sy - 7f)
                )
                drawArc(
                    color = if (i % 3 == 0) ArenaRedGlow.copy(alpha = 0.45f) else if (i % 3 == 1) ArenaBlueGlow.copy(alpha = 0.45f) else Color(0xFF64748B),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(sx - 10f, sy - 2f),
                    size = Size(20f, 16f)
                )
            }

            // Lapangan rumput hijau bergradasi dengan garis potongan rumput vertikal yang halus
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF66BB6A),
                        Color(0xFF4CAF50),
                        Color(0xFF388E3C)
                    ),
                    startY = fenceY,
                    endY = h
                ),
                topLeft = Offset(0f, fenceY),
                size = Size(w, h - fenceY)
            )
            val stripeCount = 12
            val stripeW = w / stripeCount
            for (s in 0 until stripeCount) {
                if (s % 2 == 0) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.055f),
                        topLeft = Offset(s * stripeW, fenceY),
                        size = Size(stripeW, h - fenceY)
                    )
                }
            }

            // Pagar pembatas putih di atas rumput
            drawRect(
                color = Color(0xFFF1F5F9),
                topLeft = Offset(0f, fenceY - 4f),
                size = Size(w, 5f)
            )
            drawRect(
                color = Color(0xFFCBD5E1),
                topLeft = Offset(0f, fenceY - 12f),
                size = Size(w, 3f)
            )
            for (p in 0..14) {
                val px = (w / 14f) * p
                drawRect(
                    color = Color(0xFFE2E8F0),
                    topLeft = Offset(px - 2f, fenceY - 14f),
                    size = Size(4f, 16f)
                )
            }

            // Garis lapangan sisi kiri (Zona TIM MERAH) dan kanan (Zona TIM BIRU)
            val leftWinX = centerX - halfWinSpan
            val rightWinX = centerX + halfWinSpan
            val fieldTop = fenceY + 8f
            val fieldBottom = h - 8f

            // Garis bantu jarak tarik 50%
            val midLeft50 = (centerX + leftWinX) * 0.5f
            val midRight50 = (centerX + rightWinX) * 0.5f
            val dashedEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            drawLine(
                color = Color.White.copy(alpha = 0.35f),
                start = Offset(midLeft50, fieldTop + 14f),
                end = Offset(midLeft50, fieldBottom - 14f),
                strokeWidth = 2f,
                pathEffect = dashedEffect
            )
            drawLine(
                color = Color.White.copy(alpha = 0.35f),
                start = Offset(midRight50, fieldTop + 14f),
                end = Offset(midRight50, fieldBottom - 14f),
                strokeWidth = 2f,
                pathEffect = dashedEffect
            )

            // Garis Menang TIM MERAH (kiri) bercahaya merah
            drawLine(
                color = ArenaRedGlow.copy(alpha = 0.38f),
                start = Offset(leftWinX, fieldTop),
                end = Offset(leftWinX, fieldBottom),
                strokeWidth = 11f
            )
            drawLine(
                color = ArenaRedGlow,
                start = Offset(leftWinX, fieldTop),
                end = Offset(leftWinX, fieldBottom),
                strokeWidth = 4f
            )

            // Garis Menang TIM BIRU (kanan) bercahaya biru
            drawLine(
                color = ArenaBlueGlow.copy(alpha = 0.38f),
                start = Offset(rightWinX, fieldTop),
                end = Offset(rightWinX, fieldBottom),
                strokeWidth = 11f
            )
            drawLine(
                color = ArenaBlueGlow,
                start = Offset(rightWinX, fieldTop),
                end = Offset(rightWinX, fieldBottom),
                strokeWidth = 4f
            )

            // Garis Tengah (Center Line) merah-emas bercahaya
            drawLine(
                color = Color(0xFFFF1744).copy(alpha = 0.32f),
                start = Offset(centerX, fieldTop),
                end = Offset(centerX, fieldBottom),
                strokeWidth = 12f
            )
            drawLine(
                color = Color(0xFFFF5252),
                start = Offset(centerX, fieldTop),
                end = Offset(centerX, fieldBottom),
                strokeWidth = 3.5f
            )

            // Percikan di dekat garis batas menang saat posisi kritis >75%
            if (isCriticalTension) {
                val targetBoundaryX = if (leadingTeam == TugTeam.RED) leftWinX else rightWinX
                val sparkColor = if (leadingTeam == TugTeam.RED) ArenaGold else Color(0xFF80D8FF)
                for (k in 0..5) {
                    val sy = fieldTop + ((fieldBottom - fieldTop) / 6f) * (k + 0.5f)
                    val dx = sin((frameClockMs / 90f) + k) * 9f
                    drawCircle(
                        color = sparkColor.copy(alpha = borderPulse),
                        radius = 4f + (k % 2) * 2f,
                        center = Offset(targetBoundaryX + dx, sy)
                    )
                }
            }

            // Bayangan tipis tali tambang di atas rumput
            val ropeLeftX = (knotX - w * 0.42f).coerceAtLeast(16f)
            val ropeRightX = (knotX + w * 0.42f).coerceAtMost(w - 16f)
            drawLine(
                color = Color.Black.copy(alpha = 0.28f),
                start = Offset(ropeLeftX, ropeY + 14f),
                end = Offset(ropeRightX, ropeY + 14f),
                strokeWidth = 9f,
                cap = StrokeCap.Round
            )

            // Aura energi di sepanjang tali saat ada tarikan kuat / gift
            if (hasRecentPullAura || hasRecentGiftFlash) {
                val auraColor = when {
                    hasRecentGiftFlash -> ArenaGold
                    state.lastPullTeam == TugTeam.RED -> ArenaRedGlow
                    else -> ArenaBlueGlow
                }
                drawLine(
                    color = auraColor.copy(alpha = if (hasRecentGiftFlash) 0.55f else 0.35f),
                    start = Offset(ropeLeftX, ropeY),
                    end = Offset(ropeRightX, ropeY),
                    strokeWidth = 17f,
                    cap = StrokeCap.Round
                )
            }

            // Tali tambang realistis dengan tekstur pilinan (helical strands)
            drawLine(
                color = Color(0xFF8D5B2C),
                start = Offset(ropeLeftX, ropeY),
                end = Offset(ropeRightX, ropeY),
                strokeWidth = 9.5f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFD7A86E),
                start = Offset(ropeLeftX, ropeY - 1f),
                end = Offset(ropeRightX, ropeY - 1f),
                strokeWidth = 6.5f,
                cap = StrokeCap.Round
            )
            // Garis diagonal lilitan tali
            val twistStep = 10f
            var tx = ropeLeftX + 4f
            while (tx < ropeRightX - 4f) {
                drawLine(
                    color = Color(0xFF5D3A1A),
                    start = Offset(tx, ropeY - 4.2f),
                    end = Offset(tx + 5f, ropeY + 4.2f),
                    strokeWidth = 2.1f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFFF3D5A5).copy(alpha = 0.72f),
                    start = Offset(tx + 3f, ropeY - 3.5f),
                    end = Offset(tx + 7f, ropeY + 1.5f),
                    strokeWidth = 1.3f,
                    cap = StrokeCap.Round
                )
                tx += twistStep
            }

            // Simpul & Pita Penanda Merah/Emas di tengah tali yang berkibar miring ke arah tarikan
            val swayDeg = (state.ropeVelocity * 16f + flagFlutter * 5f).coerceIn(-22f, 22f)
            val flagBottomY = ropeY + 28f
            val ribbonPath = Path().apply {
                moveTo(knotX - 6f, ropeY + 2f)
                lineTo(knotX + 6f, ropeY + 2f)
                lineTo(knotX + 10f + swayDeg * 0.45f, flagBottomY)
                lineTo(knotX + swayDeg * 0.35f, flagBottomY - 6f)
                lineTo(knotX - 9f + swayDeg * 0.45f, flagBottomY)
                close()
            }
            drawPath(
                path = ribbonPath,
                brush = Brush.verticalGradient(listOf(ArenaRedGlow, ArenaGold))
            )
            drawPath(
                path = ribbonPath,
                color = Color(0xFFFFF8E1),
                style = Stroke(width = 1.4f)
            )
            // Simpul pengikat tali tengah
            drawCircle(
                color = Color(0xFFB71C1C),
                radius = 7.5f,
                center = Offset(knotX, ropeY)
            )
            drawCircle(
                color = ArenaGold,
                radius = 4f,
                center = Offset(knotX, ropeY)
            )
        }

        // 2. Penonton aktif di Tribun belakang pagar (avatar bulat melompat kecil bersorak)
        if (state.tribuneSpectators.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .offset { IntOffset(0, (fenceY - with(density) { 26.dp.toPx() }).roundToInt()) }
            ) {
                state.tribuneSpectators.take(18).forEachIndexed { idx, spec ->
                    key(spec.userKey) {
                        val hop = abs(sin((crowdHopPhase + idx * 0.19f) * 2f * PI.toFloat())) * -4f
                        TribuneAvatarBadge(
                            player = spec,
                            modifier = Modifier.graphicsLayer { translationY = hop }
                        )
                    }
                }
            }
        }

        // 3. Label garis menang & persentase jarak tarik pada rumput
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, (fenceY + 8f).roundToInt()) }
                .padding(horizontal = 8.dp)
        ) {
            val pctPull = (abs(animatedRopePos) * 100f).roundToInt().coerceIn(0, 100)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xB3990018),
                border = BorderStroke(1.dp, ArenaRedGlow),
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Text(
                    text = "MERAH MENANG",
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xB31E293B),
                border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.85f)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                val leadText = when {
                    abs(animatedRopePos) < 0.03f -> "SEIMBANG 0%"
                    animatedRopePos < 0f -> "◀ MERAH +$pctPull%"
                    else -> "BIRU +$pctPull% ▶"
                }
                Text(
                    text = leadText,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ArenaGold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xB30D3C91),
                border = BorderStroke(1.dp, ArenaBlueGlow),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Text(
                    text = "BIRU MENANG",
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // 4. Karakter Kartun Atlet Tim Merah (kiri, maks 6) & Tim Biru (kanan, maks 6)
        val avatarW = with(density) { 56.dp.toPx() }
        val avatarY = (ropeY - with(density) { 46.dp.toPx() }).roundToInt()

        val redThreatened = state.status == TugStatus.RUNNING && animatedRopePos >= 0.75f
        val blueThreatened = state.status == TugStatus.RUNNING && animatedRopePos <= -0.75f

        val maxSideSpan = stageW * 0.36f
        val slotSpacing = if (state.topRedPullers.size > 1 || state.topBluePullers.size > 1) {
            (maxSideSpan / 6f).coerceIn(with(density) { 30.dp.toPx() }, with(density) { 48.dp.toPx() })
        } else {
            with(density) { 42.dp.toPx() }
        }

        // Tim Merah berbaris ke kiri dari titik simpul tali (pemain kontribusi tertinggi paling depan dekat tali)
        state.topRedPullers.forEachIndexed { index, player ->
            key("red_${player.userKey}") {
                val px = (knotX - with(density) { 36.dp.toPx() } - index * slotSpacing - avatarW / 2f)
                    .coerceIn(2f, stageW - avatarW - 2f)
                TugOfWarAvatarNode(
                    player = player,
                    slotIndex = index,
                    nowMs = frameClockMs,
                    isThreatenedLosingSide = redThreatened,
                    isMatchRunning = state.status == TugStatus.RUNNING,
                    modifier = Modifier.offset { IntOffset(px.roundToInt(), avatarY) }
                )
            }
        }

        // Tim Biru berbaris ke kanan dari titik simpul tali
        state.topBluePullers.forEachIndexed { index, player ->
            key("blue_${player.userKey}") {
                val px = (knotX + with(density) { 36.dp.toPx() } + index * slotSpacing - avatarW / 2f)
                    .coerceIn(2f, stageW - avatarW - 2f)
                TugOfWarAvatarNode(
                    player = player,
                    slotIndex = index,
                    nowMs = frameClockMs,
                    isThreatenedLosingSide = blueThreatened,
                    isMatchRunning = state.status == TugStatus.RUNNING,
                    modifier = Modifier.offset { IntOffset(px.roundToInt(), avatarY) }
                )
            }
        }

        // 5. Kilatan cahaya emas & popup "+POWER!" saat gift masuk
        if (hasRecentGiftFlash) {
            val flashProgress = ((frameClockMs - state.giftFlashTriggerMs) / 1200f).coerceIn(0f, 1f)
            val flashAlpha = (1f - flashProgress) * 0.32f
            val alignX = if (state.giftFlashTeam == TugTeam.RED) Alignment.CenterStart else Alignment.CenterEnd
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .fillMaxSize()
                    .align(alignX)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(ArenaGold.copy(alpha = flashAlpha), Color.Transparent)
                        )
                    )
            )
        }

        state.activePowerPopups.forEach { popup ->
            key(popup.id) {
                val ageFraction = ((frameClockMs - popup.createdAtMs) / 1800f).coerceIn(0f, 1f)
                val risePx = -ageFraction * with(density) { 42.dp.toPx() }
                val alpha = (1f - ageFraction * 0.85f).coerceIn(0f, 1f)
                val xCenter = if (popup.team == TugTeam.RED) stageW * 0.25f else stageW * 0.75f
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (popup.team == TugTeam.RED) Color(0xE6B71C1C) else Color(0xE60D47A1),
                    border = BorderStroke(1.4.dp, ArenaGold),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (xCenter - with(density) { 64.dp.toPx() }).roundToInt(),
                                y = (ropeY - with(density) { 74.dp.toPx() } + risePx).roundToInt()
                            )
                        }
                        .graphicsLayer { this.alpha = alpha }
                ) {
                    Text(
                        text = popup.amountText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = ArenaGold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Petunjuk bergabung cepat saat Lobby / kosong
        if (state.status == TugStatus.LOBBY) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.68f),
                border = BorderStroke(1.2.dp, ArenaGold.copy(alpha = 0.8f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp, start = 12.dp, end = 12.dp)
            ) {
                Text(
                    text = "Ketik \"1\" / \"MERAH\" = Tim Merah  •  \"2\" / \"BIRU\" = Tim Biru  •  Tap & Gift = Tenaga Tarik!",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFF8E1),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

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
            .size(20.dp)
            .clip(CircleShape)
            .background(if (player.team == TugTeam.RED) Color(0xFF7F1D1D) else Color(0xFF1E3A8A))
            .border(1.3.dp, teamBorder, CircleShape)
    ) {
        Text(
            text = initial,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
            color = Color.White
        )
        if (player.avatarUrl.isNotBlank()) {
            val req = remember(player.avatarUrl, context) {
                ImageRequest.Builder(context)
                    .data(player.avatarUrl)
                    .size(48)
                    .crossfade(true)
                    .build()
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
