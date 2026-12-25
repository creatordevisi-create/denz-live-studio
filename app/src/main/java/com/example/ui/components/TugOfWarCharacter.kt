package com.example.ui.components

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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.game.TugPlayer
import com.example.game.TugTeam
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val InkOutline = Color(0xFF1A1E26)
private val RedNeonGlow = Color(0xFFFF3D57)
private val BlueNeonGlow = Color(0xFF38BDF8)
private val CrownGoldBright = Color(0xFFFFF176)
private val CrownGoldMid = Color(0xFFFFD54F)
private val CrownGoldDeep = Color(0xFFF59E0B)

/**
 * Koordinat ternormalisasi di dalam drawable PNG kotak 1:1 (`body_merah` & `body_biru`).
 * Memastikan tali sambungan, kepala avatar, bayangan sepatu, dan debu menempel presisi.
 */
const val TUG_SPRITE_ROPE_Y_FRACTION = 0.506f
const val TUG_SPRITE_FEET_BOTTOM_FRACTION = 0.926f
const val TUG_SPRITE_ROPE_THICKNESS_FRACTION = 0.032f
const val TUG_SPRITE_HAND_X_RED = 0.575f
const val TUG_SPRITE_HAND_X_BLUE = 0.425f

private const val NECK_CENTER_X_RED = 0.326f
private const val NECK_CENTER_X_BLUE = 0.674f
private const val HEAD_BOTTOM_Y_FRACTION = 0.398f

@Composable
fun TugOfWarAvatarNode(
    player: TugPlayer,
    slotIndex: Int,
    nowMs: Long,
    isThreatenedLosingSide: Boolean,
    isMatchRunning: Boolean,
    spriteSize: Dp,
    modifier: Modifier = Modifier
) {
    val isRed = player.team == TugTeam.RED
    val isHost = player.isHost
    val density = LocalDensity.current
    val spriteSizePx = with(density) { spriteSize.toPx() }

    val teamGlowColor = when {
        isHost -> CrownGoldMid
        isRed -> RedNeonGlow
        else -> BlueNeonGlow
    }

    val isRecentlyPulled = (nowMs - player.lastPullTimeMs) in 0L..900L
    val hasDust = (nowMs - player.recentDustTriggerMs) in 0L..1050L || isMatchRunning
    val hasGiftFlash = (nowMs - player.recentGiftFlashMs) in 0L..1400L

    val infiniteTransition = rememberInfiniteTransition(label = "chibi_sprite_${player.userKey}")
    val pullCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isMatchRunning) 620 else 1550,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "pull_cycle"
    )
    val urgentTremor by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 75, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "urgent_tremor"
    )

    val phaseOffset = slotIndex * 0.22f
    val wave = sin((pullCycle + phaseOffset) * 2f * PI.toFloat())
    val swayOffsetX by animateFloatAsState(
        targetValue = (if (isMatchRunning) wave * 3.0f else wave * 0.7f) +
            if (isRecentlyPulled) (if (isRed) -4.2f else 4.2f) else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 340f),
        label = "sway_x"
    )
    val swingAngleDeg by animateFloatAsState(
        targetValue = (if (isMatchRunning) wave * 1.9f else wave * 0.5f) +
            if (isRecentlyPulled) (if (isRed) -2.8f else 2.8f) else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
        label = "swing_deg"
    )
    val stompOffsetY = if (isRecentlyPulled) {
        sin((nowMs % 280L) / 280f * PI.toFloat()) * -3.0f
    } else if (isMatchRunning) {
        wave * 1.1f
    } else {
        0f
    }
    val tremorX = if (isThreatenedLosingSide) urgentTremor * 2.8f else 0f

    val cleanNick = player.username.trim().removePrefix("@").ifBlank { "Penonton" }
    val initialChar = cleanNick.firstOrNull()?.uppercaseChar()
    val context = LocalContext.current

    val headDiameter: Dp = spriteSize * (if (isHost) 0.345f else 0.305f)
    val haloSize: Dp = headDiameter + 6.dp
    val neckXFraction = if (isRed) NECK_CENTER_X_RED else NECK_CENTER_X_BLUE
    val headCenterXPx = spriteSizePx * neckXFraction
    val headBottomYPx = spriteSizePx * HEAD_BOTTOM_Y_FRACTION
    val haloSizePx = with(density) { haloSize.toPx() }
    val haloLeftPx = (headCenterXPx - haloSizePx * 0.5f).roundToInt()
    val haloTopPx = (headBottomYPx - haloSizePx).roundToInt()

    Box(
        modifier = modifier.size(spriteSize)
    ) {
        // 1. Bayangan oval hitam transparan di bawah sepatu + kepulan debu tarikan (diam menapak di rumput/tanah)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val shadowCenterX = w * (if (isRed) 0.465f else 0.535f)
            val shadowY = h * TUG_SPRITE_FEET_BOTTOM_FRACTION
            val shadowW = w * 0.54f
            val shadowH = h * 0.064f

            drawOval(
                color = Color.Black.copy(alpha = 0.36f),
                topLeft = Offset(shadowCenterX - shadowW * 0.5f, shadowY - shadowH * 0.45f),
                size = Size(shadowW, shadowH)
            )
            drawOval(
                color = Color.Black.copy(alpha = 0.16f),
                topLeft = Offset(shadowCenterX - shadowW * 0.60f, shadowY - shadowH * 0.58f),
                size = Size(shadowW * 1.2f, shadowH * 1.26f)
            )

            // Kepulan debu dan partikel kecil saat menarik tali
            if (hasDust) {
                val dustAlpha = if (isRecentlyPulled) 0.85f else 0.46f
                val backFootX = w * (if (isRed) 0.22f else 0.78f)
                val frontFootX = w * (if (isRed) 0.68f else 0.32f)
                val dir = if (isRed) -1f else 1f
                drawDustPuff(
                    center = Offset(backFootX + dir * w * 0.04f, shadowY - h * 0.025f),
                    radius = w * 0.056f,
                    alpha = dustAlpha
                )
                drawDustPuff(
                    center = Offset(frontFootX + dir * w * 0.03f, shadowY - h * 0.014f),
                    radius = w * 0.042f,
                    alpha = dustAlpha * 0.78f
                )
                if (isRecentlyPulled) {
                    val burstProgress = ((nowMs - player.recentDustTriggerMs).coerceAtLeast(0L) / 900f).coerceIn(0f, 1f)
                    val pAlpha = (1f - burstProgress) * 0.85f
                    drawCircle(
                        color = Color(0xFFFFF8E1).copy(alpha = pAlpha),
                        radius = w * 0.018f,
                        center = Offset(backFootX + dir * w * (0.08f + burstProgress * 0.08f), shadowY - h * (0.06f + burstProgress * 0.05f))
                    )
                    drawCircle(
                        color = Color(0xFFD7CCC8).copy(alpha = pAlpha),
                        radius = w * 0.015f,
                        center = Offset(frontFootX + dir * w * (0.06f + burstProgress * 0.06f), shadowY - h * (0.04f + burstProgress * 0.04f))
                    )
                }
            }
        }

        // 2. Tubuh Drawable PNG + Kepala Bulat Coil + Aura & Mahkota Host (berayun halus saat menarik)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = swayOffsetX + tremorX
                    translationY = stompOffsetY
                    rotationZ = swingAngleDeg
                    transformOrigin = TransformOrigin(0.5f, 0.90f)
                }
        ) {
            // Aura cahaya & sinar komik khusus HOST atau saat menerima gift besar
            if (isHost || hasGiftFlash) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val haloCenter = Offset(headCenterXPx, headBottomYPx - haloSizePx * 0.5f)
                    val haloR = size.width * 0.30f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CrownGoldBright.copy(alpha = if (hasGiftFlash) 0.72f else 0.50f),
                                CrownGoldDeep.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            center = haloCenter,
                            radius = haloR
                        ),
                        radius = haloR,
                        center = haloCenter
                    )
                    if (isHost) {
                        val rayAngles = listOf(-42f, -15f, 18f, 44f, 138f, 168f, 198f)
                        val rInner = size.width * 0.19f
                        val rOuter = size.width * 0.26f
                        rayAngles.forEach { deg ->
                            val rad = deg * PI.toFloat() / 180f
                            drawLine(
                                color = CrownGoldBright.copy(alpha = 0.92f),
                                start = Offset(haloCenter.x + cos(rad) * rInner, haloCenter.y + sin(rad) * rInner),
                                end = Offset(haloCenter.x + cos(rad) * rOuter, haloCenter.y + sin(rad) * rOuter),
                                strokeWidth = 2.5f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            // Sprite tubuh PNG asli dari drawable
            Image(
                painter = painterResource(id = if (isRed) R.drawable.body_merah else R.drawable.body_biru),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )

            // Kepala Avatar Bulat menempel tepat di atas kerah leher jersey
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset { IntOffset(haloLeftPx, haloTopPx) }
                    .size(haloSize)
            ) {
                // Halo pendar cahaya tim (Merah / Biru / Emas Host)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    teamGlowColor.copy(alpha = 0.88f),
                                    teamGlowColor.copy(alpha = 0.26f),
                                    Color.Transparent
                                )
                            )
                        )
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(headDiameter)
                            .clip(CircleShape)
                            .background(if (isRed) Color(0xFF450A0A) else Color(0xFF0C234B))
                            .border(
                                width = if (isHost) 2.2.dp else 2.dp,
                                color = if (isHost) CrownGoldBright else Color.White,
                                shape = CircleShape
                            )
                            .padding(1.6.dp)
                            .border(
                                width = 1.8.dp,
                                color = teamGlowColor,
                                shape = CircleShape
                            )
                    ) {
                        if (initialChar != null && initialChar.isLetterOrDigit()) {
                            Text(
                                text = initialChar.toString(),
                                fontSize = if (isHost) 13.sp else 11.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (player.avatarUrl.isNotBlank()) {
                            val req = remember(player.avatarUrl, context) {
                                buildAvatarImageRequest(
                                    context = context,
                                    avatarUrl = player.avatarUrl,
                                    sizePx = 112,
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
                }

                // Tetes keringat kerja keras saat menarik aktif
                if (isMatchRunning || isRecentlyPulled) {
                    Canvas(
                        modifier = Modifier
                            .size(10.dp)
                            .align(if (isRed) Alignment.TopStart else Alignment.TopEnd)
                            .offset(x = if (isRed) (-1).dp else 1.dp, y = 4.dp)
                    ) {
                        val drop = Path().apply {
                            moveTo(size.width * 0.5f, 0f)
                            quadraticBezierTo(size.width, size.height * 0.65f, size.width * 0.5f, size.height)
                            quadraticBezierTo(0f, size.height * 0.65f, size.width * 0.5f, 0f)
                            close()
                        }
                        drawPath(path = drop, color = Color(0xFF81D4FA))
                        drawPath(path = drop, color = InkOutline, style = Stroke(width = 1.1f))
                    }
                }

                // Mahkota emas berkilau kecil di atas lingkaran kepala HOST
                if (isHost) {
                    Canvas(
                        modifier = Modifier
                            .size(width = 23.dp, height = 15.dp)
                            .align(Alignment.TopCenter)
                            .offset(x = (-2).dp, y = (-10).dp)
                            .graphicsLayer { rotationZ = -9f }
                    ) {
                        val cw = size.width
                        val ch = size.height
                        val crown = Path().apply {
                            moveTo(cw * 0.10f, ch * 0.92f)
                            lineTo(cw * 0.03f, ch * 0.25f)
                            lineTo(cw * 0.30f, ch * 0.58f)
                            lineTo(cw * 0.50f, ch * 0.06f)
                            lineTo(cw * 0.70f, ch * 0.58f)
                            lineTo(cw * 0.97f, ch * 0.25f)
                            lineTo(cw * 0.90f, ch * 0.92f)
                            close()
                        }
                        drawPath(
                            path = crown,
                            brush = Brush.verticalGradient(listOf(CrownGoldBright, CrownGoldMid, CrownGoldDeep))
                        )
                        drawPath(
                            path = crown,
                            color = InkOutline,
                            style = Stroke(width = 1.8f, join = StrokeJoin.Round)
                        )
                        drawCircle(color = RedNeonGlow, radius = 1.8f, center = Offset(cw * 0.50f, ch * 0.64f))
                        drawCircle(color = BlueNeonGlow, radius = 1.3f, center = Offset(cw * 0.26f, ch * 0.70f))
                        drawCircle(color = BlueNeonGlow, radius = 1.3f, center = Offset(cw * 0.74f, ch * 0.70f))
                    }
                }
            }
        }

        // 3. Badge "HOST" (khusus Host) + Label "@nickname" di kotak semi-transparan di bawah bayangan sepatu
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.5.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset {
                    IntOffset(
                        x = (swayOffsetX + tremorX).roundToInt(),
                        y = (spriteSizePx * (TUG_SPRITE_FEET_BOTTOM_FRACTION + 0.025f)).roundToInt()
                    )
                }
        ) {
            if (isHost) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = CrownGoldDeep,
                    border = BorderStroke(1.dp, InkOutline),
                    shadowElevation = 2.dp
                ) {
                    Text(
                        text = stringResource(R.string.tug_host_badge),
                        fontSize = 6.6.sp,
                        lineHeight = 8.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp,
                        color = Color(0xFF1F1600),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 0.6.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xCC111827),
                border = BorderStroke(
                    width = if (isHost) 1.1.dp else 0.85.dp,
                    color = if (isHost) CrownGoldMid else teamGlowColor.copy(alpha = 0.82f)
                )
            ) {
                Text(
                    text = "@$cleanNick",
                    fontSize = if (isHost) 7.5.sp else 7.0.sp,
                    lineHeight = 8.8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isHost) CrownGoldBright else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 68.dp)
                        .padding(horizontal = 5.dp, vertical = 1.2.dp)
                )
            }
        }
    }
}

private fun DrawScope.drawDustPuff(
    center: Offset,
    radius: Float,
    alpha: Float
) {
    val cloudColor = Color(0xFFF5EFE6).copy(alpha = alpha)
    val rimColor = Color(0xFFD7CCC8).copy(alpha = alpha * 0.9f)
    drawCircle(color = rimColor, radius = radius * 1.06f, center = center)
    drawCircle(color = cloudColor, radius = radius * 0.92f, center = center)
    drawCircle(
        color = cloudColor,
        radius = radius * 0.72f,
        center = Offset(center.x - radius * 0.65f, center.y + radius * 0.16f)
    )
    drawCircle(
        color = cloudColor,
        radius = radius * 0.64f,
        center = Offset(center.x + radius * 0.62f, center.y + radius * 0.20f)
    )
}
