package com.example.game

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

class TugOfWarController(
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(TugOfWarUiState())
    val state: StateFlow<TugOfWarUiState> = _state.asStateFlow()

    private val _soundEvents = MutableSharedFlow<TugSoundEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val soundEvents: SharedFlow<TugSoundEvent> = _soundEvents.asSharedFlow()

    private val _commentaryEvents = MutableSharedFlow<TugCommentaryEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val commentaryEvents: SharedFlow<TugCommentaryEvent> = _commentaryEvents.asSharedFlow()

    private var tickJob: Job? = null
    private var countdownJob: Job? = null
    private var postWinCountdownJob: Job? = null
    private var noticeJob: Job? = null
    private var inactivityCleanupJob: Job? = null

    private var popupSeq = 1L
    private var simUserIndex = 1
    private var lastCommentaryEmitMs = 0L
    private var lastNearTensionSoundMs = 0L
    private var lastDominatingAnnouncedTeam: TugTeam? = null
    private var lastNearBoundaryAnnouncedTeam: TugTeam? = null
    private var matchTimerAccMs = 0L

    @Volatile
    private var hostAvatarUrl: String = ""
    private val knownAvatars: MutableMap<String, String> = mutableMapOf()

    init {
        seedHostIfAbsent()
        startInactivityCleanupLoop()
    }

    private fun seedHostIfAbsent() {
        val now = System.currentTimeMillis()
        _state.update { current ->
            val hasHost = current.participants.any { it.isHost }
            if (hasHost) return@update current
            val host = TugPlayer(
                userKey = HOST_USER_KEY,
                username = HOST_DISPLAY_NAME,
                uniqueId = HOST_USER_KEY,
                avatarUrl = hostAvatarUrl,
                team = TugTeam.RED,
                totalPullPower = 0f,
                lastPullTimeMs = 0L,
                lastActiveTimeMs = now,
                isHost = true
            )
            recalculateBuckets(current.copy(participants = current.participants + host))
        }
    }

    fun updateHostAvatar(url: String) {
        val clean = url.trim()
        if (clean.isBlank()) return
        hostAvatarUrl = clean
        _state.update { current ->
            var changed = false
            val updatedParticipants = current.participants.map { player ->
                if (player.isHost && player.avatarUrl != clean) {
                    changed = true
                    player.copy(avatarUrl = clean)
                } else {
                    player
                }
            }
            if (!changed && current.hostAvatarUrl == clean) {
                return@update current
            }
            recalculateBuckets(
                current.copy(
                    hostAvatarUrl = clean,
                    participants = updatedParticipants
                )
            )
        }
    }

    fun setInitialSoundMuted(muted: Boolean) {
        _state.update { it.copy(isSoundMuted = muted) }
    }

    fun setGameVisible(visible: Boolean) {
        _state.update { current ->
            if (current.isGameModeVisible == visible) current else current.copy(isGameModeVisible = visible)
        }
    }

    fun toggleGameVisibility() {
        _state.update { it.copy(isGameModeVisible = !it.isGameModeVisible) }
    }

    fun toggleTestPanel() {
        _state.update { it.copy(isTestPanelOpen = !it.isTestPanelOpen) }
    }

    fun toggleSoundMute(): Boolean {
        var nowMuted = false
        _state.update { current ->
            nowMuted = !current.isSoundMuted
            current.copy(isSoundMuted = nowMuted)
        }
        showNotice(if (nowMuted) "Suara Tarik Tambang dimatikan" else "Suara Tarik Tambang aktif")
        return nowMuted
    }

    fun startMatch() {
        val status = _state.value.status
        if (status == TugStatus.RUNNING || status == TugStatus.COUNTDOWN) return

        postWinCountdownJob?.cancel()
        countdownJob?.cancel()
        tickJob?.cancel()

        lastDominatingAnnouncedTeam = null
        lastNearBoundaryAnnouncedTeam = null
        matchTimerAccMs = 0L

        _state.update { current ->
            val resetParticipants = current.participants.map {
                it.copy(totalPullPower = 0f, recentGiftFlashMs = 0L, recentDustTriggerMs = 0L)
            }
            recalculateBuckets(
                current.copy(
                    status = TugStatus.COUNTDOWN,
                    ropePosition = 0f,
                    ropeVelocity = 0f,
                    redPowerScore = 0f,
                    bluePowerScore = 0f,
                    remainingSeconds = TUG_DEFAULT_ROUND_SECONDS,
                    winnerTeam = null,
                    mvpPlayer = null,
                    postWinCountdownSeconds = 0,
                    activePowerPopups = emptyList(),
                    countdownLabel = "3",
                    participants = resetParticipants
                )
            )
        }

        countdownJob = scope.launch {
            val steps = listOf("3", "2", "1")
            for (step in steps) {
                _state.update { it.copy(countdownLabel = step) }
                _soundEvents.tryEmit(TugSoundEvent.CountdownBeep)
                delay(720L)
            }
            _state.update {
                it.copy(
                    status = TugStatus.RUNNING,
                    countdownLabel = "TARIK!"
                )
            }
            _soundEvents.tryEmit(TugSoundEvent.CountdownGo)
            emitCommentary(TugCommentaryEvent.MatchStart, bypassCooldown = true)
            startPhysicsLoop()
            delay(650L)
            _state.update { current ->
                if (current.status == TugStatus.RUNNING) current.copy(countdownLabel = null) else current
            }
        }
    }

    fun startNewRound() {
        postWinCountdownJob?.cancel()
        countdownJob?.cancel()
        tickJob?.cancel()

        lastDominatingAnnouncedTeam = null
        lastNearBoundaryAnnouncedTeam = null
        matchTimerAccMs = 0L

        _state.update { current ->
            val refreshed = current.participants.map {
                it.copy(totalPullPower = 0f, recentGiftFlashMs = 0L, recentDustTriggerMs = 0L)
            }
            recalculateBuckets(
                current.copy(
                    status = TugStatus.LOBBY,
                    ropePosition = 0f,
                    ropeVelocity = 0f,
                    redPowerScore = 0f,
                    bluePowerScore = 0f,
                    remainingSeconds = TUG_DEFAULT_ROUND_SECONDS,
                    roundNumber = current.roundNumber + 1,
                    winnerTeam = null,
                    mvpPlayer = null,
                    postWinCountdownSeconds = 0,
                    activePowerPopups = emptyList(),
                    countdownLabel = null,
                    participants = refreshed
                )
            )
        }
        startMatch()
    }

    fun resetSession() {
        postWinCountdownJob?.cancel()
        countdownJob?.cancel()
        tickJob?.cancel()

        lastDominatingAnnouncedTeam = null
        lastNearBoundaryAnnouncedTeam = null
        matchTimerAccMs = 0L
        val now = System.currentTimeMillis()
        val host = TugPlayer(
            userKey = HOST_USER_KEY,
            username = HOST_DISPLAY_NAME,
            uniqueId = HOST_USER_KEY,
            avatarUrl = hostAvatarUrl,
            team = TugTeam.RED,
            totalPullPower = 0f,
            lastPullTimeMs = 0L,
            lastActiveTimeMs = now,
            isHost = true
        )
        _state.update { current ->
            recalculateBuckets(
                current.copy(
                    status = TugStatus.LOBBY,
                    ropePosition = 0f,
                    ropeVelocity = 0f,
                    redPowerScore = 0f,
                    bluePowerScore = 0f,
                    remainingSeconds = TUG_DEFAULT_ROUND_SECONDS,
                    roundNumber = 1,
                    winnerTeam = null,
                    mvpPlayer = null,
                    postWinCountdownSeconds = 0,
                    activePowerPopups = emptyList(),
                    countdownLabel = null,
                    participants = listOf(host)
                )
            )
        }
        showNotice("Sesi Tarik Tambang direset ke Lobby")
    }

    private fun resolveKnownAvatar(userKey: String, rawAvatar: String): String {
        val clean = rawAvatar.trim()
        val isPlaceholder = clean.contains("dicebear.com", ignoreCase = true)
        if (clean.isNotBlank() && !isPlaceholder) {
            knownAvatars[userKey] = clean
            return clean
        }
        if (userKey == HOST_USER_KEY || userKey == "deni.ginanjar") {
            val savedHost = hostAvatarUrl.trim()
            if (savedHost.isNotBlank()) return savedHost
        }
        val cached = knownAvatars[userKey]
        if (!cached.isNullOrBlank()) return cached
        return clean
    }

    fun onJoin(username: String, avatarUrl: String, uniqueId: String = "") {
        val now = System.currentTimeMillis()
        val cleanName = resolveDisplayName(username, uniqueId)
        val userKey = resolveUserKey(username, uniqueId)
        if (userKey.isBlank()) return
        val resolvedAvatar = resolveKnownAvatar(userKey, avatarUrl)

        maybeUpdateHostAvatarFromUser(userKey, resolvedAvatar)

        _state.update { current ->
            val existingIdx = current.participants.indexOfFirst { it.userKey == userKey }
            val updatedList = if (existingIdx >= 0) {
                current.participants.toMutableList().apply {
                    val prev = this[existingIdx]
                    this[existingIdx] = prev.copy(
                        username = if (prev.isHost) prev.username else cleanName,
                        avatarUrl = resolvedAvatar.ifBlank { prev.avatarUrl },
                        lastActiveTimeMs = now
                    )
                }
            } else {
                val balancedTeam = pickBalancedTeam(current.participants)
                current.participants + TugPlayer(
                    userKey = userKey,
                    username = cleanName,
                    uniqueId = uniqueId,
                    avatarUrl = resolvedAvatar,
                    team = balancedTeam,
                    lastActiveTimeMs = now,
                    isHost = userKey == HOST_USER_KEY
                )
            }
            recalculateBuckets(current.copy(participants = updatedList))
        }
    }

    fun onChat(
        username: String,
        avatarUrl: String,
        uniqueId: String = "",
        comment: String
    ) {
        val now = System.currentTimeMillis()
        val cleanName = resolveDisplayName(username, uniqueId)
        val userKey = resolveUserKey(username, uniqueId)
        if (userKey.isBlank()) return
        val resolvedAvatar = resolveKnownAvatar(userKey, avatarUrl)

        maybeUpdateHostAvatarFromUser(userKey, resolvedAvatar)

        val normalizedComment = comment.trim().lowercase(Locale.ROOT)
        val explicitTeam = parseTeamSelection(normalizedComment)
        val isSupportKeyword = explicitTeam != null || isSupportComment(normalizedComment)

        var appliedTeam: TugTeam = TugTeam.RED
        var didPull = false

        _state.update { current ->
            val existingIdx = current.participants.indexOfFirst { it.userKey == userKey }
            val existing = if (existingIdx >= 0) current.participants[existingIdx] else null
            val targetTeam = explicitTeam
                ?: existing?.team
                ?: pickBalancedTeam(current.participants)
            appliedTeam = targetTeam

            val isRunning = current.status == TugStatus.RUNNING
            val pullBoost = if (isRunning && isSupportKeyword) 10f else if (isRunning) 10f else 0f
            didPull = isRunning

            val nextPlayer = if (existing != null) {
                existing.copy(
                    username = if (existing.isHost) existing.username else cleanName,
                    avatarUrl = resolvedAvatar.ifBlank { existing.avatarUrl },
                    team = targetTeam,
                    totalPullPower = existing.totalPullPower + pullBoost,
                    lastPullTimeMs = if (isRunning) now else existing.lastPullTimeMs,
                    lastActiveTimeMs = now,
                    recentDustTriggerMs = if (isRunning) now else existing.recentDustTriggerMs
                )
            } else {
                TugPlayer(
                    userKey = userKey,
                    username = cleanName,
                    uniqueId = uniqueId,
                    avatarUrl = resolvedAvatar,
                    team = targetTeam,
                    totalPullPower = pullBoost,
                    lastPullTimeMs = if (isRunning) now else 0L,
                    lastActiveTimeMs = now,
                    isHost = userKey == HOST_USER_KEY,
                    recentDustTriggerMs = if (isRunning) now else 0L
                )
            }

            val updatedList = current.participants.toMutableList()
            if (existingIdx >= 0) {
                updatedList[existingIdx] = nextPlayer
            } else {
                updatedList.add(nextPlayer)
            }

            if (!isRunning) {
                return@update recalculateBuckets(current.copy(participants = updatedList))
            }

            val dir = if (targetTeam == TugTeam.RED) -1f else 1f
            val velDelta = dir * if (isSupportKeyword) 0.145f else 0.095f
            val redGain = if (targetTeam == TugTeam.RED) pullBoost else 0f
            val blueGain = if (targetTeam == TugTeam.BLUE) pullBoost else 0f
            val popup = TugPowerPopup(
                id = popupSeq++,
                senderName = cleanName,
                team = targetTeam,
                amountText = "+${pullBoost.toInt()} PWR",
                isGift = false,
                createdAtMs = now
            )
            val nextPopups = (current.activePowerPopups.filter { now - it.createdAtMs < POPUP_LIFETIME_MS } + popup)
                .takeLast(MAX_ACTIVE_POPUPS)

            recalculateBuckets(
                current.copy(
                    participants = updatedList,
                    ropeVelocity = (current.ropeVelocity + velDelta).coerceIn(-1.45f, 1.45f),
                    redPowerScore = current.redPowerScore + redGain,
                    bluePowerScore = current.bluePowerScore + blueGain,
                    activePowerPopups = nextPopups,
                    lastPullTeam = targetTeam,
                    lastPullBurstMs = now
                )
            )
        }

        if (explicitTeam != null && !_state.value.isGameModeVisible.not()) {
            // Optional subtle sound on active pull
        }
        if (didPull) {
            _soundEvents.tryEmit(TugSoundEvent.TeamPullBoost)
        }
    }

    fun onLike(
        username: String,
        count: Int,
        avatarUrl: String = "",
        uniqueId: String = ""
    ) {
        val now = System.currentTimeMillis()
        val cleanName = resolveDisplayName(username, uniqueId)
        val userKey = resolveUserKey(username, uniqueId)
        if (userKey.isBlank()) return
        val resolvedAvatar = resolveKnownAvatar(userKey, avatarUrl)

        maybeUpdateHostAvatarFromUser(userKey, resolvedAvatar)
        val effectiveCount = count.coerceIn(1, 25)
        var didPull = false

        _state.update { current ->
            val existingIdx = current.participants.indexOfFirst { it.userKey == userKey }
            val existing = if (existingIdx >= 0) current.participants[existingIdx] else null
            val targetTeam = existing?.team ?: pickBalancedTeam(current.participants)
            val isRunning = current.status == TugStatus.RUNNING
            didPull = isRunning

            val powerGain = if (isRunning) (effectiveCount * 3.5f) else 0f
            val nextPlayer = if (existing != null) {
                existing.copy(
                    username = if (existing.isHost) existing.username else cleanName,
                    avatarUrl = resolvedAvatar.ifBlank { existing.avatarUrl },
                    totalPullPower = existing.totalPullPower + powerGain,
                    lastPullTimeMs = if (isRunning) now else existing.lastPullTimeMs,
                    lastActiveTimeMs = now,
                    recentDustTriggerMs = if (isRunning) now else existing.recentDustTriggerMs
                )
            } else {
                TugPlayer(
                    userKey = userKey,
                    username = cleanName,
                    uniqueId = uniqueId,
                    avatarUrl = resolvedAvatar,
                    team = targetTeam,
                    totalPullPower = powerGain,
                    lastPullTimeMs = if (isRunning) now else 0L,
                    lastActiveTimeMs = now,
                    isHost = userKey == HOST_USER_KEY,
                    recentDustTriggerMs = if (isRunning) now else 0L
                )
            }

            val updatedList = current.participants.toMutableList()
            if (existingIdx >= 0) {
                updatedList[existingIdx] = nextPlayer
            } else {
                updatedList.add(nextPlayer)
            }

            if (!isRunning) {
                return@update recalculateBuckets(current.copy(participants = updatedList))
            }

            val dir = if (targetTeam == TugTeam.RED) -1f else 1f
            val impulse = (0.042f + sqrt(effectiveCount.toFloat()) * 0.032f).coerceAtMost(0.22f)
            val redGain = if (targetTeam == TugTeam.RED) powerGain else 0f
            val blueGain = if (targetTeam == TugTeam.BLUE) powerGain else 0f
            val nextPopups = if (effectiveCount >= 3) {
                val popup = TugPowerPopup(
                    id = popupSeq++,
                    senderName = cleanName,
                    team = targetTeam,
                    amountText = "+${powerGain.toInt().coerceAtLeast(10)} PWR",
                    isGift = false,
                    createdAtMs = now
                )
                (current.activePowerPopups.filter { now - it.createdAtMs < POPUP_LIFETIME_MS } + popup)
                    .takeLast(MAX_ACTIVE_POPUPS)
            } else {
                current.activePowerPopups
            }

            recalculateBuckets(
                current.copy(
                    participants = updatedList,
                    ropeVelocity = (current.ropeVelocity + dir * impulse).coerceIn(-1.45f, 1.45f),
                    redPowerScore = current.redPowerScore + redGain,
                    bluePowerScore = current.bluePowerScore + blueGain,
                    activePowerPopups = nextPopups,
                    lastPullTeam = targetTeam,
                    lastPullBurstMs = now
                )
            )
        }

        if (didPull && effectiveCount >= 3) {
            _soundEvents.tryEmit(TugSoundEvent.TeamPullBoost)
        }
    }

    fun onGift(
        username: String,
        avatarUrl: String,
        giftName: String,
        uniqueId: String = "",
        coinValue: Int = 1,
        forcedTeam: TugTeam? = null
    ) {
        val now = System.currentTimeMillis()
        val cleanName = resolveDisplayName(username, uniqueId)
        val userKey = resolveUserKey(username, uniqueId)
        if (userKey.isBlank()) return
        val resolvedAvatar = resolveKnownAvatar(userKey, avatarUrl)

        maybeUpdateHostAvatarFromUser(userKey, resolvedAvatar)
        val coins = coinValue.coerceAtLeast(1)
        val powerGain = (coins * 30f).coerceAtLeast(50f)
        var appliedTeam = TugTeam.RED
        var didPull = false

        _state.update { current ->
            val existingIdx = current.participants.indexOfFirst { it.userKey == userKey }
            val existing = if (existingIdx >= 0) current.participants[existingIdx] else null
            val targetTeam = forcedTeam ?: existing?.team ?: pickBalancedTeam(current.participants)
            appliedTeam = targetTeam
            val isRunning = current.status == TugStatus.RUNNING
            didPull = isRunning

            val appliedPower = if (isRunning) powerGain else 0f
            val nextPlayer = if (existing != null) {
                existing.copy(
                    username = if (existing.isHost) existing.username else cleanName,
                    avatarUrl = resolvedAvatar.ifBlank { existing.avatarUrl },
                    team = targetTeam,
                    totalPullPower = existing.totalPullPower + appliedPower,
                    lastPullTimeMs = if (isRunning) now else existing.lastPullTimeMs,
                    lastActiveTimeMs = now,
                    recentGiftFlashMs = now,
                    recentDustTriggerMs = now
                )
            } else {
                TugPlayer(
                    userKey = userKey,
                    username = cleanName,
                    uniqueId = uniqueId,
                    avatarUrl = resolvedAvatar,
                    team = targetTeam,
                    totalPullPower = appliedPower,
                    lastPullTimeMs = if (isRunning) now else 0L,
                    lastActiveTimeMs = now,
                    isHost = userKey == HOST_USER_KEY,
                    recentGiftFlashMs = now,
                    recentDustTriggerMs = now
                )
            }

            val updatedList = current.participants.toMutableList()
            if (existingIdx >= 0) {
                updatedList[existingIdx] = nextPlayer
            } else {
                updatedList.add(nextPlayer)
            }

            if (!isRunning) {
                return@update recalculateBuckets(current.copy(participants = updatedList))
            }

            val dir = if (targetTeam == TugTeam.RED) -1f else 1f
            val impulse = (0.34f + ln(coins.toFloat() + 1f) * 0.19f).coerceAtMost(0.95f)
            val redGain = if (targetTeam == TugTeam.RED) appliedPower else 0f
            val blueGain = if (targetTeam == TugTeam.BLUE) appliedPower else 0f
            val popup = TugPowerPopup(
                id = popupSeq++,
                senderName = cleanName,
                team = targetTeam,
                amountText = "+${appliedPower.toInt().coerceAtLeast(50)} PWR",
                isGift = true,
                createdAtMs = now
            )
            val nextPopups = (current.activePowerPopups.filter { now - it.createdAtMs < POPUP_LIFETIME_MS } + popup)
                .takeLast(MAX_ACTIVE_POPUPS)

            recalculateBuckets(
                current.copy(
                    participants = updatedList,
                    ropeVelocity = (current.ropeVelocity + dir * impulse).coerceIn(-1.65f, 1.65f),
                    redPowerScore = current.redPowerScore + redGain,
                    bluePowerScore = current.bluePowerScore + blueGain,
                    activePowerPopups = nextPopups,
                    screenShakeTriggerMs = now,
                    giftFlashTriggerMs = now,
                    giftFlashTeam = targetTeam,
                    lastPullTeam = targetTeam,
                    lastPullBurstMs = now
                )
            )
        }

        if (didPull) {
            _soundEvents.tryEmit(TugSoundEvent.GiftPowerBurst)
            emitCommentary(
                TugCommentaryEvent.GiftBurst(
                    senderName = cleanName,
                    team = appliedTeam,
                    giftName = giftName.ifBlank { "Gift" }
                )
            )
        }
    }

    // --- Simulasi Tes Cepat ---
    fun simulatePull(team: TugTeam) {
        if (_state.value.status == TugStatus.LOBBY) {
            startMatch()
        }
        val idx = simUserIndex++
        val simName = if (team == TugTeam.RED) "Merah_$idx" else "Biru_$idx"
        val cmd = if (team == TugTeam.RED) "1" else "2"
        onChat(username = simName, avatarUrl = "", uniqueId = simName.lowercase(Locale.ROOT), comment = cmd)
    }

    fun simulateGiftBurst(team: TugTeam) {
        if (_state.value.status == TugStatus.LOBBY) {
            startMatch()
        }
        val idx = simUserIndex++
        val simName = if (team == TugTeam.RED) "SultanMerah$idx" else "SultanBiru$idx"
        onGift(
            username = simName,
            avatarUrl = "",
            giftName = "Donat",
            uniqueId = simName.lowercase(Locale.ROOT),
            coinValue = 30,
            forcedTeam = team
        )
    }

    fun simulateJoinCrowd() {
        val sampleNames = listOf("andi_id", "sari.live", "budi_pro", "citra.tok", "reza_99", "nadia_kw")
        sampleNames.forEach { name ->
            onJoin(username = name, avatarUrl = "", uniqueId = name)
        }
        showNotice("6 penonton simulasi masuk ke kedua tim!")
    }

    private fun startPhysicsLoop() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (true) {
                delay(TICK_INTERVAL_MS)
                val current = _state.value
                if (current.status != TugStatus.RUNNING) break

                val now = System.currentTimeMillis()
                val dt = TICK_INTERVAL_MS / 1000f
                matchTimerAccMs += TICK_INTERVAL_MS
                val decrementSecond = if (matchTimerAccMs >= 1000L) {
                    matchTimerAccMs -= 1000L
                    1
                } else {
                    0
                }

                var detectedWinner: TugTeam? = null
                var nextRemaining = (current.remainingSeconds - decrementSecond).coerceAtLeast(0)

                val nextVel = current.ropeVelocity * 0.86f
                val nextPos = (current.ropePosition + current.ropeVelocity * dt).coerceIn(-1f, 1f)

                if (nextPos <= -0.992f) {
                    detectedWinner = TugTeam.RED
                } else if (nextPos >= 0.992f) {
                    detectedWinner = TugTeam.BLUE
                } else if (nextRemaining <= 0) {
                    detectedWinner = when {
                        nextPos < -0.01f -> TugTeam.RED
                        nextPos > 0.01f -> TugTeam.BLUE
                        current.redPowerScore >= current.bluePowerScore -> TugTeam.RED
                        else -> TugTeam.BLUE
                    }
                }

                val filteredPopups = current.activePowerPopups.filter {
                    now - it.createdAtMs < POPUP_LIFETIME_MS
                }

                if (detectedWinner != null) {
                    finishMatchLocked(
                        winner = detectedWinner,
                        finalPos = when {
                            detectedWinner == TugTeam.RED && nextPos > -0.2f -> -1f
                            detectedWinner == TugTeam.BLUE && nextPos < 0.2f -> 1f
                            else -> nextPos
                        }
                    )
                    break
                }

                if (filteredPopups.size != current.activePowerPopups.size ||
                    abs(nextPos - current.ropePosition) > 0.0002f ||
                    abs(nextVel - current.ropeVelocity) > 0.0002f ||
                    decrementSecond > 0
                ) {
                    _state.update { latest ->
                        if (latest.status != TugStatus.RUNNING) return@update latest
                        latest.copy(
                            ropePosition = nextPos,
                            ropeVelocity = if (abs(nextVel) < 0.001f) 0f else nextVel,
                            remainingSeconds = nextRemaining,
                            activePowerPopups = filteredPopups
                        )
                    }
                }

                // Evaluasi komentar & efek ketegangan (cooldown >= 1.5s)
                val absPos = abs(nextPos)
                val leadingTeam = if (nextPos <= 0f) TugTeam.RED else TugTeam.BLUE
                if (absPos >= 0.75f) {
                    if (lastNearBoundaryAnnouncedTeam != leadingTeam) {
                        lastNearBoundaryAnnouncedTeam = leadingTeam
                        emitCommentary(TugCommentaryEvent.NearBoundary(leadingTeam))
                    }
                    if (now - lastNearTensionSoundMs >= NEAR_TENSION_SOUND_COOLDOWN_MS) {
                        lastNearTensionSoundMs = now
                        _soundEvents.tryEmit(TugSoundEvent.NearBoundaryTension)
                    }
                } else {
                    if (absPos < 0.58f) {
                        lastNearBoundaryAnnouncedTeam = null
                    }
                    if (absPos >= 0.40f && lastDominatingAnnouncedTeam != leadingTeam) {
                        lastDominatingAnnouncedTeam = leadingTeam
                        emitCommentary(TugCommentaryEvent.TeamDominating(leadingTeam))
                    } else if (absPos < 0.20f) {
                        lastDominatingAnnouncedTeam = null
                    }
                }
            }
        }
    }

    private fun finishMatchLocked(winner: TugTeam, finalPos: Float) {
        tickJob?.cancel()
        var mvp: TugPlayer? = null
        _state.update { current ->
            val teamPlayers = current.participants.filter { it.team == winner }
            mvp = teamPlayers.maxByOrNull { it.totalPullPower }
                ?: current.participants.maxByOrNull { it.totalPullPower }
            current.copy(
                status = TugStatus.FINISHED,
                ropePosition = finalPos,
                ropeVelocity = 0f,
                winnerTeam = winner,
                mvpPlayer = mvp,
                postWinCountdownSeconds = POST_WIN_COUNTDOWN_SECONDS,
                countdownLabel = null
            )
        }
        _soundEvents.tryEmit(TugSoundEvent.MatchVictory)
        val mvpName = mvp?.username ?: if (winner == TugTeam.RED) "Tim Merah" else "Tim Biru"
        emitCommentary(TugCommentaryEvent.TeamVictory(winner, mvpName), bypassCooldown = true)

        postWinCountdownJob?.cancel()
        postWinCountdownJob = scope.launch {
            for (sec in POST_WIN_COUNTDOWN_SECONDS downTo 1) {
                if (_state.value.status != TugStatus.FINISHED) return@launch
                _state.update { it.copy(postWinCountdownSeconds = sec) }
                delay(1000L)
            }
            if (_state.value.status == TugStatus.FINISHED) {
                startNewRound()
            }
        }
    }

    private fun startInactivityCleanupLoop() {
        inactivityCleanupJob?.cancel()
        inactivityCleanupJob = scope.launch {
            while (true) {
                delay(INACTIVITY_SWEEP_INTERVAL_MS)
                val now = System.currentTimeMillis()
                _state.update { current ->
                    // Di LOBBY: hapus sementara penonton non-HOST yang idle > 60 detik (tanpa blacklist).
                    // Di tengah ronde: jaga daftar aktif dengan pruning penonton idle > 60 detik di tribun (>6 per tim).
                    val kept = if (current.status == TugStatus.LOBBY) {
                        current.participants.filter { p ->
                            p.isHost || (now - p.lastActiveTimeMs <= TUG_INACTIVITY_TIMEOUT_MS)
                        }
                    } else {
                        val activeIds = (current.topRedPullers + current.topBluePullers).map { it.userKey }.toSet()
                        current.participants.filter { p ->
                            p.isHost || p.userKey in activeIds || (now - p.lastActiveTimeMs <= TUG_INACTIVITY_TIMEOUT_MS)
                        }
                    }
                    if (kept.size == current.participants.size) {
                        current
                    } else {
                        recalculateBuckets(current.copy(participants = kept))
                    }
                }
            }
        }
    }

    private fun recalculateBuckets(state: TugOfWarUiState): TugOfWarUiState {
        val redAll = state.participants
            .filter { it.team == TugTeam.RED }
            .sortedWith(
                compareByDescending<TugPlayer> { it.isHost }
                    .thenByDescending { it.totalPullPower }
                    .thenByDescending { it.lastActiveTimeMs }
            )
        val blueAll = state.participants
            .filter { it.team == TugTeam.BLUE }
            .sortedWith(
                compareByDescending<TugPlayer> { it.isHost }
                    .thenByDescending { it.totalPullPower }
                    .thenByDescending { it.lastActiveTimeMs }
            )

        val topRed = redAll.take(TUG_MAX_MAIN_PULLERS_PER_TEAM)
        val topBlue = blueAll.take(TUG_MAX_MAIN_PULLERS_PER_TEAM)

        val now = System.currentTimeMillis()
        val tribunePool = (redAll.drop(TUG_MAX_MAIN_PULLERS_PER_TEAM) + blueAll.drop(TUG_MAX_MAIN_PULLERS_PER_TEAM))
            .filter { now - it.lastActiveTimeMs <= TUG_INACTIVITY_TIMEOUT_MS }
            .sortedByDescending { it.lastActiveTimeMs }
            .take(TUG_MAX_TRIBUNE_SPECTATORS)

        return state.copy(
            redTeamCount = redAll.size,
            blueTeamCount = blueAll.size,
            topRedPullers = topRed,
            topBluePullers = topBlue,
            tribuneSpectators = tribunePool
        )
    }

    private fun pickBalancedTeam(participants: List<TugPlayer>): TugTeam {
        val redCount = participants.count { it.team == TugTeam.RED }
        val blueCount = participants.count { it.team == TugTeam.BLUE }
        return if (redCount <= blueCount) TugTeam.RED else TugTeam.BLUE
    }

    private fun parseTeamSelection(normalizedComment: String): TugTeam? {
        return when {
            normalizedComment == "1" ||
                normalizedComment == "merah" ||
                normalizedComment == "tim 1" ||
                normalizedComment == "tim merah" ||
                normalizedComment.startsWith("1 ") ||
                normalizedComment.contains("merah") -> TugTeam.RED
            normalizedComment == "2" ||
                normalizedComment == "biru" ||
                normalizedComment == "tim 2" ||
                normalizedComment == "tim biru" ||
                normalizedComment.startsWith("2 ") ||
                normalizedComment.contains("biru") -> TugTeam.BLUE
            else -> null
        }
    }

    private fun isSupportComment(normalizedComment: String): Boolean {
        return normalizedComment.contains("gas") ||
            normalizedComment.contains("tarik") ||
            normalizedComment.contains("semangat") ||
            normalizedComment.contains("ayo") ||
            normalizedComment.contains("menang") ||
            normalizedComment.contains("power") ||
            normalizedComment == "g" ||
            normalizedComment == "up"
    }

    private fun resolveUserKey(username: String, uniqueId: String): String {
        val candidate = uniqueId.trim().removePrefix("@").ifBlank {
            username.trim().removePrefix("@")
        }
        return candidate.lowercase(Locale.ROOT)
    }

    private fun resolveDisplayName(username: String, uniqueId: String): String {
        val cleanUser = username.trim().removePrefix("@")
            .takeIf { it.isNotBlank() && !it.equals("Penonton", ignoreCase = true) }
        val cleanId = uniqueId.trim().removePrefix("@")
            .takeIf { it.isNotBlank() && !it.equals("Penonton", ignoreCase = true) }
        return cleanUser ?: cleanId ?: "Penonton"
    }

    private fun maybeUpdateHostAvatarFromUser(userKey: String, avatarUrl: String) {
        val clean = avatarUrl.trim()
        if (clean.isNotBlank() && userKey == HOST_USER_KEY) {
            updateHostAvatar(clean)
        }
    }

    private fun emitCommentary(event: TugCommentaryEvent, bypassCooldown: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!bypassCooldown && now - lastCommentaryEmitMs < COMMENTARY_COOLDOWN_MS) {
            return
        }
        lastCommentaryEmitMs = now
        _commentaryEvents.tryEmit(event)
    }

    private fun showNotice(message: String) {
        noticeJob?.cancel()
        _state.update { it.copy(noticeBanner = message) }
        noticeJob = scope.launch {
            delay(2600L)
            _state.update { current ->
                if (current.noticeBanner == message) current.copy(noticeBanner = null) else current
            }
        }
    }

    fun clear() {
        tickJob?.cancel()
        countdownJob?.cancel()
        postWinCountdownJob?.cancel()
        noticeJob?.cancel()
        inactivityCleanupJob?.cancel()
    }

    companion object {
        private const val HOST_USER_KEY = "deni.ginanjar"
        private const val HOST_DISPLAY_NAME = "deni.ginanjar"
        private const val TICK_INTERVAL_MS = 33L
        private const val INACTIVITY_SWEEP_INTERVAL_MS = 5_000L
        private const val COMMENTARY_COOLDOWN_MS = 1_650L
        private const val NEAR_TENSION_SOUND_COOLDOWN_MS = 1_500L
        private const val POPUP_LIFETIME_MS = 1_800L
        private const val MAX_ACTIVE_POPUPS = 6
        private const val POST_WIN_COUNTDOWN_SECONDS = 5
    }
}
