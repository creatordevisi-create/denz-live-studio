package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.GiftAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.LiveRed
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.TikTokRose

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RaceTestPanel(
    entryGiftName: String,
    boost1GiftName: String,
    boost2GiftName: String,
    isAutoTapEnabled: Boolean = false,
    onToggleAutoTap: () -> Unit = {},
    onSimulateFollowOnly: () -> Unit,
    onSimulateFollowAndEntry: () -> Unit,
    onSimulateTapLike: () -> Unit,
    onSimulateBoost1: () -> Unit,
    onSimulateBoost2: () -> Unit,
    onSimulateRocket: () -> Unit,
    onSimulateFinish: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StudioCharcoal.copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, TikTokCyan.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("race_test_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = null,
                        tint = TikTokCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.race_test_panel_title),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TikTokCyan
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("race_test_panel_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_toggle_race_test_panel),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                RaceTestActionButton(
                    label = stringResource(R.string.race_test_follow_only),
                    icon = Icons.Rounded.PersonAdd,
                    accent = Color(0xFFB6C2D9),
                    testTag = "sim_race_follow_only",
                    onClick = onSimulateFollowOnly
                )
                RaceTestActionButton(
                    label = "Follow + $entryGiftName",
                    icon = Icons.Rounded.Favorite,
                    accent = Color(0xFFFF8C32),
                    testTag = "sim_race_follow_entry",
                    onClick = onSimulateFollowAndEntry
                )
                RaceTestActionButton(
                    label = stringResource(R.string.race_test_tap_like),
                    icon = Icons.Rounded.ThumbUp,
                    accent = TikTokCyan,
                    testTag = "sim_race_tap_like",
                    onClick = onSimulateTapLike
                )
                OutlinedButton(
                    onClick = onToggleAutoTap,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isAutoTapEnabled) {
                            ConnectedGreen.copy(alpha = 0.28f)
                        } else {
                            Color.White.copy(alpha = 0.06f)
                        },
                        contentColor = if (isAutoTapEnabled) ConnectedGreen else Color.White
                    ),
                    border = BorderStroke(
                        width = if (isAutoTapEnabled) 1.6.dp else 1.dp,
                        color = if (isAutoTapEnabled) ConnectedGreen else Color.White.copy(alpha = 0.35f)
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("sim_race_auto_tap_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoMode,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(
                            if (isAutoTapEnabled) R.string.race_test_auto_tap_on else R.string.race_test_auto_tap_off
                        ),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isAutoTapEnabled) ConnectedGreen else Color.White
                    )
                }
                RaceTestActionButton(
                    label = "Boost $boost1GiftName",
                    icon = Icons.Rounded.LocalFlorist,
                    accent = TikTokRose,
                    testTag = "sim_race_boost1",
                    onClick = onSimulateBoost1
                )
                RaceTestActionButton(
                    label = "Boost $boost2GiftName",
                    icon = Icons.Rounded.Bolt,
                    accent = GiftAmber,
                    testTag = "sim_race_boost2",
                    onClick = onSimulateBoost2
                )
                RaceTestActionButton(
                    label = stringResource(R.string.race_test_rocket),
                    icon = Icons.Rounded.RocketLaunch,
                    accent = LiveRed,
                    testTag = "sim_race_rocket",
                    onClick = onSimulateRocket
                )
                RaceTestActionButton(
                    label = stringResource(R.string.race_test_finish),
                    icon = Icons.Rounded.EmojiEvents,
                    accent = GiftGold,
                    testTag = "sim_race_finish",
                    onClick = onSimulateFinish
                )
            }
        }
    }
}

@Composable
private fun RaceTestActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = accent.copy(alpha = 0.14f),
            contentColor = accent
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}
