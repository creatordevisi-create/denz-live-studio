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
    val voiceWebUrl: String = ""
) {
    companion object {
        const val DEFAULT_MAX_VOICE_SPEAKERS = 5
    }
}
