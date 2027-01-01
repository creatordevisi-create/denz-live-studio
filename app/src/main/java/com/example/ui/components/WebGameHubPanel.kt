package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.NeuralTtsModelState
import com.example.audio.NeuralTtsStatus
import com.example.model.LiveStudioUiState
import com.example.model.SavedWebGame
import com.example.model.WebGameOrientation
import com.example.model.WebSocketStatus
import com.example.webgame.WebGameRegistry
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebGameHubPanel(
    uiState: LiveStudioUiState,
    onOpenUrl: (String) -> Unit,
    onOpenRegistryModule: (String) -> Unit = {},
    onOpenBridgeTester: () -> Unit,
    onOpenSavedGame: (SavedWebGame) -> Unit,
    onDeleteSavedGame: (String) -> Unit,
    onOpenSaveBookmarkDialog: () -> Unit,
    onOpenBridgeGuide: () -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleDesktopUa: (Boolean) -> Unit,
    onToggleTtsGreeting: (Boolean) -> Unit,
    onToggleTtsGift: (Boolean) -> Unit,
    onToggleTtsChatReply: (Boolean) -> Unit = {},
    onToggleTtsReadComment: (Boolean) -> Unit = {},
    onToggleTtsCta: (Boolean) -> Unit = {},
    onTestCtaVoice: () -> Unit = {},
    onTestAiVoice: () -> Unit,
    neuralTtsStatus: NeuralTtsStatus = NeuralTtsStatus(),
    onToggleNeuralTts: (Boolean) -> Unit = {},
    onDownloadNeuralModel: () -> Unit = {},
    onRedownloadNeuralModel: () -> Unit = {},
    onCancelNeuralDownload: () -> Unit = {},
    onDeleteNeuralModel: () -> Unit = {},
    onRefreshApkGames: () -> Unit = {},
    onLaunchApkGame: (com.example.apkgames.InstalledGameApp, Boolean) -> Unit = { _, _ -> },
    onToggleApkFavorite: (String) -> Unit = {},
    onToggleApkHidden: (String) -> Unit = {},
    onRestoreApkHidden: () -> Unit = {},
    onAddManualApkPackage: (String, String) -> Unit = { _, _ -> },
    onToggleApkShowNonGames: (Boolean) -> Unit = {},
    onToggleApkKeepForegroundTts: (Boolean) -> Unit = {},
    onToggleApkShareScreenHint: (Boolean) -> Unit = {},
    onStopBackgroundTts: () -> Unit = {},
    onOpenWsStatusPanel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val webState = uiState.webGame
    var urlInput by rememberSaveable { mutableStateOf(webState.activeUrl.orEmpty()) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = TikTokCyan,
        unfocusedBorderColor = StudioOutline,
        focusedLabelColor = TikTokCyan,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = TikTokCyan
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF10192D),
                        StudioObsidian,
                        Color(0xFF070A11)
                    )
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 104.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero card: launch any Web Live Game URL
        Surface(
            color = StudioCharcoal.copy(alpha = 0.94f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("webgame_hub_hero")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(TikTokCyan.copy(alpha = 0.25f), TikTokRose.copy(alpha = 0.22f))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = TikTokCyan,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.webgame_hub_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.webgame_hub_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text(stringResource(R.string.webgame_url_label)) },
                    placeholder = { Text(stringResource(R.string.webgame_url_placeholder)) },
                    singleLine = true,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = { onOpenUrl(urlInput) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("webgame_url_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onOpenUrl(urlInput) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TikTokCyan,
                            contentColor = StudioObsidian
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("webgame_open_url_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.webgame_btn_open),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenBridgeTester,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GiftGold),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("webgame_open_tester_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sensors,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.webgame_btn_tester),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        // Multi-Game Web Hub catalog (PJL Simulator, Running Race, Tug-of-War, Bridge Tester + custom slot)
        val modules = WebGameRegistry.catalog(webState.moduleUrlOverrides)
        Surface(
            color = StudioCharcoal.copy(alpha = 0.92f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, StudioOutline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("webgame_registry_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.webgame_hub_registry_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.webgame_hub_registry_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                modules.forEach { module ->
                    val isActive = webState.activeGameId == module.id
                    val accent = when {
                        isActive -> ConnectedGreen
                        module.isBuiltInLocal -> GiftGold
                        module.isReadyToLaunch -> TikTokCyan
                        else -> ConnectingAmber
                    }
                    Surface(
                        color = StudioSurfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (isActive) ConnectedGreen.copy(alpha = 0.8f) else StudioOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenRegistryModule(module.id) }
                            .testTag("webgame_module_${module.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = module.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${module.category} • ${if (module.defaultOrientation == WebGameOrientation.LANDSCAPE) "Lanskap" else "Potret"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accent.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = when {
                                        isActive -> stringResource(R.string.webgame_hub_badge_active)
                                        module.isReadyToLaunch -> stringResource(R.string.webgame_hub_badge_ready)
                                        else -> stringResource(R.string.webgame_hub_badge_setup)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onOpenSaveBookmarkDialog,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TikTokCyan),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("webgame_add_custom_slot_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.webgame_hub_btn_add_slot),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        // Installed APK Game Launcher right below Multi-Game Web Hub
        ApkGameLauncherCard(
            apkState = uiState.apkLauncher,
            onRefresh = onRefreshApkGames,
            onLaunchApp = onLaunchApkGame,
            onToggleFavorite = onToggleApkFavorite,
            onToggleHidden = onToggleApkHidden,
            onRestoreHidden = onRestoreApkHidden,
            onAddManualPackage = onAddManualApkPackage,
            onToggleShowNonGames = onToggleApkShowNonGames,
            onToggleKeepForegroundTts = onToggleApkKeepForegroundTts,
            onToggleShareScreenHint = onToggleApkShareScreenHint,
            onStopBackgroundTts = onStopBackgroundTts,
            modifier = Modifier.fillMaxWidth()
        )

        // Quick display & compatibility settings
        Surface(
            color = StudioCharcoal.copy(alpha = 0.9f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, StudioOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.webgame_section_display),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    OutlinedButton(
                        onClick = onOpenBridgeGuide,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TikTokCyan),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("webgame_bridge_guide_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.webgame_btn_guide),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = webState.orientation == WebGameOrientation.LANDSCAPE,
                        onClick = onToggleOrientation,
                        label = {
                            Text(
                                if (webState.orientation == WebGameOrientation.LANDSCAPE) {
                                    stringResource(R.string.webgame_orientation_landscape)
                                } else {
                                    stringResource(R.string.webgame_orientation_portrait)
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ScreenRotation,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = StudioObsidian,
                            labelColor = TextPrimary,
                            selectedContainerColor = TikTokCyan.copy(alpha = 0.22f),
                            selectedLabelColor = TikTokCyan,
                            selectedLeadingIconColor = TikTokCyan
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("webgame_orientation_chip")
                    )

                    FilterChip(
                        selected = webState.useDesktopUserAgent,
                        onClick = { onToggleDesktopUa(!webState.useDesktopUserAgent) },
                        label = { Text(stringResource(R.string.webgame_desktop_ua)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.DesktopWindows,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = StudioObsidian,
                            labelColor = TextPrimary,
                            selectedContainerColor = GiftGold.copy(alpha = 0.22f),
                            selectedLabelColor = GiftGold,
                            selectedLeadingIconColor = GiftGold
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("webgame_desktop_ua_chip")
                    )
                }

                HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))

                // Live WebSocket health corner badge (tappable for details / retry)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WsConnectionCornerBadge(
                        health = uiState.wsHealth,
                        onClick = onOpenWsStatusPanel
                    )
                    Text(
                        text = "${webState.bridgeStats.totalBridged} evt",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Natural AI Voice (TTS) Card - preserved feature
        Surface(
            color = StudioCharcoal.copy(alpha = 0.9f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, StudioOutline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("webgame_tts_card")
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
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = if (neuralTtsStatus.isNeuralActive) ConnectedGreen else TikTokCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        val ttsStatusColor = when {
                            neuralTtsStatus.isNeuralActive -> ConnectedGreen
                            neuralTtsStatus.hasEngineError -> LiveRed
                            neuralTtsStatus.modelState == NeuralTtsModelState.DOWNLOADING -> TikTokCyan
                            neuralTtsStatus.modelState == NeuralTtsModelState.READY &&
                                neuralTtsStatus.isNeuralEnabled &&
                                !neuralTtsStatus.isNeuralActive -> ConnectingAmber
                            else -> TikTokCyan
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.webgame_tts_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = neuralTtsStatus.displayStatusLabel(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ttsStatusColor,
                                modifier = Modifier.testTag("webgame_tts_status_label")
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onTestAiVoice,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TikTokCyan),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("webgame_test_tts_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.webgame_btn_test_tts),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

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
                        ),
                        modifier = Modifier.testTag("hub_tts_greeting_switch")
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
                        ),
                        modifier = Modifier.testTag("hub_tts_gift_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.webgame_tts_chat_reply_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = uiState.isTtsChatReplyEnabled,
                        onCheckedChange = onToggleTtsChatReply,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StudioObsidian,
                            checkedTrackColor = TikTokCyan
                        ),
                        modifier = Modifier.testTag("hub_tts_chat_reply_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.webgame_tts_read_comment_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = uiState.isTtsReadCommentEnabled,
                        onCheckedChange = onToggleTtsReadComment,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StudioObsidian,
                            checkedTrackColor = TikTokCyan
                        ),
                        modifier = Modifier.testTag("hub_tts_read_comment_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = stringResource(R.string.webgame_tts_cta_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.webgame_tts_cta_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = uiState.isTtsCtaEnabled,
                        onCheckedChange = onToggleTtsCta,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StudioObsidian,
                            checkedTrackColor = GiftGold
                        ),
                        modifier = Modifier.testTag("hub_tts_cta_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.webgame_tts_priority_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    OutlinedButton(
                        onClick = onTestCtaVoice,
                        border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("hub_tts_test_cta_button")
                    ) {
                        Text(
                            text = stringResource(R.string.webgame_tts_btn_test_cta),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = GiftGold
                        )
                    }
                }

                HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))

                NeuralTtsSettingsCard(
                    neuralTtsStatus = neuralTtsStatus,
                    onToggleNeuralTts = onToggleNeuralTts,
                    onDownloadNeuralModel = onDownloadNeuralModel,
                    onRedownloadNeuralModel = onRedownloadNeuralModel,
                    onCancelNeuralDownload = onCancelNeuralDownload,
                    onDeleteNeuralModel = onDeleteNeuralModel
                )
            }
        }

        // Saved Web Games / Bookmarks
        Surface(
            color = StudioCharcoal.copy(alpha = 0.9f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, StudioOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.webgame_saved_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    OutlinedButton(
                        onClick = onOpenSaveBookmarkDialog,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudioOutline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TikTokCyan),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("webgame_add_bookmark_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.webgame_btn_save),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                if (webState.savedGames.isEmpty()) {
                    Text(
                        text = stringResource(R.string.webgame_saved_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    webState.savedGames.forEach { game ->
                        Surface(
                            color = StudioSurfaceElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, StudioOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSavedGame(game) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = game.title,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = game.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TikTokCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteSavedGame(game.id) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.webgame_cd_delete_bookmark),
                                        tint = TextSecondary,
                                        modifier = Modifier.size(20.dp)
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
