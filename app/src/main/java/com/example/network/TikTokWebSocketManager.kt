package com.example.network

import com.example.model.TikTokComment
import com.example.model.TikTokFollowEvent
import com.example.model.TikTokJoinEvent
import com.example.model.TikTokLikeEvent
import com.example.model.WebSocketStatus
import com.example.stream.StreamStateBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class TikTokWebSocketManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var hasInitializedClient = false
    private val client: OkHttpClient by lazy {
        hasInitializedClient = true
        OkHttpClient.Builder()
            .pingInterval(20, TimeUnit.SECONDS)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()
    }

    private var webSocket: WebSocket? = null

    private val _comments = MutableStateFlow<List<TikTokComment>>(emptyList())
    val comments: StateFlow<List<TikTokComment>> = _comments.asStateFlow()

    private val _chatEvents = MutableSharedFlow<TikTokComment>(extraBufferCapacity = 32)
    val chatEvents: SharedFlow<TikTokComment> = _chatEvents.asSharedFlow()

    private val _giftEvents = MutableSharedFlow<TikTokComment>(extraBufferCapacity = 16)
    val giftEvents: SharedFlow<TikTokComment> = _giftEvents.asSharedFlow()

    private val _joinEvents = MutableSharedFlow<TikTokJoinEvent>(extraBufferCapacity = 32)
    val joinEvents: SharedFlow<TikTokJoinEvent> = _joinEvents.asSharedFlow()

    private val _likeEvents = MutableSharedFlow<TikTokLikeEvent>(extraBufferCapacity = 32)
    val likeEvents: SharedFlow<TikTokLikeEvent> = _likeEvents.asSharedFlow()

    private val _followEvents = MutableSharedFlow<TikTokFollowEvent>(extraBufferCapacity = 32)
    val followEvents: SharedFlow<TikTokFollowEvent> = _followEvents.asSharedFlow()

    private val _status = MutableStateFlow(WebSocketStatus.DISCONNECTED)
    val status: StateFlow<WebSocketStatus> = _status.asStateFlow()

    private val _viewerCount = MutableStateFlow(0)
    val viewerCount: StateFlow<Int> = _viewerCount.asStateFlow()

    private val _likeCount = MutableStateFlow(0)
    val likeCount: StateFlow<Int> = _likeCount.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var simIndex = 0
    private var pendingTikTokUsername: String = ""

    fun connect(wsUrl: String, tiktokUsername: String = "") {
        val trimmedUrl = wsUrl.trim()
        if (trimmedUrl.isBlank() || (!trimmedUrl.startsWith("ws://") && !trimmedUrl.startsWith("wss://"))) {
            _status.value = WebSocketStatus.ERROR
            _errorMessage.value = "URL WebSocket harus diawali ws:// atau wss://"
            return
        }

        disconnect()
        pendingTikTokUsername = tiktokUsername.trim().removePrefix("@")
        _status.value = WebSocketStatus.CONNECTING
        _errorMessage.value = null

        val request = Request.Builder()
            .url(trimmedUrl)
            .build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _status.value = WebSocketStatus.CONNECTED
                _errorMessage.value = null
                if (pendingTikTokUsername.isNotBlank()) {
                    val connectPayload = JSONObject().apply {
                        put("action", "connect")
                        put("event", "connect")
                        put("username", pendingTikTokUsername)
                    }.toString()
                    webSocket.send(connectPayload)
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingJson(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                _status.value = WebSocketStatus.DISCONNECTED
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _status.value = WebSocketStatus.DISCONNECTED
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _status.value = WebSocketStatus.ERROR
                _errorMessage.value = t.localizedMessage ?: "Koneksi WebSocket terputus"
            }
        })
    }

    fun disconnect() {
        webSocket?.close(1000, "Client disconnected")
        webSocket = null
        _status.value = WebSocketStatus.DISCONNECTED
    }

    internal fun handleIncomingJson(rawJson: String) {
        try {
            val root = JSONObject(rawJson)
            val event = root.optString("event", "")
                .ifBlank { root.optString("type", "") }
                .lowercase()
            val payload = root.optJSONObject("data") ?: root
            val userObj = payload.optJSONObject("user")
                ?: payload.optJSONObject("author")
                ?: payload.optJSONObject("sender")
                ?: root.optJSONObject("user")

            fun optNonObjectString(obj: JSONObject?, key: String): String {
                if (obj == null || !obj.has(key) || obj.isNull(key)) return ""
                val raw = obj.opt(key) ?: return ""
                return if (raw is JSONObject) "" else raw.toString().trim()
            }

            val rawUniqueId = optNonObjectString(userObj, "uniqueId")
                .ifBlank { optNonObjectString(payload, "uniqueId") }
                .ifBlank { optNonObjectString(root, "uniqueId") }
            val rawUser = optNonObjectString(userObj, "nickname")
                .ifBlank { optNonObjectString(userObj, "username") }
                .ifBlank { optNonObjectString(payload, "user") }
                .ifBlank { optNonObjectString(payload, "username") }
                .ifBlank { optNonObjectString(payload, "nickname") }
                .ifBlank { optNonObjectString(root, "user") }
                .ifBlank { optNonObjectString(root, "username") }
                .ifBlank { optNonObjectString(root, "nickname") }
                .ifBlank { rawUniqueId }
                .ifBlank { "Penonton" }
            val user = rawUser
            val uniqueId = rawUniqueId.ifBlank { user }
            val avatar = optNonObjectString(userObj, "avatar")
                .ifBlank { optNonObjectString(userObj, "profilePictureUrl") }
                .ifBlank { optNonObjectString(payload, "avatar") }
                .ifBlank { optNonObjectString(payload, "profilePictureUrl") }
                .ifBlank { buildAvatarUrl(uniqueId) }

            when (event) {
                "chat", "comment" -> {
                    val commentText = optNonObjectString(payload, "comment").ifBlank {
                        optNonObjectString(payload, "message")
                    }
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
                    }
                }

                "gift" -> {
                    val giftName = optNonObjectString(payload, "giftName").ifBlank {
                        optNonObjectString(payload, "name")
                    }.ifBlank { "Rose" }
                    val coinValue = when {
                        payload.has("diamondCount") -> payload.optInt("diamondCount", 0)
                        payload.has("diamond_count") -> payload.optInt("diamond_count", 0)
                        payload.has("coinCount") -> payload.optInt("coinCount", 0)
                        payload.has("coins") -> payload.optInt("coins", 0)
                        payload.has("coin") -> payload.optInt("coin", 0)
                        payload.has("diamonds") -> payload.optInt("diamonds", 0)
                        payload.has("price") -> payload.optInt("price", 0)
                        else -> 0
                    }.coerceAtLeast(0)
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
                }

                "join", "member" -> {
                    val joinEvent = TikTokJoinEvent(
                        username = user,
                        uniqueId = uniqueId,
                        avatarUrl = avatar
                    )
                    StreamStateBridge.emitJoin(joinEvent)
                    _joinEvents.tryEmit(joinEvent)
                    if (_viewerCount.value == 0) {
                        _viewerCount.value = 1
                    } else {
                        _viewerCount.update { it + 1 }
                    }
                }

                "like" -> {
                    val count = when {
                        payload.has("count") -> payload.optInt("count", 1)
                        payload.has("likeCount") -> payload.optInt("likeCount", 1)
                        payload.has("likes") -> payload.optInt("likes", 1)
                        else -> 1
                    }.coerceAtLeast(1)
                    val total = payload.optInt("totalLikeCount", -1)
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
                }

                "follow" -> {
                    val followEvent = TikTokFollowEvent(
                        username = user,
                        avatarUrl = avatar,
                        uniqueId = uniqueId
                    )
                    _followEvents.tryEmit(followEvent)
                }

                "roomuser", "room_user", "viewer", "viewers", "room" -> {
                    val count = when {
                        payload.has("viewerCount") -> payload.optInt("viewerCount", -1)
                        payload.has("count") -> payload.optInt("count", -1)
                        payload.has("viewers") -> payload.optInt("viewers", -1)
                        else -> -1
                    }
                    if (count >= 0) {
                        _viewerCount.value = count
                    }
                }
            }
        } catch (_: Exception) {
            // Abaikan payload non-JSON (misal heartbeat/echo plain text)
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
        private const val MAX_COMMENTS = 20
    }
}
