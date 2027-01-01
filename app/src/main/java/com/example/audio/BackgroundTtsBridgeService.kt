package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.overlay.ConnectionOverlayPillController
import com.example.overlay.FloatingOverlayService
import com.example.overlay.LiveConnectionFormatter
import com.example.overlay.LiveConnectionSnapshot
import com.example.overlay.LiveEventOverlayHudController
import com.example.overlay.NetState
import com.example.overlay.WsConnState
import com.example.stream.StreamStateBridge
import com.example.ui.components.clearOverlayAvatarCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Keeps the app process in foreground (`mediaPlayback`) while the host switches
 * to an external APK game so the existing Railway WebSocket connection and
 * Neural TTS priority queue keep running.
 *
 * Also acts as the Single Source of Truth ([connectionSnapshot]) driving BOTH:
 * - The draggable floating connection pill above full-screen APK games (`SYSTEM_ALERT_WINDOW`)
 * - The persistent foreground notification (fallback when overlay permission is revoked or hidden)
 */
class BackgroundTtsBridgeService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var pillController: ConnectionOverlayPillController? = null
    private var hudController: LiveEventOverlayHudController? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private val serviceNetState = MutableStateFlow(NetState.ONLINE)
    private var observersStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                cleanupResources()
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_RETRY_WS -> {
                LiveEventRuntime.get(applicationContext).webSocketManager
                    .forceReconnect(resetAttempt = true, delayMs = 0L)
                StreamStateBridge.requestWsReconnect()
                updateNotificationAndOverlay()
            }

            ACTION_UPDATE -> {
                val gameName = intent.getStringExtra(EXTRA_GAME_NAME)
                    ?: _activeGameName.value
                val ttsLabel = intent.getStringExtra(EXTRA_TTS_LABEL) ?: lastTtsLabel
                lastTtsLabel = ttsLabel
                _activeGameName.value = gameName
                LiveEventRuntime.get(applicationContext).apply {
                    updateActiveGameContext(gameName)
                    if (_isRunning.value) {
                        attachServiceCollectors(serviceScope)
                    }
                }
                if (_isRunning.value) {
                    pillController?.ensureShown()
                    updateNotificationAndOverlay()
                }
            }

            else -> {
                val gameName = intent?.getStringExtra(EXTRA_GAME_NAME)
                val ttsLabel = intent?.getStringExtra(EXTRA_TTS_LABEL).orEmpty()
                lastTtsLabel = ttsLabel
                createNotificationChannel()
                registerNetworkMonitor()
                val snapshot = LiveConnectionFormatter.fromHealth(
                    health = StreamStateBridge.wsHealth.value,
                    netStateOverride = serviceNetState.value
                )
                _connectionSnapshot.value = snapshot
                val notification = buildNotification(gameName, snapshot, ttsLabel)
                val started = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ServiceCompat.startForeground(
                            this,
                            NOTIFICATION_ID,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                }.isSuccess
                if (started) {
                    _isRunning.value = true
                    _activeGameName.value = gameName
                    LiveEventRuntime.get(applicationContext).apply {
                        updateActiveGameContext(gameName)
                        attachServiceCollectors(serviceScope)
                    }
                    ensurePillAndObservers()
                } else {
                    cleanupResources()
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        cleanupResources()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensurePillAndObservers() {
        val runtime = LiveEventRuntime.get(applicationContext)
        val hud = hudController ?: LiveEventOverlayHudController(
            context = this,
            scope = serviceScope,
            onJoinDropped = { user, reason ->
                runtime.recordOverlayDrop(IndonesianTtsManager.KIND_JOIN, reason, user)
            }
        ).also {
            hudController = it
        }
        val controller = pillController ?: ConnectionOverlayPillController(
            context = this,
            scope = serviceScope,
            onAnchorMoved = { x, y -> hud.updateAnchorPosition(x, y) }
        ).also {
            pillController = it
        }
        controller.ensureShown()
        val (anchorX, anchorY) = controller.currentAnchorPx()
        hud.updateAnchorPosition(anchorX, anchorY)
        if (!FloatingOverlayService.isRunning.value) {
            hud.ensureAttached()
        }
        if (observersStarted) return
        observersStarted = true

        val runtimeTelemetry = runtime.telemetry
        serviceScope.launch {
            combine(
                serviceNetState,
                StreamStateBridge.wsHealth,
                runtimeTelemetry
            ) { netState, health, telemetry ->
                LiveConnectionFormatter.fromHealth(
                    health = health,
                    netStateOverride = netState,
                    waitingForRoomEvents = telemetry.isWaitingForRoomEvents
                )
            }.collect { snapshot ->
                _connectionSnapshot.value = snapshot
                val presentation = LiveConnectionFormatter.formatPill(snapshot)
                pillController?.ensureShown()
                pillController?.update(presentation)
                if (_isRunning.value) {
                    val manager = getSystemService(NotificationManager::class.java)
                    manager?.notify(
                        NOTIFICATION_ID,
                        buildNotification(_activeGameName.value, snapshot, lastTtsLabel)
                    )
                }
            }
        }

        // Suppress duplicate Join/Gift HUD if full Share-Screen FloatingOverlayService is active
        serviceScope.launch {
            FloatingOverlayService.isRunning.collect { floatingActive ->
                if (floatingActive) {
                    hudController?.hideAll()
                    hudController?.detach()
                } else if (_isRunning.value) {
                    val (ax, ay) = pillController?.currentAnchorPx() ?: (-1 to -1)
                    if (ax >= 0 && ay >= 0) {
                        hudController?.updateAnchorPosition(ax, ay)
                    }
                    hudController?.ensureAttached()
                }
            }
        }

        // Display compact frosted Join pill with real circular avatar over external APK games
        serviceScope.launch {
            StreamStateBridge.joinEvents.collect { joinEvent ->
                if (!_isRunning.value || FloatingOverlayService.isRunning.value) return@collect
                hudController?.showJoin(joinEvent)
            }
        }

        // Display tiered Gift/GIF combo card with real circular avatar over external APK games
        serviceScope.launch {
            StreamStateBridge.giftEvents.collect { giftEvent ->
                if (!_isRunning.value || FloatingOverlayService.isRunning.value) return@collect
                hudController?.showGift(giftEvent)
            }
        }
    }

    private fun updateNotificationAndOverlay() {
        val snapshot = _connectionSnapshot.value
        val presentation = LiveConnectionFormatter.formatPill(snapshot)
        pillController?.update(presentation)
        if (_isRunning.value) {
            createNotificationChannel()
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(
                NOTIFICATION_ID,
                buildNotification(_activeGameName.value, snapshot, lastTtsLabel)
            )
        }
    }

    private fun registerNetworkMonitor() {
        if (networkCallback != null) return
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        connectivityManager = cm
        serviceNetState.value = if (hasInternet(cm)) NetState.ONLINE else NetState.OFFLINE

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                serviceNetState.value = NetState.ONLINE
            }

            override fun onLost(network: Network) {
                serviceNetState.value = if (hasInternet(cm)) NetState.ONLINE else NetState.OFFLINE
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        }
    }

    private fun hasInternet(cm: ConnectivityManager): Boolean = runCatching {
        val active = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    private fun cleanupResources() {
        _isRunning.value = false
        _activeGameName.value = null
        observersStarted = false
        LiveEventRuntime.get(applicationContext).detachServiceCollectors()
        hudController?.detach()
        hudController = null
        pillController?.detach()
        pillController = null
        if (!FloatingOverlayService.isRunning.value) {
            clearOverlayAvatarCache()
        }
        networkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        connectivityManager = null
    }

    private fun buildNotification(
        gameName: String?,
        snapshot: LiveConnectionSnapshot,
        ttsLabel: String
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ConnectionOverlayPillController.EXTRA_OPEN_WS_PANEL, true)
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, BackgroundTtsBridgeService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (!gameName.isNullOrBlank()) {
            getString(R.string.bg_tts_notif_title_game, gameName)
        } else {
            getString(R.string.bg_tts_notif_title_default)
        }

        val presentation = LiveConnectionFormatter.formatPill(snapshot)
        val body = if (ttsLabel.isNotBlank()) {
            "${presentation.notificationText} • $ttsLabel"
        } else {
            "${presentation.notificationText} • ${getString(R.string.bg_tts_notif_body_default)}"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPendingIntent)

        if (snapshot.wsState !is WsConnState.Connected || snapshot.netState == NetState.OFFLINE) {
            val retryIntent = Intent(this, BackgroundTtsBridgeService::class.java).apply {
                action = ACTION_RETRY_WS
            }
            val retryPendingIntent = PendingIntent.getService(
                this,
                2,
                retryIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, getString(R.string.ws_btn_retry), retryPendingIntent)
        }

        return builder
            .addAction(0, getString(R.string.bg_tts_notif_action_stop), stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.bg_tts_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.bg_tts_channel_desc)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "denz_bg_tts_channel"
        private const val NOTIFICATION_ID = 1004
        private const val ACTION_START = "com.example.audio.ACTION_BG_TTS_START"
        private const val ACTION_UPDATE = "com.example.audio.ACTION_BG_TTS_UPDATE"
        private const val ACTION_RETRY_WS = "com.example.audio.ACTION_BG_TTS_RETRY_WS"
        private const val ACTION_STOP = "com.example.audio.ACTION_BG_TTS_STOP"
        private const val EXTRA_GAME_NAME = "extra_game_name"
        private const val EXTRA_WS_CONNECTED = "extra_ws_connected"
        private const val EXTRA_TTS_LABEL = "extra_tts_label"

        @Volatile
        private var lastTtsLabel: String = ""

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _activeGameName = MutableStateFlow<String?>(null)
        val activeGameName: StateFlow<String?> = _activeGameName.asStateFlow()

        private val _connectionSnapshot = MutableStateFlow(LiveConnectionSnapshot())
        val connectionSnapshot: StateFlow<LiveConnectionSnapshot> = _connectionSnapshot.asStateFlow()

        fun start(
            context: Context,
            gameName: String?,
            wsConnected: Boolean,
            ttsLabel: String
        ): Boolean {
            lastTtsLabel = ttsLabel
            val intent = Intent(context, BackgroundTtsBridgeService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_GAME_NAME, gameName)
                putExtra(EXTRA_WS_CONNECTED, wsConnected)
                putExtra(EXTRA_TTS_LABEL, ttsLabel)
            }
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            }.getOrDefault(false)
        }

        fun updateIfRunning(
            context: Context,
            gameName: String?,
            wsConnected: Boolean,
            ttsLabel: String
        ) {
            if (!_isRunning.value) return
            lastTtsLabel = ttsLabel
            val intent = Intent(context, BackgroundTtsBridgeService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_GAME_NAME, gameName)
                putExtra(EXTRA_WS_CONNECTED, wsConnected)
                putExtra(EXTRA_TTS_LABEL, ttsLabel)
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            if (!_isRunning.value) return
            val intent = Intent(context, BackgroundTtsBridgeService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
            _isRunning.value = false
            _activeGameName.value = null
        }
    }
}
