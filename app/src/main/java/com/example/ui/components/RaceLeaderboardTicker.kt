package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.RACE_TRACK_METERS
import com.example.game.RaceLeaderboardEntry

private val SilverMedalColor = Color(0xFFD1D9E6)
private val BronzeMedalColor = Color(0xFFDF8D50)

/**
 * Panel kiri melayang gaya Sport Broadcast Pro: "KLASEMEN LIVE"
 * - Menampilkan Top 5 peserta teratas dengan badge bulat (01..05), foto profil asli (Coil AsyncImage),
 *   mahkota + tag [HOST] untuk @deni.ginanjar, progress bar mini merah-emas, dan jarak meter.
 */
@Composable
fun RaceLeaderboardTicker(
    entries: List<RaceLeaderboardEntry>,
    modifier: Modifier = Modifier
) {
    val topFive = remember(entries) { entries.take(5) }
    val restEntries = remember(entries) { if (entries.size > 5) entries.drop(5).take(20) else emptyList() }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BroadcastPanelDark.copy(alpha = 0.84f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 8.dp,
        modifier = modifier.testTag("race_leaderboard_ticker")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header: Ikon trofi emas + KLASEMEN LIVE + aksen garis merah-emas
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF161D29).copy(alpha = 0.90f))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = BroadcastGoldAccent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(R.string.race_ticker_title),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                BroadcastRedAccent,
                                BroadcastGoldAccent,
                                Color.Transparent
                            )
                        )
                    )
            )

            if (topFive.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.race_ticker_empty),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("race_ticker_fixed_top3")
                ) {
                    items(topFive, key = { it.userKey }) { entry ->
                        BroadcastLeaderboardRow(entry = entry)
                    }
                    if (restEntries.isNotEmpty()) {
                        item(key = "rest_divider") {
                            HorizontalDivider(
                                thickness = 0.6.dp,
                                color = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                        items(restEntries, key = { "rest_${it.userKey}" }) { entry ->
                            BroadcastCompactRankRow(entry = entry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BroadcastLeaderboardRow(entry: RaceLeaderboardEntry) {
    val rank = entry.rank
    val rankText = String.format("%02d", rank)
    val badgeBg = when (rank) {
        1 -> BroadcastGoldAccent
        2 -> SilverMedalColor
        3 -> BronzeMedalColor
        else -> Color(0xFF232C3D)
    }
    val badgeFg = if (rank <= 3) Color(0xFF141923) else Color(0xFFD0D8E5)
    val avatarRingColor = when {
        entry.isHost || rank == 1 -> BroadcastGoldAccent
        rank == 2 -> SilverMedalColor
        rank == 3 -> BronzeMedalColor
        else -> Color.White.copy(alpha = 0.55f)
    }
    val rowBg = when {
        rank == 1 -> Color(0xFF1E2430).copy(alpha = 0.90f)
        else -> Color(0xFF161C27).copy(alpha = 0.68f)
    }
    val progressFrac = (entry.meters.toFloat() / RACE_TRACK_METERS.toFloat()).coerceIn(0f, 1f)
    val displayName = "@${entry.username.removePrefix("@")}"

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(rowBg)
            .border(
                width = if (rank == 1) 1.dp else 0.5.dp,
                color = if (rank == 1) BroadcastGoldAccent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 5.dp, vertical = 4.dp)
    ) {
        // Badge peringkat bulat (01, 02, 03, 04, 05)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(badgeBg)
                .border(
                    width = if (rank <= 3) 1.dp else 0.6.dp,
                    color = if (rank <= 3) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.22f),
                    shape = CircleShape
                )
        ) {
            Text(
                text = rankText,
                fontSize = 8.sp,
                fontWeight = FontWeight.Black,
                color = badgeFg,
                maxLines = 1
            )
        }

        // Foto profil asli bulat (Coil AsyncImage) + mahkota emas untuk Host
        Box(contentAlignment = Alignment.TopCenter) {
            LeaderboardAvatar(
                avatarUrl = entry.avatarUrl,
                username = entry.username,
                accentColor = avatarRingColor,
                sizeDp = 24.dp,
                ringWidth = if (entry.isHost || rank == 1) 1.5.dp else 1.dp,
                modifier = if (entry.isHost) Modifier.padding(top = 4.dp) else Modifier
            )
            if (entry.isHost) {
                BroadcastGoldCrown(modifier = Modifier.size(width = 13.dp, height = 8.dp))
            }
        }

        // Nama + tag [HOST] + progress bar mini + angka meter
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = displayName,
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    fontWeight = if (rank == 1 || entry.isHost) FontWeight.ExtraBold else FontWeight.Bold,
                    color = if (entry.isHost) Color(0xFFFFE082) else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (entry.winStreak >= 2) {
                    Text(
                        text = "🔥 ${entry.winStreak}x",
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFFFAB40),
                        maxLines = 1
                    )
                }
            }
            if (entry.isHost) {
                Text(
                    text = "[HOST]",
                    fontSize = 7.sp,
                    lineHeight = 7.5.sp,
                    fontWeight = FontWeight.Black,
                    color = BroadcastGoldAccent,
                    maxLines = 1
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF283142))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressFrac.coerceAtLeast(0.06f))
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(BroadcastRedAccent, Color(0xFFFF7A2E), BroadcastGoldAccent)
                                )
                            )
                    )
                }
                Text(
                    text = "${entry.meters}m",
                    fontSize = 7.8.sp,
                    lineHeight = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (rank == 1) BroadcastGoldAccent else Color(0xFFE2E8F0),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BroadcastCompactRankRow(entry: RaceLeaderboardEntry) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Text(
            text = String.format("%02d", entry.rank),
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF94A3B8)
        )
        LeaderboardAvatar(
            avatarUrl = entry.avatarUrl,
            username = entry.username,
            accentColor = if (entry.isHost) BroadcastGoldAccent else Color(0xFF475569),
            sizeDp = 15.dp,
            ringWidth = 0.8.dp
        )
        Text(
            text = "@${entry.username.removePrefix("@")}",
            fontSize = 8.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(2.dp))
        Text(
            text = "${entry.meters}m",
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFCBD5E1),
            maxLines = 1
        )
    }
}

@Composable
private fun LeaderboardAvatar(
    avatarUrl: String,
    username: String,
    accentColor: Color,
    sizeDp: Dp,
    ringWidth: Dp = 1.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val initial = remember(username) {
        username.removePrefix("@").take(1).uppercase().ifBlank { "?" }
    }
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(Color(0xFF283448))
            .border(ringWidth, accentColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            fontSize = (sizeDp.value * 0.42f).sp,
            fontWeight = FontWeight.Black,
            color = Color.White,
            maxLines = 1
        )
        if (avatarUrl.isNotBlank()) {
            val request = remember(avatarUrl, context) {
                buildAvatarImageRequest(
                    context = context,
                    avatarUrl = avatarUrl,
                    sizePx = 72,
                    crossfade = false
                )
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
}
