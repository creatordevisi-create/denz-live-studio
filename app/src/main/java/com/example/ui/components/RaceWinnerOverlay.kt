package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.game.RACE_TOP_ADVANCE_LIMIT
import com.example.game.RACE_TRACK_METERS
import com.example.game.RaceParticipant
import kotlin.math.roundToInt
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.GiftAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan

private val SilverRankColor = Color(0xFFD9E2EC)
private val BronzeRankColor = Color(0xFFE09F67)

@Composable
fun RaceWinnerOverlay(
    roundNumber: Int,
    results: List<RaceParticipant>,
    waitingQueueCount: Int,
    onStartNewRound: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAllResults by rememberSaveable(roundNumber) { mutableStateOf(false) }
    val first = results.getOrNull(0)
    val second = results.getOrNull(1)
    val third = results.getOrNull(2)
    val allOthers = remember(results) {
        if (results.size > 3) results.drop(3) else emptyList()
    }
    val hasMoreThan20 = results.size > 20
    val visibleOthers = remember(allOthers, showAllResults) {
        if (showAllResults) allOthers else allOthers.take(17) // #4..#20
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = StudioCharcoal.copy(alpha = 0.80f),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.horizontalGradient(listOf(GiftGold, TikTokCyan, GiftAmber))
        ),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .testTag("race_winner_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = GiftGold,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = stringResource(R.string.race_winner_title, roundNumber),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = GiftGold
                )
            }

            // Podium Juara 1, 2, 3 (Tulisan BESAR & menonjol)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                PodiumCard(
                    rank = 2,
                    participant = second,
                    accent = SilverRankColor,
                    isChampion = false,
                    modifier = Modifier.weight(1f)
                )
                PodiumCard(
                    rank = 1,
                    participant = first,
                    accent = GiftGold,
                    isChampion = true,
                    modifier = Modifier.weight(1.18f)
                )
                PodiumCard(
                    rank = 3,
                    participant = third,
                    accent = BronzeRankColor,
                    isChampion = false,
                    modifier = Modifier.weight(1f)
                )
            }

            // Peringkat 4..20 (ringan dengan LazyColumn; bisa diperluas untuk melihat semua peserta)
            if (visibleOthers.isNotEmpty()) {
                HorizontalDivider(color = StudioOutline)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 128.dp)
                        .testTag("race_winner_list"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(
                        items = visibleOthers,
                        key = { _, runner -> runner.userKey }
                    ) { index, runner ->
                        val rankNumber = index + 4
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    StudioSurfaceElevated.copy(alpha = 0.7f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "#$rankNumber",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "@${runner.username.removePrefix("@")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val runnerMeters = (runner.progress.coerceIn(0f, 1f) * RACE_TRACK_METERS).roundToInt()
                            val viewerRank = results.take(rankNumber).count { !it.isHost }
                            val advances = !runner.isHost && viewerRank <= RACE_TOP_ADVANCE_LIMIT
                            val pillLabel = when {
                                runner.isHost -> "👑 HOST"
                                advances -> "LOLOS"
                                else -> "TRIBUN"
                            }
                            val pillColor = when {
                                runner.isHost -> GiftGold
                                advances -> ConnectedGreen
                                else -> ConnectingAmber
                            }
                            val pillBg = when {
                                runner.isHost -> Color(0xFFD50000).copy(alpha = 0.85f)
                                advances -> ConnectedGreen.copy(alpha = 0.22f)
                                else -> ConnectingAmber.copy(alpha = 0.22f)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${runnerMeters}m • ${runner.totalLikes} like",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = pillBg,
                                    border = BorderStroke(0.8.dp, pillColor)
                                ) {
                                    Text(
                                        text = pillLabel,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = pillColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (hasMoreThan20) {
                    TextButton(
                        onClick = { showAllResults = !showAllResults },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("race_winner_toggle_all_button")
                    ) {
                        Icon(
                            imageVector = if (showAllResults) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = TikTokCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (showAllResults) {
                                stringResource(R.string.race_winner_show_top20)
                            } else {
                                stringResource(R.string.race_winner_show_all, results.size)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TikTokCyan
                        )
                    }
                }
            }

            val eliminatedCount = (results.count { !it.isHost } - RACE_TOP_ADVANCE_LIMIT).coerceAtLeast(0)
            if (eliminatedCount > 0) {
                Text(
                    text = "Top 10 otomatis lanjut • $eliminatedCount peserta masuk Tribun (kirim Mawar atau 300 Tap untuk kembali)",
                    style = MaterialTheme.typography.labelSmall,
                    color = ConnectingAmber,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = "Semua Top 10 otomatis lanjut ke babak berikutnya!",
                    style = MaterialTheme.typography.labelSmall,
                    color = ConnectedGreen,
                    textAlign = TextAlign.Center
                )
            }
            if (waitingQueueCount > 0) {
                Text(
                    text = stringResource(R.string.race_winner_queue_hint, waitingQueueCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = TikTokCyan,
                    textAlign = TextAlign.Center
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                    border = BorderStroke(1.dp, StudioOutline),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("race_winner_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.race_btn_reset),
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Button(
                    onClick = onStartNewRound,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ConnectedGreen,
                        contentColor = StudioCharcoal
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("race_new_round_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.race_btn_new_round),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PodiumCard(
    rank: Int,
    participant: RaceParticipant?,
    accent: Color,
    isChampion: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (isChampion) 0.22f else 0.12f),
        border = BorderStroke(if (isChampion) 1.5.dp else 1.dp, accent.copy(alpha = 0.8f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = if (isChampion) 12.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "JUARA $rank",
                fontSize = if (isChampion) 13.sp else 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            if (participant?.isHost == true) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFD50000),
                    border = BorderStroke(0.9.dp, GiftGold)
                ) {
                    Text(
                        text = "👑 HOST",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        color = GiftGold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }

            if (participant != null) {
                val context = LocalContext.current
                val avatarSize = if (isChampion) 46.dp else 36.dp
                Box(
                    modifier = Modifier
                        .size(avatarSize)
                        .clip(CircleShape)
                        .background(Color(participant.colorHex))
                        .border(2.dp, accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = participant.username.removePrefix("@").take(1).uppercase().ifBlank { "?" },
                        fontSize = if (isChampion) 20.sp else 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = StudioCharcoal
                    )
                    if (participant.avatarUrl.isNotBlank()) {
                        val request = remember(participant.avatarUrl, context) {
                            ImageRequest.Builder(context)
                                .data(participant.avatarUrl)
                                .size(96)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = request,
                            contentDescription = stringResource(R.string.cd_user_avatar),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                }

                Text(
                    text = participant.username,
                    fontSize = if (isChampion) 15.sp else 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                val pMeters = (participant.progress.coerceIn(0f, 1f) * RACE_TRACK_METERS).roundToInt()
                Text(
                    text = "${pMeters}m • ${(participant.progress * 100).toInt()}%",
                    fontSize = if (isChampion) 11.5.sp else 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            } else {
                Spacer(modifier = Modifier.height(if (isChampion) 58.dp else 48.dp))
                Text(
                    text = "—",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary
                )
            }
        }
    }
}
