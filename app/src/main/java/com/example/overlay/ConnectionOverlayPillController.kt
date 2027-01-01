package com.example.overlay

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
 * Renders a single draggable semi-transparent floating connection status pill
 * above full-screen APK games via `SYSTEM_ALERT_WINDOW`, with mini-actions:
 * 1) "Coba Konek Ulang Sekarang" (debounced)
 * 2) "Buka Panel WS"
 * 3) "Sembunyikan 30 dtk"
 */
class ConnectionOverlayPillController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var dotView: View? = null
    private var pillLabel: TextView? = null
    private var pillChip: LinearLayout? = null
    private var actionMenu: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var isMenuOpen = false
    private var hideJob: Job? = null
    private var lastRetryTapMs = 0L
    private var lastPresentation: ConnectionPillPresentation = LiveConnectionFormatter.formatPill(
        LiveConnectionSnapshot()
    )

    fun isAttached(): Boolean = rootContainer != null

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
        }

        val chip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(7), dp(12), dp(7))
            minimumHeight = dp(36)
            elevation = dp(6).toFloat()
        }

        val dot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(COLOR_AMBER)
            }
        }
        val dotLp = LinearLayout.LayoutParams(dp(9), dp(9)).apply {
            marginEnd = dp(7)
        }
        chip.addView(dot, dotLp)

        val label = TextView(context).apply {
            text = lastPresentation.label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            isSingleLine = true
        }
        chip.addView(label)

        val menu = buildMiniActionMenu()
        menu.visibility = View.GONE

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            // Default safe corner: top-left below status bar, clear of bottom game controls
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(44)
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
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - rawStartX).toInt()
                        val dy = (event.rawY - rawStartY).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) {
                            dragged = true
                        }
                        lp.x = (startX + dx).coerceAtLeast(0)
                        lp.y = (startY + dy).coerceAtLeast(0)
                        runCatching { windowManager?.updateViewLayout(root, lp) }
                        return true
                    }

                    MotionEvent.ACTION_UP -> {
                        if (!dragged) {
                            toggleMenu()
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
        dotView = dot
        pillLabel = label
        pillChip = chip
        actionMenu = menu
        layoutParams = params
        applyPresentation(lastPresentation)
        return true
    }

    fun update(presentation: ConnectionPillPresentation) {
        lastPresentation = presentation
        if (!Settings.canDrawOverlays(context)) {
            detach()
            return
        }
        if (rootContainer != null) {
            applyPresentation(presentation)
        }
    }

    fun detach() {
        hideJob?.cancel()
        hideJob = null
        val root = rootContainer
        if (root != null) {
            runCatching { windowManager?.removeViewImmediate(root) }
        }
        rootContainer = null
        dotView = null
        pillLabel = null
        pillChip = null
        actionMenu = null
        layoutParams = null
        isMenuOpen = false
    }

    private fun buildMiniActionMenu(): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.argb(232, 16, 20, 32))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.rgb(52, 64, 92))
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
                buildMenuButton("Buka Panel WS", Color.WHITE) {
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
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(10), dp(12), dp(10))
            minimumHeight = dp(44)
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { onClick() }
        }
    }

    private fun toggleMenu() {
        isMenuOpen = !isMenuOpen
        actionMenu?.visibility = if (isMenuOpen) View.VISIBLE else View.GONE
    }

    private fun collapseMenu() {
        isMenuOpen = false
        actionMenu?.visibility = View.GONE
    }

    private fun hideTemporarily() {
        hideJob?.cancel()
        rootContainer?.visibility = View.GONE
        hideJob = scope.launch {
            delay(TEMP_HIDE_DURATION_MS)
            if (Settings.canDrawOverlays(context)) {
                rootContainer?.visibility = View.VISIBLE
            }
        }
    }

    private fun applyPresentation(presentation: ConnectionPillPresentation) {
        val accent = when (presentation.tone) {
            PillTone.GREEN -> COLOR_GREEN
            PillTone.AMBER -> COLOR_AMBER
            PillTone.RED -> COLOR_RED
        }
        pillLabel?.text = presentation.label
        dotView?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(accent)
        }
        pillChip?.background = GradientDrawable().apply {
            setColor(Color.argb(196, 13, 17, 28))
            cornerRadius = dp(999).toFloat()
            setStroke(dp(1), accent)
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
        private const val TEMP_HIDE_DURATION_MS = 30_000L
        private const val RETRY_DEBOUNCE_MS = 1_500L
        private val COLOR_GREEN = Color.rgb(34, 197, 94)
        private val COLOR_AMBER = Color.rgb(245, 158, 11)
        private val COLOR_RED = Color.rgb(239, 68, 68)
    }
}
