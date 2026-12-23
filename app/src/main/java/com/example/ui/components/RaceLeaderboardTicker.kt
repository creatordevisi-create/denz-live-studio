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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.RaceLeaderboardEntry
import com.example.ui.theme.GiftGold

private val TickerBgDark = Color(0xFF0E171E)
private val SilverRankText = Color(0xFFD9E2EC)
private val BronzeRankText = Color(0xFFE09F67)

/**
 * Panel sempit semi-transparan "KLASEMEN LIVE" yang menggulir otomatis dari bawah ke atas (looping).
 * Hanya merender teks (tanpa avatar) di dalam LazyColumn agar tetap 60fps untuk 100–1.000+ peserta.
 */
@Composable
fun RaceLeaderboardTicker(
    entries: List<RaceLeaderboardEntry>,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val scrollSpeedPxPerSec = with(density) { 28.dp.toPx() }
    val currentEntries by rememberUpdatedState(entries)
    val shouldLoop = entries.size > 4
    val virtualCount = if (shouldLoop) Int.MAX_VALUE else entries.size

    // Reset ke indeks awal bila daftar kembali kosong atau menjadi pendek (tidak perlu looping)
    LaunchedEffect(shouldLoop, entries.isEmpty()) {
        if (entries.isEmpty() || !shouldLoop) {
            listState.scrollToItem(0)
        }
    }

    // Animasi scroll mulus kontinu dari bawah ke atas (looping tak terbatas)
    LaunchedEffect(shouldLoop, entries.isNotEmpty(), scrollSpeedPxPerSec) {
        if (!shouldLoop || entries.isEmpty()) return@LaunchedEffect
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
            if (deltaPx > 0f && currentEntries.isNotEmpty()) {
                listState.scrollBy(deltaPx)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TickerBgDark.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.45f)),
        modifier = modifier.testTag("race_leaderboard_ticker")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header mini "KLASEMEN LIVE"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .padding(horizontal = 7.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Leaderboard,
                    contentDescription = null,
                    tint = GiftGold,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = stringResource(R.string.race_ticker_title),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp,
                    color = GiftGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(
                thickness = 0.8.dp,
                color = GiftGold.copy(alpha = 0.25f)
            )

            // Daftar berjalan murni teks (tanpa gambar/avatar) agar sangat ringan
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                LazyColumn(
                    state = listState,
                    userScrollEnabled = false,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(count = virtualCount) { idx ->
                        val activeEntries = currentEntries
                        if (activeEntries.isNotEmpty()) {
                            val entry = activeEntries[idx % activeEntries.size]
                            val textColor = when (entry.rank) {
                                1 -> GiftGold
                                2 -> SilverRankText
                                3 -> BronzeRankText
                                else -> Color.White.copy(alpha = 0.88f)
                            }
                            val weight = when {
                                entry.rank == 1 -> FontWeight.Black
                                entry.rank <= 3 -> FontWeight.ExtraBold
                                else -> FontWeight.Medium
                            }
                            Text(
                                text = stringResource(
                                    R.string.race_ticker_row,
                                    entry.rank,
                                    entry.username.removePrefix("@"),
                                    entry.meters
                                ),
                                fontSize = 9.5.sp,
                                lineHeight = 12.sp,
                                fontWeight = weight,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
