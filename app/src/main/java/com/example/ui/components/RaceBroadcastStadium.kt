package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val BroadcastBgNight = Color(0xFF0A111E)
internal val BroadcastPanelDark = Color(0xFF11161F)
internal val BroadcastPanelBorder = Color(0xFF2B3648)
internal val BroadcastRedAccent = Color(0xFFE52538)
internal val BroadcastGoldAccent = Color(0xFFF5B82E)
internal val BroadcastTrackClayTop = Color(0xFFC2583D)
internal val BroadcastTrackClayBottom = Color(0xFF9C3C28)
internal val BroadcastGrassTop = Color(0xFF265C2E)
internal val BroadcastGrassBottom = Color(0xFF1B4522)

private val broadcastCrowdPalette = listOf(
    Color(0xFFE53935),
    Color(0xFF1E88E5),
    Color(0xFFFDD835),
    Color(0xFF43A047),
    Color(0xFFFB8C00),
    Color(0xFFECEFF1),
    Color(0xFF8E24AA),
    Color(0xFF00ACC1)
)

/**
 * Menggambar panorama stadion malam gaya siaran TV olahraga (Sport Broadcast Pro):
 * - Langit malam biru-navy gelap dengan gradasi cahaya kota/stadion
 * - Menara lampu sorot (floodlight towers) kiri & kanan dengan sorotan sinar volumetrik
 * - Tribun penonton bertingkat melengkung dengan siluet penonton berwarna yang bersorak hidup
 * - Rumput infield gelap berpola garis potong
 * - Lintasan merah-terakota 6 jalur dengan garis putih tajam (siap parallax side-scroll)
 */
internal fun DrawScope.drawNightStadiumPanorama(
    trackTopY: Float,
    trackBottomY: Float,
    camX: Float,
    spectatorPhaseSec: Float,
    isHyped: Boolean
) {
    val w = size.width
    val h = size.height
    val skyBottomY = (trackTopY * 0.44f).coerceAtLeast(36.dp.toPx())
    val standTopY = (trackTopY * 0.30f).coerceAtLeast(24.dp.toPx())
    val grassTopY = (trackTopY - 22.dp.toPx()).coerceAtLeast(standTopY + 18.dp.toPx())

    // 1. Langit malam dramatis navy-biru
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF060B14),
                Color(0xFF0E1B2E),
                Color(0xFF1A3150)
            ),
            startY = 0f,
            endY = skyBottomY + 40.dp.toPx()
        ),
        size = Size(w, h)
    )

    // Cahaya ambient stadion dari tengah
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF3E6CA6).copy(alpha = 0.28f),
                Color.Transparent
            ),
            center = Offset(w * 0.5f, standTopY + 12.dp.toPx()),
            radius = w * 0.55f
        ),
        radius = w * 0.55f,
        center = Offset(w * 0.5f, standTopY + 12.dp.toPx())
    )

    // 2. Tribun stadion bertingkat (atap lengkung + 2 tingkat tribun penonton)
    val parallaxSlow = camX * 0.08f
    val roofPath = Path().apply {
        moveTo(0f, standTopY + 8.dp.toPx())
        quadraticTo(w * 0.5f, standTopY - 20.dp.toPx(), w, standTopY + 8.dp.toPx())
        lineTo(w, grassTopY)
        lineTo(0f, grassTopY)
        close()
    }
    drawPath(
        path = roofPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1B283A),
                Color(0xFF141E2C)
            ),
            startY = standTopY - 16.dp.toPx(),
            endY = grassTopY
        )
    )

    // Tulang/rangka atap stadion
    val ribStep = 56.dp.toPx()
    val ribShift = -(((parallaxSlow % ribStep) + ribStep) % ribStep)
    var rx = ribShift - ribStep
    while (rx < w + ribStep) {
        drawLine(
            color = Color.White.copy(alpha = 0.08f),
            start = Offset(rx, standTopY - 2.dp.toPx()),
            end = Offset(rx, grassTopY),
            strokeWidth = 1.2.dp.toPx()
        )
        rx += ribStep
    }

    // Tingkat tribun & pita iklan LED stadion
    val upperTierTop = standTopY + (grassTopY - standTopY) * 0.22f
    val lowerTierTop = standTopY + (grassTopY - standTopY) * 0.56f
    drawRect(
        color = Color(0xFF1B293C),
        topLeft = Offset(0f, upperTierTop),
        size = Size(w, (lowerTierTop - upperTierTop).coerceAtLeast(4f))
    )
    drawRect(
        color = Color(0xFF121C2A),
        topLeft = Offset(0f, lowerTierTop),
        size = Size(w, (grassTopY - lowerTierTop).coerceAtLeast(4f))
    )
    drawLine(
        color = Color(0xFF7CA7D9).copy(alpha = 0.45f),
        start = Offset(0f, upperTierTop),
        end = Offset(w, upperTierTop),
        strokeWidth = 1.3.dp.toPx()
    )
    drawLine(
        color = Color(0xFF567AA5).copy(alpha = 0.55f),
        start = Offset(0f, lowerTierTop),
        end = Offset(w, lowerTierTop),
        strokeWidth = 1.6.dp.toPx()
    )

    // Siluet penonton bersorak hidup di tribun
    val crowdStep = 10.dp.toPx()
    val crowdShift = -(((parallaxSlow % crowdStep) + crowdStep) % crowdStep)
    val rowCount = 4
    val tierSpan = (grassTopY - upperTierTop).coerceAtLeast(18.dp.toPx())
    val amp = if (isHyped) 3.4f else 1.6f
    for (row in 0 until rowCount) {
        val baseRowY = upperTierTop + tierSpan * ((row + 0.55f) / rowCount.toFloat())
        var cx = crowdShift - crowdStep
        var colIdx = ((parallaxSlow / crowdStep).toInt())
        while (cx < w + crowdStep) {
            val palIdx = ((colIdx * 7 + row * 3) % broadcastCrowdPalette.size + broadcastCrowdPalette.size) % broadcastCrowdPalette.size
            val shirtColor = broadcastCrowdPalette[palIdx].copy(alpha = if (row < 2) 0.55f else 0.78f)
            val bob = sin(spectatorPhaseSec * (if (isHyped) 11f else 5.5f) + colIdx * 0.85f + row * 1.4f) * amp
            val px = cx + ((row % 2) * 3.dp.toPx())
            val py = baseRowY + bob
            drawCircle(
                color = shirtColor,
                radius = if (row < 2) 2.2.dp.toPx() else 2.8.dp.toPx(),
                center = Offset(px, py)
            )
            drawCircle(
                color = Color(0xFFFFD8BD).copy(alpha = 0.72f),
                radius = if (row < 2) 1.3.dp.toPx() else 1.65.dp.toPx(),
                center = Offset(px, py - 2.6.dp.toPx())
            )
            cx += crowdStep
            colIdx++
        }
    }

    // Pita sponsor / LED glow di pagar pembatas depan tribun
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF0E3A66),
                Color(0xFFB71C1C),
                Color(0xFF0D47A1),
                Color(0xFFD49B1A),
                Color(0xFF0E3A66)
            )
        ),
        topLeft = Offset(0f, grassTopY - 4.dp.toPx()),
        size = Size(w, 4.5.dp.toPx())
    )
    drawLine(
        color = Color.White.copy(alpha = 0.60f),
        start = Offset(0f, grassTopY + 0.5.dp.toPx()),
        end = Offset(w, grassTopY + 0.5.dp.toPx()),
        strokeWidth = 1.dp.toPx()
    )

    // 3. Menara lampu sorot stadion (floodlights) + berkas sinar volumetrik
    val towerXs = floatArrayOf(w * 0.25f, w * 0.74f)
    for (idx in towerXs.indices) {
        val tx = towerXs[idx]
        val panelY = (standTopY - 4.dp.toPx()).coerceAtLeast(10.dp.toPx())
        val beamTargetX = if (idx == 0) w * 0.44f else w * 0.54f
        val beamPath = Path().apply {
            moveTo(tx - 16.dp.toPx(), panelY + 6.dp.toPx())
            lineTo(tx + 16.dp.toPx(), panelY + 6.dp.toPx())
            lineTo(beamTargetX + w * 0.14f, trackBottomY + 20.dp.toPx())
            lineTo(beamTargetX - w * 0.14f, trackBottomY + 20.dp.toPx())
            close()
        }
        drawPath(
            path = beamPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFE3F2FD).copy(alpha = 0.24f),
                    Color(0xFFBBDEFB).copy(alpha = 0.08f),
                    Color.Transparent
                ),
                startY = panelY,
                endY = trackBottomY
            )
        )

        // Halo cahaya lampu sorot
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.55f),
                    Color(0xFF90CAF9).copy(alpha = 0.20f),
                    Color.Transparent
                ),
                center = Offset(tx, panelY),
                radius = 44.dp.toPx()
            ),
            radius = 44.dp.toPx(),
            center = Offset(tx, panelY)
        )

        // Panel grid lampu LED
        val panelW = 34.dp.toPx()
        val panelH = 14.dp.toPx()
        drawRoundRect(
            color = Color(0xFF1A222E),
            topLeft = Offset(tx - panelW * 0.5f, panelY - panelH * 0.5f),
            size = Size(panelW, panelH),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
        for (r in 0..2) {
            for (c in 0..5) {
                val bx = tx - panelW * 0.38f + c * (panelW * 0.152f)
                val by = panelY - panelH * 0.28f + r * (panelH * 0.28f)
                drawCircle(
                    color = Color(0xFFF5FAFF),
                    radius = 1.6.dp.toPx(),
                    center = Offset(bx, by)
                )
            }
        }
    }

    // 4. Rumput infield hijau gelap di atas & bawah lintasan (bergaris mowing parallax)
    val turfLight = Color(0xFF2B6834)
    val turfDark = Color(0xFF1D4B24)
    // Atas lintasan
    val topGrassH = (trackTopY - grassTopY).coerceAtLeast(1f)
    drawRect(
        color = turfDark,
        topLeft = Offset(0f, grassTopY),
        size = Size(w, topGrassH)
    )
    // Bawah lintasan sampai dasar layar
    drawRect(
        color = turfDark,
        topLeft = Offset(0f, trackBottomY),
        size = Size(w, (h - trackBottomY).coerceAtLeast(1f))
    )
    val stripeW = (w / 14f).coerceAtLeast(32f)
    val pairW = stripeW * 2f
    val turfShift = -(((camX % pairW) + pairW) % pairW)
    var sx = turfShift - pairW
    while (sx < w + pairW) {
        drawRect(
            color = turfLight,
            topLeft = Offset(sx, grassTopY),
            size = Size(stripeW + 0.6f, topGrassH)
        )
        drawRect(
            color = turfLight,
            topLeft = Offset(sx, trackBottomY),
            size = Size(stripeW + 0.6f, (h - trackBottomY).coerceAtLeast(1f))
        )
        sx += pairW
    }
    // Gradasi bayangan rumput bagian paling bawah
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Black.copy(alpha = 0.08f),
                Color.Black.copy(alpha = 0.62f)
            ),
            startY = trackBottomY,
            endY = h
        ),
        topLeft = Offset(0f, trackBottomY),
        size = Size(w, (h - trackBottomY).coerceAtLeast(1f))
    )
}

/**
 * Menggambar lintasan merah-terakota 6 jalur dengan garis tepi putih, tekstur garis lari,
 * nomor jalur 1..6 di dekat garis finish, dan gerbang garis finis papan catur.
 */
internal fun DrawScope.drawBroadcastRunningTrack(
    trackTopY: Float,
    trackBottomY: Float,
    visibleLaneCount: Int,
    camX: Float,
    finishScreenX: Float,
    startScreenX: Float,
    distanceScreenXFn: (Float, Float) -> Float,
    totalMeters: Int,
    laneNumberPaint: android.graphics.Paint
) {
    val canvasW = size.width
    val trackH = (trackBottomY - trackTopY).coerceAtLeast(1f)
    val laneH = trackH / visibleLaneCount.toFloat()

    // Bibir lintasan & bayangan luar
    drawRect(
        color = Color.Black.copy(alpha = 0.35f),
        topLeft = Offset(0f, trackTopY - 3.dp.toPx()),
        size = Size(canvasW, trackH + 7.dp.toPx())
    )

    // Permukaan terakota merah-oranye gelap khas stadion malam
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(BroadcastTrackClayTop, BroadcastTrackClayBottom),
            startY = trackTopY,
            endY = trackBottomY
        ),
        topLeft = Offset(0f, trackTopY),
        size = Size(canvasW, trackH)
    )

    // Tekstur gerak parallax halus (dash tiap jalur)
    val pebbleStep = 44.dp.toPx()
    val pebbleShift = -(((camX % pebbleStep) + pebbleStep) % pebbleStep)
    var gx = pebbleShift - pebbleStep
    while (gx < canvasW + pebbleStep) {
        drawLine(
            color = Color.White.copy(alpha = 0.06f),
            start = Offset(gx, trackTopY),
            end = Offset(gx, trackBottomY),
            strokeWidth = 1.dp.toPx()
        )
        for (laneIdx in 0 until visibleLaneCount) {
            val dashY = trackTopY + (laneIdx + 0.5f) * laneH
            drawLine(
                color = Color.White.copy(alpha = 0.11f),
                start = Offset(gx + 8.dp.toPx(), dashY),
                end = Offset(gx + 22.dp.toPx(), dashY),
                strokeWidth = 1.1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        gx += pebbleStep
    }

    // Garis pemisah 6 jalur (putih bersih)
    for (laneLine in 0..visibleLaneCount) {
        val ly = trackTopY + laneLine * laneH
        val isEdge = laneLine == 0 || laneLine == visibleLaneCount
        drawLine(
            color = Color.White.copy(alpha = if (isEdge) 0.94f else 0.72f),
            start = Offset(0f, ly),
            end = Offset(canvasW, ly),
            strokeWidth = if (isEdge) 2.6.dp.toPx() else 1.4.dp.toPx()
        )
    }

    // Penanda jarak tiap 100m (garis lebih tebal di kelipatan 500m)
    var m = 100
    while (m < totalMeters) {
        val mx = distanceScreenXFn(m.toFloat(), camX)
        if (mx in -40f..(canvasW + 40f)) {
            val isMajor = m % 500 == 0
            drawLine(
                color = Color.White.copy(alpha = if (isMajor) 0.85f else 0.36f),
                start = Offset(mx, trackTopY),
                end = Offset(mx, trackBottomY),
                strokeWidth = if (isMajor) 2.6.dp.toPx() else 1.1.dp.toPx()
            )
        }
        m += 100
    }

    // Garis START (0m) papan catur
    val checkRows = 12
    val cellH = trackH / checkRows.toFloat()
    if (startScreenX in -180f..(canvasW + 180f)) {
        val sCellW = 6.dp.toPx()
        val sLeft = startScreenX - sCellW * 2f
        for (row in 0 until checkRows) {
            for (col in 0..1) {
                val isWhite = (row + col) % 2 == 0
                drawRect(
                    color = if (isWhite) Color.White else Color(0xFF141922),
                    topLeft = Offset(sLeft + col * sCellW, trackTopY + row * cellH),
                    size = Size(sCellW, cellH)
                )
            }
        }
        drawLine(
            color = BroadcastGoldAccent,
            start = Offset(startScreenX, trackTopY),
            end = Offset(startScreenX, trackBottomY),
            strokeWidth = 2.dp.toPx()
        )
    }

    // Garis FINISH (2000m) + nomor jalur 1..6 di samping kiri garis finis
    if (finishScreenX in -200f..(canvasW + 200f)) {
        val fCellW = 9.dp.toPx()
        val fTotalW = fCellW * 2f
        val fLeft = finishScreenX - fTotalW * 0.5f

        drawRect(
            color = BroadcastGoldAccent.copy(alpha = 0.22f),
            topLeft = Offset(fLeft - 8.dp.toPx(), trackTopY),
            size = Size(fTotalW + 16.dp.toPx(), trackH)
        )
        for (row in 0 until checkRows) {
            for (col in 0..1) {
                val isWhite = (row + col) % 2 == 0
                drawRect(
                    color = if (isWhite) Color.White else Color(0xFF12161E),
                    topLeft = Offset(fLeft + col * fCellW, trackTopY + row * cellH),
                    size = Size(fCellW, cellH)
                )
            }
        }
        drawLine(
            color = BroadcastGoldAccent,
            start = Offset(fLeft, trackTopY),
            end = Offset(fLeft, trackBottomY),
            strokeWidth = 2.4.dp.toPx()
        )
        drawLine(
            color = BroadcastGoldAccent,
            start = Offset(fLeft + fTotalW, trackTopY),
            end = Offset(fLeft + fTotalW, trackBottomY),
            strokeWidth = 2.4.dp.toPx()
        )

        // Nomor jalur 1..6 putih transparan rapi
        laneNumberPaint.textSize = (laneH * 0.52f).coerceIn(10.sp.toPx(), 18.sp.toPx())
        for (l in 0 until visibleLaneCount) {
            val ly = trackTopY + (l + 0.68f) * laneH
            drawContext.canvas.nativeCanvas.drawText(
                "${l + 1}",
                fLeft - 14.dp.toPx(),
                ly,
                laneNumberPaint
            )
        }
    }
}

/**
 * Animasi lemparan BOM (komentar "bom") melengkung dari kiri atas dengan jejak putus-putus,
 * lalu ledakan comic BOOM! di titik target.
 */
internal fun DrawScope.drawBroadcastBombArc(
    targetX: Float,
    targetY: Float,
    progress: Float,
    boomPaint: android.graphics.Paint
) {
    val startX = (targetX - 150.dp.toPx()).coerceAtLeast(16.dp.toPx())
    val startY = (targetY - 95.dp.toPx()).coerceAtLeast(12.dp.toPx())
    val ctrlX = (startX + targetX) * 0.5f
    val ctrlY = startY - 36.dp.toPx()

    if (progress < 0.70f) {
        val t = (progress / 0.70f).coerceIn(0f, 1f)
        // Jejak parabola putus-putus putih
        val trailPath = Path().apply {
            moveTo(startX, startY)
            var s = 0f
            while (s <= t) {
                val inv = 1f - s
                val px = inv * inv * startX + 2f * inv * s * ctrlX + s * s * targetX
                val py = inv * inv * startY + 2f * inv * s * ctrlY + s * s * targetY
                lineTo(px, py)
                s += 0.06f
            }
        }
        drawPath(
            path = trailPath,
            color = Color.White.copy(alpha = 0.65f),
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )
        )

        val inv = 1f - t
        val bx = inv * inv * startX + 2f * inv * t * ctrlX + t * t * targetX
        val by = inv * inv * startY + 2f * inv * t * ctrlY + t * t * targetY
        val bombR = 11.dp.toPx()

        // Bola bom hitam berkilau
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF4A5568), Color(0xFF1A202C), Color(0xFF0A0E14)),
                center = Offset(bx - bombR * 0.3f, by - bombR * 0.3f),
                radius = bombR * 1.4f
            ),
            radius = bombR,
            center = Offset(bx, by)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = bombR,
            center = Offset(bx, by),
            style = Stroke(width = 1.2.dp.toPx())
        )
        // Sumbu & percikan api
        val fuseEnd = Offset(bx + bombR * 0.9f, by - bombR * 1.1f)
        drawLine(
            color = Color(0xFFD7CCC8),
            start = Offset(bx + bombR * 0.35f, by - bombR * 0.85f),
            end = fuseEnd,
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color(0xFFFF6D00),
            radius = 5.dp.toPx(),
            center = fuseEnd
        )
        drawCircle(
            color = Color(0xFFFFF176),
            radius = 2.8.dp.toPx(),
            center = fuseEnd
        )
    } else {
        // Ledakan bintang comic BOOM!
        val bp = ((progress - 0.70f) / 0.30f).coerceIn(0f, 1f)
        val alpha = (1f - bp * 0.65f).coerceIn(0f, 1f)
        val burstR = (18.dp.toPx() + bp * 26.dp.toPx())
        val starPath = Path().apply {
            val spikes = 10
            for (i in 0 until spikes * 2) {
                val r = if (i % 2 == 0) burstR else burstR * 0.56f
                val angle = (i * PI / spikes).toFloat()
                val sx = targetX + cos(angle) * r
                val sy = targetY + sin(angle) * r
                if (i == 0) moveTo(sx, sy) else lineTo(sx, sy)
            }
            close()
        }
        // Kepulan asap lembut di sekitar ledakan
        val smokeAlpha = (0.48f * alpha)
        drawCircle(
            color = Color(0xFF9E9E9E).copy(alpha = smokeAlpha),
            radius = burstR * 0.65f,
            center = Offset(targetX - burstR * 0.55f, targetY - burstR * 0.35f)
        )
        drawCircle(
            color = Color(0xFFBDBDBD).copy(alpha = smokeAlpha * 0.85f),
            radius = burstR * 0.52f,
            center = Offset(targetX + burstR * 0.52f, targetY - burstR * 0.42f)
        )
        drawPath(starPath, Color(0xFFFF6D00).copy(alpha = alpha))
        drawPath(starPath, Color(0xFFFFEA00).copy(alpha = alpha), style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round))
        drawCircle(
            color = Color(0xFFFFF9C4).copy(alpha = alpha),
            radius = burstR * 0.42f,
            center = Offset(targetX, targetY)
        )
        boomPaint.textSize = (11.5.sp.toPx() + bp * 3.sp.toPx())
        boomPaint.alpha = (alpha * 255).toInt()
        drawContext.canvas.nativeCanvas.drawText("BOOM! -STUN", targetX, targetY + 4.dp.toPx(), boomPaint)
    }
}

/**
 * Animasi sambaran PETIR elektrik (komentar "petir") dari langit malam tepat ke pelari target,
 * disertai cincin kejut listrik biru-putih di lintasan dan label ZAP!.
 */
internal fun DrawScope.drawBroadcastLightningStrike(
    targetX: Float,
    targetY: Float,
    progress: Float,
    zapPaint: android.graphics.Paint
) {
    val alpha = (1f - progress * 0.72f).coerceIn(0f, 1f)
    val startY = 0f
    val jitter = sin(progress * 45f) * 8.dp.toPx()

    // Cincin listrik di tanah
    val ringRx = (18.dp.toPx() + progress * 22.dp.toPx())
    val ringRy = ringRx * 0.34f
    drawOval(
        color = Color(0xFF80D8FF).copy(alpha = 0.42f * alpha),
        topLeft = Offset(targetX - ringRx, targetY - ringRy),
        size = Size(ringRx * 2f, ringRy * 2f)
    )
    drawOval(
        color = Color(0xFFE1F5FE).copy(alpha = 0.92f * alpha),
        topLeft = Offset(targetX - ringRx * 0.7f, targetY - ringRy * 0.7f),
        size = Size(ringRx * 1.4f, ringRy * 1.4f),
        style = Stroke(width = 2.dp.toPx())
    )

    // Jalur petir zig-zag bercabang
    val boltPath = Path().apply {
        moveTo(targetX + 18.dp.toPx(), startY)
        lineTo(targetX - 10.dp.toPx() + jitter, targetY * 0.24f)
        lineTo(targetX + 14.dp.toPx() - jitter * 0.5f, targetY * 0.46f)
        lineTo(targetX - 12.dp.toPx() + jitter * 0.7f, targetY * 0.70f)
        lineTo(targetX, targetY)
    }
    // Glow biru luar
    drawPath(
        path = boltPath,
        color = Color(0xFF40C4FF).copy(alpha = 0.65f * alpha),
        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Inti putih terang
    drawPath(
        path = boltPath,
        color = Color.White.copy(alpha = alpha),
        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Cabang kecil kanan
    val branch = Path().apply {
        moveTo(targetX + 14.dp.toPx() - jitter * 0.5f, targetY * 0.46f)
        lineTo(targetX + 34.dp.toPx(), targetY * 0.62f)
        lineTo(targetX + 26.dp.toPx(), targetY * 0.74f)
    }
    drawPath(
        path = branch,
        color = Color(0xFFB3E5FC).copy(alpha = 0.8f * alpha),
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    )

    // Kilatan cahaya petir singkat di sekitar target
    if (progress < 0.35f) {
        val flashAlpha = ((1f - progress / 0.35f) * 0.28f).coerceIn(0f, 0.28f)
        drawCircle(
            color = Color(0xFFE1F5FE).copy(alpha = flashAlpha),
            radius = 90.dp.toPx(),
            center = Offset(targetX, targetY * 0.6f)
        )
    }

    zapPaint.textSize = 11.sp.toPx()
    zapPaint.alpha = (alpha * 255).toInt()
    drawContext.canvas.nativeCanvas.drawText("ZAP! KESETRUM", targetX + 12.dp.toPx(), targetY - 26.dp.toPx(), zapPaint)
}

internal fun DrawScope.drawBroadcastBananaPeel(
    targetX: Float,
    targetY: Float,
    progress: Float,
    labelPaint: android.graphics.Paint
) {
    val startX = (targetX - 120.dp.toPx()).coerceAtLeast(14.dp.toPx())
    val startY = (targetY - 76.dp.toPx()).coerceAtLeast(12.dp.toPx())
    val ctrlX = (startX + targetX) * 0.5f
    val ctrlY = startY - 28.dp.toPx()
    if (progress < 0.62f) {
        val t = (progress / 0.62f).coerceIn(0f, 1f)
        val inv = 1f - t
        val px = inv * inv * startX + 2f * inv * t * ctrlX + t * t * targetX
        val py = inv * inv * startY + 2f * inv * t * ctrlY + t * t * targetY
        drawCircle(Color(0xFFFFEB3B), radius = 8.dp.toPx(), center = Offset(px, py))
        drawArc(
            color = Color(0xFFF57F17),
            startAngle = t * 540f,
            sweepAngle = 210f,
            useCenter = false,
            topLeft = Offset(px - 10.dp.toPx(), py - 8.dp.toPx()),
            size = Size(20.dp.toPx(), 16.dp.toPx()),
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        )
    } else {
        val bp = ((progress - 0.62f) / 0.38f).coerceIn(0f, 1f)
        val alpha = (1f - bp * 0.65f).coerceIn(0f, 1f)
        drawOval(
            color = Color(0xFFFFEA00).copy(alpha = 0.85f * alpha),
            topLeft = Offset(targetX - 14.dp.toPx(), targetY - 2.dp.toPx()),
            size = Size(28.dp.toPx(), 10.dp.toPx())
        )
        drawArc(
            color = Color(0xFFFFF59D).copy(alpha = alpha),
            startAngle = bp * 420f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(targetX - 18.dp.toPx(), targetY - 30.dp.toPx()),
            size = Size(36.dp.toPx(), 20.dp.toPx()),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
        )
        labelPaint.color = android.graphics.Color.rgb(255, 234, 0)
        labelPaint.textSize = 10.5.sp.toPx()
        labelPaint.alpha = (alpha * 255).toInt()
        drawContext.canvas.nativeCanvas.drawText("TERPELESET!", targetX, targetY - 34.dp.toPx(), labelPaint)
    }
}

internal fun DrawScope.drawBroadcastIceFreeze(
    targetX: Float,
    targetY: Float,
    progress: Float,
    labelPaint: android.graphics.Paint
) {
    val alpha = (1f - progress * 0.55f).coerceIn(0f, 1f)
    val boxW = 36.dp.toPx()
    val boxH = 44.dp.toPx()
    val top = targetY - boxH + 8.dp.toPx()
    // Balok kristal es biru-putih membungkus pelari
    drawRoundRect(
        color = Color(0xFF81D4FA).copy(alpha = 0.42f * alpha),
        topLeft = Offset(targetX - boxW * 0.5f, top),
        size = Size(boxW, boxH),
        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
    )
    drawRoundRect(
        color = Color(0xFFE1F5FE).copy(alpha = 0.92f * alpha),
        topLeft = Offset(targetX - boxW * 0.5f, top),
        size = Size(boxW, boxH),
        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
        style = Stroke(width = 2.2.dp.toPx())
    )
    // Garis kilap diagonal es
    drawLine(
        color = Color.White.copy(alpha = 0.8f * alpha),
        start = Offset(targetX - 10.dp.toPx(), top + 8.dp.toPx()),
        end = Offset(targetX + 8.dp.toPx(), top + 28.dp.toPx()),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Puncak kristal kecil di sekeliling
    val spike = Path().apply {
        moveTo(targetX - 18.dp.toPx(), targetY + 4.dp.toPx())
        lineTo(targetX - 10.dp.toPx(), targetY - 12.dp.toPx())
        lineTo(targetX - 2.dp.toPx(), targetY + 4.dp.toPx())
        close()
    }
    drawPath(spike, Color(0xFF4FC3F7).copy(alpha = 0.85f * alpha))
    labelPaint.color = android.graphics.Color.rgb(129, 212, 250)
    labelPaint.textSize = 11.sp.toPx()
    labelPaint.alpha = (alpha * 255).toInt()
    drawContext.canvas.nativeCanvas.drawText("BEKU!", targetX, top - 6.dp.toPx(), labelPaint)
}

internal fun DrawScope.drawBroadcastWindGust(
    targetX: Float,
    targetY: Float,
    progress: Float,
    labelPaint: android.graphics.Paint
) {
    val alpha = (1f - progress * 0.72f).coerceIn(0f, 1f)
    val drift = progress * 56.dp.toPx()
    for (i in 0..3) {
        val yOff = -28.dp.toPx() + i * 11.dp.toPx()
        val xStart = targetX + 46.dp.toPx() - drift
        val xEnd = xStart - (52.dp.toPx() + i * 8.dp.toPx())
        drawLine(
            color = (if (i % 2 == 0) Color.White else Color(0xFFCFD8DC)).copy(alpha = 0.82f * alpha),
            start = Offset(xStart, targetY + yOff),
            end = Offset(xEnd, targetY + yOff + sin(progress * 18f + i) * 4.dp.toPx()),
            strokeWidth = (3.4f - i * 0.4f).dp.toPx(),
            cap = StrokeCap.Round
        )
    }
    labelPaint.color = android.graphics.Color.rgb(236, 239, 241)
    labelPaint.textSize = 10.5.sp.toPx()
    labelPaint.alpha = (alpha * 255).toInt()
    drawContext.canvas.nativeCanvas.drawText("TERTIUP!", targetX, targetY - 34.dp.toPx(), labelPaint)
}

internal fun DrawScope.drawBroadcastMudSplash(
    targetX: Float,
    targetY: Float,
    progress: Float,
    labelPaint: android.graphics.Paint
) {
    val alpha = (1f - (progress - 0.62f).coerceAtLeast(0f) / 0.38f * 0.65f).coerceIn(0f, 1f)
    if (progress < 0.62f) {
        val t = (progress / 0.62f).coerceIn(0f, 1f)
        val startX = (targetX - 110.dp.toPx()).coerceAtLeast(14.dp.toPx())
        val startY = (targetY - 68.dp.toPx()).coerceAtLeast(12.dp.toPx())
        val px = startX + (targetX - startX) * t
        val py = startY + (targetY - startY) * t - sin(t * PI.toFloat()) * 32.dp.toPx()
        drawCircle(Color(0xFF6D4C41), radius = 9.dp.toPx(), center = Offset(px, py))
        drawCircle(Color(0xFF4E342E), radius = 5.dp.toPx(), center = Offset(px - 8.dp.toPx(), py + 4.dp.toPx()))
    } else {
        drawOval(
            color = Color(0xFF5D4037).copy(alpha = 0.88f * alpha),
            topLeft = Offset(targetX - 24.dp.toPx(), targetY - 4.dp.toPx()),
            size = Size(48.dp.toPx(), 14.dp.toPx())
        )
        drawCircle(Color(0xFF795548).copy(alpha = 0.82f * alpha), radius = 6.dp.toPx(), center = Offset(targetX - 16.dp.toPx(), targetY - 10.dp.toPx()))
        drawCircle(Color(0xFF4E342E).copy(alpha = 0.82f * alpha), radius = 5.dp.toPx(), center = Offset(targetX + 18.dp.toPx(), targetY - 12.dp.toPx()))
        labelPaint.color = android.graphics.Color.rgb(215, 204, 200)
        labelPaint.textSize = 10.5.sp.toPx()
        labelPaint.alpha = (alpha * 255).toInt()
        drawContext.canvas.nativeCanvas.drawText("LENGKET!", targetX, targetY - 26.dp.toPx(), labelPaint)
    }
}

internal fun DrawScope.drawBroadcastFallingRock(
    targetX: Float,
    targetY: Float,
    progress: Float,
    labelPaint: android.graphics.Paint
) {
    val dropT = (progress / 0.45f).coerceIn(0f, 1f)
    val ry = -20.dp.toPx() + (targetY + 20.dp.toPx()) * (dropT * dropT)
    val alpha = (1f - (progress - 0.55f).coerceAtLeast(0f) / 0.45f * 0.7f).coerceIn(0f, 1f)
    if (progress >= 0.45f) {
        val bp = ((progress - 0.45f) / 0.55f).coerceIn(0f, 1f)
        drawCircle(Color(0xFFBDBDBD).copy(alpha = 0.45f * alpha), radius = (12.dp.toPx() + bp * 18.dp.toPx()), center = Offset(targetX, targetY))
    }
    val rockPath = Path().apply {
        moveTo(targetX - 13.dp.toPx(), ry)
        lineTo(targetX - 9.dp.toPx(), ry - 12.dp.toPx())
        lineTo(targetX + 6.dp.toPx(), ry - 14.dp.toPx())
        lineTo(targetX + 14.dp.toPx(), ry - 2.dp.toPx())
        lineTo(targetX + 8.dp.toPx(), ry + 6.dp.toPx())
        lineTo(targetX - 10.dp.toPx(), ry + 6.dp.toPx())
        close()
    }
    drawPath(rockPath, Color(0xFF757575).copy(alpha = alpha))
    drawPath(rockPath, Color(0xFF424242).copy(alpha = alpha), style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round))
    if (progress >= 0.45f) {
        labelPaint.color = android.graphics.Color.rgb(255, 224, 130)
        labelPaint.textSize = 10.5.sp.toPx()
        labelPaint.alpha = (alpha * 255).toInt()
        drawContext.canvas.nativeCanvas.drawText("KESANDUNG!", targetX, targetY - 28.dp.toPx(), labelPaint)
    }
}

internal fun DrawScope.drawBroadcastGlueSplash(
    targetX: Float,
    targetY: Float,
    progress: Float,
    labelPaint: android.graphics.Paint
) {
    val alpha = (1f - (progress - 0.62f).coerceAtLeast(0f) / 0.38f * 0.65f).coerceIn(0f, 1f)
    if (progress < 0.62f) {
        val t = (progress / 0.62f).coerceIn(0f, 1f)
        val startX = (targetX - 105.dp.toPx()).coerceAtLeast(14.dp.toPx())
        val startY = (targetY - 64.dp.toPx()).coerceAtLeast(12.dp.toPx())
        val px = startX + (targetX - startX) * t
        val py = startY + (targetY - startY) * t - sin(t * PI.toFloat()) * 26.dp.toPx()
        drawCircle(Color(0xFFFFF9C4), radius = 8.dp.toPx(), center = Offset(px, py))
        drawCircle(Color.White, radius = 4.dp.toPx(), center = Offset(px - 2.dp.toPx(), py - 2.dp.toPx()))
    } else {
        drawOval(
            color = Color(0xFFFFFDE7).copy(alpha = 0.90f * alpha),
            topLeft = Offset(targetX - 22.dp.toPx(), targetY - 3.dp.toPx()),
            size = Size(44.dp.toPx(), 13.dp.toPx())
        )
        drawOval(
            color = Color(0xFFFFE082).copy(alpha = 0.85f * alpha),
            topLeft = Offset(targetX - 22.dp.toPx(), targetY - 3.dp.toPx()),
            size = Size(44.dp.toPx(), 13.dp.toPx()),
            style = Stroke(width = 1.6.dp.toPx())
        )
        labelPaint.color = android.graphics.Color.rgb(255, 245, 157)
        labelPaint.textSize = 10.5.sp.toPx()
        labelPaint.alpha = (alpha * 255).toInt()
        drawContext.canvas.nativeCanvas.drawText("NEMPEL!", targetX, targetY - 26.dp.toPx(), labelPaint)
    }
}

internal fun DrawScope.drawBroadcastSmokeBomb(
    targetX: Float,
    targetY: Float,
    progress: Float,
    labelPaint: android.graphics.Paint
) {
    val alpha = (1f - progress * 0.65f).coerceIn(0f, 1f)
    val grow = 1f + progress * 0.85f
    val puffs = listOf(
        Offset(-18f, -14f) to 18f,
        Offset(16f, -18f) to 20f,
        Offset(0f, -24f) to 22f,
        Offset(-12f, -4f) to 16f,
        Offset(14f, -4f) to 16f
    )
    puffs.forEachIndexed { idx, (off, r) ->
        val shade = if (idx % 2 == 0) Color(0xFF90A4AE) else Color(0xFFCFD8DC)
        drawCircle(
            color = shade.copy(alpha = 0.68f * alpha),
            radius = r.dp.toPx() * grow * 0.72f,
            center = Offset(targetX + off.x.dp.toPx(), targetY + off.y.dp.toPx() - progress * 12.dp.toPx())
        )
    }
    labelPaint.color = android.graphics.Color.rgb(236, 239, 241)
    labelPaint.textSize = 10.sp.toPx()
    labelPaint.alpha = (alpha * 255).toInt()
    drawContext.canvas.nativeCanvas.drawText("KABUR ASAP!", targetX, targetY - 40.dp.toPx(), labelPaint)
}

internal fun DrawScope.drawBroadcastCartoonHammer(
    targetX: Float,
    targetY: Float,
    progress: Float,
    labelPaint: android.graphics.Paint
) {
    val swingT = (progress / 0.45f).coerceIn(0f, 1f)
    val alpha = (1f - (progress - 0.55f).coerceAtLeast(0f) / 0.45f * 0.7f).coerceIn(0f, 1f)
    val hammerY = (targetY - 70.dp.toPx()) + swingT * 46.dp.toPx()
    // Gagang kayu
    drawLine(
        color = Color(0xFF8D6E63).copy(alpha = alpha),
        start = Offset(targetX + 24.dp.toPx(), hammerY - 12.dp.toPx()),
        end = Offset(targetX, hammerY),
        strokeWidth = 4.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Kepala palu merah-hitam kartun
    drawRoundRect(
        color = Color(0xFFD50000).copy(alpha = alpha),
        topLeft = Offset(targetX - 15.dp.toPx(), hammerY - 12.dp.toPx()),
        size = Size(30.dp.toPx(), 18.dp.toPx()),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    )
    drawRoundRect(
        color = Color(0xFF212121).copy(alpha = alpha),
        topLeft = Offset(targetX - 15.dp.toPx(), hammerY - 12.dp.toPx()),
        size = Size(30.dp.toPx(), 18.dp.toPx()),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = Stroke(width = 2.dp.toPx())
    )
    if (progress >= 0.45f) {
        // Bintang emas berputar di sekitar kepala
        val spin = progress * 8f
        for (i in 0..2) {
            val angle = spin + i * (2f * PI.toFloat() / 3f)
            drawCircle(
                color = Color(0xFFFFEA00).copy(alpha = alpha),
                radius = 4.dp.toPx(),
                center = Offset(
                    targetX + cos(angle) * 18.dp.toPx(),
                    targetY - 26.dp.toPx() + sin(angle) * 6.dp.toPx()
                )
            )
        }
        labelPaint.color = android.graphics.Color.rgb(255, 234, 0)
        labelPaint.textSize = 11.5.sp.toPx()
        labelPaint.alpha = (alpha * 255).toInt()
        drawContext.canvas.nativeCanvas.drawText("BONK!", targetX, targetY - 38.dp.toPx(), labelPaint)
    }
}

/**
 * Mahkota emas vektor tajam untuk Host (@deni.ginanjar) di atas avatar kepala pelari & klasemen.
 */
@Composable
internal fun BroadcastGoldCrown(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.08f, h * 0.86f)
            lineTo(w * 0.04f, h * 0.28f)
            lineTo(w * 0.30f, h * 0.54f)
            lineTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.70f, h * 0.54f)
            lineTo(w * 0.96f, h * 0.28f)
            lineTo(w * 0.92f, h * 0.86f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFF59D), BroadcastGoldAccent, Color(0xFFC98A0E))
            )
        )
        drawPath(
            path = path,
            color = Color(0xFF4A2E00),
            style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round)
        )
        // Permata kecil di puncak mahkota
        drawCircle(Color(0xFFFFFDE7), radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.08f))
        drawCircle(Color(0xFFE53935), radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.68f))
    }
}
