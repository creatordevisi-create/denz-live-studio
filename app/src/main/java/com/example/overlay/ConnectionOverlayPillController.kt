package com.example.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.stream.StreamStateBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Renders a sleek, draggable, frosted-glass floating micro-pill above full-screen APK games
 * via `SYSTEM_ALERT_WINDOW`.
 *
 * - Idle GREEN state auto-collapses to a subtle translucent micro-pill (`dot + "214ms"`).
 * - Tap expands the quick-action glass menu:
 *   1) "Coba Konek Ulang Sekarang" (debounced)
 *   2) "Buka Panel WS"
 *   3) "Sembunyikan 30 dtk"
 * - Auto-dims smoothly when untouched and reports anchor position so the Join pill can tuck right underneath.
 */
class ConnectionOverlayPillController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onAnchorMoved: ((xPx: Int, yPx: Int) -> Unit)? = null
) {
    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var dotHalo: FrameLayout? = null
    private var dotCore: View? = null
    private var pillLabel: TextView? = null
    private var pillChip: LinearLayout? = null
    private var actionMenu: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var isMenuOpen = false
    private var isCollapsed = true
    private var hideJob: Job? = null
    private var autoCollapseJob: Job? = null
    private var menuAutoCloseJob: Job? = null
    private var lastRetryTapMs = 0L
    private var lastTone: PillTone? = null
    private var lastPresentation: ConnectionPillPresentation = LiveConnectionFormatter.formatPill(
        LiveConnectionSnapshot()
    )

    fun isAttached(): Boolean = rootContainer != null

    fun currentAnchorPx(): Pair<Int, Int> {
        val lp = layoutParams
        return if (lp != null) lp.x to lp.y else dp(DEFAULT_X_DP) to dp(DEFAULT_Y_DP)
    }

    fun ensureShown(): Boolean {
        if (!Settings.canDrawOverlays(context)) {
            detach()
            return false
        }
        if (rootContainer != null) {
            applyPresentation(lastPresentation)
            return true
        }

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
        windowManager = wm

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
            clipChildren = false
            clipToPadding = false
        }

        val chip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(4), dp(9), dp(4))
            minimumHeight = dp(26)
            elevation = 0f
        }

        // Soft glowing status dot (inner core inside subtle outer halo)
        val halo = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(11), dp(11)).apply {
                marginEnd = dp(5)
            }
        }
        val core = View(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(6), dp(6), Gravity.CENTER)
        }
        halo.addView(core)
        chip.addView(halo)

        val label = TextView(context).apply {
            text = lastPresentation.microLabel
            setTextColor(Color.argb(242, 245, 248, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = 0.02f
            isSingleLine = true
            includeFontPadding = false
        }
        chip.addView(label)

        val menu = buildMiniActionMenu()
        menu.visibility = View.GONE
        menu.alpha = 0f

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(DEFAULT_X_DP)
            y = dp(DEFAULT_Y_DP)
        }

        chip.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var rawStartX = 0f
            private var rawStartY = 0f
            private var dragged = false

            override fun onTouch(v: View?, event: MotionEvent): Boolean {
                val lp = layoutParams ?: return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = lp.x
                        startY = lp.y
                        rawStartX = event.rawX
                        rawStartY = event.rawY
                        dragged = false
                        expandTemporarily()
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - rawStartX).toInt()
                        val dy = (event.rawY - rawStartY).toInt()
                        if (abs(dx) > 8 || abs(dy) > 8) {
                            dragged = true
                        }
                        lp.x = (startX + dx).coerceAtLeast(dp(4))
                        lp.y = (startY + dy).coerceAtLeast(dp(12))
                        runCatching { windowManager?.updateViewLayout(root, lp) }
                        onAnchorMoved?.invoke(lp.x, lp.y)
                        return true
                    }

                    MotionEvent.ACTION_UP -> {
                        if (!dragged) {
                            toggleMenu()
                        } else {
                            scheduleAutoCollapse()
                        }
                        return true
                    }
                }
                return false
            }
        })

        root.addView(chip)
        val menuLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(6)
        }
        root.addView(menu, menuLp)

        val added = runCatching {
            wm.addView(root, params)
            true
        }.getOrDefault(false)

        if (!added) {
            return false
        }

        rootContainer = root
        dotHalo = halo
        dotCore = core
        pillLabel = label
        pillChip = chip
        actionMenu = menu
        layoutParams = params
        onAnchorMoved?.invoke(params.x, params.y)
        applyPresentation(lastPresentation)
        scheduleAutoCollapse()
        return true
    }

    fun update(presentation: ConnectionPillPresentation) {
        val toneChanged = lastTone != null && lastTone != presentation.tone
        lastTone = presentation.tone
        lastPresentation = presentation
        if (!Settings.canDrawOverlays(context)) {
            detach()
            return
        }
        if (rootContainer != null) {
            if (toneChanged && presentation.tone != PillTone.GREEN) {
                isCollapsed = false
                autoCollapseJob?.cancel()
            }
            applyPresentation(presentation)
            if (presentation.tone == PillTone.GREEN && !isMenuOpen) {
                scheduleAutoCollapse()
            }
        }
    }

    fun detach() {
        hideJob?.cancel()
        hideJob = null
        autoCollapseJob?.cancel()
        autoCollapseJob = null
        menuAutoCloseJob?.cancel()
        menuAutoCloseJob = null
        val root = rootContainer
        if (root != null) {
            runCatching { windowManager?.removeViewImmediate(root) }
        }
        rootContainer = null
        dotHalo = null
        dotCore = null
        pillLabel = null
        pillChip = null
        actionMenu = null
        layoutParams = null
        isMenuOpen = false
        isCollapsed = true
        lastTone = null
    }

    private fun buildMiniActionMenu(): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.argb(214, 15, 21, 34))
                cornerRadius = dp(14).toFloat()
                setStroke(1, Color.argb(72, 255, 255, 255))
            }

            addView(
                buildMenuButton("Coba Konek Ulang Sekarang", Color.rgb(0, 242, 234)) {
                    val now = System.currentTimeMillis()
                    if (now - lastRetryTapMs >= RETRY_DEBOUNCE_MS) {
                        lastRetryTapMs = now
                        StreamStateBridge.requestWsReconnect()
                    }
                    collapseMenu()
                }
            )

            addView(
                buildMenuButton("Buka Panel WS", Color.argb(240, 245, 248, 255)) {
                    val openIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(EXTRA_OPEN_WS_PANEL, true)
                    }
                    runCatching { context.startActivity(openIntent) }
                    collapseMenu()
                }
            )

            addView(
                buildMenuButton("Sembunyikan 30 dtk", Color.rgb(255, 213, 79)) {
                    collapseMenu()
                    hideTemporarily()
                }
            )
        }
    }

    private fun buildMenuButton(
        text: String,
        textColor: Int,
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(12), dp(9), dp(12), dp(9))
            minimumHeight = dp(42)
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { onClick() }
        }
    }

    private fun toggleMenu() {
        if (isMenuOpen) {
            collapseMenu()
        } else {
            openMenu()
        }
    }

    private fun openMenu() {
        isMenuOpen = true
        isCollapsed = false
        autoCollapseJob?.cancel()
        menuAutoCloseJob?.cancel()
        applyPresentation(lastPresentation)

        val menu = actionMenu ?: return
        menu.visibility = View.VISIBLE
        menu.translationY = -dp(6).toFloat()
        menu.alpha = 0f
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(menu, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(menu, View.TRANSLATION_Y, -dp(6).toFloat(), 0f)
            )
            duration = 170L
            interpolator = DecelerateInterpolator()
            start()
        }
        menuAutoCloseJob = scope.launch {
            delay(MENU_AUTO_CLOSE_MS)
            collapseMenu()
        }
    }

    private fun collapseMenu() {
        menuAutoCloseJob?.cancel()
        menuAutoCloseJob = null
        if (!isMenuOpen) return
        isMenuOpen = false
        val menu = actionMenu
        if (menu != null && menu.visibility == View.VISIBLE) {
            AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(menu, View.ALPHA, menu.alpha, 0f),
                    ObjectAnimator.ofFloat(menu, View.TRANSLATION_Y, 0f, -dp(4).toFloat())
                )
                duration = 140L
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (!isMenuOpen) {
                            menu.visibility = View.GONE
                        }
                    }
                })
                start()
            }
        }
        scheduleAutoCollapse()
    }

    private fun expandTemporarily() {
        autoCollapseJob?.cancel()
        isCollapsed = false
        applyPresentation(lastPresentation)
        pillChip?.animate()?.alpha(1f)?.setDuration(140L)?.start()
    }

    private fun scheduleAutoCollapse() {
        autoCollapseJob?.cancel()
        autoCollapseJob = scope.launch {
            delay(AUTO_COLLAPSE_DELAY_MS)
            if (isMenuOpen || rootContainer == null) return@launch
            if (lastPresentation.tone == PillTone.GREEN) {
                isCollapsed = true
                applyPresentation(lastPresentation)
                pillChip?.animate()?.alpha(IDLE_ALPHA)?.setDuration(260L)?.start()
            } else {
                pillChip?.animate()?.alpha(0.9f)?.setDuration(220L)?.start()
            }
        }
    }

    private fun hideTemporarily() {
        hideJob?.cancel()
        autoCollapseJob?.cancel()
        rootContainer?.visibility = View.GONE
        hideJob = scope.launch {
            delay(TEMP_HIDE_DURATION_MS)
            if (Settings.canDrawOverlays(context)) {
                rootContainer?.visibility = View.VISIBLE
                scheduleAutoCollapse()
            }
        }
    }

    private fun applyPresentation(presentation: ConnectionPillPresentation) {
        val accent = when (presentation.tone) {
            PillTone.GREEN -> COLOR_GREEN
            PillTone.AMBER -> COLOR_AMBER
            PillTone.RED -> COLOR_RED
        }
        val showCompact = isCollapsed && !isMenuOpen && presentation.tone == PillTone.GREEN
        pillLabel?.text = if (showCompact) presentation.microLabel else presentation.label

        // Delicate frosted dot halo + crisp core
        dotHalo?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(if (showCompact) 62 else 82, Color.red(accent), Color.green(accent), Color.blue(accent)))
        }
        dotCore?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(accent)
        }

        val bgAlpha = when {
            isMenuOpen -> 196
            showCompact -> 118
            presentation.tone == PillTone.RED -> 172
            else -> 148
        }
        val strokeColor = when (presentation.tone) {
            PillTone.GREEN -> Color.argb(if (showCompact) 54 else 88, 255, 255, 255)
            PillTone.AMBER -> Color.argb(110, 245, 158, 11)
            PillTone.RED -> Color.argb(135, 239, 68, 68)
        }
        pillChip?.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.argb((bgAlpha + 18).coerceAtMost(220), 26, 34, 50),
                Color.argb(bgAlpha, 12, 16, 26)
            )
        ).apply {
            cornerRadius = dp(999).toFloat()
            // Subtle 1px hairline border (avoids thick rigid outline)
            setStroke(1, strokeColor)
        }
        pillChip?.alpha = when {
            isMenuOpen || !isCollapsed || presentation.tone != PillTone.GREEN -> 1f
            else -> IDLE_ALPHA
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()

    companion object {
        const val EXTRA_OPEN_WS_PANEL = "extra_open_ws_panel"
        private const val DEFAULT_X_DP = 10
        private const val DEFAULT_Y_DP = 36
        private const val IDLE_ALPHA = 0.72f
        private const val AUTO_COLLAPSE_DELAY_MS = 3_500L
        private const val MENU_AUTO_CLOSE_MS = 6_000L
        private const val TEMP_HIDE_DURATION_MS = 30_000L
        private const val RETRY_DEBOUNCE_MS = 1_500L
        private val COLOR_GREEN = Color.rgb(52, 211, 153)
        private val COLOR_AMBER = Color.rgb(251, 191, 36)
        private val COLOR_RED = Color.rgb(248, 113, 113)
    }
}
