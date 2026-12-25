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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.game.TugPlayer
import com.example.game.TugTeam
import kotlin.math.PI
import kotlin.math.sin

private val RedTeamPrimary = Color(0xFFFF3D57)
private val RedTeamDark = Color(0xFFB71C1C)
private val BlueTeamPrimary = Color(0xFF2979FF)
private val BlueTeamDark = Color(0xFF0D47A1)
private val CrownGold = Color(0xFFFFD54F)
private val CrownGoldDeep = Color(0xFFFFA000)

@Composable
fun TugOfWarAvatarNode(
    player: TugPlayer,
    slotIndex: Int,
    nowMs: Long,
    isThreatenedLosingSide: Boolean,
    isMatchRunning: Boolean,
    avatarHeadSize: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val isRed = player.team == TugTeam.RED
    val teamRingColor = if (isRed) RedTeamPrimary else BlueTeamPrimary
    val jerseyLight = if (isRed) Color(0xFFFF5252) else Color(0xFF448AFF)
    val jerseyDark = if (isRed) RedTeamDark else BlueTeamDark
    val stripeColor = if (isRed) Color(0xFFFFE082) else Color(0xFF80D8FF)

    val isRecentlyPulled = (nowMs - player.lastPullTimeMs) in 0L..900L
    val hasDust = (nowMs - player.recentDustTriggerMs) in 0L..850L
    val hasGiftFlash = (nowMs - player.recentGiftFlashMs) in 0L..1400L

    val infiniteTransition = rememberInfiniteTransition(label = "tug_avatar_${player.userKey}")
    val baseCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isMatchRunning) 680 else 1350,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "sway_cycle"
    )
    val urgentTremor by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 85, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "urgent_tremor"
    )

    val phaseOffset = (slotIndex * 0.23f)
    val swaySin = sin((baseCycle + phaseOffset) * 2f * PI.toFloat())
    val baseLeanDeg = if (isRed) -14f else 14f
    val dynamicLeanDeg = baseLeanDeg + swaySin * (if (isMatchRunning) 5.5f else 2f) +
        if (isRecentlyPulled) (if (isRed) -6f else 6f) else 0f

    val animatedLeanDeg by animateFloatAsState(
        targetValue = dynamicLeanDeg,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
        label = "lean_deg"
    )

    val stompOffsetY = if (isRecentlyPulled) {
        sin((nowMs % 300L) / 300f * PI.toFloat()) * -5f
    } else if (isMatchRunning) {
        swaySin * 2f
    } else {
        0f
    }
    val tremorOffsetX = if (isThreatenedLosingSide) urgentTremor * 3.2f else 0f

    val cleanNick = player.username.trim().removePrefix("@").ifBlank { "Penonton" }
    val initialChar = cleanNick.firstOrNull()?.uppercaseChar()
    val context = LocalContext.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
        modifier = modifier
            .graphicsLayer {
                translationX = tremorOffsetX
                translationY = stompOffsetY
            }
    ) {
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .size(width = avatarHeadSize + 24.dp, height = avatarHeadSize + 44.dp)
                .graphicsLayer {
                    rotationZ = animatedLeanDeg
                }
        ) {
            // Aura cahaya emas saat Host atau dapat Gift Burst
            if (player.isHost || hasGiftFlash) {
                val auraAlpha = if (hasGiftFlash) 0.58f else 0.30f
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CrownGold.copy(alpha = auraAlpha),
                                CrownGoldDeep.copy(alpha = auraAlpha * 0.45f),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height * 0.42f),
                            radius = size.width * 0.68f
                        ),
                        radius = size.width * 0.68f,
                        center = Offset(size.width / 2f, size.height * 0.42f)
                    )
                }
            }

            // Badan kartun 2D atlet (jersey, celana, sepatu, tangan menggenggam ke arah tali, debu & bintang)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val facingDir = if (isRed) 1f else -1f // arah ke tengah tali

                val torsoTop = h * 0.44f
                val torsoBottom = h * 0.72f
                val hipY = torsoBottom
                val footY = h * 0.94f

                // Kaki belakang & kaki depan (menancap di rumput)
                val backFootX = cx - facingDir * w * 0.20f
                val frontFootX = cx + facingDir * w * 0.16f
                val legStroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round)

                // Celana olahraga
                drawLine(
                    color = Color(0xFF1E293B),
                    start = Offset(cx - facingDir * w * 0.04f, hipY),
                    end = Offset(backFootX, footY - 3f),
                    strokeWidth = legStroke.width,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF334155),
                    start = Offset(cx + facingDir * w * 0.05f, hipY),
                    end = Offset(frontFootX, footY - 3f),
                    strokeWidth = legStroke.width,
                    cap = StrokeCap.Round
                )

                // Sepatu sneakers
                val shoeW = w * 0.17f
                val shoeH = h * 0.075f
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(backFootX - shoeW * 0.45f, footY - shoeH * 0.6f),
                    size = Size(shoeW, shoeH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(frontFootX - shoeW * 0.45f, footY - shoeH * 0.6f),
                    size = Size(shoeW, shoeH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRoundRect(
                    color = teamRingColor,
                    topLeft = Offset(frontFootX - shoeW * 0.45f, footY - shoeH * 0.15f),
                    size = Size(shoeW, shoeH * 0.35f),
                    cornerRadius = CornerRadius(2f, 2f)
                )

                // Kepulan debu kecil di bawah sepatu saat tarikan kuat
                if (hasDust) {
                    val dustAlpha = (1f - (nowMs - player.recentDustTriggerMs) / 850f).coerceIn(0f, 1f) * 0.72f
                    drawCircle(
                        color = Color(0xFFECEFF1).copy(alpha = dustAlpha),
                        radius = w * 0.09f,
                        center = Offset(frontFootX + facingDir * 6f, footY + 1f)
                    )
                    drawCircle(
                        color = Color(0xFFCFD8DC).copy(alpha = dustAlpha * 0.8f),
                        radius = w * 0.065f,
                        center = Offset(backFootX - facingDir * 4f, footY + 2f)
                    )
                }

                // Badan jersey tim dengan gradasi lembut
                val torsoWidth = w * 0.38f
                val torsoLeft = cx - torsoWidth / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(jerseyLight, jerseyDark)),
                    topLeft = Offset(torsoLeft, torsoTop),
                    size = Size(torsoWidth, torsoBottom - torsoTop),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                )
                // Garis strip dada pada jersey
                drawRoundRect(
                    color = stripeColor.copy(alpha = 0.88f),
                    topLeft = Offset(torsoLeft + 2f, torsoTop + (torsoBottom - torsoTop) * 0.32f),
                    size = Size(torsoWidth - 4f, h * 0.042f),
                    cornerRadius = CornerRadius(3f, 3f)
                )

                // Kedua tangan menjulur ke arah tali dan menggenggam erat
                val shoulderY = torsoTop + h * 0.06f
                val gripX = cx + facingDir * w * 0.42f
                val gripY = torsoTop + h * 0.11f
                drawLine(
                    color = jerseyLight,
                    start = Offset(cx - facingDir * w * 0.06f, shoulderY),
                    end = Offset(gripX, gripY - 2f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = jerseyDark,
                    start = Offset(cx + facingDir * w * 0.06f, shoulderY + 3f),
                    end = Offset(gripX - facingDir * 3f, gripY + 3f),
                    strokeWidth = w * 0.085f,
                    cap = StrokeCap.Round
                )
                // Telapak / sarung tangan menggenggam tali
                drawCircle(
                    color = Color(0xFFFFCC80),
                    radius = w * 0.062f,
                    center = Offset(gripX, gripY)
                )
                drawCircle(
                    color = Color(0xFFE65100).copy(alpha = 0.45f),
                    radius = w * 0.062f,
                    center = Offset(gripX, gripY),
                    style = Stroke(width = 1.6f)
                )

                // Partikel bintang energi / keringat saat memberi tarikan
                if (isRecentlyPulled) {
                    val pulse = 1f - ((nowMs - player.lastPullTimeMs) / 900f).coerceIn(0f, 1f)
                    val sparkColor = if (hasGiftFlash) CrownGold else Color(0xFF80D8FF)
                    drawCircle(
                        color = sparkColor.copy(alpha = pulse),
                        radius = 3.6f,
                        center = Offset(cx - facingDir * w * 0.28f, h * 0.20f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = pulse),
                        radius = 2.6f,
                        center = Offset(cx + facingDir * w * 0.26f, h * 0.16f)
                    )
                }
            }

            // Kepala: Foto Profil Asli Bulat + Ring Tim Bercahaya + Mahkota Emas untuk Host
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
            ) {
                // Ring bercahaya + avatar foto asli
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(top = if (player.isHost) 10.dp else 2.dp)
                        .size(avatarHeadSize)
                        .clip(CircleShape)
                        .background(if (isRed) Color(0xFF5C1018) else Color(0xFF0E2B5C))
                        .border(
                            width = if (player.isHost || hasGiftFlash) 2.5.dp else 2.dp,
                            color = if (hasGiftFlash) CrownGold else teamRingColor,
                            shape = CircleShape
                        )
                ) {
                    if (initialChar != null && initialChar.isLetterOrDigit()) {
                        Text(
                            text = initialChar.toString(),
                            fontSize = 11.sp,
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
                        val request = remember(player.avatarUrl, context) {
                            ImageRequest.Builder(context)
                                .data(player.avatarUrl)
                                .size(96)
                                .crossfade(true)
                                .build()
                        }
                        AsyncImage(
                            model = request,
                            contentDescription = stringResource(R.string.cd_user_avatar),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                }

                // Mahkota emas berkilau di atas kepala HOST (@deni.ginanjar)
                if (player.isHost) {
                    Canvas(
                        modifier = Modifier
                            .size(width = 20.dp, height = 13.dp)
                            .offset(y = (-1).dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val crownPath = Path().apply {
                            moveTo(w * 0.1f, h * 0.92f)
                            lineTo(w * 0.04f, h * 0.28f)
                            lineTo(w * 0.30f, h * 0.56f)
                            lineTo(w * 0.50f, h * 0.08f)
                            lineTo(w * 0.70f, h * 0.56f)
                            lineTo(w * 0.96f, h * 0.28f)
                            lineTo(w * 0.90f, h * 0.92f)
                            close()
                        }
                        drawPath(
                            path = crownPath,
                            brush = Brush.verticalGradient(listOf(Color(0xFFFFF59D), CrownGold, CrownGoldDeep))
                        )
                        drawPath(
                            path = crownPath,
                            color = Color(0xFF795548),
                            style = Stroke(width = 1.4f, join = StrokeJoin.Round)
                        )
                        drawCircle(color = Color(0xFFFF1744), radius = 1.6f, center = Offset(w * 0.50f, h * 0.64f))
                    }
                }
            }
        }

        // Nama @nickname di bawah kaki dengan latar belakang gelap semi-transparan agar rapi tidak bertumpuk
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (player.isHost) Color(0xCC3E2723) else Color.Black.copy(alpha = 0.70f),
            border = BorderStroke(
                width = 0.8.dp,
                color = if (player.isHost) CrownGold.copy(alpha = 0.9f) else teamRingColor.copy(alpha = 0.75f)
            )
        ) {
            Text(
                text = "@$cleanNick",
                fontSize = 7.4.sp,
                lineHeight = 9.sp,
                fontWeight = if (player.isHost) FontWeight.Black else FontWeight.Bold,
                color = if (player.isHost) CrownGold else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = 58.dp)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}
