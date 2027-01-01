package com.example.overlay

import com.example.model.WebSocketStatus
import com.example.model.WsConnectionHealth
import com.example.model.WsErrorKind

enum class NetState {
    ONLINE,
    OFFLINE
}

sealed interface WsConnState {
    data object Connected : WsConnState
    data class Reconnecting(val attempt: Int, val reason: String) : WsConnState
    data class Disconnected(val reason: String) : WsConnState
}

/**
 * Single Source of Truth snapshot exposed by [com.example.audio.BackgroundTtsBridgeService]
 * for both the floating overlay pill above full-screen APK games and the foreground notification.
 */
data class LiveConnectionSnapshot(
    val netState: NetState = NetState.ONLINE,
    val wsState: WsConnState = WsConnState.Disconnected(""),
    val latencyMs: Int? = null,
    val waitingForRoomEvents: Boolean = false
)

enum class PillTone {
    GREEN,
    AMBER,
    RED
}

data class ConnectionPillPresentation(
    val tone: PillTone,
    val label: String,
    val notificationText: String,
    val microLabel: String = label
)

object LiveConnectionFormatter {

    fun fromHealth(
        health: WsConnectionHealth,
        netStateOverride: NetState? = null,
        waitingForRoomEvents: Boolean = false
    ): LiveConnectionSnapshot {
        val netState = netStateOverride ?: if (health.isNetworkAvailable) NetState.ONLINE else NetState.OFFLINE
        val compactReason = compactErrorReason(health.errorKind, health.shortReason)
        val wsState = when (health.status) {
            WebSocketStatus.CONNECTED -> WsConnState.Connected
            WebSocketStatus.CONNECTING -> WsConnState.Reconnecting(
                attempt = health.reconnectAttempt.coerceAtLeast(1),
                reason = compactReason.ifBlank { "Konek" }
            )
            WebSocketStatus.RECONNECTING -> WsConnState.Reconnecting(
                attempt = health.reconnectAttempt.coerceAtLeast(1),
                reason = compactReason
            )
            WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> WsConnState.Disconnected(compactReason)
        }
        return LiveConnectionSnapshot(
            netState = netState,
            wsState = wsState,
            latencyMs = if (health.status == WebSocketStatus.CONNECTED) health.latencyMs else null,
            waitingForRoomEvents = health.status == WebSocketStatus.CONNECTED && waitingForRoomEvents
        )
    }

    fun compactErrorReason(kind: WsErrorKind, fallback: String): String = when (kind) {
        WsErrorKind.DNS_RESOLVE -> "DNS"
        WsErrorKind.TLS_CONNECT -> "TLS"
        WsErrorKind.TIMEOUT -> "Timeout"
        WsErrorKind.NETWORK_LOST -> "Offline"
        WsErrorKind.BACKGROUND_DISCONNECT -> "BG"
        WsErrorKind.SERVER_CLOSED -> "Tutup"
        WsErrorKind.INVALID_URL -> "URL"
        WsErrorKind.NONE -> fallback.take(10)
        WsErrorKind.UNKNOWN -> fallback.take(10)
    }

    fun formatPill(snapshot: LiveConnectionSnapshot): ConnectionPillPresentation {
        if (snapshot.netState == NetState.OFFLINE) {
            return ConnectionPillPresentation(
                tone = PillTone.AMBER,
                label = "Offline HP",
                notificationText = "Offline HP • menunggu jaringan pulih",
                microLabel = "Offline"
            )
        }
        return when (val ws = snapshot.wsState) {
            is WsConnState.Connected -> {
                if (snapshot.waitingForRoomEvents) {
                    return ConnectionPillPresentation(
                        tone = PillTone.AMBER,
                        label = "WS OK · Tunggu Room",
                        notificationText = "WS tersambung · Menunggu event room",
                        microLabel = "Tunggu"
                    )
                }
                val hasLatency = snapshot.latencyMs != null && snapshot.latencyMs > 0
                val label = if (hasLatency) {
                    "WS OK · ${snapshot.latencyMs}ms"
                } else {
                    "WS OK"
                }
                val microLabel = if (hasLatency) "${snapshot.latencyMs}ms" else "WS"
                ConnectionPillPresentation(
                    tone = PillTone.GREEN,
                    label = label,
                    notificationText = "$label • Bridge aktif",
                    microLabel = microLabel
                )
            }
            is WsConnState.Reconnecting -> {
                val suffix = ws.reason.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                val attempt = ws.attempt.coerceAtLeast(1)
                val label = "Retry #$attempt$suffix"
                ConnectionPillPresentation(
                    tone = PillTone.AMBER,
                    label = label,
                    notificationText = "$label • menyambung ulang",
                    microLabel = "#$attempt"
                )
            }
            is WsConnState.Disconnected -> {
                val reasonSuffix = ws.reason.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                ConnectionPillPresentation(
                    tone = PillTone.RED,
                    label = "Putus · Tap Retry",
                    notificationText = "Putus · Tap Retry$reasonSuffix",
                    microLabel = "Putus"
                )
            }
        }
    }
}
