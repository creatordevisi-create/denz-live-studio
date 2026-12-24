package com.example.network

import android.util.Log
import com.example.model.TikTokComment
import com.example.model.TikTokFollowEvent
import com.example.model.TikTokJoinEvent
import com.example.model.TikTokLikeEvent
import com.example.model.WebSocketStatus
import com.example.model.WsLogEntry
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
    private var isLiveActive = false

    @Volatile
    private var activeWsUrl: String = ""

    private var reconnectJob: Job? = null
    private var retrySubscribeJob: Job? = null
    private var reconnectAttempt = 0
    private val timeFormatLock = Any()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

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

    private val _connectedUsername = MutableStateFlow("")
    val connectedUsername: StateFlow<String> = _connectedUsername.asStateFlow()

    private val _logs = MutableStateFlow<List<WsLogEntry>>(emptyList())
    val logs: StateFlow<List<WsLogEntry>> = _logs.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var simIndex = 0
    private var pendingTikTokUsername: String = ""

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
        val cleanUser = sanitizeUsername(tiktokUsername)
        if (trimmedUrl.isBlank() || (!trimmedUrl.startsWith("ws://") && !trimmedUrl.startsWith("wss://"))) {
            _status.value = WebSocketStatus.ERROR
            _errorMessage.value = "URL WebSocket harus diawali ws:// atau wss://"
            appendLog("Gagal: URL WS tidak valid ($trimmedUrl)", isError = true)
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
        retrySubscribeJob?.cancel()
        retrySubscribeJob = null
        activeWsUrl = trimmedUrl
        pendingTikTokUsername = cleanUser
        _connectedUsername.value = cleanUser

        openSocket(trimmedUrl)
    }

    private fun sendConnectPayload(socket: WebSocket) {
        val cleanUser = sanitizeUsername(pendingTikTokUsername)
        if (cleanUser.isBlank()) {
            appendLog("Username TikTok kosong, menunggu event dari server")
            return
        }
        pendingTikTokUsername = cleanUser
        val connectPayload = JSONObject().apply {
            put("action", "connect")
            put("event", "connect")
            put("type", "connect")
            put("username", cleanUser)
            put("uniqueId", cleanUser)
        }.toString()
        val sent = socket.send(connectPayload)
        Log.i(TAG, "Sent connect payload (sent=$sent): $connectPayload")
        appendLog(
            if (sent) "Kirim connect ke @$cleanUser" else "Gagal kirim connect ke @$cleanUser",
            isError = !sent
        )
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
        appendLog(
            if (pendingTikTokUsername.isNotBlank()) {
                "Menghubungkan ke @$pendingTikTokUsername…"
            } else {
                "Menghubungkan ke $trimmedUrl…"
            }
        )

        val request = Request.Builder()
            .url(trimmedUrl)
            .build()

        val socketRef = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (this@TikTokWebSocketManager.webSocket !== webSocket) return
                reconnectAttempt = 0
                _status.value = WebSocketStatus.CONNECTED
                _connectedUsername.value = pendingTikTokUsername
                _errorMessage.value = null
                Log.i(TAG, "WS connected to $trimmedUrl (user=$pendingTikTokUsername)")
                appendLog(
                    if (pendingTikTokUsername.isNotBlank()) {
                        "WS terbuka (HTTP ${response.code}) -> @$pendingTikTokUsername"
                    } else {
                        "WS terbuka (HTTP ${response.code})"
                    }
                )
                sendConnectPayload(webSocket)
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
                    appendLog("Koneksi ditutup manual ($code)")
                } else {
                    val detail = reason.ifBlank { "server menutup" }
                    Log.w(TAG, "WS closing (code=$code, reason=$detail), scheduling reconnect")
                    appendLog("WS menutup ($code): $detail • retry 5 dtk", isError = true)
                    scheduleReconnect(delayMsOverride = LIVE_AUTO_RETRY_MS)
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (this@TikTokWebSocketManager.webSocket !== webSocket) return
                if (isManualDisconnect) {
                    _status.value = WebSocketStatus.DISCONNECTED
                } else {
                    val detail = reason.ifBlank { "terputus" }
                    Log.w(TAG, "WS closed unexpectedly (code=$code, reason=$detail)")
                    appendLog("WS terputus ($code): $detail • retry 5 dtk", isError = true)
                    scheduleReconnect(delayMsOverride = LIVE_AUTO_RETRY_MS)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (this@TikTokWebSocketManager.webSocket !== webSocket) return
                if (isManualDisconnect) {
                    _status.value = WebSocketStatus.DISCONNECTED
                    return
                }
                val errDetail = t.localizedMessage ?: "Koneksi WebSocket terputus"
                val codeInfo = response?.code?.let { " [HTTP $it]" } ?: ""
                _status.value = WebSocketStatus.ERROR
                _errorMessage.value = errDetail
                Log.w(TAG, "WS failure$codeInfo: $errDetail", t)
                appendLog("Gagal$codeInfo: $errDetail • retry 5 dtk", isError = true)
                scheduleReconnect(delayMsOverride = LIVE_AUTO_RETRY_MS)
            }
        })
        webSocket = socketRef
    }

    private fun scheduleReconnect(delayMsOverride: Long? = null) {
        if (isManualDisconnect || activeWsUrl.isBlank()) return
        if (reconnectJob?.isActive == true) return
        val delayMs = delayMsOverride ?: LIVE_AUTO_RETRY_MS
        reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(999)
        reconnectJob = scope.launch {
            if (_status.value != WebSocketStatus.ERROR) {
                _status.value = WebSocketStatus.CONNECTING
            }
            delay(delayMs)
            if (!isManualDisconnect && activeWsUrl.isNotBlank()) {
                _status.value = WebSocketStatus.CONNECTING
                Log.i(TAG, "Reconnecting WS attempt #$reconnectAttempt -> $activeWsUrl")
                appendLog("Auto-retry #$reconnectAttempt ke $activeWsUrl")
                openSocket(activeWsUrl)
            }
        }
    }

    private fun scheduleSubscribeRetry() {
        if (isManualDisconnect || pendingTikTokUsername.isBlank()) return
        if (retrySubscribeJob?.isActive == true) return
        retrySubscribeJob = scope.launch {
            delay(LIVE_AUTO_RETRY_MS)
            if (isManualDisconnect || pendingTikTokUsername.isBlank()) return@launch
            val currentSocket = webSocket
            if (currentSocket != null) {
                _status.value = WebSocketStatus.CONNECTING
                appendLog("Auto-retry subscribe @$pendingTikTokUsername (5 dtk)")
                sendConnectPayload(currentSocket)
            } else {
                scheduleReconnect(delayMsOverride = 0L)
            }
        }
    }

    fun disconnect() {
        isManualDisconnect = true
        reconnectJob?.cancel()
        reconnectJob = null
        retrySubscribeJob?.cancel()
        retrySubscribeJob = null
        reconnectAttempt = 0
        val existing = webSocket
        webSocket = null
        try {
            existing?.close(1000, "Client disconnected")
        } catch (_: Exception) {
        }
        _status.value = WebSocketStatus.DISCONNECTED
        _connectedUsername.value = ""
        appendLog("Koneksi WS diputus oleh pengguna")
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
        } catch (e: Exception) {
            // Catat payload non-JSON / gagal parse singkat agar mudah didiagnosa
            _lastEventLabel.value = "raw"
            Log.d(TAG, "WS non-JSON frame: ${trimmed.take(120)}")
            if (!trimmed.equals("ping", ignoreCase = true) && !trimmed.equals("pong", ignoreCase = true)) {
                appendLog("Raw/gagal parse: ${trimmed.take(80)}", isError = true)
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
            root.optJSONObject("user"),
            root.optJSONObject("author"),
            root.optJSONObject("sender"),
            root.optJSONObject("member"),
            root.optJSONObject("userInfo"),
            root.optJSONObject("user_info")
        ).distinct()

        val rawUniqueId = optFirstNonPlaceholder(
            objs = searchObjs,
            keys = listOf("uniqueId", "unique_id", "username", "handle")
        ).ifBlank {
            optFirstNonPlaceholder(
                objs = nestedUserObjs,
                keys = listOf("uniqueId", "unique_id", "username", "handle")
            )
        }

        // Prioritas nama asli: nickname -> uniqueId -> username -> user.nickname -> user.uniqueId -> "Penonton"
        val rawUser = optFirstNonPlaceholder(
            objs = searchObjs,
            keys = listOf("nickname", "displayName", "display_name")
        )
            .ifBlank { optFirstNonPlaceholder(searchObjs, listOf("uniqueId", "unique_id")) }
            .ifBlank { optFirstNonPlaceholder(searchObjs, listOf("username", "handle", "user")) }
            .ifBlank { optFirstNonPlaceholder(nestedUserObjs, listOf("nickname", "displayName", "display_name")) }
            .ifBlank { optFirstNonPlaceholder(nestedUserObjs, listOf("uniqueId", "unique_id", "username", "handle")) }
            .ifBlank { rawUniqueId }
            .ifBlank { "Penonton" }

        val user = rawUser
        val uniqueId = rawUniqueId.ifBlank { user }

        fun extractProfileUrl(obj: JSONObject?): String {
            if (obj == null) return ""
            val direct = optFirstString(
                objs = listOf(obj),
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
            if (direct.isNotBlank()) return direct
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
                val picObj = obj.optJSONObject(picKey) ?: continue
                val urls = picObj.optJSONArray("urlList")
                    ?: picObj.optJSONArray("url_list")
                    ?: picObj.optJSONArray("urls")
                    ?: continue
                val first = cleanRawString(urls.opt(0))
                if (first.isNotBlank()) return first
            }
            return ""
        }

        // Prioritas foto profil: profilePictureUrl -> avatarUrl -> user.profilePictureUrl
        val avatar = searchObjs.firstNotNullOfOrNull { extractProfileUrl(it).takeIf(String::isNotBlank) }
            ?: nestedUserObjs.firstNotNullOfOrNull { extractProfileUrl(it).takeIf(String::isNotBlank) }
            ?: ""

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
                val commentText = optFirstString(
                    objs = searchObjs + listOfNotNull(nestedMsgObj),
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
                    val newCount = _parsedEventCount.updateAndGet { it + 1 }
                    _lastEventLabel.value = "chat"
                    appendLog("Komen #$newCount @$user: ${commentText.take(40)}")
                } else {
                    _lastEventLabel.value = "chat(kosong)"
                    appendLog("Chat kosong [$event]: ${root.toString().take(80)}", isError = true)
                }
            }

            event == "gift" || event == "gift_received" || event == "webcast_gift_message" -> {
                val giftName = optFirstString(
                    objs = listOf(giftDetails, payload, innerData, root),
                    keys = listOf("giftName", "gift_name", "name", "describe")
                ).ifBlank { "Rose" }
                val coinValue = optFirstInt(
                    objs = listOf(payload, giftDetails, innerData, root),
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
                val memberCount = optFirstInt(searchObjs, listOf("memberCount", "viewerCount"), -1)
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
                    keys = listOf("viewerCount", "viewer_count", "count", "viewers"),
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
                _errorMessage.value = msg
                _lastEventLabel.value = "error"
                _status.value = WebSocketStatus.ERROR
                Log.w(TAG, "WS bridge error event: $msg")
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
                if (_status.value != WebSocketStatus.CONNECTED) {
                    _status.value = WebSocketStatus.CONNECTED
                }
                val summary = buildString {
                    append("Server [$event]")
                    if (roomId.isNotBlank()) append(" roomId=$roomId")
                    if (statusMsg.isNotBlank()) append(": $statusMsg")
                }
                _lastEventLabel.value = event.take(12)
                appendLog(summary)
                if (statusMsg.contains("offline", ignoreCase = true) && !isManualDisconnect) {
                    _status.value = WebSocketStatus.ERROR
                    _errorMessage.value = statusMsg
                    scheduleSubscribeRetry()
                }
            }

            event == "disconnected" || event == "disconnect" -> {
                val reason = optFirstString(searchObjs, listOf("message", "reason", "msg"))
                    .ifBlank { "TikTok bridge terputus" }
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
                }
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
        val uniqueId = viewerName.lowercase().replace(" ", ".")
        val joinEvent = TikTokJoinEvent(
            username = viewerName,
            uniqueId = uniqueId,
            avatarUrl = ""
        )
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
        private const val MAX_LOG_LINES = 10
        private const val LIVE_AUTO_RETRY_MS = 5000L
    }
}
