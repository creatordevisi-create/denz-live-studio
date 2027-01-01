package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.model.WebSocketStatus
import com.example.model.WsConnectionHealth
import com.example.stream.StreamStateBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps the app process in foreground (`mediaPlayback`) while the host switches
 * to an external APK game so the existing Railway WebSocket connection and
 * Neural TTS priority queue (greeting, chat reply, gift/GIF thank-you) keep
 * running without being killed by Android background restrictions.
 */
class BackgroundTtsBridgeService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                _isRunning.value = false
                _activeGameName.value = null
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_RETRY_WS -> {
                StreamStateBridge.requestWsReconnect()
                if (_isRunning.value) {
                    val manager = getSystemService(NotificationManager::class.java)
                    manager?.notify(
                        NOTIFICATION_ID,
                        buildNotification(
                            _activeGameName.value,
                            StreamStateBridge.wsHealth.value,
                            lastTtsLabel
                        )
                    )
                }
            }

            ACTION_UPDATE -> {
                val gameName = intent.getStringExtra(EXTRA_GAME_NAME)
                    ?: _activeGameName.value
                val ttsLabel = intent.getStringExtra(EXTRA_TTS_LABEL) ?: lastTtsLabel
                lastTtsLabel = ttsLabel
                _activeGameName.value = gameName
                if (_isRunning.value) {
                    createNotificationChannel()
                    val manager = getSystemService(NotificationManager::class.java)
                    manager?.notify(
                        NOTIFICATION_ID,
                        buildNotification(gameName, StreamStateBridge.wsHealth.value, ttsLabel)
                    )
                }
            }

            else -> {
                val gameName = intent?.getStringExtra(EXTRA_GAME_NAME)
                val ttsLabel = intent?.getStringExtra(EXTRA_TTS_LABEL).orEmpty()
                lastTtsLabel = ttsLabel
                createNotificationChannel()
                val notification = buildNotification(gameName, StreamStateBridge.wsHealth.value, ttsLabel)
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
                } else {
                    _isRunning.value = false
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        _isRunning.value = false
        _activeGameName.value = null
        super.onDestroy()
    }

    private fun buildNotification(
        gameName: String?,
        health: WsConnectionHealth,
        ttsLabel: String
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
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

        val wsText = when (health.status) {
            WebSocketStatus.CONNECTED -> {
                val rtt = health.latencyMs?.let { " ($it ms)" }.orEmpty()
                "${getString(R.string.bg_tts_notif_ws_on)}$rtt"
            }
            WebSocketStatus.RECONNECTING -> {
                val reason = health.shortReason.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                "WS Menyambung #${health.reconnectAttempt}$reason"
            }
            WebSocketStatus.CONNECTING -> "WS Menghubungkan…"
            WebSocketStatus.ERROR, WebSocketStatus.DISCONNECTED -> {
                val reason = health.shortReason.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                "WS Terputus$reason"
            }
        }
        val body = if (ttsLabel.isNotBlank()) {
            "$wsText • $ttsLabel"
        } else {
            "$wsText • ${getString(R.string.bg_tts_notif_body_default)}"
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

        if (health.status != WebSocketStatus.CONNECTED) {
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
