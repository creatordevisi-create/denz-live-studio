package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.EventTelemetryState
import com.example.model.WebSocketStatus
import com.example.model.WsConnectionHealth
import com.example.model.WsErrorKind
import com.example.model.WsLogEntry
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.LiveRed
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan

@Composable
fun WsConnectionCornerBadge(
    health: WsConnectionHealth,
    waitingForRoomEvents: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (accent, text) = when (health.status) {
        WebSocketStatus.CONNECTED -> {
            if (waitingForRoomEvents) {
                ConnectingAmber to "WS OK · Tunggu event"
            } else {
                val ms = health.latencyMs?.let { " • ${it}ms" }.orEmpty()
                ConnectedGreen to "Terhubung$ms"
            }
        }
        WebSocketStatus.RECONNECTING -> {
            val attempt = if (health.reconnectAttempt > 0) " #${health.reconnectAttempt}" else ""
            val delay = if (health.nextRetryDelaySec > 0) " (${health.nextRetryDelaySec}d)" else ""
            ConnectingAmber to "Menyambung$attempt$delay"
        }
        WebSocketStatus.CONNECTING -> ConnectingAmber to "Menghubungkan…"
        WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> {
            val reason = health.shortReason.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
            LiveRed to "Terputus$reason"
        }
    }

    val cd = stringResource(R.string.ws_cd_status_badge)
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = StudioObsidian.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.72f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = cd }
            .testTag("ws_connection_corner_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun WsDisconnectWarningBanner(
    health: WsConnectionHealth,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reason = health.shortReason.ifBlank {
        when (health.errorKind) {
            WsErrorKind.DNS_RESOLVE -> "DNS gagal resolve"
            WsErrorKind.TLS_CONNECT -> "TLS/IP:443 gagal"
            WsErrorKind.TIMEOUT -> "Timeout koneksi"
            WsErrorKind.BACKGROUND_DISCONNECT -> "Terputus di background"
            WsErrorKind.NETWORK_LOST -> "Jaringan HP hilang"
            else -> "Koneksi terputus"
        }
    }
    Surface(
        color = LiveRed.copy(alpha = 0.18f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, LiveRed.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ws_disconnect_warning_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = LiveRed,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.ws_panel_offline_warning, reason),
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onRetry,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ws_warning_retry_button")
            ) {
                Text(
                    text = stringResource(R.string.ws_btn_retry),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = TikTokCyan
                )
            }
        }
    }
}

@Composable
fun WsConnectionStatusDialog(
    health: WsConnectionHealth,
    logs: List<WsLogEntry>,
    telemetry: EventTelemetryState = EventTelemetryState(),
    onResetTelemetry: (() -> Unit)? = null,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = when (health.status) {
        WebSocketStatus.CONNECTED -> ConnectedGreen
        WebSocketStatus.CONNECTING, WebSocketStatus.RECONNECTING -> ConnectingAmber
        WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> LiveRed
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioCharcoal,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = stringResource(R.string.ws_panel_title),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = when (health.status) {
                        WebSocketStatus.CONNECTED -> "Status: Terhubung"
                        WebSocketStatus.CONNECTING -> "Status: Menghubungkan…"
                        WebSocketStatus.RECONNECTING -> "Status: Menyambung ulang"
                        WebSocketStatus.ERROR -> "Status: Gagal"
                        WebSocketStatus.DISCONNECTED -> "Status: Terputus"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accent
                )

                val listenerColor = when {
                    telemetry.isBoundToForegroundService -> ConnectedGreen
                    telemetry.activeListenerOwner == "Studio" -> TikTokCyan
                    else -> ConnectingAmber
                }
                Surface(
                    color = listenerColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, listenerColor.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("ws_listener_owner_badge")
                ) {
                    Text(
                        text = stringResource(R.string.ws_panel_listener_label, telemetry.activeListenerOwner),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = listenerColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.ws_panel_priority_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )

                if (health.latencyMs != null) {
                    Text(
                        text = stringResource(R.string.ws_panel_latency, health.latencyMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
                if (health.status == WebSocketStatus.CONNECTED && telemetry.isWaitingForRoomEvents) {
                    Text(
                        text = stringResource(R.string.ws_panel_waiting_room_events),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ConnectingAmber
                    )
                } else if (health.status == WebSocketStatus.CONNECTED && !telemetry.isRoomConnected) {
                    Text(
                        text = stringResource(R.string.ws_panel_room_not_ready),
                        style = MaterialTheme.typography.bodySmall,
                        color = ConnectingAmber
                    )
                }
                if (health.reconnectAttempt > 0) {
                    Text(
                        text = stringResource(
                            R.string.ws_panel_attempt,
                            health.reconnectAttempt,
                            health.nextRetryDelaySec
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = ConnectingAmber
                    )
                }
                if (health.shortReason.isNotBlank()) {
                    Text(
                        text = "Detail: ${health.shortReason} (${health.errorKind.name})",
                        style = MaterialTheme.typography.bodySmall,
                        color = LiveRed
                    )
                }
                if (!health.isNetworkAvailable) {
                    Text(
                        text = "Jaringan HP sedang offline — akan reconnect otomatis saat pulih.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LiveRed
                    )
                }
                if (health.bufferedEventCount > 0) {
                    Text(
                        text = stringResource(R.string.ws_panel_buffered, health.bufferedEventCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = TikTokCyan
                    )
                }

                HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))
                Text(
                    text = stringResource(R.string.ws_panel_counters_title),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WsCounterPill(
                        label = stringResource(R.string.ws_panel_counter_join),
                        value = telemetry.joinCount.toString(),
                        accent = TikTokCyan,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ws_counter_join")
                    )
                    WsCounterPill(
                        label = stringResource(R.string.ws_panel_counter_chat),
                        value = telemetry.chatCount.toString(),
                        accent = TextPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ws_counter_chat")
                    )
                    WsCounterPill(
                        label = stringResource(R.string.ws_panel_counter_gift),
                        value = if (telemetry.gifCount > 0) {
                            "${telemetry.giftCount} (${telemetry.gifCount}G)"
                        } else {
                            telemetry.giftCount.toString()
                        },
                        accent = ConnectedGreen,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ws_counter_gift")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WsCounterPill(
                        label = stringResource(R.string.ws_panel_counter_tts_ok),
                        value = telemetry.ttsEnqueuedCount.toString(),
                        accent = ConnectedGreen,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ws_counter_tts_ok")
                    )
                    WsCounterPill(
                        label = stringResource(R.string.ws_panel_counter_tts_drop),
                        value = telemetry.ttsDroppedCount.toString(),
                        accent = LiveRed,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ws_counter_tts_drop")
                    )
                    WsCounterPill(
                        label = stringResource(R.string.ws_panel_counter_fallback),
                        value = telemetry.llmFallbackCount.toString(),
                        accent = ConnectingAmber,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ws_counter_fallback")
                    )
                }

                HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.ws_panel_drop_logs_title),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (onResetTelemetry != null) {
                        TextButton(
                            onClick = onResetTelemetry,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ws_reset_counters_button")
                        ) {
                            Text(
                                text = stringResource(R.string.ws_panel_reset_counters),
                                style = MaterialTheme.typography.labelSmall,
                                color = TikTokCyan
                            )
                        }
                    }
                }
                if (telemetry.recentDropLogs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.ws_panel_drop_logs_empty),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                } else {
                    telemetry.recentDropLogs.takeLast(6).asReversed().forEach { drop ->
                        val tag = if (drop.isFallback) drop.eventType else "${drop.eventType} drop"
                        val suffix = if (drop.detail.isNotBlank()) " (${drop.detail})" else ""
                        Text(
                            text = "[${drop.time}] $tag: ${drop.reason}$suffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (drop.isFallback) ConnectingAmber else LiveRed,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (logs.isNotEmpty()) {
                    HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))
                    logs.takeLast(5).forEach { entry ->
                        Text(
                            text = "[${entry.time}] ${entry.message}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (entry.isError) LiveRed else TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenSettings()
                },
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.ws_panel_open_settings))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onRetry()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TikTokCyan,
                    contentColor = StudioObsidian
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ws_dialog_retry_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.ws_btn_retry))
            }
        }
    )
}

@Composable
private fun WsCounterPill(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = StudioObsidian,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
