package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.LiveStudioUiState
import com.example.model.StreamConnectionState
import com.example.model.WebSocketStatus
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.LiveRed
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.TikTokRose

@Composable
fun WebGameActiveTopBar(
    uiState: LiveStudioUiState,
    onBackToHub: () -> Unit,
    onReload: () -> Unit,
    onEditUrl: () -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleCommentsHud: () -> Unit,
    onToggleTestPanel: () -> Unit,
    onToggleLive: () -> Unit,
    onToggleCleanScreen: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val webState = uiState.webGame
    val isLive = uiState.streamState == StreamConnectionState.LIVE
    val isConnecting = uiState.streamState == StreamConnectionState.CONNECTING

    Surface(
        color = StudioObsidian.copy(alpha = 0.86f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.85f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("webgame_active_topbar")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBackToHub) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.webgame_cd_back_hub),
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = webState.activeTitle.ifBlank { "Live Game Web" },
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when (uiState.wsStatus) {
                                        WebSocketStatus.CONNECTED -> ConnectedGreen
                                        WebSocketStatus.CONNECTING, WebSocketStatus.RECONNECTING -> ConnectingAmber
                                        WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> LiveRed
                                    }
                                )
                        )
                        Text(
                            text = "${if (isLive) "LIVE" else "OFF"} • ${webState.bridgeStats.totalBridged} evt",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLive) LiveRed else TikTokCyan,
                            maxLines = 1
                        )
                    }
                }

                IconButton(
                    onClick = onToggleLive,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (isLive || isConnecting) LiveRed.copy(alpha = 0.25f) else TikTokRose.copy(alpha = 0.9f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("webgame_live_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isLive || isConnecting) Icons.Rounded.Stop else Icons.Rounded.Videocam,
                        contentDescription = if (isLive || isConnecting) {
                            stringResource(R.string.btn_stop_live)
                        } else {
                            stringResource(R.string.btn_go_live)
                        },
                        tint = if (isLive || isConnecting) LiveRed else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onToggleCleanScreen,
                    modifier = Modifier.testTag("clean_screen_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = stringResource(R.string.cd_enable_clean_screen),
                        tint = TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onReload) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.webgame_cd_reload),
                        tint = TikTokCyan,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onEditUrl) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.webgame_cd_edit_url),
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onToggleOrientation) {
                    Icon(
                        imageVector = Icons.Rounded.ScreenRotation,
                        contentDescription = stringResource(R.string.webgame_cd_rotate),
                        tint = GiftGold,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onToggleMute) {
                    Icon(
                        imageVector = if (webState.isWebAudioMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = stringResource(R.string.webgame_cd_mute),
                        tint = if (webState.isWebAudioMuted) LiveRed else TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onToggleCommentsHud) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = stringResource(R.string.webgame_cd_toggle_comments),
                        tint = if (webState.showCommentsHud) TikTokCyan else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onToggleTestPanel,
                    modifier = Modifier.testTag("webgame_test_panel_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BugReport,
                        contentDescription = stringResource(R.string.webgame_cd_test_panel),
                        tint = if (webState.isTestPanelOpen) GiftGold else TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_open_settings),
                        tint = TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebGameTestPanelCard(
    onSimulateComment: () -> Unit,
    onSimulateGift: () -> Unit,
    onSimulateGiftRose: () -> Unit,
    onSimulateJoin: () -> Unit,
    onSimulateLike: () -> Unit,
    onSimulateFollow: () -> Unit,
    onTestAiVoice: () -> Unit,
    onOpenBridgeGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = StudioCharcoal.copy(alpha = 0.94f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("webgame_test_panel")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.webgame_test_panel_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = GiftGold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TestActionChip(label = stringResource(R.string.btn_test_join), color = TikTokCyan, onClick = onSimulateJoin)
                TestActionChip(label = stringResource(R.string.btn_test_comment), color = TextPrimary, onClick = onSimulateComment)
                TestActionChip(label = stringResource(R.string.btn_test_gift_rose), color = TikTokRose, onClick = onSimulateGiftRose)
                TestActionChip(label = stringResource(R.string.btn_test_gift), color = GiftGold, onClick = onSimulateGift)
                TestActionChip(label = stringResource(R.string.btn_test_like), color = TikTokRose, onClick = onSimulateLike)
                TestActionChip(label = stringResource(R.string.webgame_btn_test_follow), color = ConnectedGreen, onClick = onSimulateFollow)
                OutlinedButton(
                    onClick = onTestAiVoice,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TikTokCyan),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(text = "  " + stringResource(R.string.webgame_btn_test_tts), style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onOpenBridgeGuide,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(text = "  " + stringResource(R.string.webgame_btn_guide), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun TestActionChip(
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = StudioObsidian.copy(alpha = 0.72f),
            contentColor = color
        ),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}
