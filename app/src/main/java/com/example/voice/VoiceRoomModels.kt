package com.example.voice

enum class VoiceConnectionStatus {
    CLOSED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ERROR
}

data class VoiceSpeakerUiState(
    val peerId: String,
    val username: String,
    val mutedByHost: Boolean = false,
    val selfMuted: Boolean = false,
    val audioLevel: Float = 0f,
    val isSpeaking: Boolean = false
)

data class VoiceRoomUiState(
    val isRoomOpen: Boolean = false,
    val connectionStatus: VoiceConnectionStatus = VoiceConnectionStatus.CLOSED,
    val maxSpeakers: Int = DEFAULT_MAX_VOICE_SPEAKERS,
    val speakers: List<VoiceSpeakerUiState> = emptyList(),
    val activeSpeakerName: String? = null,
    val errorMessage: String? = null,
    val voiceWsUrl: String = DEFAULT_VOICE_WS_URL,
    val voiceWebUrl: String = DEFAULT_VOICE_WEB_URL
) {
    companion object {
        const val DEFAULT_MAX_VOICE_SPEAKERS = 5
        const val DEFAULT_VOICE_WS_URL = "wss://tiktok-ws-bridge-production.up.railway.app/voice-ws"
        const val DEFAULT_VOICE_WEB_URL = "https://tiktok-ws-bridge-production.up.railway.app/voice"
    }
}
