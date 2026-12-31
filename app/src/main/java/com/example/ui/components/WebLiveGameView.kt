package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.ui.theme.LiveRed
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan
import com.example.webgame.WebGameBridge
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

private class DenzLiveJsHostInterface(
    private val onSpeakRequest: (String) -> Unit,
    private val onGetStatus: () -> String
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun speak(text: String?) {
        val clean = text?.trim().orEmpty()
        if (clean.isBlank()) return
        mainHandler.post {
            onSpeakRequest(clean.take(180))
        }
    }

    @JavascriptInterface
    fun getConnectionStatus(): String {
        return try {
            onGetStatus()
        } catch (_: Exception) {
            "{}"
        }
    }
}

/**
 * Full teardown for a retired WebView instance so game loops, timers, audio elements,
 * WebGL contexts, and JS bridges are completely released before loading another game.
 */
private fun disposeWebViewCompletely(webView: WebView) {
    runCatching {
        webView.evaluateJavascript(WebGameBridge.buildCleanupScript(), null)
    }
    runCatching {
        webView.stopLoading()
        webView.onPause()
        webView.removeJavascriptInterface(WebGameBridge.JS_INTERFACE_NAME)
        webView.loadUrl("about:blank")
        webView.clearHistory()
        webView.clearFormData()
        webView.clearCache(false)
        webView.removeAllViews()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebLiveGameView(
    activeUrl: String?,
    isBridgeTesterActive: Boolean,
    reloadSignal: Long,
    useDesktopUserAgent: Boolean,
    isWebAudioMuted: Boolean,
    isPageLoading: Boolean,
    loadProgress: Int,
    pageError: String?,
    outboundEvents: Flow<JSONObject>,
    onLoadingChanged: (Boolean, Int) -> Unit,
    onPageError: (String?) -> Unit,
    onPageTitleChanged: (String) -> Unit,
    onJsSpeakRequest: (String) -> Unit,
    onProvideHostStatusJson: () -> String,
    onRetryLoad: () -> Unit,
    onBackToHub: () -> Unit,
    activeGameKey: String = if (isBridgeTesterActive) "TESTER_LOCAL" else activeUrl.orEmpty(),
    modifier: Modifier = Modifier
) {
    val currentOnLoading by rememberUpdatedState(onLoadingChanged)
    val currentOnError by rememberUpdatedState(onPageError)
    val currentOnTitle by rememberUpdatedState(onPageTitleChanged)
    val currentOnSpeak by rememberUpdatedState(onJsSpeakRequest)
    val currentOnStatus by rememberUpdatedState(onProvideHostStatusJson)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .testTag("web_live_game_container")
    ) {
        // Keying by activeGameKey guarantees the previous game's WebView, WebGL context,
        // timers, listeners, and audio are fully disposed before constructing the new game.
        key(activeGameKey) {
            var webViewRef by remember { mutableStateOf<WebView?>(null) }
            var lastLoadedKey by remember { mutableStateOf<String?>(null) }
            var lastReloadSignal by remember { mutableLongStateOf(reloadSignal) }
            var lastDesktopUa by remember { mutableStateOf(useDesktopUserAgent) }
            var defaultUserAgent by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(outboundEvents, webViewRef) {
                val view = webViewRef ?: return@LaunchedEffect
                outboundEvents.collect { payload ->
                    val script = WebGameBridge.buildDispatchScript(payload)
                    view.evaluateJavascript(script, null)
                }
            }

            LaunchedEffect(isWebAudioMuted, webViewRef, isPageLoading) {
                val view = webViewRef ?: return@LaunchedEffect
                val mutedJs = if (isWebAudioMuted) "true" else "false"
                val script = """
                    (function(){
                      try {
                        window.__denzMuted = $mutedJs;
                        var media = document.querySelectorAll('audio, video');
                        for (var i = 0; i < media.length; i++) {
                          media[i].muted = $mutedJs;
                        }
                      } catch (e) {}
                    })();
                """.trimIndent()
                view.evaluateJavascript(script, null)
            }

            DisposableEffect(activeGameKey) {
                onDispose {
                    webViewRef?.let { disposeWebViewCompletely(it) }
                    webViewRef = null
                    lastLoadedKey = null
                }
            }

            AndroidView(
                factory = { context ->
                    WebView(context).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.parseColor("#0B0E17"))
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        onResume()
                        resumeTimers()

                        defaultUserAgent = settings.userAgentString
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            allowFileAccess = false
                            allowContentAccess = false
                            @Suppress("DEPRECATION")
                            allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            allowUniversalAccessFromFileURLs = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            cacheMode = WebSettings.LOAD_DEFAULT
                            userAgentString = if (useDesktopUserAgent) {
                                DESKTOP_USER_AGENT
                            } else {
                                defaultUserAgent ?: userAgentString
                            }
                        }

                        addJavascriptInterface(
                            DenzLiveJsHostInterface(
                                onSpeakRequest = { text -> currentOnSpeak(text) },
                                onGetStatus = { currentOnStatus() }
                            ),
                            WebGameBridge.JS_INTERFACE_NAME
                        )

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val target = request?.url?.toString()
                                return !WebGameBridge.isSafeNavigationUrl(target)
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                currentOnError(null)
                                currentOnLoading(true, 10)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                currentOnLoading(false, 100)
                                val pageTitle = view?.title?.trim().orEmpty()
                                if (pageTitle.isNotBlank() && !pageTitle.startsWith("http") && pageTitle != "about:blank") {
                                    currentOnTitle(pageTitle)
                                }
                                val statusJson = currentOnStatus()
                                runCatching {
                                    val statusObj = JSONObject(statusJson).apply {
                                        put("type", WebGameBridge.TYPE_BRIDGE_STATUS)
                                        put("event", "status")
                                    }
                                    view?.evaluateJavascript(WebGameBridge.buildDispatchScript(statusObj), null)
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    val desc = error?.description?.toString() ?: "Gagal memuat halaman game web."
                                    currentOnLoading(false, 0)
                                    currentOnError(desc)
                                }
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                currentOnLoading(newProgress < 100, newProgress)
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                val clean = title?.trim().orEmpty()
                                if (clean.isNotBlank() && !clean.startsWith("http") && clean != "about:blank") {
                                    currentOnTitle(clean)
                                }
                            }
                        }

                        webViewRef = this
                    }
                },
                update = { view ->
                    if (lastDesktopUa != useDesktopUserAgent) {
                        lastDesktopUa = useDesktopUserAgent
                        view.settings.userAgentString = if (useDesktopUserAgent) {
                            DESKTOP_USER_AGENT
                        } else {
                            defaultUserAgent ?: view.settings.userAgentString
                        }
                        view.reload()
                    }

                    val targetKey = when {
                        isBridgeTesterActive -> "TESTER_LOCAL"
                        !activeUrl.isNullOrBlank() -> activeUrl
                        else -> null
                    }

                    if (targetKey != null && targetKey != lastLoadedKey) {
                        lastLoadedKey = targetKey
                        lastReloadSignal = reloadSignal
                        if (isBridgeTesterActive) {
                            view.loadDataWithBaseURL(
                                WebGameBridge.TESTER_BASE_URL,
                                WebGameBridge.buildBridgeTesterHtml(),
                                "text/html",
                                "UTF-8",
                                null
                            )
                        } else if (!activeUrl.isNullOrBlank() && WebGameBridge.isSafeNavigationUrl(activeUrl)) {
                            view.loadUrl(activeUrl)
                        }
                    } else if (reloadSignal != lastReloadSignal && targetKey != null) {
                        lastReloadSignal = reloadSignal
                        if (isBridgeTesterActive) {
                            view.loadDataWithBaseURL(
                                WebGameBridge.TESTER_BASE_URL,
                                WebGameBridge.buildBridgeTesterHtml(),
                                "text/html",
                                "UTF-8",
                                null
                            )
                        } else {
                            view.reload()
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("web_live_game_webview")
            )
        }

        AnimatedVisibility(
            visible = isPageLoading && pageError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            LinearProgressIndicator(
                progress = { (loadProgress / 100f).coerceIn(0.05f, 1f) },
                color = TikTokCyan,
                trackColor = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }

        if (!pageError.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioObsidian.copy(alpha = 0.94f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = StudioCharcoal,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, LiveRed.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = LiveRed,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.webgame_load_error_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = pageError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRetryLoad,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TikTokCyan,
                                contentColor = StudioObsidian
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "  " + stringResource(R.string.webgame_btn_retry),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Button(
                            onClick = onBackToHub,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioObsidian,
                                contentColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.webgame_btn_change_url),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
