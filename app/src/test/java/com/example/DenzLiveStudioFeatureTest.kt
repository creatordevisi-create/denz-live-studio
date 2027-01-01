package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.model.LiveStudioUiState
import com.example.model.StreamConfig
import com.example.model.StreamMode
import com.example.model.WebSocketStatus
import com.example.network.TikTokWebSocketManager
import com.example.stream.StreamStateBridge
import com.example.ui.BottomControlDock
import com.example.ui.LiveStudioViewModel
import com.example.ui.StreamSettingsBottomSheet
import com.example.ui.TopBroadcastBar
import com.example.ui.theme.DenzLiveStudioTheme
import com.example.webgame.WebGameBridge
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DenzLiveStudioFeatureTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `stream config builds full rtmp url cleanly`() {
        val cfg = StreamConfig(
            rtmpUrl = "rtmp://push.tiktokv.com/live/",
            streamKey = "/stream-12345"
        )
        assertEquals("rtmp://push.tiktokv.com/live/stream-12345", cfg.buildFullRtmpUrl())
    }

    @Test
    fun `websocket manager parses chat gift join like and roomUser events`() = runBlocking {
        val manager = TikTokWebSocketManager()

        val giftDeferred = async { manager.giftEvents.first() }
        val joinDeferred = async { manager.joinEvents.first() }
        val likeDeferred = async { manager.likeEvents.first() }

        manager.handleIncomingJson("""{"event":"chat","user":"budi","avatar":"","comment":"Halo bang!"}""")
        manager.handleIncomingJson("""{"event":"gift","user":"sultan","giftName":"Rose"}""")
        manager.handleIncomingJson("""{"event":"join","user":"Nadia"}""")
        manager.handleIncomingJson("""{"event":"like","user":"fans1","count":7,"totalLikeCount":250}""")
        manager.handleIncomingJson("""{"event":"roomUser","viewerCount":412}""")
        manager.handleIncomingJson("not-a-json-heartbeat")

        val comments = manager.comments.value
        assertEquals(2, comments.size)
        assertEquals("budi", comments[0].username)
        assertEquals("Halo bang!", comments[0].comment)
        assertFalse(comments[0].isGift)

        assertTrue(comments[1].isGift)
        assertEquals("Rose", comments[1].giftName)

        assertEquals("Rose", giftDeferred.await().giftName)
        assertEquals("Nadia", joinDeferred.await().username)
        assertEquals(7, likeDeferred.await().count)
        assertEquals(250, manager.likeCount.value)
        assertEquals(412, manager.viewerCount.value)
        assertEquals(2, StreamStateBridge.comments.value.size)

        manager.release()
    }

    @Test
    fun `websocket manager caps comment history at 20 items`() {
        val manager = TikTokWebSocketManager()
        repeat(25) {
            manager.simulateComment()
        }
        assertEquals(20, manager.comments.value.size)
        manager.release()
    }

    @Test
    fun `viewmodel defaults to web game toggles modes syncs settings and queues gift videos in fifo order`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = LiveStudioViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals(StreamMode.WEB_GAME, vm.uiState.value.streamMode)
        assertTrue(vm.uiState.value.config.isFloatingInteractionEnabled)

        assertFalse(vm.validateRtmpConfigOrOpenSettings())
        assertTrue(vm.uiState.value.isSettingsSheetOpen)

        vm.saveSettings(
            rtmpUrl = "rtmp://push.tiktokv.com/live/",
            streamKey = "secret-key-99",
            wsUrl = "ws://127.0.0.1:8080",
            tiktokUsername = "@deni.ginanjar",
            overlayText = "DENZ LIVE",
            connectWsNow = false,
            gameModeEnabled = true,
            floatingInteractionEnabled = false
        )
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertFalse(vm.uiState.value.isSettingsSheetOpen)
        assertEquals(StreamMode.GAME_SCREEN, vm.uiState.value.streamMode)
        assertEquals("@deni.ginanjar", vm.uiState.value.config.tiktokUsername)
        assertFalse(vm.uiState.value.config.isFloatingInteractionEnabled)
        assertFalse(StreamStateBridge.isFloatingInteractionEnabled.value)
        assertTrue(vm.validateRtmpConfigOrOpenSettings())

        vm.toggleStreamMode()
        assertEquals(StreamMode.WEB_GAME, vm.uiState.value.streamMode)
        vm.toggleStreamMode()
        assertEquals(StreamMode.CAMERA, vm.uiState.value.streamMode)

        vm.addGiftMapping("Lion")
        vm.assignGiftVideo("Lion", "content://videos/lion.mp4", "lion.mp4")
        assertTrue(vm.uiState.value.giftVideoMappings.any { it.giftName == "Lion" && it.videoLabel == "lion.mp4" })

        vm.simulateGiftRose()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        vm.simulateGift()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val firstPlaying = vm.uiState.value.currentGiftVideo
        assertNotNull(firstPlaying)
        assertEquals("Rose", firstPlaying?.giftName)

        vm.onGiftVideoFinished()
        val secondPlaying = vm.uiState.value.currentGiftVideo
        assertNotNull(secondPlaying)

        vm.onGiftVideoFinished()
        assertNull(vm.uiState.value.currentGiftVideo)

        vm.simulateLike()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(vm.uiState.value.likeCount >= 5)

        vm.simulateJoin()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertNotNull(vm.uiState.value.activeJoinGreeting)
    }

    @Test
    fun `web game bridge validates safe urls and escapes dispatch script payloads`() {
        val validHttps = WebGameBridge.normalizeAndValidateUrl("https://example.com/game")
        assertTrue(validHttps is WebGameBridge.UrlValidationResult.Valid)
        assertEquals("https://example.com/game", (validHttps as WebGameBridge.UrlValidationResult.Valid).normalizedUrl)

        val validAutoScheme = WebGameBridge.normalizeAndValidateUrl("mygame.example.com")
        assertTrue(validAutoScheme is WebGameBridge.UrlValidationResult.Valid)
        assertEquals("https://mygame.example.com", (validAutoScheme as WebGameBridge.UrlValidationResult.Valid).normalizedUrl)

        val validHttp = WebGameBridge.normalizeAndValidateUrl("http://192.168.1.10:3000")
        assertTrue(validHttp is WebGameBridge.UrlValidationResult.Valid)

        listOf(
            "",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "data:text/html,<script>alert(1)</script>",
            "content://com.example/secret",
            "intent://scan/#Intent;end"
        ).forEach { unsafe ->
            val result = WebGameBridge.normalizeAndValidateUrl(unsafe)
            assertTrue("Expected invalid for $unsafe", result is WebGameBridge.UrlValidationResult.Invalid)
        }

        val payload = JSONObject().apply {
            put("event", "chat")
            put("username", "tester")
            put("comment", "Halo \"dunia\" </script><script>alert(1)</script>")
        }
        val script = WebGameBridge.buildDispatchScript(payload)
        assertTrue(script.contains("JSON.parse("))
        assertTrue(script.contains("CustomEvent('denzlive'"))
        assertFalse(script.contains("Halo \"dunia\""))
    }

    @Test
    fun `neural tts status label reflects built-in, downloading, initializing, fallback, and active neural states`() {
        val defaultBuiltIn = com.example.audio.NeuralTtsStatus()
        assertEquals("Aktif • TTS Bawaan HP", defaultBuiltIn.displayStatusLabel())

        val downloading = defaultBuiltIn.copy(
            modelState = com.example.audio.NeuralTtsModelState.DOWNLOADING,
            downloadProgress = 0.62f
        )
        assertEquals("Mengunduh model Neural (62%)…", downloading.displayStatusLabel())

        val preparing = defaultBuiltIn.copy(
            modelState = com.example.audio.NeuralTtsModelState.READY,
            isNeuralEnabled = true,
            isSherpaLibraryAvailable = true,
            isNeuralActive = false
        )
        assertEquals("Menyiapkan Neural Offline…", preparing.displayStatusLabel())

        val missingAar = defaultBuiltIn.copy(
            modelState = com.example.audio.NeuralTtsModelState.READY,
            isNeuralEnabled = true,
            isSherpaLibraryAvailable = false
        )
        assertEquals("Fallback TTS HP (Menunggu .aar)", missingAar.displayStatusLabel())

        val activeNeural = defaultBuiltIn.copy(
            modelState = com.example.audio.NeuralTtsModelState.READY,
            isNeuralEnabled = true,
            isSherpaLibraryAvailable = true,
            isNeuralActive = true,
            activeEngineLabel = "Aktif (Neural Offline)"
        )
        assertEquals("Aktif • Neural Offline", activeNeural.displayStatusLabel())
    }

    @Test
    fun `web game registry lists modular games and bridge attaches activeGame, game switch, gif, and cleanup script`() {
        val modules = com.example.webgame.WebGameRegistry.catalog(
            mapOf(com.example.webgame.WebGameRegistry.ID_PJL_SIMULATOR to "https://pjl.example.com")
        )
        assertTrue(modules.any { it.id == com.example.webgame.WebGameRegistry.ID_PJL_SIMULATOR && it.isReadyToLaunch })
        assertTrue(modules.any { it.id == com.example.webgame.WebGameRegistry.ID_RUNNING_RACE && !it.isReadyToLaunch })
        assertTrue(modules.any { it.id == com.example.webgame.WebGameRegistry.ID_TUG_OF_WAR && !it.isReadyToLaunch })
        assertTrue(modules.any { it.id == com.example.webgame.WebGameRegistry.ID_BRIDGE_TESTER && it.isBuiltInLocal })

        val pjlSnapshot = com.example.webgame.WebGameRegistry.buildActiveSnapshot(
            gameId = com.example.webgame.WebGameRegistry.ID_PJL_SIMULATOR,
            title = "PJL Simulator",
            category = "Simulasi Interaktif",
            url = "https://pjl.example.com",
            isCustom = false,
            isBridgeTesterActive = false,
            orientation = com.example.model.WebGameOrientation.LANDSCAPE
        )!!

        val gifPayload = WebGameBridge.buildGiftPayload(
            com.example.model.TikTokComment(
                username = "sultan",
                avatarUrl = "",
                comment = "",
                isGift = true,
                giftName = "GIF Kereta Express"
            ),
            activeGame = pjlSnapshot
        )
        assertEquals(WebGameBridge.TYPE_LIVE_EVENT, gifPayload.getString("type"))
        assertEquals("gif", gifPayload.getString("action"))
        assertEquals("gif", gifPayload.getString("mediaKind"))
        assertEquals("PJL Simulator", gifPayload.getJSONObject("activeGame").getString("name"))

        val switchPayload = WebGameBridge.buildGameSwitchPayload(
            previousGame = pjlSnapshot,
            activeGame = null,
            reason = "return_to_hub"
        )
        assertEquals(WebGameBridge.TYPE_GAME_SWITCH, switchPayload.getString("type"))
        assertEquals("PJL Simulator", switchPayload.getJSONObject("previousGame").getString("name"))
        assertTrue(switchPayload.isNull("activeGame"))

        val cleanupScript = WebGameBridge.buildCleanupScript()
        assertTrue(cleanupScript.contains("WEBGL_lose_context"))
        assertTrue(cleanupScript.contains("onDenzGameDispose"))
        assertTrue(cleanupScript.contains("clearInterval"))

        // Verify unified TTS queue priority order: Gift/GIF > Greeting > Chat Reply
        val ordered = com.example.audio.IndonesianTtsManager.sortByPriority(
            listOf(
                com.example.audio.IndonesianTtsManager.PRIORITY_CHAT_REPLY,
                com.example.audio.IndonesianTtsManager.PRIORITY_GIFT_GIF,
                com.example.audio.IndonesianTtsManager.PRIORITY_GREETING
            )
        )
        assertEquals(
            listOf(
                com.example.audio.IndonesianTtsManager.PRIORITY_GIFT_GIF,
                com.example.audio.IndonesianTtsManager.PRIORITY_GREETING,
                com.example.audio.IndonesianTtsManager.PRIORITY_CHAT_REPLY
            ),
            ordered
        )
    }

    @Test
    fun `ui renders status pill like counter game mode toggle and settings sheet`() {
        var savedGameMode = false
        var savedFloating = true
        var savedUsername = ""

        val initialState = LiveStudioUiState(
            config = StreamConfig(
                rtmpUrl = "rtmp://push.tiktokv.com/live/",
                streamKey = "abc",
                wsUrl = "ws://localhost:8080",
                tiktokUsername = "@deni.ginanjar"
            ),
            streamMode = StreamMode.CAMERA,
            wsStatus = WebSocketStatus.CONNECTED,
            viewerCount = 88,
            likeCount = 320,
            isSettingsSheetOpen = true
        )

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            DenzLiveStudioTheme {
                Column {
                    TopBroadcastBar(
                        uiState = initialState,
                        onSwitchCamera = {},
                        onOpenSettings = {}
                    )
                    BottomControlDock(
                        uiState = initialState,
                        onToggleLive = {},
                        onToggleStreamMode = {},
                        onToggleTextOverlay = {},
                        onToggleGiftOverlay = {},
                        onOpenWebGame = {},
                        onOpenGiftMappingSheet = {},
                        onSimulateComment = {},
                        onSimulateGift = {},
                        onSimulateGiftRose = {},
                        onSimulateJoin = {},
                        onSimulateLike = {}
                    )
                    StreamSettingsBottomSheet(
                        uiState = initialState,
                        hasOverlayPermission = true,
                        onRequestOverlayPermission = {},
                        onDismiss = {},
                        onSave = { _, _, _, username, _, _, gameMode, floating ->
                            savedUsername = username
                            savedGameMode = gameMode
                            savedFloating = floating
                        },
                        onConnectWs = { _, _ -> },
                        onDisconnectWs = {}
                    )
                }
            }
        }

        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithTag("tiktok_connection_status_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("TikTok Terhubung").assertIsDisplayed()
        composeTestRule.onNodeWithTag("like_counter_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_stream_mode_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_web_game_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("go_live_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("rtmp_url_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stream_key_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tiktok_username_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ws_url_input").assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_game_mode_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("settings_floating_overlay_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("grant_overlay_permission_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_settings_button").performScrollTo().performClick()

        composeTestRule.mainClock.advanceTimeBy(100)
        assertEquals("@deni.ginanjar", savedUsername)
        assertTrue(savedGameMode)
        assertFalse(savedFloating)
    }

    @Test
    fun `apk game launcher validates packages detects games and filters favorites and hidden apps`() {
        assertTrue(com.example.apkgames.InstalledGamesManager.isValidPackageName("com.example.pjl"))
        assertFalse(com.example.apkgames.InstalledGamesManager.isValidPackageName("not a package"))
        assertFalse(com.example.apkgames.InstalledGamesManager.isValidPackageName("single"))

        assertTrue(
            com.example.apkgames.InstalledGamesManager.looksLikeGameByName(
                "com.maleo.bussimulatorid",
                "Bus Simulator Indonesia"
            )
        )
        assertFalse(
            com.example.apkgames.InstalledGamesManager.looksLikeGameByName(
                "com.android.calculator2",
                "Kalkulator"
            )
        )

        val apps = listOf(
            com.example.apkgames.InstalledGameApp(
                packageName = "com.android.calculator2",
                label = "Kalkulator",
                isLikelyGame = false
            ),
            com.example.apkgames.InstalledGameApp(
                packageName = "com.example.hidden",
                label = "Hidden Game",
                isLikelyGame = true,
                isHidden = true
            ),
            com.example.apkgames.InstalledGameApp(
                packageName = "com.example.race",
                label = "Beta Race",
                isLikelyGame = true
            ),
            com.example.apkgames.InstalledGameApp(
                packageName = "com.example.pjl",
                label = "PJL Simulator",
                isLikelyGame = true,
                isFavorite = true
            )
        )

        val gamesOnly = com.example.apkgames.InstalledGamesManager.filterVisibleApps(
            apps = apps,
            showNonGames = false
        )
        assertEquals(listOf("com.example.pjl", "com.example.race"), gamesOnly.map { it.packageName })

        val allVisible = com.example.apkgames.InstalledGamesManager.filterVisibleApps(
            apps = apps,
            showNonGames = true
        )
        assertEquals(
            listOf("com.example.pjl", "com.example.race", "com.android.calculator2"),
            allVisible.map { it.packageName }
        )

        val searched = com.example.apkgames.InstalledGamesManager.filterVisibleApps(
            apps = apps,
            showNonGames = true,
            query = "kalku"
        )
        assertEquals(listOf("com.android.calculator2"), searched.map { it.packageName })
    }

    @Test
    fun `ws resilience computes exponential backoff classifies failures and deduplicates reconnect events`() {
        // 2s -> 4s -> 8s -> 16s -> capped at 30s (jitterRatio = 0.0 for deterministic check)
        assertEquals(2_000L, com.example.network.WsConnectionResilience.computeExponentialBackoffMs(1, 0.0))
        assertEquals(4_000L, com.example.network.WsConnectionResilience.computeExponentialBackoffMs(2, 0.0))
        assertEquals(8_000L, com.example.network.WsConnectionResilience.computeExponentialBackoffMs(3, 0.0))
        assertEquals(16_000L, com.example.network.WsConnectionResilience.computeExponentialBackoffMs(4, 0.0))
        assertEquals(30_000L, com.example.network.WsConnectionResilience.computeExponentialBackoffMs(5, 0.0))
        assertEquals(30_000L, com.example.network.WsConnectionResilience.computeExponentialBackoffMs(9, 0.0))

        // Error taxonomy
        val (dnsKind, _) = com.example.network.WsConnectionResilience.classifyFailure(
            java.net.UnknownHostException("Unable to resolve host")
        )
        assertEquals(com.example.model.WsErrorKind.DNS_RESOLVE, dnsKind)

        val (tlsKind, _) = com.example.network.WsConnectionResilience.classifyFailure(
            javax.net.ssl.SSLHandshakeException("Handshake failed")
        )
        assertEquals(com.example.model.WsErrorKind.TLS_CONNECT, tlsKind)

        val (timeoutKind, _) = com.example.network.WsConnectionResilience.classifyFailure(
            java.net.SocketTimeoutException("Read timed out")
        )
        assertEquals(com.example.model.WsErrorKind.TIMEOUT, timeoutKind)

        val (bgKind, _) = com.example.network.WsConnectionResilience.classifyFailure(
            java.net.SocketException("Socket closed"),
            isAppInBackground = true
        )
        assertEquals(com.example.model.WsErrorKind.BACKGROUND_DISCONNECT, bgKind)

        // Deduplicator prevents duplicate TTS triggers after reconnect
        val dedupe = com.example.network.WsEventDeduplicator(windowMs = 15_000L)
        assertTrue(dedupe.markAndCheckIsNew("gift", "msg-101", "budi", "Rose:1", nowMs = 1_000L))
        assertFalse(dedupe.markAndCheckIsNew("gift", "msg-101", "budi", "Rose:1", nowMs = 3_500L))
        assertTrue(dedupe.markAndCheckIsNew("gift", "msg-101", "budi", "Rose:1", nowMs = 20_000L))

        assertTrue(dedupe.markAndCheckIsNew("chat", "", "siti", "halo bang", nowMs = 1_000L))
        assertFalse(dedupe.markAndCheckIsNew("chat", "", "siti", "halo bang", nowMs = 5_000L))
    }

    @Test
    fun `live connection formatter outputs exact overlay pill tones and labels`() {
        val ok = com.example.overlay.LiveConnectionFormatter.formatPill(
            com.example.overlay.LiveConnectionSnapshot(
                netState = com.example.overlay.NetState.ONLINE,
                wsState = com.example.overlay.WsConnState.Connected,
                latencyMs = 42
            )
        )
        assertEquals(com.example.overlay.PillTone.GREEN, ok.tone)
        assertEquals("WS OK · 42ms", ok.label)

        val retryDns = com.example.overlay.LiveConnectionFormatter.formatPill(
            com.example.overlay.LiveConnectionSnapshot(
                netState = com.example.overlay.NetState.ONLINE,
                wsState = com.example.overlay.WsConnState.Reconnecting(attempt = 2, reason = "DNS")
            )
        )
        assertEquals(com.example.overlay.PillTone.AMBER, retryDns.tone)
        assertEquals("Retry #2 · DNS", retryDns.label)

        val offline = com.example.overlay.LiveConnectionFormatter.formatPill(
            com.example.overlay.LiveConnectionSnapshot(
                netState = com.example.overlay.NetState.OFFLINE,
                wsState = com.example.overlay.WsConnState.Reconnecting(attempt = 3, reason = "TLS")
            )
        )
        assertEquals(com.example.overlay.PillTone.AMBER, offline.tone)
        assertEquals("Offline HP", offline.label)

        val disconnected = com.example.overlay.LiveConnectionFormatter.formatPill(
            com.example.overlay.LiveConnectionSnapshot(
                netState = com.example.overlay.NetState.ONLINE,
                wsState = com.example.overlay.WsConnState.Disconnected("TLS")
            )
        )
        assertEquals(com.example.overlay.PillTone.RED, disconnected.tone)
        assertEquals("Putus · Tap Retry", disconnected.label)
    }

    @Test
    fun `chat reply fallback resolves ai output or falls back to reading comment aloud with reason`() = runBlocking {
        val aiOk = com.example.audio.IndonesianTtsManager.resolveChatReplyText(
            username = "@budi",
            comment = "Halo bang!",
            activeGameName = "PJL Simulator",
            aiReply = "Halo Budi, terima kasih sudah mampir di PJL Simulator!"
        )
        assertFalse(aiOk.usedFallback)
        assertNull(aiOk.fallbackReason)
        assertEquals("Halo Budi, terima kasih sudah mampir di PJL Simulator!", aiOk.text)

        val noAi = com.example.audio.IndonesianTtsManager.resolveChatReplyText(
            username = "@siti",
            comment = "Gas terus!",
            activeGameName = "Bus Simulator",
            aiReply = null
        )
        assertTrue(noAi.usedFallback)
        assertEquals(com.example.audio.IndonesianTtsManager.FALLBACK_READ_COMMENT, noAi.fallbackReason)
        assertEquals("Kata siti di Bus Simulator: Gas terus!", noAi.text)

        val timeoutAi = com.example.audio.IndonesianTtsManager.resolveChatReplyText(
            username = "raka",
            comment = "Mantap banget",
            activeGameName = null,
            aiReply = "   ",
            aiFailureReason = com.example.audio.IndonesianTtsManager.FALLBACK_LLM_TIMEOUT
        )
        assertTrue(timeoutAi.usedFallback)
        assertEquals(com.example.audio.IndonesianTtsManager.FALLBACK_LLM_TIMEOUT, timeoutAi.fallbackReason)
        assertEquals("Kata raka di Live Game Web: Mantap banget", timeoutAi.text)

        val app = ApplicationProvider.getApplicationContext<Application>()
        val engine = com.example.audio.NeuralTtsEngine(app)
        val ttsManager = com.example.audio.IndonesianTtsManager(app, engine)
        val result = ttsManager.speakChatReplyWithFallback(
            username = "dina",
            comment = "Lanjut bang mainnya",
            activeGameName = "PJL Simulator",
            aiReplyProvider = { _, _, _ ->
                kotlinx.coroutines.delay(250L)
                "Balasan terlambat"
            },
            timeoutMs = 40L
        )
        assertTrue(result is com.example.audio.TtsDispatchResult.Enqueued)
        val enqueued = result as com.example.audio.TtsDispatchResult.Enqueued
        assertTrue(enqueued.usedFallback)
        assertEquals(com.example.audio.IndonesianTtsManager.FALLBACK_LLM_TIMEOUT, enqueued.fallbackReason)
        assertEquals("Kata dina di PJL Simulator: Lanjut bang mainnya", enqueued.text)

        // Second immediate chat hits global debounce and logs exact drop reason
        val dropped = ttsManager.speakChatReplyWithFallback(
            username = "andi",
            comment = "Komen kedua cepat",
            activeGameName = "PJL Simulator"
        )
        assertTrue(dropped is com.example.audio.TtsDispatchResult.Dropped)
        assertEquals(
            com.example.audio.IndonesianTtsManager.DROP_DEBOUNCE_BUSY,
            (dropped as com.example.audio.TtsDispatchResult.Dropped).reason
        )
        ttsManager.shutdown()
    }

    @Test
    fun `event telemetry tracks join chat gift gif counters drop reasons and caps history`() {
        var telemetry = com.example.model.EventTelemetryState()
            .withEventCounted("join")
            .withEventCounted("chat")
            .withEventCounted("gift")
            .withEventCounted("gif")
            .withEnqueued(
                time = "21:15:01",
                eventType = "chat",
                usedFallback = true,
                fallbackReason = com.example.audio.IndonesianTtsManager.FALLBACK_READ_COMMENT,
                detail = "budi"
            )
            .withDropped(
                time = "21:15:02",
                eventType = "join",
                reason = com.example.audio.IndonesianTtsManager.DROP_COOLDOWN_USER,
                detail = "siti"
            )

        assertEquals(1, telemetry.joinCount)
        assertEquals(1, telemetry.chatCount)
        assertEquals(2, telemetry.giftCount)
        assertEquals(1, telemetry.gifCount)
        assertEquals(1, telemetry.ttsEnqueuedCount)
        assertEquals(1, telemetry.llmFallbackCount)
        assertEquals(1, telemetry.ttsDroppedCount)
        assertEquals(2, telemetry.recentDropLogs.size)
        assertTrue(telemetry.recentDropLogs[0].isFallback)
        assertFalse(telemetry.recentDropLogs[1].isFallback)
        assertEquals(com.example.audio.IndonesianTtsManager.DROP_COOLDOWN_USER, telemetry.recentDropLogs[1].reason)

        repeat(20) { idx ->
            telemetry = telemetry.withDropped(
                time = "21:16:$idx",
                eventType = "chat",
                reason = com.example.audio.IndonesianTtsManager.DROP_ROOM_NOT_CONNECTED
            )
        }
        assertEquals(com.example.model.EventTelemetryState.MAX_DROP_LOGS, telemetry.recentDropLogs.size)
    }

    @Test
    fun `waiting for room events triggers after 30 seconds with zero events and formats pill warning`() {
        assertFalse(
            com.example.audio.LiveEventRuntime.shouldFlagWaitingForRoomEvents(
                isWsConnected = true,
                wsConnectedAtMs = 1_000L,
                eventsSinceConnect = 0,
                nowMs = 20_000L
            )
        )
        assertTrue(
            com.example.audio.LiveEventRuntime.shouldFlagWaitingForRoomEvents(
                isWsConnected = true,
                wsConnectedAtMs = 1_000L,
                eventsSinceConnect = 0,
                nowMs = 31_000L
            )
        )
        assertFalse(
            com.example.audio.LiveEventRuntime.shouldFlagWaitingForRoomEvents(
                isWsConnected = true,
                wsConnectedAtMs = 1_000L,
                eventsSinceConnect = 1,
                nowMs = 45_000L
            )
        )
        assertFalse(
            com.example.audio.LiveEventRuntime.shouldFlagWaitingForRoomEvents(
                isWsConnected = false,
                wsConnectedAtMs = 1_000L,
                eventsSinceConnect = 0,
                nowMs = 60_000L
            )
        )

        val waitingPresentation = com.example.overlay.LiveConnectionFormatter.formatPill(
            com.example.overlay.LiveConnectionSnapshot(
                netState = com.example.overlay.NetState.ONLINE,
                wsState = com.example.overlay.WsConnState.Connected,
                latencyMs = 55,
                waitingForRoomEvents = true
            )
        )
        assertEquals(com.example.overlay.PillTone.AMBER, waitingPresentation.tone)
        assertEquals("WS OK · Tunggu Room", waitingPresentation.label)
        assertEquals("WS tersambung · Menunggu event room", waitingPresentation.notificationText)
    }

    @Test
    fun `gift tier engine computes fallback coins combo upgrades in place and join guard drops spam`() = runBlocking {
        // Fallback mapping + 4 tiers
        assertEquals(com.example.overlay.GiftTier.LITE, com.example.overlay.GiftTierEngine.tierForCoins(1))
        assertEquals(com.example.overlay.GiftTier.GLOW, com.example.overlay.GiftTierEngine.tierForCoins(30))
        assertEquals(com.example.overlay.GiftTier.HYPE, com.example.overlay.GiftTierEngine.tierForCoins(150))
        assertEquals(com.example.overlay.GiftTier.SULTAN_MYTHIC, com.example.overlay.GiftTierEngine.tierForCoins(500))

        val (donutCoins, donutTotal) = com.example.overlay.GiftTierEngine.resolveEffectiveCoins(
            giftName = "Donut",
            rawCoinPerGift = 0,
            comboCount = 4
        )
        assertEquals(30, donutCoins)
        assertEquals(120, donutTotal)

        val tracker = com.example.overlay.GiftComboTracker(comboWindowMs = 6_000L)
        val first = tracker.onGift(
            username = "sultan",
            giftName = "Donut",
            rawCoinPerGift = 0,
            repeatCount = 1,
            nowMs = 1_000L
        )
        assertEquals(com.example.overlay.GiftTier.GLOW, first.tier)
        assertEquals(1, first.comboCount)

        val second = tracker.onGift(
            username = "sultan",
            giftName = "Donut",
            rawCoinPerGift = 0,
            repeatCount = 3,
            nowMs = 2_500L
        )
        assertEquals(first.id, second.id)
        assertEquals(4, second.comboCount)
        assertEquals(120, second.effectiveCoins)
        assertEquals(com.example.overlay.GiftTier.HYPE, second.tier)

        val third = tracker.onGift(
            username = "sultan",
            giftName = "Donut",
            rawCoinPerGift = 0,
            repeatCount = 14,
            nowMs = 4_000L
        )
        assertEquals(first.id, third.id)
        assertEquals(18, third.comboCount)
        assertEquals(540, third.effectiveCoins)
        assertEquals(com.example.overlay.GiftTier.SULTAN_MYTHIC, third.tier)

        // Join pill guard cooldown & drop when queue is full
        val joinGuard = com.example.overlay.JoinPillQueueGuard(perUserCooldownMs = 10_000L, maxPending = 2)
        assertTrue(joinGuard.shouldDisplay("@budi", pendingCount = 0, nowMs = 1_000L))
        assertFalse(joinGuard.shouldDisplay("@budi", pendingCount = 0, nowMs = 3_000L))
        assertFalse(joinGuard.shouldDisplay("@siti", pendingCount = 2, nowMs = 3_000L))
        assertTrue(joinGuard.shouldDisplay("@siti", pendingCount = 1, nowMs = 3_000L))
        assertTrue(joinGuard.shouldDisplay("@budi", pendingCount = 0, nowMs = 12_000L))

        // Verify repeatCount parsing inside TikTokWebSocketManager allows combo progression
        val manager = TikTokWebSocketManager()
        manager.handleIncomingJson("""{"event":"gift","user":"sultan","giftName":"Rose","diamondCount":1,"repeatCount":1}""")
        manager.handleIncomingJson("""{"event":"gift","user":"sultan","giftName":"Rose","diamondCount":1,"repeatCount":5}""")
        val giftComments = manager.comments.value.filter { it.isGift }
        assertEquals(2, giftComments.size)
        assertEquals(1, giftComments[0].repeatCount)
        assertEquals(5, giftComments[1].repeatCount)
        manager.release()
    }

    @Test
    fun `four tier tts priority smart reply templates and read comment fallback work as expected`() {
        val ordered = com.example.audio.IndonesianTtsManager.sortByPriority(
            listOf(
                com.example.audio.IndonesianTtsManager.PRIORITY_CTA,
                com.example.audio.IndonesianTtsManager.PRIORITY_CHAT_REPLY,
                com.example.audio.IndonesianTtsManager.PRIORITY_GIFT_GIF,
                com.example.audio.IndonesianTtsManager.PRIORITY_GREETING
            )
        )
        assertEquals(
            listOf(
                com.example.audio.IndonesianTtsManager.PRIORITY_GIFT_GIF,
                com.example.audio.IndonesianTtsManager.PRIORITY_GREETING,
                com.example.audio.IndonesianTtsManager.PRIORITY_CHAT_REPLY,
                com.example.audio.IndonesianTtsManager.PRIORITY_CTA
            ),
            ordered
        )

        // Contextual smart templates for common viewer comments
        assertTrue(
            com.example.audio.IndonesianTtsManager.buildContextualSmartTemplate("Budi", "ini game apa bang?", "PJL Simulator")
                .orEmpty().contains("PJL Simulator")
        )
        assertTrue(
            com.example.audio.IndonesianTtsManager.buildContextualSmartTemplate("Siti", "cara main gimana?", "PJL Simulator")
                .orEmpty().contains("tap layar")
        )
        assertTrue(
            com.example.audio.IndonesianTtsManager.buildContextualSmartTemplate("Raka", "bisa mabar gak", "PJL Simulator")
                .orEmpty().contains("Raka")
        )
        assertTrue(
            com.example.audio.IndonesianTtsManager.buildContextualSmartTemplate("Dina", "halo bang", "PJL Simulator")
                .orEmpty().contains("Dina")
        )
        assertTrue(
            com.example.audio.IndonesianTtsManager.buildContextualSmartTemplate("Eko", "agak lag nih", "PJL Simulator")
                .orEmpty().contains("koneksi")
        )
        assertTrue(
            com.example.audio.IndonesianTtsManager.buildContextualSmartTemplate("Lina", "seru banget!", "PJL Simulator")
                .orEmpty().contains("Lina")
        )

        // Fallback when AI reply is missing: prefers smart template, else reads comment, else short thank-you
        val smartFallback = com.example.audio.IndonesianTtsManager.resolveChatReplyText(
            username = "@budi",
            comment = "ini game apa bang?",
            activeGameName = "PJL Simulator",
            aiReply = null,
            aiFailureReason = com.example.audio.IndonesianTtsManager.FALLBACK_LLM_TIMEOUT,
            preferSmartTemplate = true,
            allowReadCommentFallback = true
        )
        assertTrue(smartFallback.usedFallback)
        assertTrue(smartFallback.text.contains("PJL Simulator"))
        assertEquals(com.example.audio.IndonesianTtsManager.FALLBACK_LLM_TIMEOUT, smartFallback.fallbackReason)

        val readFallback = com.example.audio.IndonesianTtsManager.resolveChatReplyText(
            username = "@siti",
            comment = "kereta nomor tiga lewat ya",
            activeGameName = "PJL Simulator",
            aiReply = null,
            preferSmartTemplate = true,
            allowReadCommentFallback = true
        )
        assertTrue(readFallback.usedFallback)
        assertTrue(readFallback.text.contains("kereta nomor tiga lewat ya"))

        val noReadFallback = com.example.audio.IndonesianTtsManager.resolveChatReplyText(
            username = "@siti",
            comment = "kereta nomor tiga lewat ya",
            activeGameName = "PJL Simulator",
            aiReply = null,
            preferSmartTemplate = true,
            allowReadCommentFallback = false
        )
        assertTrue(noReadFallback.usedFallback)
        assertFalse(noReadFallback.text.contains("kereta nomor tiga lewat ya"))

        val readOnly = com.example.audio.IndonesianTtsManager.resolveChatReplyText(
            username = "@andi",
            comment = "mantap lanjut",
            activeGameName = "PJL Simulator",
            aiReply = null,
            preferSmartTemplate = false,
            allowReadCommentFallback = true
        )
        assertTrue(readOnly.text.startsWith("Kata andi"))
    }

    @Test
    fun `cta scheduler respects cooldown gift pause and avoids back to back repetition`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val ttsManager = com.example.audio.IndonesianTtsManager(context)
        val baseNow = System.currentTimeMillis()

        // First CTA fires when idle
        val first = ttsManager.speakCtaWithResult(
            activeGameName = "PJL Simulator",
            eventsSinceLastCta = 0,
            forceManual = false,
            nowMs = baseNow
        )
        assertTrue(first is com.example.audio.TtsDispatchResult.Enqueued)
        val firstText = (first as com.example.audio.TtsDispatchResult.Enqueued).text
        assertTrue(firstText.contains("PJL Simulator"))

        // Immediate second auto CTA is blocked by cooldown
        val blocked = ttsManager.speakCtaWithResult(
            activeGameName = "PJL Simulator",
            eventsSinceLastCta = 0,
            forceManual = false,
            nowMs = baseNow + 10_000L
        )
        assertTrue(blocked is com.example.audio.TtsDispatchResult.Dropped)
        assertEquals(
            com.example.audio.IndonesianTtsManager.DROP_CTA_COOLDOWN,
            (blocked as com.example.audio.TtsDispatchResult.Dropped).reason
        )

        // Manual CTA always fires and never repeats the exact same sentence back-to-back
        val secondManual = ttsManager.speakCtaWithResult(
            activeGameName = "PJL Simulator",
            forceManual = true,
            nowMs = baseNow + 11_000L
        )
        assertTrue(secondManual is com.example.audio.TtsDispatchResult.Enqueued)
        assertNotEquals(firstText, (secondManual as com.example.audio.TtsDispatchResult.Enqueued).text)

        // Gift/GIF pauses auto CTA while active/recent
        ttsManager.clearQueue()
        val giftRes = ttsManager.speakGiftThankYouWithResult(
            username = "@sultan",
            giftName = "Rose",
            isGif = false,
            activeGameName = "PJL Simulator"
        )
        assertTrue(giftRes is com.example.audio.TtsDispatchResult.Enqueued)
        val pausedByGift = ttsManager.speakCtaWithResult(
            activeGameName = "PJL Simulator",
            eventsSinceLastCta = 10,
            forceManual = false,
            nowMs = System.currentTimeMillis() + 500L
        )
        assertTrue(pausedByGift is com.example.audio.TtsDispatchResult.Dropped)
        assertEquals(
            com.example.audio.IndonesianTtsManager.DROP_CTA_PAUSED_GIFT,
            (pausedByGift as com.example.audio.TtsDispatchResult.Dropped).reason
        )

        // Telemetry tracks cta events separately
        val telemetry = com.example.model.EventTelemetryState().withEventCounted("cta")
        assertEquals(1, telemetry.ctaCount)

        ttsManager.shutdown()
    }

    @Test
    fun `speakChatReplyWithFallback drops when both smart reply and read comment toggles are off`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val ttsManager = com.example.audio.IndonesianTtsManager(context)

        val dropped = ttsManager.speakChatReplyWithFallback(
            username = "@budi",
            comment = "halo bang",
            activeGameName = "PJL Simulator",
            smartReplyEnabled = false,
            readCommentEnabled = false
        )
        assertTrue(dropped is com.example.audio.TtsDispatchResult.Dropped)
        assertEquals(
            com.example.audio.IndonesianTtsManager.DROP_TOGGLE_OFF,
            (dropped as com.example.audio.TtsDispatchResult.Dropped).reason
        )

        ttsManager.shutdown()
    }

    @Test
    fun `micro pill labels drop telemetry and gift combo dedupe behave correctly`() = runBlocking {
        // 1) Compact micro-pill labels
        val okMs = com.example.overlay.LiveConnectionFormatter.formatPill(
            com.example.overlay.LiveConnectionSnapshot(
                netState = com.example.overlay.NetState.ONLINE,
                wsState = com.example.overlay.WsConnState.Connected,
                latencyMs = 214
            )
        )
        assertEquals("214ms", okMs.microLabel)
        assertEquals("WS OK · 214ms", okMs.label)

        val okNoMs = com.example.overlay.LiveConnectionFormatter.formatPill(
            com.example.overlay.LiveConnectionSnapshot(
                netState = com.example.overlay.NetState.ONLINE,
                wsState = com.example.overlay.WsConnState.Connected,
                latencyMs = null
            )
        )
        assertEquals("WS", okNoMs.microLabel)

        val waiting = com.example.overlay.LiveConnectionFormatter.formatPill(
            com.example.overlay.LiveConnectionSnapshot(
                netState = com.example.overlay.NetState.ONLINE,
                wsState = com.example.overlay.WsConnState.Connected,
                latencyMs = 180,
                waitingForRoomEvents = true
            )
        )
        assertEquals("Tunggu", waiting.microLabel)

        val retry = com.example.overlay.LiveConnectionFormatter.formatPill(
            com.example.overlay.LiveConnectionSnapshot(
                netState = com.example.overlay.NetState.ONLINE,
                wsState = com.example.overlay.WsConnState.Reconnecting(attempt = 2, reason = "DNS")
            )
        )
        assertEquals("#2", retry.microLabel)

        val offline = com.example.overlay.LiveConnectionFormatter.formatPill(
            com.example.overlay.LiveConnectionSnapshot(
                netState = com.example.overlay.NetState.OFFLINE,
                wsState = com.example.overlay.WsConnState.Disconnected("Offline")
            )
        )
        assertEquals("Offline", offline.microLabel)

        val disconnected = com.example.overlay.LiveConnectionFormatter.formatPill(
            com.example.overlay.LiveConnectionSnapshot(
                netState = com.example.overlay.NetState.ONLINE,
                wsState = com.example.overlay.WsConnState.Disconnected("TLS")
            )
        )
        assertEquals("Putus", disconnected.microLabel)

        // 2) WS drop telemetry + gift combo updates sharing groupId
        val manager = TikTokWebSocketManager()
        val capturedDrops = mutableListOf<com.example.network.WsDropEvent>()
        val collectJob = async(kotlinx.coroutines.Dispatchers.Unconfined) {
            manager.dropEvents.collect { capturedDrops.add(it) }
        }

        manager.handleIncomingJson("""{invalid-json""")
        manager.handleIncomingJson("""{"event":"chat","user":"budi","comment":""}""")
        manager.handleIncomingJson("""{"event":"chat","user":"budi","comment":"halo","msgId":"c1"}""")
        manager.handleIncomingJson("""{"event":"chat","user":"budi","comment":"halo","msgId":"c1"}""")
        // Gift combo updates sharing groupId should NOT be dropped until exact replay
        manager.handleIncomingJson("""{"event":"gift","user":"sultan","giftName":"Rose","groupId":"g1","diamondCount":1,"repeatCount":1}""")
        manager.handleIncomingJson("""{"event":"gift","user":"sultan","giftName":"Rose","groupId":"g1","diamondCount":1,"repeatCount":3}""")
        manager.handleIncomingJson("""{"event":"gift","user":"sultan","giftName":"Rose","groupId":"g1","diamondCount":1,"repeatCount":3}""")

        assertTrue(capturedDrops.any { it.reason == TikTokWebSocketManager.DROP_REASON_BAD_PAYLOAD })
        assertTrue(capturedDrops.any { it.eventType == "chat" && it.reason == TikTokWebSocketManager.DROP_REASON_EMPTY })
        assertTrue(capturedDrops.any { it.eventType == "chat" && it.reason == TikTokWebSocketManager.DROP_REASON_DUPLICATE })
        assertTrue(capturedDrops.any { it.eventType == "gift" && it.reason == TikTokWebSocketManager.DROP_REASON_DUPLICATE })

        val gifts = manager.comments.value.filter { it.isGift }
        assertEquals(2, gifts.size)
        assertEquals(1, gifts[0].repeatCount)
        assertEquals(3, gifts[1].repeatCount)

        collectJob.cancel()
        manager.release()
    }
}
