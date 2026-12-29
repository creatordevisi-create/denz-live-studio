package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.LiveRed
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TikTokCyan
import com.example.voice.VoiceConnectionStatus
import com.example.voice.VoiceRoomUiState
import com.example.voice.VoiceSpeakerUiState
import kotlinx.coroutines.delay

private val BroadcastGoldAccent = GiftGold
private val BroadcastRedAccent = LiveRed
private val BroadcastPanelDark = StudioObsidian

/**
 * Compact header button placed in the studio controls for the viewer Voice Room.
 */
@Composable
fun VoiceRoomHeaderButton(
    voiceState: VoiceRoomUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeCount = voiceState.speakers.size
    val isSpeakingNow = !voiceState.activeSpeakerName.isNullOrBlank()
    val pulseTransition = rememberInfiniteTransition(label = "voice_hdr_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "voice_hdr_alpha"
    )

    val borderColor = when {
        isSpeakingNow -> ConnectedGreen
        voiceState.isRoomOpen -> BroadcastGoldAccent.copy(alpha = 0.8f)
        else -> Color.White.copy(alpha = 0.16f)
    }
    val bgColor = when {
        isSpeakingNow -> ConnectedGreen.copy(alpha = 0.2f)
        voiceState.isRoomOpen -> BroadcastGoldAccent.copy(alpha = 0.14f)
        else -> Color.White.copy(alpha = 0.06f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("voice_room_button")
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = bgColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .graphicsLayer {
                            alpha = if (isSpeakingNow) pulseAlpha else 1f
                        }
                        .background(
                            when {
                                isSpeakingNow -> ConnectedGreen
                                voiceState.isRoomOpen && voiceState.connectionStatus == VoiceConnectionStatus.CONNECTED ->
                                    ConnectedGreen.copy(alpha = 0.85f)
                                voiceState.isRoomOpen -> ConnectingAmber
                                else -> Color(0xFF64748B)
                            }
                        )
                )
                Icon(
                    imageVector = Icons.Rounded.HeadsetMic,
                    contentDescription = stringResource(R.string.cd_voice_room_button),
                    tint = if (voiceState.isRoomOpen) BroadcastGoldAccent else Color(0xFFCBD5E1),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (activeCount > 0) "Voice $activeCount" else stringResource(R.string.voice_room_btn),
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (voiceState.isRoomOpen) Color.White else Color(0xFFE2E8F0),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Semi-transparent mini indicator pill displayed in the arena corner whenever a viewer speaks.
 */
@Composable
fun VoiceSpeakingIndicatorPill(
    activeSpeakerName: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !activeSpeakerName.isNullOrBlank(),
        enter = fadeIn(tween(150)) + slideInVertically { it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        val speaker = activeSpeakerName.orEmpty()
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = BroadcastPanelDark.copy(alpha = 0.84f),
            border = BorderStroke(1.2.dp, ConnectedGreen.copy(alpha = 0.9f)),
            shadowElevation = 6.dp,
            modifier = Modifier.testTag("voice_speaking_indicator_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                VoiceWaveformBars(
                    isSpeaking = true,
                    audioLevel = 0.8f,
                    isMuted = false,
                    barCount = 3,
                    maxHeightDp = 12f
                )
                Text(
                    text = stringResource(R.string.voice_room_speaking_pill, speaker),
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFDCFCE7),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact Host control popup overlay for managing Live Voice Room speakers (Mute / Unmute / Kick + Open/Close).
 */
@Composable
fun VoiceRoomHostPopup(
    voiceState: VoiceRoomUiState,
    onDismiss: () -> Unit,
    onToggleRoomOpen: (Boolean) -> Unit,
    onToggleMuteSpeaker: (String) -> Unit,
    onKickSpeaker: (String) -> Unit
) {
    val context = LocalContext.current
    var copiedFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1800L)
            copiedFeedback = false
        }
    }

    val statusText = when (voiceState.connectionStatus) {
        VoiceConnectionStatus.CONNECTED -> stringResource(R.string.voice_room_status_connected)
        VoiceConnectionStatus.CONNECTING -> stringResource(R.string.voice_room_status_connecting)
        VoiceConnectionStatus.RECONNECTING -> stringResource(R.string.voice_room_status_reconnecting)
        VoiceConnectionStatus.ERROR -> stringResource(R.string.voice_room_status_error)
        VoiceConnectionStatus.CLOSED -> stringResource(R.string.voice_room_status_closed)
    }
    val statusColor = when (voiceState.connectionStatus) {
        VoiceConnectionStatus.CONNECTED -> ConnectedGreen
        VoiceConnectionStatus.CONNECTING, VoiceConnectionStatus.RECONNECTING -> ConnectingAmber
        VoiceConnectionStatus.ERROR -> BroadcastRedAccent
        VoiceConnectionStatus.CLOSED -> Color(0xFF94A3B8)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = BroadcastPanelDark.copy(alpha = 0.96f),
            border = BorderStroke(
                1.4.dp,
                Brush.horizontalGradient(listOf(BroadcastRedAccent, BroadcastGoldAccent))
            ),
            shadowElevation = 16.dp,
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .fillMaxWidth()
                .widthIn(max = 490.dp)
                .testTag("voice_room_host_popup")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BroadcastGoldAccent.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = BroadcastGoldAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.voice_room_title),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Text(
                                    text = "$statusText • ${voiceState.speakers.size}/${voiceState.maxSpeakers}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusColor
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("voice_room_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_voice_room),
                            tint = Color(0xFFCBD5E1)
                        )
                    }
                }

                // Global Open / Close Toggle
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.05f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.voice_room_toggle_label),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = stringResource(
                                    if (voiceState.isRoomOpen) {
                                        R.string.voice_room_toggle_open_desc
                                    } else {
                                        R.string.voice_room_toggle_closed_desc
                                    }
                                ),
                                fontSize = 10.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = voiceState.isRoomOpen,
                            onCheckedChange = onToggleRoomOpen,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ConnectedGreen,
                                uncheckedThumbColor = Color(0xFFCBD5E1),
                                uncheckedTrackColor = Color(0xFF334155)
                            ),
                            modifier = Modifier.testTag("voice_room_global_switch")
                        )
                    }
                }

                // Signaling server Railway status (/voice-ws role: host)
                val signalingUrl = voiceState.voiceWsUrl.ifBlank { VoiceRoomUiState.DEFAULT_VOICE_WS_URL }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF0A0F18),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("voice_room_signaling_status_box")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.voice_room_signaling_label),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF94A3B8)
                            )
                            Text(
                                text = statusText,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = statusColor
                            )
                        }
                        Text(
                            text = signalingUrl,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Shareable /voice link strip
                val viewerLinkUrl = voiceState.voiceWebUrl.ifBlank { VoiceRoomUiState.DEFAULT_VOICE_WEB_URL }
                val copyViewerLink = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(
                        ClipData.newPlainText("DenzLiveStudio Voice Link", viewerLinkUrl)
                    )
                    copiedFeedback = true
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF0A0F18),
                    border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = copyViewerLink)
                        .testTag("voice_room_viewer_link_box")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.voice_room_link_label),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF94A3B8)
                            )
                            Text(
                                text = viewerLinkUrl,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TikTokCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        OutlinedButton(
                            onClick = copyViewerLink,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 34.dp)
                                .testTag("voice_room_copy_link_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(
                                    if (copiedFeedback) R.string.voice_room_link_copied else R.string.voice_room_copy_link
                                ),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (!voiceState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = voiceState.errorMessage,
                        fontSize = 10.5.sp,
                        color = Color(0xFFFCA5A5),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                // Speakers list
                if (voiceState.speakers.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (voiceState.isRoomOpen) {
                                    R.string.voice_room_empty_open
                                } else {
                                    R.string.voice_room_empty_closed
                                }
                            ),
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 156.dp)
                            .testTag("voice_room_speaker_list")
                    ) {
                        items(
                            items = voiceState.speakers,
                            key = { it.peerId }
                        ) { speaker ->
                            VoiceSpeakerRow(
                                speaker = speaker,
                                onToggleMute = { onToggleMuteSpeaker(speaker.peerId) },
                                onKick = { onKickSpeaker(speaker.peerId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceSpeakerRow(
    speaker: VoiceSpeakerUiState,
    onToggleMute: () -> Unit,
    onKick: () -> Unit
) {
    val isMuted = speaker.mutedByHost || speaker.selfMuted
    val subtitle = when {
        speaker.mutedByHost -> stringResource(R.string.voice_room_state_muted_host)
        speaker.selfMuted -> stringResource(R.string.voice_room_state_muted_self)
        speaker.isSpeaking -> stringResource(R.string.voice_room_state_speaking)
        else -> stringResource(R.string.voice_room_state_ready)
    }
    val subtitleColor = when {
        speaker.mutedByHost -> ConnectingAmber
        speaker.selfMuted -> Color(0xFF94A3B8)
        speaker.isSpeaking -> ConnectedGreen
        else -> Color(0xFFCBD5E1)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (speaker.isSpeaking && !isMuted) {
            ConnectedGreen.copy(alpha = 0.12f)
        } else {
            Color.White.copy(alpha = 0.045f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (speaker.isSpeaking && !isMuted) {
                ConnectedGreen.copy(alpha = 0.55f)
            } else {
                Color.White.copy(alpha = 0.08f)
            }
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
        ) {
            VoiceWaveformBars(
                isSpeaking = speaker.isSpeaking,
                audioLevel = speaker.audioLevel,
                isMuted = isMuted,
                barCount = 4,
                maxHeightDp = 18f
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "@${speaker.username}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (speaker.isSpeaking && !isMuted) BroadcastGoldAccent else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = subtitleColor,
                    maxLines = 1
                )
            }
            OutlinedButton(
                onClick = onToggleMute,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    if (speaker.mutedByHost) ConnectingAmber.copy(alpha = 0.7f) else ConnectedGreen.copy(alpha = 0.65f)
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (speaker.mutedByHost) {
                        ConnectingAmber.copy(alpha = 0.16f)
                    } else {
                        ConnectedGreen.copy(alpha = 0.12f)
                    },
                    contentColor = if (speaker.mutedByHost) ConnectingAmber else ConnectedGreen
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 32.dp)
                    .testTag("voice_mute_btn_${speaker.peerId}")
            ) {
                Icon(
                    imageVector = if (speaker.mutedByHost) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(
                        if (speaker.mutedByHost) R.string.voice_room_action_unmute else R.string.voice_room_action_mute
                    ),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            OutlinedButton(
                onClick = onKick,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, BroadcastRedAccent.copy(alpha = 0.65f)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = BroadcastRedAccent.copy(alpha = 0.14f),
                    contentColor = Color(0xFFFF8A80)
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 32.dp)
                    .testTag("voice_kick_btn_${speaker.peerId}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonRemove,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.voice_room_action_kick),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun VoiceWaveformBars(
    isSpeaking: Boolean,
    audioLevel: Float,
    isMuted: Boolean,
    barCount: Int = 4,
    maxHeightDp: Float = 18f
) {
    val transition = rememberInfiniteTransition(label = "voice_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_wave_phase"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.height(maxHeightDp.dp)
    ) {
        val clampedLevel = audioLevel.coerceIn(0f, 1f)
        repeat(barCount) { index ->
            val factor = when {
                isMuted || !isSpeaking -> 0.22f
                else -> {
                    val waveOffset = ((index * 0.31f + phase) % 1f)
                    val shaped = 0.35f + 0.65f * kotlin.math.sin(waveOffset * Math.PI).toFloat()
                    (0.28f + clampedLevel * 0.72f) * shaped
                }
            }
            val barH by animateDpAsState(
                targetValue = (maxHeightDp * factor).coerceIn(3f, maxHeightDp).dp,
                animationSpec = tween(durationMillis = 120),
                label = "voice_bar_$index"
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(barH)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        when {
                            isMuted -> Color(0xFF64748B)
                            isSpeaking -> ConnectedGreen
                            else -> Color(0xFF475569)
                        }
                    )
            )
        }
    }
}
