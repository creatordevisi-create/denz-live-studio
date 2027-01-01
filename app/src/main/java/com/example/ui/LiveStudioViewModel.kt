package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.apkgames.ApkGamePreferences
import com.example.apkgames.ApkLaunchResult
import com.example.apkgames.ApkLauncherState
import com.example.apkgames.InstalledGameApp
import com.example.apkgames.InstalledGamesManager
import com.example.audio.BackgroundTtsBridgeService
import com.example.audio.LiveEventRuntime
import com.example.audio.NeuralTtsStatus
import com.example.model.CameraEffect
import com.example.model.GiftVideoMapping
import com.example.model.LiveSettingField
import com.example.model.LiveStudioUiState
import com.example.model.QueuedGiftVideo
import com.example.model.SavedWebGame
import com.example.model.ShareScreenOrientation
import com.example.model.StreamConnectionState
import com.example.model.StreamMode
import com.example.model.TikTokComment
import com.example.model.TikTokLikeEvent
import com.example.model.WebGameOrientation
import com.example.model.WebSocketStatus
import com.example.network.TikTokWebSocketManager
import com.example.overlay.FloatingOverlayService
import com.example.overlay.GiftComboTracker
import com.example.overlay.JoinPillQueueGuard
import com.example.stream.LiveStreamManager
import com.example.stream.ScreenCaptureService
import com.example.stream.StreamForegroundService
import com.example.stream.StreamStateBridge
import com.example.voice.VoiceRoomManager
import com.example.voice.VoiceRoomUiState
import com.example.webgame.ActiveGameSnapshot
import com.example.webgame.WebGameBridge
import com.example.webgame.WebGamePreferences
import com.example.webgame.WebGameRegistry
import com.pedro.library.view.OpenGlView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

data class AudioMixerUiState(
    val bgmVolume: Float = 0.35f,
    val sfxVolume: Float = 0.65f,
    val ttsVolume: Float = 0.80f,
    val isMuted: Boolean = false
)

class LiveStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val eventRuntime = LiveEventRuntime.get(application.applicationContext)
    private val webSocketManager = eventRuntime.webSocketManager
    private val neuralTtsEngine = eventRuntime.neuralTtsEngine
    private val indonesianTtsManager = eventRuntime.indonesianTtsManager
    private val voiceRoomManager = VoiceRoomManager(application.applicationContext)
    private val webGamePrefs = WebGamePreferences(application.applicationContext)
    private val apkGamePrefs = ApkGamePreferences(application.applicationContext)
    private val installedGamesManager = InstalledGamesManager(application.applicationContext)

    private val _uiState = MutableStateFlow(LiveStudioUiState())
    val uiState: StateFlow<LiveStudioUiState> = _uiState.asStateFlow()

    private val _audioMixerState = MutableStateFlow(AudioMixerUiState())
    val audioMixerState: StateFlow<AudioMixerUiState> = _audioMixerState.asStateFlow()

    val neuralTtsStatus: StateFlow<NeuralTtsStatus> = neuralTtsEngine.status
    val voiceRoomState: StateFlow<VoiceRoomUiState> = voiceRoomManager.state
    val likeEvents: SharedFlow<TikTokLikeEvent> = webSocketManager.likeEvents

    private val _webGameEvents = MutableSharedFlow<JSONObject>(extraBufferCapacity = 64)
    val webGameEvents: SharedFlow<JSONObject> = _webGameEvents.asSharedFlow()

    private var giftBannerJob: Job? = null
    private var joinBannerJob: Job? = null
    private var liveTimerJob: Job? = null
    private val knownViewerAvatars = mutableMapOf<String, String>()
    private val giftComboTracker = GiftComboTracker()
    private val joinPillGuard = JoinPillQueueGuard()

    private val liveStreamManager = LiveStreamManager(
        context = application.applicationContext,
        onConnectionSuccess = {
            webSocketManager.setLiveActive(true)
            _uiState.update { state ->
                state.copy(
                    streamState = StreamConnectionState.LIVE,
                    config = state.config.copy(isLive = true),
                    statusMessage = "Terhubung ke server RTMP!"
                )
            }
            emitWebGameStatus()
            startLiveTimer()
        },
        onConnectionFailed = { reason ->
            webSocketManager.setLiveActive(false)
            StreamForegroundService.stop(getApplication())
            stopLiveTimer()
            _uiState.update { state ->
                state.copy(
                    streamState = StreamConnectionState.ERROR,
                    config = state.config.copy(isLive = false),
                    bitrateKbps = 0,
                    statusMessage = "Gagal stream: $reason"
                )
            }
            emitWebGameStatus()
        },
        onDisconnect = {
            webSocketManager.setLiveActive(false)
            StreamForegroundService.stop(getApplication())
            stopLiveTimer()
            _uiState.update { state ->
                state.copy(
                    streamState = StreamConnectionState.OFFLINE,
                    config = state.config.copy(isLive = false),
                    bitrateKbps = 0,
                    liveElapsedSeconds = 0L
                )
            }
            emitWebGameStatus()
        },
        onBitrateUpdated = { kbps ->
            _uiState.update { it.copy(bitrateKbps = kbps) }
        },
        onResolutionChanged = { resLabel ->
            _uiState.update { it.copy(resolutionLabel = resLabel) }
        }
    )

    private val audioPrefs = application.applicationContext.getSharedPreferences(
        AUDIO_PREFS_NAME,
        Context.MODE_PRIVATE
    )
    private val studioPrefs = application.applicationContext.getSharedPreferences(
        STUDIO_PREFS_NAME,
        Context.MODE_PRIVATE
    )
    private val livePrefs = application.applicationContext.getSharedPreferences(
        LIVE_PREFS_NAME,
        Context.MODE_PRIVATE
    )

    init {
        val savedRtmpUrl = loadLivePrefString(KEY_RTMP_URL, DEFAULT_RTMP_URL)
        val savedStreamKey = loadLivePrefString(KEY_STREAM_KEY, DEFAULT_STREAM_KEY)
        val savedTikTokUsername = loadLivePrefString(KEY_TIKTOK_USERNAME, DEFAULT_TIKTOK_USERNAME)
        val savedWsUrl = loadLivePrefString(KEY_WS_URL, DEFAULT_WS_URL)
        val savedOverlayText = loadLivePrefString(KEY_OVERLAY_TEXT, DEFAULT_OVERLAY_TEXT)
        val savedFloatingInteraction = if (livePrefs.contains(KEY_FLOATING_INTERACTION)) {
            livePrefs.getBoolean(KEY_FLOATING_INTERACTION, true)
        } else {
            true
        }
        StreamStateBridge.updateFloatingInteractionEnabled(savedFloatingInteraction)

        val savedOrientationName = studioPrefs.getString(
            KEY_SHARE_SCREEN_ORIENTATION,
            ShareScreenOrientation.LANDSCAPE.name
        )
        val savedOrientation = runCatching {
            ShareScreenOrientation.valueOf(savedOrientationName ?: ShareScreenOrientation.LANDSCAPE.name)
        }.getOrDefault(ShareScreenOrientation.LANDSCAPE)

        val savedWebGames = webGamePrefs.loadSavedGames()
        val savedModuleUrls = webGamePrefs.loadModuleUrlOverrides()
        val savedWebOrientation = webGamePrefs.getOrientation()
        val savedDesktopUa = webGamePrefs.getUseDesktopUserAgent()
        val savedTtsGreeting = webGamePrefs.isTtsGreetingEnabled()
        val savedTtsGift = webGamePrefs.isTtsGiftEnabled()
        val savedTtsChatReply = webGamePrefs.isTtsChatReplyEnabled()
        val savedTtsReadComment = webGamePrefs.isTtsReadCommentEnabled()
        val savedTtsCta = webGamePrefs.isTtsCtaEnabled()

        val savedApkFavorites = apkGamePrefs.loadFavorites()
        val savedApkHidden = apkGamePrefs.loadHidden()
        val savedApkManual = apkGamePrefs.loadManualPackages()
        val savedShowNonGames = apkGamePrefs.getShowNonGames()
        val savedKeepFgTts = apkGamePrefs.isKeepForegroundTtsEnabled()
        val savedShowShareHint = apkGamePrefs.isShowShareScreenHintEnabled()

        val savedHostAvatarUrl = loadLivePrefString(KEY_HOST_AVATAR_URL, "")
        _uiState.update { state ->
            state.copy(
                config = state.config.copy(
                    rtmpUrl = savedRtmpUrl,
                    streamKey = savedStreamKey,
                    tiktokUsername = savedTikTokUsername,
                    wsUrl = savedWsUrl,
                    overlayText = savedOverlayText,
                    isFloatingInteractionEnabled = savedFloatingInteraction
                ),
                hostAvatarUrl = savedHostAvatarUrl,
                isTtsGreetingEnabled = savedTtsGreeting,
                isTtsGiftEnabled = savedTtsGift,
                isTtsChatReplyEnabled = savedTtsChatReply,
                isTtsReadCommentEnabled = savedTtsReadComment,
                isTtsCtaEnabled = savedTtsCta,
                isTtsReady = !neuralTtsEngine.status.value.hasEngineError,
                activeVoiceLabel = neuralTtsEngine.status.value.displayStatusLabel(),
                shareScreenOrientation = savedOrientation,
                resolutionLabel = if (state.streamMode == StreamMode.GAME_SCREEN) {
                    savedOrientation.resolutionLabel
                } else {
                    state.resolutionLabel
                },
                webGame = state.webGame.copy(
                    savedGames = savedWebGames,
                    moduleUrlOverrides = savedModuleUrls,
                    orientation = savedWebOrientation,
                    useDesktopUserAgent = savedDesktopUa
                ),
                apkLauncher = ApkLauncherState(
                    favoritePackages = savedApkFavorites,
                    hiddenPackages = savedApkHidden,
                    manualPackages = savedApkManual,
                    showNonGames = savedShowNonGames,
                    keepForegroundTtsEnabled = savedKeepFgTts,
                    showShareScreenHint = savedShowShareHint,
                    isForegroundTtsServiceActive = BackgroundTtsBridgeService.isRunning.value,
                    activeExternalGameName = BackgroundTtsBridgeService.activeGameName.value
                )
            )
        }
        voiceRoomManager.updateBaseWsUrl(savedWsUrl)
        eventRuntime.updateTtsToggles(
            greetingEnabled = savedTtsGreeting,
            giftEnabled = savedTtsGift,
            chatReplyEnabled = savedTtsChatReply,
            readCommentEnabled = savedTtsReadComment,
            ctaEnabled = savedTtsCta
        )
        eventRuntime.updateActiveGameContext(currentTtsGameContext())
        eventRuntime.attachViewModelCollectors(viewModelScope)
        refreshInstalledApkGames()

        val savedBgm = audioPrefs.getFloat(KEY_BGM_VOLUME, 0.35f).coerceIn(0f, 1f)
        val savedSfx = audioPrefs.getFloat(KEY_SFX_VOLUME, 0.65f).coerceIn(0f, 1f)
        val savedTts = audioPrefs.getFloat(KEY_TTS_VOLUME, 0.80f).coerceIn(0f, 1f)
        val savedMuted = audioPrefs.getBoolean(KEY_SOUND_MUTED, false)
        _audioMixerState.value = AudioMixerUiState(
            bgmVolume = savedBgm,
            sfxVolume = savedSfx,
            ttsVolume = savedTts,
            isMuted = savedMuted
        )
        neuralTtsEngine.setVolume(savedTts)
        neuralTtsEngine.setMuted(savedMuted)
        indonesianTtsManager.setMuted(savedMuted)

        viewModelScope.launch {
            eventRuntime.telemetry.collect { telemetry ->
                _uiState.update { it.copy(eventTelemetry = telemetry) }
            }
        }

        viewModelScope.launch {
            neuralTtsEngine.status.collect { ttsStatus ->
                val label = ttsStatus.displayStatusLabel()
                _uiState.update {
                    it.copy(
                        isTtsReady = !ttsStatus.hasEngineError,
                        activeVoiceLabel = label
                    )
                }
                BackgroundTtsBridgeService.updateIfRunning(
                    context = getApplication(),
                    gameName = _uiState.value.apkLauncher.activeExternalGameName,
                    wsConnected = _uiState.value.wsStatus == WebSocketStatus.CONNECTED,
                    ttsLabel = label
                )
            }
        }

        viewModelScope.launch {
            webSocketManager.wsHealth.collect { health ->
                _uiState.update { it.copy(wsHealth = health) }
                BackgroundTtsBridgeService.updateIfRunning(
                    context = getApplication(),
                    gameName = _uiState.value.apkLauncher.activeExternalGameName,
                    wsConnected = health.status == WebSocketStatus.CONNECTED,
                    ttsLabel = neuralTtsEngine.status.value.displayStatusLabel()
                )
            }
        }

        viewModelScope.launch {
            StreamStateBridge.wsReconnectSignal.collect {
                forceReconnectWebSocket()
            }
        }

        viewModelScope.launch {
            combine(
                BackgroundTtsBridgeService.isRunning,
                BackgroundTtsBridgeService.activeGameName
            ) { running, gameName ->
                running to gameName
            }.collect { (running, gameName) ->
                _uiState.update { state ->
                    state.copy(
                        apkLauncher = state.apkLauncher.copy(
                            isForegroundTtsServiceActive = running,
                            activeExternalGameName = if (running) gameName ?: state.apkLauncher.activeExternalGameName else null,
                            activeExternalPackageName = if (running) state.apkLauncher.activeExternalPackageName else null
                        )
                    )
                }
            }
        }

        viewModelScope.launch {
            webSocketManager.hostAvatarUrl.collect { avatarUrl ->
                val clean = avatarUrl.trim()
                if (clean.isNotBlank()) {
                    livePrefs.edit().putString(KEY_HOST_AVATAR_URL, clean).apply()
                    _uiState.update { it.copy(hostAvatarUrl = clean) }
                }
            }
        }

        viewModelScope.launch {
            val baseWsFlow = combine(
                webSocketManager.comments,
                webSocketManager.status,
                webSocketManager.viewerCount,
                webSocketManager.likeCount,
                webSocketManager.errorMessage
            ) { comments, wsStatus, viewers, likes, wsError ->
                WsSnapshot(comments, wsStatus, viewers, likes, wsError)
            }
            val wsStatsFlow = combine(
                webSocketManager.rawMessageCount,
                webSocketManager.parsedEventCount,
                webSocketManager.lastEventLabel
            ) { rawCount, parsedCount, lastLabel ->
                Triple(rawCount, parsedCount, lastLabel)
            }
            val wsDiagFlow = combine(
                webSocketManager.connectedUsername,
                webSocketManager.logs
            ) { connectedUser, logs ->
                connectedUser to logs
            }
            combine(baseWsFlow, wsStatsFlow, wsDiagFlow) { snapshot, stats, diag ->
                Triple(snapshot, stats, diag)
            }.conflate().collect { (snapshot, stats, diag) ->
                val (comments, wsStatus, viewers, likes, wsError) = snapshot
                val (rawCount, parsedCount, lastLabel) = stats
                val (connectedUser, logs) = diag
                _uiState.update { state ->
                    val clearedStaleCancelMsg = state.statusMessage?.takeIf {
                        !it.contains("cancelled by disconnect", ignoreCase = true) &&
                            !it.contains("canceled by disconnect", ignoreCase = true)
                    }
                    state.copy(
                        comments = comments,
                        wsStatus = wsStatus,
                        wsRawMessageCount = rawCount,
                        wsParsedEventCount = parsedCount,
                        wsLastEventLabel = lastLabel,
                        wsConnectedUsername = connectedUser,
                        wsLogs = logs,
                        viewerCount = viewers,
                        likeCount = likes,
                        statusMessage = wsError ?: clearedStaleCancelMsg
                    )
                }
                emitWebGameStatus()
                delay(WS_UI_THROTTLE_MS)
            }
        }

        viewModelScope.launch(Dispatchers.Main.immediate) {
            webSocketManager.comments.collect { liveComments ->
                _uiState.update { state ->
                    if (state.comments === liveComments) state else state.copy(comments = liveComments)
                }
                delay(WS_UI_THROTTLE_MS)
            }
        }

        viewModelScope.launch(Dispatchers.Main.immediate) {
            webSocketManager.chatMessageCount.collect { chatCount ->
                _uiState.update { state ->
                    if (state.wsChatMessageCount == chatCount) state else state.copy(wsChatMessageCount = chatCount)
                }
                delay(WS_UI_THROTTLE_MS)
            }
        }

        viewModelScope.launch {
            webSocketManager.giftEvents.collect { gift ->
                giftBannerJob?.cancel()
                val giftName = gift.giftName ?: "Rose"
                val isGif = WebGameBridge.isGifMediaName(giftName)
                val resolvedAvatar = resolveForwardedAvatar(gift.username, gift.uniqueId, gift.avatarUrl)
                val resolvedGift = gift.copy(avatarUrl = resolvedAvatar, giftName = giftName)
                val activeGame = currentActiveGame()
                val giftDisplay = giftComboTracker.onGift(
                    username = resolvedGift.username,
                    uniqueId = resolvedGift.uniqueId,
                    avatarUrl = resolvedAvatar,
                    giftName = giftName,
                    isGif = isGif,
                    rawCoinPerGift = resolvedGift.coinValue,
                    repeatCount = resolvedGift.repeatCount
                )

                emitWebGameEvent(
                    WebGameBridge.buildGiftPayload(resolvedGift, activeGame),
                    eventType = if (isGif) "gif" else "gift"
                )

                val mapping = findMappingForGift(giftName)
                val queuedVideo = QueuedGiftVideo(
                    giftName = giftName,
                    username = resolvedGift.username,
                    videoUri = mapping?.videoUri
                )

                val isExternalOverlayActive = _uiState.value.streamMode == StreamMode.GAME_SCREEN &&
                    (_uiState.value.streamState == StreamConnectionState.LIVE ||
                        _uiState.value.streamState == StreamConnectionState.CONNECTING)

                if (isExternalOverlayActive) {
                    StreamStateBridge.emitQueuedGiftVideo(queuedVideo)
                } else {
                    _uiState.update { state ->
                        val shouldEnqueue = state.currentGiftVideo != null
                        state.copy(
                            activeGiftEvent = resolvedGift,
                            activeGiftDisplay = giftDisplay,
                            currentGiftVideo = if (shouldEnqueue) state.currentGiftVideo else queuedVideo,
                            giftVideoQueue = if (shouldEnqueue) state.giftVideoQueue + queuedVideo else state.giftVideoQueue
                        )
                    }
                }

                if (_uiState.value.streamMode == StreamMode.CAMERA &&
                    _uiState.value.config.isGiftOverlayEnabled
                ) {
                    liveStreamManager.showGiftOverlay(
                        username = resolvedGift.username,
                        giftName = if (giftDisplay.comboCount > 1) "$giftName x${giftDisplay.comboCount}" else giftName,
                        durationMs = giftDisplay.tier.durationMs
                    )
                }

                giftBannerJob = launch {
                    delay(giftDisplay.tier.durationMs)
                    giftComboTracker.clear()
                    _uiState.update { it.copy(activeGiftEvent = null, activeGiftDisplay = null) }
                }
            }
        }

        viewModelScope.launch(Dispatchers.Default) {
            webSocketManager.joinEvents.collect { joinEvent ->
                val resolvedAvatar = resolveForwardedAvatar(joinEvent.username, joinEvent.uniqueId, joinEvent.avatarUrl)
                val resolvedJoin = joinEvent.copy(avatarUrl = resolvedAvatar)
                val activeGame = currentActiveGame()

                emitWebGameEvent(WebGameBridge.buildJoinPayload(resolvedJoin, activeGame), eventType = "join")

                val pending = if (_uiState.value.activeJoinGreeting != null) 1 else 0
                if (!joinPillGuard.shouldDisplay(resolvedJoin.username, pendingCount = pending)) {
                    return@collect
                }
                joinBannerJob?.cancel()
                _uiState.update {
                    it.copy(
                        activeJoinGreeting = resolvedJoin.username,
                        activeJoinAvatarUrl = resolvedAvatar
                    )
                }
                joinBannerJob = launch {
                    delay(JOIN_BANNER_DURATION_MS)
                    _uiState.update {
                        it.copy(
                            activeJoinGreeting = null,
                            activeJoinAvatarUrl = null
                        )
                    }
                }
            }
        }

        viewModelScope.launch(Dispatchers.Default) {
            webSocketManager.chatEvents.collect { chatEvent ->
                val resolvedAvatar = resolveForwardedAvatar(chatEvent.username, chatEvent.uniqueId, chatEvent.avatarUrl)
                val resolvedChat = chatEvent.copy(avatarUrl = resolvedAvatar)
                val activeGame = currentActiveGame()
                emitWebGameEvent(
                    WebGameBridge.buildChatPayload(resolvedChat, activeGame),
                    eventType = "chat"
                )
            }
        }

        viewModelScope.launch(Dispatchers.Default) {
            webSocketManager.followEvents.collect { followEvent ->
                val resolvedAvatar = resolveForwardedAvatar(followEvent.username, followEvent.uniqueId, followEvent.avatarUrl)
                val activeGame = currentActiveGame()
                emitWebGameEvent(
                    WebGameBridge.buildFollowPayload(followEvent.copy(avatarUrl = resolvedAvatar), activeGame),
                    eventType = "follow"
                )
            }
        }

        viewModelScope.launch(Dispatchers.Default) {
            webSocketManager.likeEvents.collect { likeEvent ->
                val resolvedAvatar = resolveForwardedAvatar(likeEvent.username, likeEvent.uniqueId, likeEvent.avatarUrl)
                val activeGame = currentActiveGame()
                emitWebGameEvent(
                    WebGameBridge.buildLikePayload(likeEvent.copy(avatarUrl = resolvedAvatar), activeGame),
                    eventType = "like"
                )
            }
        }

        viewModelScope.launch {
            StreamStateBridge.screenStreamState.collect { screenState ->
                if (_uiState.value.streamMode == StreamMode.CAMERA) return@collect
                when (screenState) {
                    StreamConnectionState.LIVE -> {
                        webSocketManager.setLiveActive(true)
                        startLiveTimer()
                    }
                    StreamConnectionState.OFFLINE, StreamConnectionState.ERROR -> {
                        webSocketManager.setLiveActive(false)
                        stopLiveTimer()
                        FloatingOverlayService.stop(getApplication())
                    }
                    StreamConnectionState.CONNECTING -> {
                        webSocketManager.setLiveActive(true)
                    }
                }
                _uiState.update { state ->
                    state.copy(
                        streamState = screenState,
                        config = state.config.copy(isLive = screenState == StreamConnectionState.LIVE),
                        bitrateKbps = if (screenState == StreamConnectionState.LIVE) state.bitrateKbps else 0,
                        liveElapsedSeconds = if (screenState == StreamConnectionState.OFFLINE ||
                            screenState == StreamConnectionState.ERROR
                        ) 0L else state.liveElapsedSeconds
                    )
                }
                emitWebGameStatus()
            }
        }

        viewModelScope.launch {
            StreamStateBridge.screenBitrateKbps.collect { kbps ->
                if (_uiState.value.streamMode != StreamMode.CAMERA) {
                    _uiState.update { it.copy(bitrateKbps = kbps) }
                }
            }
        }

        viewModelScope.launch {
            StreamStateBridge.screenResolution.collect { res ->
                if (_uiState.value.streamMode != StreamMode.CAMERA) {
                    _uiState.update { it.copy(resolutionLabel = res) }
                }
            }
        }

        viewModelScope.launch {
            StreamStateBridge.screenStatusMessage.collect { msg ->
                _uiState.update { it.copy(statusMessage = msg) }
            }
        }

        viewModelScope.launch {
            StreamStateBridge.stopGameLiveSignal.collect {
                stopGameModeLive()
            }
        }
    }

    private fun currentActiveGame(): ActiveGameSnapshot? {
        val wg = _uiState.value.webGame
        return WebGameRegistry.buildActiveSnapshot(
            gameId = wg.activeGameId,
            title = wg.activeTitle,
            category = wg.activeGameCategory,
            url = wg.activeUrl,
            isCustom = wg.activeGameIsCustom,
            isBridgeTesterActive = wg.isBridgeTesterActive,
            orientation = wg.orientation
        )
    }

    private fun currentTtsGameContext(): String? {
        val apk = _uiState.value.apkLauncher
        if (apk.isForegroundTtsServiceActive && !apk.activeExternalGameName.isNullOrBlank()) {
            return apk.activeExternalGameName
        }
        return currentActiveGame()?.name ?: apk.activeExternalGameName
    }

    private fun emitGameSwitch(previous: ActiveGameSnapshot?, next: ActiveGameSnapshot?, reason: String) {
        _webGameEvents.tryEmit(
            WebGameBridge.buildGameSwitchPayload(
                previousGame = previous,
                activeGame = next,
                reason = reason
            )
        )
    }

    private fun emitWebGameEvent(payload: JSONObject, eventType: String) {
        _webGameEvents.tryEmit(payload)
        _uiState.update { state ->
            val stats = state.webGame.bridgeStats
            val updated = when (eventType) {
                "join" -> stats.copy(totalBridged = stats.totalBridged + 1, joinCount = stats.joinCount + 1)
                "chat" -> stats.copy(totalBridged = stats.totalBridged + 1, chatCount = stats.chatCount + 1)
                "gift", "gif" -> stats.copy(totalBridged = stats.totalBridged + 1, giftCount = stats.giftCount + 1)
                "like" -> stats.copy(totalBridged = stats.totalBridged + 1, likeCount = stats.likeCount + 1)
                "follow" -> stats.copy(totalBridged = stats.totalBridged + 1, followCount = stats.followCount + 1)
                else -> stats
            }
            state.copy(webGame = state.webGame.copy(bridgeStats = updated))
        }
    }

    private fun emitWebGameStatus() {
        val state = _uiState.value
        val payload = WebGameBridge.buildStatusPayload(
            wsStatus = state.wsStatus,
            streamState = state.streamState,
            viewerCount = state.viewerCount,
            likeCount = state.likeCount,
            tiktokUsername = state.config.tiktokUsername,
            activeGame = currentActiveGame()
        )
        _webGameEvents.tryEmit(payload)
    }

    // --- Live Game Web controls ---

    fun openRegistryWebGame(moduleId: String) {
        val overrides = _uiState.value.webGame.moduleUrlOverrides
        val module = WebGameRegistry.findById(moduleId, overrides) ?: return
        if (module.isBuiltInLocal) {
            openWebGameBridgeTester()
            return
        }
        val configuredUrl = module.configuredUrl
        if (configuredUrl.isNullOrBlank()) {
            _uiState.update { state ->
                state.copy(
                    webGame = state.webGame.copy(
                        pendingModuleSetupId = module.id,
                        activeTitle = module.name,
                        activeUrl = "",
                        orientation = module.defaultOrientation,
                        isUrlDialogOpen = true
                    ),
                    statusMessage = "Atur URL untuk ${module.name}"
                )
            }
            return
        }
        switchToWebGame(
            gameId = module.id,
            title = module.name,
            category = module.category,
            url = configuredUrl,
            isCustom = false,
            orientation = module.defaultOrientation,
            isBridgeTester = false,
            reason = "hub_module_select"
        )
    }

    fun openWebGameUrl(rawUrl: String) {
        when (val result = WebGameBridge.normalizeAndValidateUrl(rawUrl)) {
            is WebGameBridge.UrlValidationResult.Invalid -> {
                _uiState.update { it.copy(statusMessage = result.reason) }
            }
            is WebGameBridge.UrlValidationResult.Valid -> {
                val url = result.normalizedUrl
                val matched = WebGameRegistry.findByUrl(url, _uiState.value.webGame.moduleUrlOverrides)
                val title = matched?.name ?: WebGameBridge.extractTitleFromUrl(url)
                switchToWebGame(
                    gameId = matched?.id ?: "custom_web",
                    title = title,
                    category = matched?.category ?: "URL Kustom",
                    url = url,
                    isCustom = matched == null,
                    orientation = matched?.defaultOrientation ?: _uiState.value.webGame.orientation,
                    isBridgeTester = false,
                    reason = "url_launch"
                )
            }
        }
    }

    fun openWebGameBridgeTester() {
        switchToWebGame(
            gameId = WebGameRegistry.ID_BRIDGE_TESTER,
            title = "Bridge Tester",
            category = "Diagnostik Lokal",
            url = WebGameBridge.TESTER_BASE_URL,
            isCustom = false,
            orientation = WebGameOrientation.PORTRAIT,
            isBridgeTester = true,
            reason = "open_bridge_tester"
        )
    }

    fun openSavedWebGame(game: SavedWebGame) {
        if (!WebGameBridge.isSafeNavigationUrl(game.url)) {
            _uiState.update { it.copy(statusMessage = "URL bookmark tidak aman atau tidak valid") }
            return
        }
        val matched = WebGameRegistry.findByUrl(game.url, _uiState.value.webGame.moduleUrlOverrides)
        val targetOrientation = if (game.isLandscape) WebGameOrientation.LANDSCAPE else WebGameOrientation.PORTRAIT
        switchToWebGame(
            gameId = matched?.id ?: game.id,
            title = game.title,
            category = matched?.category ?: "Bookmark Kustom",
            url = game.url,
            isCustom = matched == null,
            orientation = targetOrientation,
            isBridgeTester = false,
            reason = "open_bookmark"
        )
    }

    private fun switchToWebGame(
        gameId: String,
        title: String,
        category: String,
        url: String,
        isCustom: Boolean,
        orientation: WebGameOrientation,
        isBridgeTester: Boolean,
        reason: String
    ) {
        val previous = currentActiveGame()
        webGamePrefs.setOrientation(orientation)
        if (!isBridgeTester) {
            webGamePrefs.setLastUrl(url)
        }
        val next = WebGameRegistry.buildActiveSnapshot(
            gameId = gameId,
            title = title,
            category = category,
            url = url,
            isCustom = isCustom,
            isBridgeTesterActive = isBridgeTester,
            orientation = orientation
        )
        _uiState.update { state ->
            state.copy(
                streamMode = StreamMode.WEB_GAME,
                webGame = state.webGame.copy(
                    activeGameId = gameId,
                    activeGameCategory = category,
                    activeGameIsCustom = isCustom,
                    activeUrl = url,
                    activeTitle = title,
                    orientation = orientation,
                    isBridgeTesterActive = isBridgeTester,
                    isPageLoading = !isBridgeTester,
                    loadProgress = if (isBridgeTester) 100 else 0,
                    pageError = null,
                    isUrlDialogOpen = false,
                    pendingModuleSetupId = null,
                    lastSwitchCount = state.webGame.lastSwitchCount + 1
                ),
                apkLauncher = state.apkLauncher.copy(
                    activeExternalGameName = if (state.apkLauncher.isForegroundTtsServiceActive) title else null,
                    activeExternalPackageName = null
                ),
                statusMessage = "Membuka $title"
            )
        }
        eventRuntime.updateActiveGameContext(currentTtsGameContext())
        emitGameSwitch(previous, next, reason)
        emitWebGameStatus()
    }

    fun saveWebGameBookmark(title: String, rawUrl: String, isLandscape: Boolean, openNow: Boolean) {
        when (val result = WebGameBridge.normalizeAndValidateUrl(rawUrl)) {
            is WebGameBridge.UrlValidationResult.Invalid -> {
                _uiState.update { it.copy(statusMessage = result.reason) }
            }
            is WebGameBridge.UrlValidationResult.Valid -> {
                val url = result.normalizedUrl
                val pendingId = _uiState.value.webGame.pendingModuleSetupId
                val updatedOverrides = _uiState.value.webGame.moduleUrlOverrides.toMutableMap()
                val pendingModule = pendingId?.let { WebGameRegistry.findById(it, updatedOverrides) }
                val cleanTitle = title.trim()
                    .ifBlank { pendingModule?.name ?: WebGameBridge.extractTitleFromUrl(url) }
                    .take(40)

                if (pendingModule != null && !pendingModule.isBuiltInLocal) {
                    updatedOverrides[pendingModule.id] = url
                    webGamePrefs.setModuleUrl(pendingModule.id, url)
                }

                val existing = _uiState.value.webGame.savedGames
                val newItem = SavedWebGame(
                    id = pendingModule?.id ?: java.util.UUID.randomUUID().toString(),
                    title = cleanTitle,
                    url = url,
                    isLandscape = isLandscape
                )
                val updatedList = (listOf(newItem) + existing.filterNot { it.url == url || (pendingModule != null && it.id == pendingModule.id) }).take(15)
                webGamePrefs.saveGames(updatedList)
                val targetOrientation = if (isLandscape) WebGameOrientation.LANDSCAPE else WebGameOrientation.PORTRAIT

                _uiState.update { state ->
                    state.copy(
                        webGame = state.webGame.copy(
                            savedGames = updatedList,
                            moduleUrlOverrides = updatedOverrides,
                            isUrlDialogOpen = false,
                            pendingModuleSetupId = null
                        ),
                        statusMessage = if (openNow) "Disimpan & membuka $cleanTitle" else "URL $cleanTitle tersimpan"
                    )
                }

                if (openNow) {
                    switchToWebGame(
                        gameId = pendingModule?.id ?: newItem.id,
                        title = cleanTitle,
                        category = pendingModule?.category ?: "URL Kustom",
                        url = url,
                        isCustom = pendingModule == null,
                        orientation = targetOrientation,
                        isBridgeTester = false,
                        reason = if (pendingModule != null) "module_configured" else "bookmark_saved"
                    )
                }
            }
        }
    }

    fun deleteSavedWebGame(id: String) {
        val updated = _uiState.value.webGame.savedGames.filterNot { it.id == id }
        webGamePrefs.saveGames(updated)
        val overrides = _uiState.value.webGame.moduleUrlOverrides.toMutableMap()
        if (overrides.remove(id) != null) {
            webGamePrefs.setModuleUrl(id, null)
        }
        _uiState.update { state ->
            state.copy(
                webGame = state.webGame.copy(
                    savedGames = updated,
                    moduleUrlOverrides = overrides
                ),
                statusMessage = "Bookmark dihapus"
            )
        }
    }

    fun returnToWebGameHub() {
        val previous = currentActiveGame()
        _uiState.update { state ->
            state.copy(
                webGame = state.webGame.copy(
                    activeGameId = "",
                    activeGameCategory = "",
                    activeGameIsCustom = false,
                    activeUrl = null,
                    activeTitle = "",
                    isBridgeTesterActive = false,
                    isPageLoading = false,
                    pageError = null,
                    isTestPanelOpen = false,
                    pendingModuleSetupId = null
                )
            )
        }
        eventRuntime.updateActiveGameContext(currentTtsGameContext())
        emitGameSwitch(previous, null, "return_to_hub")
    }

    fun reloadWebGame() {
        _uiState.update { state ->
            state.copy(
                webGame = state.webGame.copy(
                    pageError = null,
                    isPageLoading = true,
                    reloadSignal = state.webGame.reloadSignal + 1L
                )
            )
        }
    }

    fun toggleWebGameOrientation() {
        val next = if (_uiState.value.webGame.orientation == WebGameOrientation.PORTRAIT) {
            WebGameOrientation.LANDSCAPE
        } else {
            WebGameOrientation.PORTRAIT
        }
        webGamePrefs.setOrientation(next)
        _uiState.update { state ->
            state.copy(
                webGame = state.webGame.copy(orientation = next),
                statusMessage = if (next == WebGameOrientation.LANDSCAPE) {
                    "Orientasi Web Game: Lanskap"
                } else {
                    "Orientasi Web Game: Potret"
                }
            )
        }
    }

    fun toggleWebGameDesktopUa(enabled: Boolean) {
        webGamePrefs.setUseDesktopUserAgent(enabled)
        _uiState.update { state ->
            state.copy(
                webGame = state.webGame.copy(useDesktopUserAgent = enabled),
                statusMessage = if (enabled) "Mode Desktop aktif" else "Mode Mobile aktif"
            )
        }
    }

    fun toggleWebGameAudioMuted() {
        val next = !_uiState.value.webGame.isWebAudioMuted
        _uiState.update { state ->
            state.copy(
                webGame = state.webGame.copy(isWebAudioMuted = next),
                statusMessage = if (next) "Audio web dibisukan" else "Audio web dinyalakan"
            )
        }
    }

    fun toggleWebGameCommentsHud() {
        _uiState.update { state ->
            state.copy(
                webGame = state.webGame.copy(showCommentsHud = !state.webGame.showCommentsHud)
            )
        }
    }

    fun openWebGameUrlDialog() {
        _uiState.update { it.copy(webGame = it.webGame.copy(isUrlDialogOpen = true)) }
    }

    fun closeWebGameUrlDialog() {
        _uiState.update {
            it.copy(
                webGame = it.webGame.copy(
                    isUrlDialogOpen = false,
                    pendingModuleSetupId = null
                )
            )
        }
    }

    fun openWebGameBridgeGuide() {
        _uiState.update { it.copy(webGame = it.webGame.copy(isBridgeGuideOpen = true)) }
    }

    fun closeWebGameBridgeGuide() {
        _uiState.update { it.copy(webGame = it.webGame.copy(isBridgeGuideOpen = false)) }
    }

    fun notifySnippetCopied() {
        _uiState.update { it.copy(statusMessage = "Kode integrasi JS berhasil disalin") }
    }

    fun toggleWebGameTestPanel() {
        _uiState.update { state ->
            state.copy(
                webGame = state.webGame.copy(isTestPanelOpen = !state.webGame.isTestPanelOpen)
            )
        }
    }

    fun onWebGamePageLoading(progress: Int) {
        _uiState.update { state ->
            state.copy(
                webGame = state.webGame.copy(
                    isPageLoading = progress < 100,
                    loadProgress = progress
                )
            )
        }
    }

    fun onWebGamePageFinished(title: String?) {
        val cleanTitle = title?.trim().orEmpty()
        _uiState.update { state ->
            val currentTitle = state.webGame.activeTitle
            state.copy(
                webGame = state.webGame.copy(
                    isPageLoading = false,
                    loadProgress = 100,
                    pageError = null,
                    activeTitle = if (state.webGame.isBridgeTesterActive) {
                        "Bridge Tester"
                    } else if (state.webGame.activeGameIsCustom && cleanTitle.isNotBlank() && !cleanTitle.startsWith("http")) {
                        cleanTitle.take(40)
                    } else {
                        currentTitle
                    }
                )
            )
        }
        emitWebGameStatus()
    }

    fun onWebGamePageError(message: String) {
        _uiState.update { state ->
            state.copy(
                webGame = state.webGame.copy(
                    isPageLoading = false,
                    pageError = message
                )
            )
        }
    }

    fun onWebGameSpeakRequest(text: String) {
        indonesianTtsManager.speakCustomText(text, activeGameName = currentActiveGame()?.name)
    }

    fun simulateFollowForWebGame() {
        webSocketManager.simulateFollow()
    }

    // --- Camera & Broadcast controls ---

    fun attachOpenGlView(view: OpenGlView) {
        liveStreamManager.attachOpenGlView(view)
        val state = _uiState.value
        val cfg = state.config
        if (state.activeCameraEffect != CameraEffect.NORMAL) {
            liveStreamManager.setCameraEffect(state.activeCameraEffect)
        }
        if (cfg.isTextOverlayEnabled) {
            liveStreamManager.setTextOverlay(true, cfg.overlayText)
        }
    }

    fun detachOpenGlView(view: OpenGlView) {
        liveStreamManager.detachOpenGlView(view)
    }

    fun onPermissionsGranted() {
        if (_uiState.value.streamMode == StreamMode.CAMERA) {
            liveStreamManager.startPreviewSafe()
        }
    }

    fun onHostResume() {
        webSocketManager.setAppInBackground(false)
        neuralTtsEngine.refreshModelState()
        refreshInstalledApkGames()
        if (_uiState.value.streamMode == StreamMode.CAMERA) {
            liveStreamManager.onHostResume()
        }
    }

    fun onHostPause() {
        webSocketManager.setAppInBackground(true)
        if (_uiState.value.streamMode == StreamMode.CAMERA) {
            liveStreamManager.onHostPause()
        }
    }

    fun forceReconnectWebSocket() {
        val cfg = _uiState.value.config
        if (_uiState.value.wsStatus == WebSocketStatus.DISCONNECTED && cfg.wsUrl.isNotBlank()) {
            webSocketManager.connect(cfg.wsUrl, cfg.tiktokUsername)
        } else {
            webSocketManager.forceReconnect(resetAttempt = true, delayMs = 0L)
        }
        _uiState.update { it.copy(statusMessage = "Menyambung ulang WebSocket Bridge…") }
    }

    // --- Installed APK Game Launcher controls ---

    fun refreshInstalledApkGames() {
        _uiState.update { it.copy(apkLauncher = it.apkLauncher.copy(isLoading = true)) }
        viewModelScope.launch(Dispatchers.IO) {
            val current = _uiState.value.apkLauncher
            val apps = installedGamesManager.queryLaunchableApps(
                favoritePackages = current.favoritePackages,
                hiddenPackages = current.hiddenPackages,
                manualPackages = current.manualPackages
            )
            _uiState.update { state ->
                state.copy(
                    apkLauncher = state.apkLauncher.copy(
                        apps = apps,
                        isLoading = false
                    )
                )
            }
        }
    }

    fun toggleApkFavorite(packageName: String) {
        val current = _uiState.value.apkLauncher.favoritePackages.toMutableSet()
        if (!current.add(packageName)) {
            current.remove(packageName)
        }
        apkGamePrefs.saveFavorites(current)
        _uiState.update { state ->
            val updatedApps = InstalledGamesManager.sortInstalledApps(
                state.apkLauncher.apps.map { app ->
                    if (app.packageName == packageName) app.copy(isFavorite = packageName in current) else app
                }
            )
            state.copy(
                apkLauncher = state.apkLauncher.copy(
                    favoritePackages = current,
                    apps = updatedApps
                )
            )
        }
    }

    fun toggleApkHidden(packageName: String) {
        val current = _uiState.value.apkLauncher.hiddenPackages.toMutableSet()
        if (!current.add(packageName)) {
            current.remove(packageName)
        }
        apkGamePrefs.saveHidden(current)
        _uiState.update { state ->
            val updatedApps = state.apkLauncher.apps.map { app ->
                if (app.packageName == packageName) app.copy(isHidden = packageName in current) else app
            }
            state.copy(
                apkLauncher = state.apkLauncher.copy(
                    hiddenPackages = current,
                    apps = updatedApps
                ),
                statusMessage = if (packageName in current) "Aplikasi disembunyikan dari daftar" else "Aplikasi ditampilkan kembali"
            )
        }
    }

    fun restoreHiddenApkGames() {
        apkGamePrefs.saveHidden(emptySet())
        _uiState.update { state ->
            state.copy(
                apkLauncher = state.apkLauncher.copy(
                    hiddenPackages = emptySet(),
                    apps = state.apkLauncher.apps.map { it.copy(isHidden = false) }
                ),
                statusMessage = "Semua aplikasi tersembunyi ditampilkan kembali"
            )
        }
    }

    fun addManualApkPackage(rawPackage: String, rawLabel: String) {
        val pkg = rawPackage.trim()
        if (!InstalledGamesManager.isValidPackageName(pkg)) {
            _uiState.update { it.copy(statusMessage = "Format nama paket tidak valid (contoh: com.example.game)") }
            return
        }
        val cleanLabel = rawLabel.trim().take(40)
        val updatedManual = _uiState.value.apkLauncher.manualPackages.toMutableMap()
        updatedManual[pkg] = cleanLabel
        apkGamePrefs.saveManualPackages(updatedManual)

        val updatedHidden = _uiState.value.apkLauncher.hiddenPackages - pkg
        if (updatedHidden.size != _uiState.value.apkLauncher.hiddenPackages.size) {
            apkGamePrefs.saveHidden(updatedHidden)
        }

        _uiState.update { state ->
            state.copy(
                apkLauncher = state.apkLauncher.copy(
                    manualPackages = updatedManual,
                    hiddenPackages = updatedHidden
                ),
                statusMessage = "Paket $pkg ditambahkan ke daftar"
            )
        }
        refreshInstalledApkGames()
    }

    fun toggleApkShowNonGames(show: Boolean) {
        apkGamePrefs.setShowNonGames(show)
        _uiState.update { state ->
            state.copy(apkLauncher = state.apkLauncher.copy(showNonGames = show))
        }
    }

    fun toggleApkKeepForegroundTts(enabled: Boolean) {
        apkGamePrefs.setKeepForegroundTtsEnabled(enabled)
        _uiState.update { state ->
            state.copy(apkLauncher = state.apkLauncher.copy(keepForegroundTtsEnabled = enabled))
        }
        if (!enabled && _uiState.value.apkLauncher.isForegroundTtsServiceActive) {
            stopBackgroundTtsService()
        }
    }

    fun toggleApkShowShareScreenHint(enabled: Boolean) {
        apkGamePrefs.setShowShareScreenHintEnabled(enabled)
        _uiState.update { state ->
            state.copy(apkLauncher = state.apkLauncher.copy(showShareScreenHint = enabled))
        }
    }

    fun launchApkGame(app: InstalledGameApp, liveMode: Boolean) {
        val state = _uiState.value
        val wasServiceRunning = state.apkLauncher.isForegroundTtsServiceActive
        val shouldStartFgTts = liveMode || state.apkLauncher.keepForegroundTtsEnabled
        val startedService = if (shouldStartFgTts) {
            eventRuntime.updateActiveGameContext(app.label)
            // Start FGS while DenzLiveStudio is still in foreground (Android 12+ requirement)
            BackgroundTtsBridgeService.start(
                context = getApplication(),
                gameName = app.label,
                wsConnected = state.wsStatus == WebSocketStatus.CONNECTED,
                ttsLabel = neuralTtsEngine.status.value.displayStatusLabel()
            )
        } else {
            false
        }

        when (val result = installedGamesManager.launchApp(app.packageName)) {
            is ApkLaunchResult.Success -> {
                if (shouldStartFgTts) {
                    val message = if (liveMode && state.apkLauncher.showShareScreenHint) {
                        getApplication<Application>().getString(R.string.apk_share_hint_message, app.label)
                    } else if (startedService) {
                        "Membuka ${app.label} — TTS Latar & WS Railway tetap aktif"
                    } else {
                        "Membuka ${app.label} (izinkan notifikasi agar TTS latar stabil)"
                    }
                    _uiState.update { s ->
                        s.copy(
                            apkLauncher = s.apkLauncher.copy(
                                activeExternalGameName = app.label,
                                activeExternalPackageName = app.packageName,
                                isForegroundTtsServiceActive = startedService
                            ),
                            statusMessage = message
                        )
                    }
                } else {
                    _uiState.update { s ->
                        s.copy(
                            apkLauncher = s.apkLauncher.copy(
                                activeExternalGameName = app.label,
                                activeExternalPackageName = app.packageName
                            ),
                            statusMessage = "Membuka ${app.label}"
                        )
                    }
                }
            }
            is ApkLaunchResult.NotInstalled -> {
                if (!wasServiceRunning && startedService) {
                    BackgroundTtsBridgeService.stop(getApplication())
                }
                _uiState.update {
                    it.copy(statusMessage = "Aplikasi ${app.label} (${result.packageName}) belum terpasang di HP ini")
                }
            }
            is ApkLaunchResult.Failed -> {
                if (!wasServiceRunning && startedService) {
                    BackgroundTtsBridgeService.stop(getApplication())
                }
                _uiState.update {
                    it.copy(statusMessage = "Gagal membuka ${app.label}: ${result.reason}")
                }
            }
        }
    }

    fun stopBackgroundTtsService() {
        BackgroundTtsBridgeService.stop(getApplication())
        _uiState.update { state ->
            state.copy(
                apkLauncher = state.apkLauncher.copy(
                    isForegroundTtsServiceActive = false,
                    activeExternalGameName = null,
                    activeExternalPackageName = null
                ),
                statusMessage = "Layanan TTS latar dihentikan"
            )
        }
    }

    fun selectStreamMode(targetMode: StreamMode) {
        val current = _uiState.value
        if (current.streamMode == targetMode) return
        if (current.streamState == StreamConnectionState.LIVE ||
            current.streamState == StreamConnectionState.CONNECTING
        ) {
            _uiState.update {
                it.copy(statusMessage = "Hentikan siaran terlebih dahulu sebelum ganti mode")
            }
            return
        }
        val statusLabel = when (targetMode) {
            StreamMode.WEB_GAME -> "Mode Live Game Web aktif"
            StreamMode.CAMERA -> "Mode Kamera aktif"
            StreamMode.GAME_SCREEN -> "Mode Share Screen aktif"
        }
        applyStreamMode(targetMode, statusLabel)
    }

    fun toggleStreamMode() {
        val next = when (_uiState.value.streamMode) {
            StreamMode.WEB_GAME -> StreamMode.CAMERA
            StreamMode.CAMERA -> StreamMode.GAME_SCREEN
            StreamMode.GAME_SCREEN -> StreamMode.WEB_GAME
        }
        selectStreamMode(next)
    }

    fun setShareScreenOrientation(orientation: ShareScreenOrientation) {
        studioPrefs.edit().putString(KEY_SHARE_SCREEN_ORIENTATION, orientation.name).apply()
        val isBroadcastActive = _uiState.value.streamState == StreamConnectionState.LIVE ||
            _uiState.value.streamState == StreamConnectionState.CONNECTING
        val orientLabel = if (orientation.isLandscape) "Landscape 16:9" else "Portrait 9:16"
        if (!isBroadcastActive) {
            StreamStateBridge.updateScreenResolution(orientation.resolutionLabel)
        }
        _uiState.update { state ->
            state.copy(
                shareScreenOrientation = orientation,
                resolutionLabel = if (!isBroadcastActive && state.streamMode == StreamMode.GAME_SCREEN) {
                    orientation.resolutionLabel
                } else {
                    state.resolutionLabel
                },
                statusMessage = if (isBroadcastActive) {
                    "Orientasi $orientLabel disimpan — mulai ulang Share Screen agar resolusi ${orientation.resolutionLabel} aktif"
                } else {
                    "Orientasi Share Screen: $orientLabel (${orientation.resolutionLabel})"
                }
            )
        }
    }

    private fun applyStreamMode(nextMode: StreamMode, customStatus: String? = null) {
        if (nextMode != StreamMode.CAMERA) {
            liveStreamManager.onHostPause()
            val targetRes = if (nextMode == StreamMode.GAME_SCREEN) {
                val sel = _uiState.value.shareScreenOrientation
                StreamStateBridge.updateScreenResolution(sel.resolutionLabel)
                sel.resolutionLabel
            } else {
                "1080x1920"
            }
            _uiState.update {
                it.copy(
                    streamMode = nextMode,
                    resolutionLabel = targetRes,
                    statusMessage = customStatus ?: it.statusMessage
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    streamMode = StreamMode.CAMERA,
                    resolutionLabel = "1080x1920",
                    statusMessage = customStatus ?: it.statusMessage
                )
            }
            liveStreamManager.startPreviewSafe()
        }
    }

    fun validateRtmpConfigOrOpenSettings(): Boolean {
        val cfg = _uiState.value.config
        if (cfg.rtmpUrl.isBlank() || cfg.streamKey.isBlank()) {
            _uiState.update {
                it.copy(
                    isSettingsSheetOpen = true,
                    statusMessage = "Isi RTMP Server URL dan Stream Key terlebih dahulu"
                )
            }
            return false
        }
        return true
    }

    fun startGameModeLive(
        resultCode: Int,
        projectionData: Intent,
        startFloatingOverlay: Boolean = true
    ) {
        val cfg = _uiState.value.config
        val fullUrl = cfg.buildFullRtmpUrl()
        val app = getApplication<Application>()
        StreamStateBridge.updateFloatingInteractionEnabled(cfg.isFloatingInteractionEnabled)
        val isWebGameMode = _uiState.value.streamMode == StreamMode.WEB_GAME
        val isLandscapeCapture = if (isWebGameMode) {
            _uiState.value.webGame.orientation == WebGameOrientation.LANDSCAPE
        } else {
            _uiState.value.shareScreenOrientation.isLandscape
        }
        val targetRes = if (isLandscapeCapture) "1920x1080" else "1080x1920"
        StreamStateBridge.updateScreenResolution(targetRes)
        _uiState.update {
            it.copy(
                streamState = StreamConnectionState.CONNECTING,
                resolutionLabel = targetRes,
                statusMessage = if (isWebGameMode) {
                    "Memulai siaran Live Game Web…"
                } else {
                    app.getString(R.string.msg_game_mode_active)
                }
            )
        }
        ScreenCaptureService.start(
            context = app,
            fullRtmpUrl = fullUrl,
            resultCode = resultCode,
            projectionData = projectionData,
            textOverlayEnabled = cfg.isTextOverlayEnabled,
            overlayText = cfg.overlayText,
            isLandscape = isLandscapeCapture
        )
        if (startFloatingOverlay) {
            FloatingOverlayService.start(app)
        }
        webSocketManager.setLiveActive(true)
        autoConnectTikTokWebSocket()
    }

    fun stopGameModeLive() {
        val app = getApplication<Application>()
        webSocketManager.setLiveActive(false)
        ScreenCaptureService.stop(app)
        FloatingOverlayService.stop(app)
        stopLiveTimer()
        _uiState.update {
            it.copy(
                streamState = StreamConnectionState.OFFLINE,
                config = it.config.copy(isLive = false),
                bitrateKbps = 0,
                liveElapsedSeconds = 0L,
                statusMessage = "Siaran layar dihentikan"
            )
        }
        emitWebGameStatus()
    }

    fun notifyOverlayPermissionRequired() {
        val app = getApplication<Application>()
        _uiState.update {
            it.copy(statusMessage = app.getString(R.string.msg_overlay_permission_needed))
        }
    }

    fun notifyScreenCaptureDenied() {
        val app = getApplication<Application>()
        _uiState.update {
            it.copy(statusMessage = app.getString(R.string.msg_screen_capture_denied))
        }
    }

    fun toggleLive() {
        val current = _uiState.value
        if (current.streamState == StreamConnectionState.LIVE ||
            current.streamState == StreamConnectionState.CONNECTING
        ) {
            webSocketManager.setLiveActive(false)
            liveStreamManager.stopStream()
            StreamForegroundService.stop(getApplication())
            webSocketManager.disconnect()
            stopLiveTimer()
            _uiState.update {
                it.copy(
                    streamState = StreamConnectionState.OFFLINE,
                    config = it.config.copy(isLive = false),
                    bitrateKbps = 0,
                    liveElapsedSeconds = 0L,
                    statusMessage = "Siaran dihentikan"
                )
            }
            emitWebGameStatus()
        } else {
            val fullUrl = current.config.buildFullRtmpUrl()
            if (current.config.rtmpUrl.isBlank() || current.config.streamKey.isBlank()) {
                _uiState.update {
                    it.copy(
                        isSettingsSheetOpen = true,
                        statusMessage = "Isi RTMP Server URL dan Stream Key terlebih dahulu"
                    )
                }
                return
            }
            _uiState.update {
                it.copy(
                    streamState = StreamConnectionState.CONNECTING,
                    statusMessage = "Menghubungkan ke server RTMP & TikTok…"
                )
            }
            StreamForegroundService.start(getApplication())
            val started = liveStreamManager.startStream(fullUrl)
            if (!started) {
                webSocketManager.setLiveActive(false)
                StreamForegroundService.stop(getApplication())
                _uiState.update { it.copy(streamState = StreamConnectionState.ERROR) }
            } else {
                webSocketManager.setLiveActive(true)
                autoConnectTikTokWebSocket()
            }
        }
    }

    private fun autoConnectTikTokWebSocket() {
        val cfg = _uiState.value.config
        if (cfg.wsUrl.isNotBlank()) {
            webSocketManager.connect(cfg.wsUrl, cfg.tiktokUsername)
        }
    }

    fun switchCamera() {
        if (_uiState.value.streamMode != StreamMode.CAMERA) return
        val isFront = liveStreamManager.switchCamera()
        _uiState.update { state ->
            state.copy(config = state.config.copy(isFrontCamera = isFront))
        }
    }

    fun toggleTextOverlay() {
        val current = _uiState.value.config
        val nextEnabled = !current.isTextOverlayEnabled
        liveStreamManager.setTextOverlay(nextEnabled, current.overlayText)
        _uiState.update { state ->
            state.copy(
                config = state.config.copy(isTextOverlayEnabled = nextEnabled),
                statusMessage = if (nextEnabled) "Overlay teks aktif" else "Overlay teks dimatikan"
            )
        }
    }

    fun toggleGiftOverlay() {
        val nextEnabled = !_uiState.value.config.isGiftOverlayEnabled
        if (!nextEnabled) {
            liveStreamManager.clearGiftOverlay()
        }
        _uiState.update { state ->
            state.copy(
                config = state.config.copy(isGiftOverlayEnabled = nextEnabled),
                statusMessage = if (nextEnabled) "Overlay gift di video aktif" else "Overlay gift di video dimatikan"
            )
        }
    }

    fun openCameraEffectsSheet() {
        _uiState.update { it.copy(isCameraEffectsSheetOpen = true) }
    }

    fun closeCameraEffectsSheet() {
        _uiState.update { it.copy(isCameraEffectsSheetOpen = false) }
    }

    fun selectCameraEffect(effect: CameraEffect) {
        liveStreamManager.setCameraEffect(effect)
        val label = when (effect) {
            CameraEffect.NORMAL -> "Normal (Tanpa efek)"
            CameraEffect.BEAUTY -> "Beauty"
            CameraEffect.HORROR_DARK -> "Horor Gelap / Vignette"
            CameraEffect.SEPIA -> "Sepia"
            CameraEffect.BLACK_WHITE -> "Black & White"
            CameraEffect.GLITCH_NOISE -> "Glitch / Noise"
        }
        _uiState.update { state ->
            state.copy(
                activeCameraEffect = effect,
                statusMessage = "Efek kamera: $label"
            )
        }
    }

    fun simulateComment() {
        webSocketManager.simulateComment()
    }

    fun simulateGift() {
        webSocketManager.simulateGift()
    }

    fun simulateGiftRose() {
        webSocketManager.simulateGiftRose()
    }

    fun simulateJoin() {
        webSocketManager.simulateJoin()
    }

    fun simulateLike() {
        webSocketManager.simulateLike()
    }

    fun onGiftVideoFinished() {
        _uiState.update { state ->
            val nextVideo = state.giftVideoQueue.firstOrNull()
            val remaining = if (nextVideo != null) state.giftVideoQueue.drop(1) else emptyList()
            state.copy(
                currentGiftVideo = nextVideo,
                giftVideoQueue = remaining
            )
        }
    }

    fun openGiftMappingSheet() {
        _uiState.update { it.copy(isGiftMappingSheetOpen = true) }
    }

    fun closeGiftMappingSheet() {
        _uiState.update { it.copy(isGiftMappingSheetOpen = false) }
    }

    fun assignGiftVideo(giftName: String, uri: String?, label: String) {
        _uiState.update { state ->
            val updated = state.giftVideoMappings.map { item ->
                if (item.giftName.equals(giftName, ignoreCase = true)) {
                    item.copy(videoUri = uri, videoLabel = label)
                } else {
                    item
                }
            }
            state.copy(
                giftVideoMappings = updated,
                statusMessage = "Video untuk $giftName diperbarui"
            )
        }
    }

    fun addGiftMapping(giftName: String) {
        val clean = giftName.trim()
        if (clean.isBlank()) return
        _uiState.update { state ->
            val exists = state.giftVideoMappings.any { it.giftName.equals(clean, ignoreCase = true) }
            if (exists) {
                state.copy(statusMessage = "$clean sudah ada di daftar")
            } else {
                state.copy(
                    giftVideoMappings = state.giftVideoMappings + GiftVideoMapping(
                        giftName = clean,
                        videoUri = null,
                        videoLabel = "Belum ada file video"
                    )
                )
            }
        }
    }

    // --- Natural AI Voice / TTS & Audio Mixer ---

    fun toggleTtsGreeting(enabled: Boolean) {
        webGamePrefs.setTtsGreetingEnabled(enabled)
        eventRuntime.updateTtsToggles(greetingEnabled = enabled)
        _uiState.update {
            it.copy(
                isTtsGreetingEnabled = enabled,
                statusMessage = if (enabled) "Auto-greeting suara aktif" else "Auto-greeting suara dimatikan"
            )
        }
    }

    fun toggleTtsGift(enabled: Boolean) {
        webGamePrefs.setTtsGiftEnabled(enabled)
        eventRuntime.updateTtsToggles(giftEnabled = enabled)
        _uiState.update {
            it.copy(
                isTtsGiftEnabled = enabled,
                statusMessage = if (enabled) "Ucapan gift/GIF TTS aktif" else "Ucapan gift/GIF TTS dimatikan"
            )
        }
    }

    fun toggleTtsChatReply(enabled: Boolean) {
        webGamePrefs.setTtsChatReplyEnabled(enabled)
        eventRuntime.updateTtsToggles(chatReplyEnabled = enabled)
        _uiState.update {
            it.copy(
                isTtsChatReplyEnabled = enabled,
                statusMessage = if (enabled) "Balas komen AI/Smart Reply aktif" else "Balas komen AI/Smart Reply dimatikan"
            )
        }
    }

    fun toggleTtsReadComment(enabled: Boolean) {
        webGamePrefs.setTtsReadCommentEnabled(enabled)
        eventRuntime.updateTtsToggles(readCommentEnabled = enabled)
        _uiState.update {
            it.copy(
                isTtsReadCommentEnabled = enabled,
                statusMessage = if (enabled) "Baca komen TTS aktif" else "Baca komen TTS dimatikan"
            )
        }
    }

    fun toggleTtsCta(enabled: Boolean) {
        webGamePrefs.setTtsCtaEnabled(enabled)
        eventRuntime.updateTtsToggles(ctaEnabled = enabled)
        _uiState.update {
            it.copy(
                isTtsCtaEnabled = enabled,
                statusMessage = if (enabled) "CTA Tap Layar & Follow aktif" else "CTA Tap Layar & Follow dimatikan"
            )
        }
    }

    fun testCtaVoice() {
        eventRuntime.triggerManualCtaTest()
    }

    fun toggleNeuralTts(enabled: Boolean) {
        indonesianTtsManager.setNeuralTtsEnabled(enabled)
    }

    fun downloadNeuralTtsModel() = neuralTtsEngine.startModelDownload(forceRedownload = false)
    fun redownloadNeuralTtsModel() = neuralTtsEngine.startModelDownload(forceRedownload = true)
    fun cancelNeuralTtsDownload() = neuralTtsEngine.cancelModelDownload()
    fun deleteNeuralTtsModel() = neuralTtsEngine.deleteDownloadedModel()

    fun updateAudioMixer(bgmVolume: Float, sfxVolume: Float, ttsVolume: Float, isSoundMuted: Boolean) {
        val cleanBgm = bgmVolume.coerceIn(0f, 1f)
        val cleanSfx = sfxVolume.coerceIn(0f, 1f)
        val cleanTts = ttsVolume.coerceIn(0f, 1f)
        audioPrefs.edit()
            .putFloat(KEY_BGM_VOLUME, cleanBgm)
            .putFloat(KEY_SFX_VOLUME, cleanSfx)
            .putFloat(KEY_TTS_VOLUME, cleanTts)
            .putBoolean(KEY_SOUND_MUTED, isSoundMuted)
            .apply()
        _audioMixerState.value = AudioMixerUiState(
            bgmVolume = cleanBgm,
            sfxVolume = cleanSfx,
            ttsVolume = cleanTts,
            isMuted = isSoundMuted
        )
        indonesianTtsManager.setMuted(isSoundMuted)
        indonesianTtsManager.setTtsVolume(cleanTts)
        neuralTtsEngine.setMuted(isSoundMuted)
        neuralTtsEngine.setVolume(cleanTts)
    }

    fun updateNeuralTtsVolumeLive(volume: Float) {
        val clean = volume.coerceIn(0f, 1f)
        neuralTtsEngine.setVolume(clean)
        _audioMixerState.update { it.copy(ttsVolume = clean) }
    }

    fun testNeuralTtsVoice(volumeOverride: Float? = null) {
        indonesianTtsManager.speakTestVoice(volumeOverride = volumeOverride)
    }

    fun testAiVoice() {
        indonesianTtsManager.speakTestVoice()
    }

    private fun findMappingForGift(giftName: String): GiftVideoMapping? {
        val mappings = _uiState.value.giftVideoMappings
        return mappings.firstOrNull { it.giftName.equals(giftName, ignoreCase = true) }
            ?: if (giftName.equals("Mawar", ignoreCase = true)) {
                mappings.firstOrNull { it.giftName.equals("Rose", ignoreCase = true) }
            } else {
                null
            }
    }

    // --- Settings & WebSocket ---

    fun openSettings() {
        _uiState.update { it.copy(isSettingsSheetOpen = true) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(isSettingsSheetOpen = false) }
    }

    private fun loadLivePrefString(key: String, defaultValue: String): String {
        return if (livePrefs.contains(key)) {
            livePrefs.getString(key, defaultValue) ?: defaultValue
        } else {
            defaultValue
        }
    }

    fun onLiveSettingFieldChanged(field: LiveSettingField, value: String) {
        val prefKey = when (field) {
            LiveSettingField.RTMP_URL -> KEY_RTMP_URL
            LiveSettingField.STREAM_KEY -> KEY_STREAM_KEY
            LiveSettingField.TIKTOK_USERNAME -> KEY_TIKTOK_USERNAME
            LiveSettingField.WS_URL -> KEY_WS_URL
            LiveSettingField.OVERLAY_TEXT -> KEY_OVERLAY_TEXT
        }
        livePrefs.edit().putString(prefKey, value).apply()
        _uiState.update { state ->
            val updatedConfig = when (field) {
                LiveSettingField.RTMP_URL -> state.config.copy(rtmpUrl = value)
                LiveSettingField.STREAM_KEY -> state.config.copy(streamKey = value)
                LiveSettingField.TIKTOK_USERNAME -> state.config.copy(tiktokUsername = value)
                LiveSettingField.WS_URL -> state.config.copy(wsUrl = value)
                LiveSettingField.OVERLAY_TEXT -> state.config.copy(overlayText = value)
            }
            state.copy(config = updatedConfig)
        }
    }

    fun clearWebSocketLogs() {
        webSocketManager.clearLogs()
    }

    fun resetEventTelemetry() {
        eventRuntime.resetTelemetry()
    }

    fun saveSettings(
        rtmpUrl: String,
        streamKey: String,
        wsUrl: String,
        tiktokUsername: String,
        overlayText: String,
        connectWsNow: Boolean,
        gameModeEnabled: Boolean,
        floatingInteractionEnabled: Boolean
    ) {
        val cleanRtmpUrl = rtmpUrl.trim()
        val cleanStreamKey = streamKey.trim()
        val cleanWsUrl = wsUrl.trim()
        val cleanText = overlayText.ifBlank { DEFAULT_OVERLAY_TEXT }
        val cleanUsername = tiktokUsername.trim()
        val currentState = _uiState.value
        val desiredMode = when {
            gameModeEnabled -> StreamMode.GAME_SCREEN
            currentState.streamMode == StreamMode.GAME_SCREEN -> StreamMode.WEB_GAME
            else -> currentState.streamMode
        }
        val modeChanged = desiredMode != currentState.streamMode
        val isBroadcastActive = currentState.streamState == StreamConnectionState.LIVE ||
            currentState.streamState == StreamConnectionState.CONNECTING

        livePrefs.edit()
            .putString(KEY_RTMP_URL, cleanRtmpUrl)
            .putString(KEY_STREAM_KEY, cleanStreamKey)
            .putString(KEY_TIKTOK_USERNAME, cleanUsername)
            .putString(KEY_WS_URL, cleanWsUrl)
            .putString(KEY_OVERLAY_TEXT, cleanText)
            .putBoolean(KEY_FLOATING_INTERACTION, floatingInteractionEnabled)
            .apply()

        StreamStateBridge.updateFloatingInteractionEnabled(floatingInteractionEnabled)

        _uiState.update { state ->
            state.copy(
                config = state.config.copy(
                    rtmpUrl = cleanRtmpUrl,
                    streamKey = cleanStreamKey,
                    wsUrl = cleanWsUrl,
                    tiktokUsername = cleanUsername,
                    overlayText = cleanText,
                    isFloatingInteractionEnabled = floatingInteractionEnabled
                ),
                isSettingsSheetOpen = false,
                statusMessage = if (modeChanged && isBroadcastActive) {
                    "Pengaturan disimpan; hentikan siaran untuk mengganti mode"
                } else {
                    "Pengaturan disimpan"
                }
            )
        }

        if (modeChanged && !isBroadcastActive) {
            applyStreamMode(
                nextMode = desiredMode,
                customStatus = if (desiredMode == StreamMode.GAME_SCREEN) {
                    "Pengaturan disimpan • Mode Share Screen aktif"
                } else {
                    "Pengaturan disimpan • Mode Live Game Web aktif"
                }
            )
        }

        if (_uiState.value.config.isTextOverlayEnabled) {
            liveStreamManager.setTextOverlay(true, cleanText)
        }
        if (connectWsNow && cleanWsUrl.isNotBlank()) {
            webSocketManager.connect(cleanWsUrl, cleanUsername)
        }
        voiceRoomManager.updateBaseWsUrl(cleanWsUrl)
    }

    fun toggleVoiceRoomOpen(open: Boolean) {
        val baseWsUrl = _uiState.value.config.wsUrl
        voiceRoomManager.setRoomOpen(open, baseWsUrl)
    }

    fun toggleMuteVoiceSpeaker(peerId: String) {
        voiceRoomManager.toggleMuteSpeaker(peerId)
    }

    fun kickVoiceSpeaker(peerId: String) {
        voiceRoomManager.kickSpeaker(peerId)
    }

    fun connectWebSocket(wsUrl: String, tiktokUsername: String = _uiState.value.config.tiktokUsername) {
        val cleanWsUrl = wsUrl.trim()
        val cleanUsername = tiktokUsername.trim()
        livePrefs.edit()
            .putString(KEY_WS_URL, cleanWsUrl)
            .putString(KEY_TIKTOK_USERNAME, cleanUsername)
            .apply()
        _uiState.update { state ->
            state.copy(
                config = state.config.copy(
                    wsUrl = cleanWsUrl,
                    tiktokUsername = cleanUsername
                )
            )
        }
        webSocketManager.connect(cleanWsUrl, cleanUsername)
        voiceRoomManager.updateBaseWsUrl(cleanWsUrl)
    }

    fun disconnectWebSocket() {
        webSocketManager.disconnect()
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun toggleCleanScreenMode() {
        val next = !_uiState.value.isCleanScreenMode
        _uiState.update { state ->
            state.copy(
                isCleanScreenMode = next,
                statusMessage = if (next) {
                    getApplication<Application>().getString(R.string.msg_clean_screen_on)
                } else {
                    null
                }
            )
        }
    }

    fun setCleanScreenMode(enabled: Boolean) {
        _uiState.update { it.copy(isCleanScreenMode = enabled) }
    }

    private fun startLiveTimer() {
        liveTimerJob?.cancel()
        liveTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _uiState.update { it.copy(liveElapsedSeconds = it.liveElapsedSeconds + 1L) }
            }
        }
    }

    private fun resolveForwardedAvatar(
        username: String,
        uniqueId: String,
        incomingAvatar: String
    ): String {
        val cleanIncoming = incomingAvatar.trim()
        val normUser = username.trim().removePrefix("@").lowercase()
        val normUid = uniqueId.trim().removePrefix("@").lowercase()
        val configuredHost = _uiState.value.config.tiktokUsername.trim().removePrefix("@").lowercase()
        val isPlaceholder = cleanIncoming.contains("dicebear.com", ignoreCase = true)
        if (cleanIncoming.isNotBlank() && !isPlaceholder) {
            if (normUid.isNotBlank()) knownViewerAvatars[normUid] = cleanIncoming
            if (normUser.isNotBlank()) knownViewerAvatars[normUser] = cleanIncoming
            return cleanIncoming
        }
        val cached = (if (normUid.isNotBlank()) knownViewerAvatars[normUid] else null)
            ?: (if (normUser.isNotBlank()) knownViewerAvatars[normUser] else null)
        if (!cached.isNullOrBlank()) return cached
        val isHost = normUser == "deni.ginanjar" ||
            normUid == "deni.ginanjar" ||
            (configuredHost.isNotBlank() && (normUser == configuredHost || normUid == configuredHost))
        if (isHost) {
            val savedHost = _uiState.value.hostAvatarUrl.trim()
            if (savedHost.isNotBlank()) return savedHost
        }
        return cleanIncoming
    }

    private fun stopLiveTimer() {
        liveTimerJob?.cancel()
        liveTimerJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopLiveTimer()
        giftBannerJob?.cancel()
        joinBannerJob?.cancel()
        liveStreamManager.release()
        voiceRoomManager.release()
        StreamForegroundService.stop(getApplication())
        // Keep shared WebSocket + TTS alive when BackgroundTtsBridgeService is running!
        eventRuntime.onViewModelCleared()
    }

    private data class WsSnapshot(
        val comments: List<TikTokComment>,
        val wsStatus: WebSocketStatus,
        val viewers: Int,
        val likes: Int,
        val wsError: String?
    )

    companion object {
        private const val GIFT_DURATION_MS = 4000L
        private const val JOIN_BANNER_DURATION_MS = 3000L
        private const val WS_UI_THROTTLE_MS = 180L
        private const val AUDIO_PREFS_NAME = "denz_audio_prefs"
        private const val STUDIO_PREFS_NAME = "denz_studio_prefs"
        private const val LIVE_PREFS_NAME = "denz_live_prefs"
        private const val KEY_SHARE_SCREEN_ORIENTATION = "share_screen_orientation"
        private const val KEY_BGM_VOLUME = "bgm_volume"
        private const val KEY_SFX_VOLUME = "sfx_volume"
        private const val KEY_TTS_VOLUME = "tts_volume"
        private const val KEY_SOUND_MUTED = "sound_muted"
        private const val KEY_RTMP_URL = "rtmp_url"
        private const val KEY_STREAM_KEY = "stream_key"
        private const val KEY_TIKTOK_USERNAME = "tiktok_username"
        private const val KEY_WS_URL = "ws_url"
        private const val KEY_OVERLAY_TEXT = "overlay_text"
        private const val KEY_FLOATING_INTERACTION = "floating_interaction_enabled"
        private const val KEY_HOST_AVATAR_URL = "host_avatar_url"
        private const val DEFAULT_RTMP_URL = "rtmp://push.tiktokv.com/live/"
        private const val DEFAULT_STREAM_KEY = ""
        private const val DEFAULT_TIKTOK_USERNAME = "deni.ginanjar"
        private const val DEFAULT_WS_URL = "wss://tiktok-ws-bridge-production.up.railway.app"
        private const val DEFAULT_OVERLAY_TEXT = "DenzLiveStudio • LIVE"
    }
}
