package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.NeuralTtsModelState
import com.example.audio.NeuralTtsStatus
import com.example.model.LiveStudioUiState
import com.example.model.StreamMode
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.LiveRed
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.TikTokRose

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreamSettingsBottomSheet(
    uiState: LiveStudioUiState,
    hasOverlayPermission: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onToggleTtsGreeting: (Boolean) -> Unit = {},
    onToggleTtsGift: (Boolean) -> Unit = {},
    onTestAiVoice: () -> Unit = {},
    neuralTtsStatus: NeuralTtsStatus = NeuralTtsStatus(),
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Boolean, Boolean, Boolean) -> Unit,
    onConnectWs: (String, String) -> Unit,
    onDisconnectWs: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var rtmpUrl by rememberSaveable { mutableStateOf(uiState.config.rtmpUrl) }
    var streamKey by rememberSaveable { mutableStateOf(uiState.config.streamKey) }
    var wsUrl by rememberSaveable { mutableStateOf(uiState.config.wsUrl) }
    var tiktokUsername by rememberSaveable { mutableStateOf(uiState.config.tiktokUsername) }
    var overlayText by rememberSaveable { mutableStateOf(uiState.config.overlayText) }
    var showStreamKey by rememberSaveable { mutableStateOf(false) }
    var gameModeEnabled by rememberSaveable(uiState.streamMode) {
        mutableStateOf(uiState.streamMode == StreamMode.GAME_SCREEN)
    }
    var floatingInteractionEnabled by rememberSaveable(uiState.config.isFloatingInteractionEnabled) {
        mutableStateOf(uiState.config.isFloatingInteractionEnabled)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = TikTokCyan,
        unfocusedBorderColor = StudioOutline,
        focusedLabelColor = TikTokCyan,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = TikTokCyan
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioCharcoal,
        contentColor = TextPrimary,
        modifier = Modifier.testTag("settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )

            OutlinedTextField(
                value = rtmpUrl,
                onValueChange = { rtmpUrl = it },
                label = { Text(stringResource(R.string.label_rtmp_url)) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rtmp_url_input")
            )

            OutlinedTextField(
                value = streamKey,
                onValueChange = { streamKey = it },
                label = { Text(stringResource(R.string.label_stream_key)) },
                singleLine = true,
                visualTransformation = if (showStreamKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(
                        onClick = { showStreamKey = !showStreamKey },
                        modifier = Modifier.testTag("toggle_stream_key_visibility")
                    ) {
                        Icon(
                            imageVector = if (showStreamKey) {
                                Icons.Rounded.VisibilityOff
                            } else {
                                Icons.Rounded.Visibility
                            },
                            contentDescription = stringResource(R.string.cd_toggle_stream_key),
                            tint = TextSecondary
                        )
                    }
                },
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stream_key_input")
            )

            OutlinedTextField(
                value = tiktokUsername,
                onValueChange = { tiktokUsername = it },
                label = { Text(stringResource(R.string.label_tiktok_username)) },
                placeholder = { Text(stringResource(R.string.placeholder_tiktok_username)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AlternateEmail,
                        contentDescription = null,
                        tint = TikTokCyan
                    )
                },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tiktok_username_input")
            )

            OutlinedTextField(
                value = wsUrl,
                onValueChange = { wsUrl = it },
                label = { Text(stringResource(R.string.label_ws_url)) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ws_url_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onConnectWs(wsUrl, tiktokUsername) },
                    border = BorderStroke(1.dp, TikTokCyan),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TikTokCyan),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("connect_ws_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_connect_ws))
                }

                OutlinedButton(
                    onClick = onDisconnectWs,
                    border = BorderStroke(1.dp, StudioOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("disconnect_ws_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LinkOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_disconnect_ws))
                }
            }

            OutlinedTextField(
                value = overlayText,
                onValueChange = { overlayText = it },
                label = { Text(stringResource(R.string.label_overlay_text)) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("overlay_text_input")
            )

            // Pengaturan Suara AI Natural (TTS Indonesia)
            Surface(
                color = StudioSurfaceElevated.copy(alpha = 0.72f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = if (neuralTtsStatus.isNeuralActive) ConnectedGreen else TikTokCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.webgame_tts_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = neuralTtsStatus.displayStatusLabel(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        neuralTtsStatus.isNeuralActive -> ConnectedGreen
                                        neuralTtsStatus.hasEngineError -> LiveRed
                                        neuralTtsStatus.modelState == NeuralTtsModelState.DOWNLOADING -> TikTokCyan
                                        else -> ConnectingAmber
                                    }
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onTestAiVoice,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TikTokCyan),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.webgame_btn_test_tts))
                        }
                    }

                    HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.label_tts_greeting),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = uiState.isTtsGreetingEnabled,
                            onCheckedChange = onToggleTtsGreeting,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioObsidian,
                                checkedTrackColor = TikTokCyan
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.webgame_tts_gift_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = uiState.isTtsGiftEnabled,
                            onCheckedChange = onToggleTtsGift,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioObsidian,
                                checkedTrackColor = GiftGold
                            )
                        )
                    }
                }
            }

            // Bagian Pengaturan Berbagi Layar (External Share Screen)
            Surface(
                color = StudioSurfaceElevated.copy(alpha = 0.72f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_game_mode_section")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenShare,
                            contentDescription = null,
                            tint = TikTokCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_game_mode_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.label_switch_screen_share_mode),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(R.string.label_switch_screen_share_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = gameModeEnabled,
                            onCheckedChange = { gameModeEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioObsidian,
                                checkedTrackColor = TikTokCyan,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = StudioObsidian
                            ),
                            modifier = Modifier.testTag("settings_game_mode_switch")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Status Izin Overlay",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            Surface(
                                color = if (hasOverlayPermission) {
                                    ConnectedGreen.copy(alpha = 0.18f)
                                } else {
                                    ConnectingAmber.copy(alpha = 0.18f)
                                },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    if (hasOverlayPermission) ConnectedGreen else ConnectingAmber
                                ),
                                modifier = Modifier.testTag("overlay_permission_status_badge")
                            ) {
                                Text(
                                    text = stringResource(
                                        if (hasOverlayPermission) R.string.overlay_status_active
                                        else R.string.overlay_status_inactive
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (hasOverlayPermission) ConnectedGreen else ConnectingAmber,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onRequestOverlayPermission,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (hasOverlayPermission) ConnectedGreen.copy(alpha = 0.65f) else TikTokCyan
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (hasOverlayPermission) ConnectedGreen else TikTokCyan
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("grant_overlay_permission_button")
                        ) {
                            Text(
                                text = stringResource(R.string.btn_grant_overlay_permission),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.label_switch_floating_interaction),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(R.string.label_switch_floating_interaction_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = floatingInteractionEnabled,
                            onCheckedChange = { floatingInteractionEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioObsidian,
                                checkedTrackColor = TikTokRose,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = StudioObsidian
                            ),
                            modifier = Modifier.testTag("settings_floating_overlay_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    onSave(
                        rtmpUrl,
                        streamKey,
                        wsUrl,
                        tiktokUsername,
                        overlayText,
                        true,
                        gameModeEnabled,
                        floatingInteractionEnabled
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TikTokRose,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_settings_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_save_connect),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
