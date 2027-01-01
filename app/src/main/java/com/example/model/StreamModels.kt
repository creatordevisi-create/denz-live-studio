package com.example.model

import java.util.UUID

data class TikTokComment(
    val id: String = UUID.randomUUID().toString(),
    val username: String,
    val avatarUrl: String,
    val comment: String,
    val isGift: Boolean = false,
    val isJoin: Boolean = false,
    val giftName: String? = null,
    val coinValue: Int = 0,
    val repeatCount: Int = 1,
    val timestamp: Long = System.currentTimeMillis(),
    val uniqueId: String = ""
)

data class StreamConfig(
    val rtmpUrl: String = "rtmp://push.tiktokv.com/live/",
    val streamKey: String = "",
    val wsUrl: String = "wss://tiktok-ws-bridge-production.up.railway.app",
    val tiktokUsername: String = "deni.ginanjar",
    val overlayText: String = "DenzLiveStudio • LIVE",
    val isTextOverlayEnabled: Boolean = false,
    val isGiftOverlayEnabled: Boolean = true,
    val isFloatingInteractionEnabled: Boolean = true,
    val isLive: Boolean = false,
    val isFrontCamera: Boolean = true
) {
    fun buildFullRtmpUrl(): String {
        val base = rtmpUrl.trim().trimEnd('/')
        val key = streamKey.trim().trimStart('/')
        return if (key.isBlank()) base else "$base/$key"
    }
}

enum class StreamMode {
    WEB_GAME,
    CAMERA,
    GAME_SCREEN
}

enum class ShareScreenOrientation(val resolutionLabel: String, val isLandscape: Boolean) {
    PORTRAIT("1080x1920", false),
    LANDSCAPE("1920x1080", true)
}

enum class StreamConnectionState {
    OFFLINE,
    CONNECTING,
    LIVE,
    ERROR
}

enum class WebSocketStatus {
    DISCONNECTED,
    CONNECTING,
    RECONNECTING,
    CONNECTED,
    ERROR
}

enum class WsErrorKind {
    NONE,
    DNS_RESOLVE,
    TLS_CONNECT,
    TIMEOUT,
    BACKGROUND_DISCONNECT,
    NETWORK_LOST,
    SERVER_CLOSED,
    INVALID_URL,
    UNKNOWN
}

data class WsConnectionHealth(
    val status: WebSocketStatus = WebSocketStatus.DISCONNECTED,
    val latencyMs: Int? = null,
    val reconnectAttempt: Int = 0,
    val nextRetryDelaySec: Int = 0,
    val errorKind: WsErrorKind = WsErrorKind.NONE,
    val shortReason: String = "",
    val isNetworkAvailable: Boolean = true,
    val disconnectedSinceMs: Long = 0L,
    val bufferedEventCount: Int = 0,
    val lastHeartbeatMs: Long = 0L
)

enum class LiveSettingField {
    RTMP_URL,
    STREAM_KEY,
    TIKTOK_USERNAME,
    WS_URL,
    OVERLAY_TEXT
}

data class WsLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val time: String,
    val message: String,
    val isError: Boolean = false
)

data class EventDropLog(
    val id: String = UUID.randomUUID().toString(),
    val time: String,
    val eventType: String,
    val reason: String,
    val detail: String = "",
    val isFallback: Boolean = false
)

data class EventTelemetryState(
    val joinCount: Int = 0,
    val chatCount: Int = 0,
    val giftCount: Int = 0,
    val gifCount: Int = 0,
    val ctaCount: Int = 0,
    val ttsEnqueuedCount: Int = 0,
    val ttsDroppedCount: Int = 0,
    val llmFallbackCount: Int = 0,
    val isBoundToForegroundService: Boolean = false,
    val activeListenerOwner: String = "Standby",
    val isRoomConnected: Boolean = false,
    val isWaitingForRoomEvents: Boolean = false,
    val recentDropLogs: List<EventDropLog> = emptyList()
) {
    fun withEventCounted(eventType: String): EventTelemetryState = when (eventType) {
        "join" -> copy(joinCount = joinCount + 1)
        "chat" -> copy(chatCount = chatCount + 1)
        "gif" -> copy(giftCount = giftCount + 1, gifCount = gifCount + 1)
        "gift" -> copy(giftCount = giftCount + 1)
        "cta" -> copy(ctaCount = ctaCount + 1)
        else -> this
    }

    fun withEnqueued(
        time: String,
        eventType: String,
        usedFallback: Boolean = false,
        fallbackReason: String? = null,
        detail: String = ""
    ): EventTelemetryState {
        val nextLogs = if (usedFallback && !fallbackReason.isNullOrBlank()) {
            (recentDropLogs + EventDropLog(
                time = time,
                eventType = eventType,
                reason = fallbackReason,
                detail = detail,
                isFallback = true
            )).takeLast(MAX_DROP_LOGS)
        } else {
            recentDropLogs
        }
        return copy(
            ttsEnqueuedCount = ttsEnqueuedCount + 1,
            llmFallbackCount = if (usedFallback) llmFallbackCount + 1 else llmFallbackCount,
            recentDropLogs = nextLogs
        )
    }

    fun withDropped(
        time: String,
        eventType: String,
        reason: String,
        detail: String = ""
    ): EventTelemetryState = copy(
        ttsDroppedCount = ttsDroppedCount + 1,
        recentDropLogs = (recentDropLogs + EventDropLog(
            time = time,
            eventType = eventType,
            reason = reason,
            detail = detail,
            isFallback = false
        )).takeLast(MAX_DROP_LOGS)
    )

    companion object {
        const val MAX_DROP_LOGS = 12
    }
}

data class TikTokJoinEvent(
    val id: String = UUID.randomUUID().toString(),
    val username: String,
    val timestamp: Long = System.currentTimeMillis(),
    val uniqueId: String = "",
    val avatarUrl: String = ""
)

data class TikTokLikeEvent(
    val id: String = UUID.randomUUID().toString(),
    val username: String,
    val count: Int = 1,
    val avatarUrl: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val uniqueId: String = ""
)

data class TikTokFollowEvent(
    val id: String = UUID.randomUUID().toString(),
    val username: String,
    val avatarUrl: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val uniqueId: String = ""
)

data class GiftVideoMapping(
    val giftName: String,
    val videoUri: String? = null,
    val videoLabel: String = "Default Animasi Hantu Mawar"
)

data class QueuedGiftVideo(
    val id: String = UUID.randomUUID().toString(),
    val giftName: String,
    val username: String,
    val videoUri: String? = null
)

enum class CameraEffect {
    NORMAL,
    BEAUTY,
    HORROR_DARK,
    SEPIA,
    BLACK_WHITE,
    GLITCH_NOISE
}

data class SavedWebGame(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val isLandscape: Boolean = false
)

enum class WebGameOrientation {
    PORTRAIT,
    LANDSCAPE
}

data class WebGameEventStats(
    val totalBridged: Int = 0,
    val joinCount: Int = 0,
    val chatCount: Int = 0,
    val giftCount: Int = 0,
    val likeCount: Int = 0,
    val followCount: Int = 0
)

data class WebGameState(
    val activeGameId: String = "",
    val activeGameCategory: String = "",
    val activeGameIsCustom: Boolean = false,
    val activeUrl: String? = null,
    val activeTitle: String = "",
    val isBridgeTesterActive: Boolean = false,
    val isPageLoading: Boolean = false,
    val loadProgress: Int = 0,
    val pageError: String? = null,
    val savedGames: List<SavedWebGame> = emptyList(),
    val moduleUrlOverrides: Map<String, String> = emptyMap(),
    val pendingModuleSetupId: String? = null,
    val lastSwitchCount: Int = 0,
    val orientation: WebGameOrientation = WebGameOrientation.PORTRAIT,
    val useDesktopUserAgent: Boolean = false,
    val isWebAudioMuted: Boolean = false,
    val showCommentsHud: Boolean = true,
    val isUrlDialogOpen: Boolean = false,
    val isBridgeGuideOpen: Boolean = false,
    val isTestPanelOpen: Boolean = false,
    val bridgeStats: WebGameEventStats = WebGameEventStats(),
    val reloadSignal: Long = 0L
)

data class LiveStudioUiState(
    val config: StreamConfig = StreamConfig(),
    val streamMode: StreamMode = StreamMode.WEB_GAME,
    val activeCameraEffect: CameraEffect = CameraEffect.NORMAL,
    val isCameraEffectsSheetOpen: Boolean = false,
    val comments: List<TikTokComment> = emptyList(),
    val activeGiftEvent: TikTokComment? = null,
    val activeGiftDisplay: com.example.overlay.ActiveGiftDisplay? = null,
    val activeJoinGreeting: String? = null,
    val activeJoinAvatarUrl: String? = null,
    val giftVideoMappings: List<GiftVideoMapping> = defaultGiftMappings(),
    val giftVideoQueue: List<QueuedGiftVideo> = emptyList(),
    val currentGiftVideo: QueuedGiftVideo? = null,
    val isTtsGreetingEnabled: Boolean = true,
    val isTtsGiftEnabled: Boolean = true,
    val isTtsReadCommentEnabled: Boolean = true,
    val isTtsChatReplyEnabled: Boolean = true,
    val isTtsCtaEnabled: Boolean = true,
    val isTtsReady: Boolean = false,
    val activeVoiceLabel: String = "Aktif • TTS Bawaan HP",
    val isGiftMappingSheetOpen: Boolean = false,
    val streamState: StreamConnectionState = StreamConnectionState.OFFLINE,
    val wsStatus: WebSocketStatus = WebSocketStatus.DISCONNECTED,
    val wsHealth: WsConnectionHealth = WsConnectionHealth(),
    val wsConnectedUsername: String = "",
    val wsLogs: List<WsLogEntry> = emptyList(),
    val wsRawMessageCount: Int = 0,
    val wsParsedEventCount: Int = 0,
    val wsChatMessageCount: Int = 0,
    val wsLastEventLabel: String = "",
    val hostAvatarUrl: String = "",
    val viewerCount: Int = 0,
    val likeCount: Int = 0,
    val liveElapsedSeconds: Long = 0L,
    val bitrateKbps: Int = 0,
    val resolutionLabel: String = "1080x1920",
    val shareScreenOrientation: ShareScreenOrientation = ShareScreenOrientation.LANDSCAPE,
    val statusMessage: String? = null,
    val isSettingsSheetOpen: Boolean = false,
    val isCleanScreenMode: Boolean = false,
    val webGame: WebGameState = WebGameState(),
    val apkLauncher: com.example.apkgames.ApkLauncherState = com.example.apkgames.ApkLauncherState(),
    val eventTelemetry: EventTelemetryState = EventTelemetryState()
)

fun defaultGiftMappings(): List<GiftVideoMapping> = listOf(
    GiftVideoMapping(
        giftName = "Rose",
        videoUri = null,
        videoLabel = "Default Video Hantu Mawar"
    ),
    GiftVideoMapping(
        giftName = "TikTok Universe",
        videoUri = null,
        videoLabel = "Belum ada file video"
    ),
    GiftVideoMapping(
        giftName = "Galaxy",
        videoUri = null,
        videoLabel = "Belum ada file video"
    )
)
