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
import androidx.compose.material.icons.rounded.CardGiftcard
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
import androidx.compose.ui.graphics.Brush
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
import com.example.R
import com.example.model.TikTokComment
import com.example.model.WebSocketStatus
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.TikTokCyan

private val CommentCardSlate = Color(0xFF1A2230)
private val CommentGiftCardRose = Color(0xFF331B26)
private val CommentJoinCardTeal = Color(0xFF142B36)
private val CommentUsernameBlue = Color(0xFF7AD7F0)
private val CommentRoseHighlight = Color(0xFFFF6B8A)

private const val MAX_VISIBLE_RACE_COMMENTS = 25

/**
 * Panel kanan melayang gaya Sport Broadcast Pro: "KOMENTAR LIVE"
 * Menampilkan komentar dan gift real-time bersih (tanpa data dummy) dengan foto profil asli
 * menggunakan Coil AsyncImage + User-Agent header.
 */
@Composable
fun RaceLiveCommentsPanel(
    comments: List<TikTokComment>,
    wsStatus: WebSocketStatus = WebSocketStatus.DISCONNECTED,
    wsRawMessageCount: Int = 0,
    wsParsedEventCount: Int = 0,
    wsChatMessageCount: Int = 0,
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
        shape = RoundedCornerShape(14.dp),
        color = BroadcastPanelDark.copy(alpha = 0.84f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 8.dp,
        modifier = modifier.testTag("race_live_comments_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header "KOMENTAR LIVE"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF161D29).copy(alpha = 0.90f))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Forum,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(R.string.race_comments_title),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(
                thickness = 0.8.dp,
                color = Color.White.copy(alpha = 0.12f)
            )
            // Indikator debug ringkas status WS + jumlah chat yang benar-benar masuk
            val statusDotColor = when (wsStatus) {
                WebSocketStatus.CONNECTED -> ConnectedGreen
                WebSocketStatus.CONNECTING, WebSocketStatus.RECONNECTING -> ConnectingAmber
                WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> BroadcastRedAccent
            }
            val statusShortLabel = when (wsStatus) {
                WebSocketStatus.CONNECTED -> "WS: Terhubung"
                WebSocketStatus.CONNECTING -> "WS: Menghubungkan"
                WebSocketStatus.RECONNECTING -> "Menyambung ulang..."
                WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> "WS: Terputus"
            }
            val effectiveChatCount = maxOf(
                wsChatMessageCount,
                recentComments.count { !it.isGift }
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E141E).copy(alpha = 0.86f))
                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
                    .testTag("race_comments_ws_debug_status")
            ) {
                Box(
                    modifier = Modifier
                        .size(5.5.dp)
                        .clip(CircleShape)
                        .background(statusDotColor)
                )
                Text(
                    text = "$statusShortLabel • $effectiveChatCount chat",
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(
                thickness = 0.6.dp,
                color = Color.White.copy(alpha = 0.08f)
            )

            // Daftar komentar dan gift real-time bersih
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 6.dp, vertical = 5.dp)
            ) {
                if (recentComments.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.race_comments_empty),
                            fontSize = 8.5.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.65f),
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom),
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

            // Kotak petunjuk input kecil di bagian bawah panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF1A2230).copy(alpha = 0.90f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = supportHintText ?: "Ketik angka untuk mendukung!",
                        fontSize = 8.2.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFCBD5E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("race_comments_support_hint")
                    )
                }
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
    val context = LocalContext.current

    if (item.isGift) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = CommentGiftCardRose.copy(alpha = 0.92f),
            border = BorderStroke(
                0.8.dp,
                Brush.horizontalGradient(listOf(CommentRoseHighlight.copy(alpha = 0.7f), GiftGold.copy(alpha = 0.55f)))
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(BroadcastRedAccent.copy(alpha = 0.28f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CardGiftcard,
                        contentDescription = null,
                        tint = CommentRoseHighlight,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = CommentRoseHighlight, fontWeight = FontWeight.ExtraBold)) {
                            append(cleanUser)
                        }
                        withStyle(SpanStyle(color = Color(0xFFFFF1F2), fontWeight = FontWeight.Medium)) {
                            append(" ")
                            append(item.comment)
                        }
                    },
                    fontSize = 8.2.sp,
                    lineHeight = 10.2.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        return
    }

    val bubbleBg = if (item.isJoin) CommentJoinCardTeal.copy(alpha = 0.86f) else CommentCardSlate.copy(alpha = 0.86f)
    val bubbleBorder = if (item.isJoin) {
        BorderStroke(0.6.dp, TikTokCyan.copy(alpha = 0.40f))
    } else {
        BorderStroke(0.5.dp, Color.White.copy(alpha = 0.10f))
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bubbleBg,
        border = bubbleBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            // Foto profil asli bulat (Coil AsyncImage + header User-Agent)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF283448))
                    .border(
                        0.9.dp,
                        if (item.isJoin) TikTokCyan else Color.White.copy(alpha = 0.50f),
                        CircleShape
                    )
            ) {
                if (initialChar != null && initialChar.isLetterOrDigit()) {
                    Text(
                        text = initialChar.toString(),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(12.dp)
                    )
                }
                if (item.avatarUrl.isNotBlank()) {
                    val avatarRequest = remember(item.avatarUrl, context) {
                        buildAvatarImageRequest(
                            context = context,
                            avatarUrl = item.avatarUrl,
                            sizePx = 96,
                            crossfade = false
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

            Column(
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "@$cleanUser",
                    fontSize = 8.2.sp,
                    lineHeight = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (item.isJoin) TikTokCyan else CommentUsernameBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.isJoin) item.comment.ifBlank { "bergabung" } else item.comment,
                    fontSize = 8.4.sp,
                    lineHeight = 10.2.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
