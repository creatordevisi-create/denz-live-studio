package com.example.stream

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.EGL14
import android.opengl.EGLContext
import android.os.Handler
import android.os.Looper
import android.util.Size
import android.view.Surface
import android.view.SurfaceHolder
import com.example.model.CameraEffect
import com.pedro.common.ConnectChecker
import com.pedro.encoder.input.gl.SurfaceManager
import com.pedro.encoder.input.gl.render.filters.BaseFilterRender
import com.pedro.encoder.input.gl.render.filters.BeautyFilterRender
import com.pedro.encoder.input.gl.render.filters.BrightnessFilterRender
import com.pedro.encoder.input.gl.render.filters.EarlyBirdFilterRender
import com.pedro.encoder.input.gl.render.filters.GlitchFilterRender
import com.pedro.encoder.input.gl.render.filters.GreyScaleFilterRender
import com.pedro.encoder.input.gl.render.filters.NoiseFilterRender
import com.pedro.encoder.input.gl.render.filters.SepiaFilterRender
import com.pedro.encoder.input.gl.render.filters.`object`.GifObjectFilterRender
import com.pedro.encoder.input.gl.render.filters.`object`.ImageObjectFilterRender
import com.pedro.encoder.input.gl.render.filters.`object`.TextObjectFilterRender
import com.pedro.encoder.input.video.CameraHelper
import com.pedro.encoder.utils.gl.AspectRatioMode
import com.pedro.encoder.utils.gl.TranslateTo
import com.pedro.library.rtmp.RtmpCamera2
import com.pedro.library.view.OpenGlView
import java.io.InputStream
import kotlin.math.abs

private class SafeSurfaceManager : SurfaceManager() {
    override fun release() {
        val display = eglDisplay
        if (isReady || (display != null && display != EGL14.EGL_NO_DISPLAY)) {
            runCatching { super.release() }
        }
    }

    override fun eglSetup(
        width: Int,
        height: Int,
        surface: Surface?,
        eglContext: EGLContext?
    ) {
        if (isReady) return
        if (surface != null && !surface.isValid) return
        super.eglSetup(width, height, surface, eglContext)
    }
}

class SafeOpenGlView(context: Context) : OpenGlView(context) {
    private val glStateLock = Any()

    @Volatile
    private var glSessionActive = false

    init {
        installSafeSurfaceManagers()
    }

    private fun installSafeSurfaceManagers() {
        val fieldNames = arrayOf("surfaceManager", "surfaceManagerPhoto", "surfaceManagerEncoder")
        for (name in fieldNames) {
            runCatching {
                val field = OpenGlView::class.java.getDeclaredField(name)
                field.isAccessible = true
                field.set(this, SafeSurfaceManager())
            }
        }
    }

    override fun start() {
        synchronized(glStateLock) {
            if (isRunning || glSessionActive) return
            val surface = holder.surface
            if (surface == null || !surface.isValid) return
            glSessionActive = true
        }
        try {
            super.start()
        } catch (t: Throwable) {
            synchronized(glStateLock) {
                glSessionActive = false
            }
            throw t
        }
    }

    override fun stop() {
        synchronized(glStateLock) {
            if (!isRunning && !glSessionActive) return
            glSessionActive = false
        }
        try {
            super.stop()
        } catch (_: Exception) {
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        stop()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }
}

class LiveStreamManager(
    private val context: Context,
    private val onConnectionSuccess: () -> Unit,
    private val onConnectionFailed: (String) -> Unit,
    private val onDisconnect: () -> Unit,
    private val onBitrateUpdated: (Int) -> Unit,
    private val onResolutionChanged: (String) -> Unit
) {

    private var rtmpCamera2: RtmpCamera2? = null
    private var openGlView: OpenGlView? = null
    private var surfaceCallback: SurfaceHolder.Callback? = null
    private var isSurfaceReady = false
    private var isFrontCamera = true
    private var lastPreviewWidth = 1080
    private var lastPreviewHeight = 1920

    private var currentCameraEffect: CameraEffect = CameraEffect.NORMAL
    private val activeEffectFilters = mutableListOf<BaseFilterRender>()
    private var textFilter: TextObjectFilterRender? = null
    private var giftImageFilter: ImageObjectFilterRender? = null
    private var giftGifFilter: GifObjectFilterRender? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var clearGiftRunnable: Runnable? = null
    private val voiceCleanupEffect = VoiceCleanupAudioEffect()

    private val connectChecker = object : ConnectChecker {
        override fun onConnectionStarted(url: String) {}

        override fun onConnectionSuccess() {
            mainHandler.post { onConnectionSuccess.invoke() }
        }

        override fun onConnectionFailed(reason: String) {
            mainHandler.post {
                stopStream()
                onConnectionFailed.invoke(reason)
            }
        }

        override fun onNewBitrate(bitrate: Long) {
            val kbps = (bitrate / 1000L).toInt()
            mainHandler.post { onBitrateUpdated.invoke(kbps) }
        }

        override fun onDisconnect() {
            mainHandler.post { onDisconnect.invoke() }
        }

        override fun onAuthError() {
            mainHandler.post {
                stopStream()
                onConnectionFailed.invoke("Autentikasi RTMP gagal")
            }
        }

        override fun onAuthSuccess() {}
    }

    fun attachOpenGlView(view: OpenGlView) {
        if (openGlView === view) return
        openGlView?.let { prevView ->
            detachOpenGlView(prevView)
        }
        openGlView = view
        isSurfaceReady = view.holder.surface?.isValid == true
        applyPreviewAspectRatio(view)
        rtmpCamera2 = RtmpCamera2(view, connectChecker)

        val callback = object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                isSurfaceReady = holder.surface?.isValid == true
                if (isSurfaceReady) {
                    applyPreviewAspectRatio(view)
                    startPreviewSafe()
                    if (currentCameraEffect != CameraEffect.NORMAL) {
                        applyEffectFiltersOnGl(currentCameraEffect)
                    }
                }
            }

            override fun surfaceChanged(
                holder: SurfaceHolder,
                format: Int,
                width: Int,
                height: Int
            ) {
                isSurfaceReady = holder.surface?.isValid == true
                if (isSurfaceReady) {
                    applyPreviewAspectRatio(view)
                    syncCameraOrientation(view)
                }
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                isSurfaceReady = false
                val camera = rtmpCamera2 ?: return
                try {
                    if (camera.isStreaming) {
                        camera.stopStream()
                    }
                    if (camera.isOnPreview) {
                        camera.stopPreview()
                    }
                } catch (_: Exception) {
                }
            }
        }
        surfaceCallback = callback
        view.holder.addCallback(callback)
    }

    fun detachOpenGlView(view: OpenGlView) {
        if (openGlView !== view) return
        surfaceCallback?.let { cb ->
            runCatching { view.holder.removeCallback(cb) }
        }
        surfaceCallback = null
        release()
    }

    fun onHostResume() {
        if (isSurfaceReady) {
            startPreviewSafe()
            if (currentCameraEffect != CameraEffect.NORMAL && activeEffectFilters.isEmpty()) {
                applyEffectFiltersOnGl(currentCameraEffect)
            }
        }
    }

    fun onHostPause() {
        val camera = rtmpCamera2 ?: return
        try {
            if (camera.isStreaming) {
                camera.stopStream()
            }
            if (camera.isOnPreview) {
                camera.stopPreview()
            }
        } catch (_: Exception) {
        }
    }

    private fun applyPreviewAspectRatio(view: OpenGlView? = openGlView) {
        val targetView = view ?: return
        try {
            // AspectRatioMode.Fill = FILL_CENTER (centerCrop) tanpa distorsi/gepeng
            targetView.setAspectRatioMode(AspectRatioMode.Fill)
        } catch (_: Exception) {
        }
    }

    private fun resolveCameraRotation(): Int = CameraHelper.getCameraOrientation(context)

    private fun syncCameraOrientation(
        view: OpenGlView? = openGlView,
        rawWidth: Int = lastPreviewWidth,
        rawHeight: Int = lastPreviewHeight
    ) {
        val targetView = view ?: return
        val rotation = resolveCameraRotation()
        val isPortraitRotation = rotation == 90 || rotation == 270
        val orientedW = if (isPortraitRotation) minOf(rawWidth, rawHeight) else maxOf(rawWidth, rawHeight)
        val orientedH = if (isPortraitRotation) maxOf(rawWidth, rawHeight) else minOf(rawWidth, rawHeight)
        try {
            targetView.setAspectRatioMode(AspectRatioMode.Fill)
            targetView.setRotation(rotation)
            targetView.setEncoderSize(orientedW.coerceAtLeast(1), orientedH.coerceAtLeast(1))
        } catch (_: Exception) {
        }
    }

    private fun chooseBest16By9Size(supportedSizes: List<Size>): Size? {
        if (supportedSizes.isEmpty()) return null

        val exact1080p = supportedSizes.firstOrNull {
            (it.width == 1920 && it.height == 1080) || (it.width == 1080 && it.height == 1920)
        }
        if (exact1080p != null) return exact1080p

        val exact720p = supportedSizes.firstOrNull {
            (it.width == 1280 && it.height == 720) || (it.width == 720 && it.height == 1280)
        }
        if (exact720p != null) return exact720p

        val targetRatio = 16f / 9f
        val best16By9 = supportedSizes
            .filter { size ->
                val longSide = maxOf(size.width, size.height).toFloat()
                val shortSide = minOf(size.width, size.height).toFloat().coerceAtLeast(1f)
                abs((longSide / shortSide) - targetRatio) <= 0.05f
            }
            .maxByOrNull { it.width * it.height }

        return best16By9 ?: supportedSizes.maxByOrNull { it.width * it.height }
    }

    fun startPreviewSafe() {
        val camera = rtmpCamera2 ?: return
        val view = openGlView ?: return
        if (!isSurfaceReady || view.holder.surface?.isValid != true) return
        if (camera.isOnPreview) {
            syncCameraOrientation(view)
            return
        }

        val rotation = resolveCameraRotation()
        applyPreviewAspectRatio(view)
        val facing = if (isFrontCamera) CameraHelper.Facing.FRONT else CameraHelper.Facing.BACK
        try {
            val supportedSizes = if (isFrontCamera) {
                camera.resolutionsFront
            } else {
                camera.resolutionsBack
            }
            val chosen = chooseBest16By9Size(supportedSizes)

            if (chosen != null) {
                lastPreviewWidth = chosen.width
                lastPreviewHeight = chosen.height
                camera.startPreview(facing, chosen.width, chosen.height, rotation)
                val isPortraitRotation = rotation == 90 || rotation == 270
                val displayW = if (isPortraitRotation) minOf(chosen.width, chosen.height) else maxOf(chosen.width, chosen.height)
                val displayH = if (isPortraitRotation) maxOf(chosen.width, chosen.height) else minOf(chosen.width, chosen.height)
                onResolutionChanged("${displayW}x${displayH}")
            } else {
                camera.startPreview(facing)
                onResolutionChanged("720x1280")
            }
            syncCameraOrientation(view, lastPreviewWidth, lastPreviewHeight)
        } catch (_: Exception) {
            try {
                if (!camera.isOnPreview && view.holder.surface?.isValid == true) {
                    camera.startPreview(facing)
                    syncCameraOrientation(view, lastPreviewWidth, lastPreviewHeight)
                    onResolutionChanged("720x1280")
                }
            } catch (_: Exception) {
            }
        }
    }

    fun startStream(fullRtmpUrl: String): Boolean {
        val camera = rtmpCamera2 ?: run {
            onConnectionFailed("Kamera belum siap")
            return false
        }
        if (fullRtmpUrl.isBlank() || !fullRtmpUrl.startsWith("rtmp")) {
            onConnectionFailed("URL RTMP atau Stream Key tidak valid")
            return false
        }
        if (camera.isStreaming) return true

        val rotation = CameraHelper.getCameraOrientation(context)
        val audioPrepared = RtmpAudioConfig.prepareCameraAudio(context, camera, voiceCleanupEffect)
        if (!audioPrepared) {
            onConnectionFailed("Gagal menyiapkan encoder audio (44100 Hz / Mono / 128 kbps)")
            return false
        }

        // Prioritas resolusi vertikal 1080x1920 @ 30fps / 3000 kbps, fallback aman 720x1280
        var videoPrepared = camera.prepareVideo(
            1920,
            1080,
            30,
            3000 * 1024,
            rotation
        )
        if (videoPrepared) {
            onResolutionChanged("1080x1920")
        } else {
            videoPrepared = camera.prepareVideo(
                1280,
                720,
                30,
                2500 * 1024,
                rotation
            )
            if (videoPrepared) {
                onResolutionChanged("720x1280")
            }
        }

        if (!videoPrepared) {
            onConnectionFailed("Perangkat tidak mendukung encoder video 1080p atau 720p")
            return false
        }

        applyPreviewAspectRatio()
        camera.startStream(fullRtmpUrl)
        return true
    }

    fun stopStream() {
        val camera = rtmpCamera2 ?: return
        if (camera.isStreaming) {
            camera.stopStream()
        }
    }

    fun switchCamera(): Boolean {
        val camera = rtmpCamera2 ?: return isFrontCamera
        val view = openGlView
        try {
            camera.switchCamera()
            isFrontCamera = !isFrontCamera
            val supportedSizes = if (isFrontCamera) {
                camera.resolutionsFront
            } else {
                camera.resolutionsBack
            }
            chooseBest16By9Size(supportedSizes)?.let { chosen ->
                lastPreviewWidth = chosen.width
                lastPreviewHeight = chosen.height
                val rotation = resolveCameraRotation()
                val isPortraitRotation = rotation == 90 || rotation == 270
                val displayW = if (isPortraitRotation) minOf(chosen.width, chosen.height) else maxOf(chosen.width, chosen.height)
                val displayH = if (isPortraitRotation) maxOf(chosen.width, chosen.height) else minOf(chosen.width, chosen.height)
                onResolutionChanged("${displayW}x${displayH}")
            }
            syncCameraOrientation(view, lastPreviewWidth, lastPreviewHeight)
            view?.post {
                syncCameraOrientation(view, lastPreviewWidth, lastPreviewHeight)
                view.requestLayout()
            }
        } catch (e: Exception) {
            onConnectionFailed("Gagal mengganti kamera: ${e.localizedMessage}")
        }
        return isFrontCamera
    }

    fun setCameraEffect(effect: CameraEffect) {
        currentCameraEffect = effect
        if (!isSurfaceReady) return
        applyEffectFiltersOnGl(effect)
    }

    private fun applyEffectFiltersOnGl(effect: CameraEffect) {
        val camera = rtmpCamera2 ?: return
        val view = openGlView ?: return
        if (!view.isRunning) return

        try {
            // Hapus hanya filter efek kamera agar Text & Gift Overlay tetap utuh
            activeEffectFilters.forEach { existing ->
                try {
                    camera.glInterface.removeFilter(existing)
                } catch (_: Exception) {
                }
            }
            activeEffectFilters.clear()

            val newFilters: List<BaseFilterRender> = when (effect) {
                CameraEffect.NORMAL -> emptyList()
                CameraEffect.BEAUTY -> listOf(BeautyFilterRender())
                CameraEffect.HORROR_DARK -> listOf(
                    EarlyBirdFilterRender(),
                    BrightnessFilterRender().apply { setBrightness(-0.08f) }
                )
                CameraEffect.SEPIA -> listOf(SepiaFilterRender())
                CameraEffect.BLACK_WHITE -> listOf(GreyScaleFilterRender())
                CameraEffect.GLITCH_NOISE -> listOf(
                    GlitchFilterRender(),
                    NoiseFilterRender().apply { strength = 18f }
                )
            }

            // Sisipkan di indeks 0 secara terbalik agar urutan shader tetap benar & berada di belakang overlay teks/gift
            newFilters.asReversed().forEach { filter ->
                camera.glInterface.addFilter(0, filter)
            }
            activeEffectFilters.addAll(newFilters)
        } catch (_: Exception) {
        }
    }

    fun setTextOverlay(enabled: Boolean, text: String) {
        val camera = rtmpCamera2 ?: return
        val view = openGlView ?: return
        if (!isSurfaceReady || !view.isRunning) return
        try {
            textFilter?.let { existing ->
                camera.glInterface.removeFilter(existing)
                textFilter = null
            }
            if (enabled && text.isNotBlank()) {
                val filter = TextObjectFilterRender()
                camera.glInterface.addFilter(filter)
                filter.setText(text, 28f, Color.WHITE)
                filter.setDefaultScale(
                    camera.streamWidth.coerceAtLeast(720),
                    camera.streamHeight.coerceAtLeast(1280)
                )
                filter.setPosition(TranslateTo.TOP_LEFT)
                textFilter = filter
            }
        } catch (_: Exception) {
        }
    }

    fun showGiftOverlay(username: String, giftName: String, durationMs: Long = 4000L) {
        val camera = rtmpCamera2 ?: return
        val view = openGlView ?: return
        if (!isSurfaceReady || !view.isRunning) return

        clearGiftOverlay()
        try {
            val badgeBitmap = createGiftBadgeBitmap(username, giftName)
            val filter = ImageObjectFilterRender()
            camera.glInterface.addFilter(filter)
            filter.setImage(badgeBitmap)
            filter.setDefaultScale(
                camera.streamWidth.coerceAtLeast(720),
                camera.streamHeight.coerceAtLeast(1280)
            )
            filter.setPosition(TranslateTo.TOP)
            giftImageFilter = filter

            val runnable = Runnable { clearGiftOverlay() }
            clearGiftRunnable = runnable
            mainHandler.postDelayed(runnable, durationMs)
        } catch (_: Exception) {
        }
    }

    fun showGiftGifOverlay(gifStream: InputStream, durationMs: Long = 4000L) {
        val camera = rtmpCamera2 ?: return
        val view = openGlView ?: return
        if (!isSurfaceReady || !view.isRunning) return

        clearGiftOverlay()
        try {
            val filter = GifObjectFilterRender()
            camera.glInterface.addFilter(filter)
            filter.setGif(gifStream)
            filter.setDefaultScale(
                camera.streamWidth.coerceAtLeast(720),
                camera.streamHeight.coerceAtLeast(1280)
            )
            filter.setPosition(TranslateTo.CENTER)
            giftGifFilter = filter

            val runnable = Runnable { clearGiftOverlay() }
            clearGiftRunnable = runnable
            mainHandler.postDelayed(runnable, durationMs)
        } catch (_: Exception) {
        }
    }

    fun clearGiftOverlay() {
        clearGiftRunnable?.let { mainHandler.removeCallbacks(it) }
        clearGiftRunnable = null
        val camera = rtmpCamera2
        val view = openGlView
        if (camera != null && view != null && view.isRunning) {
            try {
                giftImageFilter?.let {
                    camera.glInterface.removeFilter(it)
                }
                giftGifFilter?.let {
                    camera.glInterface.removeFilter(it)
                }
            } catch (_: Exception) {
            }
        }
        giftImageFilter = null
        giftGifFilter = null
    }

    fun isStreaming(): Boolean = rtmpCamera2?.isStreaming == true

    fun release() {
        clearGiftOverlay()
        surfaceCallback?.let { cb ->
            openGlView?.let { view ->
                runCatching { view.holder.removeCallback(cb) }
            }
        }
        surfaceCallback = null
        val camera = rtmpCamera2
        try {
            if (camera?.isStreaming == true) {
                camera.stopStream()
            }
            if (camera?.isOnPreview == true) {
                camera.stopPreview()
            }
        } catch (_: Exception) {
        }
        activeEffectFilters.clear()
        textFilter = null
        rtmpCamera2 = null
        openGlView = null
        isSurfaceReady = false
    }

    private fun createGiftBadgeBitmap(username: String, giftName: String): Bitmap {
        val width = 640
        val height = 140
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    Color.argb(235, 254, 44, 85),
                    Color.argb(235, 255, 160, 0)
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        val rect = RectF(8f, 8f, width - 8f, height - 8f)
        canvas.drawRoundRect(rect, 64f, 64f, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.argb(255, 255, 213, 79)
        }
        canvas.drawRoundRect(rect, 64f, 64f, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(255, 255, 248, 225)
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        canvas.drawText("★ GIFT: $giftName", 40f, 62f, titlePaint)
        canvas.drawText("Dari @$username", 40f, 106f, subtitlePaint)
        return bitmap
    }
}
