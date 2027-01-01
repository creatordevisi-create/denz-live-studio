package com.example.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.model.TikTokComment
import com.example.model.TikTokJoinEvent
import com.example.ui.components.createInitialAvatarBitmap
import com.example.ui.components.loadCachedCircularAvatarBitmap
import com.example.webgame.WebGameBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lightweight pass-through (`FLAG_NOT_TOUCHABLE`) overlay HUD owned by
 * [com.example.audio.BackgroundTtsBridgeService] when playing external APK games
 * without [FloatingOverlayService] active.
 *
 * Displays:
 * 1) Sleek frosted-glass Join pill tucked cleanly beneath the WS micro-pill
 *    with real circular profile avatar (bounded LRU cache, initial fallback),
 *    slide/fade animation (~2s), per-user cooldown & drop-when-busy guard.
 * 2) Tiered Gift/GIF card (Lite / Glow / Hype / Sultan/Mythic) with effective
 *    coins (`coin * repeatCount`), circular real avatar, and `xN` combo counter
 *    updating in-place with zero full-screen flash/strobe.
 */
class LiveEventOverlayHudController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onJoinDropped: ((username: String, reason: String) -> Unit)? = null
) {
    private var windowManager: WindowManager? = null
    private var rootHud: FrameLayout? = null

    private var joinPill: LinearLayout? = null
    private var joinAvatar: ImageView? = null
    private var joinNameText: TextView? = null
    private var joinSubText: TextView? = null
    private var joinLp: FrameLayout.LayoutParams? = null

    private var giftCard: LinearLayout? = null
    private var giftAvatar: ImageView? = null
    private var giftTitle: TextView? = null
    private var giftTierBadge: TextView? = null
    private var giftSub: TextView? = null
    private var giftComboBadge: TextView? = null

    private var joinHideJob: Job? = null
    private var joinAvatarJob: Job? = null
    private var giftHideJob: Job? = null
    private var giftAvatarJob: Job? = null

    private var isJoinVisible = false
    private var activeJoinToken = 0L
    private val joinQueueGuard = JoinPillQueueGuard(
        perUserCooldownMs = JOIN_USER_COOLDOWN_MS,
        maxPending = 1
    )
    private val giftComboTracker = GiftComboTracker()

    private var anchorX = -1
    private var anchorY = -1

    fun ensureAttached(): Boolean {
        if (!Settings.canDrawOverlays(context)) {
            detach()
            return false
        }
        if (rootHud != null) return true

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
        windowManager = wm

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val root = FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
        }

        // 1) Sleek Join pill tucked beneath the WS micro-pill
        val jPill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            alpha = 0f
            setPadding(dp(5), dp(4), dp(10), dp(4))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.argb(182, 18, 26, 42),
                    Color.argb(150, 12, 18, 30)
                )
            ).apply {
                cornerRadius = dp(999).toFloat()
                setStroke(1, Color.argb(80, 0, 242, 234))
            }
        }
        val jAvatar = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        jPill.addView(jAvatar, LinearLayout.LayoutParams(dp(22), dp(22)).apply {
            marginEnd = dp(6)
        })
        val jName = TextView(context).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
        }
        val jSub = TextView(context).apply {
            text = " bergabung"
            setTextColor(Color.argb(215, 165, 243, 252))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            maxLines = 1
            includeFontPadding = false
        }
        jPill.addView(jName, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { width = LinearLayout.LayoutParams.WRAP_CONTENT })
        jPill.addView(jSub)

        val jParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            marginStart = if (anchorX >= 0) anchorX else dp(10)
            topMargin = if (anchorY >= 0) anchorY + dp(34) else dp(70)
        }
        root.addView(jPill, jParams)

        // 2) Tiered Gift/GIF card (top center, clear of game controls, no full-screen flash)
        val gCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            alpha = 0f
            setPadding(dp(10), dp(7), dp(12), dp(7))
        }
        val gAvatar = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        gCard.addView(gAvatar, LinearLayout.LayoutParams(dp(34), dp(34)).apply {
            marginEnd = dp(8)
        })

        val gCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        val gHeader = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val gTitle = TextView(context).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val gTier = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(5), dp(1), dp(5), dp(1))
        }
        gHeader.addView(gTitle)
        gHeader.addView(gTier, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(5) })

        val gSub = TextView(context).apply {
            setTextColor(Color.argb(230, 235, 242, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        gCol.addView(gHeader)
        gCol.addView(gSub)
        gCard.addView(gCol)

        val gCombo = TextView(context).apply {
            visibility = View.GONE
            setTextColor(Color.rgb(255, 213, 79))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), dp(3), dp(8), dp(3))
            background = GradientDrawable().apply {
                setColor(Color.argb(210, 12, 16, 26))
                cornerRadius = dp(999).toFloat()
                setStroke(1, Color.argb(170, 255, 213, 79))
            }
        }
        gCard.addView(gCombo, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(8) })

        val gParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            topMargin = dp(34)
        }
        root.addView(gCard, gParams)

        val wmParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        val added = runCatching {
            wm.addView(root, wmParams)
            true
        }.getOrDefault(false)
        if (!added) return false

        rootHud = root
        joinPill = jPill
        joinAvatar = jAvatar
        joinNameText = jName
        joinSubText = jSub
        joinLp = jParams
        giftCard = gCard
        giftAvatar = gAvatar
        giftTitle = gTitle
        giftTierBadge = gTier
        giftSub = gSub
        giftComboBadge = gCombo
        return true
    }

    fun updateAnchorPosition(pillX: Int, pillY: Int) {
        anchorX = pillX
        anchorY = pillY
        val lp = joinLp ?: return
        lp.marginStart = pillX.coerceAtLeast(dp(6))
        lp.topMargin = (pillY + dp(34)).coerceAtLeast(dp(58))
        joinPill?.layoutParams = lp
    }

    fun showJoin(event: TikTokJoinEvent) {
        if (!ensureAttached()) return
        val cleanUser = event.username.trim().removePrefix("@").ifBlank { return }
        val pending = if (isJoinVisible) 1 else 0
        if (!joinQueueGuard.shouldDisplay(cleanUser, pendingCount = pending)) {
            val reason = if (pending >= 1) "antrean_join_penuh" else "cooldown_join_overlay"
            onJoinDropped?.invoke(cleanUser, reason)
            return
        }

        val pill = joinPill ?: return
        joinHideJob?.cancel()
        joinAvatarJob?.cancel()
        isJoinVisible = true
        val token = ++activeJoinToken

        val displayName = cleanUser.take(18)
        joinNameText?.text = displayName
        joinSubText?.text = " bergabung"

        val fallbackBmp = createInitialAvatarBitmap(
            username = cleanUser,
            sizePx = dp(24),
            bgColor = Color.rgb(22, 68, 86),
            textColor = Color.WHITE
        )
        joinAvatar?.setImageBitmap(fallbackBmp)

        if (event.avatarUrl.isNotBlank() && !event.avatarUrl.contains("dicebear.com", ignoreCase = true)) {
            joinAvatarJob = scope.launch {
                val realBmp = loadCachedCircularAvatarBitmap(
                    context = context,
                    rawUrl = event.avatarUrl,
                    sizePx = dp(28)
                )
                if (realBmp != null && isJoinVisible && activeJoinToken == token) {
                    joinAvatar?.setImageBitmap(realBmp)
                }
            }
        }

        pill.visibility = View.VISIBLE
        pill.translationY = -dp(10).toFloat()
        pill.alpha = 0f
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(pill, View.TRANSLATION_Y, -dp(10).toFloat(), 0f),
                ObjectAnimator.ofFloat(pill, View.ALPHA, 0f, 1f)
            )
            duration = 220L
            interpolator = DecelerateInterpolator()
            start()
        }

        joinHideJob = scope.launch {
            delay(JOIN_DISPLAY_DURATION_MS)
            if (activeJoinToken != token) return@launch
            AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(pill, View.TRANSLATION_Y, 0f, -dp(6).toFloat()),
                    ObjectAnimator.ofFloat(pill, View.ALPHA, pill.alpha, 0f)
                )
                duration = 180L
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (activeJoinToken == token) {
                            pill.visibility = View.GONE
                            isJoinVisible = false
                        }
                    }
                })
                start()
            }
        }
    }

    fun showGift(gift: TikTokComment) {
        if (!ensureAttached()) return
        val card = giftCard ?: return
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
                Color.argb(208, 22, 30, 46),
                Color.argb(208, 14, 20, 32),
                Color.argb(150, 0, 242, 234)
            )
            GiftTier.GLOW -> Triple(
                Color.argb(212, 16, 46, 62),
                Color.argb(212, 12, 72, 86),
                Color.argb(190, 0, 242, 234)
            )
            GiftTier.HYPE -> Triple(
                Color.argb(218, 178, 34, 68),
                Color.argb(218, 186, 114, 18),
                Color.rgb(255, 213, 79)
            )
            GiftTier.SULTAN_MYTHIC -> Triple(
                Color.argb(226, 208, 130, 14),
                Color.argb(226, 196, 30, 72),
                Color.rgb(255, 213, 79)
            )
        }

        card.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(startColor, endColor)
        ).apply {
            cornerRadius = dp(16).toFloat()
            setStroke(dp(1), strokeColor)
        }
        giftTierBadge?.apply {
            text = display.tier.label
            setTextColor(strokeColor)
            background = GradientDrawable().apply {
                setColor(Color.argb(155, 11, 14, 23))
                cornerRadius = dp(6).toFloat()
                setStroke(1, strokeColor)
            }
        }
        giftTitle?.text = "@${display.username.take(18)}"
        giftSub?.text = "${display.giftName} • ${display.effectiveCoins} koin"
        if (display.comboCount > 1) {
            giftComboBadge?.text = "x${display.comboCount}"
            giftComboBadge?.visibility = View.VISIBLE
        } else {
            giftComboBadge?.visibility = View.GONE
        }

        giftAvatarJob?.cancel()
        val fallbackBmp = createInitialAvatarBitmap(
            username = display.username,
            sizePx = dp(34),
            bgColor = Color.rgb(20, 26, 40),
            textColor = Color.WHITE
        )
        giftAvatar?.setImageBitmap(fallbackBmp)
        if (display.avatarUrl.isNotBlank() && !display.avatarUrl.contains("dicebear.com", ignoreCase = true)) {
            giftAvatarJob = scope.launch {
                val realBmp = loadCachedCircularAvatarBitmap(
                    context = context,
                    rawUrl = display.avatarUrl,
                    sizePx = dp(48)
                )
                if (realBmp != null && giftComboTracker.current()?.id == display.id) {
                    giftAvatar?.setImageBitmap(realBmp)
                }
            }
        }

        val wasHidden = card.visibility != View.VISIBLE
        card.visibility = View.VISIBLE
        if (wasHidden) {
            card.translationY = -dp(10).toFloat()
            card.alpha = 0f
            AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(card, View.TRANSLATION_Y, -dp(10).toFloat(), 0f),
                    ObjectAnimator.ofFloat(card, View.ALPHA, 0f, 1f)
                )
                duration = 200L
                interpolator = DecelerateInterpolator()
                start()
            }
        } else {
            // Gentle in-place pop on combo xN update (no strobe/flash)
            card.animate().scaleX(1.04f).scaleY(1.04f).setDuration(90L).withEndAction {
                card.animate().scaleX(1f).scaleY(1f).setDuration(110L).start()
            }.start()
        }

        giftHideJob?.cancel()
        giftHideJob = scope.launch {
            delay(display.tier.durationMs)
            AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(card, View.TRANSLATION_Y, 0f, -dp(6).toFloat()),
                    ObjectAnimator.ofFloat(card, View.ALPHA, card.alpha, 0f)
                )
                duration = 190L
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        giftComboTracker.clear()
                        card.visibility = View.GONE
                    }
                })
                start()
            }
        }
    }

    fun hideAll() {
        joinHideJob?.cancel()
        joinAvatarJob?.cancel()
        giftHideJob?.cancel()
        giftAvatarJob?.cancel()
        isJoinVisible = false
        giftComboTracker.clear()
        joinPill?.visibility = View.GONE
        giftCard?.visibility = View.GONE
    }

    fun detach() {
        hideAll()
        val root = rootHud
        if (root != null) {
            runCatching { windowManager?.removeViewImmediate(root) }
        }
        rootHud = null
        joinPill = null
        joinAvatar = null
        joinNameText = null
        joinSubText = null
        joinLp = null
        giftCard = null
        giftAvatar = null
        giftTitle = null
        giftTierBadge = null
        giftSub = null
        giftComboBadge = null
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()

    companion object {
        const val JOIN_DISPLAY_DURATION_MS = 2_000L
        const val JOIN_USER_COOLDOWN_MS = 12_000L
    }
}
