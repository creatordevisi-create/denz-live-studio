package com.example.network

import android.util.Log
import com.example.model.TikTokComment
import com.example.model.TikTokFollowEvent
import com.example.model.TikTokJoinEvent
import com.example.model.TikTokLikeEvent
import com.example.model.WebSocketStatus
import com.example.stream.StreamStateBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class TikTokWebSocketManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var hasInitializedClient = false
    private val client: OkHttpClient by lazy {
        hasInitializedClient = true
        OkHttpClient.Builder()
            .pingInterval(20, TimeUnit.SECONDS)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var isManualDisconnect = false

    @Volatile
    private var activeWsUrl: String = ""

    private var reconnectJob: Job? = null
    private var reconnectAttempt = 0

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

    private val _lastEventLabel = MutableStateFlow("")
    val lastEventLabel: StateFlow<String> = _lastEventLabel.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var simIndex = 0
    private var pendingTikTokUsername: String = ""

    fun connect(wsUrl: String, tiktokUsername: String = "") {
        val trimmedUrl = wsUrl.trim()
        val cleanUser = tiktokUsername.trim().removePrefix("@")
        if (trimmedUrl.isBlank() || (!trimmedUrl.startsWith("ws://") && !trimmedUrl.startsWith("wss://"))) {
            _status.value = WebSocketStatus.ERROR
            _errorMessage.value = "URL WebSocket harus diawali ws:// atau wss://"
            return
        }

        val targetChanged = trimmedUrl != activeWsUrl || cleanUser != pendingTikTokUsername
        if (!targetChanged && webSocket != null &&
            (_status.value == WebSocketStatus.CONNECTED || _status.value == WebSocketStatus.CONNECTING)
        ) {
            isManualDisconnect = false
            return
        }
        if (targetChanged) {
            _rawMessageCount.value = 0
            _parsedEventCount.value = 0
            _lastEventLabel.value = ""
        }

        isManualDisconnect = false
        reconnectAttempt = 0
        reconnectJob?.cancel()
        reconnectJob = null
        activeWsUrl = trimmedUrl
        pendingTikTokUsername = cleanUser

        openSocket(trimmedUrl)
    }

    private fun openSocket(trimmedUrl: String) {
        val previous = webSocket
        webSocket = null
        try {
            previous?.cancel()
        } catch (_: Exception) {
        }

        _status.value = WebSocketStatus.CONNECTING
        _errorMessage.value = null

        val request = Request.Builder()
            .url(trimmedUrl)
            .build()

        val socketRef = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (this@TikTokWebSocketManager.webSocket !== webSocket) return
                reconnectAttempt = 0
                _status.value = WebSocketStatus.CONNECTED
                _errorMessage.value = null
                Log.i(TAG, "WS connected to $trimmedUrl (user=$pendingTikTokUsername)")
                if (pendingTikTokUsername.isNotBlank()) {
                    val connectPayload = JSONObject().apply {
                        put("action", "connect")
                        put("event", "connect")
                        put("type", "connect")
                        put("username", pendingTikTokUsername)
                        put("uniqueId", pendingTikTokUsername)
                    }.toString()
                    webSocket.send(connectPayload)
                    Log.i(TAG, "Sent connect payload: $connectPayload")
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (this@TikTokWebSocketManager.webSocket !== webSocket) return
                handleIncomingJson(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                if (this@TikTokWebSocketManager.webSocket !== webSocket) return
                webSocket.close(1000, null)
                if (isManualDisconnect) {
                    _status.value = WebSocketStatus.DISCONNECTED
                } else {
                    Log.w(TAG, "WS closing (code=$code, reason=$reason), scheduling reconnect")
                    scheduleReconnect()
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (this@TikTokWebSocketManager.webSocket !== webSocket) return
                if (isManualDisconnect) {
                    _status.value = WebSocketStatus.DISCONNECTED
                } else {
                    Log.w(TAG, "WS closed unexpectedly (code=$code, reason=$reason)")
                    scheduleReconnect()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (this@TikTokWebSocketManager.webSocket !== webSocket) return
                if (isManualDisconnect) {
                    _status.value = WebSocketStatus.DISCONNECTED
                    return
                }
                _status.value = WebSocketStatus.ERROR
                _errorMessage.value = t.localizedMessage ?: "Koneksi WebSocket terputus"
                Log.w(TAG, "WS failure: ${t.localizedMessage}", t)
                scheduleReconnect()
            }
        })
        webSocket = socketRef
    }

    private fun scheduleReconnect() {
        if (isManualDisconnect || activeWsUrl.isBlank()) return
        if (reconnectJob?.isActive == true) return
        val delayMs = when (reconnectAttempt) {
            0 -> 2000L
            1 -> 4000L
            2 -> 8000L
            else -> 15000L
        }
        reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(10)
        reconnectJob = scope.launch {
            _status.value = WebSocketStatus.CONNECTING
            delay(delayMs)
            if (!isManualDisconnect && activeWsUrl.isNotBlank()) {
                Log.i(TAG, "Reconnecting WS attempt #$reconnectAttempt -> $activeWsUrl")
                openSocket(activeWsUrl)
            }
        }
    }

    fun disconnect() {
        isManualDisconnect = true
        reconnectJob?.cancel()
        reconnectJob = null
        reconnectAttempt = 0
        val existing = webSocket
        webSocket = null
        try {
            existing?.close(1000, "Client disconnected")
        } catch (_: Exception) {
        }
        _status.value = WebSocketStatus.DISCONNECTED
    }

    internal fun handleIncomingJson(rawJson: String) {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return
        _rawMessageCount.update { it + 1 }
        try {
            if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i)
                    if (item != null) {
                        handleEventObject(item)
                    }
                }
            } else {
                handleEventObject(JSONObject(trimmed))
            }
        } catch (_: Exception) {
            // Abaikan payload non-JSON (misal heartbeat/echo plain text)
            _lastEventLabel.value = "raw"
            Log.d(TAG, "WS non-JSON frame: ${trimmed.take(120)}")
        }
    }

    private fun handleEventObject(root: JSONObject) {
        fun optNonObjectString(obj: JSONObject?, key: String): String {
            if (obj == null || !obj.has(key) || obj.isNull(key)) return ""
            val raw = obj.opt(key) ?: return ""
            return if (raw is JSONObject || raw is JSONArray) "" else raw.toString().trim()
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

        val rawEvent = optFirstString(
            objs = listOf(root, payload),
            keys = listOf("event", "type", "eventName", "action", "kind")
        ).lowercase()

        val giftDetails = payload.optJSONObject("giftDetails")
            ?: payload.optJSONObject("extendedGiftInfo")
            ?: payload.optJSONObject("gift")
            ?: root.optJSONObject("giftDetails")
            ?: root.optJSONObject("extendedGiftInfo")
            ?: root.optJSONObject("gift")

        val event = rawEvent.ifBlank {
            when {
                optFirstString(
                    listOf(payload, root),
                    listOf("comment", "text", "content", "msg")
                ).isNotBlank() -> "chat"
                giftDetails != null ||
                    optFirstString(listOf(payload, root), listOf("giftName", "gift_name")).isNotBlank() ||
                    payload.has("giftId") || root.has("giftId") -> "gift"
                payload.has("likeCount") || payload.has("like_count") || payload.has("diggCount") -> "like"
                else -> ""
            }
        }

        val userObj = payload.optJSONObject("user")
            ?: payload.optJSONObject("author")
            ?: payload.optJSONObject("sender")
            ?: payload.optJSONObject("member")
            ?: root.optJSONObject("user")
            ?: root.optJSONObject("author")
            ?: root.optJSONObject("sender")

        val rawUniqueId = optFirstString(
            objs = listOf(userObj, payload, root),
            keys = listOf("uniqueId", "unique_id", "username", "handle")
        )
        val rawUser = optFirstString(
            objs = listOf(userObj, payload, root),
            keys = listOf("nickname", "displayName", "username", "user", "uniqueId", "unique_id")
        ).ifBlank { rawUniqueId }
            .ifBlank { "Penonton" }

        val user = rawUser
        val uniqueId = rawUniqueId.ifBlank { user }

        fun extractProfileUrl(obj: JSONObject?): String {
            if (obj == null) return ""
            val direct = optFirstString(
                objs = listOf(obj),
                keys = listOf("avatar", "avatarUrl", "profilePictureUrl", "profile_picture_url", "headImage")
            )
            if (direct.isNotBlank()) return direct
            val picObj = obj.optJSONObject("profilePicture") ?: return ""
            val urls = picObj.optJSONArray("urlList") ?: picObj.optJSONArray("urls") ?: return ""
            return urls.optString(0, "").trim()
        }

        val avatar = extractProfileUrl(userObj)
            .ifBlank { extractProfileUrl(payload) }
            .ifBlank { extractProfileUrl(root) }
            .ifBlank { buildAvatarUrl(uniqueId) }

        val displayType = optFirstString(
            objs = listOf(payload, root),
            keys = listOf("displayType", "display_type")
        ).lowercase()

        Log.d(TAG, "WS event='$event' user='$user' uniqueId='$uniqueId'")

        when {
            event == "chat" || event == "comment" || event == "chatmessage" ||
                event == "webcast_chat_message" || event == "message" -> {
                val commentText = optFirstString(
                    objs = listOf(payload, root),
                    keys = listOf("comment", "text", "message", "content", "msg", "body")
                )
                if (commentText.isNotBlank()) {
                    val chatComment = TikTokComment(
                        username = user,
                        avatarUrl = avatar,
                        comment = commentText,
                        isGift = false,
                        uniqueId = uniqueId
                    )
                    appendComment(chatComment)
                    _chatEvents.tryEmit(chatComment)
                    _parsedEventCount.update { it + 1 }
                    _lastEventLabel.value = "chat"
                } else {
                    _lastEventLabel.value = "chat(kosong)"
                }
            }

            event == "gift" || event == "gift_received" || event == "webcast_gift_message" -> {
                val giftName = optFirstString(
                    objs = listOf(giftDetails, payload, root),
                    keys = listOf("giftName", "gift_name", "name", "describe")
                ).ifBlank { "Rose" }
                val coinValue = optFirstInt(
                    objs = listOf(payload, giftDetails, root),
                    keys = listOf("diamondCount", "diamond_count", "coinCount", "coins", "coin", "diamonds", "price"),
                    default = 0
                ).coerceAtLeast(0)
                val giftComment = TikTokComment(
                    username = user,
                    avatarUrl = avatar,
                    comment = "mengirim $giftName!",
                    isGift = true,
                    giftName = giftName,
                    coinValue = coinValue,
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
                val joinEvent = TikTokJoinEvent(
                    username = user,
                    uniqueId = uniqueId,
                    avatarUrl = avatar
                )
                StreamStateBridge.emitJoin(joinEvent)
                _joinEvents.tryEmit(joinEvent)
                val memberCount = optFirstInt(listOf(payload, root), listOf("memberCount", "viewerCount"), -1)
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
                val count = optFirstInt(
                    objs = listOf(payload, root),
                    keys = listOf("likeCount", "like_count", "count", "likes", "diggCount"),
                    default = 1
                ).coerceAtLeast(1)
                val total = optFirstInt(
                    objs = listOf(payload, root),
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
                    objs = listOf(payload, root),
                    keys = listOf("viewerCount", "viewer_count", "count", "viewers"),
                    default = -1
                )
                if (count >= 0) {
                    _viewerCount.value = count
                }
                _lastEventLabel.value = "room"
            }

            event == "error" || event == "err" -> {
                val msg = optFirstString(listOf(payload, root), listOf("message", "error", "msg", "reason"))
                    .ifBlank { "Error dari server WS bridge" }
                _errorMessage.value = msg
                _lastEventLabel.value = "error"
                Log.w(TAG, "WS bridge error event: $msg")
            }

            else -> {
                _lastEventLabel.value = event.ifBlank { "unknown" }.take(12)
            }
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
        val joinEvent = TikTokJoinEvent(
            username = viewerName,
            uniqueId = viewerName.lowercase().replace(" ", "."),
            avatarUrl = buildAvatarUrl(viewerName)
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

    private fun appendComment(item: TikTokComment) {
        _comments.update { current ->
            val next = (current + item).takeLast(MAX_COMMENTS)
            StreamStateBridge.updateComments(next)
            next
        }
    }

    private fun buildAvatarUrl(seed: String): String {
        return "https://api.dicebear.com/9.x/avataaars/png?seed=${seed.replace(" ", "_")}"
    }

    fun release() {
        disconnect()
        if (hasInitializedClient) {
            client.dispatcher.executorService.shutdown()
        }
    }

    companion object {
        private const val TAG = "TikTokWS"
        private const val MAX_COMMENTS = 20
    }
}
