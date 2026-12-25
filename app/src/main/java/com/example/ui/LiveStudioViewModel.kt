package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.IndonesianTtsManager
import com.example.audio.NeuralTtsEngine
import com.example.audio.NeuralTtsStatus
import com.example.game.RaceGameController
import com.example.game.RaceGameSettings
import com.example.game.RaceGameUiState
import com.example.game.RaceSoundEvent
import com.example.game.RaceSoundManager
import com.example.game.RaceStatus
import com.example.game.TugOfWarController
import com.example.game.TugOfWarUiState
import com.example.game.TugSoundEvent
import com.example.game.TugStatus
import com.example.game.TugTeam
import com.example.model.CameraEffect
import com.example.model.GiftVideoMapping
import com.example.model.LiveSettingField
import com.example.model.LiveStudioUiState
import com.example.model.QueuedGiftVideo
import com.example.model.ShareScreenOrientation
import com.example.model.StreamConnectionState
import com.example.model.StreamMode
import com.example.model.TikTokLikeEvent
import com.example.network.TikTokWebSocketManager
import com.example.overlay.FloatingOverlayService
import com.example.stream.LiveStreamManager
import com.example.stream.ScreenCaptureService
import com.example.stream.StreamForegroundService
import com.example.stream.StreamStateBridge
import com.example.voice.VoiceRoomManager
import com.example.voice.VoiceRoomUiState
import com.pedro.library.view.OpenGlView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LiveStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val webSocketManager = TikTokWebSocketManager()
    private val neuralTtsEngine = NeuralTtsEngine(application.applicationContext)
    private val indonesianTtsManager = IndonesianTtsManager(application.applicationContext, neuralTtsEngine)
    private val raceGameController = RaceGameController(viewModelScope)
    private val tugOfWarController = TugOfWarController(viewModelScope)
    private val raceSoundManager = RaceSoundManager(application.applicationContext)
    private val voiceRoomManager = VoiceRoomManager(application.applicationContext)

    private val _uiState = MutableStateFlow(LiveStudioUiState())
    val uiState: StateFlow<LiveStudioUiState> = _uiState.asStateFlow()
    val raceGameState: StateFlow<RaceGameUiState> = raceGameController.state
    val tugOfWarState: StateFlow<TugOfWarUiState> = tugOfWarController.state
    val neuralTtsStatus: StateFlow<NeuralTtsStatus> = neuralTtsEngine.status
    val voiceRoomState: StateFlow<VoiceRoomUiState> = voiceRoomManager.state
    val likeEvents: SharedFlow<TikTokLikeEvent> = webSocketManager.likeEvents

    private var giftBannerJob: Job? = null
    private var joinBannerJob: Job? = null
    private var liveTimerJob: Job? = null
    private val knownViewerAvatars = mutableMapOf<String, String>()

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
        },
        onBitrateUpdated = { kbps ->
            _uiState.update { it.copy(bitrateKbps = kbps) }
        },
        onResolutionChanged = { resLabel ->
            _uiState.update { it.copy(resolutionLabel = resLabel) }
        }
    )

    private val audioPrefs = application.applicationContext.getSharedPreferences(
        RACE_AUDIO_PREFS_NAME,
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
                shareScreenOrientation = savedOrientation,
                resolutionLabel = if (state.streamMode == StreamMode.GAME_SCREEN) {
                    savedOrientation.resolutionLabel
                } else {
                    state.resolutionLabel
                }
            )
        }
        voiceRoomManager.updateBaseWsUrl(savedWsUrl)

        val savedBgm = audioPrefs.getFloat(KEY_BGM_VOLUME, 0.35f).coerceIn(0f, 1f)
        val savedSfx = audioPrefs.getFloat(KEY_SFX_VOLUME, 0.65f).coerceIn(0f, 1f)
        val savedTts = audioPrefs.getFloat(KEY_TTS_VOLUME, 0.80f).coerceIn(0f, 1f)
        val savedMuted = audioPrefs.getBoolean(KEY_SOUND_MUTED, false)
        val savedShowComments = audioPrefs.getBoolean(KEY_RACE_SHOW_COMMENTS_PANEL, true)
        raceGameController.setInitialAudioSettings(
            bgmVolume = savedBgm,
            sfxVolume = savedSfx,
            ttsVolume = savedTts,
            isSoundMuted = savedMuted,
            showCommentsPanel = savedShowComments
        )
        tugOfWarController.setInitialSoundMuted(savedMuted)
        val savedHostAvatarUrl = loadLivePrefString(KEY_HOST_AVATAR_URL, "")
        if (savedHostAvatarUrl.isNotBlank()) {
            _uiState.update { it.copy(hostAvatarUrl = savedHostAvatarUrl) }
            raceGameController.updateHostAvatar(savedHostAvatarUrl)
            tugOfWarController.updateHostAvatar(savedHostAvatarUrl)
        }
        neuralTtsEngine.setVolume(savedTts)
        neuralTtsEngine.setMuted(savedMuted)
        indonesianTtsManager.setCommentaryMuted(savedMuted)

        viewModelScope.launch {
            webSocketManager.hostAvatarUrl.collect { avatarUrl ->
                val clean = avatarUrl.trim()
                if (clean.isNotBlank()) {
                    livePrefs.edit().putString(KEY_HOST_AVATAR_URL, clean).apply()
                    _uiState.update { it.copy(hostAvatarUrl = clean) }
                    raceGameController.updateHostAvatar(clean)
                    tugOfWarController.updateHostAvatar(clean)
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
                // Throttle pembaruan UI klasemen/komentar maksimal ~180ms saat banjir event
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
                val resolvedAvatar = resolveForwardedAvatar(gift.username, gift.uniqueId, gift.avatarUrl)
                val resolvedGift = if (resolvedAvatar != gift.avatarUrl) gift.copy(avatarUrl = resolvedAvatar) else gift
                raceGameController.onGift(
                    username = resolvedGift.username,
                    avatarUrl = resolvedAvatar,
                    giftName = giftName,
                    uniqueId = resolvedGift.uniqueId,
                    coinValue = resolvedGift.coinValue
                )
                tugOfWarController.onGift(
                    username = resolvedGift.username,
                    avatarUrl = resolvedAvatar,
                    giftName = giftName,
                    uniqueId = resolvedGift.uniqueId,
                    coinValue = resolvedGift.coinValue
                )
                val mapping = findMappingForGift(giftName)
                val queuedVideo = QueuedGiftVideo(
                    giftName = giftName,
                    username = gift.username,
                    videoUri = mapping?.videoUri
                )

                val isGameOverlayActive = _uiState.value.streamMode == StreamMode.GAME_SCREEN &&
                    (_uiState.value.streamState == StreamConnectionState.LIVE ||
                        _uiState.value.streamState == StreamConnectionState.CONNECTING)

                if (isGameOverlayActive) {
                    StreamStateBridge.emitQueuedGiftVideo(queuedVideo)
                } else {
                    _uiState.update { state ->
                        val shouldEnqueue = state.currentGiftVideo != null
                        state.copy(
                            activeGiftEvent = gift,
                            currentGiftVideo = if (shouldEnqueue) state.currentGiftVideo else queuedVideo,
                            giftVideoQueue = if (shouldEnqueue) state.giftVideoQueue + queuedVideo else state.giftVideoQueue
                        )
                    }
                }

                if (_uiState.value.streamMode == StreamMode.CAMERA &&
                    _uiState.value.config.isGiftOverlayEnabled
                ) {
                    liveStreamManager.showGiftOverlay(
                        username = gift.username,
                        giftName = giftName,
                        durationMs = GIFT_DURATION_MS
                    )
                }

                giftBannerJob = launch {
                    delay(GIFT_DURATION_MS)
                    _uiState.update { it.copy(activeGiftEvent = null) }
                }
            }
        }

        viewModelScope.launch(Dispatchers.Default) {
            webSocketManager.joinEvents.collect { joinEvent ->
                joinBannerJob?.cancel()
                val resolvedAvatar = resolveForwardedAvatar(joinEvent.username, joinEvent.uniqueId, joinEvent.avatarUrl)
                raceGameController.onJoin(
                    username = joinEvent.username,
                    avatarUrl = resolvedAvatar,
                    uniqueId = joinEvent.uniqueId
                )
                tugOfWarController.onJoin(
                    username = joinEvent.username,
                    avatarUrl = resolvedAvatar,
                    uniqueId = joinEvent.uniqueId
                )
                _uiState.update {
                    it.copy(
                        activeJoinGreeting = joinEvent.username,
                        activeJoinAvatarUrl = resolvedAvatar
                    )
                }
                if (_uiState.value.isTtsGreetingEnabled) {
                    val inTribune = raceGameController.isUserInTribune(joinEvent.username, joinEvent.uniqueId)
                    if (inTribune) {
                        indonesianTtsManager.speakTribuneWelcomeBackIfAllowed(joinEvent.username)
                    } else {
                        indonesianTtsManager.speakGreetingIfAllowed(joinEvent.username)
                    }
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
                raceGameController.onChat(
                    username = chatEvent.username,
                    avatarUrl = resolvedAvatar,
                    uniqueId = chatEvent.uniqueId,
                    comment = chatEvent.comment
                )
                tugOfWarController.onChat(
                    username = chatEvent.username,
                    avatarUrl = resolvedAvatar,
                    uniqueId = chatEvent.uniqueId,
                    comment = chatEvent.comment
                )
            }
        }

        viewModelScope.launch(Dispatchers.Default) {
            webSocketManager.followEvents.collect { followEvent ->
                val resolvedAvatar = resolveForwardedAvatar(followEvent.username, followEvent.uniqueId, followEvent.avatarUrl)
                raceGameController.onFollow(
                    username = followEvent.username,
                    avatarUrl = resolvedAvatar,
                    uniqueId = followEvent.uniqueId
                )
            }
        }

        viewModelScope.launch(Dispatchers.Default) {
            webSocketManager.likeEvents.collect { likeEvent ->
                val resolvedAvatar = resolveForwardedAvatar(likeEvent.username, likeEvent.uniqueId, likeEvent.avatarUrl)
                raceGameController.onLike(
                    username = likeEvent.username,
                    count = likeEvent.count,
                    avatarUrl = resolvedAvatar,
                    uniqueId = likeEvent.uniqueId
                )
                tugOfWarController.onLike(
                    username = likeEvent.username,
                    count = likeEvent.count,
                    avatarUrl = resolvedAvatar,
                    uniqueId = likeEvent.uniqueId
                )
            }
        }

        viewModelScope.launch {
            StreamStateBridge.screenStreamState.collect { screenState ->
                if (_uiState.value.streamMode != StreamMode.GAME_SCREEN) return@collect
                val wasActive = _uiState.value.streamState == StreamConnectionState.LIVE ||
                    _uiState.value.streamState == StreamConnectionState.CONNECTING
                when (screenState) {
                    StreamConnectionState.LIVE -> {
                        webSocketManager.setLiveActive(true)
                        startLiveTimer()
                    }
                    StreamConnectionState.OFFLINE, StreamConnectionState.ERROR -> {
                        webSocketManager.setLiveActive(false)
                        stopLiveTimer()
                        FloatingOverlayService.stop(getApplication())
                        // Jaga koneksi WebSocket TikTok tetap hidup agar komentar/member/gift tetap masuk ke game
                        if (wasActive && screenState == StreamConnectionState.OFFLINE) {
                            // Hanya tampilkan status bila layanan berhenti; WS diputus eksplisit oleh tombol STOP
                        }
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
            }
        }

        viewModelScope.launch {
            StreamStateBridge.screenBitrateKbps.collect { kbps ->
                if (_uiState.value.streamMode == StreamMode.GAME_SCREEN) {
                    _uiState.update { it.copy(bitrateKbps = kbps) }
                }
            }
        }

        viewModelScope.launch {
            StreamStateBridge.screenResolution.collect { res ->
                if (_uiState.value.streamMode == StreamMode.GAME_SCREEN) {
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

        viewModelScope.launch {
            raceGameController.soundEvents.collect { event ->
                val hasWinnerCommentaryComing = event == RaceSoundEvent.RaceFinished &&
                    raceGameController.state.value.results.isNotEmpty() &&
                    !raceGameController.state.value.settings.isSoundMuted
                raceSoundManager.handleEvent(
                    event = event,
                    duckForTts = indonesianTtsManager.hasQueuedOrSpeaking() || hasWinnerCommentaryComing
                )
            }
        }

        viewModelScope.launch {
            raceGameController.commentaryEvents.collect { event ->
                val raceState = raceGameController.state.value
                indonesianTtsManager.speakRaceCommentary(
                    event = event,
                    isMuted = raceState.settings.isSoundMuted
                )
            }
        }

        viewModelScope.launch {
            tugOfWarController.soundEvents.collect { event ->
                val mapped = when (event) {
                    TugSoundEvent.CountdownBeep -> RaceSoundEvent.CountdownBeep
                    TugSoundEvent.CountdownGo -> RaceSoundEvent.CountdownGo
                    TugSoundEvent.TeamPullBoost -> RaceSoundEvent.BoostPowerUp
                    TugSoundEvent.NearBoundaryTension -> RaceSoundEvent.FinalStretch
                    TugSoundEvent.GiftPowerBurst -> RaceSoundEvent.LeaderOvertake
                    TugSoundEvent.MatchVictory -> RaceSoundEvent.RaceFinished
                }
                val isVictory = event == TugSoundEvent.MatchVictory
                raceSoundManager.handleEvent(
                    event = mapped,
                    duckForTts = indonesianTtsManager.hasQueuedOrSpeaking() || isVictory
                )
            }
        }

        viewModelScope.launch {
            tugOfWarController.commentaryEvents.collect { event ->
                val tugState = tugOfWarController.state.value
                indonesianTtsManager.speakTugOfWarCommentary(
                    event = event,
                    isMuted = tugState.isSoundMuted
                )
            }
        }

        viewModelScope.launch {
            combine(raceGameController.state, tugOfWarController.state) { raceState, tugState ->
                raceState to tugState
            }.collect { (raceState, tugState) ->
                val activeMuted = if (tugState.isGameModeVisible) {
                    tugState.isSoundMuted
                } else {
                    raceState.settings.isSoundMuted
                }
                indonesianTtsManager.setCommentaryMuted(activeMuted)
                neuralTtsEngine.setMuted(activeMuted)
                neuralTtsEngine.setVolume(raceState.settings.ttsVolume)
                val shouldPlayBgm =
                    (raceState.isGameModeVisible && raceState.status == RaceStatus.RUNNING) ||
                        (tugState.isGameModeVisible && tugState.status == TugStatus.RUNNING)
                raceSoundManager.updateAudioState(
                    bgmVolume = raceState.settings.bgmVolume,
                    sfxVolume = raceState.settings.sfxVolume,
                    isMuted = activeMuted,
                    shouldPlayBgm = shouldPlayBgm
                )
            }
        }
    }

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
        raceSoundManager.onHostResume()
        if (_uiState.value.streamMode == StreamMode.CAMERA) {
            liveStreamManager.onHostResume()
        }
    }

    fun onHostPause() {
        raceSoundManager.onHostPause()
        if (_uiState.value.streamMode == StreamMode.CAMERA) {
            liveStreamManager.onHostPause()
        }
    }

    fun toggleStreamMode() {
        val current = _uiState.value
        if (current.streamState == StreamConnectionState.LIVE ||
            current.streamState == StreamConnectionState.CONNECTING
        ) {
            _uiState.update {
                it.copy(statusMessage = "Hentikan siaran terlebih dahulu sebelum ganti mode")
            }
            return
        }

        val nextMode = if (current.streamMode == StreamMode.CAMERA) {
            StreamMode.GAME_SCREEN
        } else {
            StreamMode.CAMERA
        }
        applyStreamMode(
            nextMode = nextMode,
            customStatus = if (nextMode == StreamMode.GAME_SCREEN) {
                "Mode Game (Share Screen) aktif"
            } else {
                "Mode Kamera aktif"
            }
        )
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
        if (nextMode == StreamMode.GAME_SCREEN) {
            liveStreamManager.onHostPause()
            val selectedOrientation = _uiState.value.shareScreenOrientation
            StreamStateBridge.updateScreenResolution(selectedOrientation.resolutionLabel)
            _uiState.update {
                it.copy(
                    streamMode = StreamMode.GAME_SCREEN,
                    resolutionLabel = selectedOrientation.resolutionLabel,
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

    fun startGameModeLive(resultCode: Int, projectionData: Intent) {
        val cfg = _uiState.value.config
        val fullUrl = cfg.buildFullRtmpUrl()
        val app = getApplication<Application>()
        StreamStateBridge.updateFloatingInteractionEnabled(cfg.isFloatingInteractionEnabled)
        val selectedOrientation = _uiState.value.shareScreenOrientation
        val isLandscapeCapture = selectedOrientation.isLandscape
        val targetRes = selectedOrientation.resolutionLabel
        StreamStateBridge.updateScreenResolution(targetRes)
        _uiState.update {
            it.copy(
                streamState = StreamConnectionState.CONNECTING,
                resolutionLabel = targetRes,
                statusMessage = app.getString(R.string.msg_game_mode_active)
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
        FloatingOverlayService.start(app)
        webSocketManager.setLiveActive(true)
        autoConnectTikTokWebSocket()
    }

    fun stopGameModeLive() {
        val app = getApplication<Application>()
        webSocketManager.setLiveActive(false)
        ScreenCaptureService.stop(app)
        FloatingOverlayService.stop(app)
        webSocketManager.disconnect()
        stopLiveTimer()
        _uiState.update {
            it.copy(
                streamState = StreamConnectionState.OFFLINE,
                config = it.config.copy(isLive = false),
                bitrateKbps = 0,
                liveElapsedSeconds = 0L,
                statusMessage = "Siaran Game & koneksi TikTok dihentikan"
            )
        }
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
        val raceState = raceGameController.state.value
        if (raceState.isGameModeVisible &&
            raceState.status == RaceStatus.RUNNING &&
            raceState.participants.isNotEmpty()
        ) {
            raceGameController.simulateTapLikeForRandom()
        }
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

    fun toggleTtsGreeting(enabled: Boolean) {
        _uiState.update {
            it.copy(
                isTtsGreetingEnabled = enabled,
                statusMessage = if (enabled) "Auto-greeting suara aktif" else "Auto-greeting suara dimatikan"
            )
        }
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
        val desiredMode = if (gameModeEnabled) StreamMode.GAME_SCREEN else StreamMode.CAMERA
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
                    "Pengaturan disimpan • Mode Game aktif"
                } else {
                    "Pengaturan disimpan • Mode Kamera aktif"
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

    fun toggleRaceGameVisibility() {
        val willBeVisible = !raceGameController.state.value.isGameModeVisible
        if (willBeVisible) {
            tugOfWarController.setGameVisible(false)
        }
        raceGameController.setGameVisible(willBeVisible)
        _uiState.update { state ->
            val updatedRes = if (state.streamMode == StreamMode.GAME_SCREEN &&
                state.streamState == StreamConnectionState.OFFLINE
            ) {
                state.shareScreenOrientation.resolutionLabel
            } else {
                state.resolutionLabel
            }
            state.copy(
                isCleanScreenMode = willBeVisible,
                resolutionLabel = updatedRes
            )
        }
    }

    fun toggleTugOfWarGameVisibility() {
        val willBeVisible = !tugOfWarController.state.value.isGameModeVisible
        if (willBeVisible) {
            raceGameController.setGameVisible(false)
        }
        tugOfWarController.setGameVisible(willBeVisible)
        _uiState.update { state ->
            val updatedRes = if (state.streamMode == StreamMode.GAME_SCREEN &&
                state.streamState == StreamConnectionState.OFFLINE
            ) {
                state.shareScreenOrientation.resolutionLabel
            } else {
                state.resolutionLabel
            }
            state.copy(
                isCleanScreenMode = willBeVisible,
                resolutionLabel = updatedRes
            )
        }
    }

    fun startTugOfWarMatch() = tugOfWarController.startMatch()
    fun resetTugOfWarSession() = tugOfWarController.resetSession()
    fun startNewTugOfWarRound() = tugOfWarController.startNewRound()
    fun toggleTugOfWarTestPanel() = tugOfWarController.toggleTestPanel()
    fun toggleTugOfWarSoundMute() {
        val isMuted = tugOfWarController.toggleSoundMute()
        audioPrefs.edit().putBoolean(KEY_SOUND_MUTED, isMuted).apply()
        indonesianTtsManager.setCommentaryMuted(isMuted)
        neuralTtsEngine.setMuted(isMuted)
    }
    fun simulateTugPullRed() = tugOfWarController.simulatePull(TugTeam.RED)
    fun simulateTugPullBlue() = tugOfWarController.simulatePull(TugTeam.BLUE)
    fun simulateTugGiftRed() = tugOfWarController.simulateGiftBurst(TugTeam.RED)
    fun simulateTugGiftBlue() = tugOfWarController.simulateGiftBurst(TugTeam.BLUE)
    fun simulateTugJoinCrowd() = tugOfWarController.simulateJoinCrowd()

    fun toggleRaceTestPanel() = raceGameController.toggleTestPanel()
    fun toggleRaceLeaderboardTicker() = raceGameController.toggleLeaderboardTicker()
    fun toggleRaceCommentsPanel() {
        val isNowShown = raceGameController.toggleCommentsPanel()
        audioPrefs.edit().putBoolean(KEY_RACE_SHOW_COMMENTS_PANEL, isNowShown).apply()
    }
    fun toggleRaceAutoTapTest() = raceGameController.toggleAutoTapTest()
    fun toggleRaceSoundMute() {
        raceGameController.toggleSoundMute()
        val isMuted = raceGameController.state.value.settings.isSoundMuted
        audioPrefs.edit().putBoolean(KEY_SOUND_MUTED, isMuted).apply()
        indonesianTtsManager.setCommentaryMuted(isMuted)
        neuralTtsEngine.setMuted(isMuted)
    }
    fun toggleNeuralTts(enabled: Boolean) = indonesianTtsManager.setNeuralTtsEnabled(enabled)
    fun downloadNeuralTtsModel() = neuralTtsEngine.startModelDownload(forceRedownload = false)
    fun redownloadNeuralTtsModel() = neuralTtsEngine.startModelDownload(forceRedownload = true)
    fun cancelNeuralTtsDownload() = neuralTtsEngine.cancelModelDownload()
    fun deleteNeuralTtsModel() = neuralTtsEngine.deleteDownloadedModel()
    fun updateNeuralTtsVolumeLive(volume: Float) {
        val cleanTts = volume.coerceIn(0f, 1f)
        audioPrefs.edit().putFloat(KEY_TTS_VOLUME, cleanTts).apply()
        indonesianTtsManager.setTtsVolume(cleanTts)
    }
    fun updateAudioMixer(
        bgmVolume: Float,
        sfxVolume: Float,
        ttsVolume: Float,
        isSoundMuted: Boolean
    ) {
        val cleanBgm = bgmVolume.coerceIn(0f, 1f)
        val cleanSfx = sfxVolume.coerceIn(0f, 1f)
        val cleanTts = ttsVolume.coerceIn(0f, 1f)
        audioPrefs.edit()
            .putFloat(KEY_BGM_VOLUME, cleanBgm)
            .putFloat(KEY_SFX_VOLUME, cleanSfx)
            .putFloat(KEY_TTS_VOLUME, cleanTts)
            .putBoolean(KEY_SOUND_MUTED, isSoundMuted)
            .apply()
        indonesianTtsManager.setTtsVolume(cleanTts)
        neuralTtsEngine.setMuted(isSoundMuted)
        indonesianTtsManager.setCommentaryMuted(isSoundMuted)
        val currentRaceSettings = raceGameController.state.value.settings
        raceGameController.saveSettings(
            currentRaceSettings.copy(
                bgmVolume = cleanBgm,
                sfxVolume = cleanSfx,
                ttsVolume = cleanTts,
                isSoundMuted = isSoundMuted
            )
        )
        if (tugOfWarController.state.value.isSoundMuted != isSoundMuted) {
            tugOfWarController.toggleSoundMute()
        }
    }
    fun testNeuralTtsVoice(volume: Float) {
        val cleanTts = volume.coerceIn(0f, 1f)
        audioPrefs.edit().putFloat(KEY_TTS_VOLUME, cleanTts).apply()
        indonesianTtsManager.setTtsVolume(cleanTts)
        neuralTtsEngine.speakTestVoice(volumeOverride = cleanTts)
    }
    fun toggleRaceRegistrationMode() = raceGameController.toggleRegistrationMode()

    fun startRaceGame() {
        raceGameController.startRace()
        if (raceGameController.state.value.isGameModeVisible) {
            _uiState.update { it.copy(isCleanScreenMode = true) }
        }
    }

    fun resetRaceGame() = raceGameController.resetRace()
    fun startNewRaceRound() = raceGameController.startNewRound()
    fun openRaceGameSettings() = raceGameController.openSettings()
    fun closeRaceGameSettings() = raceGameController.closeSettings()
    fun saveRaceGameSettings(settings: RaceGameSettings) {
        val cleanBgm = settings.bgmVolume.coerceIn(0f, 1f)
        val cleanSfx = settings.sfxVolume.coerceIn(0f, 1f)
        val cleanTts = settings.ttsVolume.coerceIn(0f, 1f)
        audioPrefs.edit()
            .putFloat(KEY_BGM_VOLUME, cleanBgm)
            .putFloat(KEY_SFX_VOLUME, cleanSfx)
            .putFloat(KEY_TTS_VOLUME, cleanTts)
            .putBoolean(KEY_SOUND_MUTED, settings.isSoundMuted)
            .putBoolean(KEY_RACE_SHOW_COMMENTS_PANEL, settings.showCommentsPanel)
            .apply()
        indonesianTtsManager.setTtsVolume(cleanTts)
        neuralTtsEngine.setMuted(settings.isSoundMuted)
        indonesianTtsManager.setCommentaryMuted(settings.isSoundMuted)
        raceGameController.saveSettings(
            settings.copy(
                bgmVolume = cleanBgm,
                sfxVolume = cleanSfx,
                ttsVolume = cleanTts
            )
        )
    }
    fun simulateRaceFollowOnly() = raceGameController.simulateFollowOnly()
    fun simulateRaceRunnerJoin() = raceGameController.simulateRunnerJoin()
    fun simulateRaceTapLike() = raceGameController.simulateTapLikeForRandom()
    fun tapRaceTrackLeader() = raceGameController.onTapTrackLeader()
    fun simulateRaceBoost1() = raceGameController.simulateBoost1ForLeader()
    fun simulateRaceBoost2() = raceGameController.simulateBoost2ForTrailing()
    fun simulateRaceRocket() = raceGameController.simulateRocketAttack()
    fun simulateRaceFinish() = raceGameController.simulateFinishRace()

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
        raceGameController.clear()
        tugOfWarController.clear()
        raceSoundManager.release()
        indonesianTtsManager.shutdown()
        liveStreamManager.release()
        voiceRoomManager.release()
        webSocketManager.release()
        StreamForegroundService.stop(getApplication())
    }

    private data class WsSnapshot(
        val comments: List<com.example.model.TikTokComment>,
        val wsStatus: com.example.model.WebSocketStatus,
        val viewers: Int,
        val likes: Int,
        val wsError: String?
    )

    companion object {
        private const val GIFT_DURATION_MS = 4000L
        private const val JOIN_BANNER_DURATION_MS = 3000L
        private const val WS_UI_THROTTLE_MS = 180L
        private const val RACE_AUDIO_PREFS_NAME = "denz_race_audio_prefs"
        private const val STUDIO_PREFS_NAME = "denz_studio_prefs"
        private const val LIVE_PREFS_NAME = "denz_live_prefs"
        private const val KEY_SHARE_SCREEN_ORIENTATION = "share_screen_orientation"
        private const val KEY_BGM_VOLUME = "bgm_volume"
        private const val KEY_SFX_VOLUME = "sfx_volume"
        private const val KEY_TTS_VOLUME = "tts_volume"
        private const val KEY_SOUND_MUTED = "sound_muted"
        private const val KEY_RACE_SHOW_COMMENTS_PANEL = "race_show_comments_panel"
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
