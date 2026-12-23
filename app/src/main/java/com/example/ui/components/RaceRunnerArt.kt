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
 * 2D cartoon chibi runner rendered on Compose Canvas matching the mockup style:
 * dark cartoon outlines, bobbing stride, headband/hair variations, white chest bib,
 * blazing fire aura when boosted, and tilted fall + dizzy stars when stunned.
 */
@Composable
internal fun RaceCartoonRunner(
    jerseyColor: Color,
    laneIndex: Int,
    phase: Float,
    isMoving: Boolean,
    isBoosted: Boolean,
    isStunned: Boolean,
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

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val outline = Color(0xFF221F1F)
        val strokeW = (h * 0.045f).coerceIn(1.5f, 3.2f)

        val bob = if (isMoving && !isStunned) -abs(sin(phase)) * (h * 0.08f) else 0f
        val swing = if (isMoving && !isStunned) sin(phase) else 0.15f

        val cx = w * 0.56f
        val baseFootY = h * 0.90f
        val hipY = h * 0.62f + bob
        val shoulderY = h * 0.43f + bob
        val headCenterY = h * 0.25f + bob
        val headRadius = h * 0.17f

        // Ground contact shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.26f),
            topLeft = Offset(cx - w * 0.24f, baseFootY - h * 0.04f),
            size = Size(w * 0.48f, h * 0.10f)
        )

        // Blazing fire aura + speed lines when BOOSTED
        if (isBoosted && !isStunned) {
            drawBoostFlameAura(
                cx = cx,
                cy = shoulderY + h * 0.06f,
                w = w,
                h = h,
                phase = phase
            )
        }

        val tiltAngle = when {
            isStunned -> -66f
            isBoosted -> 17f
            isMoving -> 9f
            else -> 0f
        }
        val pivot = if (isStunned) Offset(cx - w * 0.06f, hipY + h * 0.14f) else Offset(cx, hipY)

        rotate(degrees = tiltAngle, pivot = pivot) {
            // Back arm
            val backArmEnd = Offset(
                x = cx - swing * (w * 0.22f) - w * 0.06f,
                y = shoulderY + h * 0.13f - swing * (h * 0.05f)
            )
            drawLine(outline, Offset(cx - w * 0.04f, shoulderY), backArmEnd, strokeWidth = strokeW * 2.4f, cap = StrokeCap.Round)
            drawLine(skinColor, Offset(cx - w * 0.04f, shoulderY), backArmEnd, strokeWidth = strokeW * 1.4f, cap = StrokeCap.Round)

            // Back leg + shoe
            val backKnee = Offset(
                x = cx - swing * (w * 0.18f),
                y = hipY + h * 0.13f
            )
            val backFoot = Offset(
                x = backKnee.x - w * 0.09f - swing * (w * 0.08f),
                y = (backKnee.y + h * 0.14f).coerceAtMost(baseFootY)
            )
            drawRunnerLeg(outline, skinColor, Color.White, jerseyColor, Offset(cx - w * 0.04f, hipY), backKnee, backFoot, strokeW)

            // Front leg + shoe
            val frontKnee = Offset(
                x = cx + swing * (w * 0.20f),
                y = hipY + h * 0.12f
            )
            val frontFoot = Offset(
                x = frontKnee.x + w * 0.06f + swing * (w * 0.06f),
                y = (frontKnee.y + h * 0.14f).coerceAtMost(baseFootY)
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
                x = cx + swing * (w * 0.22f) + w * 0.09f,
                y = shoulderY + h * 0.10f + swing * (h * 0.04f)
            )
            drawLine(outline, Offset(cx + w * 0.05f, shoulderY), frontArmEnd, strokeWidth = strokeW * 2.5f, cap = StrokeCap.Round)
            drawLine(skinColor, Offset(cx + w * 0.05f, shoulderY), frontArmEnd, strokeWidth = strokeW * 1.45f, cap = StrokeCap.Round)

            // Head
            val headCenter = Offset(cx + w * 0.01f, headCenterY)
            // Hair back tuft
            drawCircle(
                color = hairColor,
                radius = headRadius * 1.06f,
                center = Offset(headCenter.x - headRadius * 0.24f, headCenter.y - headRadius * 0.18f)
            )
            // Face circle
            drawCircle(color = skinColor, radius = headRadius, center = headCenter)
            drawCircle(color = outline, radius = headRadius, center = headCenter, style = Stroke(width = strokeW * 0.85f))

            // Hair bangs
            drawArc(
                color = hairColor,
                startAngle = 175f,
                sweepAngle = 195f,
                useCenter = true,
                topLeft = Offset(headCenter.x - headRadius * 1.03f, headCenter.y - headRadius * 1.08f),
                size = Size(headRadius * 2.06f, headRadius * 1.25f)
            )

            // Optional sporty headband (like mockup)
            if (hasHeadband) {
                drawLine(
                    color = headbandColor,
                    start = Offset(headCenter.x - headRadius * 0.92f, headCenter.y - headRadius * 0.28f),
                    end = Offset(headCenter.x + headRadius * 0.92f, headCenter.y - headRadius * 0.34f),
                    strokeWidth = strokeW * 2.0f,
                    cap = StrokeCap.Round
                )
                // Trailing ribbon tails
                val wave = sin(phase * 1.4f) * (headRadius * 0.35f)
                val tailPath = Path().apply {
                    moveTo(headCenter.x - headRadius * 0.88f, headCenter.y - headRadius * 0.28f)
                    lineTo(headCenter.x - headRadius * 1.75f, headCenter.y - headRadius * 0.50f + wave)
                    lineTo(headCenter.x - headRadius * 1.62f, headCenter.y - headRadius * 0.10f + wave)
                    close()
                }
                drawPath(tailPath, headbandColor)
            }

            // Facial expressions (happy / boosted fierce / stunned dizzy)
            val eyeY = headCenter.y + headRadius * 0.08f
            val eyeX1 = headCenter.x + headRadius * 0.16f
            val eyeX2 = headCenter.x + headRadius * 0.56f
            if (isStunned) {
                // Squinting / > < dizzy eyes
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

            // Smile or open gasp mouth
            val mouthY = headCenter.y + headRadius * 0.45f
            if (isStunned) {
                drawCircle(
                    color = Color(0xFF9C2C2C),
                    radius = headRadius * 0.16f,
                    center = Offset(headCenter.x + headRadius * 0.36f, mouthY)
                )
            } else {
                drawArc(
                    color = if (isBoosted) Color(0xFF8B1E1E) else outline,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = isBoosted,
                    topLeft = Offset(headCenter.x + headRadius * 0.16f, mouthY - headRadius * 0.14f),
                    size = Size(headRadius * 0.42f, headRadius * 0.28f),
                    style = if (isBoosted) androidx.compose.ui.graphics.drawscope.Fill else Stroke(width = 1.5f)
                )
            }
        }

        // Orbiting yellow dizzy stars & white swirl lines above stunned runner
        if (isStunned) {
            val swirlCenter = Offset(cx - w * 0.18f, h * 0.28f)
            drawArc(
                color = Color.White.copy(alpha = 0.85f),
                startAngle = (phase * 57f) % 360f,
                sweepAngle = 220f,
                useCenter = false,
                topLeft = Offset(swirlCenter.x - 18f, swirlCenter.y - 7f),
                size = Size(36f, 14f),
                style = Stroke(width = 1.6f, cap = StrokeCap.Round)
            )
            for (s in 0..2) {
                val angle = phase * 1.4f + (s * (2f * PI / 3f)).toFloat()
                val sx = swirlCenter.x + cos(angle) * 18f
                val sy = swirlCenter.y + sin(angle) * 7f
                drawStarShape(Offset(sx, sy), outerR = 5.5f, innerR = 2.4f, color = Color(0xFFFFE042))
            }
        }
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
    // Running shoe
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
        quadraticTo(cx - w * 0.35f, cy - h * 0.16f, cx - w * 0.62f - flicker, cy + h * 0.04f)
        quadraticTo(cx - w * 0.36f, cy + h * 0.24f, cx - w * 0.56f + flicker, cy + h * 0.32f)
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
        quadraticTo(cx - w * 0.25f, cy - h * 0.06f, cx - w * 0.42f - flicker * 0.6f, cy + h * 0.06f)
        quadraticTo(cx - w * 0.22f, cy + h * 0.22f, cx + w * 0.06f, cy + h * 0.14f)
        close()
    }
    drawPath(
        path = innerPath,
        color = Color(0xFFFFF176).copy(alpha = 0.92f)
    )

    // Crisp horizontal speed lines
    drawLine(
        color = Color(0xFFFFF59D).copy(alpha = 0.85f),
        start = Offset(cx - w * 0.72f, cy - h * 0.18f),
        end = Offset(cx - w * 0.26f, cy - h * 0.18f),
        strokeWidth = 2.2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFFFFAB40).copy(alpha = 0.8f),
        start = Offset(cx - w * 0.66f, cy + h * 0.20f),
        end = Offset(cx - w * 0.20f, cy + h * 0.20f),
        strokeWidth = 2.0f,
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

/**
 * Cartoon white-and-red rocket with glowing flame & puffy grey smoke trail
 * used when a viewer sends the Rocket/Bomb gift.
 */
@Composable
internal fun RaceRocketProjectileView(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val outline = Color(0xFF2B2121)

        // Puffy smoke clouds trailing behind
        drawCircle(Color(0xFFDADADA).copy(alpha = 0.82f), radius = h * 0.26f, center = Offset(w * 0.12f, h * 0.62f))
        drawCircle(Color(0xFFECECEC).copy(alpha = 0.9f), radius = h * 0.30f, center = Offset(w * 0.24f, h * 0.56f))
        drawCircle(Color(0xFFF5F5F5).copy(alpha = 0.85f), radius = h * 0.22f, center = Offset(w * 0.34f, h * 0.52f))

        // Exhaust fire cone
        val firePath = Path().apply {
            moveTo(w * 0.52f, h * 0.36f)
            lineTo(w * 0.28f, h * 0.50f)
            lineTo(w * 0.52f, h * 0.64f)
            close()
        }
        drawPath(firePath, Color(0xFFFF7043))
        val innerFire = Path().apply {
            moveTo(w * 0.52f, h * 0.42f)
            lineTo(w * 0.38f, h * 0.50f)
            lineTo(w * 0.52f, h * 0.58f)
            close()
        }
        drawPath(innerFire, Color(0xFFFFEB3B))

        // Red tail fins
        val topFin = Path().apply {
            moveTo(w * 0.56f, h * 0.34f)
            lineTo(w * 0.46f, h * 0.16f)
            lineTo(w * 0.64f, h * 0.32f)
            close()
        }
        val botFin = Path().apply {
            moveTo(w * 0.56f, h * 0.66f)
            lineTo(w * 0.46f, h * 0.84f)
            lineTo(w * 0.64f, h * 0.68f)
            close()
        }
        drawPath(topFin, Color(0xFFE53935))
        drawPath(topFin, outline, style = Stroke(1.3f, join = StrokeJoin.Round))
        drawPath(botFin, Color(0xFFE53935))
        drawPath(botFin, outline, style = Stroke(1.3f, join = StrokeJoin.Round))

        // White rocket body
        drawRoundRect(
            color = Color(0xFFFDFDFD),
            topLeft = Offset(w * 0.50f, h * 0.30f),
            size = Size(w * 0.34f, h * 0.40f),
            cornerRadius = CornerRadius(h * 0.18f, h * 0.18f)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(w * 0.50f, h * 0.30f),
            size = Size(w * 0.34f, h * 0.40f),
            cornerRadius = CornerRadius(h * 0.18f, h * 0.18f),
            style = Stroke(1.5f)
        )

        // Red nose cone
        val nose = Path().apply {
            moveTo(w * 0.78f, h * 0.30f)
            quadraticTo(w * 0.99f, h * 0.50f, w * 0.78f, h * 0.70f)
            close()
        }
        drawPath(nose, Color(0xFFE53935))
        drawPath(nose, outline, style = Stroke(1.5f, join = StrokeJoin.Round))

        // Porthole window
        drawCircle(Color(0xFF4FC3F7), radius = h * 0.10f, center = Offset(w * 0.67f, h * 0.50f))
        drawCircle(outline, radius = h * 0.10f, center = Offset(w * 0.67f, h * 0.50f), style = Stroke(1.3f))
    }
}
