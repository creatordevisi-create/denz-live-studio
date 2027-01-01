package com.example.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.model.QueuedGiftVideo
import com.example.model.TikTokComment
import com.example.stream.ScreenCaptureService
import com.example.stream.StreamStateBridge
import com.example.ui.components.clearOverlayAvatarCache
import com.example.ui.components.createInitialAvatarBitmap
import com.example.ui.components.loadCachedCircularAvatarBitmap
import com.example.webgame.WebGameBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Layer 1: Pass-through overlay (tidak mengganggu sentuhan jari saat main game)
    private var hudOverlayView: FrameLayout? = null
    private var commentsContainer: LinearLayout? = null
    private var likesStage: FrameLayout? = null
    private var giftBannerContainer: LinearLayout? = null
    private var giftBannerAvatar: ImageView? = null
    private var giftBannerTitle: TextView? = null
    private var giftBannerTierBadge: TextView? = null
    private var giftBannerSub: TextView? = null
    private var giftBannerComboBadge: TextView? = null
    private var joinGreetingContainer: LinearLayout? = null
    private var joinGreetingAvatar: ImageView? = null
    private var joinGreetingText: TextView? = null
    private var videoOverlayContainer: FrameLayout? = null
    private var mediaPlayer: MediaPlayer? = null

    // Layer 2: Draggable floating control bubble
    private var controlBubbleView: LinearLayout? = null
    private var controlMenuLayout: LinearLayout? = null
    private var toggleCommentsBtn: TextView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var isCommentsVisible = true
    private var isMenuExpanded = false
    private var giftBannerJob: Job? = null
    private var joinGreetingJob: Job? = null
    private var giftAvatarLoadJob: Job? = null
    private var joinAvatarLoadJob: Job? = null
    private var isJoinPillVisible = false
    private val giftComboTracker = GiftComboTracker()
    private val joinPillGuard = JoinPillQueueGuard()

    private val videoQueue = ArrayDeque<QueuedGiftVideo>()
    private var isPlayingVideo = false
    private var videoFallbackJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (hudOverlayView == null) {
            setupOverlays()
            observeStreamEvents()
            _isRunning.value = true
        }
        return START_STICKY
    }

    private fun setupOverlays() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        // 1. Pass-through layer (FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE)
        val rootHud = FrameLayout(this)

        // Full-screen Gift Video Container (pass-through)
        val videoContainer = FrameLayout(this).apply {
            visibility = View.GONE
        }
        rootHud.addView(
            videoContainer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        videoOverlayContainer = videoContainer

        // Likes animation stage (kanan bawah)
        val likesLayout = FrameLayout(this)
        val likesLp = FrameLayout.LayoutParams(dp(120), dp(260)).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            bottomMargin = dp(90)
            marginEnd = dp(12)
        }
        rootHud.addView(likesLayout, likesLp)
        likesStage = likesLayout

        // Panel Komentar Mini (kiri bawah)
        val commentColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM
        }
        val commentLp = FrameLayout.LayoutParams(dp(230), FrameLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            marginStart = dp(12)
            bottomMargin = dp(24)
        }
        rootHud.addView(commentColumn, commentLp)
        commentsContainer = commentColumn

        // Notifikasi Penonton Masuk (kiri bawah di atas komentar): frosted glass pill + avatar bulat asli
        val joinRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            alpha = 0f
            setPadding(dp(5), dp(4), dp(11), dp(4))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.argb(182, 18, 26, 42),
                    Color.argb(150, 12, 18, 30)
                )
            ).apply {
                cornerRadius = dp(999).toFloat()
                setStroke(1, Color.argb(82, 0, 242, 234))
            }
        }
        val joinAvatar = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        joinRow.addView(joinAvatar, LinearLayout.LayoutParams(dp(22), dp(22)).apply {
            marginEnd = dp(6)
        })
        val joinText = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
        }
        joinRow.addView(joinText)
        val joinLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            marginStart = dp(12)
            bottomMargin = dp(200)
        }
        rootHud.addView(joinRow, joinLp)
        joinGreetingContainer = joinRow
        joinGreetingAvatar = joinAvatar
        joinGreetingText = joinText

        // Kartu Gift/GIF Bertingkat (atas tengah, pass-through, tanpa flash/strobo layar penuh)
        val giftBanner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.argb(228, 30, 36, 52), Color.argb(228, 16, 22, 34))
            ).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(2), Color.rgb(0, 242, 234))
            }
        }
        val gAvatar = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        giftBanner.addView(gAvatar, LinearLayout.LayoutParams(dp(38), dp(38)).apply {
            marginEnd = dp(10)
        })

        val gTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val gHeaderRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val gTitle = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val gTier = TextView(this).apply {
            setTextColor(Color.rgb(0, 242, 234))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(6), dp(2), dp(6), dp(2))
            background = GradientDrawable().apply {
                setColor(Color.argb(170, 11, 14, 23))
                cornerRadius = dp(6).toFloat()
                setStroke(dp(1), Color.rgb(0, 242, 234))
            }
        }
        gHeaderRow.addView(gTitle)
        gHeaderRow.addView(gTier, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(6) })

        val gSub = TextView(this).apply {
            setTextColor(Color.rgb(235, 242, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        gTextCol.addView(gHeaderRow)
        gTextCol.addView(gSub)
        giftBanner.addView(gTextCol, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val gCombo = TextView(this).apply {
            visibility = View.GONE
            setTextColor(Color.rgb(255, 213, 79))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(9), dp(4), dp(9), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.argb(215, 11, 14, 23))
                cornerRadius = dp(999).toFloat()
                setStroke(dp(1), Color.rgb(255, 213, 79))
            }
        }
        giftBanner.addView(gCombo, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(10) })

        val giftLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            topMargin = dp(48)
        }
        rootHud.addView(giftBanner, giftLp)
        giftBannerContainer = giftBanner
        giftBannerAvatar = gAvatar
        giftBannerTitle = gTitle
        giftBannerTierBadge = gTier
        giftBannerSub = gSub
        giftBannerComboBadge = gCombo

        val hudParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(rootHud, hudParams)
        hudOverlayView = rootHud

        // 2. Draggable Floating Control Bubble
        val bubbleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val menuLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.argb(230, 20, 25, 38))
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.rgb(46, 56, 82))
            }
        }

        val toggleBtn = TextView(this).apply {
            text = "Sembunyi Komen"
            setTextColor(Color.rgb(0, 242, 234))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener {
                isCommentsVisible = !isCommentsVisible
                commentsContainer?.visibility = if (isCommentsVisible) View.VISIBLE else View.GONE
                text = if (isCommentsVisible) "Sembunyi Komen" else "Tampil Komen"
            }
        }

        val stopLiveBtn = TextView(this).apply {
            text = "STOP LIVE"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.rgb(254, 44, 85))
                cornerRadius = dp(18).toFloat()
            }
            setOnClickListener {
                ScreenCaptureService.stop(this@FloatingOverlayService)
                StreamStateBridge.requestStopGameLive()
                stopSelf()
            }
        }

        val retryWsBtn = TextView(this).apply {
            text = "Coba Lagi WS"
            setTextColor(Color.rgb(255, 213, 79))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener {
                StreamStateBridge.requestWsReconnect()
            }
        }

        menuLayout.addView(toggleBtn)
        val retryLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(4) }
        menuLayout.addView(retryWsBtn, retryLp)
        val stopLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(6) }
        menuLayout.addView(stopLiveBtn, stopLp)
        toggleCommentsBtn = toggleBtn
        controlMenuLayout = menuLayout

        val bubbleBtn = TextView(this).apply {
            text = "LIVE"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(235, 11, 14, 23))
                setStroke(dp(2), Color.rgb(254, 44, 85))
            }
        }

        val cParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(12)
            y = dp(180)
        }
        bubbleParams = cParams

        bubbleBtn.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f
            private var isDrag = false

            override fun onTouch(v: View?, event: MotionEvent): Boolean {
                val lp = bubbleParams ?: return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = lp.x
                        startY = lp.y
                        touchX = event.rawX
                        touchY = event.rawY
                        isDrag = false
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = (touchX - event.rawX).toInt()
                        val dy = (event.rawY - touchY).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) {
                            isDrag = true
                        }
                        lp.x = (startX + dx).coerceAtLeast(0)
                        lp.y = (startY + dy).coerceAtLeast(0)
                        windowManager?.updateViewLayout(bubbleRow, lp)
                        return true
                    }

                    MotionEvent.ACTION_UP -> {
                        if (!isDrag) {
                            isMenuExpanded = !isMenuExpanded
                            controlMenuLayout?.visibility =
                                if (isMenuExpanded) View.VISIBLE else View.GONE
                        }
                        return true
                    }
                }
                return false
            }
        })

        bubbleRow.addView(menuLayout)
        val bubbleLp = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
            marginStart = dp(6)
        }
        bubbleRow.addView(bubbleBtn, bubbleLp)

        wm.addView(bubbleRow, cParams)
        controlBubbleView = bubbleRow
    }

    private fun observeStreamEvents() {
        serviceScope.launch {
            StreamStateBridge.isFloatingInteractionEnabled.collect { enabled ->
                hudOverlayView?.visibility = if (enabled) View.VISIBLE else View.GONE
                if (!enabled) {
                    giftBannerJob?.cancel()
                    giftAvatarLoadJob?.cancel()
                    giftComboTracker.clear()
                    giftBannerContainer?.visibility = View.GONE
                    joinGreetingJob?.cancel()
                    joinAvatarLoadJob?.cancel()
                    isJoinPillVisible = false
                    joinGreetingContainer?.visibility = View.GONE
                    videoFallbackJob?.cancel()
                    videoQueue.clear()
                    releaseMediaPlayer()
                    isPlayingVideo = false
                    videoOverlayContainer?.removeAllViews()
                    videoOverlayContainer?.visibility = View.GONE
                }
            }
        }

        serviceScope.launch {
            StreamStateBridge.comments.collect { list ->
                renderMiniComments(list.takeLast(5))
            }
        }

        serviceScope.launch {
            StreamStateBridge.joinEvents.collect { join ->
                if (!StreamStateBridge.isFloatingInteractionEnabled.value) return@collect
                val pending = if (isJoinPillVisible) 1 else 0
                if (!joinPillGuard.shouldDisplay(join.username, pendingCount = pending)) {
                    return@collect
                }
                showFloatingJoinPill(join.username, join.avatarUrl)
            }
        }

        serviceScope.launch {
            StreamStateBridge.likeEvents.collect { like ->
                if (!StreamStateBridge.isFloatingInteractionEnabled.value) return@collect
                val burst = like.count.coerceIn(1, 5)
                repeat(burst) { idx ->
                    launch {
                        delay(idx * 90L)
                        spawnFloatingHeart()
                    }
                }
            }
        }

        serviceScope.launch {
            StreamStateBridge.giftEvents.collect { gift ->
                if (!StreamStateBridge.isFloatingInteractionEnabled.value) return@collect
                showFloatingGiftBanner(gift)
            }
        }

        serviceScope.launch {
            StreamStateBridge.queuedGiftVideoEvents.collect { queuedVideo ->
                if (!StreamStateBridge.isFloatingInteractionEnabled.value) return@collect
                videoQueue.addLast(queuedVideo)
                if (!isPlayingVideo) {
                    playNextGiftVideo()
                }
            }
        }
    }

    private fun renderMiniComments(recent: List<TikTokComment>) {
        val container = commentsContainer ?: return
        container.removeAllViews()
        recent.forEach { item ->
            val capsule = TextView(this).apply {
                text = if (item.isGift) {
                    "🎁 ${item.username}: ${item.comment}"
                } else {
                    "${item.username}: ${item.comment}"
                }
                setTextColor(if (item.isGift) Color.rgb(255, 213, 79) else Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(10), dp(5), dp(10), dp(5))
                background = GradientDrawable().apply {
                    setColor(
                        if (item.isGift) Color.argb(180, 43, 29, 6)
                        else Color.argb(135, 0, 0, 0)
                    )
                    cornerRadius = dp(12).toFloat()
                    if (item.isGift) {
                        setStroke(dp(1), Color.argb(180, 255, 213, 79))
                    }
                }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
            }
            container.addView(capsule, lp)
        }
    }

    private fun showFloatingJoinPill(username: String, avatarUrl: String) {
        val pill = joinGreetingContainer ?: return
        joinGreetingJob?.cancel()
        joinAvatarLoadJob?.cancel()
        isJoinPillVisible = true
        val fallbackBmp = createInitialAvatarBitmap(
            username = username,
            sizePx = dp(22),
            bgColor = Color.rgb(19, 72, 87),
            textColor = Color.WHITE
        )
        joinGreetingAvatar?.setImageBitmap(fallbackBmp)
        joinGreetingText?.text = "${username.trim().removePrefix("@").take(18)} bergabung"
        pill.visibility = View.VISIBLE
        pill.translationY = dp(8).toFloat()
        pill.alpha = 0f
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(pill, View.TRANSLATION_Y, dp(8).toFloat(), 0f),
                ObjectAnimator.ofFloat(pill, View.ALPHA, 0f, 1f)
            )
            duration = 200L
            interpolator = DecelerateInterpolator()
            start()
        }

        if (avatarUrl.isNotBlank() && !avatarUrl.contains("dicebear.com", ignoreCase = true)) {
            joinAvatarLoadJob = serviceScope.launch {
                val realBmp = loadCachedCircularAvatarBitmap(
                    context = this@FloatingOverlayService,
                    rawUrl = avatarUrl,
                    sizePx = dp(28)
                )
                if (realBmp != null && isJoinPillVisible) {
                    joinGreetingAvatar?.setImageBitmap(realBmp)
                }
            }
        }

        joinGreetingJob = serviceScope.launch {
            delay(2_000L)
            AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(pill, View.TRANSLATION_Y, 0f, dp(6).toFloat()),
                    ObjectAnimator.ofFloat(pill, View.ALPHA, pill.alpha, 0f)
                )
                duration = 170L
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        isJoinPillVisible = false
                        pill.visibility = View.GONE
                    }
                })
                start()
            }
        }
    }

    private fun showFloatingGiftBanner(gift: TikTokComment) {
        val giftName = gift.giftName ?: "Gift"
        val isGif = WebGameBridge.isGifMediaName(giftName)
        val display = giftComboTracker.onGift(
            username = gift.username,
            uniqueId = gift.uniqueId,
            avatarUrl = gift.avatarUrl,
            giftName = giftName,
            isGif = isGif,
            rawCoinPerGift = gift.coinValue,
            repeatCount = gift.repeatCount
        )

        val (startColor, endColor, strokeColor) = when (display.tier) {
            GiftTier.LITE -> Triple(
                Color.argb(228, 30, 36, 52),
                Color.argb(228, 16, 22, 34),
                Color.rgb(0, 242, 234)
            )
            GiftTier.GLOW -> Triple(
                Color.argb(228, 16, 42, 56),
                Color.argb(228, 14, 78, 92),
                Color.rgb(0, 242, 234)
            )
            GiftTier.HYPE -> Triple(
                Color.argb(232, 200, 38, 72),
                Color.argb(232, 210, 128, 14),
                Color.rgb(255, 213, 79)
            )
            GiftTier.SULTAN_MYTHIC -> Triple(
                Color.argb(238, 222, 142, 10),
                Color.argb(238, 214, 34, 76),
                Color.rgb(255, 213, 79)
            )
        }

        giftBannerContainer?.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(startColor, endColor)
        ).apply {
            cornerRadius = dp(18).toFloat()
            setStroke(dp(2), strokeColor)
        }
        giftBannerTierBadge?.apply {
            text = display.tier.label
            setTextColor(strokeColor)
            background = GradientDrawable().apply {
                setColor(Color.argb(175, 11, 14, 23))
                cornerRadius = dp(6).toFloat()
                setStroke(dp(1), strokeColor)
            }
        }
        giftBannerTitle?.text = "@${display.username}"
        giftBannerSub?.text = "${display.giftName} • ${display.effectiveCoins} koin"
        if (display.comboCount > 1) {
            giftBannerComboBadge?.text = "x${display.comboCount}"
            giftBannerComboBadge?.visibility = View.VISIBLE
        } else {
            giftBannerComboBadge?.visibility = View.GONE
        }

        giftAvatarLoadJob?.cancel()
        val fallbackBmp = createInitialAvatarBitmap(
            username = display.username,
            sizePx = dp(38),
            bgColor = Color.rgb(20, 25, 38),
            textColor = Color.WHITE
        )
        giftBannerAvatar?.setImageBitmap(fallbackBmp)
        if (display.avatarUrl.isNotBlank() && !display.avatarUrl.contains("dicebear.com", ignoreCase = true)) {
            giftAvatarLoadJob = serviceScope.launch {
                val realBmp = loadCachedCircularAvatarBitmap(
                    context = this@FloatingOverlayService,
                    rawUrl = display.avatarUrl,
                    sizePx = dp(48)
                )
                if (realBmp != null && giftComboTracker.current()?.id == display.id) {
                    giftBannerAvatar?.setImageBitmap(realBmp)
                }
            }
        }

        giftBannerContainer?.visibility = View.VISIBLE
        giftBannerJob?.cancel()
        giftBannerJob = serviceScope.launch {
            delay(display.tier.durationMs)
            giftComboTracker.clear()
            giftBannerContainer?.visibility = View.GONE
        }
    }

    private fun playNextGiftVideo() {
        val next = videoQueue.removeFirstOrNull()
        val container = videoOverlayContainer
        if (next == null || container == null) {
            isPlayingVideo = false
            container?.removeAllViews()
            container?.visibility = View.GONE
            return
        }

        isPlayingVideo = true
        container.removeAllViews()
        container.visibility = View.VISIBLE

        if (!next.videoUri.isNullOrBlank()) {
            val textureView = TextureView(this).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        try {
                            releaseMediaPlayer()
                            mediaPlayer = MediaPlayer().apply {
                                setDataSource(this@FloatingOverlayService, Uri.parse(next.videoUri))
                                setSurface(Surface(surfaceTexture))
                                isLooping = false
                                setOnPreparedListener { it.start() }
                                setOnCompletionListener {
                                    releaseMediaPlayer()
                                    playNextGiftVideo()
                                }
                                setOnErrorListener { _, _, _ ->
                                    releaseMediaPlayer()
                                    playNextGiftVideo()
                                    true
                                }
                                prepareAsync()
                            }
                        } catch (_: Exception) {
                            releaseMediaPlayer()
                            playNextGiftVideo()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) = Unit

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        releaseMediaPlayer()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
            container.addView(
                textureView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        } else {
            // Fallback animasi Hantu Mawar transparan saat bermain game
            val ghostBadge = TextView(this).apply {
                text = "🌹 ${next.giftName} • @${next.username}"
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(18), dp(12), dp(18), dp(12))
                background = GradientDrawable().apply {
                    setColor(Color.argb(190, 254, 44, 85))
                    cornerRadius = dp(24).toFloat()
                    setStroke(dp(2), Color.rgb(255, 213, 79))
                }
            }
            container.addView(
                ghostBadge,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    gravity = Gravity.CENTER
                }
            )
            videoFallbackJob?.cancel()
            videoFallbackJob = serviceScope.launch {
                delay(4000L)
                playNextGiftVideo()
            }
        }
    }

    private fun spawnFloatingHeart() {
        val stage = likesStage ?: return
        val colors = intArrayOf(
            Color.rgb(254, 44, 85),
            Color.rgb(0, 242, 234),
            Color.rgb(255, 213, 79)
        )
        val heart = TextView(this).apply {
            text = "❤"
            setTextColor(colors.random())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, (18..26).random().toFloat())
        }
        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            marginEnd = dp((8..56).random())
        }
        stage.addView(heart, lp)

        val moveY = ObjectAnimator.ofFloat(heart, View.TRANSLATION_Y, 0f, -dp(200).toFloat())
        val swayX = ObjectAnimator.ofFloat(heart, View.TRANSLATION_X, 0f, (-dp(20)..dp(20)).random().toFloat())
        val fadeOut = ObjectAnimator.ofFloat(heart, View.ALPHA, 1f, 0f)
        AnimatorSet().apply {
            playTogether(moveY, swayX, fadeOut)
            duration = 1400L
            interpolator = DecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    stage.removeView(heart)
                }
            })
            start()
        }
    }

    private fun releaseMediaPlayer() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    override fun onDestroy() {
        giftBannerJob?.cancel()
        giftAvatarLoadJob?.cancel()
        joinGreetingJob?.cancel()
        joinAvatarLoadJob?.cancel()
        videoFallbackJob?.cancel()
        giftComboTracker.clear()
        clearOverlayAvatarCache()
        releaseMediaPlayer()
        serviceScope.cancel()
        hudOverlayView?.let { runCatching { windowManager?.removeView(it) } }
        controlBubbleView?.let { runCatching { windowManager?.removeView(it) } }
        hudOverlayView = null
        controlBubbleView = null
        _isRunning.value = false
        super.onDestroy()
    }

    companion object {
        private const val ACTION_STOP = "com.example.overlay.STOP"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingOverlayService::class.java)
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
