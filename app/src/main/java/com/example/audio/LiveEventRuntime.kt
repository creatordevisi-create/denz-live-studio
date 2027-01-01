package com.example.audio

import android.content.Context
import com.example.model.EventTelemetryState
import com.example.model.WebSocketStatus
import com.example.network.TikTokWebSocketManager
import com.example.webgame.WebGameBridge
import com.example.webgame.WebGamePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Process-scoped shared runtime owning the single [TikTokWebSocketManager], [NeuralTtsEngine],
 * and [IndonesianTtsManager] instances so live events keep feeding the priority TTS queue
 * even when the host leaves DenzLiveStudio to play a full-screen external APK game.
 *
 * Strictly enforces a single active collector owner ([CollectorOwner.SERVICE] takes priority
 * over [CollectorOwner.VIEWMODEL]) to prevent duplicate listeners and double TTS playback.
 */
class LiveEventRuntime private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val webGamePrefs = WebGamePreferences(appContext)

    val webSocketManager = TikTokWebSocketManager()
    val neuralTtsEngine = NeuralTtsEngine(appContext)
    val indonesianTtsManager = IndonesianTtsManager(appContext, neuralTtsEngine)

    private val _telemetry = MutableStateFlow(EventTelemetryState())
    val telemetry: StateFlow<EventTelemetryState> = _telemetry.asStateFlow()

    @Volatile
    private var isTtsGreetingEnabled: Boolean = webGamePrefs.isTtsGreetingEnabled()

    @Volatile
    private var isTtsGiftEnabled: Boolean = webGamePrefs.isTtsGiftEnabled()

    @Volatile
    private var isTtsChatReplyEnabled: Boolean = webGamePrefs.isTtsChatReplyEnabled()

    @Volatile
    private var isTtsReadCommentEnabled: Boolean = webGamePrefs.isTtsReadCommentEnabled()

    @Volatile
    private var isTtsCtaEnabled: Boolean = webGamePrefs.isTtsCtaEnabled()

    @Volatile
    private var eventsSinceLastCta: Int = 0

    @Volatile
    private var activeGameContext: String? = null

    @Volatile
    private var aiChatReplyProvider: (suspend (username: String, comment: String, activeGameName: String) -> String?)? = null

    private val collectorLock = Any()
    private var activeOwner: CollectorOwner = CollectorOwner.NONE
    private var activeCollectorJob: Job? = null
    private var viewModelFallbackScope: CoroutineScope? = null
    private var waitingRoomJob: Job? = null

    @Volatile
    private var wsConnectedAtMs: Long = 0L

    @Volatile
    private var eventsSinceConnectCount: Int = 0

    private val timeLock = Any()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    init {
        webSocketManager.attachNetworkMonitor(appContext)
    }

    fun updateTtsToggles(
        greetingEnabled: Boolean = isTtsGreetingEnabled,
        giftEnabled: Boolean = isTtsGiftEnabled,
        readCommentEnabled: Boolean = isTtsReadCommentEnabled,
        chatReplyEnabled: Boolean = isTtsChatReplyEnabled,
        ctaEnabled: Boolean = isTtsCtaEnabled
    ) {
        isTtsGreetingEnabled = greetingEnabled
        isTtsGiftEnabled = giftEnabled
        isTtsReadCommentEnabled = readCommentEnabled
        isTtsChatReplyEnabled = chatReplyEnabled
        isTtsCtaEnabled = ctaEnabled
    }

    fun triggerManualCtaTest() {
        val result = indonesianTtsManager.speakCtaWithResult(
            activeGameName = activeGameContext,
            eventsSinceLastCta = eventsSinceLastCta,
            forceManual = true
        )
        if (result is TtsDispatchResult.Enqueued) {
            eventsSinceLastCta = 0
            recordEvent(IndonesianTtsManager.KIND_CTA)
        }
        applyDispatchResult(result, "manual_cta")
    }

    fun updateActiveGameContext(gameName: String?) {
        activeGameContext = gameName?.trim()?.takeIf { it.isNotBlank() }
    }

    /**
     * Optional AI/LLM chat reply generator hook. When null, throws, returns blank, or times out,
     * [IndonesianTtsManager.speakChatReplyWithFallback] automatically reads the comment aloud.
     */
    fun setAiChatReplyProvider(
        provider: (suspend (username: String, comment: String, activeGameName: String) -> String?)?
    ) {
        aiChatReplyProvider = provider
    }

    fun resetTelemetry() {
        _telemetry.update { current ->
            EventTelemetryState(
                isBoundToForegroundService = current.isBoundToForegroundService,
                activeListenerOwner = current.activeListenerOwner,
                isRoomConnected = current.isRoomConnected
            )
        }
    }

    /**
     * Binds WebSocket event-to-TTS collectors directly to the Foreground Service scope.
     * Always supersedes any ViewModel-scoped fallback collector so events fire exactly once.
     */
    fun attachServiceCollectors(serviceScope: CoroutineScope) {
        synchronized(collectorLock) {
            if (activeOwner == CollectorOwner.SERVICE && activeCollectorJob?.isActive == true) {
                return
            }
            activeCollectorJob?.cancel()
            activeOwner = CollectorOwner.SERVICE
            _telemetry.update {
                it.copy(
                    isBoundToForegroundService = true,
                    activeListenerOwner = OWNER_SERVICE
                )
            }
            activeCollectorJob = launchCollectorTree(serviceScope)
        }
    }

    /**
     * Detaches the Foreground Service collectors when the service stops.
     * If the Studio ViewModel is still alive, falls back to its scope cleanly.
     */
    fun detachServiceCollectors() {
        synchronized(collectorLock) {
            if (activeOwner != CollectorOwner.SERVICE) return
            activeCollectorJob?.cancel()
            activeCollectorJob = null
            activeOwner = CollectorOwner.NONE
            val fallback = viewModelFallbackScope
            if (fallback != null && fallback.isActive) {
                activeOwner = CollectorOwner.VIEWMODEL
                _telemetry.update {
                    it.copy(
                        isBoundToForegroundService = false,
                        activeListenerOwner = OWNER_VIEWMODEL
                    )
                }
                activeCollectorJob = launchCollectorTree(fallback)
            } else {
                _telemetry.update {
                    it.copy(
                        isBoundToForegroundService = false,
                        activeListenerOwner = OWNER_STANDBY
                    )
                }
            }
        }
    }

    /**
     * Registers the ViewModel scope as fallback collector when the Foreground Service is not active.
     */
    fun attachViewModelCollectors(vmScope: CoroutineScope) {
        synchronized(collectorLock) {
            viewModelFallbackScope = vmScope
            if (activeOwner == CollectorOwner.SERVICE && activeCollectorJob?.isActive == true) {
                return
            }
            if (activeOwner == CollectorOwner.VIEWMODEL && activeCollectorJob?.isActive == true) {
                return
            }
            activeCollectorJob?.cancel()
            activeOwner = CollectorOwner.VIEWMODEL
            _telemetry.update {
                it.copy(
                    isBoundToForegroundService = false,
                    activeListenerOwner = OWNER_VIEWMODEL
                )
            }
            activeCollectorJob = launchCollectorTree(vmScope)
        }
    }

    fun onViewModelCleared() {
        synchronized(collectorLock) {
            viewModelFallbackScope = null
            if (activeOwner == CollectorOwner.VIEWMODEL) {
                activeCollectorJob?.cancel()
                activeCollectorJob = null
                activeOwner = CollectorOwner.NONE
                _telemetry.update {
                    it.copy(
                        isBoundToForegroundService = false,
                        activeListenerOwner = OWNER_STANDBY
                    )
                }
            }
        }
        // Never kill TTS or WebSocket while BackgroundTtsBridgeService is actively running!
        if (!BackgroundTtsBridgeService.isRunning.value) {
            indonesianTtsManager.clearQueue()
            webSocketManager.setAppInBackground(true)
        }
    }

    private fun launchCollectorTree(scope: CoroutineScope): Job =
        scope.launch(Dispatchers.Default) {
            // Room readiness & 30s zero-event watchdog
            launch {
                combine(
                    webSocketManager.status,
                    webSocketManager.connectedUsername
                ) { wsStatus, connectedUser ->
                    wsStatus to connectedUser
                }.collect { (wsStatus, connectedUser) ->
                    val isWsConnected = wsStatus == WebSocketStatus.CONNECTED
                    val isReady = isWsConnected && connectedUser.isNotBlank()
                    _telemetry.update { it.copy(isRoomConnected = isReady) }

                    if (isWsConnected) {
                        if (wsConnectedAtMs == 0L) {
                            wsConnectedAtMs = System.currentTimeMillis()
                            eventsSinceConnectCount = 0
                            waitingRoomJob?.cancel()
                            waitingRoomJob = launch {
                                delay(WAITING_ROOM_EVENTS_THRESHOLD_MS)
                                val waiting = shouldFlagWaitingForRoomEvents(
                                    isWsConnected = webSocketManager.status.value == WebSocketStatus.CONNECTED,
                                    wsConnectedAtMs = wsConnectedAtMs,
                                    eventsSinceConnect = eventsSinceConnectCount,
                                    nowMs = System.currentTimeMillis()
                                )
                                if (waiting) {
                                    _telemetry.update { it.copy(isWaitingForRoomEvents = true) }
                                }
                            }
                        }
                    } else {
                        wsConnectedAtMs = 0L
                        eventsSinceConnectCount = 0
                        waitingRoomJob?.cancel()
                        waitingRoomJob = null
                        _telemetry.update { it.copy(isWaitingForRoomEvents = false) }
                    }
                }
            }

            // Priority 1: Gift / GIF thank-you
            launch {
                webSocketManager.giftEvents.collect { gift ->
                    val giftName = gift.giftName ?: "Rose"
                    val isGif = WebGameBridge.isGifMediaName(giftName)
                    val kind = if (isGif) IndonesianTtsManager.KIND_GIF else IndonesianTtsManager.KIND_GIFT
                    recordEvent(kind)

                    val isSimulated = webSocketManager.isSimulatedEvent(gift.id)
                    if (!isSimulated && !isRoomReadyNow()) {
                        recordDrop(kind, IndonesianTtsManager.DROP_ROOM_NOT_CONNECTED, gift.username)
                        return@collect
                    }
                    if (!isTtsGiftEnabled) {
                        recordDrop(kind, IndonesianTtsManager.DROP_TOGGLE_OFF, gift.username)
                        return@collect
                    }

                    val result = indonesianTtsManager.speakGiftThankYouWithResult(
                        username = gift.username,
                        giftName = giftName,
                        isGif = isGif,
                        activeGameName = activeGameContext
                    )
                    applyDispatchResult(result, gift.username)
                }
            }

            // Priority 2: New viewer auto-greeting
            launch {
                webSocketManager.joinEvents.collect { joinEvent ->
                    val kind = IndonesianTtsManager.KIND_JOIN
                    recordEvent(kind)
                    eventsSinceLastCta += 1

                    val isSimulated = webSocketManager.isSimulatedEvent(joinEvent.id)
                    if (!isSimulated && !isRoomReadyNow()) {
                        recordDrop(kind, IndonesianTtsManager.DROP_ROOM_NOT_CONNECTED, joinEvent.username)
                        return@collect
                    }
                    if (!isTtsGreetingEnabled) {
                        recordDrop(kind, IndonesianTtsManager.DROP_TOGGLE_OFF, joinEvent.username)
                        return@collect
                    }

                    val result = indonesianTtsManager.speakGreetingWithResult(
                        username = joinEvent.username,
                        activeGameName = activeGameContext
                    )
                    applyDispatchResult(result, joinEvent.username)
                }
            }

            // Priority 3: Smart chat reply / read comment aloud
            launch {
                webSocketManager.chatEvents.collect { chatEvent ->
                    val kind = IndonesianTtsManager.KIND_CHAT
                    recordEvent(kind)
                    eventsSinceLastCta += 1

                    val isSimulated = webSocketManager.isSimulatedEvent(chatEvent.id)
                    if (!isSimulated && !isRoomReadyNow()) {
                        recordDrop(kind, IndonesianTtsManager.DROP_ROOM_NOT_CONNECTED, chatEvent.username)
                        return@collect
                    }
                    if (!isTtsChatReplyEnabled && !isTtsReadCommentEnabled) {
                        recordDrop(kind, IndonesianTtsManager.DROP_TOGGLE_OFF, chatEvent.username)
                        return@collect
                    }

                    val result = indonesianTtsManager.speakChatReplyWithFallback(
                        username = chatEvent.username,
                        comment = chatEvent.comment,
                        activeGameName = activeGameContext,
                        smartReplyEnabled = isTtsChatReplyEnabled,
                        readCommentEnabled = isTtsReadCommentEnabled,
                        aiReplyProvider = aiChatReplyProvider
                    )
                    applyDispatchResult(result, chatEvent.username)
                    maybeTriggerCta(forceCheck = false)
                }
            }

            // Priority 4 (Lowest): Periodic natural Tap-Screen & Follow CTA scheduler
            launch {
                while (true) {
                    delay(CTA_CHECK_INTERVAL_MS)
                    if (isRoomReadyNow() || BackgroundTtsBridgeService.isRunning.value) {
                        maybeTriggerCta(forceCheck = false)
                    }
                }
            }

            // Record dropped/malformed/duplicate WS payloads for diagnostics
            launch {
                webSocketManager.dropEvents.collect { drop ->
                    recordDrop(drop.eventType, drop.reason, drop.detail)
                }
            }
        }

    private fun maybeTriggerCta(forceCheck: Boolean) {
        if (!isTtsCtaEnabled) {
            if (forceCheck) {
                recordDrop(IndonesianTtsManager.KIND_CTA, IndonesianTtsManager.DROP_TOGGLE_OFF, "cta")
            }
            return
        }
        val result = indonesianTtsManager.speakCtaWithResult(
            activeGameName = activeGameContext,
            eventsSinceLastCta = eventsSinceLastCta,
            forceManual = false
        )
        when (result) {
            is TtsDispatchResult.Enqueued -> {
                eventsSinceLastCta = 0
                recordEvent(IndonesianTtsManager.KIND_CTA)
                applyDispatchResult(result, "cta")
            }
            is TtsDispatchResult.Dropped -> {
                if (result.reason == IndonesianTtsManager.DROP_CTA_PAUSED_GIFT) {
                    applyDispatchResult(result, "gift_aktif")
                }
            }
        }
    }

    private fun isRoomReadyNow(): Boolean {
        val status = webSocketManager.status.value
        val roomUser = webSocketManager.connectedUsername.value
        return status == WebSocketStatus.CONNECTED && roomUser.isNotBlank()
    }

    private fun recordEvent(kind: String) {
        if (kind != IndonesianTtsManager.KIND_CTA) {
            eventsSinceConnectCount += 1
            waitingRoomJob?.cancel()
            waitingRoomJob = null
            _telemetry.update {
                it.withEventCounted(kind).copy(isWaitingForRoomEvents = false)
            }
        } else {
            _telemetry.update { it.withEventCounted(kind) }
        }
    }

    fun recordOverlayDrop(kind: String, reason: String, detail: String = "") {
        recordDrop(kind, reason, detail)
    }

    private fun recordDrop(kind: String, reason: String, detail: String = "") {
        val now = currentTime()
        _telemetry.update { it.withDropped(time = now, eventType = kind, reason = reason, detail = detail) }
    }

    private fun applyDispatchResult(result: TtsDispatchResult, detail: String) {
        val now = currentTime()
        when (result) {
            is TtsDispatchResult.Enqueued -> {
                _telemetry.update {
                    it.withEnqueued(
                        time = now,
                        eventType = result.kind,
                        usedFallback = result.usedFallback,
                        fallbackReason = result.fallbackReason,
                        detail = detail
                    )
                }
            }
            is TtsDispatchResult.Dropped -> {
                _telemetry.update {
                    it.withDropped(
                        time = now,
                        eventType = result.kind,
                        reason = result.reason,
                        detail = detail
                    )
                }
            }
        }
    }

    private fun currentTime(): String = synchronized(timeLock) {
        timeFormat.format(Date())
    }

    private enum class CollectorOwner {
        NONE,
        VIEWMODEL,
        SERVICE
    }

    companion object {
        const val OWNER_SERVICE = "Foreground Service"
        const val OWNER_VIEWMODEL = "Studio"
        const val OWNER_STANDBY = "Standby"
        const val WAITING_ROOM_EVENTS_THRESHOLD_MS = 30_000L
        const val CTA_CHECK_INTERVAL_MS = 30_000L

        fun shouldFlagWaitingForRoomEvents(
            isWsConnected: Boolean,
            wsConnectedAtMs: Long,
            eventsSinceConnect: Int,
            nowMs: Long
        ): Boolean {
            if (!isWsConnected || wsConnectedAtMs <= 0L || eventsSinceConnect > 0) return false
            return (nowMs - wsConnectedAtMs) >= WAITING_ROOM_EVENTS_THRESHOLD_MS
        }

        @Volatile
        private var instance: LiveEventRuntime? = null

        fun get(context: Context): LiveEventRuntime {
            val existing = instance
            if (existing != null) return existing
            return synchronized(this) {
                instance ?: LiveEventRuntime(context.applicationContext).also { instance = it }
            }
        }
    }
}
