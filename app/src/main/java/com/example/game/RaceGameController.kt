package com.example.game

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.ceil

class RaceGameController(
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(RaceGameUiState())
    val state: StateFlow<RaceGameUiState> = _state.asStateFlow()

    private var tickJob: Job? = null
    private var noticeJob: Job? = null
    private var raceStartElapsedMs: Long = 0L
    private var nextFinishOrder: Int = 1
    private var simRunnerIndex: Int = 0

    fun toggleGameVisibility() {
        _state.update { current ->
            current.copy(isGameModeVisible = !current.isGameModeVisible)
        }
    }

    fun openSettings() {
        _state.update { it.copy(isSettingsSheetOpen = true) }
    }

    fun closeSettings() {
        _state.update { it.copy(isSettingsSheetOpen = false) }
    }

    fun saveSettings(rawSettings: RaceGameSettings) {
        val sanitized = rawSettings.copy(
            entryGiftName = rawSettings.entryGiftName.trim().ifBlank { "Love Oren" },
            boost1GiftName = rawSettings.boost1GiftName.trim().ifBlank { "Rose" },
            boost1DurationSeconds = rawSettings.boost1DurationSeconds.coerceIn(1, 60),
            boost1SpeedMultiplier = rawSettings.boost1SpeedMultiplier.coerceIn(1.1f, 8.0f),
            boost2GiftName = rawSettings.boost2GiftName.trim().ifBlank { "Doughnut" },
            boost2DurationSeconds = rawSettings.boost2DurationSeconds.coerceIn(1, 60),
            boost2SpeedMultiplier = rawSettings.boost2SpeedMultiplier.coerceIn(1.1f, 10.0f),
            rocketGiftName = rawSettings.rocketGiftName.trim().ifBlank { "Rocket" },
            rocketStunDurationSeconds = rawSettings.rocketStunDurationSeconds.coerceIn(1, 15),
            raceDurationMinutes = rawSettings.raceDurationMinutes.coerceIn(1, 30)
        )
        _state.update { current ->
            val updatedRemaining = if (current.status == RaceStatus.LOBBY) {
                sanitized.raceDurationMinutes * 60
            } else {
                current.remainingSeconds
            }
            current.copy(
                settings = sanitized,
                remainingSeconds = updatedRemaining,
                isSettingsSheetOpen = false
            )
        }
        showNotice("Pengaturan game disimpan!")
    }

    fun startRace() {
        val current = _state.value
        if (current.status == RaceStatus.RUNNING) return

        val runnersToStart = when {
            current.participants.isNotEmpty() -> current.participants
            current.waitingQueue.isNotEmpty() -> current.waitingQueue
            else -> {
                showNotice(
                    "Belum ada peserta! Follow + kirim \"${current.settings.entryGiftName}\" untuk ikut"
                )
                return
            }
        }

        val usedQueueDirectly = current.participants.isEmpty() && current.waitingQueue.isNotEmpty()
        val preparedRunners = runnersToStart.mapIndexed { idx, p ->
            p.copy(
                laneIndex = idx,
                progress = 0f,
                boostRemainingSeconds = 0f,
                boostMultiplier = 1f,
                stunRemainingSeconds = 0f,
                totalLikes = 0,
                finishOrder = null,
                finishTimeMs = null
            )
        }

        val totalSeconds = current.settings.raceDurationMinutes * 60
        raceStartElapsedMs = System.currentTimeMillis()
        nextFinishOrder = 1

        _state.update { state ->
            state.copy(
                isGameModeVisible = true,
                status = RaceStatus.RUNNING,
                participants = preparedRunners,
                waitingQueue = if (usedQueueDirectly) emptyList() else state.waitingQueue,
                results = emptyList(),
                activeRockets = emptyList(),
                remainingSeconds = totalSeconds
            )
        }

        showNotice("Lomba Ronde #${_state.value.roundNumber} DIMULAI!")
        startTickLoop()
    }

    fun resetRace() {
        stopTickLoop()
        _state.update { current ->
            current.copy(
                status = RaceStatus.LOBBY,
                participants = emptyList(),
                waitingQueue = emptyList(),
                results = emptyList(),
                activeRockets = emptyList(),
                remainingSeconds = current.settings.raceDurationMinutes * 60
            )
        }
        showNotice("Lintasan di-reset. Siap untuk lomba baru!")
    }

    fun startNewRound() {
        stopTickLoop()
        val current = _state.value
        val promoted = current.waitingQueue.mapIndexed { idx, p ->
            p.copy(
                laneIndex = idx,
                progress = 0f,
                boostRemainingSeconds = 0f,
                boostMultiplier = 1f,
                stunRemainingSeconds = 0f,
                totalLikes = 0,
                finishOrder = null,
                finishTimeMs = null
            )
        }
        val nextRound = current.roundNumber + 1
        _state.update { state ->
            state.copy(
                status = RaceStatus.LOBBY,
                roundNumber = nextRound,
                participants = promoted,
                waitingQueue = emptyList(),
                results = emptyList(),
                activeRockets = emptyList(),
                remainingSeconds = state.settings.raceDurationMinutes * 60
            )
        }
        val msg = if (promoted.isNotEmpty()) {
            "Ronde #$nextRound siap! ${promoted.size} peserta antrean masuk lintasan"
        } else {
            "Ronde #$nextRound siap! Follow + kirim \"${current.settings.entryGiftName}\""
        }
        showNotice(msg)
    }

    fun onFollow(username: String, avatarUrl: String = "") {
        val cleanName = username.trim().ifBlank { "Penonton" }
        val key = normalizeRaceUserKey(cleanName)
        var shouldPromptGift = false

        _state.update { current ->
            val updatedFollows = current.followedUsers + key
            val alreadyJoined = current.participants.any { it.userKey == key } ||
                current.waitingQueue.any { it.userKey == key }
            shouldPromptGift = !alreadyJoined
            current.copy(followedUsers = updatedFollows)
        }

        if (shouldPromptGift) {
            val entryGift = _state.value.settings.entryGiftName
            showNotice("@$cleanName sudah follow! Kirim \"$entryGift\" untuk ikut lomba")
        }
    }

    fun onLike(username: String, count: Int) {
        val current = _state.value
        if (current.status != RaceStatus.RUNNING) return
        val key = normalizeRaceUserKey(username)
        val safeCount = count.coerceIn(1, 50)
        val targetExists = current.participants.any { it.userKey == key && !it.isFinished }
        if (!targetExists) return

        val nowElapsed = System.currentTimeMillis() - raceStartElapsedMs
        val deltaAdvance = safeCount * LIKE_STEP_PROGRESS

        var shouldFinish = false
        _state.update { state ->
            val updated = state.participants.map { runner ->
                if (runner.userKey != key || runner.isFinished) {
                    runner
                } else {
                    val effectiveStep = if (runner.isStunned) {
                        deltaAdvance * 0.15f
                    } else if (runner.isBoosted) {
                        deltaAdvance * runner.boostMultiplier
                    } else {
                        deltaAdvance
                    }
                    val nextProgress = (runner.progress + effectiveStep).coerceAtMost(1f)
                    if (nextProgress >= 1f && runner.finishOrder == null) {
                        shouldFinish = true
                        runner.copy(
                            progress = 1f,
                            totalLikes = runner.totalLikes + safeCount,
                            finishOrder = nextFinishOrder++,
                            finishTimeMs = nowElapsed
                        )
                    } else {
                        runner.copy(
                            progress = nextProgress,
                            totalLikes = runner.totalLikes + safeCount
                        )
                    }
                }
            }
            state.copy(participants = updated)
        }

        if (shouldFinish) {
            finishRace()
        }
    }

    fun onGift(username: String, avatarUrl: String, giftName: String) {
        val cleanName = username.trim().ifBlank { "Penonton" }
        val key = normalizeRaceUserKey(cleanName)
        val normalizedGift = giftName.trim().lowercase()
        val settings = _state.value.settings

        val isEntryGift = matchesGift(normalizedGift, settings.entryGiftName, listOf("love orange"))
        val isBoost2Gift = matchesGift(normalizedGift, settings.boost2GiftName, listOf("donut", "donat", "doughnut"))
        val isBoost1Gift = matchesGift(normalizedGift, settings.boost1GiftName, listOf("rose", "mawar"))
        val isRocketGift = matchesGift(normalizedGift, settings.rocketGiftName, listOf("rocket", "roket", "bom", "bomb"))

        if (isEntryGift) {
            handleEntryGift(key, cleanName, avatarUrl, settings.entryGiftName)
        }

        if (_state.value.status == RaceStatus.RUNNING) {
            when {
                isBoost2Gift -> applyBoost(
                    userKey = key,
                    username = cleanName,
                    giftLabel = settings.boost2GiftName,
                    durationSeconds = settings.boost2DurationSeconds,
                    multiplier = settings.boost2SpeedMultiplier
                )
                isBoost1Gift -> applyBoost(
                    userKey = key,
                    username = cleanName,
                    giftLabel = settings.boost1GiftName,
                    durationSeconds = settings.boost1DurationSeconds,
                    multiplier = settings.boost1SpeedMultiplier
                )
                isRocketGift -> launchRocket(senderKey = key, senderName = cleanName)
            }
        }
    }

    private fun handleEntryGift(
        key: String,
        cleanName: String,
        avatarUrl: String,
        entryGiftLabel: String
    ) {
        val current = _state.value
        val hasFollowed = current.followedUsers.contains(key)
        if (!hasFollowed) {
            showNotice("@$cleanName kirim \"$entryGiftLabel\", silakan FOLLOW dulu untuk masuk!")
            return
        }

        val alreadyInRace = current.participants.any { it.userKey == key }
        val alreadyQueued = current.waitingQueue.any { it.userKey == key }
        if (alreadyInRace || alreadyQueued) return

        val colorIndex = (current.participants.size + current.waitingQueue.size) % runnerPaletteColors.size
        val runner = RaceParticipant(
            userKey = key,
            username = cleanName,
            avatarUrl = avatarUrl,
            laneIndex = if (current.status == RaceStatus.RUNNING) {
                current.waitingQueue.size
            } else {
                current.participants.size
            },
            colorHex = runnerPaletteColors[colorIndex]
        )

        if (current.status == RaceStatus.RUNNING) {
            _state.update { state ->
                state.copy(waitingQueue = state.waitingQueue + runner)
            }
            showNotice("@$cleanName masuk Antrean ronde berikutnya!")
        } else {
            _state.update { state ->
                state.copy(participants = state.participants + runner)
            }
            showNotice("@$cleanName resmi masuk lintasan lomba!")
        }
    }

    private fun applyBoost(
        userKey: String,
        username: String,
        giftLabel: String,
        durationSeconds: Int,
        multiplier: Float
    ) {
        val found = _state.value.participants.any { it.userKey == userKey && !it.isFinished }
        if (!found) return

        _state.update { state ->
            val updated = state.participants.map { runner ->
                if (runner.userKey == userKey && !runner.isFinished) {
                    runner.copy(
                        boostRemainingSeconds = maxOf(
                            runner.boostRemainingSeconds,
                            durationSeconds.toFloat()
                        ),
                        boostMultiplier = maxOf(runner.boostMultiplier, multiplier),
                        stunRemainingSeconds = 0f
                    )
                } else {
                    runner
                }
            }
            state.copy(participants = updated)
        }
        showNotice("@$username BOOST $giftLabel (${durationSeconds}d • x$multiplier)!")
    }

    private fun launchRocket(senderKey: String, senderName: String) {
        val current = _state.value
        val candidates = current.participants.filter { !it.isFinished && it.userKey != senderKey }
        val target = candidates.maxByOrNull { it.progress }
            ?: current.participants.filter { !it.isFinished }.maxByOrNull { it.progress }
            ?: return

        val senderProgress = current.participants.firstOrNull { it.userKey == senderKey }?.progress ?: 0f
        val projectile = ActiveRocketProjectile(
            senderName = senderName,
            targetUserKey = target.userKey,
            targetLaneIndex = target.laneIndex,
            startProgress = senderProgress.coerceIn(0f, 0.85f),
            targetProgress = target.progress.coerceIn(0.05f, 1f),
            flightProgress = 0f
        )

        _state.update { state ->
            state.copy(activeRockets = state.activeRockets + projectile)
        }
        showNotice("@$senderName luncurkan ROKET ke @${target.username}!")
    }

    private fun startTickLoop() {
        stopTickLoop()
        tickJob = scope.launch {
            var lastTickMs = System.currentTimeMillis()
            while (true) {
                delay(TICK_INTERVAL_MS)
                val nowMs = System.currentTimeMillis()
                val dtSec = ((nowMs - lastTickMs).coerceIn(16L, 250L)) / 1000f
                lastTickMs = nowMs

                val current = _state.value
                if (current.status != RaceStatus.RUNNING) break

                val totalDurationSec = current.settings.raceDurationMinutes * 60
                val elapsedSec = (nowMs - raceStartElapsedMs) / 1000f
                val remaining = ceil((totalDurationSec - elapsedSec).coerceAtLeast(0f)).toInt()
                val stunDurationSec = current.settings.rocketStunDurationSeconds.toFloat()

                val impactedTargets = mutableSetOf<String>()
                val nextRockets = current.activeRockets.mapNotNull { rocket ->
                    val nextFlight = rocket.flightProgress + (dtSec / ROCKET_FLIGHT_SECONDS)
                    if (nextFlight >= 1f) {
                        impactedTargets += rocket.targetUserKey
                        null
                    } else {
                        rocket.copy(flightProgress = nextFlight)
                    }
                }

                var someoneFinished = false
                val nowElapsed = nowMs - raceStartElapsedMs

                val nextParticipants = current.participants.map { runner ->
                    var boostLeft = (runner.boostRemainingSeconds - dtSec).coerceAtLeast(0f)
                    var boostMult = if (boostLeft > 0.05f) runner.boostMultiplier else 1f
                    var stunLeft = (runner.stunRemainingSeconds - dtSec).coerceAtLeast(0f)

                    if (impactedTargets.contains(runner.userKey) && !runner.isFinished) {
                        stunLeft = stunDurationSec
                        boostLeft = 0f
                        boostMult = 1f
                    }

                    if (runner.isFinished) {
                        runner.copy(
                            boostRemainingSeconds = 0f,
                            boostMultiplier = 1f,
                            stunRemainingSeconds = 0f
                        )
                    } else {
                        val speedFactor = if (stunLeft > 0.05f) 0f else boostMult
                        val nextProgress = (runner.progress + BASE_SPEED_PER_SEC * speedFactor * dtSec)
                            .coerceAtMost(1f)

                        if (nextProgress >= 1f) {
                            someoneFinished = true
                            runner.copy(
                                progress = 1f,
                                boostRemainingSeconds = boostLeft,
                                boostMultiplier = boostMult,
                                stunRemainingSeconds = stunLeft,
                                finishOrder = nextFinishOrder++,
                                finishTimeMs = nowElapsed
                            )
                        } else {
                            runner.copy(
                                progress = nextProgress,
                                boostRemainingSeconds = boostLeft,
                                boostMultiplier = boostMult,
                                stunRemainingSeconds = stunLeft
                            )
                        }
                    }
                }

                _state.update { state ->
                    state.copy(
                        participants = nextParticipants,
                        activeRockets = nextRockets,
                        remainingSeconds = remaining
                    )
                }

                if (someoneFinished || remaining <= 0) {
                    finishRace()
                    break
                }
            }
        }
    }

    private fun finishRace() {
        stopTickLoop()
        _state.update { current ->
            val ranked = current.participants.sortedWith(
                compareBy<RaceParticipant> { it.finishOrder ?: Int.MAX_VALUE }
                    .thenBy { it.finishTimeMs ?: Long.MAX_VALUE }
                    .thenByDescending { it.progress }
                    .thenByDescending { it.totalLikes }
            )
            current.copy(
                status = RaceStatus.FINISHED,
                results = ranked,
                activeRockets = emptyList(),
                remainingSeconds = if (ranked.any { it.finishOrder != null }) {
                    current.remainingSeconds
                } else {
                    0
                }
            )
        }
        val winner = _state.value.results.firstOrNull()?.username
        showNotice(
            if (winner != null) "SELESAI! Juara 1: @$winner" else "Waktu habis! Lomba selesai"
        )
    }

    private fun stopTickLoop() {
        tickJob?.cancel()
        tickJob = null
    }

    private fun matchesGift(normalizedIncoming: String, configured: String, aliases: List<String>): Boolean {
        val target = configured.trim().lowercase()
        if (target.isNotBlank() && normalizedIncoming == target) return true
        val matchesDefaultSet = aliases.any { it == target }
        return matchesDefaultSet && aliases.any { it == normalizedIncoming }
    }

    private fun showNotice(message: String) {
        noticeJob?.cancel()
        _state.update { it.copy(noticeMessage = message) }
        noticeJob = scope.launch {
            delay(NOTICE_DURATION_MS)
            _state.update { current ->
                if (current.noticeMessage == message) current.copy(noticeMessage = null) else current
            }
        }
    }

    fun toggleTestPanel() {
        _state.update { it.copy(isTestPanelOpen = !it.isTestPanelOpen) }
    }

    // --- Helper simulasi uji coba (memanggil handler event yang sama persis dengan WebSocket asli) ---
    fun simulateRunnerJoin() {
        simRunnerIndex++
        val name = "runner_$simRunnerIndex"
        val avatar = "https://api.dicebear.com/9.x/avataaars/png?seed=$name"
        onFollow(name, avatar)
        onGift(name, avatar, _state.value.settings.entryGiftName)
    }

    fun simulateFollowOnly() {
        simRunnerIndex++
        val name = "test_user$simRunnerIndex"
        onFollow(name, "https://api.dicebear.com/9.x/avataaars/png?seed=$name")
    }

    fun simulateBoost1ForLeader() {
        val current = _state.value
        if (current.status != RaceStatus.RUNNING || current.participants.isEmpty()) {
            showNotice("Mulai lomba dulu untuk mengetes Boost ${current.settings.boost1GiftName}!")
            return
        }
        val target = current.participants.filter { !it.isFinished }.maxByOrNull { it.progress }
            ?: current.participants.first()
        onGift(target.username, target.avatarUrl, current.settings.boost1GiftName)
    }

    fun simulateBoost2ForTrailing() {
        val current = _state.value
        if (current.status != RaceStatus.RUNNING || current.participants.isEmpty()) {
            showNotice("Mulai lomba dulu untuk mengetes Boost ${current.settings.boost2GiftName}!")
            return
        }
        val target = current.participants.filter { !it.isFinished }.minByOrNull { it.progress }
            ?: current.participants.first()
        onGift(target.username, target.avatarUrl, current.settings.boost2GiftName)
    }

    fun simulateRocketAttack() {
        val current = _state.value
        if (current.status != RaceStatus.RUNNING || current.participants.isEmpty()) {
            showNotice("Mulai lomba dulu untuk mengetes Bom Roket!")
            return
        }
        val sender = current.participants.minByOrNull { it.progress } ?: current.participants.first()
        onGift(sender.username, sender.avatarUrl, current.settings.rocketGiftName)
    }

    fun simulateTapLikeForRandom() {
        val current = _state.value
        if (current.status != RaceStatus.RUNNING || current.participants.isEmpty()) {
            showNotice("Mulai lomba dulu untuk mengetes Tap-Tap (Like)!")
            return
        }
        val target = current.participants[simRunnerIndex % current.participants.size]
        simRunnerIndex++
        onLike(target.username, 10)
        showNotice("@${target.username} tap-tap +10 likes!")
    }

    fun simulateFinishRace() {
        val current = _state.value
        if (current.participants.isEmpty()) {
            showNotice("Tambahkan peserta dulu untuk mengetes Papan Pemenang!")
            return
        }
        if (current.status == RaceStatus.FINISHED) return
        finishRace()
    }

    fun clear() {
        stopTickLoop()
        noticeJob?.cancel()
    }

    companion object {
        private const val TICK_INTERVAL_MS = 60L
        private const val BASE_SPEED_PER_SEC = 0.0085f
        private const val LIKE_STEP_PROGRESS = 0.0055f
        private const val ROCKET_FLIGHT_SECONDS = 0.75f
        private const val NOTICE_DURATION_MS = 3200L
    }
}
