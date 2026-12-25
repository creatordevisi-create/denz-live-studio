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

data class LiveStudioUiState(
    val config: StreamConfig = StreamConfig(),
    val streamMode: StreamMode = StreamMode.CAMERA,
    val activeCameraEffect: CameraEffect = CameraEffect.NORMAL,
    val isCameraEffectsSheetOpen: Boolean = false,
    val comments: List<TikTokComment> = emptyList(),
    val activeGiftEvent: TikTokComment? = null,
    val activeJoinGreeting: String? = null,
    val activeJoinAvatarUrl: String? = null,
    val giftVideoMappings: List<GiftVideoMapping> = defaultGiftMappings(),
    val giftVideoQueue: List<QueuedGiftVideo> = emptyList(),
    val currentGiftVideo: QueuedGiftVideo? = null,
    val isTtsGreetingEnabled: Boolean = true,
    val isGiftMappingSheetOpen: Boolean = false,
    val streamState: StreamConnectionState = StreamConnectionState.OFFLINE,
    val wsStatus: WebSocketStatus = WebSocketStatus.DISCONNECTED,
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
    val isCleanScreenMode: Boolean = false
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
