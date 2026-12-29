package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.NeuralTtsModelState
import com.example.audio.NeuralTtsStatus
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.LiveRed
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan

@Composable
fun NeuralTtsSettingsCard(
    neuralTtsStatus: NeuralTtsStatus,
    onToggleNeuralTts: (Boolean) -> Unit,
    onDownloadNeuralModel: () -> Unit,
    onRedownloadNeuralModel: () -> Unit,
    onCancelNeuralDownload: () -> Unit,
    onDeleteNeuralModel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, StudioOutline),
        modifier = modifier.fillMaxWidth()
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        tint = ConnectedGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.tts_slot_neural_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (neuralTtsStatus.isNeuralActive) {
                        ConnectedGreen.copy(alpha = 0.2f)
                    } else {
                        TikTokCyan.copy(alpha = 0.16f)
                    }
                ) {
                    Text(
                        text = neuralTtsStatus.activeEngineLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (neuralTtsStatus.isNeuralActive) ConnectedGreen else TikTokCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = neuralTtsStatus.statusDetail,
                style = MaterialTheme.typography.bodySmall,
                color = if (neuralTtsStatus.hasEngineError) LiveRed else TextSecondary
            )

            neuralTtsStatus.testStatusMessage?.let { testMsg ->
                Text(
                    text = testMsg,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (neuralTtsStatus.isTestError) LiveRed else ConnectedGreen
                )
            }

            HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = stringResource(R.string.tts_label_neural_switch),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.tts_label_neural_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = neuralTtsStatus.isNeuralEnabled,
                    onCheckedChange = onToggleNeuralTts,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioCharcoal,
                        checkedTrackColor = ConnectedGreen
                    )
                )
            }

            when (neuralTtsStatus.modelState) {
                NeuralTtsModelState.DOWNLOADING -> {
                    LinearProgressIndicator(
                        progress = { neuralTtsStatus.downloadProgress.coerceIn(0f, 1f) },
                        color = TikTokCyan,
                        trackColor = StudioOutline,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = onCancelNeuralDownload,
                        border = BorderStroke(1.dp, LiveRed.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LiveRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.tts_btn_cancel_download))
                    }
                }

                NeuralTtsModelState.READY -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRedownloadNeuralModel,
                            border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TikTokCyan),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.tts_btn_redownload_model))
                        }
                        OutlinedButton(
                            onClick = onDeleteNeuralModel,
                            border = BorderStroke(1.dp, LiveRed.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LiveRed),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.tts_btn_delete_model))
                        }
                    }
                }

                NeuralTtsModelState.NOT_DOWNLOADED,
                NeuralTtsModelState.ERROR -> {
                    OutlinedButton(
                        onClick = onDownloadNeuralModel,
                        border = BorderStroke(1.dp, ConnectedGreen.copy(alpha = 0.8f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ConnectedGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.tts_btn_download_model))
                    }
                }
            }
        }
    }
}
