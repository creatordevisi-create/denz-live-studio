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
@Composable
internal fun RaceCartoonRunner(
    jerseyColor: Color,
    laneIndex: Int,
    phase: Float,
    isMoving: Boolean,
    isBoosted: Boolean,
    isStunned: Boolean,
    strideIntensity: Float = if (isBoosted) 1.35f else if (isMoving) 0.85f else 0f,
    modifier: Modifier = Modifier
) {
    val skinTones = listOf(
        Color(0xFFF6C6A2),
        Color(0xFFD69F77),
        Color(0xFFFFD8BD),
        Color(0xFFC58C63),
        Color(0xFFF1B891),
        Color(0xFFE5AD82)
    )
    val hairColors = listOf(
        Color(0xFF3E2723),
        Color(0xFF1F1B1A),
        Color(0xFF5D4037),
        Color(0xFF2B2118),
        Color(0xFF4E342E),
        Color(0xFF261C15)
    )
    val skinColor = skinTones[laneIndex % skinTones.size]
    val hairColor = hairColors[laneIndex % hairColors.size]
    val hasHeadband = laneIndex % 2 == 0
    val headbandColor = if (isBoosted) Color(0xFFFF3B30) else jerseyColor

    // Jam animasi lokal 60fps khusus saat pelari bergerak, boost, jogging, atau stun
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
        val w = size.width
        val h = size.height
        val outline = Color(0xFF221F1F)
        val strokeW = (h * 0.046f).coerceIn(1.5f, 3.2f)

        val effectivePhase = localStridePhase
        val activePower = when {
            isStunned -> 0f
            isBoosted -> 1.25f
            isMoving -> strideIntensity.coerceIn(0.28f, 1.15f)
            else -> 0f
        }
        val amp = activePower.coerceIn(0f, 1.15f)
        val isVisiblyRunning = activePower > 0.05f

        val bob = if (isVisiblyRunning) -abs(sin(effectivePhase)) * (h * 0.115f * amp) else 0f
        val swing = if (isVisiblyRunning) sin(effectivePhase) * amp.coerceAtLeast(0.45f) else 0.08f

        val cx = w * 0.58f
        val baseFootY = h * 0.90f
        val hipY = h * 0.61f + bob
        val shoulderY = h * 0.42f + bob
        val headCenterY = h * 0.24f + bob
        val headRadius = h * 0.17f

        // Ground contact shadow (shrinks slightly when airborne during bobbing)
        val shadowScale = (1f + bob / (h * 0.5f)).coerceIn(0.68f, 1f)
        drawOval(
            color = Color.Black.copy(alpha = 0.28f * shadowScale),
            topLeft = Offset(cx - w * 0.25f * shadowScale, baseFootY - h * 0.04f),
            size = Size(w * 0.50f * shadowScale, h * 0.10f)
        )

        // Dust puffs & crisp speed lines behind regular sprinting/jogging runners
        if (isVisiblyRunning && !isBoosted) {
            drawRunningDustAndSpeedLines(
                cx = cx,
                baseFootY = baseFootY,
                shoulderY = shoulderY,
                w = w,
                h = h,
                phase = effectivePhase,
                intensity = activePower
            )
        }

        // Blazing fire aura + speed lines when BOOSTED
        if (isBoosted && !isStunned) {
            drawBoostFlameAura(
                cx = cx,
                cy = shoulderY + h * 0.06f,
                w = w,
                h = h,
                phase = effectivePhase
            )
        }

        val stunnedShakeX = if (isStunned) sin(effectivePhase * 4.5f) * (w * 0.045f) else 0f
        val tiltAngle = when {
            isStunned -> -72f + sin(effectivePhase * 2.4f) * 6f
            isBoosted -> 19f
            activePower >= 0.45f -> 12f + (activePower * 3f)
            isVisiblyRunning -> 5f
            else -> 0f
        }
        val pivot = if (isStunned) Offset(cx - w * 0.06f + stunnedShakeX, hipY + h * 0.14f) else Offset(cx, hipY)

        rotate(degrees = tiltAngle, pivot = pivot) {
            // Back arm (punchy opposite swing)
            val backArmEnd = Offset(
                x = cx - swing * (w * 0.26f) - w * 0.04f,
                y = shoulderY + h * 0.11f - abs(swing) * (h * 0.06f)
            )
            drawLine(outline, Offset(cx - w * 0.04f, shoulderY), backArmEnd, strokeWidth = strokeW * 2.4f, cap = StrokeCap.Round)
            drawLine(skinColor, Offset(cx - w * 0.04f, shoulderY), backArmEnd, strokeWidth = strokeW * 1.4f, cap = StrokeCap.Round)

            // Back leg + shoe (higher knee lift)
            val backKnee = Offset(
                x = cx - swing * (w * 0.24f),
                y = hipY + h * 0.12f - (if (swing < 0) -swing * h * 0.08f else 0f)
            )
            val backFoot = Offset(
                x = backKnee.x - w * 0.07f - swing * (w * 0.12f),
                y = (backKnee.y + h * 0.14f - (if (swing > 0) swing * h * 0.06f else 0f)).coerceAtMost(baseFootY)
            )
            drawRunnerLeg(outline, skinColor, Color.White, jerseyColor, Offset(cx - w * 0.04f, hipY), backKnee, backFoot, strokeW)

            // Front leg + shoe
            val frontKnee = Offset(
                x = cx + swing * (w * 0.26f),
                y = hipY + h * 0.12f - (if (swing > 0) swing * h * 0.08f else 0f)
            )
            val frontFoot = Offset(
                x = frontKnee.x + w * 0.05f + swing * (w * 0.11f),
                y = (frontKnee.y + h * 0.14f - (if (swing < 0) -swing * h * 0.06f else 0f)).coerceAtMost(baseFootY)
            )
            drawRunnerLeg(outline, skinColor, Color(0xFFFFD54F), jerseyColor, Offset(cx + w * 0.04f, hipY), frontKnee, frontFoot, strokeW)

            // Shorts
            drawRoundRect(
                color = jerseyColor.copy(red = (jerseyColor.red * 0.72f), green = (jerseyColor.green * 0.72f), blue = (jerseyColor.blue * 0.78f)),
                topLeft = Offset(cx - w * 0.13f, hipY - h * 0.06f),
                size = Size(w * 0.26f, h * 0.12f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = outline,
                topLeft = Offset(cx - w * 0.13f, hipY - h * 0.06f),
                size = Size(w * 0.26f, h * 0.12f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = strokeW * 0.7f)
            )

            // Jersey torso
            drawRoundRect(
                color = jerseyColor,
                topLeft = Offset(cx - w * 0.14f, shoulderY - h * 0.03f),
                size = Size(w * 0.28f, h * 0.22f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = outline,
                topLeft = Offset(cx - w * 0.14f, shoulderY - h * 0.03f),
                size = Size(w * 0.28f, h * 0.22f),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = strokeW * 0.8f)
            )

            // White chest bib
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(cx - w * 0.07f, shoulderY + h * 0.03f),
                size = Size(w * 0.14f, h * 0.10f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = outline.copy(alpha = 0.6f),
                topLeft = Offset(cx - w * 0.07f, shoulderY + h * 0.03f),
                size = Size(w * 0.14f, h * 0.10f),
                cornerRadius = CornerRadius(2f, 2f),
                style = Stroke(width = 1f)
            )

            // Front arm
            val frontArmEnd = Offset(
                x = cx + swing * (w * 0.26f) + w * 0.07f,
                y = shoulderY + h * 0.10f - abs(swing) * (h * 0.05f)
            )
            drawLine(outline, Offset(cx + w * 0.05f, shoulderY), frontArmEnd, strokeWidth = strokeW * 2.5f, cap = StrokeCap.Round)
            drawLine(skinColor, Offset(cx + w * 0.05f, shoulderY), frontArmEnd, strokeWidth = strokeW * 1.45f, cap = StrokeCap.Round)

            // Head
            val headCenter = Offset(cx + w * 0.01f, headCenterY)
            drawCircle(
                color = hairColor,
                radius = headRadius * 1.06f,
                center = Offset(headCenter.x - headRadius * 0.24f, headCenter.y - headRadius * 0.18f)
            )
            drawCircle(color = skinColor, radius = headRadius, center = headCenter)
            drawCircle(color = outline, radius = headRadius, center = headCenter, style = Stroke(width = strokeW * 0.85f))

            drawArc(
                color = hairColor,
                startAngle = 175f,
                sweepAngle = 195f,
                useCenter = true,
                topLeft = Offset(headCenter.x - headRadius * 1.03f, headCenter.y - headRadius * 1.08f),
                size = Size(headRadius * 2.06f, headRadius * 1.25f)
            )

            if (hasHeadband) {
                drawLine(
                    color = headbandColor,
                    start = Offset(headCenter.x - headRadius * 0.92f, headCenter.y - headRadius * 0.28f),
                    end = Offset(headCenter.x + headRadius * 0.92f, headCenter.y - headRadius * 0.34f),
                    strokeWidth = strokeW * 2.0f,
                    cap = StrokeCap.Round
                )
                val wave = if (isVisiblyRunning) sin(effectivePhase * 1.8f) * (headRadius * 0.55f) else 0f
                val tailPath = Path().apply {
                    moveTo(headCenter.x - headRadius * 0.88f, headCenter.y - headRadius * 0.28f)
                    lineTo(headCenter.x - headRadius * (if (isVisiblyRunning) 2.05f else 1.55f), headCenter.y - headRadius * 0.52f + wave)
                    lineTo(headCenter.x - headRadius * (if (isVisiblyRunning) 1.85f else 1.45f), headCenter.y - headRadius * 0.08f + wave)
                    close()
                }
                drawPath(tailPath, headbandColor)
            }

            // Facial expressions
            val eyeY = headCenter.y + headRadius * 0.08f
            val eyeX1 = headCenter.x + headRadius * 0.16f
            val eyeX2 = headCenter.x + headRadius * 0.56f
            if (isStunned) {
                val es = headRadius * 0.16f
                drawLine(outline, Offset(eyeX1 - es, eyeY - es), Offset(eyeX1 + es, eyeY + es), strokeWidth = 1.6f, cap = StrokeCap.Round)
                drawLine(outline, Offset(eyeX1 - es, eyeY + es), Offset(eyeX1 + es, eyeY - es), strokeWidth = 1.6f, cap = StrokeCap.Round)
                drawLine(outline, Offset(eyeX2 - es, eyeY - es), Offset(eyeX2 + es, eyeY + es), strokeWidth = 1.6f, cap = StrokeCap.Round)
                drawLine(outline, Offset(eyeX2 - es, eyeY + es), Offset(eyeX2 + es, eyeY - es), strokeWidth = 1.6f, cap = StrokeCap.Round)
            } else {
                drawCircle(outline, radius = headRadius * 0.13f, center = Offset(eyeX1, eyeY))
                drawCircle(outline, radius = headRadius * 0.13f, center = Offset(eyeX2, eyeY))
                drawCircle(Color.White, radius = headRadius * 0.05f, center = Offset(eyeX1 + 1f, eyeY - 1f))
                drawCircle(Color.White, radius = headRadius * 0.05f, center = Offset(eyeX2 + 1f, eyeY - 1f))
            }

            val mouthY = headCenter.y + headRadius * 0.45f
            if (isStunned) {
                drawCircle(
                    color = Color(0xFF9C2C2C),
                    radius = headRadius * 0.16f,
                    center = Offset(headCenter.x + headRadius * 0.36f, mouthY)
                )
            } else {
                val excitedMouth = isBoosted || activePower >= 0.65f
                drawArc(
                    color = if (isBoosted) Color(0xFF8B1E1E) else outline,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = excitedMouth,
                    topLeft = Offset(headCenter.x + headRadius * 0.16f, mouthY - headRadius * 0.14f),
                    size = Size(headRadius * 0.42f, headRadius * 0.28f),
                    style = if (excitedMouth) androidx.compose.ui.graphics.drawscope.Fill else Stroke(width = 1.5f)
                )
            }
        }

        // Bright orbiting dizzy stars above knocked-down stunned runner
        if (isStunned) {
            val swirlCenter = Offset(cx - w * 0.16f + stunnedShakeX, h * 0.24f)
            drawArc(
                color = Color(0xFFFFF59D).copy(alpha = 0.92f),
                startAngle = (effectivePhase * 72f) % 360f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = Offset(swirlCenter.x - 22f, swirlCenter.y - 8f),
                size = Size(44f, 16f),
                style = Stroke(width = 2.0f, cap = StrokeCap.Round)
            )
            for (s in 0..3) {
                val angle = effectivePhase * 1.9f + (s * (2f * PI / 4f)).toFloat()
                val sx = swirlCenter.x + cos(angle) * 22f
                val sy = swirlCenter.y + sin(angle) * 8.5f
                drawStarShape(
                    Offset(sx, sy),
                    outerR = if (s % 2 == 0) 6.5f else 5.2f,
                    innerR = if (s % 2 == 0) 2.8f else 2.2f,
                    color = if (s % 2 == 0) Color(0xFFFFE042) else Color.White
                )
            }
        }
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
    val norm = ((intensity - 0.15f) / 0.9f).coerceIn(0.2f, 1f)
    // Two alternating dust puffs kicking back behind shoes
    for (p in 0..1) {
        val cycle = ((phase / PI.toFloat()) + p * 0.5f) % 1f
        val alpha = ((1f - cycle) * 0.65f * norm).coerceIn(0f, 0.7f)
        val dx = cx - w * (0.18f + cycle * 0.42f)
        val dy = baseFootY - h * (0.04f + cycle * 0.12f)
        val radius = h * (0.05f + cycle * 0.06f) * norm
        drawCircle(
            color = Color(0xFFFFF3E0).copy(alpha = alpha),
            radius = radius,
            center = Offset(dx, dy)
        )
    }

    // Crisp horizontal speed lines when sprinting noticeably
    if (intensity >= 0.4f) {
        val lineAlpha = (norm * 0.72f).coerceIn(0.25f, 0.75f)
        val jitter = sin(phase * 2.2f) * (w * 0.05f)
        drawLine(
            color = Color.White.copy(alpha = lineAlpha),
            start = Offset(cx - w * 0.58f + jitter, shoulderY + h * 0.02f),
            end = Offset(cx - w * 0.28f + jitter, shoulderY + h * 0.02f),
            strokeWidth = 1.6f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFFFE082).copy(alpha = lineAlpha * 0.85f),
            start = Offset(cx - w * 0.52f - jitter, shoulderY + h * 0.20f),
            end = Offset(cx - w * 0.24f - jitter, shoulderY + h * 0.20f),
            strokeWidth = 1.4f,
            cap = StrokeCap.Round
        )
    }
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
    phase: Float
) {
    val flicker = sin(phase * 2.5f) * 4f
    val outerPath = Path().apply {
        moveTo(cx + w * 0.08f, cy - h * 0.34f)
        quadraticTo(cx - w * 0.35f, cy - h * 0.16f, cx - w * 0.68f - flicker, cy + h * 0.04f)
        quadraticTo(cx - w * 0.36f, cy + h * 0.24f, cx - w * 0.60f + flicker, cy + h * 0.32f)
        quadraticTo(cx - w * 0.10f, cy + h * 0.38f, cx + w * 0.14f, cy + h * 0.16f)
        close()
    }
    drawPath(
        path = outerPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0x00FF5722),
                Color(0xEEFF5722),
                Color(0xFFFFB300)
            )
        )
    )

    val innerPath = Path().apply {
        moveTo(cx + w * 0.02f, cy - h * 0.20f)
        quadraticTo(cx - w * 0.25f, cy - h * 0.06f, cx - w * 0.45f - flicker * 0.6f, cy + h * 0.06f)
        quadraticTo(cx - w * 0.22f, cy + h * 0.22f, cx + w * 0.06f, cy + h * 0.14f)
        close()
    }
    drawPath(
        path = innerPath,
        color = Color(0xFFFFF176).copy(alpha = 0.92f)
    )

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

private fun DrawScope.drawStarShape(
    center: Offset,
    outerR: Float,
    innerR: Float,
    color: Color
) {
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = (-PI / 2.0 + i * PI / 5.0).toFloat()
        val px = center.x + cos(angle) * r
        val py = center.y + sin(angle) * r
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path, color)
    drawPath(path, Color(0xFF8D5500), style = Stroke(width = 0.9f, join = StrokeJoin.Round))
}

@Composable
internal fun RaceRocketProjectileView(
    flightProgress: Float = 0.5f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val outline = Color(0xFF2B2121)
        val flicker = sin(flightProgress * 44f) * h * 0.08f

        // Billowing white smoke trail directly behind the tail
        drawCircle(Color.White.copy(alpha = 0.65f), radius = h * 0.26f, center = Offset(w * 0.08f, h * 0.52f + flicker * 0.3f))
        drawCircle(Color(0xFFEEEEEE).copy(alpha = 0.82f), radius = h * 0.30f, center = Offset(w * 0.19f, h * 0.50f - flicker * 0.25f))
        drawCircle(Color.White.copy(alpha = 0.90f), radius = h * 0.24f, center = Offset(w * 0.29f, h * 0.50f))

        // Roaring multi-layer flame exhaust (orange -> gold -> white-hot core)
        val outerFire = Path().apply {
            moveTo(w * 0.48f, h * 0.30f)
            lineTo(w * 0.14f - abs(flicker) * 0.7f, h * 0.50f + flicker * 0.6f)
            lineTo(w * 0.48f, h * 0.70f)
            close()
        }
        drawPath(
            path = outerFire,
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFFFF3D00), Color(0xFFFF9100), Color(0xFFFFEA00))
            )
        )
        val innerFire = Path().apply {
            moveTo(w * 0.48f, h * 0.38f)
            lineTo(w * 0.26f, h * 0.50f)
            lineTo(w * 0.48f, h * 0.62f)
            close()
        }
        drawPath(innerFire, Color(0xFFFFF59D))
        val coreFire = Path().apply {
            moveTo(w * 0.48f, h * 0.43f)
            lineTo(w * 0.35f, h * 0.50f)
            lineTo(w * 0.48f, h * 0.57f)
            close()
        }
        drawPath(coreFire, Color.White)

        // Tail fins
        val topFin = Path().apply {
            moveTo(w * 0.54f, h * 0.30f)
            lineTo(w * 0.42f, h * 0.08f)
            lineTo(w * 0.64f, h * 0.28f)
            close()
        }
        val botFin = Path().apply {
            moveTo(w * 0.54f, h * 0.70f)
            lineTo(w * 0.42f, h * 0.92f)
            lineTo(w * 0.64f, h * 0.72f)
            close()
        }
        drawPath(topFin, Color(0xFFD32F2F))
        drawPath(topFin, outline, style = Stroke(2.0f, join = StrokeJoin.Round))
        drawPath(botFin, Color(0xFFD32F2F))
        drawPath(botFin, outline, style = Stroke(2.0f, join = StrokeJoin.Round))

        // Big sleek rocket fuselage
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White, Color(0xFFE0E0E0))
            ),
            topLeft = Offset(w * 0.46f, h * 0.26f),
            size = Size(w * 0.36f, h * 0.48f),
            cornerRadius = CornerRadius(h * 0.22f, h * 0.22f)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(w * 0.46f, h * 0.26f),
            size = Size(w * 0.36f, h * 0.48f),
            cornerRadius = CornerRadius(h * 0.22f, h * 0.22f),
            style = Stroke(2.2f)
        )

        // Warning stripe
        drawRect(
            color = Color(0xFFFFB300),
            topLeft = Offset(w * 0.51f, h * 0.28f),
            size = Size(w * 0.06f, h * 0.44f)
        )

        // Sharp red warhead nose
        val nose = Path().apply {
            moveTo(w * 0.75f, h * 0.26f)
            quadraticTo(w * 0.99f, h * 0.50f, w * 0.75f, h * 0.74f)
            close()
        }
        drawPath(nose, Color(0xFFE53935))
        drawPath(nose, outline, style = Stroke(2.2f, join = StrokeJoin.Round))

        // Glowing cyan window + highlight
        drawCircle(Color(0xFF4FC3F7), radius = h * 0.11f, center = Offset(w * 0.66f, h * 0.50f))
        drawCircle(Color.White.copy(alpha = 0.8f), radius = h * 0.045f, center = Offset(w * 0.635f, h * 0.465f))
        drawCircle(outline, radius = h * 0.11f, center = Offset(w * 0.66f, h * 0.50f), style = Stroke(1.8f))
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
