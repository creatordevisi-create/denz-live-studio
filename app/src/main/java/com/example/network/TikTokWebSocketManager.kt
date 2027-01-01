package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.model.TikTokComment
import com.example.model.TikTokFollowEvent
import com.example.model.TikTokJoinEvent
import com.example.model.TikTokLikeEvent
import com.example.model.WebSocketStatus
import com.example.model.WsConnectionHealth
import com.example.model.WsErrorKind
import com.example.model.WsLogEntry
import com.example.stream.StreamStateBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class TikTokWebSocketManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val parseScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val incomingJsonQueue = Channel<String>(
        capacity = 256,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    init {
        parseScope.launch {
            for (rawFrame in incomingJsonQueue) {
                handleIncomingJson(rawFrame)
            }
        }
    }

    private var hasInitializedClient = false
    private val client: OkHttpClient by lazy {
        hasInitializedClient = true
        OkHttpClient.Builder()
            .pingInterval(15, TimeUnit.SECONDS)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false) // Handled explicitly with backoff + jitter
            .build()
    }

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var isManualDisconnect = false

    @Volatile
    private var isLiveActive = false

    @Volatile
    private var activeWsUrl: String = ""

    private var reconnectJob: Job? = null
    private var retrySubscribeJob: Job? = null
    private var heartbeatJob: Job? = null
    private var reconnectAttempt = 0
    private val timeFormatLock = Any()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val eventDeduplicator = WsEventDeduplicator()
    private val importantEventBuffer = ArrayDeque<String>()
    private val simulatedEventIds = LinkedHashSet<String>()
    private val simulatedIdsLock = Any()

    private fun markSimulatedEvent(id: String) {
        synchronized(simulatedIdsLock) {
            if (simulatedEventIds.size >= 64) {
                val oldest = simulatedEventIds.firstOrNull()
                if (oldest != null) simulatedEventIds.remove(oldest)
            }
            simulatedEventIds.add(id)
        }
    }

    fun isSimulatedEvent(id: String): Boolean = synchronized(simulatedIdsLock) {
        id in simulatedEventIds
    }

    @Volatile
    private var isAppInBackground = false

    @Volatile
    private var isNetworkAvailable = true

    @Volatile
    private var lastInboundFrameMs = 0L

    @Volatile
    private var lastPingSentMs = 0L

    @Volatile
    private var disconnectedSinceMs = 0L

    @Volatile
    private var lastErrorKind: WsErrorKind = WsErrorKind.NONE

    @Volatile
    private var lastShortReason: String = ""

    @Volatile
    private var lastLatencyMs: Int? = null

    @Volatile
    private var lastNextRetrySec: Int = 0

    @Volatile
    private var lastForceReconnectMs: Long = 0L

    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val _comments = MutableStateFlow<List<TikTokComment>>(emptyList())
    val comments: StateFlow<List<TikTokComment>> = _comments.asStateFlow()

    private val _chatEvents = MutableSharedFlow<TikTokComment>(
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val chatEvents: SharedFlow<TikTokComment> = _chatEvents.asSharedFlow()

    private val _giftEvents = MutableSharedFlow<TikTokComment>(
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val giftEvents: SharedFlow<TikTokComment> = _giftEvents.asSharedFlow()

    private val _joinEvents = MutableSharedFlow<TikTokJoinEvent>(
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val joinEvents: SharedFlow<TikTokJoinEvent> = _joinEvents.asSharedFlow()

    private val _likeEvents = MutableSharedFlow<TikTokLikeEvent>(
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val likeEvents: SharedFlow<TikTokLikeEvent> = _likeEvents.asSharedFlow()

    private val _followEvents = MutableSharedFlow<TikTokFollowEvent>(
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val followEvents: SharedFlow<TikTokFollowEvent> = _followEvents.asSharedFlow()

    private val _dropEvents = MutableSharedFlow<WsDropEvent>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val dropEvents: SharedFlow<WsDropEvent> = _dropEvents.asSharedFlow()

    private val _status = MutableStateFlow(WebSocketStatus.DISCONNECTED)
    val status: StateFlow<WebSocketStatus> = _status.asStateFlow()

    private val _viewerCount = MutableStateFlow(0)
    val viewerCount: StateFlow<Int> = _viewerCount.asStateFlow()

    private val _likeCount = MutableStateFlow(0)
    val likeCount: StateFlow<Int> = _likeCount.asStateFlow()

    private val _rawMessageCount = MutableStateFlow(0)
    val rawMessageCount: StateFlow<Int> = _rawMessageCount.asStateFlow()

    private val _parsedEventCount = MutableStateFlow(0)
    val parsedEventCount: StateFlow<Int> = _parsedEventCount.asStateFlow()

    private val _chatMessageCount = MutableStateFlow(0)
    val chatMessageCount: StateFlow<Int> = _chatMessageCount.asStateFlow()

    private val _lastEventLabel = MutableStateFlow("")
    val lastEventLabel: StateFlow<String> = _lastEventLabel.asStateFlow()

    private val _connectedUsername = MutableStateFlow("")
    val connectedUsername: StateFlow<String> = _connectedUsername.asStateFlow()

    private val _hostAvatarUrl = MutableStateFlow("")
    val hostAvatarUrl: StateFlow<String> = _hostAvatarUrl.asStateFlow()

    private val _logs = MutableStateFlow<List<WsLogEntry>>(emptyList())
    val logs: StateFlow<List<WsLogEntry>> = _logs.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _wsHealth = MutableStateFlow(WsConnectionHealth())
    val wsHealth: StateFlow<WsConnectionHealth> = _wsHealth.asStateFlow()

    private val connectionLock = Any()

    @Volatile
    private var isOpeningSocket = false

    private var socketGeneration: Long = 0L

    @Volatile
    private var isSubscribeInFlight = false

    @Volatile
    private var subscribedUsername: String = ""

    private var simIndex = 0
    private var pendingTikTokUsername: String = ""
    private val userAvatarCache = ConcurrentHashMap<String, String>()

    private fun normalizeWsUrl(raw: String): String =
        raw.trim().trimEnd('/')

    private fun publishHealth(statusOverride: WebSocketStatus? = null) {
        val st = statusOverride ?: _status.value
        val health = WsConnectionHealth(
            status = st,
            latencyMs = if (st == WebSocketStatus.CONNECTED) lastLatencyMs else null,
            reconnectAttempt = reconnectAttempt,
            nextRetryDelaySec = if (st == WebSocketStatus.RECONNECTING) lastNextRetrySec else 0,
            errorKind = if (st == WebSocketStatus.CONNECTED) WsErrorKind.NONE else lastErrorKind,
            shortReason = if (st == WebSocketStatus.CONNECTED) "" else lastShortReason,
            isNetworkAvailable = isNetworkAvailable,
            disconnectedSinceMs = if (st == WebSocketStatus.CONNECTED) 0L else disconnectedSinceMs,
            bufferedEventCount = synchronized(importantEventBuffer) { importantEventBuffer.size },
            lastHeartbeatMs = lastInboundFrameMs
        )
        _wsHealth.value = health
        StreamStateBridge.updateWsHealth(health)
    }

    private fun recordImportantEvent(summary: String) {
        synchronized(importantEventBuffer) {
            importantEventBuffer.addLast(summary.take(80))
            while (importantEventBuffer.size > WsConnectionResilience.MAX_BUFFERED_IMPORTANT_EVENTS) {
                importantEventBuffer.removeFirst()
            }
        }
        publishHealth()
    }

    fun setAppInBackground(inBackground: Boolean) {
        isAppInBackground = inBackground
    }

    fun attachNetworkMonitor(context: Context) {
        if (networkCallback != null) return
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return
        connectivityManager = cm
        isNetworkAvailable = runCatching {
            val active = cm.activeNetwork
            val caps = active?.let { cm.getNetworkCapabilities(it) }
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }.getOrDefault(true)
        publishHealth()

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val wasOffline = !isNetworkAvailable
                isNetworkAvailable = true
                if (!isManualDisconnect && activeWsUrl.isNotBlank()) {
                    val st = _status.value
                    if (wasOffline || st == WebSocketStatus.ERROR || st == WebSocketStatus.RECONNECTING || st == WebSocketStatus.DISCONNECTED) {
                        appendLog("Jaringan pulih — memicu reconnect cepat")
                        forceReconnect(resetAttempt = false, delayMs = NETWORK_RECOVERY_DELAY_MS)
                    } else {
                        publishHealth()
                    }
                } else {
                    publishHealth()
                }
            }

            override fun onLost(network: Network) {
                val stillHasNet = runCatching {
                    val active = cm.activeNetwork
                    val caps = active?.let { cm.getNetworkCapabilities(it) }
                    caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                }.getOrDefault(false)
                if (!stillHasNet) {
                    isNetworkAvailable = false
                    if (disconnectedSinceMs == 0L) {
                        disconnectedSinceMs = System.currentTimeMillis()
                    }
                    lastErrorKind = WsErrorKind.NETWORK_LOST
                    lastShortReason = "Jaringan HP putus"
                    appendLog("Jaringan OS terputus (offline)", isError = true)
                    if (!isManualDisconnect && activeWsUrl.isNotBlank()) {
                        _status.value = WebSocketStatus.RECONNECTING
                        publishHealth(WebSocketStatus.RECONNECTING)
                    } else {
                        publishHealth()
                    }
                }
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        }.onFailure { err ->
            Log.w(TAG, "Failed registering NetworkCallback", err)
        }
    }

    fun forceReconnect(resetAttempt: Boolean = true, delayMs: Long = 0L) {
        if (activeWsUrl.isBlank()) return
        val now = System.currentTimeMillis()
        val prev = synchronized(connectionLock) {
            if (resetAttempt && delayMs <= 0L && (now - lastForceReconnectMs) < FORCE_RECONNECT_DEBOUNCE_MS && isOpeningSocket) {
                Log.d(TAG, "Skipping duplicate forceReconnect within debounce window")
                return
            }
            lastForceReconnectMs = now
            isManualDisconnect = false
            socketGeneration++
            reconnectJob?.cancel()
            reconnectJob = null
            retrySubscribeJob?.cancel()
            retrySubscribeJob = null
            heartbeatJob?.cancel()
            heartbeatJob = null
            isOpeningSocket = false
            isSubscribeInFlight = false
            subscribedUsername = ""
            if (resetAttempt) {
                reconnectAttempt = 0
            }
            val oldSocket = webSocket
            webSocket = null
            oldSocket
        }
        if (prev != null) {
            runCatching { prev.cancel() }
        }
        if (delayMs <= 0L) {
            openSocket(activeWsUrl, isReconnect = true)
        } else {
            scheduleReconnect(delayMsOverride = delayMs)
        }
    }

    fun setLiveActive(active: Boolean) {
        isLiveActive = active
        if (active && !isManualDisconnect && activeWsUrl.isNotBlank() &&
            (_status.value == WebSocketStatus.ERROR || _status.value == WebSocketStatus.DISCONNECTED)
        ) {
            scheduleReconnect(delayMsOverride = LIVE_AUTO_RETRY_MS)
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    private fun appendLog(message: String, isError: Boolean = false) {
        val now = synchronized(timeFormatLock) { timeFormat.format(Date()) }
        val cleanMsg = message.replace('\n', ' ').replace('\r', ' ').trim().take(180)
        if (cleanMsg.isEmpty()) return
        val entry = WsLogEntry(time = now, message = cleanMsg, isError = isError)
        _logs.update { current -> (current + entry).takeLast(MAX_LOG_LINES) }
    }

    private fun sanitizeUsername(raw: String): String =
        raw.trim().trimStart { it == '@' || it.isWhitespace() }.trim()

    fun connect(wsUrl: String, tiktokUsername: String = "") {
        val trimmedUrl = wsUrl.trim()
        val normalizedUrl = normalizeWsUrl(trimmedUrl)
        val cleanUser = sanitizeUsername(tiktokUsername)
        if (trimmedUrl.isBlank() || (!trimmedUrl.startsWith("ws://") && !trimmedUrl.startsWith("wss://"))) {
            lastErrorKind = WsErrorKind.INVALID_URL
            lastShortReason = "URL WS tidak valid"
            if (disconnectedSinceMs == 0L) disconnectedSinceMs = System.currentTimeMillis()
            _status.value = WebSocketStatus.ERROR
            _errorMessage.value = "URL WebSocket harus diawali ws:// atau wss://"
            publishHealth(WebSocketStatus.ERROR)
            appendLog("Gagal: URL WS tidak valid ($trimmedUrl)", isError = true)
            return
        }

        var existingOpenSocket: WebSocket? = null
        val shouldOpenNewSocket = synchronized(connectionLock) {
            val sameUrl = normalizedUrl.equals(normalizeWsUrl(activeWsUrl), ignoreCase = true)
            val sameUser = cleanUser.equals(pendingTikTokUsername, ignoreCase = true)
            val targetChanged = !sameUrl || !sameUser
            val currentStatus = _status.value
            val currentSocket = webSocket
            val alreadyConnectingOrConnected = isOpeningSocket ||
                isSubscribeInFlight ||
                (currentSocket != null &&
                    (currentStatus == WebSocketStatus.CONNECTED ||
                        currentStatus == WebSocketStatus.CONNECTING ||
                        currentStatus == WebSocketStatus.RECONNECTING))

            // Jangan kirim ulang "connect" atau memutus koneksi bila masih connecting/connected ke username yang sama
            if (!targetChanged && alreadyConnectingOrConnected) {
                isManualDisconnect = false
                Log.d(TAG, "WS skip duplicate connect (status=$currentStatus, user=$cleanUser)")
                return@synchronized false
            }

            isManualDisconnect = false
            reconnectAttempt = 0
            reconnectJob?.cancel()
            reconnectJob = null
            retrySubscribeJob?.cancel()
            retrySubscribeJob = null

            if (targetChanged) {
                _rawMessageCount.value = 0
                _parsedEventCount.value = 0
                _chatMessageCount.value = 0
                _lastEventLabel.value = ""
            }

            activeWsUrl = trimmedUrl
            pendingTikTokUsername = cleanUser
            _connectedUsername.value = cleanUser

            // Bila URL sama & socket sudah terbuka tetapi username berbeda, kirim subscribe baru tanpa memutus socket
            if (sameUrl && !sameUser && currentSocket != null && currentStatus == WebSocketStatus.CONNECTED) {
                subscribedUsername = ""
                isSubscribeInFlight = false
                existingOpenSocket = currentSocket
                return@synchronized false
            }
            true
        }

        val reuseSocket = existingOpenSocket
        if (reuseSocket != null) {
            sendConnectPayload(reuseSocket)
            return
        }
        if (shouldOpenNewSocket) {
            openSocket(trimmedUrl)
        }
    }

    private fun sendConnectPayload(socket: WebSocket) {
        val cleanUser = sanitizeUsername(pendingTikTokUsername)
        if (cleanUser.isBlank()) {
            appendLog("Username TikTok kosong, menunggu event dari server")
            return
        }
        val shouldSend = synchronized(connectionLock) {
            if (socket !== webSocket) return@synchronized false
            if (isSubscribeInFlight || subscribedUsername.equals(cleanUser, ignoreCase = true)) {
                Log.d(TAG, "WS skip duplicate sendConnectPayload for @$cleanUser")
                return@synchronized false
            }
            pendingTikTokUsername = cleanUser
            isSubscribeInFlight = true
            true
        }
        if (!shouldSend) return

        val connectPayload = JSONObject().apply {
            put("action", "connect")
            put("event", "connect")
            put("type", "connect")
            put("username", cleanUser)
            put("uniqueId", cleanUser)
        }.toString()
        val sent = socket.send(connectPayload)
        if (!sent) {
            synchronized(connectionLock) {
                if (socket === webSocket) {
                    isSubscribeInFlight = false
                }
            }
        }
        Log.i(TAG, "Sent connect payload (sent=$sent): $connectPayload")
        appendLog(
            if (sent) "Kirim connect ke @$cleanUser" else "Gagal kirim connect ke @$cleanUser",
            isError = !sent
        )
    }

    private fun openSocket(trimmedUrl: String, isReconnect: Boolean = false) {
        val previous = synchronized(connectionLock) {
            val prev = webSocket
            webSocket = null
            isOpeningSocket = true
            isSubscribeInFlight = false
            subscribedUsername = ""
            prev
        }
        if (previous != null) {
            runCatching { previous.close(1000, "Switching target") }
            runCatching { previous.cancel() }
        }

        _status.value = if (isReconnect) WebSocketStatus.RECONNECTING else WebSocketStatus.CONNECTING
        _errorMessage.value = null
        publishHealth(_status.value)
        appendLog(
            if (pendingTikTokUsername.isNotBlank()) {
                if (isReconnect) {
                    "Menyambung ulang ke @$pendingTikTokUsername…"
                } else {
                    "Menghubungkan ke @$pendingTikTokUsername…"
                }
            } else {
                "Menghubungkan ke $trimmedUrl…"
            }
        )

        val request = Request.Builder()
            .url(trimmedUrl)
            .build()

        // Pegang token generasi agar callback onOpen/onFailure tidak pernah terabaikan karena race assignment
        val generation = synchronized(connectionLock) { ++socketGeneration }

        val socketRef = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val isActiveSocket = synchronized(connectionLock) {
                    if (socketGeneration != generation || isManualDisconnect) {
                        false
                    } else {
                        this@TikTokWebSocketManager.webSocket = webSocket
                        isOpeningSocket = false
                        isSubscribeInFlight = false
                        subscribedUsername = ""
                        true
                    }
                }
                if (!isActiveSocket) {
                    runCatching { webSocket.cancel() }
                    return
                }
                reconnectAttempt = 0
                lastNextRetrySec = 0
                lastErrorKind = WsErrorKind.NONE
                lastShortReason = ""
                disconnectedSinceMs = 0L
                val now = System.currentTimeMillis()
                lastInboundFrameMs = now
                lastLatencyMs = (response.receivedResponseAtMillis - response.sentRequestAtMillis)
                    .takeIf { it in 1L..30_000L }?.toInt()
                _status.value = WebSocketStatus.CONNECTED
                _connectedUsername.value = pendingTikTokUsername
                _errorMessage.value = null
                publishHealth(WebSocketStatus.CONNECTED)
                val recoveredBuffered = synchronized(importantEventBuffer) {
                    val count = importantEventBuffer.size
                    importantEventBuffer.clear()
                    count
                }
                Log.i(TAG, "WS connected to $trimmedUrl (user=$pendingTikTokUsername, rtt=${lastLatencyMs}ms)")
                appendLog(
                    buildString {
                        append(if (pendingTikTokUsername.isNotBlank()) "WS terbuka (HTTP ${response.code}) -> @$pendingTikTokUsername" else "WS terbuka (HTTP ${response.code})")
                        lastLatencyMs?.let { append(" • ${it}ms") }
                        if (recoveredBuffered > 0) append(" • pulih ($recoveredBuffered evt)")
                    }
                )
                startHeartbeatLoop(webSocket, generation)
                // Selalu kirim ulang payload join/connect room TikTok dengan username yang tersimpan
                sendConnectPayload(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val isActive = synchronized(connectionLock) {
                    socketGeneration == generation && this@TikTokWebSocketManager.webSocket === webSocket
                }
                if (!isActive) return
                val now = System.currentTimeMillis()
                lastInboundFrameMs = now
                val pingSent = lastPingSentMs
                if (pingSent > 0L && (text.contains("pong", ignoreCase = true) || now - pingSent < 10_000L)) {
                    val rtt = (now - pingSent).toInt()
                    if (rtt in 1..20_000) {
                        lastLatencyMs = rtt
                    }
                    lastPingSentMs = 0L
                    publishHealth(WebSocketStatus.CONNECTED)
                }
                // Antrekan ke Dispatchers.Default agar thread pembaca & Main thread tidak pernah freeze saat banjir penonton
                incomingJsonQueue.trySend(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                val isActiveSocket = synchronized(connectionLock) {
                    if (socketGeneration != generation) {
                        false
                    } else {
                        this@TikTokWebSocketManager.webSocket = null
                        isOpeningSocket = false
                        isSubscribeInFlight = false
                        subscribedUsername = ""
                        true
                    }
                }
                runCatching { webSocket.close(1000, null) }
                if (!isActiveSocket) return
                if (isManualDisconnect) {
                    lastErrorKind = WsErrorKind.NONE
                    lastShortReason = ""
                    disconnectedSinceMs = 0L
                    _status.value = WebSocketStatus.DISCONNECTED
                    publishHealth(WebSocketStatus.DISCONNECTED)
                    appendLog("Koneksi ditutup manual ($code)")
                } else {
                    val (kind, shortReason) = WsConnectionResilience.classifyFailure(
                        throwable = null,
                        isAppInBackground = isAppInBackground
                    )
                    lastErrorKind = kind
                    lastShortReason = shortReason
                    if (disconnectedSinceMs == 0L) disconnectedSinceMs = System.currentTimeMillis()
                    val detail = reason.ifBlank { shortReason }
                    Log.w(TAG, "WS closing (code=$code, kind=$kind, reason=$detail), scheduling reconnect")
                    appendLog("WS menutup ($code) [$shortReason]: $detail • menyambung ulang", isError = true)
                    scheduleReconnect()
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                val isActiveSocket = synchronized(connectionLock) {
                    if (socketGeneration != generation) {
                        false
                    } else {
                        this@TikTokWebSocketManager.webSocket = null
                        heartbeatJob?.cancel()
                        heartbeatJob = null
                        isOpeningSocket = false
                        isSubscribeInFlight = false
                        subscribedUsername = ""
                        true
                    }
                }
                if (!isActiveSocket) return
                if (isManualDisconnect) {
                    lastErrorKind = WsErrorKind.NONE
                    lastShortReason = ""
                    disconnectedSinceMs = 0L
                    _status.value = WebSocketStatus.DISCONNECTED
                    publishHealth(WebSocketStatus.DISCONNECTED)
                } else {
                    val (kind, shortReason) = WsConnectionResilience.classifyFailure(
                        throwable = null,
                        isAppInBackground = isAppInBackground
                    )
                    lastErrorKind = kind
                    lastShortReason = shortReason
                    if (disconnectedSinceMs == 0L) disconnectedSinceMs = System.currentTimeMillis()
                    val detail = reason.ifBlank { shortReason }
                    Log.w(TAG, "WS closed unexpectedly (code=$code, kind=$kind, reason=$detail)")
                    appendLog("WS terputus ($code) [$shortReason]: $detail • menyambung ulang", isError = true)
                    scheduleReconnect()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val isActiveSocket = synchronized(connectionLock) {
                    if (socketGeneration != generation) {
                        false
                    } else {
                        this@TikTokWebSocketManager.webSocket = null
                        heartbeatJob?.cancel()
                        heartbeatJob = null
                        isOpeningSocket = false
                        isSubscribeInFlight = false
                        subscribedUsername = ""
                        true
                    }
                }
                if (!isActiveSocket) return
                if (isManualDisconnect) {
                    _status.value = WebSocketStatus.DISCONNECTED
                    publishHealth(WebSocketStatus.DISCONNECTED)
                    return
                }
                val (kind, shortReason) = WsConnectionResilience.classifyFailure(
                    throwable = t,
                    httpCode = response?.code,
                    isAppInBackground = isAppInBackground
                )
                lastErrorKind = kind
                lastShortReason = shortReason
                if (disconnectedSinceMs == 0L) disconnectedSinceMs = System.currentTimeMillis()
                val codeInfo = response?.code?.let { " [HTTP $it]" } ?: ""
                val errDetail = "$shortReason$codeInfo"
                _errorMessage.value = errDetail
                Log.w(TAG, "WS failure ($kind)$codeInfo: ${t.localizedMessage}", t)
                appendLog("Gagal [$shortReason]$codeInfo • menyambung ulang", isError = true)
                scheduleReconnect()
            }
        })
        synchronized(connectionLock) {
            if (socketGeneration == generation && !isManualDisconnect) {
                webSocket = socketRef
            } else {
                runCatching { socketRef.cancel() }
            }
        }
    }

    private fun startHeartbeatLoop(socket: WebSocket, generation: Long) {
        synchronized(connectionLock) {
            heartbeatJob?.cancel()
            heartbeatJob = scope.launch {
                while (true) {
                    delay(WsConnectionResilience.HEARTBEAT_INTERVAL_MS)
                    val stillActive = synchronized(connectionLock) {
                        socketGeneration == generation && webSocket === socket && !isManualDisconnect
                    }
                    if (!stillActive) break

                    val now = System.currentTimeMillis()
                    val lastSeen = lastInboundFrameMs
                    if (lastSeen > 0L && (now - lastSeen) > WsConnectionResilience.ZOMBIE_TIMEOUT_MS) {
                        Log.w(TAG, "WS zombie detected (${(now - lastSeen) / 1000}s idle), forcing reconnect")
                        lastErrorKind = WsErrorKind.TIMEOUT
                        lastShortReason = "Zombie (>45 dtk)"
                        if (disconnectedSinceMs == 0L) disconnectedSinceMs = now
                        appendLog("Zombie terdeteksi (>45 dtk tanpa respons) • reconnect", isError = true)
                        forceReconnect(resetAttempt = false, delayMs = 500L)
                        break
                    }

                    lastPingSentMs = now
                    val pingPayload = "{\"type\":\"ping\",\"ts\":$now}"
                    val sent = runCatching { socket.send(pingPayload) }.getOrDefault(false)
                    if (!sent) {
                        lastErrorKind = WsErrorKind.NETWORK_LOST
                        lastShortReason = "Gagal kirim ping"
                        if (disconnectedSinceMs == 0L) disconnectedSinceMs = now
                        appendLog("Heartbeat gagal dikirim • reconnect", isError = true)
                        forceReconnect(resetAttempt = false, delayMs = 1_000L)
                        break
                    }
                }
            }
        }
    }

    private fun computeReconnectDelayMs(attempt: Int): Long =
        WsConnectionResilience.computeExponentialBackoffMs(attempt)

    private fun scheduleReconnect(delayMsOverride: Long? = null) {
        if (isManualDisconnect || activeWsUrl.isBlank()) return
        synchronized(connectionLock) {
            if (reconnectJob?.isActive == true) return
            val nextAttempt = (reconnectAttempt + 1).coerceAtMost(999)
            reconnectAttempt = nextAttempt
            val delayMs = delayMsOverride ?: computeReconnectDelayMs(nextAttempt)
            val delaySec = (delayMs / 1000L).coerceAtLeast(1L).toInt()
            lastNextRetrySec = delaySec
            _status.value = WebSocketStatus.RECONNECTING
            publishHealth(WebSocketStatus.RECONNECTING)
            reconnectJob = scope.launch {
                Log.i(TAG, "Scheduling WS reconnect #$nextAttempt in ${delaySec}s -> $activeWsUrl")
                appendLog("Menyambung ulang #$nextAttempt dalam ${delaySec} dtk…")
                delay(delayMs)
                val shouldOpen = synchronized(connectionLock) {
                    reconnectJob = null
                    !isManualDisconnect && activeWsUrl.isNotBlank() &&
                        !isOpeningSocket && webSocket == null
                }
                if (shouldOpen) {
                    openSocket(activeWsUrl, isReconnect = true)
                }
            }
        }
    }

    private fun scheduleSubscribeRetry() {
        if (isManualDisconnect || pendingTikTokUsername.isBlank()) return
        if (isOpeningSocket || isSubscribeInFlight ||
            subscribedUsername.equals(pendingTikTokUsername, ignoreCase = true)
        ) {
            return
        }
        if (retrySubscribeJob?.isActive == true) return
        retrySubscribeJob = scope.launch {
            delay(RECONNECT_INITIAL_DELAY_MS)
            if (isManualDisconnect || pendingTikTokUsername.isBlank()) return@launch
            if (isOpeningSocket || isSubscribeInFlight ||
                subscribedUsername.equals(pendingTikTokUsername, ignoreCase = true)
            ) {
                return@launch
            }
            val currentSocket = synchronized(connectionLock) { webSocket }
            if (currentSocket != null) {
                _status.value = WebSocketStatus.RECONNECTING
                appendLog("Auto-retry subscribe @$pendingTikTokUsername (3 dtk)")
                sendConnectPayload(currentSocket)
            } else {
                scheduleReconnect(delayMsOverride = 0L)
            }
        }
    }

    fun disconnect() {
        val existing = synchronized(connectionLock) {
            isManualDisconnect = true
            socketGeneration++
            isOpeningSocket = false
            isSubscribeInFlight = false
            subscribedUsername = ""
            reconnectJob?.cancel()
            reconnectJob = null
            retrySubscribeJob?.cancel()
            retrySubscribeJob = null
            heartbeatJob?.cancel()
            heartbeatJob = null
            reconnectAttempt = 0
            lastNextRetrySec = 0
            lastErrorKind = WsErrorKind.NONE
            lastShortReason = ""
            disconnectedSinceMs = 0L
            lastLatencyMs = null
            val prev = webSocket
            webSocket = null
            prev
        }
        if (existing != null) {
            runCatching { existing.close(1000, "Client disconnected") }
            runCatching { existing.cancel() }
        }
        _status.value = WebSocketStatus.DISCONNECTED
        _connectedUsername.value = ""
        publishHealth(WebSocketStatus.DISCONNECTED)
        appendLog("Koneksi WS diputus oleh pengguna")
    }

    internal fun handleIncomingJson(rawJson: String) {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return
        _rawMessageCount.update { it + 1 }
        try {
            // Unwrap Socket.IO packet prefix like 42["chat", {...}] if bridge uses Socket.IO framing
            val normalized = if (trimmed.length > 2 && trimmed[0] == '4' && trimmed[1] == '2' && trimmed[2] == '[') {
                trimmed.substring(2)
            } else {
                trimmed
            }
            if (normalized.startsWith("[")) {
                val arr = JSONArray(normalized)
                if (arr.length() >= 2 && arr.opt(0) is String && arr.opt(1) is JSONObject) {
                    val sockEvent = arr.optString(0).trim()
                    val obj = arr.optJSONObject(1)!!
                    if (!obj.has("event") && !obj.has("type") && sockEvent.isNotBlank()) {
                        obj.put("event", sockEvent)
                    }
                    handleEventObject(obj)
                } else {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i)
                        if (item != null) {
                            handleEventObject(item)
                        }
                    }
                }
            } else {
                handleEventObject(JSONObject(normalized))
            }
        } catch (e: Exception) {
            // Catat payload non-JSON / gagal parse singkat agar mudah didiagnosa
            _lastEventLabel.value = "raw"
            Log.d(TAG, "WS non-JSON frame: ${trimmed.take(120)}")
            if (!trimmed.equals("ping", ignoreCase = true) && !trimmed.equals("pong", ignoreCase = true)) {
                appendLog("Raw/gagal parse: ${trimmed.take(80)}", isError = true)
                _dropEvents.tryEmit(WsDropEvent("payload", DROP_REASON_BAD_PAYLOAD, trimmed.take(36)))
            }
        }
    }

    private fun handleEventObject(root: JSONObject) {
        fun cleanRawString(raw: Any?): String {
            if (raw == null || raw === JSONObject.NULL || raw is JSONObject || raw is JSONArray) return ""
            val value = raw.toString().trim()
            if (value.isEmpty() ||
                value.equals("null", ignoreCase = true) ||
                value.equals("undefined", ignoreCase = true)
            ) {
                return ""
            }
            return value
        }

        fun optNonObjectString(obj: JSONObject?, key: String): String {
            if (obj == null || !obj.has(key) || obj.isNull(key)) return ""
            return cleanRawString(obj.opt(key))
        }

        fun optFirstString(objs: List<JSONObject?>, keys: List<String>): String {
            for (obj in objs) {
                for (k in keys) {
                    val v = optNonObjectString(obj, k)
                    if (v.isNotEmpty()) return v
                }
            }
            return ""
        }

        fun optFirstNonPlaceholder(objs: List<JSONObject>, keys: List<String>): String {
            for (obj in objs) {
                for (k in keys) {
                    val v = optNonObjectString(obj, k)
                    if (v.isNotEmpty() && !v.equals("penonton", ignoreCase = true)) {
                        return v
                    }
                }
            }
            return ""
        }

        fun optFirstInt(objs: List<JSONObject?>, keys: List<String>, default: Int = -1): Int {
            for (obj in objs) {
                if (obj == null) continue
                for (k in keys) {
                    if (obj.has(k) && !obj.isNull(k)) {
                        val parsed = obj.optInt(k, Int.MIN_VALUE)
                        if (parsed != Int.MIN_VALUE) return parsed
                    }
                }
            }
            return default
        }

        // Handle double-encoded data string if bridge sends JSON string inside "data"
        val rawData = root.opt("data")
        val payload: JSONObject = when (rawData) {
            is JSONObject -> rawData
            is String -> {
                val s = rawData.trim()
                if (s.startsWith("{")) {
                    runCatching { JSONObject(s) }.getOrDefault(root)
                } else {
                    root
                }
            }
            else -> root.optJSONObject("payload") ?: root
        }
        val innerData: JSONObject? = if (payload !== root) {
            when (val nested = payload.opt("data")) {
                is JSONObject -> nested
                is String -> nested.trim().takeIf { it.startsWith("{") }?.let {
                    runCatching { JSONObject(it) }.getOrNull()
                }
                else -> payload.optJSONObject("payload")
            }
        } else {
            null
        }
        val searchObjs = listOfNotNull(payload, innerData, root).distinct()

        val rawEvent = optFirstString(
            objs = listOf(root, payload, innerData),
            keys = listOf("event", "type", "eventName", "event_name", "action", "kind", "msgType")
        ).lowercase()

        val giftDetails = payload.optJSONObject("giftDetails")
            ?: payload.optJSONObject("extendedGiftInfo")
            ?: payload.optJSONObject("gift")
            ?: innerData?.optJSONObject("giftDetails")
            ?: innerData?.optJSONObject("extendedGiftInfo")
            ?: innerData?.optJSONObject("gift")
            ?: root.optJSONObject("giftDetails")
            ?: root.optJSONObject("extendedGiftInfo")
            ?: root.optJSONObject("gift")

        val event = rawEvent.ifBlank {
            when {
                optFirstString(
                    searchObjs,
                    listOf("comment", "text", "message", "content", "msg", "body")
                ).isNotBlank() -> "chat"
                giftDetails != null ||
                    optFirstString(searchObjs, listOf("giftName", "gift_name")).isNotBlank() ||
                    payload.has("giftId") || root.has("giftId") -> "gift"
                payload.has("likeCount") || payload.has("like_count") || payload.has("diggCount") -> "like"
                else -> ""
            }
        }

        val nestedUserObjs = listOfNotNull(
            payload.optJSONObject("user"),
            payload.optJSONObject("author"),
            payload.optJSONObject("sender"),
            payload.optJSONObject("member"),
            payload.optJSONObject("userInfo"),
            payload.optJSONObject("user_info"),
            innerData?.optJSONObject("user"),
            innerData?.optJSONObject("author"),
            innerData?.optJSONObject("sender"),
            innerData?.optJSONObject("member"),
            innerData?.optJSONObject("userInfo"),
            innerData?.optJSONObject("user_info"),
            root.optJSONObject("user"),
            root.optJSONObject("author"),
            root.optJSONObject("sender"),
            root.optJSONObject("member"),
            root.optJSONObject("userInfo"),
            root.optJSONObject("user_info")
        ).distinct()

        val roomInfoObjs = listOfNotNull(
            payload.optJSONObject("roomInfo"),
            payload.optJSONObject("room_info"),
            payload.optJSONObject("room"),
            innerData?.optJSONObject("roomInfo"),
            innerData?.optJSONObject("room_info"),
            innerData?.optJSONObject("room"),
            root.optJSONObject("roomInfo"),
            root.optJSONObject("room_info"),
            root.optJSONObject("room")
        )
        val nestedHostObjs = buildList {
            for (container in searchObjs + roomInfoObjs) {
                container.optJSONObject("host")?.let(::add)
                container.optJSONObject("owner")?.let(::add)
                container.optJSONObject("anchor")?.let(::add)
                container.optJSONObject("broadcaster")?.let(::add)
                container.optJSONObject("roomOwner")?.let(::add)
                container.optJSONObject("room_owner")?.let(::add)
                container.optJSONObject("hostInfo")?.let(::add)
                container.optJSONObject("host_info")?.let(::add)
            }
            addAll(roomInfoObjs)
        }.distinct()

        val allUserSearchObjs = (searchObjs + nestedUserObjs).distinct()
        val hostSearchObjs = (searchObjs + nestedHostObjs + allUserSearchObjs).distinct()

        fun optKeyFirstString(objs: List<JSONObject>, keys: List<String>, skipPenonton: Boolean = false): String {
            for (k in keys) {
                for (obj in objs) {
                    val v = optNonObjectString(obj, k)
                    if (v.isNotEmpty() && (!skipPenonton || !v.equals("penonton", ignoreCase = true))) {
                        return v
                    }
                }
            }
            return ""
        }

        val rawUniqueId = optKeyFirstString(
            objs = allUserSearchObjs,
            keys = listOf("uniqueId", "unique_id", "username", "handle"),
            skipPenonton = true
        )

        // Prioritas nama asli: nickname -> uniqueId -> username (jangan hardcode "Penonton")
        val rawUser = optKeyFirstString(
            objs = allUserSearchObjs,
            keys = listOf(
                "nickname",
                "displayName",
                "display_name",
                "uniqueId",
                "unique_id",
                "username",
                "handle",
                "user"
            ),
            skipPenonton = true
        )
            .ifBlank { rawUniqueId }
            .ifBlank {
                val uid = optKeyFirstString(allUserSearchObjs, listOf("userId", "user_id", "uid"))
                if (uid.isNotBlank()) "user_$uid" else ""
            }

        val user = rawUser
        val uniqueId = rawUniqueId.ifBlank { user }

        fun normalizeAvatarUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            return when {
                trimmed.startsWith("//") -> "https:$trimmed"
                trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
                else -> trimmed
            }
        }

        fun extractProfileUrlByPriority(objs: List<JSONObject>): String {
            val direct = optKeyFirstString(
                objs = objs,
                keys = listOf(
                    "profilePictureUrl",
                    "profile_picture_url",
                    "avatarUrl",
                    "avatar_url",
                    "avatar",
                    "headImage",
                    "picUrl",
                    "profilePic",
                    "photoUrl"
                )
            )
            if (direct.isNotBlank()) return normalizeAvatarUrl(direct)
            val nestedPicKeys = listOf(
                "profilePicture",
                "profile_picture",
                "avatarThumb",
                "avatar_thumb",
                "avatarMedium",
                "avatar_medium",
                "avatarLarger"
            )
            for (picKey in nestedPicKeys) {
                for (obj in objs) {
                    val picObj = obj.optJSONObject(picKey) ?: continue
                    val urls = picObj.optJSONArray("urlList")
                        ?: picObj.optJSONArray("url_list")
                        ?: picObj.optJSONArray("urls")
                        ?: continue
                    val first = cleanRawString(urls.opt(0))
                    if (first.isNotBlank()) return normalizeAvatarUrl(first)
                }
            }
            return ""
        }

        // Tangkap hostAvatarUrl jika dikirim pada event mana pun
        val explicitHostAvatar = optKeyFirstString(
            objs = hostSearchObjs,
            keys = listOf("hostAvatarUrl", "host_avatar_url", "hostAvatar", "host_avatar")
        ).let(::normalizeAvatarUrl)
        if (explicitHostAvatar.isNotBlank()) {
            _hostAvatarUrl.value = explicitHostAvatar
            val hostKeyName = pendingTikTokUsername.ifBlank { "deni.ginanjar" }
            cacheUserAvatar(hostKeyName, hostKeyName, explicitHostAvatar)
            cacheUserAvatar("deni.ginanjar", "deni.ginanjar", explicitHostAvatar)
        }

        // Prioritas foto profil: profilePictureUrl -> avatarUrl -> nested avatar (pertahankan cache jika event baru kosong)
        val rawAvatar = extractProfileUrlByPriority(allUserSearchObjs)
        val avatar = resolveCachedAvatar(user, uniqueId, rawAvatar)

        val displayType = optFirstString(
            objs = searchObjs,
            keys = listOf("displayType", "display_type")
        ).lowercase()

        Log.d(TAG, "WS event='$event' user='$user' uniqueId='$uniqueId' hasAvatar=${avatar.isNotBlank()}")

        val isChatEvent = event == "chat" || event == "comment" || event == "message" ||
            event == "chatmessage" || event == "webcast_chat_message" ||
            (event.contains("chat") && !event.contains("error")) ||
            event.contains("comment")

        when {
            isChatEvent -> {
                val nestedMsgObj = payload.optJSONObject("message")
                    ?: innerData?.optJSONObject("message")
                    ?: root.optJSONObject("message")
                    ?: payload.optJSONObject("comment")
                    ?: root.optJSONObject("comment")
                val commentSearchObjs = (searchObjs + listOfNotNull(nestedMsgObj)).distinct()
                val commentText = optKeyFirstString(
                    objs = commentSearchObjs,
                    keys = listOf(
                        "comment",
                        "text",
                        "message",
                        "content",
                        "msg",
                        "body",
                        "commentText",
                        "comment_text",
                        "chatMessage",
                        "chat_message",
                        "caption"
                    )
                ).ifBlank {
                    val displayPattern = root.optJSONObject("common")
                        ?.optJSONObject("displayText")
                        ?.opt("defaultPattern")
                    cleanRawString(displayPattern)
                }
                if (commentText.isNotBlank()) {
                    val eventId = optFirstString(
                        objs = listOf(root, payload, innerData, root.optJSONObject("common")),
                        keys = listOf("msgId", "msg_id", "eventId", "event_id", "id")
                    )
                    if (!eventDeduplicator.markAndCheckIsNew("chat", eventId, uniqueId.ifBlank { user }, commentText)) {
                        Log.d(TAG, "Deduped duplicate chat event from @$user")
                        _dropEvents.tryEmit(WsDropEvent("chat", DROP_REASON_DUPLICATE, user))
                        return
                    }
                    promoteRoomConnectedOnLiveEvent()
                    synchronized(connectionLock) {
                        isSubscribeInFlight = false
                        if (pendingTikTokUsername.isNotBlank()) {
                            subscribedUsername = pendingTikTokUsername
                        }
                    }
                    _errorMessage.value = null
                    updateHostAvatarIfSenderMatches(user, uniqueId, avatar)
                    val chatComment = TikTokComment(
                        username = user,
                        avatarUrl = avatar,
                        comment = commentText,
                        isGift = false,
                        uniqueId = uniqueId
                    )
                    appendComment(chatComment)
                    _chatEvents.tryEmit(chatComment)
                    val chatTotal = _chatMessageCount.updateAndGet { it + 1 }
                    _parsedEventCount.update { it + 1 }
                    _lastEventLabel.value = "chat"
                    appendLog("Komen #$chatTotal @$user: ${commentText.take(40)}")
                } else {
                    _lastEventLabel.value = "chat(kosong)"
                    appendLog("Chat kosong [$event]: ${root.toString().take(80)}", isError = true)
                    _dropEvents.tryEmit(WsDropEvent("chat", DROP_REASON_EMPTY, user.ifBlank { "tanpa_nama" }))
                }
            }

            event == "gift" || event == "gift_received" || event == "webcast_gift_message" -> {
                updateHostAvatarIfSenderMatches(user, uniqueId, avatar)
                val giftName = optFirstString(
                    objs = listOf(giftDetails, payload, innerData, root),
                    keys = listOf("giftName", "gift_name", "name", "describe")
                ).ifBlank { "Rose" }
                val coinValue = optFirstInt(
                    objs = listOf(payload, giftDetails, innerData, root),
                    keys = listOf("diamondCount", "diamond_count", "coinCount", "coins", "coin", "diamonds", "price"),
                    default = 0
                ).coerceAtLeast(0)
                val repeatCount = optFirstInt(
                    objs = listOf(payload, giftDetails, innerData, root),
                    keys = listOf("repeatCount", "repeat_count", "comboCount", "combo_count", "quantity", "count"),
                    default = 1
                ).coerceAtLeast(1)
                val rawGiftEventId = optFirstString(
                    objs = listOf(root, payload, innerData, root.optJSONObject("common")),
                    keys = listOf("msgId", "msg_id", "eventId", "event_id", "groupId", "id")
                )
                val giftEventId = if (rawGiftEventId.isNotBlank()) "$rawGiftEventId:r$repeatCount" else ""
                if (!eventDeduplicator.markAndCheckIsNew("gift", giftEventId, uniqueId.ifBlank { user }, "$giftName:$coinValue:$repeatCount")) {
                    Log.d(TAG, "Deduped duplicate gift event $giftName x$repeatCount from @$user")
                    _dropEvents.tryEmit(WsDropEvent("gift", DROP_REASON_DUPLICATE, "$user:$giftName x$repeatCount"))
                    return
                }
                promoteRoomConnectedOnLiveEvent()
                if (_status.value != WebSocketStatus.CONNECTED) {
                    recordImportantEvent("gift:@$user:$giftName")
                }
                val giftComment = TikTokComment(
                    username = user,
                    avatarUrl = avatar,
                    comment = if (repeatCount > 1) "mengirim $giftName x$repeatCount!" else "mengirim $giftName!",
                    isGift = true,
                    giftName = giftName,
                    coinValue = coinValue,
                    repeatCount = repeatCount,
                    uniqueId = uniqueId
                )
                appendComment(giftComment)
                StreamStateBridge.emitGift(giftComment)
                _giftEvents.tryEmit(giftComment)
                _parsedEventCount.update { it + 1 }
                _lastEventLabel.value = "gift"
            }

            event == "join" || event == "member" || event == "user_join" ||
                event == "joined" || event == "viewer_join" || event == "room_enter" ||
                event == "enter" || event == "webcast_member_message" -> {
                val joinEventId = optFirstString(
                    objs = listOf(root, payload, innerData, root.optJSONObject("common")),
                    keys = listOf("msgId", "msg_id", "eventId", "event_id", "id")
                )
                if (!eventDeduplicator.markAndCheckIsNew("join", joinEventId, uniqueId.ifBlank { user }, "join")) {
                    Log.d(TAG, "Deduped duplicate join event from @$user")
                    _dropEvents.tryEmit(WsDropEvent("join", DROP_REASON_DUPLICATE, user))
                    return
                }
                promoteRoomConnectedOnLiveEvent()
                updateHostAvatarIfSenderMatches(user, uniqueId, avatar)
                val joinEvent = TikTokJoinEvent(
                    username = user,
                    uniqueId = uniqueId,
                    avatarUrl = avatar
                )
                val joinComment = TikTokComment(
                    username = user,
                    avatarUrl = avatar,
                    comment = "bergabung",
                    isGift = false,
                    isJoin = true,
                    uniqueId = uniqueId
                )
                appendComment(joinComment)
                StreamStateBridge.emitJoin(joinEvent)
                _joinEvents.tryEmit(joinEvent)
                val memberCount = optFirstInt(searchObjs, listOf("memberCount", "viewerCount", "viewer_count"), -1)
                if (memberCount >= 0) {
                    _viewerCount.value = memberCount
                } else if (_viewerCount.value == 0) {
                    _viewerCount.value = 1
                } else {
                    _viewerCount.update { it + 1 }
                }
                _parsedEventCount.update { it + 1 }
                _lastEventLabel.value = "join"
            }

            event == "like" || event == "digg" || event == "webcast_like_message" -> {
                updateHostAvatarIfSenderMatches(user, uniqueId, avatar)
                val count = optFirstInt(
                    objs = searchObjs,
                    keys = listOf("likeCount", "like_count", "count", "likes", "diggCount"),
                    default = 1
                ).coerceAtLeast(1)
                val total = optFirstInt(
                    objs = searchObjs,
                    keys = listOf("totalLikeCount", "total_like_count", "total"),
                    default = -1
                )
                if (total >= 0) {
                    _likeCount.value = total
                } else {
                    _likeCount.update { it + count }
                }
                val likeEvent = TikTokLikeEvent(
                    username = user,
                    count = count,
                    avatarUrl = avatar,
                    uniqueId = uniqueId
                )
                StreamStateBridge.emitLike(likeEvent)
                _likeEvents.tryEmit(likeEvent)
                _parsedEventCount.update { it + 1 }
                _lastEventLabel.value = "like"
            }

            event == "follow" || event == "webcast_follow_message" ||
                ((event == "social" || event == "webcast_social_message") && displayType.contains("follow")) -> {
                updateHostAvatarIfSenderMatches(user, uniqueId, avatar)
                val followEvent = TikTokFollowEvent(
                    username = user,
                    avatarUrl = avatar,
                    uniqueId = uniqueId
                )
                _followEvents.tryEmit(followEvent)
                _parsedEventCount.update { it + 1 }
                _lastEventLabel.value = "follow"
            }

            event == "roomuser" || event == "room_user" || event == "viewer" ||
                event == "viewers" || event == "room" || event == "stats" || event == "room_stats" -> {
                val count = optFirstInt(
                    objs = searchObjs,
                    keys = listOf(
                        "viewerCount",
                        "viewer_count",
                        "count",
                        "viewers",
                        "userCount",
                        "user_count",
                        "memberCount",
                        "member_count"
                    ),
                    default = -1
                )
                if (count >= 0) {
                    _viewerCount.value = count
                }
                _lastEventLabel.value = "room"
            }

            event == "error" || event == "err" -> {
                val msg = optFirstString(
                    searchObjs,
                    listOf("message", "error", "msg", "reason", "detail")
                ).ifBlank { root.toString().take(120) }
                val isCancelledByDisconnect = msg.contains("cancelled by disconnect", ignoreCase = true) ||
                    msg.contains("canceled by disconnect", ignoreCase = true)
                synchronized(connectionLock) {
                    isSubscribeInFlight = false
                    if (!isCancelledByDisconnect) {
                        subscribedUsername = ""
                    }
                }
                Log.w(TAG, "WS bridge error event: $msg")
                if (isCancelledByDisconnect) {
                    // Jangan tampilkan toast/error atau retry loop saat server membatalkan percobaan connect ganda
                    if (_errorMessage.value?.contains("cancelled by disconnect", ignoreCase = true) == true ||
                        _errorMessage.value?.contains("canceled by disconnect", ignoreCase = true) == true
                    ) {
                        _errorMessage.value = null
                    }
                    appendLog("Info WS: percobaan connect ganda dibatalkan server")
                } else {
                    _errorMessage.value = msg
                    _lastEventLabel.value = "error"
                    _status.value = WebSocketStatus.ERROR
                    val shouldRetry = isLiveActive ||
                        msg.contains("offline", ignoreCase = true) ||
                        msg.contains("useroffline", ignoreCase = true) ||
                        msg.contains("disconnect", ignoreCase = true) ||
                        msg.contains("timeout", ignoreCase = true)
                    if (shouldRetry && !isManualDisconnect) {
                        appendLog("Server error: $msg • retry 5 dtk", isError = true)
                        scheduleSubscribeRetry()
                    } else {
                        appendLog("Server error: $msg", isError = true)
                    }
                }
            }

            event == "connected" || event == "connect" || event == "ready" ||
                event == "status" || event == "room_info" || event == "welcome" -> {
                val roomId = optFirstString(searchObjs, listOf("roomId", "room_id"))
                val statusMsg = optFirstString(searchObjs, listOf("message", "status", "msg"))
                val connectedUser = sanitizeUsername(
                    optFirstString(searchObjs, listOf("username", "uniqueId"))
                ).ifBlank { pendingTikTokUsername }
                if (connectedUser.isNotBlank()) {
                    _connectedUsername.value = connectedUser
                }
                val incomingHostAvatar = explicitHostAvatar
                    .ifBlank { extractProfileUrlByPriority(hostSearchObjs) }
                    .ifBlank { avatar }
                if (incomingHostAvatar.isNotBlank()) {
                    _hostAvatarUrl.value = incomingHostAvatar
                    val hostKeyName = connectedUser.ifBlank { pendingTikTokUsername.ifBlank { "deni.ginanjar" } }
                    cacheUserAvatar(hostKeyName, hostKeyName, incomingHostAvatar)
                    cacheUserAvatar("deni.ginanjar", "deni.ginanjar", incomingHostAvatar)
                }
                val isOfflineStatus = statusMsg.contains("offline", ignoreCase = true)
                synchronized(connectionLock) {
                    isSubscribeInFlight = false
                    if (isOfflineStatus) {
                        subscribedUsername = ""
                    } else if (connectedUser.isNotBlank()) {
                        subscribedUsername = connectedUser
                        retrySubscribeJob?.cancel()
                        retrySubscribeJob = null
                    }
                }
                if (!isOfflineStatus) {
                    _errorMessage.value = null
                    if (_status.value != WebSocketStatus.CONNECTED) {
                        _status.value = WebSocketStatus.CONNECTED
                    }
                }
                val summary = buildString {
                    append("Server [$event]")
                    if (roomId.isNotBlank()) append(" roomId=$roomId")
                    if (statusMsg.isNotBlank()) append(": $statusMsg")
                }
                _lastEventLabel.value = event.take(12)
                appendLog(summary)
                if (isOfflineStatus && !isManualDisconnect) {
                    _status.value = WebSocketStatus.ERROR
                    _errorMessage.value = statusMsg
                    scheduleSubscribeRetry()
                }
            }

            event == "disconnected" || event == "disconnect" -> {
                val reason = optFirstString(searchObjs, listOf("message", "reason", "msg"))
                    .ifBlank { "TikTok bridge terputus" }
                synchronized(connectionLock) {
                    isSubscribeInFlight = false
                    subscribedUsername = ""
                }
                _lastEventLabel.value = "disconnect"
                _status.value = WebSocketStatus.ERROR
                appendLog("Server disconnect: $reason • retry 5 dtk", isError = true)
                if (!isManualDisconnect) {
                    scheduleSubscribeRetry()
                }
            }

            else -> {
                val label = event.ifBlank { "unknown" }.take(12)
                _lastEventLabel.value = label
                if (event != "pong" && event != "heartbeat" && event != "ping") {
                    appendLog("Event [$label]: ${root.toString().take(90)}")
                    _dropEvents.tryEmit(WsDropEvent("payload", DROP_REASON_BAD_PAYLOAD, label))
                }
            }
        }
    }

    private fun promoteRoomConnectedOnLiveEvent() {
        if (_status.value == WebSocketStatus.CONNECTED && _connectedUsername.value.isBlank()) {
            _connectedUsername.value = pendingTikTokUsername.ifBlank { "room" }
        }
    }

    fun simulateComment() {
        val sampleComments = listOf(
            "denz_creator" to "Kualitas videonya bening banget bang!",
            "nadia.live" to "Suaranya jernih, lanjut terus 🔥",
            "rizky_gamers" to "Halo dari Bandung! Semangat live-nya",
            "salsa_queen" to "Bisa request lagu kak?",
            "arief.tech" to "Overlay-nya rapi banget mirip OBS!"
        )
        val (user, text) = sampleComments[simIndex % sampleComments.size]
        simIndex++
        val chatComment = TikTokComment(
            username = user,
            avatarUrl = buildAvatarUrl(user),
            comment = text,
            isGift = false,
            uniqueId = user
        )
        markSimulatedEvent(chatComment.id)
        appendComment(chatComment)
        _chatEvents.tryEmit(chatComment)
        if (_viewerCount.value == 0) {
            _viewerCount.value = 128
        } else {
            _viewerCount.update { it + 1 }
        }
    }

    fun simulateGift(specificGiftName: String? = null, coinValue: Int? = null) {
        val sampleGifts = listOf(
            Triple("sultan_muda", "TikTok Universe", 44999),
            Triple("aurel.vip", "Rose", 1),
            Triple("bima_pro", "Galaxy", 1000),
            Triple("caca_luv", "Donut", 30),
            Triple("raja_gift", "Lion", 29999)
        )
        val (defaultUser, defaultGift, defaultCoins) = sampleGifts[simIndex % sampleGifts.size]
        val user = if (specificGiftName != null) "mawar_lovers_${(simIndex % 9) + 1}" else defaultUser
        val giftName = specificGiftName ?: defaultGift
        val resolvedCoins = coinValue ?: if (specificGiftName == null) defaultCoins else 1
        simIndex++
        val giftComment = TikTokComment(
            username = user,
            avatarUrl = buildAvatarUrl(user),
            comment = "mengirim $giftName!",
            isGift = true,
            giftName = giftName,
            coinValue = resolvedCoins,
            uniqueId = user
        )
        markSimulatedEvent(giftComment.id)
        appendComment(giftComment)
        StreamStateBridge.emitGift(giftComment)
        _giftEvents.tryEmit(giftComment)
        if (_viewerCount.value < 150) {
            _viewerCount.value = 245
        }
    }

    fun simulateGiftRose() {
        simulateGift("Rose")
    }

    fun simulateJoin() {
        val sampleViewers = listOf(
            "Dian Permata",
            "Raka Pratama",
            "Siti Rahma",
            "Budi Santoso",
            "Nisa Putri"
        )
        val viewerName = sampleViewers[simIndex % sampleViewers.size]
        simIndex++
        val uniqueId = viewerName.lowercase().replace(" ", ".")
        val joinEvent = TikTokJoinEvent(
            username = viewerName,
            uniqueId = uniqueId,
            avatarUrl = ""
        )
        markSimulatedEvent(joinEvent.id)
        appendComment(
            TikTokComment(
                username = viewerName,
                avatarUrl = "",
                comment = "bergabung",
                isGift = false,
                isJoin = true,
                uniqueId = uniqueId
            )
        )
        StreamStateBridge.emitJoin(joinEvent)
        _joinEvents.tryEmit(joinEvent)
        _viewerCount.update { if (it == 0) 101 else it + 1 }
    }

    fun simulateLike() {
        val user = "fans_${(simIndex % 9) + 1}"
        val likeEvent = TikTokLikeEvent(
            username = user,
            count = 5,
            avatarUrl = buildAvatarUrl(user),
            uniqueId = user
        )
        simIndex++
        _likeCount.update { it + likeEvent.count }
        StreamStateBridge.emitLike(likeEvent)
        _likeEvents.tryEmit(likeEvent)
    }

    fun simulateFollow() {
        val sampleFollowers = listOf("dina_run", "raka_flash", "salsa_pro", "budi_turbo")
        val user = sampleFollowers[simIndex % sampleFollowers.size]
        simIndex++
        _followEvents.tryEmit(
            TikTokFollowEvent(
                username = user,
                avatarUrl = buildAvatarUrl(user),
                uniqueId = user
            )
        )
    }

    private fun isPlaceholderAvatar(url: String): Boolean =
        url.isBlank() || url.contains("dicebear.com", ignoreCase = true)

    private fun normalizeAvatarKey(raw: String): String =
        sanitizeUsername(raw).lowercase()

    private fun cacheUserAvatar(user: String, uniqueId: String, avatar: String) {
        val clean = avatar.trim()
        if (clean.isBlank()) return
        val keys = buildList {
            val u = normalizeAvatarKey(user)
            if (u.isNotBlank() && !u.equals("penonton", ignoreCase = true)) add(u)
            val uid = normalizeAvatarKey(uniqueId)
            if (uid.isNotBlank() && !uid.equals("penonton", ignoreCase = true)) add(uid)
        }
        for (k in keys) {
            val prev = userAvatarCache[k]
            if (prev.isNullOrBlank() || (!isPlaceholderAvatar(clean) && prev != clean) || isPlaceholderAvatar(prev)) {
                userAvatarCache[k] = clean
            }
        }
    }

    private fun resolveCachedAvatar(user: String, uniqueId: String, incomingAvatar: String): String {
        val cleanIncoming = incomingAvatar.trim()
        if (cleanIncoming.isNotBlank() && !isPlaceholderAvatar(cleanIncoming)) {
            cacheUserAvatar(user, uniqueId, cleanIncoming)
            return cleanIncoming
        }
        val uidKey = normalizeAvatarKey(uniqueId)
        val userKey = normalizeAvatarKey(user)
        val cached = (if (uidKey.isNotBlank()) userAvatarCache[uidKey] else null)
            ?: (if (userKey.isNotBlank()) userAvatarCache[userKey] else null)
        if (!cached.isNullOrBlank() && !isPlaceholderAvatar(cached)) {
            return cached
        }
        val normalizedHost = normalizeAvatarKey(pendingTikTokUsername)
        val isHostSender = (normalizedHost.isNotBlank() && (userKey == normalizedHost || uidKey == normalizedHost)) ||
            userKey == "deni.ginanjar" || uidKey == "deni.ginanjar"
        val knownHost = _hostAvatarUrl.value.trim()
        if (isHostSender && knownHost.isNotBlank()) {
            return knownHost
        }
        if (cleanIncoming.isNotBlank()) {
            cacheUserAvatar(user, uniqueId, cleanIncoming)
            return cleanIncoming
        }
        return cached.orEmpty()
    }

    private fun appendComment(item: TikTokComment) {
        val resolvedUrl = resolveCachedAvatar(item.username, item.uniqueId, item.avatarUrl)
        val resolvedItem = if (resolvedUrl != item.avatarUrl) item.copy(avatarUrl = resolvedUrl) else item
        val targetUserKey = normalizeAvatarKey(resolvedItem.username)
        val targetUidKey = normalizeAvatarKey(resolvedItem.uniqueId)
        _comments.update { current ->
            val backfilled = if (resolvedUrl.isNotBlank()) {
                current.map { old ->
                    val oldUser = normalizeAvatarKey(old.username)
                    val oldUid = normalizeAvatarKey(old.uniqueId)
                    val sameUser = (targetUidKey.isNotBlank() && (oldUid == targetUidKey || oldUser == targetUidKey)) ||
                        (targetUserKey.isNotBlank() && (oldUser == targetUserKey || oldUid == targetUserKey))
                    if (sameUser && (old.avatarUrl.isBlank() || (isPlaceholderAvatar(old.avatarUrl) && !isPlaceholderAvatar(resolvedUrl)))) {
                        old.copy(avatarUrl = resolvedUrl)
                    } else {
                        old
                    }
                }
            } else {
                current
            }
            val next = (backfilled + resolvedItem).takeLast(MAX_COMMENTS)
            StreamStateBridge.updateComments(next)
            next
        }
    }

    private fun updateHostAvatarIfSenderMatches(user: String, uniqueId: String, avatar: String) {
        if (avatar.isBlank() || isPlaceholderAvatar(avatar)) return
        val normalizedHost = sanitizeUsername(pendingTikTokUsername).lowercase()
        val senderUser = sanitizeUsername(user).lowercase()
        val senderUid = sanitizeUsername(uniqueId).lowercase()
        val matchesPending = normalizedHost.isNotBlank() &&
            (senderUser == normalizedHost || senderUid == normalizedHost)
        val matchesDefaultHost = senderUser == "deni.ginanjar" || senderUid == "deni.ginanjar"
        if (matchesPending || matchesDefaultHost) {
            _hostAvatarUrl.value = avatar
            cacheUserAvatar("deni.ginanjar", "deni.ginanjar", avatar)
        }
    }

    private fun buildAvatarUrl(seed: String): String {
        return "https://api.dicebear.com/9.x/avataaars/png?seed=${seed.replace(" ", "_")}"
    }

    fun release() {
        disconnect()
        networkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        connectivityManager = null
        eventDeduplicator.clear()
        incomingJsonQueue.close()
        if (hasInitializedClient) {
            client.dispatcher.executorService.shutdown()
        }
    }

    companion object {
        private const val TAG = "TikTokWS"
        private const val MAX_COMMENTS = 25
        private const val MAX_LOG_LINES = 16
        private const val LIVE_AUTO_RETRY_MS = 2_000L
        private const val NETWORK_RECOVERY_DELAY_MS = 400L
        private const val FORCE_RECONNECT_DEBOUNCE_MS = 1_500L
        private const val RECONNECT_INITIAL_DELAY_MS = 2_000L
        private const val RECONNECT_MAX_DELAY_MS = 30_000L
        const val DROP_REASON_EMPTY = "kosong"
        const val DROP_REASON_DUPLICATE = "duplikat"
        const val DROP_REASON_BAD_PAYLOAD = "format_payload"
    }
}

data class WsDropEvent(
    val eventType: String,
    val reason: String,
    val detail: String
)
