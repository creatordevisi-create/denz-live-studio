package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.model.TikTokComment
import com.example.model.WebSocketStatus
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.LiveRed
import com.example.ui.theme.TikTokCyan

private val CommentsPanelBgDarkGreen = Color(0xFF0D2317)
private val CommentCardBgDarkGreen = Color(0xFF153423)
private val CommentGiftCardBg = Color(0xFF2B230A)
private val CommentJoinCardBg = Color(0xFF0E2C36)
private val LightGoldUsername = Color(0xFFFFE082)

private const val MAX_VISIBLE_RACE_COMMENTS = 15

/**
 * Panel khusus "KOMENTAR LIVE" di kolom kanan area lomba agar komentar penonton TikTok
 * tampil real-time tanpa menutupi lintasan maupun bergabung dengan panel Klasemen Live.
 */
@Composable
fun RaceLiveCommentsPanel(
    comments: List<TikTokComment>,
    wsStatus: WebSocketStatus = WebSocketStatus.DISCONNECTED,
    wsRawMessageCount: Int = 0,
    wsParsedEventCount: Int = 0,
    wsLastEventLabel: String = "",
    supportHintText: String? = null,
    modifier: Modifier = Modifier
) {
    val recentComments = remember(comments) {
        if (comments.size > MAX_VISIBLE_RACE_COMMENTS) {
            comments.takeLast(MAX_VISIBLE_RACE_COMMENTS)
        } else {
            comments
        }
    }
    val listState = rememberLazyListState()

    LaunchedEffect(recentComments.size, recentComments.lastOrNull()?.id) {
        if (recentComments.isNotEmpty()) {
            listState.animateScrollToItem(recentComments.lastIndex)
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CommentsPanelBgDarkGreen.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.55f)),
        modifier = modifier.testTag("race_live_comments_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header "KOMENTAR LIVE" serasi dengan header KLASEMEN LIVE
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.34f))
                    .padding(horizontal = 6.dp, vertical = 3.5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Forum,
                    contentDescription = null,
                    tint = GiftGold,
                    modifier = Modifier.size(10.5.dp)
                )
                Text(
                    text = stringResource(R.string.race_comments_title),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.4.sp,
                    color = GiftGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(
                thickness = 0.8.dp,
                color = GiftGold.copy(alpha = 0.30f)
            )

            // Indikator ringkas status & jumlah event WebSocket Railway yang masuk ke game
            val wsDotColor = when (wsStatus) {
                WebSocketStatus.CONNECTED -> ConnectedGreen
                WebSocketStatus.CONNECTING -> ConnectingAmber
                WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> LiveRed
            }
            val wsCounterText = when {
                wsStatus == WebSocketStatus.DISCONNECTED && wsRawMessageCount == 0 -> "WS: Offline"
                wsStatus == WebSocketStatus.ERROR && wsRawMessageCount == 0 -> "WS: Error"
                wsStatus == WebSocketStatus.CONNECTING && wsRawMessageCount == 0 -> "WS: Menghubungkan…"
                wsParsedEventCount > 0 -> {
                    val tail = if (wsLastEventLabel.isNotBlank()) " • $wsLastEventLabel" else ""
                    "WS: $wsParsedEventCount evt$tail"
                }
                wsRawMessageCount > 0 -> {
                    val tail = if (wsLastEventLabel.isNotBlank()) " ($wsLastEventLabel)" else ""
                    "WS: $wsRawMessageCount msg • 0 evt$tail"
                }
                else -> "WS: 0 evt (menunggu)"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.24f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("race_ws_event_counter")
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(wsDotColor)
                )
                Text(
                    text = wsCounterText,
                    fontSize = 6.8.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(
                thickness = 0.6.dp,
                color = Color.White.copy(alpha = 0.12f)
            )

            // Daftar komentar terbaru (maks 8) otomatis gulir ke komentar paling baru di bawah
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 4.dp, vertical = 3.dp)
            ) {
                if (recentComments.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = null,
                            tint = LightGoldUsername.copy(alpha = 0.65f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.race_comments_empty),
                            fontSize = 8.2.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.Bottom),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("race_live_comments_list")
                    ) {
                        items(recentComments, key = { it.id }) { item ->
                            RaceLiveCommentBubble(item = item)
                        }
                    }
                }
            }

            // Footer ajakan dukungan angka posisi klasemen
            HorizontalDivider(
                thickness = 0.8.dp,
                color = GiftGold.copy(alpha = 0.28f)
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.30f))
                    .padding(horizontal = 5.dp, vertical = 3.5.dp)
            ) {
                Text(
                    text = supportHintText ?: stringResource(R.string.race_comments_support_hint),
                    fontSize = 7.8.sp,
                    lineHeight = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = LightGoldUsername,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("race_comments_support_hint")
                )
            }
        }
    }
}

@Composable
private fun RaceLiveCommentBubble(item: TikTokComment) {
    val cleanUser = item.username.trim().removePrefix("@")
        .takeIf { it.isNotBlank() && !it.equals("Penonton", ignoreCase = true) }
        ?: item.uniqueId.trim().removePrefix("@").takeIf { it.isNotBlank() && !it.equals("Penonton", ignoreCase = true) }
        ?: "User"
    val initialChar = cleanUser.firstOrNull()?.uppercaseChar()
    val bubbleBg = when {
        item.isGift -> CommentGiftCardBg.copy(alpha = 0.88f)
        item.isJoin -> CommentJoinCardBg.copy(alpha = 0.84f)
        else -> CommentCardBgDarkGreen.copy(alpha = 0.84f)
    }
    val bubbleBorder = when {
        item.isGift -> BorderStroke(0.8.dp, GiftGold.copy(alpha = 0.65f))
        item.isJoin -> BorderStroke(0.7.dp, TikTokCyan.copy(alpha = 0.50f))
        else -> BorderStroke(0.6.dp, Color.White.copy(alpha = 0.14f))
    }
    val avatarBorderColor = when {
        item.isGift -> GiftGold
        item.isJoin -> TikTokCyan
        else -> LightGoldUsername.copy(alpha = 0.55f)
    }
    val avatarBgColor = when {
        item.isGift -> Color(0xFF4B3800)
        item.isJoin -> Color(0xFF134857)
        else -> Color(0xFF204A34)
    }
    val context = LocalContext.current

    Surface(
        shape = RoundedCornerShape(7.dp),
        color = bubbleBg,
        border = bubbleBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.5.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(avatarBgColor)
                    .border(0.8.dp, avatarBorderColor, CircleShape)
            ) {
                if (initialChar != null && initialChar.isLetterOrDigit()) {
                    Text(
                        text = initialChar.toString(),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(11.dp)
                    )
                }
                if (item.avatarUrl.isNotBlank()) {
                    val avatarRequest = remember(item.avatarUrl, context) {
                        buildAvatarImageRequest(
                            context = context,
                            avatarUrl = item.avatarUrl,
                            sizePx = 64,
                            crossfade = true
                        )
                    }
                    AsyncImage(
                        model = avatarRequest,
                        contentDescription = stringResource(R.string.cd_user_avatar),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            Text(
                text = buildAnnotatedString {
                    if (item.isJoin) {
                        withStyle(
                            SpanStyle(
                                color = TikTokCyan,
                                fontWeight = FontWeight.ExtraBold
                            )
                        ) {
                            append(cleanUser)
                        }
                        withStyle(
                            SpanStyle(
                                color = Color(0xFFD9F7FA),
                                fontWeight = FontWeight.Medium
                            )
                        ) {
                            append(" ")
                            append(item.comment.ifBlank { "bergabung" })
                        }
                    } else {
                        withStyle(
                            SpanStyle(
                                color = LightGoldUsername,
                                fontWeight = FontWeight.ExtraBold
                            )
                        ) {
                            append(cleanUser)
                            append(": ")
                        }
                        withStyle(
                            SpanStyle(
                                color = if (item.isGift) Color(0xFFFFF8E1) else Color.White,
                                fontWeight = FontWeight.Medium
                            )
                        ) {
                            append(item.comment)
                        }
                    }
                },
                fontSize = 8.4.sp,
                lineHeight = 10.6.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
