package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Host receive-only WebRTC & WebSocket signaling manager for `/voice-ws`.
 * Isolated from TikTokWebSocketManager so TikTok Live chat/gift/like events are untouched.
 */
class VoiceRoomManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .pingInterval(20, TimeUnit.SECONDS)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val _state = MutableStateFlow(VoiceRoomUiState())
    val state: StateFlow<VoiceRoomUiState> = _state.asStateFlow()

    private val connectionLock = Any()

    @Volatile
    private var voiceSocket: WebSocket? = null

    @Volatile
    private var isRoomOpenDesired = false

    @Volatile
    private var activeVoiceWsUrl: String = ""

    @Volatile
    private var activeVoiceWebUrl: String = ""

    private var socketGeneration: Long = 0L
    private var reconnectAttempt: Int = 0
    private var reconnectJob: Job? = null
    private var statsJob: Job? = null

    private var factoryInitLock = Any()

    @Volatile
    private var peerConnectionFactory: PeerConnectionFactory? = null

    @Volatile
    private var audioDeviceModule: JavaAudioDeviceModule? = null

    private val peerSessions = ConcurrentHashMap<String, PeerSession>()

    private class PeerSession(
        val peerId: String,
        @Volatile var username: String,
        val peerConnection: PeerConnection,
        @Volatile var remoteAudioTrack: AudioTrack? = null,
        @Volatile var remoteDescriptionSet: Boolean = false,
        val pendingRemoteCandidates: MutableList<IceCandidate> = mutableListOf(),
        @Volatile var lastSpeakingAtMs: Long = 0L,
        @Volatile var smoothedLevel: Float = 0f,
        @Volatile var lastTotalAudioEnergy: Double = 0.0,
        @Volatile var lastStatsTimestampMs: Long = 0L
    )

    fun setRoomOpen(open: Boolean, baseWsUrl: String) {
        if (open) {
            openRoom(baseWsUrl)
        } else {
            closeRoom()
        }
    }

    fun updateBaseWsUrl(baseWsUrl: String) {
        val webUrl = deriveVoiceWebUrl(baseWsUrl)
        activeVoiceWebUrl = webUrl
        _state.update { it.copy(voiceWebUrl = webUrl) }
    }

    fun openRoom(baseWsUrl: String) {
        val voiceWsUrl = deriveVoiceWsUrl(baseWsUrl)
        val voiceWebUrl = deriveVoiceWebUrl(baseWsUrl)
        if (voiceWsUrl.isBlank()) {
            _state.update {
                it.copy(
                    isRoomOpen = false,
                    connectionStatus = VoiceConnectionStatus.ERROR,
                    errorMessage = "URL server Railway belum diatur"
                )
            }
            return
        }

        val shouldConnect = synchronized(connectionLock) {
            val sameUrl = voiceWsUrl.equals(activeVoiceWsUrl, ignoreCase = true)
            val alreadyActive = isRoomOpenDesired && sameUrl && voiceSocket != null
            isRoomOpenDesired = true
            activeVoiceWsUrl = voiceWsUrl
            activeVoiceWebUrl = voiceWebUrl
            reconnectAttempt = 0
            reconnectJob?.cancel()
            reconnectJob = null
            !alreadyActive
        }

        _state.update {
            it.copy(
                isRoomOpen = true,
                voiceWebUrl = voiceWebUrl,
                errorMessage = null,
                connectionStatus = if (shouldConnect) VoiceConnectionStatus.CONNECTING else it.connectionStatus
            )
        }

        if (shouldConnect) {
            ensurePeerConnectionFactory()
            openSignalingSocket(voiceWsUrl, isReconnect = false)
            startStatsPollingLoop()
        } else {
            sendWsJson(JSONObject().put("type", "set-room-open").put("open", true))
        }
    }

    fun closeRoom() {
        val existingSocket = synchronized(connectionLock) {
            isRoomOpenDesired = false
            socketGeneration++
            reconnectAttempt = 0
            reconnectJob?.cancel()
            reconnectJob = null
            val prev = voiceSocket
            voiceSocket = null
            prev
        }

        // Tell the Railway server to close the voice room for new browser joiners
        if (existingSocket != null) {
            runCatching {
                existingSocket.send(JSONObject().put("type", "set-room-open").put("open", false).toString())
            }
            runCatching { existingSocket.close(1000, "Host closed voice room") }
            runCatching { existingSocket.cancel() }
        }

        stopStatsPollingLoop()
        disposeAllPeers()

        _state.update {
            it.copy(
                isRoomOpen = false,
                connectionStatus = VoiceConnectionStatus.CLOSED,
                speakers = emptyList(),
                activeSpeakerName = null,
                errorMessage = null
            )
        }
    }

    fun toggleMuteSpeaker(peerId: String) {
        val target = _state.value.speakers.firstOrNull { it.peerId == peerId } ?: return
        setSpeakerMuted(peerId, !target.mutedByHost)
    }

    fun setSpeakerMuted(peerId: String, muted: Boolean) {
        val session = peerSessions[peerId]
        val currentSpeaker = _state.value.speakers.firstOrNull { it.peerId == peerId }
        val effectiveMuted = muted || (currentSpeaker?.selfMuted == true)
        session?.remoteAudioTrack?.let { track ->
            runCatching {
                track.setEnabled(!effectiveMuted)
                track.setVolume(if (effectiveMuted) 0.0 else 1.0)
            }
        }
        if (muted && session != null) {
            session.smoothedLevel = 0f
            session.lastSpeakingAtMs = 0L
        }

        _state.update { current ->
            val updated = current.speakers.map { sp ->
                if (sp.peerId == peerId) {
                    sp.copy(
                        mutedByHost = muted,
                        audioLevel = if (muted) 0f else sp.audioLevel,
                        isSpeaking = if (muted) false else sp.isSpeaking
                    )
                } else {
                    sp
                }
            }
            current.copy(
                speakers = updated,
                activeSpeakerName = pickActiveSpeakerName(updated)
            )
        }

        sendWsJson(
            JSONObject()
                .put("type", "mute")
                .put("targetPeerId", peerId)
                .put("muted", muted)
        )
    }

    fun kickSpeaker(peerId: String) {
        sendWsJson(
            JSONObject()
                .put("type", "kick")
                .put("targetPeerId", peerId)
        )
        disposePeer(peerId)
        _state.update { current ->
            val updated = current.speakers.filterNot { it.peerId == peerId }
            current.copy(
                speakers = updated,
                activeSpeakerName = pickActiveSpeakerName(updated)
            )
        }
    }

    fun release() {
        closeRoom()
        synchronized(factoryInitLock) {
            runCatching { peerConnectionFactory?.dispose() }
            peerConnectionFactory = null
            runCatching { audioDeviceModule?.release() }
            audioDeviceModule = null
        }
        scope.cancel()
    }

    private fun openSignalingSocket(url: String, isReconnect: Boolean) {
        val previous = synchronized(connectionLock) {
            val prev = voiceSocket
            voiceSocket = null
            prev
        }
        if (previous != null) {
            runCatching { previous.close(1000, "Replacing voice socket") }
            runCatching { previous.cancel() }
        }

        _state.update {
            it.copy(
                connectionStatus = if (isReconnect) {
                    VoiceConnectionStatus.RECONNECTING
                } else {
                    VoiceConnectionStatus.CONNECTING
                },
                errorMessage = null
            )
        }

        val generation = synchronized(connectionLock) { ++socketGeneration }
        val request = Request.Builder().url(url).build()

        val socketRef = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val active = synchronized(connectionLock) {
                    if (generation != socketGeneration || !isRoomOpenDesired) {
                        false
                    } else {
                        voiceSocket = webSocket
                        true
                    }
                }
                if (!active) {
                    runCatching { webSocket.cancel() }
                    return
                }
                reconnectAttempt = 0
                _state.update {
                    it.copy(
                        connectionStatus = VoiceConnectionStatus.CONNECTED,
                        errorMessage = null
                    )
                }
                Log.i(TAG, "Voice WS connected: $url")
                runCatching {
                    webSocket.send(
                        JSONObject()
                            .put("type", "host-join")
                            .put("role", "host")
                            .toString()
                    )
                    webSocket.send(
                        JSONObject()
                            .put("type", "set-room-open")
                            .put("open", true)
                            .toString()
                    )
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val active = synchronized(connectionLock) {
                    generation == socketGeneration && voiceSocket === webSocket
                }
                if (!active) return
                handleSignalingMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                runCatching { webSocket.close(1000, null) }
                handleSocketClosed(generation, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleSocketClosed(generation, reason)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val active = synchronized(connectionLock) {
                    if (generation != socketGeneration) {
                        false
                    } else {
                        voiceSocket = null
                        true
                    }
                }
                if (!active) return
                if (!isRoomOpenDesired) {
                    _state.update { it.copy(connectionStatus = VoiceConnectionStatus.CLOSED) }
                    return
                }
                Log.w(TAG, "Voice WS failure: ${t.localizedMessage}")
                _state.update {
                    it.copy(
                        connectionStatus = VoiceConnectionStatus.RECONNECTING,
                        errorMessage = t.localizedMessage ?: "Koneksi ruang suara terputus"
                    )
                }
                scheduleReconnect()
            }
        })

        synchronized(connectionLock) {
            if (generation == socketGeneration && isRoomOpenDesired) {
                voiceSocket = socketRef
            } else {
                runCatching { socketRef.cancel() }
            }
        }
    }

    private fun handleSocketClosed(generation: Long, reason: String) {
        val active = synchronized(connectionLock) {
            if (generation != socketGeneration) {
                false
            } else {
                voiceSocket = null
                true
            }
        }
        if (!active) return
        if (!isRoomOpenDesired) {
            _state.update { it.copy(connectionStatus = VoiceConnectionStatus.CLOSED) }
        } else {
            Log.w(TAG, "Voice WS closed ($reason), reconnecting")
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        synchronized(connectionLock) {
            if (!isRoomOpenDesired || activeVoiceWsUrl.isBlank()) return
            if (reconnectJob?.isActive == true) return
            reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(999)
            val delayMs = when (reconnectAttempt) {
                1 -> 3_000L
                2 -> 5_000L
                3 -> 7_000L
                else -> 10_000L
            }
            _state.update { it.copy(connectionStatus = VoiceConnectionStatus.RECONNECTING) }
            reconnectJob = scope.launch {
                delay(delayMs)
                val shouldOpen = synchronized(connectionLock) {
                    reconnectJob = null
                    isRoomOpenDesired && voiceSocket == null && activeVoiceWsUrl.isNotBlank()
                }
                if (shouldOpen) {
                    openSignalingSocket(activeVoiceWsUrl, isReconnect = true)
                }
            }
        }
    }

    private fun handleSignalingMessage(rawText: String) {
        val msg = runCatching { JSONObject(rawText) }.getOrNull() ?: return
        val type = msg.optString("type").trim()

        when (type) {
            "host-joined" -> {
                val max = msg.optInt("maxSpeakers", VoiceRoomUiState.DEFAULT_MAX_VOICE_SPEAKERS)
                    .coerceIn(1, MAX_ALLOWED_SPEAKERS)
                _state.update { it.copy(maxSpeakers = max, connectionStatus = VoiceConnectionStatus.CONNECTED) }
                val speakersArr = msg.optJSONArray("speakers")
                if (speakersArr != null) {
                    applyRosterJson(speakersArr, max)
                }
            }

            "roster" -> {
                val max = msg.optInt("maxSpeakers", _state.value.maxSpeakers)
                    .coerceIn(1, MAX_ALLOWED_SPEAKERS)
                val speakersArr = msg.optJSONArray("speakers") ?: return
                applyRosterJson(speakersArr, max)
            }

            "peer-joined" -> {
                val peerId = msg.optString("peerId").trim()
                val username = msg.optString("username").trim().ifBlank { "penonton" }
                if (peerId.isBlank()) return
                if (_state.value.speakers.none { it.peerId == peerId } &&
                    _state.value.speakers.size < _state.value.maxSpeakers
                ) {
                    _state.update { current ->
                        current.copy(
                            speakers = current.speakers + VoiceSpeakerUiState(
                                peerId = peerId,
                                username = username,
                                mutedByHost = msg.optBoolean("mutedByHost", false),
                                selfMuted = msg.optBoolean("selfMuted", false)
                            )
                        )
                    }
                }
            }

            "peer-left" -> {
                val peerId = msg.optString("peerId").trim()
                if (peerId.isBlank()) return
                disposePeer(peerId)
                _state.update { current ->
                    val updated = current.speakers.filterNot { it.peerId == peerId }
                    current.copy(
                        speakers = updated,
                        activeSpeakerName = pickActiveSpeakerName(updated)
                    )
                }
            }

            "peer-mute-state" -> {
                val peerId = msg.optString("peerId").trim()
                if (peerId.isBlank()) return
                val selfMuted = msg.optBoolean("selfMuted", false)
                val mutedByHost = msg.optBoolean("mutedByHost", false)
                applyRemoteTrackMute(peerId, selfMuted || mutedByHost)
                _state.update { current ->
                    val updated = current.speakers.map { sp ->
                        if (sp.peerId == peerId) {
                            val muted = selfMuted || mutedByHost
                            sp.copy(
                                selfMuted = selfMuted,
                                mutedByHost = mutedByHost,
                                audioLevel = if (muted) 0f else sp.audioLevel,
                                isSpeaking = if (muted) false else sp.isSpeaking
                            )
                        } else {
                            sp
                        }
                    }
                    current.copy(
                        speakers = updated,
                        activeSpeakerName = pickActiveSpeakerName(updated)
                    )
                }
            }

            "offer" -> {
                val peerId = msg.optString("peerId").trim()
                val username = msg.optString("username").trim().ifBlank { "penonton" }
                val sdpObj = msg.optJSONObject("sdp") ?: return
                val sdpText = sdpObj.optString("sdp")
                if (peerId.isBlank() || sdpText.isBlank()) return
                handleViewerOffer(peerId, username, sdpText)
            }

            "ice-candidate" -> {
                val peerId = msg.optString("peerId").trim()
                val candObj = msg.optJSONObject("candidate") ?: return
                if (peerId.isBlank()) return
                val candidate = IceCandidate(
                    candObj.optString("sdpMid"),
                    candObj.optInt("sdpMLineIndex", 0),
                    candObj.optString("candidate")
                )
                addRemoteIceCandidate(peerId, candidate)
            }

            "error" -> {
                val errorText = msg.optString("message").ifBlank { null }
                if (!errorText.isNullOrBlank()) {
                    _state.update { it.copy(errorMessage = errorText) }
                }
            }
        }
    }

    private fun applyRosterJson(speakersArr: org.json.JSONArray, maxSpeakers: Int) {
        val currentMap = _state.value.speakers.associateBy { it.peerId }
        val parsed = mutableListOf<VoiceSpeakerUiState>()
        val activeIds = HashSet<String>()

        for (i in 0 until speakersArr.length()) {
            val obj = speakersArr.optJSONObject(i) ?: continue
            val peerId = obj.optString("peerId").trim()
            if (peerId.isBlank()) continue
            activeIds.add(peerId)
            val prev = currentMap[peerId]
            val mutedByHost = obj.optBoolean("mutedByHost", false)
            val selfMuted = obj.optBoolean("selfMuted", false)
            val muted = mutedByHost || selfMuted
            applyRemoteTrackMute(peerId, muted)
            parsed.add(
                VoiceSpeakerUiState(
                    peerId = peerId,
                    username = obj.optString("username").trim().ifBlank { prev?.username ?: "penonton" },
                    mutedByHost = mutedByHost,
                    selfMuted = selfMuted,
                    audioLevel = if (muted) 0f else (prev?.audioLevel ?: 0f),
                    isSpeaking = if (muted) false else (prev?.isSpeaking ?: false)
                )
            )
        }

        // Clean up any PeerConnections that are no longer in the server roster
        peerSessions.keys.filterNot { activeIds.contains(it) }.forEach { staleId ->
            disposePeer(staleId)
        }

        _state.update { current ->
            current.copy(
                maxSpeakers = maxSpeakers,
                speakers = parsed,
                activeSpeakerName = pickActiveSpeakerName(parsed)
            )
        }
    }

    private fun applyRemoteTrackMute(peerId: String, muted: Boolean) {
        val session = peerSessions[peerId] ?: return
        session.remoteAudioTrack?.let { track ->
            runCatching {
                track.setEnabled(!muted)
                track.setVolume(if (muted) 0.0 else 1.0)
            }
        }
        if (muted) {
            session.smoothedLevel = 0f
            session.lastSpeakingAtMs = 0L
        }
    }

    private fun ensurePeerConnectionFactory(): PeerConnectionFactory? {
        synchronized(factoryInitLock) {
            peerConnectionFactory?.let { return it }
            return try {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(appContext)
                        .createInitializationOptions()
                )
                // Route WebRTC playback into USAGE_GAME so Android audio playback capture
                // (TikTok Game Seluler / MediaProjection) captures viewer voices cleanly!
                val gameAudioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()

                val adm = JavaAudioDeviceModule.builder(appContext)
                    .setAudioAttributes(gameAudioAttributes)
                    .setUseHardwareAcousticEchoCanceler(false)
                    .setUseHardwareNoiseSuppressor(false)
                    .createAudioDeviceModule()

                val factory = PeerConnectionFactory.builder()
                    .setAudioDeviceModule(adm)
                    .createPeerConnectionFactory()

                audioDeviceModule = adm
                peerConnectionFactory = factory
                Log.i(TAG, "WebRTC PeerConnectionFactory initialized with USAGE_GAME audio output")
                factory
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to initialize WebRTC: ${t.message}", t)
                _state.update {
                    it.copy(
                        connectionStatus = VoiceConnectionStatus.ERROR,
                        errorMessage = "Audio WebRTC gagal diinisialisasi di perangkat ini"
                    )
                }
                null
            }
        }
    }

    private fun handleViewerOffer(peerId: String, username: String, sdpText: String) {
        val factory = ensurePeerConnectionFactory() ?: return

        // Enforce maximum concurrent speaking viewers (max 5)
        if (!peerSessions.containsKey(peerId) && peerSessions.size >= MAX_ALLOWED_SPEAKERS) {
            sendWsJson(
                JSONObject()
                    .put("type", "kick")
                    .put("targetPeerId", peerId)
            )
            return
        }

        // Replace any stale session for the same peerId cleanly
        disposePeer(peerId)

        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        var createdSession: PeerSession? = null
        val pc = factory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate == null) return
                sendWsJson(
                    JSONObject()
                        .put("type", "ice-candidate")
                        .put("targetPeerId", peerId)
                        .put(
                            "candidate",
                            JSONObject()
                                .put("sdpMid", candidate.sdpMid ?: "")
                                .put("sdpMLineIndex", candidate.sdpMLineIndex)
                                .put("candidate", candidate.sdp)
                        )
                )
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is AudioTrack) {
                    val speaker = _state.value.speakers.firstOrNull { it.peerId == peerId }
                    val muted = speaker?.let { it.mutedByHost || it.selfMuted } ?: false
                    track.setEnabled(!muted)
                    track.setVolume(if (muted) 0.0 else 1.0)
                    createdSession?.remoteAudioTrack = track
                    Log.i(TAG, "Receive-only AudioTrack attached for @$username (muted=$muted)")
                }
            }

            override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is AudioTrack && createdSession?.remoteAudioTrack == null) {
                    val speaker = _state.value.speakers.firstOrNull { it.peerId == peerId }
                    val muted = speaker?.let { it.mutedByHost || it.selfMuted } ?: false
                    track.setEnabled(!muted)
                    track.setVolume(if (muted) 0.0 else 1.0)
                    createdSession?.remoteAudioTrack = track
                }
            }

            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                Log.d(TAG, "ICE [$username] -> $newState")
                if (newState == PeerConnection.IceConnectionState.FAILED ||
                    newState == PeerConnection.IceConnectionState.CLOSED
                ) {
                    createdSession?.let {
                        it.smoothedLevel = 0f
                        it.lastSpeakingAtMs = 0L
                    }
                }
            }

            override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit
            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
            override fun onAddStream(stream: MediaStream?) = Unit
            override fun onRemoveStream(stream: MediaStream?) = Unit
            override fun onDataChannel(dataChannel: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
        }) ?: return

        val session = PeerSession(
            peerId = peerId,
            username = username,
            peerConnection = pc
        )
        createdSession = session
        peerSessions[peerId] = session

        val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, sdpText)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                session.remoteDescriptionSet = true
                // Flush any ICE candidates that arrived before remote description completed
                synchronized(session.pendingRemoteCandidates) {
                    session.pendingRemoteCandidates.forEach { cand ->
                        runCatching { pc.addIceCandidate(cand) }
                    }
                    session.pendingRemoteCandidates.clear()
                }

                // Receive-only audio constraints (Host does NOT transmit microphone)
                val answerConstraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null) return
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                sendWsJson(
                                    JSONObject()
                                        .put("type", "answer")
                                        .put("targetPeerId", peerId)
                                        .put(
                                            "sdp",
                                            JSONObject()
                                                .put("type", desc.type.canonicalForm())
                                                .put("sdp", desc.description)
                                        )
                                )
                            }
                        }, desc)
                    }
                }, answerConstraints)
            }
        }, remoteDesc)
    }

    private fun addRemoteIceCandidate(peerId: String, candidate: IceCandidate) {
        val session = peerSessions[peerId] ?: return
        if (session.remoteDescriptionSet) {
            runCatching { session.peerConnection.addIceCandidate(candidate) }
        } else {
            synchronized(session.pendingRemoteCandidates) {
                session.pendingRemoteCandidates.add(candidate)
            }
        }
    }

    private fun startStatsPollingLoop() {
        if (statsJob?.isActive == true) return
        statsJob = scope.launch {
            while (isActive && isRoomOpenDesired) {
                val now = System.currentTimeMillis()
                val sessionsSnapshot = peerSessions.values.toList()
                for (session in sessionsSnapshot) {
                    val speaker = _state.value.speakers.firstOrNull { it.peerId == session.peerId }
                    if (speaker == null || speaker.mutedByHost || speaker.selfMuted) {
                        session.smoothedLevel = 0f
                        continue
                    }
                    runCatching {
                        session.peerConnection.getStats { report ->
                            var measuredLevel = 0f
                            for (stat in report.statsMap.values) {
                                val members = stat.members
                                val isAudioInbound = stat.type == "inbound-rtp" &&
                                    (members["kind"] == "audio" || members["mediaType"] == "audio")
                                val isAudioTrack = stat.type == "track" && members["kind"] == "audio"
                                if (isAudioInbound || isAudioTrack) {
                                    val directLevel = (members["audioLevel"] as? Number)?.toDouble()
                                    if (directLevel != null && directLevel > 0.0) {
                                        measuredLevel = maxOf(measuredLevel, directLevel.toFloat().coerceIn(0f, 1f))
                                    } else if (isAudioInbound) {
                                        val energy = (members["totalAudioEnergy"] as? Number)?.toDouble()
                                        if (energy != null && session.lastStatsTimestampMs > 0L) {
                                            val dtSec = ((now - session.lastStatsTimestampMs) / 1000.0).coerceAtLeast(0.05)
                                            val deltaEnergy = (energy - session.lastTotalAudioEnergy).coerceAtLeast(0.0)
                                            val approxRms = kotlin.math.sqrt(deltaEnergy / dtSec).toFloat()
                                            measuredLevel = maxOf(measuredLevel, approxRms.coerceIn(0f, 1f))
                                        }
                                        if (energy != null) {
                                            session.lastTotalAudioEnergy = energy
                                            session.lastStatsTimestampMs = now
                                        }
                                    }
                                }
                            }
                            val smoothed = session.smoothedLevel * 0.45f + measuredLevel * 0.55f
                            session.smoothedLevel = smoothed
                            if (smoothed >= SPEAKING_LEVEL_THRESHOLD) {
                                session.lastSpeakingAtMs = now
                            }
                            val isSpeaking = (now - session.lastSpeakingAtMs) <= SPEAKING_HOLD_MS
                            _state.update { current ->
                                val idx = current.speakers.indexOfFirst { it.peerId == session.peerId }
                                if (idx < 0) return@update current
                                val existing = current.speakers[idx]
                                val displayLevel = if (isSpeaking) smoothed.coerceIn(0.1f, 1f) else smoothed
                                if (existing.isSpeaking == isSpeaking &&
                                    kotlin.math.abs(existing.audioLevel - displayLevel) < 0.03f
                                ) {
                                    return@update current
                                }
                                val mutable = current.speakers.toMutableList()
                                mutable[idx] = existing.copy(
                                    audioLevel = if (existing.mutedByHost || existing.selfMuted) 0f else displayLevel,
                                    isSpeaking = if (existing.mutedByHost || existing.selfMuted) false else isSpeaking
                                )
                                current.copy(
                                    speakers = mutable,
                                    activeSpeakerName = pickActiveSpeakerName(mutable)
                                )
                            }
                        }
                    }
                }
                delay(STATS_POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopStatsPollingLoop() {
        statsJob?.cancel()
        statsJob = null
    }

    private fun pickActiveSpeakerName(speakers: List<VoiceSpeakerUiState>): String? {
        return speakers
            .filter { it.isSpeaking && !it.mutedByHost && !it.selfMuted }
            .maxByOrNull { it.audioLevel }
            ?.username
    }

    private fun disposePeer(peerId: String) {
        val removed = peerSessions.remove(peerId) ?: return
        runCatching { removed.remoteAudioTrack?.setEnabled(false) }
        runCatching { removed.peerConnection.close() }
        runCatching { removed.peerConnection.dispose() }
    }

    private fun disposeAllPeers() {
        val ids = peerSessions.keys.toList()
        ids.forEach { disposePeer(it) }
    }

    private fun sendWsJson(payload: JSONObject) {
        val socket = synchronized(connectionLock) { voiceSocket } ?: return
        runCatching { socket.send(payload.toString()) }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) {
            Log.w(TAG, "SDP create failure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.w(TAG, "SDP set failure: $error")
        }
    }

    companion object {
        private const val TAG = "VoiceRoomManager"
        private const val MAX_ALLOWED_SPEAKERS = 5
        private const val STATS_POLL_INTERVAL_MS = 320L
        private const val SPEAKING_LEVEL_THRESHOLD = 0.045f
        private const val SPEAKING_HOLD_MS = 750L

        fun deriveVoiceWsUrl(baseWsUrl: String): String {
            val trimmed = baseWsUrl.trim()
            if (trimmed.isBlank()) return ""
            return runCatching {
                val uri = Uri.parse(trimmed)
                val scheme = when (uri.scheme?.lowercase()) {
                    "https", "wss" -> "wss"
                    "http", "ws" -> "ws"
                    else -> return ""
                }
                val authority = uri.encodedAuthority ?: return ""
                "$scheme://$authority/voice-ws"
            }.getOrDefault("")
        }

        fun deriveVoiceWebUrl(baseWsUrl: String): String {
            val trimmed = baseWsUrl.trim()
            if (trimmed.isBlank()) return ""
            return runCatching {
                val uri = Uri.parse(trimmed)
                val scheme = when (uri.scheme?.lowercase()) {
                    "https", "wss" -> "https"
                    "http", "ws" -> "http"
                    else -> return ""
                }
                val authority = uri.encodedAuthority ?: return ""
                "$scheme://$authority/voice"
            }.getOrDefault("")
        }
    }
}
