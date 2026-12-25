package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import com.example.game.RaceParticipant
import com.example.game.TRIBUNE_REENTRY_TAP_TARGET
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.LiveRed
import com.example.ui.theme.TikTokCyan
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

internal const val MAX_TRIBUNE_SUPPORTERS = 14

private val tribuneRailColor = Color(0xFFF5F7FA)
private val tribuneBenchDark = Color(0xFF233827)
private val tribuneBenchLight = Color(0xFF2E4B34)
private val tribuneFanPalette = listOf(
    Color(0xFFFF5252),
    Color(0xFFFFD54F),
    Color(0xFF40C4FF),
    Color(0xFF69F0AE),
    Color(0xFFFF80AB),
    Color(0xFFFFAB40),
    Color(0xFFB388FF)
)

/**
 * Menggambar bangku tribun stadion yang menyatu di atas area rumput hijau bergaris (atas & bawah lintasan)
 * sehingga area tribun antrean dan sisi bawah lintasan terlihat seimbang dan meriah tanpa menutupi lintasan.
 */
internal fun DrawScope.drawTribuneBleacherBackdrop(
    trackTopY: Float,
    trackBottomY: Float,
    camX: Float,
    spectatorPhaseSec: Float,
    isHyped: Boolean
) {
    val canvasW = size.width
    val canvasH = size.height
    val topStandH = (trackTopY - 21.dp.toPx()).coerceAtLeast(18.dp.toPx())

    // 1. Tribun ATAS (latar tempat karakter suporter antrean berdiri & bersorak)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                tribuneBenchDark.copy(alpha = 0.72f),
                tribuneBenchLight.copy(alpha = 0.56f),
                Color.Transparent
            ),
            startY = 0f,
            endY = topStandH
        ),
        topLeft = Offset(0f, 0f),
        size = Size(canvasW, topStandH)
    )

    // Anak tangga / baris bangku tribun atas
    val row1Y = topStandH * 0.36f
    val row2Y = topStandH * 0.68f
    drawLine(
        color = Color.White.copy(alpha = 0.14f),
        start = Offset(0f, row1Y),
        end = Offset(canvasW, row1Y),
        strokeWidth = 1.dp.toPx()
    )
    drawLine(
        color = Color.White.copy(alpha = 0.18f),
        start = Offset(0f, row2Y),
        end = Offset(canvasW, row2Y),
        strokeWidth = 1.2.dp.toPx()
    )

    // Tiang pembatas tribun & spanduk sponsor yang bergeser ke kiri (parallax modulo camX)
    val postStep = 64.dp.toPx()
    val postShift = -(((camX * 0.45f) % postStep + postStep) % postStep)
    var px = postShift - postStep
    var postIdx = 0
    while (px < canvasW + postStep) {
        drawLine(
            color = Color.White.copy(alpha = 0.16f),
            start = Offset(px, 0f),
            end = Offset(px, topStandH),
            strokeWidth = 1.2.dp.toPx()
        )
        val bannerColor = tribuneFanPalette[postIdx % tribuneFanPalette.size]
        drawRect(
            color = bannerColor.copy(alpha = 0.30f),
            topLeft = Offset(px + 6.dp.toPx(), topStandH - 6.dp.toPx()),
            size = Size(postStep - 12.dp.toPx(), 4.dp.toPx())
        )
        px += postStep
        postIdx++
    }

    // Bendera / bunting segitiga kecil warna-warni di tepi atas tribun
    val flagStep = 34.dp.toPx()
    val flagShift = -(((camX * 0.35f) % flagStep + flagStep) % flagStep)
    val flagPath = Path()
    var fx = flagShift - flagStep
    var flagIdx = 0
    while (fx < canvasW + flagStep) {
        val wave = sin(spectatorPhaseSec * (if (isHyped) 8.5f else 4.2f) + flagIdx * 0.9f) * 1.4.dp.toPx()
        flagPath.reset()
        flagPath.moveTo(fx, 0f)
        flagPath.lineTo(fx + flagStep * 0.58f, 0f)
        flagPath.lineTo(fx + flagStep * 0.29f + wave, 5.5.dp.toPx())
        flagPath.close()
        drawPath(
            path = flagPath,
            color = tribuneFanPalette[flagIdx % tribuneFanPalette.size].copy(alpha = if (isHyped) 0.92f else 0.72f)
        )
        fx += flagStep
        flagIdx++
    }

    // Pagar pembatas putih tribun atas
    drawLine(
        color = tribuneRailColor.copy(alpha = if (isHyped) 0.72f else 0.48f),
        start = Offset(0f, topStandH - 1.dp.toPx()),
        end = Offset(canvasW, topStandH - 1.dp.toPx()),
        strokeWidth = 1.4.dp.toPx()
    )

    // 2. Tribun BAWAH ringan di rumput hijau bawah lintasan (siluet penonton stadion seimbang)
    val lowerTop = trackBottomY + 6.dp.toPx()
    val lowerH = (canvasH - lowerTop).coerceAtLeast(0f)
    if (lowerH >= 12.dp.toPx()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    tribuneBenchDark.copy(alpha = 0.42f),
                    tribuneBenchDark.copy(alpha = 0.68f)
                ),
                startY = lowerTop,
                endY = canvasH
            ),
            topLeft = Offset(0f, lowerTop),
            size = Size(canvasW, lowerH)
        )
        // Pagar putih tepi bawah
        drawLine(
            color = tribuneRailColor.copy(alpha = if (isHyped) 0.58f else 0.36f),
            start = Offset(0f, lowerTop),
            end = Offset(canvasW, lowerTop),
            strokeWidth = 1.2.dp.toPx()
        )
        // Deretan siluet suporter stadion kecil yang ikut melompat halus di rumput bawah
        val fanStep = 26.dp.toPx()
        val fanShift = -(((camX * 0.22f) % fanStep + fanStep) % fanStep)
        val jumpAmp = (if (isHyped) 4.2.dp.toPx() else 1.8.dp.toPx()).coerceAtMost(lowerH * 0.30f)
        val baseY = lowerTop + lowerH * 0.78f
        var bx = fanShift
        var idx = 0
        while (bx < canvasW + fanStep) {
            val phase = spectatorPhaseSec * (if (isHyped) 9.8f else 4.8f) + idx * 1.15f
            val bounce = -abs(sin(phase)) * jumpAmp
            val fanColor = tribuneFanPalette[idx % tribuneFanPalette.size]
            val headR = (lowerH * 0.14f).coerceIn(2.2.dp.toPx(), 4.2.dp.toPx())
            val bodyW = headR * 2.1f
            val bodyH = headR * 1.6f
            // Tubuh mini
            drawOval(
                color = fanColor.copy(alpha = 0.72f),
                topLeft = Offset(bx - bodyW * 0.5f, baseY + bounce - bodyH * 0.65f),
                size = Size(bodyW, bodyH)
            )
            // Tangan melambai saat heboh
            val armSwing = sin(phase * 1.5f) * headR * 0.9f
            drawLine(
                color = fanColor.copy(alpha = 0.72f),
                start = Offset(bx - bodyW * 0.35f, baseY + bounce - bodyH * 0.4f),
                end = Offset(bx - bodyW * 0.78f, baseY + bounce - bodyH * 1.15f + armSwing * 0.4f),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = fanColor.copy(alpha = 0.72f),
                start = Offset(bx + bodyW * 0.35f, baseY + bounce - bodyH * 0.4f),
                end = Offset(bx + bodyW * 0.78f, baseY + bounce - bodyH * 1.15f - armSwing * 0.4f),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Kepala mini
            drawCircle(
                color = Color(0xFFFFD8BD).copy(alpha = 0.85f),
                radius = headR,
                center = Offset(bx, baseY + bounce - bodyH * 0.95f)
            )
            bx += fanStep
            idx++
        }
    }
}

private data class TribuneSlotModel(
    val supporter: RaceParticipant,
    val isEliminated: Boolean
)

/**
 * Deretan visual suporter / penonton dari daftar Tribun (tereliminasi peringkat 11+) & Antrean (maks 14 terdepan)
 * di area rumput stadion bagian ATAS lintasan lurus.
 */
@Composable
internal fun RaceTopSpectatorStand(
    waitingQueue: List<RaceParticipant>,
    tribuneSpectators: List<RaceParticipant> = emptyList(),
    currentRound: Int = 1,
    spectatorPhaseSecProvider: () -> Float,
    frameTickProvider: () -> Long,
    isHyped: Boolean,
    hypeLabel: String?,
    modifier: Modifier = Modifier
) {
    val combinedSlots = remember(waitingQueue, tribuneSpectators) {
        val list = ArrayList<TribuneSlotModel>(tribuneSpectators.size + waitingQueue.size)
        for (spec in tribuneSpectators) {
            list.add(TribuneSlotModel(supporter = spec, isEliminated = true))
        }
        for (queued in waitingQueue) {
            list.add(TribuneSlotModel(supporter = queued, isEliminated = false))
        }
        list
    }
    val visibleSlots = remember(combinedSlots) {
        combinedSlots
            .sortedByDescending { it.supporter.lastActiveTimeMs }
            .take(MAX_TRIBUNE_SUPPORTERS)
    }
    val overflowCount = (combinedSlots.size - visibleSlots.size).coerceAtLeast(0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .testTag("race_spectator_stand"),
        contentAlignment = Alignment.BottomCenter
    ) {
        if (visibleSlots.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF102016).copy(alpha = 0.46f),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 2.dp)
            ) {
                Text(
                    text = if (currentRound > 1) {
                        "🏟️ Tribun Penonton (Ronde $currentRound) • Ketik angka 1,2,3 atau Gift untuk Boost pelari!"
                    } else {
                        "🏟️ Tribun Penonton • Baru masuk 1x GRATIS • Ketik angka / Gift dukung pelari!"
                    },
                    fontSize = 7.8.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = if (overflowCount > 0) 58.dp else 0.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                visibleSlots.forEachIndexed { index, slot ->
                    val supporter = slot.supporter
                    val phaseOffset = remember(supporter.userKey, index) {
                        val h = (supporter.userKey.hashCode() and 0x7FFFFFFF) % 1000
                        (h / 1000f) * (2f * PI.toFloat())
                    }
                    TribuneSupporterUnit(
                        supporter = supporter,
                        isEliminated = slot.isEliminated,
                        currentRound = currentRound,
                        phaseOffset = phaseOffset,
                        spectatorPhaseSecProvider = spectatorPhaseSecProvider,
                        frameTickProvider = frameTickProvider,
                        isHyped = isHyped,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (overflowCount > 0) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ConnectingAmber.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(bottom = 2.dp)
                        .testTag("race_spectator_overflow_badge")
                ) {
                    Text(
                        text = "+$overflowCount tribun",
                        fontSize = 7.2.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF1A2228),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (isHyped && !hypeLabel.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = LiveRed.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, GiftGold),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 1.dp)
                        .testTag("race_spectator_hype_badge")
                ) {
                    Text(
                        text = hypeLabel,
                        fontSize = 6.8.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFFFFDE7),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TribuneSupporterUnit(
    supporter: RaceParticipant,
    isEliminated: Boolean,
    currentRound: Int,
    phaseOffset: Float,
    spectatorPhaseSecProvider: () -> Float,
    frameTickProvider: () -> Long,
    isHyped: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val jerseyColor = remember(supporter.colorHex) { Color(supporter.colorHex) }
    val shortName = remember(supporter.username) {
        val clean = supporter.username.removePrefix("@").trim().ifBlank { "Fans" }
        if (clean.length > 7) clean.take(6) + "…" else clean
    }
    val labelText = remember(shortName, isEliminated, currentRound, supporter.tribuneTapCount) {
        if (isEliminated && currentRound == 1 && supporter.tribuneTapCount > 0) {
            "$shortName ${supporter.tribuneTapCount}/$TRIBUNE_REENTRY_TAP_TARGET"
        } else {
            shortName
        }
    }
    val pillBorderColor = when {
        isHyped -> GiftGold.copy(alpha = 0.9f)
        isEliminated -> ConnectingAmber.copy(alpha = 0.95f)
        else -> ConnectedGreen.copy(alpha = 0.85f)
    }
    val initial = remember(supporter.username) {
        supporter.username.removePrefix("@").take(1).uppercase().ifBlank { "?" }
    }
    val avatarRequest = remember(supporter.avatarUrl, context) {
        if (supporter.avatarUrl.isBlank()) {
            null
        } else {
            buildAvatarImageRequest(
                context = context,
                avatarUrl = supporter.avatarUrl,
                sizePx = 48,
                crossfade = false
            )
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
        modifier = modifier
            .graphicsLayer {
                @Suppress("UNUSED_EXPRESSION")
                frameTickProvider()
                val phase = spectatorPhaseSecProvider() * 5.8f + phaseOffset
                val maxBouncePx = (if (isHyped) 6.2.dp else 2.8.dp).toPx()
                translationY = -abs(sin(phase)) * maxBouncePx
            }
    ) {
        // Label nama singkat penonton (dan progres tap/300 untuk penonton yang tereliminasi ke Tribun)
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = when {
                isHyped -> Color(0xFF1F2A30).copy(alpha = 0.88f)
                isEliminated -> Color(0xFF3E2723).copy(alpha = 0.84f)
                else -> Color(0xFF111D15).copy(alpha = 0.74f)
            },
            border = BorderStroke(0.6.dp, pillBorderColor)
        ) {
            Text(
                text = labelText,
                fontSize = 5.8.sp,
                lineHeight = 6.8.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    isHyped -> Color(0xFFFFF59D)
                    isEliminated -> Color(0xFFFFE0B2)
                    else -> Color.White
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = 3.dp, vertical = 0.5.dp)
                    .widthIn(max = 46.dp)
            )
        }

        // Karakter mini sederhana: Avatar bulat kecil sebagai kepala + torso & tangan melambai di Canvas
        Box(
            modifier = Modifier.size(width = 24.dp, height = 22.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            // Tubuh mini + tangan melambai kiri & kanan + percikan heboh (pom-pom/bintang) saat Boost/Roket/Final 200m
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_EXPRESSION")
                frameTickProvider()
                val t = spectatorPhaseSecProvider()
                val wavePhase = t * 8.2f + phaseOffset
                val cx = size.width * 0.5f
                val shoulderY = size.height * 0.62f
                val bottomY = size.height * 0.96f
                val swing = sin(wavePhase)
                val armLift = if (isHyped) size.height * 0.14f else size.height * 0.28f
                val armSpread = size.width * (if (isHyped) 0.42f else 0.34f)
                val leftHand = Offset(cx - armSpread, armLift + swing * 2.6.dp.toPx())
                val rightHand = Offset(cx + armSpread, armLift - swing * 2.6.dp.toPx())

                // Lengan melambai (outline gelap + kulit cerah)
                val outline = Color(0xFF141A16)
                val skin = Color(0xFFFFDCB9)
                drawLine(outline, Offset(cx - 3.dp.toPx(), shoulderY), leftHand, strokeWidth = 3.0.dp.toPx(), cap = StrokeCap.Round)
                drawLine(outline, Offset(cx + 3.dp.toPx(), shoulderY), rightHand, strokeWidth = 3.0.dp.toPx(), cap = StrokeCap.Round)
                drawLine(skin, Offset(cx - 3.dp.toPx(), shoulderY), leftHand, strokeWidth = 1.9.dp.toPx(), cap = StrokeCap.Round)
                drawLine(skin, Offset(cx + 3.dp.toPx(), shoulderY), rightHand, strokeWidth = 1.9.dp.toPx(), cap = StrokeCap.Round)

                // Pom-pom / sorak berkilau di tangan saat heboh
                if (isHyped) {
                    val pomR = 2.6.dp.toPx()
                    drawCircle(GiftGold.copy(alpha = 0.92f), radius = pomR, center = leftHand)
                    drawCircle(TikTokCyan.copy(alpha = 0.92f), radius = pomR, center = rightHand)
                }

                // Torso kaos suporter berwarna sesuai palette akun
                drawOval(
                    color = outline,
                    topLeft = Offset(cx - 6.0.dp.toPx(), shoulderY - 2.0.dp.toPx()),
                    size = Size(12.0.dp.toPx(), (bottomY - shoulderY + 3.dp.toPx()).coerceAtLeast(6f))
                )
                drawOval(
                    color = jerseyColor,
                    topLeft = Offset(cx - 5.1.dp.toPx(), shoulderY - 1.2.dp.toPx()),
                    size = Size(10.2.dp.toPx(), (bottomY - shoulderY + 1.4.dp.toPx()).coerceAtLeast(5f))
                )
            }

            // Kepala berupa avatar bulat kecil (atau inisial berwarna)
            Box(
                modifier = Modifier
                    .padding(top = 0.5.dp)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(jerseyColor)
                    .border(
                        width = if (isHyped) 1.2.dp else 0.9.dp,
                        color = if (isHyped) GiftGold else Color.White,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    fontSize = 6.5.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                if (avatarRequest != null) {
                    AsyncImage(
                        model = avatarRequest,
                        contentDescription = stringResource(R.string.cd_user_avatar),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
