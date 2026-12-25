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
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `viewmodel toggles mode syncs settings and queues gift videos in fifo order`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = LiveStudioViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals(StreamMode.CAMERA, vm.uiState.value.streamMode)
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
    fun `race crowd support targets dynamic standings position and enforces per-viewer cooldown`() = runBlocking {
        val testScope = kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default
        )
        val controller = com.example.game.RaceGameController(testScope)
        try {
            controller.onJoin("ali", uniqueId = "u_ali")
            controller.onJoin("budi", uniqueId = "u_budi")
            controller.startRace()

            val deadline = System.currentTimeMillis() + 8000L
            while (controller.state.value.status != com.example.game.RaceStatus.RUNNING &&
                System.currentTimeMillis() < deadline
            ) {
                kotlinx.coroutines.delay(50L)
            }
            assertEquals(com.example.game.RaceStatus.RUNNING, controller.state.value.status)

            // Make "budi" lead (#1) and "ali" second (#2)
            controller.onLike("budi", 40, uniqueId = "u_budi")
            controller.onLike("ali", 15, uniqueId = "u_ali")
            val standings = controller.state.value.top10Participants
            assertEquals("u_budi", standings[0].userKey)
            assertEquals("u_ali", standings[1].userKey)

            // Comment "1" boosts current #1 (budi), not lane 1
            controller.onChat("viewer_a", uniqueId = "va", comment = "1")
            val afterFirstSupport = controller.state.value.participants.first { it.userKey == "u_budi" }
            assertTrue(afterFirstSupport.isCrowdBoosted)

            // Immediate spam "2" from same viewer_a should be ignored due to cooldown
            controller.onChat("viewer_a", uniqueId = "va", comment = "2")
            val aliAfterSpam = controller.state.value.participants.first { it.userKey == "u_ali" }
            assertFalse(aliAfterSpam.isCrowdBoosted)

            // Non-pure-numeric comment from viewer_b should NOT trigger boost
            controller.onChat("viewer_b", uniqueId = "vb", comment = "1 semangat!")
            val aliAfterText = controller.state.value.participants.first { it.userKey == "u_ali" }
            assertFalse(aliAfterText.isCrowdBoosted)

            // Exact numeric "2" from viewer_b boosts current #2 (ali)
            controller.onChat("viewer_b", uniqueId = "vb", comment = " 2 ")
            val aliAfterValid = controller.state.value.participants.first { it.userKey == "u_ali" }
            assertTrue(aliAfterValid.isCrowdBoosted)
        } finally {
            controller.clear()
            testScope.coroutineContext.cancelChildren()
        }
    }

    @Test
    fun `race track obstacles spawn mystery boxes and traps and resolve shield vs slip accurately`() = runBlocking {
        val testScope = kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default
        )
        val controller = com.example.game.RaceGameController(testScope)
        try {
            controller.onJoin("adi", uniqueId = "u_adi")
            controller.startRace()

            val deadline = System.currentTimeMillis() + 8000L
            while (controller.state.value.status != com.example.game.RaceStatus.RUNNING &&
                System.currentTimeMillis() < deadline
            ) {
                kotlinx.coroutines.delay(50L)
            }
            assertEquals(com.example.game.RaceStatus.RUNNING, controller.state.value.status)

            val generated = controller.state.value.trackObstacles
            assertTrue(generated.any { it.kind == com.example.game.TrackObstacleKind.MYSTERY_BOX })
            assertTrue(
                generated.any {
                    it.kind == com.example.game.TrackObstacleKind.BANANA_PEEL ||
                        it.kind == com.example.game.TrackObstacleKind.MUD_PUDDLE
                }
            )

            // Test deterministic collision with Banana Peel (unshielded vs shielded) on lane 1 (adi)
            val adiLane = controller.state.value.participants.first { it.userKey == "u_adi" }.laneIndex %
                com.example.game.RACE_VISIBLE_LANES
            val adiCurMeters = controller.state.value.participants.first { it.userKey == "u_adi" }.progress *
                com.example.game.RACE_TRACK_METERS
            val trapDistance = (adiCurMeters + 10f).coerceAtLeast(30f)

            controller.setTrackObstaclesForTest(
                listOf(
                    com.example.game.TrackObstacle(
                        id = "banana_1",
                        kind = com.example.game.TrackObstacleKind.BANANA_PEEL,
                        distanceMeters = trapDistance,
                        laneIndex = adiLane
                    )
                )
            )
            // Tap adi across the banana peel
            controller.onLike("adi", 40, uniqueId = "u_adi")
            val adiAfterTrap = controller.state.value.participants.first { it.userKey == "u_adi" }
            assertTrue(adiAfterTrap.isStunned)
            assertTrue(adiAfterTrap.hasEffectPopup)
            assertEquals("🍌 TERPELESET!", adiAfterTrap.effectPopupText)
            assertTrue(controller.state.value.trackObstacles.first { it.id == "banana_1" }.isConsumed)

            // Now test shielded Host (lane 0) passing over a Mud Puddle without getting stunned
            val hostRunner = controller.state.value.participants.first { it.isHost }
            val hostLane = hostRunner.laneIndex % com.example.game.RACE_VISIBLE_LANES
            val hostMeters = hostRunner.progress * com.example.game.RACE_TRACK_METERS
            controller.onGift(hostRunner.username, "", "Rosa", uniqueId = hostRunner.uniqueId, coinValue = 40)
            controller.setTrackObstaclesForTest(
                listOf(
                    com.example.game.TrackObstacle(
                        id = "mud_1",
                        kind = com.example.game.TrackObstacleKind.MUD_PUDDLE,
                        distanceMeters = hostMeters + 8f,
                        laneIndex = hostLane
                    )
                )
            )
            controller.onLike(hostRunner.username, 30, uniqueId = hostRunner.uniqueId)
            val hostAfterMud = controller.state.value.participants.first { it.isHost }
            assertFalse(hostAfterMud.isStunned)
            assertTrue(hostAfterMud.isShielded)
            assertEquals("🛡️ KEBAL!", hostAfterMud.effectPopupText)
        } finally {
            controller.clear()
            testScope.coroutineContext.cancelChildren()
        }
    }

    @Test
    fun `race 3-round knockout eliminates outside top 10 in r1, top 5 in r2, shows podium in r3, and allows tribune boosts`() = runBlocking {
        val testScope = kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default
        )
        val controller = com.example.game.RaceGameController(testScope)
        try {
            // Join 12 viewers (+ Host = 13 runners in Round 1)
            for (i in 1..12) {
                controller.onJoin("pelari_$i", uniqueId = "p_$i")
            }
            assertEquals(1, controller.state.value.currentRound)
            assertEquals(13, controller.state.value.participants.size)

            controller.startRace()
            val deadline1 = System.currentTimeMillis() + 8000L
            while (controller.state.value.status != com.example.game.RaceStatus.RUNNING &&
                System.currentTimeMillis() < deadline1
            ) {
                kotlinx.coroutines.delay(50L)
            }
            assertEquals(com.example.game.RaceStatus.RUNNING, controller.state.value.status)

            // Give pelari_1..10 more likes so they finish Top 10
            for (i in 1..10) {
                controller.onLike("pelari_$i", 20 + i, uniqueId = "p_$i")
            }

            // Finish Round 1 -> should enter ROUND_RESULT with 10 qualifiers and 3 relegated to tribune
            controller.simulateFinishRace()
            assertEquals(com.example.game.RaceRoundPhase.ROUND_RESULT, controller.state.value.roundPhase)
            assertEquals("10 BESAR LOLOS KE RONDE 2!", controller.state.value.roundResultBannerTitle)
            assertEquals(10, controller.state.value.roundResultQualifiers.size)
            assertEquals(3, controller.state.value.tribuneSpectators.size)

            // Advance immediately to Round 2 (Semifinal)
            controller.startNewRound()
            val deadline2 = System.currentTimeMillis() + 8000L
            while (controller.state.value.status != com.example.game.RaceStatus.RUNNING &&
                System.currentTimeMillis() < deadline2
            ) {
                kotlinx.coroutines.delay(50L)
            }
            assertEquals(2, controller.state.value.currentRound)
            assertEquals(com.example.game.RaceStatus.RUNNING, controller.state.value.status)
            assertEquals(10, controller.state.value.participants.size)

            // New viewer joining in Round 2 goes to waitingQueue (Tribune), NOT active track
            controller.onJoin("pendatang_r2", uniqueId = "p_r2")
            assertEquals(10, controller.state.value.participants.size)
            assertTrue(controller.state.value.waitingQueue.any { it.userKey == "p_r2" })

            // Tribune viewer commenting "1" still boosts #1 on track during Round 2
            val leaderBefore = controller.state.value.top10Participants.first()
            controller.onChat("pendatang_r2", uniqueId = "p_r2", comment = "1")
            val leaderAfter = controller.state.value.participants.first { it.userKey == leaderBefore.userKey }
            assertTrue(leaderAfter.isCrowdBoosted)

            // Tribune viewer sending Mawar during Round 2 boosts a track runner without entering R2 track
            controller.onGift("pendatang_r2", "", "Mawar", uniqueId = "p_r2")
            assertEquals(10, controller.state.value.participants.size)
            assertTrue(controller.state.value.participants.any { it.isBoosted })

            // Finish Round 2 -> ROUND_RESULT with 5 qualifiers
            controller.simulateFinishRace()
            assertEquals(com.example.game.RaceRoundPhase.ROUND_RESULT, controller.state.value.roundPhase)
            assertEquals("5 BESAR MENUJU FINAL!", controller.state.value.roundResultBannerTitle)
            assertEquals(5, controller.state.value.roundResultQualifiers.size)

            // Advance immediately to Round 3 (Final)
            controller.startNewRound()
            val deadline3 = System.currentTimeMillis() + 8000L
            while (controller.state.value.status != com.example.game.RaceStatus.RUNNING &&
                System.currentTimeMillis() < deadline3
            ) {
                kotlinx.coroutines.delay(50L)
            }
            assertEquals(3, controller.state.value.currentRound)
            assertEquals(5, controller.state.value.participants.size)

            // Finish Round 3 -> FINAL_PODIUM
            controller.simulateFinishRace()
            assertEquals(com.example.game.RaceRoundPhase.FINAL_PODIUM, controller.state.value.roundPhase)

            // Reset tournament back to Round 1 -> tribune & waitingQueue can compete again
            controller.startNewRound()
            assertEquals(1, controller.state.value.currentRound)
            assertEquals(com.example.game.RaceRoundPhase.RACING, controller.state.value.roundPhase)
            assertEquals(com.example.game.RaceStatus.LOBBY, controller.state.value.status)
            assertTrue(controller.state.value.tribuneSpectators.isEmpty())
            assertTrue(controller.state.value.participants.any { it.userKey == "p_r2" })
        } finally {
            controller.clear()
            testScope.coroutineContext.cancelChildren()
        }
    }
}
