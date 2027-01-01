package com.example.stream

import com.example.model.QueuedGiftVideo
import com.example.model.StreamConnectionState
import com.example.model.TikTokComment
import com.example.model.TikTokJoinEvent
import com.example.model.TikTokLikeEvent
import com.example.model.WsConnectionHealth
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared reactive bridge synchronizing WebSocket events, screen capture state,
 * and floating overlay controls between ViewModel and background services.
 */
object StreamStateBridge {

    private val _comments = MutableStateFlow<List<TikTokComment>>(emptyList())
    val comments: StateFlow<List<TikTokComment>> = _comments.asStateFlow()

    private val _giftEvents = MutableSharedFlow<TikTokComment>(extraBufferCapacity = 16)
    val giftEvents: SharedFlow<TikTokComment> = _giftEvents.asSharedFlow()

    private val _queuedGiftVideoEvents = MutableSharedFlow<QueuedGiftVideo>(extraBufferCapacity = 16)
    val queuedGiftVideoEvents: SharedFlow<QueuedGiftVideo> = _queuedGiftVideoEvents.asSharedFlow()

    private val _likeEvents = MutableSharedFlow<TikTokLikeEvent>(extraBufferCapacity = 32)
    val likeEvents: SharedFlow<TikTokLikeEvent> = _likeEvents.asSharedFlow()

    private val _joinEvents = MutableSharedFlow<TikTokJoinEvent>(extraBufferCapacity = 32)
    val joinEvents: SharedFlow<TikTokJoinEvent> = _joinEvents.asSharedFlow()

    private val _screenStreamState = MutableStateFlow(StreamConnectionState.OFFLINE)
    val screenStreamState: StateFlow<StreamConnectionState> = _screenStreamState.asStateFlow()

    private val _screenBitrateKbps = MutableStateFlow(0)
    val screenBitrateKbps: StateFlow<Int> = _screenBitrateKbps.asStateFlow()

    private val _screenResolution = MutableStateFlow("1080x1920")
    val screenResolution: StateFlow<String> = _screenResolution.asStateFlow()

    private val _screenStatusMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val screenStatusMessage: SharedFlow<String> = _screenStatusMessage.asSharedFlow()

    private val _stopGameLiveSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val stopGameLiveSignal: SharedFlow<Unit> = _stopGameLiveSignal.asSharedFlow()

    private val _isFloatingInteractionEnabled = MutableStateFlow(true)
    val isFloatingInteractionEnabled: StateFlow<Boolean> = _isFloatingInteractionEnabled.asStateFlow()

    private val _wsHealth = MutableStateFlow(WsConnectionHealth())
    val wsHealth: StateFlow<WsConnectionHealth> = _wsHealth.asStateFlow()

    private val _wsReconnectSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val wsReconnectSignal: SharedFlow<Unit> = _wsReconnectSignal.asSharedFlow()

    fun updateComments(items: List<TikTokComment>) {
        _comments.value = items
    }

    fun emitGift(gift: TikTokComment) {
        _giftEvents.tryEmit(gift)
    }

    fun emitQueuedGiftVideo(video: QueuedGiftVideo) {
        _queuedGiftVideoEvents.tryEmit(video)
    }

    fun emitLike(like: TikTokLikeEvent) {
        _likeEvents.tryEmit(like)
    }

    fun emitJoin(join: TikTokJoinEvent) {
        _joinEvents.tryEmit(join)
    }

    fun updateScreenStreamState(state: StreamConnectionState) {
        _screenStreamState.value = state
    }

    fun updateScreenBitrate(kbps: Int) {
        _screenBitrateKbps.value = kbps
    }

    fun updateScreenResolution(label: String) {
        _screenResolution.value = label
    }

    fun emitScreenStatus(message: String) {
        _screenStatusMessage.tryEmit(message)
    }

    fun requestStopGameLive() {
        _stopGameLiveSignal.tryEmit(Unit)
    }

    fun updateFloatingInteractionEnabled(enabled: Boolean) {
        _isFloatingInteractionEnabled.value = enabled
    }

    fun updateWsHealth(health: WsConnectionHealth) {
        _wsHealth.value = health
    }

    fun requestWsReconnect() {
        _wsReconnectSignal.tryEmit(Unit)
    }
}
