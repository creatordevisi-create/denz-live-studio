package com.example.stream

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import com.example.MainActivity
import com.example.R
import com.example.model.StreamConnectionState
import com.pedro.common.ConnectChecker
import com.pedro.encoder.input.gl.render.filters.`object`.TextObjectFilterRender
import com.pedro.encoder.utils.gl.TranslateTo
import com.pedro.library.rtmp.RtmpDisplay

class ScreenCaptureService : Service() {

    private var rtmpDisplay: RtmpDisplay? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val connectChecker = object : ConnectChecker {
        override fun onConnectionStarted(url: String) {
            mainHandler.post {
                StreamStateBridge.updateScreenStreamState(StreamConnectionState.CONNECTING)
            }
        }

        override fun onConnectionSuccess() {
            mainHandler.post {
                StreamStateBridge.updateScreenStreamState(StreamConnectionState.LIVE)
                StreamStateBridge.emitScreenStatus("Live Game (Share Screen) aktif!")
            }
        }

        override fun onConnectionFailed(reason: String) {
            mainHandler.post {
                StreamStateBridge.updateScreenStreamState(StreamConnectionState.ERROR)
                StreamStateBridge.updateScreenBitrate(0)
                StreamStateBridge.emitScreenStatus("Gagal share screen RTMP: $reason")
                stopSelfAndCleanup()
            }
        }

        override fun onNewBitrate(bitrate: Long) {
            val kbps = (bitrate / 1000L).toInt()
            mainHandler.post { StreamStateBridge.updateScreenBitrate(kbps) }
        }

        override fun onDisconnect() {
            mainHandler.post {
                StreamStateBridge.updateScreenStreamState(StreamConnectionState.OFFLINE)
                StreamStateBridge.updateScreenBitrate(0)
            }
        }

        override fun onAuthError() {
            mainHandler.post {
                StreamStateBridge.updateScreenStreamState(StreamConnectionState.ERROR)
                StreamStateBridge.emitScreenStatus("Autentikasi RTMP Game Mode gagal")
                stopSelfAndCleanup()
            }
        }

        override fun onAuthSuccess() = Unit
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfAndCleanup()
            return START_NOT_STICKY
        }

        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val rtmpUrl = intent?.getStringExtra(EXTRA_RTMP_URL).orEmpty()
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val projectionData = intent?.let {
            IntentCompat.getParcelableExtra(it, EXTRA_PROJECTION_DATA, Intent::class.java)
        }
        val overlayText = intent?.getStringExtra(EXTRA_OVERLAY_TEXT).orEmpty()
        val textOverlayEnabled = intent?.getBooleanExtra(EXTRA_TEXT_OVERLAY_ENABLED, false) == true

        if (rtmpUrl.isBlank() || resultCode != Activity.RESULT_OK || projectionData == null) {
            StreamStateBridge.updateScreenStreamState(StreamConnectionState.ERROR)
            StreamStateBridge.emitScreenStatus("Izin rekam layar atau RTMP URL tidak valid")
            stopSelfAndCleanup()
            return START_NOT_STICKY
        }

        startScreenStream(
            fullRtmpUrl = rtmpUrl,
            resultCode = resultCode,
            projectionData = projectionData,
            textOverlayEnabled = textOverlayEnabled,
            overlayText = overlayText
        )
        return START_NOT_STICKY
    }

    private fun startScreenStream(
        fullRtmpUrl: String,
        resultCode: Int,
        projectionData: Intent,
        textOverlayEnabled: Boolean,
        overlayText: String
    ) {
        try {
            rtmpDisplay?.let { existing ->
                if (existing.isStreaming) existing.stopStream()
            }

            val display = RtmpDisplay(applicationContext, true, connectChecker)
            display.setIntentResult(resultCode, projectionData)
            display.setMediaProjectionCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    mainHandler.post {
                        StreamStateBridge.emitScreenStatus("Berbagi layar dihentikan sistem")
                        stopSelfAndCleanup()
                    }
                }
            })

            val audioOk = display.prepareAudio(128 * 1024, 44100, true)
            if (!audioOk) {
                StreamStateBridge.updateScreenStreamState(StreamConnectionState.ERROR)
                StreamStateBridge.emitScreenStatus("Gagal menyiapkan audio mikrofon untuk Mode Game")
                stopSelfAndCleanup()
                return
            }

            val dpi = resources.displayMetrics.densityDpi.coerceAtLeast(160)
            var videoOk = display.prepareVideo(1080, 1920, 30, 3000 * 1024, 0, dpi)
            if (videoOk) {
                StreamStateBridge.updateScreenResolution("1080x1920")
            } else {
                videoOk = display.prepareVideo(720, 1280, 30, 2500 * 1024, 0, dpi)
                if (videoOk) {
                    StreamStateBridge.updateScreenResolution("720x1280")
                }
            }

            if (!videoOk) {
                StreamStateBridge.updateScreenStreamState(StreamConnectionState.ERROR)
                StreamStateBridge.emitScreenStatus("Encoder layar 1080p/720p tidak didukung perangkat")
                stopSelfAndCleanup()
                return
            }

            if (textOverlayEnabled && overlayText.isNotBlank()) {
                try {
                    val textFilter = TextObjectFilterRender()
                    display.glInterface.addFilter(textFilter)
                    textFilter.setText(overlayText, 28f, Color.WHITE)
                    textFilter.setDefaultScale(
                        display.streamWidth.coerceAtLeast(720),
                        display.streamHeight.coerceAtLeast(1280)
                    )
                    textFilter.setPosition(TranslateTo.TOP_LEFT)
                } catch (_: Exception) {
                }
            }

            StreamStateBridge.updateScreenStreamState(StreamConnectionState.CONNECTING)
            display.startStream(fullRtmpUrl)
            rtmpDisplay = display
        } catch (e: Exception) {
            StreamStateBridge.updateScreenStreamState(StreamConnectionState.ERROR)
            StreamStateBridge.emitScreenStatus("Error share screen: ${e.localizedMessage}")
            stopSelfAndCleanup()
        }
    }

    private fun stopSelfAndCleanup() {
        try {
            if (rtmpDisplay?.isStreaming == true) {
                rtmpDisplay?.stopStream()
            }
        } catch (_: Exception) {
        }
        rtmpDisplay = null
        StreamStateBridge.updateScreenStreamState(StreamConnectionState.OFFLINE)
        StreamStateBridge.updateScreenBitrate(0)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        try {
            if (rtmpDisplay?.isStreaming == true) {
                rtmpDisplay?.stopStream()
            }
        } catch (_: Exception) {
        }
        rtmpDisplay = null
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            1,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.screen_capture_notification_title))
            .setContentText(getString(R.string.screen_capture_notification_text))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.fg_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "denz_screen_capture_channel"
        private const val NOTIFICATION_ID = 1002
        private const val ACTION_START = "com.example.stream.SCREEN_START"
        private const val ACTION_STOP = "com.example.stream.SCREEN_STOP"
        private const val EXTRA_RTMP_URL = "extra_rtmp_url"
        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_PROJECTION_DATA = "extra_projection_data"
        private const val EXTRA_OVERLAY_TEXT = "extra_overlay_text"
        private const val EXTRA_TEXT_OVERLAY_ENABLED = "extra_text_overlay_enabled"

        fun start(
            context: Context,
            fullRtmpUrl: String,
            resultCode: Int,
            projectionData: Intent,
            textOverlayEnabled: Boolean,
            overlayText: String
        ) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RTMP_URL, fullRtmpUrl)
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_PROJECTION_DATA, projectionData)
                putExtra(EXTRA_TEXT_OVERLAY_ENABLED, textOverlayEnabled)
                putExtra(EXTRA_OVERLAY_TEXT, overlayText)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
