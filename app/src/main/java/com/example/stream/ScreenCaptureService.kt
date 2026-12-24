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
import android.content.res.Configuration
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import com.example.MainActivity
import com.example.R
import com.example.model.StreamConnectionState
import com.pedro.common.ConnectChecker
import com.pedro.encoder.input.gl.render.filters.`object`.TextObjectFilterRender
import com.pedro.encoder.utils.gl.AspectRatioMode
import com.pedro.encoder.utils.gl.TranslateTo
import com.pedro.library.rtmp.RtmpDisplay

class ScreenCaptureService : Service() {

    private var rtmpDisplay: RtmpDisplay? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var streamIsLandscape: Boolean = false
    private var streamWidthPx: Int = 1080
    private var streamHeightPx: Int = 1920
    private val voiceCleanupEffect = VoiceCleanupAudioEffect()
    private var internalAudioMixer: InternalAudioMixer? = null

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

        val hasLandscapeHint = intent?.hasExtra(EXTRA_IS_LANDSCAPE) == true
        val landscapeHint = if (hasLandscapeHint) {
            intent?.getBooleanExtra(EXTRA_IS_LANDSCAPE, false) == true
        } else {
            detectIsLandscape()
        }

        startScreenStream(
            fullRtmpUrl = rtmpUrl,
            resultCode = resultCode,
            projectionData = projectionData,
            textOverlayEnabled = textOverlayEnabled,
            overlayText = overlayText,
            isLandscape = landscapeHint
        )
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val display = rtmpDisplay ?: return
        if (!display.isStreaming) return
        val nowLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (nowLandscape != streamIsLandscape) {
            runCatching { applyAspectRatioPreserve(display) }
            val orientLabel = if (nowLandscape) "Landscape" else "Portrait"
            val targetRes = if (nowLandscape) "1920x1080" else "1080x1920"
            StreamStateBridge.emitScreenStatus(
                "Orientasi berubah ke $orientLabel • restart Share Screen untuk resolusi $targetRes penuh (anti-gepeng aktif)"
            )
        }
    }

    private fun detectIsLandscape(): Boolean {
        val dmRotation = getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        if (dmRotation == Surface.ROTATION_90 || dmRotation == Surface.ROTATION_270) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = getSystemService(WindowManager::class.java)?.maximumWindowMetrics?.bounds
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width() > bounds.height()
            }
        }
        val metrics = resources.displayMetrics
        if (metrics.widthPixels > 0 && metrics.heightPixels > 0) {
            return metrics.widthPixels > metrics.heightPixels
        }
        return resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    private fun applyAspectRatioPreserve(display: RtmpDisplay) {
        // Cegah gambar gepeng/stretch saat rasio layar HP (mis. 20:9) berbeda dari 16:9 / 9:16
        runCatching {
            val gl = display.glInterface
            val method = gl.javaClass.methods.firstOrNull { m ->
                m.name == "setAspectRatioMode" && m.parameterCount == 1
            }
            if (method != null) {
                method.invoke(gl, AspectRatioMode.Adjust)
            }
        }
    }

    private fun startScreenStream(
        fullRtmpUrl: String,
        resultCode: Int,
        projectionData: Intent,
        textOverlayEnabled: Boolean,
        overlayText: String,
        isLandscape: Boolean
    ) {
        try {
            rtmpDisplay?.let { existing ->
                if (existing.isStreaming) existing.stopStream()
            }

            internalAudioMixer?.let { old ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    old.stopAndRelease()
                }
            }
            internalAudioMixer = null
            voiceCleanupEffect.setInternalAudioMixer(null)

            val display = RtmpDisplay(applicationContext, true, connectChecker)
            display.setIntentResult(resultCode, projectionData)

            val projectionCallback = object : MediaProjection.Callback() {
                override fun onStop() {
                    mainHandler.post {
                        StreamStateBridge.emitScreenStatus("Berbagi layar dihentikan sistem")
                        stopSelfAndCleanup()
                    }
                }
            }

            var activeMixer: InternalAudioMixer? = null
            var callbackAlreadyRegistered = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val projectionManager = getSystemService(MediaProjectionManager::class.java)
                val projection = runCatching {
                    projectionManager?.getMediaProjection(resultCode, projectionData)
                }.getOrNull()

                if (projection != null) {
                    runCatching {
                        projection.registerCallback(projectionCallback, mainHandler)
                        callbackAlreadyRegistered = true
                    }
                    RtmpAudioConfig.attachMediaProjection(display, projection)
                    val mixer = InternalAudioMixer(
                        mediaProjection = projection,
                        sampleRate = RtmpAudioConfig.SAMPLE_RATE_HZ,
                        chunkSizeBytes = RtmpAudioConfig.computeSafeBufferSize()
                    )
                    if (mixer.start()) {
                        activeMixer = mixer
                        internalAudioMixer = mixer
                    } else {
                        mixer.stopAndRelease()
                    }
                }
            }

            if (!callbackAlreadyRegistered) {
                display.setMediaProjectionCallback(projectionCallback)
            }

            val audioOk = RtmpAudioConfig.prepareDisplayAudio(
                context = applicationContext,
                display = display,
                voiceEffect = voiceCleanupEffect,
                internalAudioMixer = activeMixer
            )
            if (!audioOk) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    activeMixer?.stopAndRelease()
                }
                internalAudioMixer = null
                voiceCleanupEffect.setInternalAudioMixer(null)
                StreamStateBridge.updateScreenStreamState(StreamConnectionState.ERROR)
                StreamStateBridge.emitScreenStatus("Gagal menyiapkan audio mikrofon (44100 Hz / Mono / 128 kbps)")
                stopSelfAndCleanup()
                return
            }

            val dpi = resources.displayMetrics.densityDpi.coerceAtLeast(160)
            val candidates = if (isLandscape) {
                listOf(
                    Triple(1920, 1080, 3500 * 1024),
                    Triple(1280, 720, 2500 * 1024)
                )
            } else {
                listOf(
                    Triple(1080, 1920, 3000 * 1024),
                    Triple(720, 1280, 2500 * 1024)
                )
            }

            var videoOk = false
            var chosenW = candidates.first().first
            var chosenH = candidates.first().second
            for ((w, h, bitrate) in candidates) {
                if (display.prepareVideo(w, h, 30, bitrate, 0, dpi)) {
                    videoOk = true
                    chosenW = w
                    chosenH = h
                    break
                }
            }

            if (!videoOk) {
                StreamStateBridge.updateScreenStreamState(StreamConnectionState.ERROR)
                StreamStateBridge.emitScreenStatus("Encoder layar 1080p/720p tidak didukung perangkat")
                stopSelfAndCleanup()
                return
            }

            streamIsLandscape = isLandscape
            streamWidthPx = chosenW
            streamHeightPx = chosenH
            val resLabel = "${chosenW}x${chosenH}"
            StreamStateBridge.updateScreenResolution(resLabel)
            applyAspectRatioPreserve(display)

            if (textOverlayEnabled && overlayText.isNotBlank()) {
                try {
                    val textFilter = TextObjectFilterRender()
                    display.glInterface.addFilter(textFilter)
                    textFilter.setText(overlayText, 28f, Color.WHITE)
                    textFilter.setDefaultScale(
                        display.streamWidth.coerceAtLeast(streamWidthPx),
                        display.streamHeight.coerceAtLeast(streamHeightPx)
                    )
                    textFilter.setPosition(TranslateTo.TOP_LEFT)
                } catch (_: Exception) {
                }
            }

            val orientText = if (isLandscape) "Landscape" else "Portrait"
            StreamStateBridge.updateScreenStreamState(StreamConnectionState.CONNECTING)
            StreamStateBridge.emitScreenStatus("Menghubungkan Share Screen ($orientText $resLabel)…")
            display.startStream(fullRtmpUrl)
            rtmpDisplay = display
        } catch (e: Exception) {
            StreamStateBridge.updateScreenStreamState(StreamConnectionState.ERROR)
            StreamStateBridge.emitScreenStatus("Error share screen: ${e.localizedMessage}")
            stopSelfAndCleanup()
        }
    }

    private fun releaseInternalAudioMixer() {
        voiceCleanupEffect.setInternalAudioMixer(null)
        val mixer = internalAudioMixer
        internalAudioMixer = null
        if (mixer != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mixer.stopAndRelease()
        }
    }

    private fun stopSelfAndCleanup() {
        releaseInternalAudioMixer()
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
        releaseInternalAudioMixer()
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
        private const val EXTRA_IS_LANDSCAPE = "extra_is_landscape"

        fun start(
            context: Context,
            fullRtmpUrl: String,
            resultCode: Int,
            projectionData: Intent,
            textOverlayEnabled: Boolean,
            overlayText: String,
            isLandscape: Boolean? = null
        ) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RTMP_URL, fullRtmpUrl)
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_PROJECTION_DATA, projectionData)
                putExtra(EXTRA_TEXT_OVERLAY_ENABLED, textOverlayEnabled)
                putExtra(EXTRA_OVERLAY_TEXT, overlayText)
                if (isLandscape != null) {
                    putExtra(EXTRA_IS_LANDSCAPE, isLandscape)
                }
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
