package com.example.network

import com.example.model.WsErrorKind
import java.io.EOFException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/**
 * Pure resilience helpers for [TikTokWebSocketManager]:
 * error taxonomy classification, exponential backoff with jitter,
 * and TTL-based event deduplication across reconnects.
 */
object WsConnectionResilience {

    const val BACKOFF_BASE_MS = 2_000L
    const val BACKOFF_MAX_MS = 30_000L
    const val BACKOFF_MIN_MS = 1_000L
    const val HEARTBEAT_INTERVAL_MS = 15_000L
    const val ZOMBIE_TIMEOUT_MS = 45_000L
    const val DISCONNECT_WARNING_THRESHOLD_MS = 8_000L
    const val MAX_BUFFERED_IMPORTANT_EVENTS = 20

    /**
     * Exponential backoff with jitter: 2s -> 4s -> 8s -> 16s -> max 30s.
     */
    fun computeExponentialBackoffMs(
        attempt: Int,
        jitterRatio: Double = Random.nextDouble(-0.20, 0.20)
    ): Long {
        val clampedAttempt = attempt.coerceIn(1, 10)
        val raw = BACKOFF_BASE_MS * 2.0.pow((clampedAttempt - 1).toDouble())
        val capped = min(raw, BACKOFF_MAX_MS.toDouble())
        val jittered = capped * (1.0 + jitterRatio.coerceIn(-0.25, 0.25))
        return jittered.toLong().coerceIn(BACKOFF_MIN_MS, BACKOFF_MAX_MS)
    }

    /**
     * Classifies socket/HTTP failures into actionable categories for logs and live game HUD badges.
     */
    fun classifyFailure(
        throwable: Throwable?,
        httpCode: Int? = null,
        isAppInBackground: Boolean = false
    ): Pair<WsErrorKind, String> {
        if (throwable == null) {
            return if (httpCode != null) {
                WsErrorKind.SERVER_CLOSED to "HTTP $httpCode"
            } else if (isAppInBackground) {
                WsErrorKind.BACKGROUND_DISCONNECT to "Putus di background"
            } else {
                WsErrorKind.SERVER_CLOSED to "Server menutup"
            }
        }

        val root = generateSequence(throwable) { it.cause }.take(6).toList()
        val msg = root.joinToString(" ") { it.message.orEmpty() }.lowercase(Locale.ROOT)

        return when {
            root.any { it is UnknownHostException } ||
                msg.contains("unable to resolve host") ||
                msg.contains("nodename nor servname") ->
                WsErrorKind.DNS_RESOLVE to "DNS gagal resolve"

            root.any { it is NoRouteToHostException } ||
                msg.contains("network is unreachable") ||
                msg.contains("no route to host") ->
                WsErrorKind.NETWORK_LOST to "Jaringan hilang"

            root.any { it is SSLHandshakeException || it is SSLException } ||
                msg.contains("ssl") || msg.contains("tls") || msg.contains("cert") ->
                WsErrorKind.TLS_CONNECT to "TLS/SSL gagal (:443)"

            root.any { it is SocketTimeoutException } ||
                msg.contains("timed out") || msg.contains("timeout") ->
                WsErrorKind.TIMEOUT to "Timeout koneksi"

            root.any { it is ConnectException } ||
                msg.contains("failed to connect") || msg.contains("connection refused") ->
                WsErrorKind.TLS_CONNECT to "Gagal konek :443"

            isAppInBackground && root.any { it is SocketException || it is EOFException } ->
                WsErrorKind.BACKGROUND_DISCONNECT to "Putus di background"

            root.any { it is EOFException } ->
                WsErrorKind.SERVER_CLOSED to "Koneksi ditutup server"

            root.any { it is SocketException } || msg.contains("software caused connection abort") ||
                msg.contains("broken pipe") || msg.contains("connection reset") ->
                if (isAppInBackground) {
                    WsErrorKind.BACKGROUND_DISCONNECT to "Putus di background"
                } else {
                    WsErrorKind.NETWORK_LOST to "Koneksi jaringan putus"
                }

            else -> {
                val shortMsg = (throwable.localizedMessage ?: "Gagal terhubung")
                    .replace('\n', ' ')
                    .trim()
                    .take(28)
                WsErrorKind.UNKNOWN to shortMsg.ifBlank { "Gagal terhubung" }
            }
        }
    }
}

/**
 * Bounded TTL cache that suppresses duplicate chat/gift/GIF/join/follow events
 * replayed by the bridge immediately after a WebSocket reconnect.
 */
class WsEventDeduplicator(
    private val windowMs: Long = DEFAULT_WINDOW_MS,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES
) {
    private val seen = LinkedHashMap<String, Long>()
    private val lock = Any()

    /**
     * Returns true if this event key is NEW (should be processed), or false if duplicate.
     */
    fun markAndCheckIsNew(
        eventType: String,
        eventId: String,
        userKey: String,
        detail: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val cleanType = eventType.trim().lowercase(Locale.ROOT)
        val cleanId = eventId.trim()
        val key = if (cleanId.isNotBlank()) {
            "id|$cleanType|$cleanId"
        } else {
            val cleanUser = userKey.trim().lowercase(Locale.ROOT)
            val cleanDetail = detail.trim().lowercase(Locale.ROOT).take(80)
            "fp|$cleanType|$cleanUser|$cleanDetail"
        }

        synchronized(lock) {
            val iterator = seen.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (nowMs - entry.value > windowMs) {
                    iterator.remove()
                }
            }
            val prevTs = seen[key]
            if (prevTs != null && (nowMs - prevTs) <= windowMs) {
                return false
            }
            seen[key] = nowMs
            while (seen.size > maxEntries) {
                val oldestKey = seen.entries.firstOrNull()?.key ?: break
                seen.remove(oldestKey)
            }
            return true
        }
    }

    fun clear() {
        synchronized(lock) { seen.clear() }
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 15_000L
        const val DEFAULT_MAX_ENTRIES = 256
    }
}
