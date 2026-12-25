package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.NeuralTtsModelState
import com.example.audio.NeuralTtsStatus
import com.example.game.RaceGameSettings
import com.example.game.RaceRegistrationMode
import com.example.game.raceMaxParticipantOptions
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.GiftAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.LiveRed
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.TikTokRose
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RaceGameSettingsSheet(
    settings: RaceGameSettings,
    onSave: (RaceGameSettings) -> Unit,
    onDismiss: () -> Unit,
    onSimulateFollowOnly: () -> Unit,
    onSimulateRunnerJoin: () -> Unit,
    onSimulateTapLike: () -> Unit,
    onSimulateBoost1: () -> Unit,
    onSimulateBoost2: () -> Unit,
    onSimulateRocket: () -> Unit,
    neuralTtsStatus: NeuralTtsStatus = NeuralTtsStatus(),
    onToggleNeuralTts: (Boolean) -> Unit = {},
    onDownloadNeuralModel: () -> Unit = {},
    onRedownloadNeuralModel: () -> Unit = {},
    onCancelNeuralDownload: () -> Unit = {},
    onDeleteNeuralModel: () -> Unit = {},
    onTestNeuralTts: (Float) -> Unit = {},
    onNeuralTtsVolumeChange: (Float) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var registrationMode by rememberSaveable(settings) { mutableStateOf(settings.registrationMode) }
    var entryGift by rememberSaveable(settings) { mutableStateOf(settings.entryGiftName) }
    var boost1Gift by rememberSaveable(settings) { mutableStateOf(settings.boost1GiftName) }
    var boost1Duration by rememberSaveable(settings) { mutableStateOf(settings.boost1DurationSeconds.toString()) }
    var boost1Multiplier by rememberSaveable(settings) { mutableStateOf(settings.boost1SpeedMultiplier.toString()) }
    var boost2Gift by rememberSaveable(settings) { mutableStateOf(settings.boost2GiftName) }
    var boost2Duration by rememberSaveable(settings) { mutableStateOf(settings.boost2DurationSeconds.toString()) }
    var boost2Multiplier by rememberSaveable(settings) { mutableStateOf(settings.boost2SpeedMultiplier.toString()) }
    var rocketGift by rememberSaveable(settings) { mutableStateOf(settings.rocketGiftName) }
    var rocketStun by rememberSaveable(settings) { mutableStateOf(settings.rocketStunDurationSeconds.toString()) }
    var rocketKnockback by rememberSaveable(settings) { mutableStateOf(settings.rocketKnockbackPercent.toString()) }
    var raceMinutes by rememberSaveable(settings) { mutableStateOf(settings.raceDurationMinutes.toString()) }
    var maxPerRound by rememberSaveable(settings) { mutableStateOf(settings.maxParticipantsPerRound) }
    var includeHostRunner by rememberSaveable(settings) { mutableStateOf(settings.includeHostRunner) }
    var showLeaderboardTicker by rememberSaveable(settings) { mutableStateOf(settings.showLeaderboardTicker) }
    var showCommentsPanel by rememberSaveable(settings) { mutableStateOf(settings.showCommentsPanel) }
    var isSoundMuted by rememberSaveable(settings) { mutableStateOf(settings.isSoundMuted) }
    var bgmVolume by rememberSaveable(settings) { mutableFloatStateOf(settings.bgmVolume) }
    var sfxVolume by rememberSaveable(settings) { mutableFloatStateOf(settings.sfxVolume) }
    var ttsVolume by rememberSaveable(settings) { mutableFloatStateOf(settings.ttsVolume) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = TikTokCyan,
        unfocusedBorderColor = StudioOutline,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = TikTokCyan,
        unfocusedLabelColor = TextSecondary,
        cursorColor = TikTokCyan
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioCharcoal,
        contentColor = TextPrimary,
        modifier = Modifier.testTag("race_settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.race_settings_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.race_settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_settings),
                        tint = TextSecondary
                    )
                }
            }

            // Mode Pendaftaran Peserta (Auto-Join vs Syarat Ketat)
            SlotSectionCard(
                icon = Icons.Rounded.HowToReg,
                title = stringResource(R.string.race_slot_registration_mode_title),
                accent = ConnectedGreen
            ) {
                val effectiveEntry = entryGift.trim().ifBlank { "Love Oren" }
                RegistrationModeOptionCard(
                    title = stringResource(R.string.race_mode_auto_join_title),
                    description = stringResource(R.string.race_mode_auto_join_desc),
                    selected = registrationMode == RaceRegistrationMode.AUTO_JOIN,
                    accent = ConnectedGreen,
                    testTag = "race_mode_option_auto_join",
                    onClick = { registrationMode = RaceRegistrationMode.AUTO_JOIN }
                )
                RegistrationModeOptionCard(
                    title = stringResource(R.string.race_mode_strict_title, effectiveEntry),
                    description = stringResource(R.string.race_mode_strict_desc, effectiveEntry),
                    selected = registrationMode == RaceRegistrationMode.STRICT_FOLLOW_GIFT,
                    accent = GiftAmber,
                    testTag = "race_mode_option_strict",
                    onClick = { registrationMode = RaceRegistrationMode.STRICT_FOLLOW_GIFT }
                )
            }

            // Slot Gift Daftar / Tiket Masuk
            SlotSectionCard(
                icon = Icons.Rounded.CardGiftcard,
                title = stringResource(R.string.race_slot_entry_title),
                accent = TikTokRose
            ) {
                OutlinedTextField(
                    value = entryGift,
                    onValueChange = { entryGift = it },
                    label = { Text(stringResource(R.string.race_label_entry_gift)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("race_input_entry_gift")
                )
            }

            // Slot Gift Boost 1
            SlotSectionCard(
                icon = Icons.Rounded.Bolt,
                title = stringResource(R.string.race_slot_boost1_title),
                accent = GiftGold
            ) {
                OutlinedTextField(
                    value = boost1Gift,
                    onValueChange = { boost1Gift = it },
                    label = { Text(stringResource(R.string.race_label_gift_name)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = boost1Duration,
                        onValueChange = { boost1Duration = it.filter { ch -> ch.isDigit() } },
                        label = { Text(stringResource(R.string.race_label_duration_sec)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = boost1Multiplier,
                        onValueChange = { boost1Multiplier = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(stringResource(R.string.race_label_multiplier)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Slot Gift Boost 2
            SlotSectionCard(
                icon = Icons.Rounded.Bolt,
                title = stringResource(R.string.race_slot_boost2_title),
                accent = GiftAmber
            ) {
                OutlinedTextField(
                    value = boost2Gift,
                    onValueChange = { boost2Gift = it },
                    label = { Text(stringResource(R.string.race_label_gift_name)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = boost2Duration,
                        onValueChange = { boost2Duration = it.filter { ch -> ch.isDigit() } },
                        label = { Text(stringResource(R.string.race_label_duration_sec)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = boost2Multiplier,
                        onValueChange = { boost2Multiplier = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(stringResource(R.string.race_label_multiplier)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Slot Gift Bom / Roket
            SlotSectionCard(
                icon = Icons.Rounded.RocketLaunch,
                title = stringResource(R.string.race_slot_rocket_title),
                accent = LiveRed
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = rocketGift,
                        onValueChange = { rocketGift = it },
                        label = { Text(stringResource(R.string.race_label_rocket_gift)) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = rocketStun,
                        onValueChange = { rocketStun = it.filter { ch -> ch.isDigit() } },
                        label = { Text(stringResource(R.string.race_label_stun_sec)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier.weight(0.85f)
                    )
                    OutlinedTextField(
                        value = rocketKnockback,
                        onValueChange = { rocketKnockback = it.filter { ch -> ch.isDigit() } },
                        label = { Text(stringResource(R.string.race_label_rocket_knockback)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("race_input_rocket_knockback")
                    )
                }
            }

            // Durasi Lomba
            SlotSectionCard(
                icon = Icons.Rounded.Timer,
                title = stringResource(R.string.race_slot_duration_title),
                accent = TikTokCyan
            ) {
                OutlinedTextField(
                    value = raceMinutes,
                    onValueChange = { raceMinutes = it.filter { ch -> ch.isDigit() } },
                    label = { Text(stringResource(R.string.race_label_duration_min)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Batas Maksimal Peserta per Ronde (Opsional Kloter)
            SlotSectionCard(
                icon = Icons.Rounded.Groups,
                title = stringResource(R.string.race_slot_max_runners_title),
                accent = ConnectedGreen
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    raceMaxParticipantOptions.forEach { option ->
                        val isSelected = maxPerRound == option
                        val label = if (option == 0) {
                            stringResource(R.string.race_max_runners_unlimited)
                        } else {
                            option.toString()
                        }
                        OutlinedButton(
                            onClick = { maxPerRound = option },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.6.dp else 1.dp,
                                color = if (isSelected) ConnectedGreen else StudioOutline
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isSelected) {
                                    ConnectedGreen.copy(alpha = 0.22f)
                                } else {
                                    Color.Transparent
                                },
                                contentColor = if (isSelected) ConnectedGreen else TextPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("race_max_runners_option_$option")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.race_max_runners_helper),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            // Opsi Pelari Boss / Host Streamer
            SlotSectionCard(
                icon = Icons.Rounded.Stars,
                title = "Pelari Boss / Host",
                accent = LiveRed
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Ikutkan Host (@deni.ginanjar)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Otomatis ikut setiap ronde dengan kecepatan stabil, kebal eliminasi Tribun, dan tanpa memakai slot Top 10 penonton.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = includeHostRunner,
                        onCheckedChange = { includeHostRunner = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StudioCharcoal,
                            checkedTrackColor = GiftGold
                        ),
                        modifier = Modifier.testTag("race_switch_include_host")
                    )
                }
            }

            // Opsi Klasemen Live Berjalan (Ticker)
            SlotSectionCard(
                icon = Icons.Rounded.Leaderboard,
                title = stringResource(R.string.race_slot_ticker_title),
                accent = GiftGold
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.race_label_show_ticker),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.race_label_show_ticker_desc),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = showLeaderboardTicker,
                        onCheckedChange = { showLeaderboardTicker = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StudioCharcoal,
                            checkedTrackColor = GiftGold
                        ),
                        modifier = Modifier.testTag("race_switch_show_ticker")
                    )
                }
                HorizontalDivider(
                    color = StudioOutline.copy(alpha = 0.45f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.race_label_show_comments),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.race_label_show_comments_desc),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = showCommentsPanel,
                        onCheckedChange = { showCommentsPanel = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StudioCharcoal,
                            checkedTrackColor = TikTokCyan
                        ),
                        modifier = Modifier.testTag("race_switch_show_comments")
                    )
                }
            }

            // Pengaturan Audio Game (Backsound & SFX)
            SlotSectionCard(
                icon = if (isSoundMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                title = stringResource(R.string.race_slot_audio_title),
                accent = TikTokCyan
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.race_label_mute_audio),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                    )
                    Switch(
                        checked = isSoundMuted,
                        onCheckedChange = { isSoundMuted = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StudioCharcoal,
                            checkedTrackColor = LiveRed
                        ),
                        modifier = Modifier.testTag("race_switch_mute_audio")
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(
                            R.string.race_label_bgm_volume,
                            (bgmVolume * 100f).roundToInt()
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSoundMuted) TextSecondary else TextPrimary
                    )
                    Slider(
                        value = bgmVolume,
                        onValueChange = { bgmVolume = it },
                        enabled = !isSoundMuted,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = TikTokCyan,
                            activeTrackColor = TikTokCyan
                        ),
                        modifier = Modifier.testTag("race_slider_bgm_volume")
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(
                            R.string.race_label_sfx_volume,
                            (sfxVolume * 100f).roundToInt()
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSoundMuted) TextSecondary else TextPrimary
                    )
                    Slider(
                        value = sfxVolume,
                        onValueChange = { sfxVolume = it },
                        enabled = !isSoundMuted,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = GiftGold,
                            activeTrackColor = GiftGold
                        ),
                        modifier = Modifier.testTag("race_slider_sfx_volume")
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(
                                R.string.race_label_tts_volume,
                                (ttsVolume * 100f).roundToInt()
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSoundMuted) TextSecondary else TextPrimary,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        OutlinedButton(
                            onClick = { onTestNeuralTts(ttsVolume) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ConnectedGreen.copy(alpha = 0.85f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = ConnectedGreen.copy(alpha = 0.14f),
                                contentColor = ConnectedGreen
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("race_btn_test_tts_voice")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.race_btn_test_voice),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Slider(
                        value = ttsVolume,
                        onValueChange = {
                            ttsVolume = it
                            onNeuralTtsVolumeChange(it)
                        },
                        enabled = !isSoundMuted,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = ConnectedGreen,
                            activeTrackColor = ConnectedGreen
                        ),
                        modifier = Modifier.testTag("race_slider_tts_volume")
                    )

                    val testMsg = neuralTtsStatus.testStatusMessage
                    if (!testMsg.isNullOrBlank()) {
                        val statusColor = when {
                            neuralTtsStatus.isTestError -> LiveRed
                            neuralTtsStatus.isTestPlaying -> TikTokCyan
                            else -> ConnectedGreen
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("race_tts_test_status")
                        ) {
                            Text(
                                text = testMsg,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.race_audio_raw_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            // Mesin Suara Neural Offline (Sherpa-ONNX + Fallback Android TTS)
            NeuralTtsSettingsCard(
                neuralTtsStatus = neuralTtsStatus,
                onToggleNeuralTts = onToggleNeuralTts,
                onDownloadNeuralModel = onDownloadNeuralModel,
                onRedownloadNeuralModel = onRedownloadNeuralModel,
                onCancelNeuralDownload = onCancelNeuralDownload,
                onDeleteNeuralModel = onDeleteNeuralModel
            )

            // Simpan Pengaturan
            Button(
                onClick = {
                    onSave(
                        RaceGameSettings(
                            registrationMode = registrationMode,
                            entryGiftName = entryGift,
                            boost1GiftName = boost1Gift,
                            boost1DurationSeconds = boost1Duration.toIntOrNull() ?: 8,
                            boost1SpeedMultiplier = boost1Multiplier.toFloatOrNull() ?: 2.0f,
                            boost2GiftName = boost2Gift,
                            boost2DurationSeconds = boost2Duration.toIntOrNull() ?: 15,
                            boost2SpeedMultiplier = boost2Multiplier.toFloatOrNull() ?: 3.2f,
                            rocketGiftName = rocketGift,
                            rocketStunDurationSeconds = rocketStun.toIntOrNull() ?: 4,
                            rocketKnockbackPercent = rocketKnockback.toIntOrNull() ?: 12,
                            raceDurationMinutes = raceMinutes.toIntOrNull() ?: 5,
                            totalLaps = settings.totalLaps,
                            maxParticipantsPerRound = maxPerRound,
                            includeHostRunner = includeHostRunner,
                            showLeaderboardTicker = showLeaderboardTicker,
                            showCommentsPanel = showCommentsPanel,
                            bgmVolume = bgmVolume,
                            sfxVolume = sfxVolume,
                            ttsVolume = ttsVolume,
                            isSoundMuted = isSoundMuted
                        )
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ConnectedGreen,
                    contentColor = StudioCharcoal
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("race_save_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.race_btn_save_settings),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            HorizontalDivider(color = StudioOutline)

            // Tombol Simulasi Cepat untuk Uji Coba
            Text(
                text = stringResource(R.string.race_sim_section_title),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = TextSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SimChipButton(
                    label = stringResource(R.string.race_sim_follow_only),
                    borderColor = StudioOutline,
                    contentColor = TextPrimary,
                    onClick = onSimulateFollowOnly
                )
                SimChipButton(
                    label = stringResource(R.string.race_sim_join_runner),
                    borderColor = TikTokCyan,
                    contentColor = TikTokCyan,
                    onClick = onSimulateRunnerJoin
                )
                SimChipButton(
                    label = stringResource(R.string.race_sim_like),
                    borderColor = TikTokRose,
                    contentColor = TikTokRose,
                    onClick = onSimulateTapLike
                )
                SimChipButton(
                    label = stringResource(R.string.race_sim_boost1),
                    borderColor = GiftGold,
                    contentColor = GiftGold,
                    onClick = onSimulateBoost1
                )
                SimChipButton(
                    label = stringResource(R.string.race_sim_boost2),
                    borderColor = GiftAmber,
                    contentColor = GiftAmber,
                    onClick = onSimulateBoost2
                )
                SimChipButton(
                    label = stringResource(R.string.race_sim_rocket),
                    borderColor = LiveRed,
                    contentColor = LiveRed,
                    onClick = onSimulateRocket
                )
            }
        }
    }
}

@Composable
private fun SlotSectionCard(
    icon: ImageVector,
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            content()
        }
    }
}

@Composable
private fun SimChipButton(
    label: String,
    borderColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun RegistrationModeOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else StudioCharcoal.copy(alpha = 0.65f),
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) accent else StudioOutline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = if (selected) "✓ $title" else title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) accent else TextPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
internal fun NeuralTtsSettingsCard(
    neuralTtsStatus: NeuralTtsStatus,
    onToggleNeuralTts: (Boolean) -> Unit,
    onDownloadNeuralModel: () -> Unit,
    onRedownloadNeuralModel: () -> Unit,
    onCancelNeuralDownload: () -> Unit,
    onDeleteNeuralModel: () -> Unit,
    modifier: Modifier = Modifier
) {
    SlotSectionCard(
        icon = Icons.Rounded.RecordVoiceOver,
        title = stringResource(R.string.race_slot_neural_tts_title),
        accent = TikTokCyan,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = neuralTtsStatus.activeEngineLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = when {
                    neuralTtsStatus.isNeuralActive -> ConnectedGreen
                    neuralTtsStatus.hasEngineError -> LiveRed
                    else -> GiftGold
                },
                modifier = Modifier.weight(1f)
            )
            if (neuralTtsStatus.modelState == NeuralTtsModelState.READY) {
                Switch(
                    checked = neuralTtsStatus.isNeuralEnabled,
                    onCheckedChange = onToggleNeuralTts,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioCharcoal,
                        checkedTrackColor = ConnectedGreen
                    ),
                    modifier = Modifier.testTag("race_switch_neural_tts")
                )
            }
        }

        Text(
            text = neuralTtsStatus.statusDetail,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )

        when (neuralTtsStatus.modelState) {
            NeuralTtsModelState.NOT_DOWNLOADED, NeuralTtsModelState.ERROR -> {
                Button(
                    onClick = onDownloadNeuralModel,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TikTokCyan,
                        contentColor = StudioCharcoal
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("race_btn_download_tts_model")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.race_btn_download_tts_model),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            NeuralTtsModelState.DOWNLOADING -> {
                LinearProgressIndicator(
                    progress = { neuralTtsStatus.downloadProgress.coerceIn(0f, 1f) },
                    color = TikTokCyan,
                    trackColor = StudioOutline,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = onCancelNeuralDownload,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, LiveRed),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LiveRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("race_btn_cancel_tts_download")
                ) {
                    Text(
                        text = stringResource(R.string.race_btn_cancel_tts_download),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            NeuralTtsModelState.READY -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.race_label_neural_tts_switch),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (neuralTtsStatus.hasEngineError) {
                        OutlinedButton(
                            onClick = onRedownloadNeuralModel,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, TikTokCyan),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TikTokCyan),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("race_btn_redownload_tts_model")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.race_btn_redownload_tts_model),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onDeleteNeuralModel,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StudioOutline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("race_btn_delete_tts_model")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.race_btn_delete_tts_model),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.race_label_neural_tts_hint),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}

