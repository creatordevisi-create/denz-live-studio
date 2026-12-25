package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 2D cartoon chibi runner rendered on Compose Canvas:
 * - Real 60fps `withFrameNanos` stridePhase clock (read in DrawScope only, zero parent recomposition)
 * - Punchy leg/arm swings, torso bobbing, forward lean, headband whip
 * - Running dust puffs & speed lines when moving, blazing fire aura when boosted
 * - Smooth jogging deceleration after tap stops, tilted tumble + dizzy stars when stunned
 */
private val runnerOutlineColor = Color(0xFF1E1B1B)
private val runnerCheekBlush = Color(0xFFFF8A80)
private val runnerBandanaRed = Color(0xFFE53935)
private val runnerBandanaBlue = Color(0xFF1E88E5)
private val runnerSkinTones = listOf(
    Color(0xFFFFD6B8),
    Color(0xFFF7C39B),
    Color(0xFFFFDCB9),
    Color(0xFFEBB084)
)
private val runnerHairColors = listOf(
    Color(0xFF2B211E),
    Color(0xFF5D3A24),
    Color(0xFF1C1F26),
    Color(0xFF8D5524)
)
private val runnerBoostFlameBrush = Brush.horizontalGradient(
    colors = listOf(
        Color(0x00FF5722),
        Color(0xEEFF5722),
        Color(0xFFFFB300)
    )
)

/**
 * Reusable scratch objects allocated once per Canvas so 100–1.000+ runner draw calls
 * incur zero per-frame Path/Stroke heap allocations.
 */
internal class RunnerScratchPaths {
    val primaryPath: Path = Path()
    val secondaryPath: Path = Path()
    val outlineStrokeThin: Stroke = Stroke(width = 1.4f, join = StrokeJoin.Round)
    val outlineStrokeBold: Stroke = Stroke(width = 2.15f, join = StrokeJoin.Round)
    val outlineStrokeStar: Stroke = Stroke(width = 1.15f, join = StrokeJoin.Round)
    val boostFlameStroke: Stroke = Stroke(width = 2.5f, cap = StrokeCap.Round)
}

@Composable
internal fun RaceCartoonRunner(
    jerseyColor: Color,
    laneIndex: Int,
    phase: Float,
    isMoving: Boolean,
    isBoosted: Boolean,
    isStunned: Boolean,
    boostKind: Int = 0,
    strideIntensity: Float = if (isBoosted) 1.35f else if (isMoving) 0.85f else 0f,
    facingLeft: Boolean = false,
    modifier: Modifier = Modifier
) {
    val scratch = remember { RunnerScratchPaths() }
    // Jam animasi lokal 60fps khusus saat dipakai standalone di luar Canvas kerumunan
    var localStridePhase by remember { mutableFloatStateOf(phase) }
    val currentIntensity by rememberUpdatedState(strideIntensity)
    val currentIsBoosted by rememberUpdatedState(isBoosted)
    val currentIsStunned by rememberUpdatedState(isStunned)
    val isAnimating = !isStunned && (isMoving || isBoosted || strideIntensity > 0.05f) || isStunned

    LaunchedEffect(isAnimating) {
        if (!isAnimating) return@LaunchedEffect
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastFrameNs != 0L) {
                    val dtSec = ((frameNs - lastFrameNs).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
                    val angularSpeed = when {
                        currentIsStunned -> 7.5f
                        currentIsBoosted -> 24f
                        else -> (4.8f + currentIntensity.coerceIn(0f, 1.5f) * 14f)
                    }
                    localStridePhase += angularSpeed * dtSec
                }
                lastFrameNs = frameNs
            }
        }
    }

    Canvas(modifier = modifier) {
        drawCartoonRunnerSprite(
            left = 0f,
            top = 0f,
            w = size.width,
            h = size.height,
            jerseyColor = jerseyColor,
            laneIndex = laneIndex,
            effectivePhase = localStridePhase,
            isMoving = isMoving,
            isBoosted = isBoosted,
            isStunned = isStunned,
            boostKind = boostKind,
            strideIntensity = strideIntensity,
            compactMode = false,
            showHeadDot = false,
            facingLeft = facingLeft,
            scratch = scratch
        )
    }
}

/**
 * Menggambar satu sprite pelari kartun chibi atletik ber-outline hitam tebal langsung di dalam Canvas bersama.
 * - Normal: wajah tersenyum fokus + mata berbinar + ayunan tangan & kaki lebar
 * - Speed Boost: wajah penuh semangat berapi-api + aura api oranye-kuning + ikon Rose/Donat
 * - Stunned: terpental/terjatuh ke belakang dengan mata X, mulut kaget, & bintang kuning berputar
 */
internal fun DrawScope.drawCartoonRunnerSprite(
    left: Float,
    top: Float,
    w: Float,
    h: Float,
    jerseyColor: Color,
    laneIndex: Int,
    effectivePhase: Float,
    isMoving: Boolean,
    isBoosted: Boolean,
    isStunned: Boolean,
    isShielded: Boolean = false,
    isCrowdBoosted: Boolean = false,
    boostKind: Int = 0,
    strideIntensity: Float,
    compactMode: Boolean = false,
    showHeadDot: Boolean = false,
    facingLeft: Boolean = false,
    skipHeadDraw: Boolean = false,
    scratch: RunnerScratchPaths = RunnerScratchPaths()
) {
    val skinColor = runnerSkinTones[laneIndex.mod(runnerSkinTones.size)]
    val hairColor = runnerHairColors[laneIndex.mod(runnerHairColors.size)]
    val isPonytailStyle = laneIndex % 2 == 1
    val headbandColor = when {
        isBoosted -> runnerBandanaRed
        laneIndex % 3 == 0 -> runnerBandanaRed
        laneIndex % 3 == 1 -> runnerBandanaBlue
        else -> jerseyColor
    }
    val hasHeadband = !isPonytailStyle || isBoosted
    val shortsColor = when (laneIndex % 4) {
        1 -> Color(0xFF1E3A8A)
        2 -> Color(0xFF1F2937)
        else -> Color(0xFF263238)
    }
    val outline = runnerOutlineColor
    val strokeW = (h * 0.056f).coerceIn(1.75f, 3.6f)
    val boldStroke = if (h >= 72f) scratch.outlineStrokeBold else scratch.outlineStrokeThin

    val activePower = when {
        isStunned -> 0f
        isBoosted -> 1.35f
        isCrowdBoosted -> maxOf(1.18f, strideIntensity.coerceIn(0.32f, 1.35f))
        isMoving -> strideIntensity.coerceIn(0.32f, 1.22f)
        else -> 0f
    }
    val amp = activePower.coerceIn(0f, 1.26f)
    val isVisiblyRunning = activePower > 0.05f

    val strideSin = sin(effectivePhase)
    val strideCos = cos(effectivePhase)
    // Gerakan naik-turun halus (vertical bobbing) + sedikit dorongan maju setiap langkah kaki
    val bob = if (isVisiblyRunning) -abs(strideSin) * (h * 0.165f * amp) else 0f
    val lungeX = if (isVisiblyRunning) cos(effectivePhase * 2f) * (w * 0.026f * amp) else 0f
    val swing = if (isVisiblyRunning) strideSin * amp.coerceAtLeast(0.60f) else 0.08f

    val spriteCenterX = left + w * 0.50f
    val cx = left + w * 0.54f + lungeX
    val baseFootY = top + h * 0.93f
    val hipY = top + h * 0.67f + bob
    val shoulderY = top + h * 0.48f + bob
    val headCenterY = top + h * 0.265f + bob
    val headRadius = h * 0.21f // Proporsi kepala chibi besar-ekspresif

    withTransform({
        if (facingLeft) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(spriteCenterX, top + h * 0.5f))
        }
    }) {

    // Bayangan oval di lintasan (mengecil sedikit saat pelari melayang di puncak langkah)
    val shadowScale = (1f + bob / (h * 0.42f)).coerceIn(0.55f, 1f)
    drawOval(
        color = Color.Black.copy(alpha = 0.28f * shadowScale),
        topLeft = Offset(cx - w * 0.28f * shadowScale, baseFootY - h * 0.045f),
        size = Size(w * 0.56f * shadowScale, h * 0.095f)
    )

    // Efek bayangan gerak (motion trail / afterimages) saat lari kencang, Boost, atau Crowd Boost
    if (!isStunned && (isBoosted || isCrowdBoosted || activePower >= 0.45f)) {
        val trailCount = if (isBoosted || isCrowdBoosted) 3 else 2
        val trailColor = when {
            isBoosted && boostKind == 2 -> Color(0xFFFF4081)
            isBoosted -> Color(0xFFFF9100)
            isCrowdBoosted -> Color(0xFFFFD54F)
            else -> jerseyColor
        }
        for (t in trailCount downTo 1) {
            val trailAlpha = ((if (isBoosted || isCrowdBoosted) 0.34f else 0.22f) / t.toFloat())
            val tx = cx - w * (0.17f * t)
            val ty = shoulderY + h * 0.02f
            drawOval(
                color = trailColor.copy(alpha = trailAlpha),
                topLeft = Offset(tx - w * 0.17f, ty - h * 0.18f),
                size = Size(w * 0.34f, h * 0.42f)
            )
            drawCircle(
                color = trailColor.copy(alpha = trailAlpha * 0.90f),
                radius = headRadius * (0.94f - t * 0.08f),
                center = Offset(tx + w * 0.02f, headCenterY + h * 0.02f)
            )
        }
    }

    // Mode padat (120+ pelari non-Top-10): ringan 60fps tetapi tetap punya ayunan kaki/lengan lebar, lean, debu & garis angin yang sama!
    if (compactMode && !isBoosted && !isCrowdBoosted && !isStunned) {
        if (isVisiblyRunning) {
            drawRunningDustAndSpeedLines(
                cx = cx,
                baseFootY = baseFootY,
                shoulderY = shoulderY,
                w = w,
                h = h,
                phase = effectivePhase,
                intensity = activePower.coerceAtLeast(0.55f)
            )
        }
        val leanDeg = when {
            activePower >= 0.42f -> 22f + (activePower * 6.0f).coerceAtMost(8.5f)
            isVisiblyRunning -> 18f
            else -> 0f
        }
        rotate(degrees = leanDeg, pivot = Offset(cx, hipY)) {
            val armSw = swing * (w * 0.40f)
            val legSw = swing * (w * 0.42f)
            val limbW = (strokeW * 1.95f).coerceAtLeast(1.9f)
            val backLift = if (strideSin < 0f) -strideSin * h * 0.08f else 0f
            val frontLift = if (strideSin > 0f) strideSin * h * 0.08f else 0f

            drawLine(outline, Offset(cx - w * 0.04f, shoulderY), Offset(cx - armSw, shoulderY + h * 0.11f - abs(swing) * h * 0.04f), strokeWidth = limbW + 1.5f, cap = StrokeCap.Round)
            drawLine(skinColor, Offset(cx - w * 0.04f, shoulderY), Offset(cx - armSw, shoulderY + h * 0.11f - abs(swing) * h * 0.04f), strokeWidth = limbW, cap = StrokeCap.Round)

            drawLine(outline, Offset(cx - w * 0.04f, hipY), Offset(cx - legSw, baseFootY - h * 0.02f - backLift), strokeWidth = limbW + 1.5f, cap = StrokeCap.Round)
            drawLine(skinColor, Offset(cx - w * 0.04f, hipY), Offset(cx - legSw, baseFootY - h * 0.02f - backLift), strokeWidth = limbW, cap = StrokeCap.Round)
            drawCircle(Color.White, radius = strokeW * 1.35f, center = Offset(cx - legSw, baseFootY - h * 0.02f - backLift))

            drawLine(outline, Offset(cx + w * 0.04f, hipY), Offset(cx + legSw, baseFootY - h * 0.02f - frontLift), strokeWidth = limbW + 1.5f, cap = StrokeCap.Round)
            drawLine(skinColor, Offset(cx + w * 0.04f, hipY), Offset(cx + legSw, baseFootY - h * 0.02f - frontLift), strokeWidth = limbW, cap = StrokeCap.Round)
            drawCircle(Color(0xFFFFD54F), radius = strokeW * 1.4f, center = Offset(cx + legSw, baseFootY - h * 0.02f - frontLift))

            drawRoundRect(
                color = shortsColor,
                topLeft = Offset(cx - w * 0.115f, hipY - h * 0.05f),
                size = Size(w * 0.23f, h * 0.105f),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = jerseyColor,
                topLeft = Offset(cx - w * 0.125f, shoulderY - h * 0.03f),
                size = Size(w * 0.25f, h * 0.205f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = outline,
                topLeft = Offset(cx - w * 0.125f, shoulderY - h * 0.03f),
                size = Size(w * 0.25f, h * 0.205f),
                cornerRadius = CornerRadius(4f, 4f),
                style = scratch.outlineStrokeThin
            )

            drawLine(outline, Offset(cx + w * 0.05f, shoulderY), Offset(cx + armSw + w * 0.05f, shoulderY + h * 0.10f - abs(swing) * h * 0.04f), strokeWidth = limbW + 1.5f, cap = StrokeCap.Round)
            drawLine(skinColor, Offset(cx + w * 0.05f, shoulderY), Offset(cx + armSw + w * 0.05f, shoulderY + h * 0.10f - abs(swing) * h * 0.04f), strokeWidth = limbW, cap = StrokeCap.Round)

            if (!skipHeadDraw) {
                drawCircle(skinColor, radius = headRadius, center = Offset(cx + w * 0.01f, headCenterY))
                drawCircle(outline, radius = headRadius, center = Offset(cx + w * 0.01f, headCenterY), style = scratch.outlineStrokeThin)
                drawCircle(hairColor, radius = headRadius * 0.76f, center = Offset(cx - headRadius * 0.16f, headCenterY - headRadius * 0.34f))
            }
        }

        if (showHeadDot) {
            val dotY = headCenterY - headRadius * 1.38f
            val dotR = (h * 0.105f).coerceIn(2.6f, 4.6f)
            drawCircle(Color.White, radius = dotR + 1.1f, center = Offset(cx, dotY))
            drawCircle(jerseyColor, radius = dotR, center = Offset(cx, dotY))
        }
        return@withTransform
    }

    // Kepulan debu sepatu & garis kecepatan dinamis untuk setiap pelari aktif
    if (isVisiblyRunning) {
        drawRunningDustAndSpeedLines(
            cx = cx,
            baseFootY = baseFootY,
            shoulderY = shoulderY,
            w = w,
            h = h,
            phase = effectivePhase,
            intensity = if (isBoosted) 1.35f else activePower.coerceAtLeast(0.55f)
        )
    }

    // Aura api oranye-kuning menyala di belakang pelari saat Speed Boost
    if (isBoosted && !isStunned) {
        drawBoostFlameAura(
            cx = cx,
            cy = shoulderY + h * 0.04f,
            w = w,
            h = h,
            phase = effectivePhase,
            scratch = scratch
        )
    }

    // Percikan api & hembusan angin kencang saat mendapat dukungan komentar (Crowd Boost)
    if (isCrowdBoosted && !isStunned) {
        drawCrowdBoostSparksAndWind(
            cx = cx,
            shoulderY = shoulderY,
            baseFootY = baseFootY,
            w = w,
            h = h,
            phase = effectivePhase
        )
    }

    val stunnedShakeX = if (isStunned) sin(effectivePhase * 4.5f) * (w * 0.045f) else 0f
    // Kemiringan badan ke depan (forward lean) lebih condong saat lari cepat / Boost
    val tiltAngle = when {
        isStunned -> -72f + sin(effectivePhase * 2.4f) * 6f
        isBoosted -> 34f + sin(effectivePhase * 2.5f) * 3.0f
        isCrowdBoosted -> 30f + sin(effectivePhase * 2.3f) * 2.5f
        activePower >= 0.42f -> 24f + (activePower * 6.5f).coerceAtMost(9.0f)
        isVisiblyRunning -> 18f
        else -> 0f
    }
    val pivot = if (isStunned) Offset(cx - w * 0.06f + stunnedShakeX, hipY + h * 0.12f) else Offset(cx, hipY)

    // Sudut ayunan trigonometri lengan & kaki (±48°–62° saat sprint, lebih lebar saat Boost)
    val maxHipRad = if (isVisiblyRunning) (1.05f * amp.coerceAtLeast(0.82f)).coerceIn(0.84f, 1.24f) else 0.10f
    val maxArmRad = if (isVisiblyRunning) (1.16f * amp.coerceAtLeast(0.82f)).coerceIn(0.90f, 1.38f) else 0.14f
    val thighLen = h * 0.175f
    val shinLen = h * 0.165f
    val upperArmLen = h * 0.125f
    val forearmLen = h * 0.115f
    val elbowBendRad = if (isVisiblyRunning) 1.08f else 0.35f

    rotate(degrees = tiltAngle, pivot = pivot) {
        // Lengan belakang (bahu -> siku -> tangan menggunakan sin/cos)
        val backShoulder = Offset(cx - w * 0.04f, shoulderY)
        val backArmAngle = strideSin * maxArmRad
        val backElbow = if (isStunned) {
            Offset(cx - w * 0.18f, shoulderY - h * 0.08f)
        } else {
            Offset(
                x = backShoulder.x + sin(backArmAngle) * upperArmLen,
                y = backShoulder.y + cos(backArmAngle) * upperArmLen
            )
        }
        val backArmEnd = if (isStunned) {
            Offset(cx - w * 0.28f, shoulderY - h * 0.16f)
        } else {
            val foreA = backArmAngle + elbowBendRad
            Offset(
                x = backElbow.x + sin(foreA) * forearmLen,
                y = backElbow.y + cos(foreA) * forearmLen
            )
        }
        drawLine(outline, backShoulder, backElbow, strokeWidth = strokeW * 2.5f, cap = StrokeCap.Round)
        drawLine(outline, backElbow, backArmEnd, strokeWidth = strokeW * 2.35f, cap = StrokeCap.Round)
        drawLine(skinColor, backShoulder, backElbow, strokeWidth = strokeW * 1.48f, cap = StrokeCap.Round)
        drawLine(skinColor, backElbow, backArmEnd, strokeWidth = strokeW * 1.40f, cap = StrokeCap.Round)
        drawCircle(outline, radius = strokeW * 1.15f, center = backArmEnd)
        drawCircle(headbandColor, radius = strokeW * 0.85f, center = backArmEnd)

        // Kaki belakang + sepatu atletik (paha -> lutut -> kaki menggunakan sin/cos)
        val backHip = Offset(cx - w * 0.04f, hipY)
        val backHipAngle = -strideSin * maxHipRad
        val backKneeBend = if (isVisiblyRunning) maxOf(0f, -strideCos) * (0.96f * amp.coerceIn(0.45f, 1.15f)) else 0.08f
        val backKnee = if (isStunned) {
            Offset(cx + w * 0.16f, hipY + h * 0.06f)
        } else {
            Offset(
                x = backHip.x + sin(backHipAngle) * thighLen,
                y = backHip.y + cos(backHipAngle) * thighLen
            )
        }
        val backFoot = if (isStunned) {
            Offset(cx + w * 0.30f, hipY - h * 0.06f)
        } else {
            val shinAngle = backHipAngle - backKneeBend
            Offset(
                x = backKnee.x + sin(shinAngle) * shinLen,
                y = (backKnee.y + cos(shinAngle) * shinLen).coerceAtMost(baseFootY)
            )
        }
        drawRunnerLeg(outline, skinColor, Color.White, jerseyColor, backHip, backKnee, backFoot, strokeW)

        // Kaki depan + sepatu atletik
        val frontHip = Offset(cx + w * 0.04f, hipY)
        val frontHipAngle = strideSin * maxHipRad
        val frontKneeBend = if (isVisiblyRunning) maxOf(0f, strideCos) * (0.96f * amp.coerceIn(0.45f, 1.15f)) else 0.08f
        val frontKnee = if (isStunned) {
            Offset(cx + w * 0.20f, hipY + h * 0.15f)
        } else {
            Offset(
                x = frontHip.x + sin(frontHipAngle) * thighLen,
                y = frontHip.y + cos(frontHipAngle) * thighLen
            )
        }
        val frontFoot = if (isStunned) {
            Offset(cx + w * 0.36f, hipY + h * 0.10f)
        } else {
            val shinAngle = frontHipAngle - frontKneeBend
            Offset(
                x = frontKnee.x + sin(shinAngle) * shinLen,
                y = (frontKnee.y + cos(shinAngle) * shinLen).coerceAtMost(baseFootY)
            )
        }
        drawRunnerLeg(outline, skinColor, Color(0xFFFFD54F), jerseyColor, frontHip, frontKnee, frontFoot, strokeW)

        // Celana pendek atletik dengan garis pinggir putih & outline hitam tebal
        drawRoundRect(
            color = shortsColor,
            topLeft = Offset(cx - w * 0.13f, hipY - h * 0.055f),
            size = Size(w * 0.26f, h * 0.115f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawLine(Color.White.copy(alpha = 0.85f), Offset(cx + w * 0.095f, hipY - h * 0.04f), Offset(cx + w * 0.095f, hipY + h * 0.045f), strokeWidth = 1.6f)
        drawRoundRect(
            color = outline,
            topLeft = Offset(cx - w * 0.13f, hipY - h * 0.055f),
            size = Size(w * 0.26f, h * 0.115f),
            cornerRadius = CornerRadius(4f, 4f),
            style = boldStroke
        )

        // Singlet / kaos lari warna cerah dengan outline hitam tebal & kerah putih
        drawRoundRect(
            color = jerseyColor,
            topLeft = Offset(cx - w * 0.14f, shoulderY - h * 0.03f),
            size = Size(w * 0.28f, h * 0.21f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawArc(
            color = Color.White,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.06f, shoulderY - h * 0.05f),
            size = Size(w * 0.12f, h * 0.065f),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(cx - w * 0.14f, shoulderY - h * 0.03f),
            size = Size(w * 0.28f, h * 0.21f),
            cornerRadius = CornerRadius(6f, 6f),
            style = boldStroke
        )

        // Nomor dada putih bersih berbingkai tegas
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(cx - w * 0.068f, shoulderY + h * 0.035f),
            size = Size(w * 0.136f, h * 0.095f),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(cx - w * 0.068f, shoulderY + h * 0.035f),
            size = Size(w * 0.136f, h * 0.095f),
            cornerRadius = CornerRadius(2.5f, 2.5f),
            style = scratch.outlineStrokeThin
        )

        // Lengan depan + wristband (bahu -> siku -> tangan menggunakan sin/cos)
        val frontShoulder = Offset(cx + w * 0.05f, shoulderY)
        val frontArmAngle = -strideSin * maxArmRad
        val frontElbow = if (isStunned) {
            Offset(cx + w * 0.15f, shoulderY - h * 0.10f)
        } else {
            Offset(
                x = frontShoulder.x + sin(frontArmAngle) * upperArmLen,
                y = frontShoulder.y + cos(frontArmAngle) * upperArmLen
            )
        }
        val frontArmEnd = if (isStunned) {
            Offset(cx + w * 0.24f, shoulderY - h * 0.19f)
        } else {
            val foreA = frontArmAngle + elbowBendRad
            Offset(
                x = frontElbow.x + sin(foreA) * forearmLen,
                y = frontElbow.y + cos(foreA) * forearmLen
            )
        }
        drawLine(outline, frontShoulder, frontElbow, strokeWidth = strokeW * 2.6f, cap = StrokeCap.Round)
        drawLine(outline, frontElbow, frontArmEnd, strokeWidth = strokeW * 2.4f, cap = StrokeCap.Round)
        drawLine(skinColor, frontShoulder, frontElbow, strokeWidth = strokeW * 1.52f, cap = StrokeCap.Round)
        drawLine(skinColor, frontElbow, frontArmEnd, strokeWidth = strokeW * 1.44f, cap = StrokeCap.Round)
        drawCircle(outline, radius = strokeW * 1.15f, center = frontArmEnd)
        drawCircle(headbandColor, radius = strokeW * 0.85f, center = frontArmEnd)

        // Kepala Chibi Besar-Lucu dengan rambut/kuncir & outline hitam tebal (dilewati jika diganti foto profil asli Coil AsyncImage)
        if (!skipHeadDraw) {
        val headCenter = Offset(cx + w * 0.01f, headCenterY)
        if (isPonytailStyle) {
            val hairBounce = if (isVisiblyRunning) sin(effectivePhase * 1.6f) * (headRadius * 0.25f) else 0f
            drawOval(
                color = outline,
                topLeft = Offset(headCenter.x - headRadius * 1.56f, headCenter.y - headRadius * 0.51f + hairBounce),
                size = Size(headRadius * 1.02f, headRadius * 0.78f)
            )
            drawOval(
                color = hairColor,
                topLeft = Offset(headCenter.x - headRadius * 1.51f, headCenter.y - headRadius * 0.47f + hairBounce),
                size = Size(headRadius * 0.92f, headRadius * 0.69f)
            )
            drawCircle(
                color = outline,
                radius = headRadius * 0.24f,
                center = Offset(headCenter.x - headRadius * 0.88f, headCenter.y - headRadius * 0.24f)
            )
            drawCircle(
                color = headbandColor,
                radius = headRadius * 0.19f,
                center = Offset(headCenter.x - headRadius * 0.88f, headCenter.y - headRadius * 0.24f)
            )
        } else {
            drawCircle(
                color = outline,
                radius = headRadius * 1.12f,
                center = Offset(headCenter.x - headRadius * 0.22f, headCenter.y - headRadius * 0.18f)
            )
            drawCircle(
                color = hairColor,
                radius = headRadius * 1.04f,
                center = Offset(headCenter.x - headRadius * 0.22f, headCenter.y - headRadius * 0.18f)
            )
        }

        // Wajah + telinga kecil + outline hitam tebal
        drawCircle(outline, radius = headRadius * 0.26f, center = Offset(headCenter.x - headRadius * 0.86f, headCenter.y + headRadius * 0.14f))
        drawCircle(skinColor, radius = headRadius * 0.20f, center = Offset(headCenter.x - headRadius * 0.86f, headCenter.y + headRadius * 0.14f))
        drawCircle(skinColor, radius = headRadius, center = headCenter)
        drawCircle(outline, radius = headRadius, center = headCenter, style = boldStroke)

        // Rona pipi merah muda cerah
        drawCircle(
            color = runnerCheekBlush.copy(alpha = if (isBoosted) 0.62f else 0.48f),
            radius = headRadius * 0.18f,
            center = Offset(headCenter.x + headRadius * 0.04f, headCenter.y + headRadius * 0.30f)
        )

        // Rambut atas chibi dengan outline hitam tegas
        drawArc(
            color = hairColor,
            startAngle = 172f,
            sweepAngle = 202f,
            useCenter = true,
            topLeft = Offset(headCenter.x - headRadius * 1.04f, headCenter.y - headRadius * 1.08f),
            size = Size(headRadius * 2.08f, headRadius * 1.24f)
        )
        drawArc(
            color = outline,
            startAngle = 175f,
            sweepAngle = 196f,
            useCenter = false,
            topLeft = Offset(headCenter.x - headRadius * 1.04f, headCenter.y - headRadius * 1.08f),
            size = Size(headRadius * 2.08f, headRadius * 1.24f),
            style = scratch.outlineStrokeThin
        )

        // Bandana / Ikat Kepala Merah atau Biru berkibar saat berlari
        if (hasHeadband) {
            drawLine(
                color = outline,
                start = Offset(headCenter.x - headRadius * 0.96f, headCenter.y - headRadius * 0.26f),
                end = Offset(headCenter.x + headRadius * 0.96f, headCenter.y - headRadius * 0.33f),
                strokeWidth = strokeW * 2.6f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = headbandColor,
                start = Offset(headCenter.x - headRadius * 0.93f, headCenter.y - headRadius * 0.26f),
                end = Offset(headCenter.x + headRadius * 0.93f, headCenter.y - headRadius * 0.33f),
                strokeWidth = strokeW * 1.85f,
                cap = StrokeCap.Round
            )
            val wave = if (isVisiblyRunning) sin(effectivePhase * 1.8f) * (headRadius * 0.52f) else 0f
            val tailPath = scratch.primaryPath.apply {
                reset()
                moveTo(headCenter.x - headRadius * 0.88f, headCenter.y - headRadius * 0.26f)
                lineTo(headCenter.x - headRadius * (if (isVisiblyRunning) 2.08f else 1.58f), headCenter.y - headRadius * 0.52f + wave)
                lineTo(headCenter.x - headRadius * (if (isVisiblyRunning) 1.88f else 1.48f), headCenter.y - headRadius * 0.06f + wave)
                close()
            }
            drawPath(tailPath, headbandColor)
            drawPath(tailPath, outline, style = scratch.outlineStrokeThin)
        }

        // Ekspresi Wajah: Normal / Speed Boost / Stunned
        val eyeY = headCenter.y + headRadius * 0.07f
        val eyeX1 = headCenter.x + headRadius * 0.16f
        val eyeX2 = headCenter.x + headRadius * 0.59f
        if (isStunned) {
            val es = headRadius * 0.18f
            drawLine(outline, Offset(eyeX1 - es, eyeY - es), Offset(eyeX1 + es, eyeY + es), strokeWidth = 2.2f, cap = StrokeCap.Round)
            drawLine(outline, Offset(eyeX1 - es, eyeY + es), Offset(eyeX1 + es, eyeY - es), strokeWidth = 2.2f, cap = StrokeCap.Round)
            drawLine(outline, Offset(eyeX2 - es, eyeY - es), Offset(eyeX2 + es, eyeY + es), strokeWidth = 2.2f, cap = StrokeCap.Round)
            drawLine(outline, Offset(eyeX2 - es, eyeY + es), Offset(eyeX2 + es, eyeY - es), strokeWidth = 2.2f, cap = StrokeCap.Round)
        } else {
            // Alis ekspresif (menukik berapi-api saat boost, fokus ceria saat normal)
            val browTilt = if (isBoosted) headRadius * 0.14f else 0f
            drawLine(
                color = outline,
                start = Offset(eyeX1 - headRadius * 0.13f, eyeY - headRadius * 0.25f - browTilt * 0.5f),
                end = Offset(eyeX1 + headRadius * 0.15f, eyeY - headRadius * 0.25f + browTilt),
                strokeWidth = 1.75f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = outline,
                start = Offset(eyeX2 - headRadius * 0.13f, eyeY - headRadius * 0.25f + browTilt),
                end = Offset(eyeX2 + headRadius * 0.15f, eyeY - headRadius * 0.25f - browTilt * 0.5f),
                strokeWidth = 1.75f,
                cap = StrokeCap.Round
            )
            // Bola mata chibi & kilau putih berbinar (2 titik kilau)
            val eyeR = headRadius * 0.16f
            drawCircle(outline, radius = eyeR, center = Offset(eyeX1, eyeY))
            drawCircle(outline, radius = eyeR, center = Offset(eyeX2, eyeY))
            drawCircle(Color.White, radius = eyeR * 0.44f, center = Offset(eyeX1 + eyeR * 0.24f, eyeY - eyeR * 0.30f))
            drawCircle(Color.White, radius = eyeR * 0.44f, center = Offset(eyeX2 + eyeR * 0.24f, eyeY - eyeR * 0.30f))
            drawCircle(Color.White.copy(alpha = 0.88f), radius = eyeR * 0.20f, center = Offset(eyeX1 - eyeR * 0.26f, eyeY + eyeR * 0.28f))
            drawCircle(Color.White.copy(alpha = 0.88f), radius = eyeR * 0.20f, center = Offset(eyeX2 - eyeR * 0.26f, eyeY + eyeR * 0.28f))
        }

        val mouthY = headCenter.y + headRadius * 0.47f
        if (isStunned) {
            drawCircle(
                color = Color(0xFF8B1E1E),
                radius = headRadius * 0.19f,
                center = Offset(headCenter.x + headRadius * 0.38f, mouthY)
            )
            drawCircle(
                color = outline,
                radius = headRadius * 0.19f,
                center = Offset(headCenter.x + headRadius * 0.38f, mouthY),
                style = scratch.outlineStrokeThin
            )
        } else {
            val excitedMouth = isBoosted || activePower >= 0.65f
            drawArc(
                color = if (isBoosted) Color(0xFFC62828) else outline,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = excitedMouth,
                topLeft = Offset(headCenter.x + headRadius * 0.13f, mouthY - headRadius * 0.16f),
                size = Size(headRadius * 0.48f, headRadius * 0.32f),
                style = if (excitedMouth) androidx.compose.ui.graphics.drawscope.Fill else Stroke(width = 1.9f, cap = StrokeCap.Round)
            )
            if (excitedMouth) {
                drawArc(
                    color = outline,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(headCenter.x + headRadius * 0.13f, mouthY - headRadius * 0.16f),
                    size = Size(headRadius * 0.48f, headRadius * 0.32f),
                    style = scratch.outlineStrokeThin
                )
            }
        }
        } // end if (!skipHeadDraw)
    }

    // Ikon kecil Mawar (Rose) atau Donat (Doughnut) tepat di sebelah pelari yang sedang Speed Boost
    if (isBoosted && !isStunned) {
        val giftCx = cx + w * 0.42f
        val giftCy = shoulderY - h * 0.02f + sin(effectivePhase * 1.4f) * (h * 0.04f)
        val giftR = (h * 0.16f).coerceIn(5.5f, 11.5f)
        drawBoostGiftIcon(
            cx = giftCx,
            cy = giftCy,
            radius = giftR,
            boostKind = boostKind,
            outline = outline
        )
    }

    // Titik warna kecil di atas kepala untuk peserta di belakang tanpa badge username
    if (showHeadDot && !isStunned) {
        val dotY = headCenterY - headRadius * 1.42f
        val dotR = (h * 0.105f).coerceIn(3.0f, 5.2f)
        drawCircle(Color.White, radius = dotR + 1.2f, center = Offset(cx, dotY))
        drawCircle(if (isBoosted) Color(0xFFFF6D00) else jerseyColor, radius = dotR, center = Offset(cx, dotY))
    }

    // Bintang-bintang kuning berputar di atas kepala saat pelari terjatuh / Stun
    if (isStunned) {
        val swirlCenter = Offset(cx - w * 0.16f + stunnedShakeX, top + h * 0.22f)
        val rx = (w * 0.40f).coerceIn(14f, 24f)
        val ry = (h * 0.18f).coerceIn(5.5f, 9f)
        drawArc(
            color = Color(0xFFFFF59D).copy(alpha = 0.94f),
            startAngle = (effectivePhase * 72f) % 360f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(swirlCenter.x - rx, swirlCenter.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = scratch.boostFlameStroke
        )
        for (s in 0..3) {
            val angle = effectivePhase * 1.9f + (s * (2f * PI / 4f)).toFloat()
            val sx = swirlCenter.x + cos(angle) * rx
            val sy = swirlCenter.y + sin(angle) * ry
            drawStarShape(
                center = Offset(sx, sy),
                outerR = if (s % 2 == 0) 6.5f else 5.0f,
                innerR = if (s % 2 == 0) 2.7f else 2.1f,
                color = if (s % 2 == 0) Color(0xFFFFE042) else Color.White,
                scratch = scratch
            )
        }
    }
    // Kubah Perisai Energi (Shield) biru-cyan berkilau untuk pelari yang kebal roket
    if (isShielded && !isStunned) {
        val shieldCenter = Offset(cx, top + h * 0.50f + bob * 0.5f)
        val shieldRx = w * 0.44f
        val shieldRy = h * 0.52f
        val pulse = 0.85f + sin(effectivePhase * 1.4f) * 0.15f
        drawOval(
            color = Color(0xFF00E5FF).copy(alpha = 0.16f * pulse),
            topLeft = Offset(shieldCenter.x - shieldRx, shieldCenter.y - shieldRy),
            size = Size(shieldRx * 2f, shieldRy * 2f)
        )
        drawOval(
            color = Color(0xFF80F2FF).copy(alpha = 0.82f * pulse),
            topLeft = Offset(shieldCenter.x - shieldRx, shieldCenter.y - shieldRy),
            size = Size(shieldRx * 2f, shieldRy * 2f),
            style = Stroke(width = 2.1f)
        )
    }
    } // end withTransform facingLeft
}

private fun DrawScope.drawBoostGiftIcon(
    cx: Float,
    cy: Float,
    radius: Float,
    boostKind: Int,
    outline: Color
) {
    if (boostKind == 2) {
        // Ikon Rosa Emas-Pink berkilau (boost super, karena Donat = Peluncur Roket)
        drawCircle(Color(0xFFFFE082).copy(alpha = 0.55f), radius = radius * 1.18f, center = Offset(cx, cy))
        drawLine(
            color = Color(0xFF2E7D32),
            start = Offset(cx, cy + radius * 0.2f),
            end = Offset(cx - radius * 0.14f, cy + radius * 1.15f),
            strokeWidth = (radius * 0.26f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round
        )
        drawOval(
            color = Color(0xFF66BB6A),
            topLeft = Offset(cx, cy + radius * 0.44f),
            size = Size(radius * 0.65f, radius * 0.34f)
        )
        drawCircle(Color(0xFFFF4081), radius = radius * 0.78f, center = Offset(cx, cy - radius * 0.08f))
        drawCircle(outline, radius = radius * 0.78f, center = Offset(cx, cy - radius * 0.08f), style = Stroke(1.2f))
        drawCircle(Color(0xFFFF80AB), radius = radius * 0.44f, center = Offset(cx + radius * 0.10f, cy - radius * 0.16f))
        drawCircle(Color(0xFFFFF59D), radius = radius * 0.18f, center = Offset(cx - radius * 0.12f, cy - radius * 0.22f))
    } else {
        // Ikon Mawar Merah (Rose) dengan daun & tangkai hijau
        drawLine(
            color = Color(0xFF2E7D32),
            start = Offset(cx, cy + radius * 0.2f),
            end = Offset(cx - radius * 0.15f, cy + radius * 1.15f),
            strokeWidth = (radius * 0.26f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round
        )
        drawOval(
            color = Color(0xFF43A047),
            topLeft = Offset(cx, cy + radius * 0.45f),
            size = Size(radius * 0.65f, radius * 0.34f)
        )
        drawCircle(Color(0xFFD50000), radius = radius * 0.76f, center = Offset(cx, cy - radius * 0.08f))
        drawCircle(outline, radius = radius * 0.76f, center = Offset(cx, cy - radius * 0.08f), style = Stroke(1.2f))
        drawCircle(Color(0xFFFF5252), radius = radius * 0.42f, center = Offset(cx + radius * 0.10f, cy - radius * 0.18f))
        drawCircle(Color(0xFFFFCDD2), radius = radius * 0.16f, center = Offset(cx - radius * 0.18f, cy - radius * 0.28f))
    }
}

private fun DrawScope.drawRunningDustAndSpeedLines(
    cx: Float,
    baseFootY: Float,
    shoulderY: Float,
    w: Float,
    h: Float,
    phase: Float,
    intensity: Float
) {
    val norm = ((intensity + 0.22f) / 1.0f).coerceIn(0.62f, 1.38f)
    // 5-6 kepulan debu tebal mengembang di belakang sepatu mengikuti ritme langkah
    val puffCount = if (intensity >= 0.45f) 6 else 5
    for (p in 0 until puffCount) {
        val cycle = (((phase / PI.toFloat()) + p * (1f / puffCount)) % 1f + 1f) % 1f
        val alpha = ((1f - cycle) * 0.96f * norm).coerceIn(0f, 0.96f)
        val dx = cx - w * (0.18f + cycle * 0.78f)
        val dy = baseFootY - h * (0.04f + cycle * 0.20f) + sin(phase + p * 1.4f) * (h * 0.025f)
        val radius = h * (0.068f + cycle * 0.108f) * norm.coerceAtMost(1.26f)
        drawCircle(
            color = if (p % 2 == 0) {
                Color(0xFFFFFBE6).copy(alpha = alpha)
            } else {
                Color(0xFFF0E6D8).copy(alpha = alpha * 0.92f)
            },
            radius = radius,
            center = Offset(dx, dy)
        )
    }

    // Garis angin (speed lines) di belakang setiap pelari yang sedang berlari
    val isHighSpeed = intensity >= 0.45f
    val lineAlpha = (norm * (if (isHighSpeed) 0.96f else 0.84f)).coerceIn(0.45f, 0.96f)
    val jitter = sin(phase * 3.0f) * (w * 0.08f)
    drawLine(
        color = Color.White.copy(alpha = lineAlpha),
        start = Offset(cx - w * (if (isHighSpeed) 1.06f else 0.82f) + jitter, shoulderY - h * 0.06f),
        end = Offset(cx - w * 0.26f + jitter, shoulderY - h * 0.06f),
        strokeWidth = if (isHighSpeed) 2.8f else 2.2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFFFFE082).copy(alpha = lineAlpha * 0.95f),
        start = Offset(cx - w * (if (isHighSpeed) 0.98f else 0.74f) - jitter, shoulderY + h * 0.15f),
        end = Offset(cx - w * 0.22f - jitter, shoulderY + h * 0.15f),
        strokeWidth = if (isHighSpeed) 2.4f else 1.9f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFF80D8FF).copy(alpha = lineAlpha * 0.90f),
        start = Offset(cx - w * (if (isHighSpeed) 0.94f else 0.70f) + jitter * 0.6f, shoulderY + h * 0.34f),
        end = Offset(cx - w * 0.28f + jitter * 0.6f, shoulderY + h * 0.34f),
        strokeWidth = if (isHighSpeed) 2.2f else 1.7f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawRunnerLeg(
    outline: Color,
    skin: Color,
    shoeColor: Color,
    trimColor: Color,
    hip: Offset,
    knee: Offset,
    foot: Offset,
    strokeW: Float
) {
    drawLine(outline, hip, knee, strokeWidth = strokeW * 2.5f, cap = StrokeCap.Round)
    drawLine(outline, knee, foot, strokeWidth = strokeW * 2.5f, cap = StrokeCap.Round)
    drawLine(skin, hip, knee, strokeWidth = strokeW * 1.5f, cap = StrokeCap.Round)
    drawLine(skin, knee, foot, strokeWidth = strokeW * 1.5f, cap = StrokeCap.Round)
    drawOval(
        color = outline,
        topLeft = Offset(foot.x - strokeW * 1.8f, foot.y - strokeW * 1.2f),
        size = Size(strokeW * 4.5f, strokeW * 2.4f)
    )
    drawOval(
        color = shoeColor,
        topLeft = Offset(foot.x - strokeW * 1.4f, foot.y - strokeW * 0.9f),
        size = Size(strokeW * 3.7f, strokeW * 1.8f)
    )
    drawLine(
        color = trimColor,
        start = Offset(foot.x - strokeW * 0.6f, foot.y),
        end = Offset(foot.x + strokeW * 1.5f, foot.y),
        strokeWidth = 1.4f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawBoostFlameAura(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    phase: Float,
    scratch: RunnerScratchPaths
) {
    val flicker = sin(phase * 2.5f) * 4f
    val outerPath = scratch.primaryPath.apply {
        reset()
        moveTo(cx + w * 0.08f, cy - h * 0.36f)
        quadraticTo(cx - w * 0.35f, cy - h * 0.16f, cx - w * 0.72f - flicker, cy + h * 0.04f)
        quadraticTo(cx - w * 0.36f, cy + h * 0.24f, cx - w * 0.62f + flicker, cy + h * 0.34f)
        quadraticTo(cx - w * 0.10f, cy + h * 0.38f, cx + w * 0.14f, cy + h * 0.16f)
        close()
    }
    drawPath(path = outerPath, brush = runnerBoostFlameBrush)

    val innerPath = scratch.secondaryPath.apply {
        reset()
        moveTo(cx + w * 0.02f, cy - h * 0.20f)
        quadraticTo(cx - w * 0.25f, cy - h * 0.06f, cx - w * 0.46f - flicker * 0.6f, cy + h * 0.06f)
        quadraticTo(cx - w * 0.22f, cy + h * 0.22f, cx + w * 0.06f, cy + h * 0.14f)
        close()
    }
    drawPath(path = innerPath, color = Color(0xFFFFF176).copy(alpha = 0.92f))

    drawLine(
        color = Color(0xFFFFF59D).copy(alpha = 0.9f),
        start = Offset(cx - w * 0.78f, cy - h * 0.18f),
        end = Offset(cx - w * 0.26f, cy - h * 0.18f),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFFFFAB40).copy(alpha = 0.85f),
        start = Offset(cx - w * 0.72f, cy + h * 0.20f),
        end = Offset(cx - w * 0.20f, cy + h * 0.20f),
        strokeWidth = 2.1f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawCrowdBoostSparksAndWind(
    cx: Float,
    shoulderY: Float,
    baseFootY: Float,
    w: Float,
    h: Float,
    phase: Float
) {
    // Garis hembusan angin cepat (cyan & putih berkilau)
    for (i in 0..3) {
        val cycle = (((phase * 0.45f) + i * 0.25f) % 1f + 1f) % 1f
        val yOff = shoulderY - h * 0.24f + i * (h * 0.19f)
        val xEnd = cx - w * (0.20f + cycle * 0.40f)
        val xStart = xEnd - w * (0.48f - cycle * 0.18f)
        val alpha = (1f - cycle * 0.7f).coerceIn(0.25f, 0.95f)
        drawLine(
            color = if (i % 2 == 0) Color(0xFF80F2FF).copy(alpha = alpha) else Color.White.copy(alpha = alpha),
            start = Offset(xStart, yOff),
            end = Offset(xEnd, yOff),
            strokeWidth = (h * 0.048f).coerceIn(1.8f, 3.4f),
            cap = StrokeCap.Round
        )
    }

    // Percikan api emas-oranye melesat di belakang pelari
    for (s in 0..6) {
        val cycle = (((phase * 0.62f) + s * 0.143f) % 1f + 1f) % 1f
        val sx = cx - w * (0.16f + cycle * 0.74f)
        val baseY = if (s % 2 == 0) shoulderY + h * 0.05f else baseFootY - h * 0.12f
        val sy = baseY + sin(phase * 2.4f + s * 1.7f) * (h * 0.16f)
        val alpha = (1f - cycle).coerceIn(0.15f, 0.98f)
        val r = (h * (0.068f - cycle * 0.036f)).coerceAtLeast(1.8f)
        val sparkColor = when (s % 3) {
            0 -> Color(0xFFFFEA00)
            1 -> Color(0xFFFF6D00)
            else -> Color(0xFFFFF59D)
        }
        drawCircle(
            color = sparkColor.copy(alpha = alpha),
            radius = r,
            center = Offset(sx, sy)
        )
        drawLine(
            color = Color(0xFFFFAB40).copy(alpha = alpha * 0.85f),
            start = Offset(sx - r * 1.9f, sy),
            end = Offset(sx + r * 0.5f, sy),
            strokeWidth = (r * 0.9f).coerceAtLeast(1.4f),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawStarShape(
    center: Offset,
    outerR: Float,
    innerR: Float,
    color: Color,
    scratch: RunnerScratchPaths
) {
    val path = scratch.secondaryPath
    path.reset()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = (-PI / 2.0 + i * PI / 5.0).toFloat()
        val px = center.x + cos(angle) * r
        val py = center.y + sin(angle) * r
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path, color)
    drawPath(path, Color(0xFF8D5500), style = scratch.outlineStrokeStar)
}

@Composable
internal fun RaceRocketProjectileView(
    flightProgress: Float = 0.5f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val outline = Color(0xFF1B1F23)
        val flicker = sin(flightProgress * 120f) * h * 0.09f

        // Trailing ember sparks behind jet flame
        for (i in 0..4) {
            val phase = ((flightProgress * 18f) + i * 0.21f) % 1f
            val sx = w * (0.34f - phase * 0.34f)
            val sy = h * 0.50f + sin((i * 2.1f + flightProgress * 30f)) * h * (0.14f + phase * 0.16f)
            drawCircle(
                color = if (i % 2 == 0) Color(0xFFFFEA00).copy(alpha = 1f - phase) else Color(0xFFFF6D00).copy(alpha = 1f - phase),
                radius = (h * 0.06f * (1f - phase * 0.6f)).coerceAtLeast(1.5f),
                center = Offset(sx, sy)
            )
        }

        // Blazing multi-layer jet exhaust plume
        val outerFire = Path().apply {
            moveTo(w * 0.45f, h * 0.28f)
            lineTo(w * 0.02f - abs(flicker) * 0.8f, h * 0.50f + flicker * 0.7f)
            lineTo(w * 0.45f, h * 0.72f)
            close()
        }
        drawPath(
            path = outerFire,
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0x00FF3D00), Color(0xFFFF3D00), Color(0xFFFF9100), Color(0xFFFFEA00))
            )
        )
        val innerFire = Path().apply {
            moveTo(w * 0.45f, h * 0.36f)
            lineTo(w * 0.18f, h * 0.50f + flicker * 0.25f)
            lineTo(w * 0.45f, h * 0.64f)
            close()
        }
        drawPath(innerFire, Color(0xFFFFF59D))
        val coreFire = Path().apply {
            moveTo(w * 0.45f, h * 0.42f)
            lineTo(w * 0.28f, h * 0.50f)
            lineTo(w * 0.45f, h * 0.58f)
            close()
        }
        drawPath(coreFire, Color.White)

        // Metallic nozzle ring
        drawRoundRect(
            color = Color(0xFF455A64),
            topLeft = Offset(w * 0.41f, h * 0.34f),
            size = Size(w * 0.08f, h * 0.32f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(w * 0.41f, h * 0.34f),
            size = Size(w * 0.08f, h * 0.32f),
            cornerRadius = CornerRadius(4f, 4f),
            style = Stroke(1.8f)
        )

        // Swept crimson metallic tail fins with highlight
        val topFin = Path().apply {
            moveTo(w * 0.52f, h * 0.28f)
            lineTo(w * 0.38f, h * 0.04f)
            lineTo(w * 0.64f, h * 0.25f)
            close()
        }
        val botFin = Path().apply {
            moveTo(w * 0.52f, h * 0.72f)
            lineTo(w * 0.38f, h * 0.96f)
            lineTo(w * 0.64f, h * 0.75f)
            close()
        }
        val finBrush = Brush.verticalGradient(listOf(Color(0xFFFF5252), Color(0xFFC62828)))
        drawPath(topFin, finBrush)
        drawPath(topFin, outline, style = Stroke(2.0f, join = StrokeJoin.Round))
        drawPath(botFin, finBrush)
        drawPath(botFin, outline, style = Stroke(2.0f, join = StrokeJoin.Round))

        // Metallic white-silver brushed fuselage
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFECEFF1), Color(0xFFB0BEC5))
            ),
            topLeft = Offset(w * 0.45f, h * 0.24f),
            size = Size(w * 0.38f, h * 0.52f),
            cornerRadius = CornerRadius(h * 0.24f, h * 0.24f)
        )
        // Specular sheen bar along upper fuselage
        drawRoundRect(
            color = Color.White.copy(alpha = 0.78f),
            topLeft = Offset(w * 0.49f, h * 0.29f),
            size = Size(w * 0.26f, h * 0.09f),
            cornerRadius = CornerRadius(h * 0.04f, h * 0.04f)
        )
        // Red & gold racing stripe bands
        drawRect(
            color = Color(0xFFD32F2F),
            topLeft = Offset(w * 0.50f, h * 0.25f),
            size = Size(w * 0.06f, h * 0.50f)
        )
        drawRect(
            color = Color(0xFFFFD54F),
            topLeft = Offset(w * 0.56f, h * 0.25f),
            size = Size(w * 0.025f, h * 0.50f)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(w * 0.45f, h * 0.24f),
            size = Size(w * 0.38f, h * 0.52f),
            cornerRadius = CornerRadius(h * 0.24f, h * 0.24f),
            style = Stroke(2.2f)
        )

        // Metallic crimson sharp warhead nosecone
        val nose = Path().apply {
            moveTo(w * 0.75f, h * 0.24f)
            quadraticTo(w * 0.99f, h * 0.50f, w * 0.75f, h * 0.76f)
            close()
        }
        drawPath(
            path = nose,
            brush = Brush.verticalGradient(listOf(Color(0xFFFF5252), Color(0xFFD32F2F), Color(0xFF8E0000)))
        )
        drawPath(nose, outline, style = Stroke(2.2f, join = StrokeJoin.Round))

        // Glowing cyan armored cockpit porthole + rivets
        drawCircle(Color(0xFF263238), radius = h * 0.14f, center = Offset(w * 0.67f, h * 0.50f))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFE1F5FE), Color(0xFF29B6F6), Color(0xFF0277BD)),
                center = Offset(w * 0.65f, h * 0.47f),
                radius = h * 0.11f
            ),
            radius = h * 0.105f,
            center = Offset(w * 0.67f, h * 0.50f)
        )
        drawCircle(Color.White.copy(alpha = 0.9f), radius = h * 0.036f, center = Offset(w * 0.64f, h * 0.46f))
        drawCircle(Color(0xFF90A4AE), radius = h * 0.022f, center = Offset(w * 0.53f, h * 0.34f))
        drawCircle(Color(0xFF90A4AE), radius = h * 0.022f, center = Offset(w * 0.53f, h * 0.66f))
    }
}

/**
 * Big cartoon blast effect on rocket impact:
 * - White-hot flash core, dual expanding shockwave rings, billowing fireball clouds,
 *   comic starburst spikes, and flying ember sparks.
 */
@Composable
internal fun RaceExplosionEffectView(
    progress: Float,
    seed: Int = 17,
    modifier: Modifier = Modifier
) {
    val p = progress.coerceIn(0f, 1f)
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = minOf(size.width, size.height) * 0.48f
        val center = Offset(cx, cy)
        val fadeOut = (1f - ((p - 0.52f) / 0.48f).coerceIn(0f, 1f)).coerceIn(0f, 1f)

        // 1. Expanding outer shockwave rings
        val ring1Radius = maxR * (0.28f + p * 0.88f)
        val ring1Alpha = ((1f - p) * 0.92f).coerceIn(0f, 1f)
        drawCircle(
            color = Color(0xFFFFAB40).copy(alpha = ring1Alpha),
            radius = ring1Radius,
            center = center,
            style = Stroke(width = (1f - p) * 14f + 2f)
        )
        if (p > 0.08f) {
            val ring2P = ((p - 0.08f) / 0.92f).coerceIn(0f, 1f)
            drawCircle(
                color = Color(0xFFFFF59D).copy(alpha = ((1f - ring2P) * 0.80f).coerceIn(0f, 1f)),
                radius = maxR * (0.18f + ring2P * 0.72f),
                center = center,
                style = Stroke(width = (1f - ring2P) * 8f + 1.5f)
            )
        }

        // 2. Comic starburst spikes flashing rapidly at impact
        if (p < 0.55f) {
            val spikeP = (p / 0.55f).coerceIn(0f, 1f)
            val spikePath = Path()
            val spikes = 12
            val outerSpikeR = maxR * (0.55f + spikeP * 0.48f)
            val innerSpikeR = maxR * (0.25f + spikeP * 0.16f)
            for (i in 0 until spikes * 2) {
                val r = if (i % 2 == 0) outerSpikeR else innerSpikeR
                val angle = (i * PI / spikes).toFloat() + seed * 0.05f
                val px = cx + cos(angle) * r
                val py = cy + sin(angle) * r
                if (i == 0) spikePath.moveTo(px, py) else spikePath.lineTo(px, py)
            }
            spikePath.close()
            drawPath(spikePath, Color(0xFFFF6D00).copy(alpha = (1f - spikeP) * 0.95f))
            drawPath(spikePath, Color(0xFFFFEB3B).copy(alpha = (1f - spikeP) * 0.85f), style = Stroke(3f))
        }

        // 3. Billowing fireball clouds (outer crimson -> orange -> bright yellow core)
        val cloudGrow = (p * 1.4f).coerceAtMost(1f)
        val puffCount = 8
        for (i in 0 until puffCount) {
            val angle = (i * (2.0 * PI / puffCount)).toFloat() + seed * 0.13f
            val dist = maxR * (0.12f + cloudGrow * 0.34f) * (if (i % 2 == 0) 1.0f else 0.72f)
            val puffR = maxR * (0.22f + (1f - p * 0.4f) * 0.14f)
            drawCircle(
                color = if (i % 2 == 0) {
                    Color(0xFFFF3D00).copy(alpha = fadeOut * 0.88f)
                } else {
                    Color(0xFFFF9100).copy(alpha = fadeOut * 0.92f)
                },
                radius = puffR,
                center = Offset(cx + cos(angle) * dist, cy + sin(angle) * dist)
            )
        }

        // Glowing smoke / fireball core
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = (1f - p * 0.9f).coerceIn(0f, 1f)),
                    Color(0xFFFFEB3B).copy(alpha = fadeOut * 0.95f),
                    Color(0xFFFF5722).copy(alpha = fadeOut * 0.78f),
                    Color.Transparent
                ),
                center = center,
                radius = maxR * (0.48f + cloudGrow * 0.25f)
            ),
            radius = maxR * (0.48f + cloudGrow * 0.25f),
            center = center
        )

        // 4. Flying ember & debris spark particles
        val particleCount = 14
        for (i in 0 until particleCount) {
            val angle = (i * (2.0 * PI / particleCount)).toFloat() + (seed + i * 7) * 0.08f
            val speedScale = 0.65f + ((i * 37 + seed) % 10) * 0.07f
            val dist = maxR * p * 1.15f * speedScale
            val gravity = p * p * maxR * 0.28f
            val px = cx + cos(angle) * dist
            val py = cy + sin(angle) * dist + gravity
            val particleR = ((1f - p) * 7.5f + 2f).coerceAtLeast(1.5f)
            drawCircle(
                color = when (i % 3) {
                    0 -> Color(0xFFFFF176).copy(alpha = fadeOut)
                    1 -> Color(0xFFFF5722).copy(alpha = fadeOut)
                    else -> Color(0xFF424242).copy(alpha = fadeOut * 0.85f)
                },
                radius = particleR,
                center = Offset(px, py)
            )
        }

        // 5. Initial blinding white flash
        if (p < 0.22f) {
            val flashAlpha = (1f - p / 0.22f).coerceIn(0f, 1f)
            drawCircle(
                color = Color.White.copy(alpha = flashAlpha * 0.92f),
                radius = maxR * (0.55f + p * 1.2f),
                center = center
            )
        }
    }
}

/**
 * Karakter selebrasi di atas podium:
 * - Juara #1: melompat ceria (bounce loop) sambil mengangkat piala emas berkilau di atas kepala + kilauan bintang.
 * - Juara #2 & #3: melompat-lompat kecil & melambaikan tangan bersorak gembira.
 */
@Composable
internal fun RaceCelebrationPodiumRunner(
    jerseyColor: Color,
    laneIndex: Int,
    rank: Int,
    isHost: Boolean,
    clockSecProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val scratch = remember { RunnerScratchPaths() }
    Canvas(modifier = modifier) {
        val clockSec = clockSecProvider()
        drawCelebrationPodiumRunner(
            w = size.width,
            h = size.height,
            jerseyColor = jerseyColor,
            laneIndex = laneIndex,
            rank = rank,
            isHost = isHost,
            clockSec = clockSec,
            scratch = scratch
        )
    }
}

private fun DrawScope.drawCelebrationPodiumRunner(
    w: Float,
    h: Float,
    jerseyColor: Color,
    laneIndex: Int,
    rank: Int,
    isHost: Boolean,
    clockSec: Float,
    scratch: RunnerScratchPaths
) {
    val isChampion = rank == 1
    val skinColor = runnerSkinTones[laneIndex.mod(runnerSkinTones.size)]
    val hairColor = runnerHairColors[laneIndex.mod(runnerHairColors.size)]
    val isPonytailStyle = laneIndex % 2 == 1
    val shortsColor = when (laneIndex % 4) {
        1 -> Color(0xFF1E3A8A)
        2 -> Color(0xFF1F2937)
        else -> Color(0xFF263238)
    }
    val headbandColor = when {
        isHost -> Color(0xFFD50000)
        isChampion -> Color(0xFFFFB300)
        rank == 2 -> Color(0xFF94A3B8)
        else -> Color(0xFFD97706)
    }
    val outline = runnerOutlineColor
    val strokeW = (h * 0.036f).coerceIn(1.5f, 3.0f)
    val boldStroke = if (h >= 64f) scratch.outlineStrokeBold else scratch.outlineStrokeThin

    // Lompatan ceria kontinu (Juara #1 melompat lebih tinggi & penuh semangat)
    val bounceFreq = if (isChampion) 5.4f else 4.2f
    val rawWave = sin(clockSec * bounceFreq + rank * 1.1f)
    val bounceFrac = abs(rawWave)
    val maxJump = if (isChampion) h * 0.088f else h * 0.044f
    val jumpOffset = bounceFrac * maxJump
    val swayTilt = if (isChampion) sin(clockSec * 2.7f) * 4.5f else sin(clockSec * 3.1f + rank) * 3.5f

    val cx = w * 0.50f
    val groundY = h * 0.94f
    val footY = groundY - jumpOffset
    val hipY = h * 0.755f - jumpOffset
    val shoulderY = h * 0.615f - jumpOffset
    val headCenterY = h * 0.455f - jumpOffset
    val headRadius = h * 0.125f

    // Bayangan oval di atas permukaan podium
    val shadowScale = (1f - bounceFrac * 0.34f).coerceIn(0.62f, 1f)
    drawOval(
        color = Color.Black.copy(alpha = 0.28f * shadowScale),
        topLeft = Offset(cx - w * 0.24f * shadowScale, groundY - h * 0.03f),
        size = Size(w * 0.48f * shadowScale, h * 0.06f)
    )

    // Aura cahaya emas di belakang Juara #1
    if (isChampion) {
        val pulse = 0.88f + 0.12f * sin(clockSec * 4.0f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFEA00).copy(alpha = 0.34f * pulse),
                    Color(0xFFFFB300).copy(alpha = 0.12f * pulse),
                    Color.Transparent
                ),
                center = Offset(cx, headCenterY - h * 0.08f),
                radius = h * 0.46f
            ),
            radius = h * 0.46f,
            center = Offset(cx, headCenterY - h * 0.08f)
        )
    }

    rotate(degrees = swayTilt, pivot = Offset(cx, hipY)) {
        // Kaki kiri & kanan (sedikit menekuk/terbuka saat melompat)
        val legSpread = w * (0.09f + bounceFrac * 0.055f)
        val leftHip = Offset(cx - w * 0.055f, hipY)
        val leftKnee = Offset(cx - legSpread * 0.85f, (hipY + footY) * 0.5f - bounceFrac * h * 0.02f)
        val leftFoot = Offset(cx - legSpread, footY - bounceFrac * h * 0.025f)
        drawRunnerLeg(outline, skinColor, Color.White, jerseyColor, leftHip, leftKnee, leftFoot, strokeW)

        val rightHip = Offset(cx + w * 0.055f, hipY)
        val rightKnee = Offset(cx + legSpread * 0.85f, (hipY + footY) * 0.5f - bounceFrac * h * 0.02f)
        val rightFoot = Offset(cx + legSpread, footY - bounceFrac * h * 0.025f)
        drawRunnerLeg(outline, skinColor, Color(0xFFFFD54F), jerseyColor, rightHip, rightKnee, rightFoot, strokeW)

        // Lengan selebrasi
        val leftShoulder = Offset(cx - w * 0.11f, shoulderY)
        val rightShoulder = Offset(cx + w * 0.11f, shoulderY)
        if (isChampion) {
            // Juara #1: Kedua tangan diangkat tinggi memegang piala emas di atas kepala!
            val trophyBaseY = headCenterY - headRadius * 1.48f
            val leftHand = Offset(cx - w * 0.115f, trophyBaseY - h * 0.06f)
            val rightHand = Offset(cx + w * 0.115f, trophyBaseY - h * 0.06f)
            val leftElbow = Offset(cx - w * 0.21f, (shoulderY + leftHand.y) * 0.52f)
            val rightElbow = Offset(cx + w * 0.21f, (shoulderY + rightHand.y) * 0.52f)

            drawLine(outline, leftShoulder, leftElbow, strokeWidth = strokeW * 2.4f, cap = StrokeCap.Round)
            drawLine(outline, leftElbow, leftHand, strokeWidth = strokeW * 2.2f, cap = StrokeCap.Round)
            drawLine(skinColor, leftShoulder, leftElbow, strokeWidth = strokeW * 1.45f, cap = StrokeCap.Round)
            drawLine(skinColor, leftElbow, leftHand, strokeWidth = strokeW * 1.38f, cap = StrokeCap.Round)

            drawLine(outline, rightShoulder, rightElbow, strokeWidth = strokeW * 2.4f, cap = StrokeCap.Round)
            drawLine(outline, rightElbow, rightHand, strokeWidth = strokeW * 2.2f, cap = StrokeCap.Round)
            drawLine(skinColor, rightShoulder, rightElbow, strokeWidth = strokeW * 1.45f, cap = StrokeCap.Round)
            drawLine(skinColor, rightElbow, rightHand, strokeWidth = strokeW * 1.38f, cap = StrokeCap.Round)

            drawCircle(outline, radius = strokeW * 1.15f, center = leftHand)
            drawCircle(headbandColor, radius = strokeW * 0.85f, center = leftHand)
            drawCircle(outline, radius = strokeW * 1.15f, center = rightHand)
            drawCircle(headbandColor, radius = strokeW * 0.85f, center = rightHand)
        } else {
            // Juara #2 & #3: Tangan melambai gembira ke atas-samping
            val waveLeft = sin(clockSec * 6.5f + rank) * h * 0.035f
            val waveRight = cos(clockSec * 6.5f + rank) * h * 0.035f
            val leftHand = Offset(cx - w * 0.27f, shoulderY - h * 0.14f + waveLeft)
            val rightHand = Offset(cx + w * 0.27f, shoulderY - h * 0.14f + waveRight)
            drawLine(outline, leftShoulder, leftHand, strokeWidth = strokeW * 2.3f, cap = StrokeCap.Round)
            drawLine(skinColor, leftShoulder, leftHand, strokeWidth = strokeW * 1.4f, cap = StrokeCap.Round)
            drawLine(outline, rightShoulder, rightHand, strokeWidth = strokeW * 2.3f, cap = StrokeCap.Round)
            drawLine(skinColor, rightShoulder, rightHand, strokeWidth = strokeW * 1.4f, cap = StrokeCap.Round)
            drawCircle(outline, radius = strokeW * 1.05f, center = leftHand)
            drawCircle(headbandColor, radius = strokeW * 0.78f, center = leftHand)
            drawCircle(outline, radius = strokeW * 1.05f, center = rightHand)
            drawCircle(headbandColor, radius = strokeW * 0.78f, center = rightHand)
        }

        // Celana pendek atletik
        drawRoundRect(
            color = shortsColor,
            topLeft = Offset(cx - w * 0.125f, hipY - h * 0.04f),
            size = Size(w * 0.25f, h * 0.085f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(cx - w * 0.125f, hipY - h * 0.04f),
            size = Size(w * 0.25f, h * 0.085f),
            cornerRadius = CornerRadius(4f, 4f),
            style = boldStroke
        )

        // Kaos / Singlet balap
        drawRoundRect(
            color = jerseyColor,
            topLeft = Offset(cx - w * 0.135f, shoulderY - h * 0.02f),
            size = Size(w * 0.27f, h * 0.155f),
            cornerRadius = CornerRadius(5f, 5f)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(cx - w * 0.135f, shoulderY - h * 0.02f),
            size = Size(w * 0.27f, h * 0.155f),
            cornerRadius = CornerRadius(5f, 5f),
            style = boldStroke
        )

        // Pita medali di dada untuk #1/#2/#3
        val medalColor = when (rank) {
            1 -> Color(0xFFFFD54F)
            2 -> Color(0xFFE2E8F0)
            else -> Color(0xFFE09F67)
        }
        drawLine(
            color = Color(0xFFD32F2F),
            start = Offset(cx - w * 0.055f, shoulderY - h * 0.01f),
            end = Offset(cx, shoulderY + h * 0.055f),
            strokeWidth = strokeW * 1.15f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFD32F2F),
            start = Offset(cx + w * 0.055f, shoulderY - h * 0.01f),
            end = Offset(cx, shoulderY + h * 0.055f),
            strokeWidth = strokeW * 1.15f,
            cap = StrokeCap.Round
        )
        drawCircle(outline, radius = strokeW * 1.6f, center = Offset(cx, shoulderY + h * 0.068f))
        drawCircle(medalColor, radius = strokeW * 1.25f, center = Offset(cx, shoulderY + h * 0.068f))

        // Kepala chibi menghadap depan dengan ekspresi penuh kemenangan
        val headCenter = Offset(cx, headCenterY)
        if (isPonytailStyle) {
            drawCircle(outline, radius = headRadius * 0.42f, center = Offset(cx - headRadius * 1.04f, headCenterY - headRadius * 0.28f))
            drawCircle(hairColor, radius = headRadius * 0.35f, center = Offset(cx - headRadius * 1.04f, headCenterY - headRadius * 0.28f))
        }
        drawCircle(skinColor, radius = headRadius, center = headCenter)
        drawCircle(outline, radius = headRadius, center = headCenter, style = boldStroke)

        // Rambut atas & bandana
        drawArc(
            color = hairColor,
            startAngle = 175f,
            sweepAngle = 190f,
            useCenter = true,
            topLeft = Offset(headCenter.x - headRadius * 1.03f, headCenter.y - headRadius * 1.07f),
            size = Size(headRadius * 2.06f, headRadius * 1.16f)
        )
        drawLine(
            color = outline,
            start = Offset(headCenter.x - headRadius * 0.94f, headCenter.y - headRadius * 0.28f),
            end = Offset(headCenter.x + headRadius * 0.94f, headCenter.y - headRadius * 0.28f),
            strokeWidth = strokeW * 2.1f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = headbandColor,
            start = Offset(headCenter.x - headRadius * 0.91f, headCenter.y - headRadius * 0.28f),
            end = Offset(headCenter.x + headRadius * 0.91f, headCenter.y - headRadius * 0.28f),
            strokeWidth = strokeW * 1.45f,
            cap = StrokeCap.Round
        )

        // Pipi merona gembira
        drawCircle(
            color = runnerCheekBlush.copy(alpha = 0.55f),
            radius = headRadius * 0.17f,
            center = Offset(cx - headRadius * 0.45f, headCenterY + headRadius * 0.22f)
        )
        drawCircle(
            color = runnerCheekBlush.copy(alpha = 0.55f),
            radius = headRadius * 0.17f,
            center = Offset(cx + headRadius * 0.45f, headCenterY + headRadius * 0.22f)
        )

        // Mata bahagia melengkung (^ ^) untuk pemenang!
        val eyeY = headCenterY + headRadius * 0.04f
        val eyeSpan = headRadius * 0.34f
        drawArc(
            color = outline,
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cx - eyeSpan - headRadius * 0.18f, eyeY - headRadius * 0.14f),
            size = Size(headRadius * 0.36f, headRadius * 0.24f),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round)
        )
        drawArc(
            color = outline,
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cx + eyeSpan - headRadius * 0.18f, eyeY - headRadius * 0.14f),
            size = Size(headRadius * 0.36f, headRadius * 0.24f),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round)
        )

        // Senyum lebar bersorak
        drawArc(
            color = Color(0xFFC62828),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(cx - headRadius * 0.28f, headCenterY + headRadius * 0.24f),
            size = Size(headRadius * 0.56f, headRadius * 0.36f)
        )
        drawArc(
            color = outline,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(cx - headRadius * 0.28f, headCenterY + headRadius * 0.24f),
            size = Size(headRadius * 0.56f, headRadius * 0.36f),
            style = scratch.outlineStrokeThin
        )

        // Mahkota mini di atas kepala jika Host atau Juara #1 (untuk #1 tepat di bawah piala yang terangkat)
        if (isHost) {
            val crownY = headCenterY - headRadius * 1.08f
            val crownPath = scratch.primaryPath.apply {
                reset()
                moveTo(cx - headRadius * 0.44f, crownY + headRadius * 0.14f)
                lineTo(cx - headRadius * 0.52f, crownY - headRadius * 0.24f)
                lineTo(cx - headRadius * 0.18f, crownY - headRadius * 0.02f)
                lineTo(cx, crownY - headRadius * 0.34f)
                lineTo(cx + headRadius * 0.18f, crownY - headRadius * 0.02f)
                lineTo(cx + headRadius * 0.52f, crownY - headRadius * 0.24f)
                lineTo(cx + headRadius * 0.44f, crownY + headRadius * 0.14f)
                close()
            }
            drawPath(crownPath, Color(0xFFFFD54F))
            drawPath(crownPath, outline, style = scratch.outlineStrokeThin)
        }

        // Piala Emas Berkilau di atas kepala Juara #1 + bintang-bintang kilau berkerlip!
        if (isChampion) {
            val trophyCy = headCenterY - headRadius * 1.92f
            val trophySize = (h * 0.22f).coerceIn(14f, 34f)
            drawGoldenTrophy(
                cx = cx,
                cy = trophyCy,
                sizePx = trophySize,
                clockSec = clockSec,
                outline = outline,
                scratch = scratch
            )
        }
    }
}

private fun DrawScope.drawGoldenTrophy(
    cx: Float,
    cy: Float,
    sizePx: Float,
    clockSec: Float,
    outline: Color,
    scratch: RunnerScratchPaths
) {
    val halfW = sizePx * 0.56f
    val halfH = sizePx * 0.52f
    val goldGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFFFF9C4),
            Color(0xFFFFD54F),
            Color(0xFFF59E0B),
            Color(0xFFD97706)
        ),
        startY = cy - halfH,
        endY = cy + halfH
    )

    // Gagang kiri & kanan piala
    drawArc(
        color = outline,
        startAngle = 90f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - halfW * 1.18f, cy - halfH * 0.72f),
        size = Size(halfW * 0.75f, halfH * 0.90f),
        style = Stroke(width = (sizePx * 0.16f).coerceAtLeast(2.4f), cap = StrokeCap.Round)
    )
    drawArc(
        color = Color(0xFFFFD54F),
        startAngle = 90f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - halfW * 1.18f, cy - halfH * 0.72f),
        size = Size(halfW * 0.75f, halfH * 0.90f),
        style = Stroke(width = (sizePx * 0.09f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
    )
    drawArc(
        color = outline,
        startAngle = -90f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx + halfW * 0.43f, cy - halfH * 0.72f),
        size = Size(halfW * 0.75f, halfH * 0.90f),
        style = Stroke(width = (sizePx * 0.16f).coerceAtLeast(2.4f), cap = StrokeCap.Round)
    )
    drawArc(
        color = Color(0xFFFFD54F),
        startAngle = -90f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx + halfW * 0.43f, cy - halfH * 0.72f),
        size = Size(halfW * 0.75f, halfH * 0.90f),
        style = Stroke(width = (sizePx * 0.09f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
    )

    // Mangkuk piala emas
    val cupPath = scratch.primaryPath.apply {
        reset()
        moveTo(cx - halfW * 0.76f, cy - halfH * 0.85f)
        lineTo(cx + halfW * 0.76f, cy - halfH * 0.85f)
        quadraticTo(cx + halfW * 0.68f, cy + halfH * 0.24f, cx + halfW * 0.20f, cy + halfH * 0.34f)
        lineTo(cx + halfW * 0.20f, cy + halfH * 0.68f)
        lineTo(cx + halfW * 0.56f, cy + halfH * 0.82f)
        lineTo(cx + halfW * 0.56f, cy + halfH * 1.02f)
        lineTo(cx - halfW * 0.56f, cy + halfH * 1.02f)
        lineTo(cx - halfW * 0.56f, cy + halfH * 0.82f)
        lineTo(cx - halfW * 0.20f, cy + halfH * 0.68f)
        lineTo(cx - halfW * 0.20f, cy + halfH * 0.34f)
        quadraticTo(cx - halfW * 0.68f, cy + halfH * 0.24f, cx - halfW * 0.76f, cy - halfH * 0.85f)
        close()
    }
    drawPath(cupPath, brush = goldGradient)
    drawPath(cupPath, color = outline, style = scratch.outlineStrokeThin)

    // Alas piala cokelat-emas gelap
    drawRoundRect(
        color = Color(0xFF5D4037),
        topLeft = Offset(cx - halfW * 0.56f, cy + halfH * 0.84f),
        size = Size(halfW * 1.12f, halfH * 0.24f),
        cornerRadius = CornerRadius(2.5f, 2.5f)
    )
    drawRoundRect(
        color = outline,
        topLeft = Offset(cx - halfW * 0.56f, cy + halfH * 0.84f),
        size = Size(halfW * 1.12f, halfH * 0.24f),
        cornerRadius = CornerRadius(2.5f, 2.5f),
        style = scratch.outlineStrokeThin
    )

    // Garis kilau putih di sisi piala
    val gleamAlpha = (0.55f + 0.45f * sin(clockSec * 5.8f)).coerceIn(0.25f, 1f)
    drawLine(
        color = Color.White.copy(alpha = gleamAlpha),
        start = Offset(cx - halfW * 0.36f, cy - halfH * 0.62f),
        end = Offset(cx - halfW * 0.22f, cy + halfH * 0.05f),
        strokeWidth = (sizePx * 0.10f).coerceAtLeast(1.6f),
        cap = StrokeCap.Round
    )

    // Kilauan bintang 4-sudut berkilau di sekitar piala
    for (s in 0..4) {
        val angle = clockSec * 1.8f + s * (2f * PI / 5f).toFloat()
        val pulse = 0.45f + 0.55f * abs(sin(clockSec * 5.2f + s * 1.3f))
        val orbitRx = sizePx * (0.85f + (s % 2) * 0.25f)
        val orbitRy = sizePx * (0.62f + (s % 2) * 0.16f)
        val sx = cx + cos(angle) * orbitRx
        val sy = cy - halfH * 0.18f + sin(angle) * orbitRy * 0.72f
        val starR = (sizePx * 0.22f * pulse).coerceAtLeast(2.2f)
        drawSparkleFourPoint(
            center = Offset(sx, sy),
            outerR = starR,
            color = if (s % 2 == 0) Color(0xFFFFF59D) else Color.White,
            alpha = (0.55f + 0.45f * pulse).coerceIn(0.3f, 1f),
            scratch = scratch
        )
    }
}

internal fun DrawScope.drawSparkleFourPoint(
    center: Offset,
    outerR: Float,
    color: Color,
    alpha: Float,
    scratch: RunnerScratchPaths
) {
    val innerR = outerR * 0.28f
    val path = scratch.secondaryPath
    path.reset()
    path.moveTo(center.x, center.y - outerR)
    path.lineTo(center.x + innerR, center.y - innerR)
    path.lineTo(center.x + outerR, center.y)
    path.lineTo(center.x + innerR, center.y + innerR)
    path.lineTo(center.x, center.y + outerR)
    path.lineTo(center.x - innerR, center.y + innerR)
    path.lineTo(center.x - outerR, center.y)
    path.lineTo(center.x - innerR, center.y - innerR)
    path.close()
    drawPath(path, color.copy(alpha = alpha))
}

internal fun DrawScope.drawTrackMysteryBox(
    cx: Float,
    cy: Float,
    boxSize: Float,
    animClockSec: Float,
    scratch: RunnerScratchPaths
) {
    val outline = runnerOutlineColor
    val bobY = sin(animClockSec * 4.8f + cx * 0.01f) * (boxSize * 0.10f)
    val pulse = 0.86f + 0.14f * sin(animClockSec * 6.2f)
    val half = boxSize * 0.50f
    val boxCy = cy - boxSize * 0.18f + bobY

    // Bayangan di lintasan tepat di bawah kotak melayang
    drawOval(
        color = Color.Black.copy(alpha = 0.26f),
        topLeft = Offset(cx - half * 0.86f, cy + boxSize * 0.28f),
        size = Size(boxSize * 0.86f, boxSize * 0.24f)
    )

    // Halo cahaya kuning-ungu berkedip di sekitar Mystery Box
    drawCircle(
        color = Color(0xFFFFD54F).copy(alpha = 0.28f * pulse),
        radius = boxSize * 0.72f,
        center = Offset(cx, boxCy)
    )

    val left = cx - half
    val top = boxCy - half
    val corner = CornerRadius(boxSize * 0.18f, boxSize * 0.18f)

    // Badan kotak gradien emas-oranye cerah + garis tepi tebal
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFF176), Color(0xFFFFB300), Color(0xFFE65100)),
            startY = top,
            endY = top + boxSize
        ),
        topLeft = Offset(left, top),
        size = Size(boxSize, boxSize),
        cornerRadius = corner
    )
    // Panel dalam ungu tua kontras supaya tanda "?" sangat menonjol
    val inset = boxSize * 0.14f
    drawRoundRect(
        color = Color(0xFF4A148C),
        topLeft = Offset(left + inset, top + inset),
        size = Size(boxSize - inset * 2f, boxSize - inset * 2f),
        cornerRadius = CornerRadius(boxSize * 0.12f, boxSize * 0.12f)
    )
    drawRoundRect(
        color = outline,
        topLeft = Offset(left, top),
        size = Size(boxSize, boxSize),
        cornerRadius = corner,
        style = scratch.outlineStrokeThin
    )

    // Paku sudut emas kecil
    val rivetR = (boxSize * 0.055f).coerceAtLeast(1.2f)
    val rOff = boxSize * 0.14f
    drawCircle(Color(0xFFFFF59D), radius = rivetR, center = Offset(left + rOff, top + rOff))
    drawCircle(Color(0xFFFFF59D), radius = rivetR, center = Offset(left + boxSize - rOff, top + rOff))
    drawCircle(Color(0xFFFFF59D), radius = rivetR, center = Offset(left + rOff, top + boxSize - rOff))
    drawCircle(Color(0xFFFFF59D), radius = rivetR, center = Offset(left + boxSize - rOff, top + boxSize - rOff))

    // Ikon tanda tanya (?) vektor tajam di tengah kotak
    val qStroke = (boxSize * 0.135f).coerceAtLeast(2.2f)
    val qW = boxSize * 0.34f
    val qH = boxSize * 0.28f
    val qTop = boxCy - boxSize * 0.24f
    drawArc(
        color = Color(0xFFFFF176),
        startAngle = 190f,
        sweepAngle = 225f,
        useCenter = false,
        topLeft = Offset(cx - qW * 0.5f, qTop),
        size = Size(qW, qH),
        style = Stroke(width = qStroke, cap = StrokeCap.Round)
    )
    drawLine(
        color = Color(0xFFFFF176),
        start = Offset(cx, qTop + qH * 0.85f),
        end = Offset(cx, boxCy + boxSize * 0.10f),
        strokeWidth = qStroke,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color(0xFFFFF176),
        radius = qStroke * 0.58f,
        center = Offset(cx, boxCy + boxSize * 0.26f)
    )
}

internal fun DrawScope.drawTrackBananaPeel(
    cx: Float,
    cy: Float,
    sizePx: Float,
    scratch: RunnerScratchPaths
) {
    val outline = runnerOutlineColor
    val halfW = sizePx * 0.55f
    val halfH = sizePx * 0.34f

    // Bayangan tipis di lintasan
    drawOval(
        color = Color.Black.copy(alpha = 0.24f),
        topLeft = Offset(cx - halfW * 0.92f, cy + halfH * 0.18f),
        size = Size(halfW * 1.84f, halfH * 0.95f)
    )

    // Kelopak kulit pisang menyebar (3 sisi) kuning cerah ber-outline hitam
    val peelPath = scratch.primaryPath.apply {
        reset()
        // Kelopak kiri melengkung
        moveTo(cx - halfW * 0.12f, cy - halfH * 0.42f)
        quadraticTo(cx - halfW * 0.92f, cy - halfH * 0.18f, cx - halfW * 0.95f, cy + halfH * 0.48f)
        quadraticTo(cx - halfW * 0.42f, cy + halfH * 0.22f, cx - halfW * 0.08f, cy + halfH * 0.16f)
        // Kelopak tengah menjuntai ke depan
        quadraticTo(cx + halfW * 0.04f, cy + halfH * 0.72f, cx + halfW * 0.22f, cy + halfH * 0.78f)
        quadraticTo(cx + halfW * 0.24f, cy + halfH * 0.34f, cx + halfW * 0.18f, cy + halfH * 0.14f)
        // Kelopak kanan melengkung
        quadraticTo(cx + halfW * 0.58f, cy + halfH * 0.26f, cx + halfW * 0.96f, cy + halfH * 0.46f)
        quadraticTo(cx + halfW * 0.88f, cy - halfH * 0.22f, cx + halfW * 0.14f, cy - halfH * 0.42f)
        close()
    }
    drawPath(peelPath, Color(0xFFFFEA00))
    drawPath(peelPath, outline, style = scratch.outlineStrokeThin)

    // Garis aksen kuning lebih gelap + tangkai cokelat kecil di puncak
    drawLine(
        color = Color(0xFFFBC02D),
        start = Offset(cx - halfW * 0.58f, cy + halfH * 0.24f),
        end = Offset(cx, cy - halfH * 0.22f),
        strokeWidth = (sizePx * 0.08f).coerceAtLeast(1.3f),
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color(0xFF5D4037),
        radius = (sizePx * 0.11f).coerceAtLeast(2.0f),
        center = Offset(cx, cy - halfH * 0.44f)
    )
}

internal fun DrawScope.drawTrackMudPuddle(
    cx: Float,
    cy: Float,
    sizePx: Float,
    animClockSec: Float,
    scratch: RunnerScratchPaths
) {
    val rx = sizePx * 0.62f
    val ry = sizePx * 0.26f

    // Genangan lumpur gelap dengan tepi lembut
    drawOval(
        color = Color(0xFF3E2723).copy(alpha = 0.88f),
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f)
    )
    drawOval(
        color = Color(0xFF5D4037).copy(alpha = 0.92f),
        topLeft = Offset(cx - rx * 0.82f, cy - ry * 0.72f),
        size = Size(rx * 1.64f, ry * 1.44f)
    )
    // Percikan lumpur kecil di pinggir genangan
    drawCircle(Color(0xFF4E342E), radius = sizePx * 0.09f, center = Offset(cx - rx * 1.04f, cy + ry * 0.25f))
    drawCircle(Color(0xFF4E342E), radius = sizePx * 0.075f, center = Offset(cx + rx * 1.02f, cy - ry * 0.22f))
    drawCircle(Color(0xFF6D4C41), radius = sizePx * 0.065f, center = Offset(cx + rx * 0.78f, cy + ry * 0.86f))

    // Kilau basah & gelembung lumpur kecil
    drawArc(
        color = Color(0xFFA1887F).copy(alpha = 0.55f),
        startAngle = 200f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(cx - rx * 0.58f, cy - ry * 0.55f),
        size = Size(rx * 0.95f, ry * 0.85f),
        style = Stroke(width = (sizePx * 0.07f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
    )
    val bubblePulse = ((animClockSec * 1.8f + cx * 0.03f) % 1f)
    val bubbleR = (sizePx * (0.045f + bubblePulse * 0.055f)).coerceAtLeast(1.2f)
    drawCircle(
        color = Color(0xFF8D6E63).copy(alpha = (1f - bubblePulse) * 0.85f),
        radius = bubbleR,
        center = Offset(cx + rx * 0.24f, cy - ry * 0.10f)
    )
}


