package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.game.RACE_TRACK_METERS
import com.example.game.RaceLeaderboardEntry
import com.example.ui.theme.GiftGold

private val TickerBgDark = Color(0xFF0D2317)
private val SilverRankText = Color(0xFFD9E2EC)
private val BronzeRankText = Color(0xFFE09F67)

/**
 * Panel semi-transparan "KLASEMEN LIVE" dengan 2 bagian:
 * - Bagian ATAS (FIXED / DIAM): selalu menampilkan #1 (Emas), #2 (Perak), #3 (Perunggu)
 * - Bagian BAWAH (AUTO-SCROLL LOOPING): urutan #4 sampai peserta terakhir bergulir halus dari bawah ke atas
 * Murni teks (tanpa avatar) agar tetap 60fps untuk 70–1.000+ peserta.
 */
@Composable
fun RaceLeaderboardTicker(
    entries: List<RaceLeaderboardEntry>,
    modifier: Modifier = Modifier
) {
    val topThree = remember(entries) { entries.take(3) }
    val restEntries = remember(entries) { if (entries.size > 3) entries.drop(3) else emptyList() }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val scrollSpeedPxPerSec = with(density) { 26.dp.toPx() }
    val currentRestEntries by rememberUpdatedState(restEntries)
    val shouldLoop = restEntries.size > 3
    val virtualCount = if (shouldLoop) Int.MAX_VALUE else restEntries.size

    // Reset ke indeks awal bila daftar #4+ kosong atau pendek
    LaunchedEffect(shouldLoop, restEntries.isEmpty()) {
        if (restEntries.isEmpty() || !shouldLoop) {
            listState.scrollToItem(0)
        }
    }

    // Animasi scroll mulus kontinu dari bawah ke atas (looping tak terbatas) untuk peringkat #4+
    LaunchedEffect(shouldLoop, restEntries.isNotEmpty(), scrollSpeedPxPerSec) {
        if (!shouldLoop || restEntries.isEmpty()) return@LaunchedEffect
        var lastFrameNs = 0L
        while (true) {
            val deltaPx = withFrameNanos { frameNs ->
                val dtSec = if (lastFrameNs != 0L) {
                    ((frameNs - lastFrameNs).coerceIn(0L, 64_000_000L)) / 1_000_000_000f
                } else {
                    0f
                }
                lastFrameNs = frameNs
                scrollSpeedPxPerSec * dtSec
            }
            if (deltaPx > 0f && currentRestEntries.isNotEmpty()) {
                listState.scrollBy(deltaPx)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = TickerBgDark.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.55f)),
        modifier = modifier.testTag("race_leaderboard_ticker")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header mini "KLASEMEN LIVE"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.36f))
                    .padding(horizontal = 5.dp, vertical = 3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Leaderboard,
                    contentDescription = null,
                    tint = GiftGold,
                    modifier = Modifier.size(10.dp)
                )
                Text(
                    text = stringResource(R.string.race_ticker_title),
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

            // Bagian ATAS (FIXED / DIAM): #1, #2, #3 disorot Emas, Perak, Perunggu
            if (topThree.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(1.5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.24f))
                        .padding(horizontal = 4.dp, vertical = 2.5.dp)
                        .testTag("race_ticker_fixed_top3")
                ) {
                    topThree.forEach { entry ->
                        val accentColor = when (entry.rank) {
                            1 -> GiftGold
                            2 -> SilverRankText
                            else -> BronzeRankText
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = accentColor.copy(alpha = 0.16f),
                            border = BorderStroke(0.7.dp, accentColor.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 3.5.dp, vertical = 1.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(3.dp),
                                    color = accentColor,
                                ) {
                                    Text(
                                        text = if (entry.rank == 1 && entry.meters >= RACE_TRACK_METERS) {
                                            "🏆#1"
                                        } else {
                                            "#${entry.rank}"
                                        },
                                        fontSize = 7.5.sp,
                                        lineHeight = 8.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF10161B),
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                                    )
                                }
                                LeaderboardAvatar(
                                    avatarUrl = entry.avatarUrl,
                                    username = entry.username,
                                    accentColor = accentColor,
                                    sizeDp = 13.dp
                                )
                                val displayName = if (entry.isHost) {
                                    "👑 ${entry.username}"
                                } else {
                                    "@${entry.username.removePrefix("@")}"
                                }
                                Text(
                                    text = displayName,
                                    fontSize = 8.8.sp,
                                    lineHeight = 10.5.sp,
                                    fontWeight = if (entry.rank == 1 || entry.isHost) FontWeight.Black else FontWeight.ExtraBold,
                                    color = if (entry.isHost) Color(0xFFFFD54F) else accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (entry.isHost) {
                                    Surface(
                                        shape = RoundedCornerShape(3.dp),
                                        color = Color(0xFFD50000),
                                        border = BorderStroke(0.6.dp, GiftGold)
                                    ) {
                                        Text(
                                            text = "HOST",
                                            fontSize = 6.2.sp,
                                            lineHeight = 7.sp,
                                            fontWeight = FontWeight.Black,
                                            color = GiftGold,
                                            modifier = Modifier.padding(horizontal = 2.5.dp, vertical = 0.5.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${entry.meters}m",
                                    fontSize = 8.sp,
                                    lineHeight = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFFF8DC),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.race_ticker_empty),
                        fontSize = 8.2.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }

            // Pemisah tegas antara Top 3 tetap & daftar scroll #4+
            if (restEntries.isNotEmpty()) {
                HorizontalDivider(
                    thickness = 0.9.dp,
                    color = GiftGold.copy(alpha = 0.35f)
                )

                // Bagian BAWAH (AUTO-SCROLL LOOPING): peringkat #4 sampai terakhir
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("race_ticker_scroll_rest")
                ) {
                    LazyColumn(
                        state = listState,
                        userScrollEnabled = false,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(count = virtualCount) { idx ->
                            val activeEntries = currentRestEntries
                            if (activeEntries.isNotEmpty()) {
                                val entry = activeEntries[idx % activeEntries.size]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 0.5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(3.dp),
                                        color = Color(0xFF23323E),
                                        border = BorderStroke(0.6.dp, GiftGold.copy(alpha = 0.50f))
                                    ) {
                                        Text(
                                            text = "#${entry.rank}",
                                            fontSize = 7.2.sp,
                                            lineHeight = 8.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = GiftGold,
                                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                                        )
                                    }
                                    LeaderboardAvatar(
                                        avatarUrl = entry.avatarUrl,
                                        username = entry.username,
                                        accentColor = if (entry.isHost) GiftGold else Color(0xFF4F6D7A),
                                        sizeDp = 11.dp
                                    )
                                    Text(
                                        text = if (entry.isHost) {
                                            "👑 ${entry.username}"
                                        } else {
                                            "@${entry.username.removePrefix("@")}"
                                        },
                                        fontSize = 8.6.sp,
                                        lineHeight = 10.sp,
                                        fontWeight = if (entry.isHost) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (entry.isHost) GiftGold else Color.White.copy(alpha = 0.90f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (entry.isHost) {
                                        Surface(
                                            shape = RoundedCornerShape(3.dp),
                                            color = Color(0xFFD50000),
                                            border = BorderStroke(0.5.dp, GiftGold)
                                        ) {
                                            Text(
                                                text = "HOST",
                                                fontSize = 6.sp,
                                                lineHeight = 7.sp,
                                                fontWeight = FontWeight.Black,
                                                color = GiftGold,
                                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 0.5.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${entry.meters}m",
                                        fontSize = 7.6.sp,
                                        lineHeight = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = GiftGold.copy(alpha = 0.90f),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardAvatar(
    avatarUrl: String,
    username: String,
    accentColor: Color,
    sizeDp: Dp
) {
    val context = LocalContext.current
    val initial = remember(username) {
        username.removePrefix("@").take(1).uppercase().ifBlank { "?" }
    }
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.35f))
            .border(0.6.dp, Color.White.copy(alpha = 0.72f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            fontSize = 6.5.sp,
            fontWeight = FontWeight.Black,
            color = Color.White,
            lineHeight = 7.sp
        )
        if (avatarUrl.isNotBlank()) {
            val request = remember(avatarUrl, context) {
                buildAvatarImageRequest(
                    context = context,
                    avatarUrl = avatarUrl,
                    sizePx = 48,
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
