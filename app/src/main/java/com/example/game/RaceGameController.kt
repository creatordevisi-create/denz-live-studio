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
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class RaceGameController(
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(RaceGameUiState())
    val state: StateFlow<RaceGameUiState> = _state.asStateFlow()

    private val _soundEvents = MutableSharedFlow<RaceSoundEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val soundEvents: SharedFlow<RaceSoundEvent> = _soundEvents.asSharedFlow()

    private val _commentaryEvents = MutableSharedFlow<RaceCommentaryEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val commentaryEvents: SharedFlow<RaceCommentaryEvent> = _commentaryEvents.asSharedFlow()

    private var tickJob: Job? = null
    private var countdownJob: Job? = null
    private var autoTapJob: Job? = null
    private var roundTransitionJob: Job? = null
    private var noticeJob: Job? = null
    private var boomBannerJob: Job? = null
    private var raceStartElapsedMs: Long = 0L
    private var lastLeaderboardUpdateMs: Long = 0L
    private var lastCommentaryEventMs: Long = 0L
    private var nextFinishOrder: Int = 1
    private var simRunnerIndex: Int = 0
    private var rocketLaunchToggle: Boolean = false
    private var lastLeaderKey: String? = null
    private var lastLeaderIsHost: Boolean = false
    private var hasPlayedFinalStretchCheer: Boolean = false
    private var hasAnnouncedFinalStretchCommentary: Boolean = false

    // Anti-cheat level sesi: ID penonton yang sudah memakai 1x tiket gratis & progres tap Tribun (di-reset HANYA saat Reset Sesi)
    private val usedFreeTicketIds: MutableSet<String> = mutableSetOf()
    private val tribuneProgress: MutableMap<String, Int> = mutableMapOf()
    private val crowdSupportCooldownMs: MutableMap<String, Long> = mutableMapOf()
    private var lastCrowdSupportSoundMs: Long = 0L
    private var lastObstacleCommentaryMs: Long = 0L
    private var lastObstacleNoticeMs: Long = 0L

    @Volatile
    private var hostAvatarUrl: String = ""
    private val knownAvatarsByKey: MutableMap<String, String> = mutableMapOf()
    private var inactivityCleanupJob: Job? = null
    private var pendingOvertakeJob: Job? = null
    private var pendingOvertakeEvent: RaceCommentaryEvent? = null
    private var pendingOvertakeLeaderKey: String? = null
    private var lastOvertakeCommentaryMs: Long = 0L
    private var breakingBannerJob: Job? = null
    private val lastSabotageByKindMs: MutableMap<SabotageEffectKind, Long> = mutableMapOf()
    private val activeRoundLastStateByKey: MutableMap<String, RaceParticipant> = mutableMapOf()
    private var hasAnnouncedSprintAkhir: Boolean = false
    private val winStreakByKey: MutableMap<String, Int> = mutableMapOf()

    init {
        if (_state.value.settings.includeHostRunner) {
            _state.update { current ->
                val withHost = listOf(createHostParticipant(0))
                val snapshot = computeRenderSnapshot(withHost, current.status)
                val leaderboard = if (current.settings.showLeaderboardTicker) {
                    buildLeaderboardSnapshot(withHost, current.status, current.settings.totalLaps)
                } else {
                    current.leaderboardSnapshot
                }
                current.copy(
                    participants = withHost,
                    top10Participants = snapshot.top10,
                    trailingDotSamples = snapshot.trailingDots,
                    trailingRunnerCount = snapshot.trailingCount,
                    leaderboardSnapshot = leaderboard
                )
            }
        }
        startInactivityCleanupLoop()
    }

    private fun isPlaceholderAvatarUrl(url: String): Boolean =
        url.isBlank() || url.contains("dicebear.com", ignoreCase = true)

    private fun rememberKnownAvatar(key: String, cleanName: String, uniqueId: String, avatarUrl: String) {
        val clean = avatarUrl.trim()
        if (clean.isBlank()) return
        val keys = buildSet {
            if (key.isNotBlank()) add(key)
            addAll(resolveIdentityKeys(cleanName, uniqueId))
        }
        for (k in keys) {
            val prev = knownAvatarsByKey[k]
            if (prev.isNullOrBlank() || (!isPlaceholderAvatarUrl(clean) && prev != clean) || isPlaceholderAvatarUrl(prev)) {
                knownAvatarsByKey[k] = clean
            }
        }
    }

    private fun resolveKnownAvatar(
        key: String,
        cleanName: String,
        uniqueId: String,
        incomingAvatar: String
    ): String {
        val cleanIncoming = incomingAvatar.trim()
        if (cleanIncoming.isNotBlank() && !isPlaceholderAvatarUrl(cleanIncoming)) {
            rememberKnownAvatar(key, cleanName, uniqueId, cleanIncoming)
            return cleanIncoming
        }
        if (isHostIdentity(key, cleanName, uniqueId)) {
            val knownHost = hostAvatarUrl.trim()
            if (knownHost.isNotBlank()) return knownHost
        }
        val direct = knownAvatarsByKey[key]
        if (!direct.isNullOrBlank() && !isPlaceholderAvatarUrl(direct)) {
            return direct
        }
        for (id in resolveIdentityKeys(cleanName, uniqueId)) {
            val found = knownAvatarsByKey[id]
            if (!found.isNullOrBlank() && !isPlaceholderAvatarUrl(found)) {
                return found
            }
        }
        if (cleanIncoming.isNotBlank()) {
            rememberKnownAvatar(key, cleanName, uniqueId, cleanIncoming)
            return cleanIncoming
        }
        return direct.orEmpty()
    }

    fun updateHostAvatar(url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        hostAvatarUrl = cleanUrl
        rememberKnownAvatar(RACE_HOST_USER_KEY, RACE_HOST_USERNAME, RACE_HOST_UNIQUE_ID, cleanUrl)
        _state.update { state ->
            var changed = false
            fun upgradeIfHost(p: RaceParticipant): RaceParticipant {
                val isHost = p.isHost || isHostIdentity(p.userKey, p.username, p.uniqueId)
                return if (isHost && p.avatarUrl != cleanUrl) {
                    changed = true
                    p.copy(avatarUrl = cleanUrl)
                } else {
                    p
                }
            }
            val nextParticipants = state.participants.map(::upgradeIfHost)
            val nextQueue = state.waitingQueue.map(::upgradeIfHost)
            val nextResults = state.results.map(::upgradeIfHost)
            val leaderboardNeedsHostUpdate = state.leaderboardSnapshot.any {
                (it.isHost || it.userKey == RACE_HOST_USER_KEY) && it.avatarUrl != cleanUrl
            }
            if (!changed && !leaderboardNeedsHostUpdate) return@update state
            val snapshot = computeRenderSnapshot(nextParticipants, state.status)
            val nextLeaderboard = if (state.settings.showLeaderboardTicker) {
                buildLeaderboardSnapshot(nextParticipants, state.status, state.settings.totalLaps)
            } else {
                state.leaderboardSnapshot.map { entry ->
                    if ((entry.isHost || entry.userKey == RACE_HOST_USER_KEY) && entry.avatarUrl != cleanUrl) {
                        entry.copy(avatarUrl = cleanUrl)
                    } else {
                        entry
                    }
                }
            }
            state.copy(
                participants = nextParticipants,
                waitingQueue = nextQueue,
                results = nextResults,
                top10Participants = snapshot.top10,
                trailingDotSamples = snapshot.trailingDots,
                trailingRunnerCount = snapshot.trailingCount,
                leaderboardSnapshot = nextLeaderboard
            )
        }
    }

    fun setInitialAudioSettings(
        bgmVolume: Float,
        sfxVolume: Float,
        ttsVolume: Float,
        isSoundMuted: Boolean,
        showCommentsPanel: Boolean = true
    ) {
        _state.update { current ->
            current.copy(
                settings = current.settings.copy(
                    bgmVolume = bgmVolume.coerceIn(0f, 1f),
                    sfxVolume = sfxVolume.coerceIn(0f, 1f),
                    ttsVolume = ttsVolume.coerceIn(0f, 1f),
                    isSoundMuted = isSoundMuted,
                    showCommentsPanel = showCommentsPanel
                )
            )
        }
    }

    fun toggleGameVisibility() {
        _state.update { current ->
            current.copy(isGameModeVisible = !current.isGameModeVisible)
        }
    }

    fun setGameVisible(visible: Boolean) {
        _state.update { current ->
            if (current.isGameModeVisible == visible) current else current.copy(isGameModeVisible = visible)
        }
    }

    fun openSettings() {
        _state.update { it.copy(isSettingsSheetOpen = true) }
    }

    fun closeSettings() {
        _state.update { it.copy(isSettingsSheetOpen = false) }
    }

    fun toggleLeaderboardTicker() {
        var isNowShown = true
        _state.update { current ->
            isNowShown = !current.settings.showLeaderboardTicker
            val updatedSettings = current.settings.copy(showLeaderboardTicker = isNowShown)
            val snapshot = if (isNowShown && current.participants.isNotEmpty()) {
                buildLeaderboardSnapshot(current.participants, current.status)
            } else {
                current.leaderboardSnapshot
            }
            current.copy(
                settings = updatedSettings,
                leaderboardSnapshot = snapshot
            )
        }
        showNotice(
            if (isNowShown) "Klasemen Live ditampilkan" else "Klasemen Live disembunyikan"
        )
    }

    fun toggleCommentsPanel(): Boolean {
        var isNowShown = true
        _state.update { current ->
            isNowShown = !current.settings.showCommentsPanel
            current.copy(
                settings = current.settings.copy(showCommentsPanel = isNowShown)
            )
        }
        showNotice(
            if (isNowShown) "Panel Komentar ditampilkan" else "Mode Hanya Klasemen aktif"
        )
        return isNowShown
    }

    fun toggleSoundMute() {
        var nowMuted = false
        _state.update { current ->
            nowMuted = !current.settings.isSoundMuted
            current.copy(
                settings = current.settings.copy(isSoundMuted = nowMuted)
            )
        }
        showNotice(if (nowMuted) "Suara game dimatikan (Mute)" else "Suara game aktif")
    }

    fun toggleRegistrationMode() {
        var newMode = RaceRegistrationMode.AUTO_JOIN
        var entryGift = "Love Oren"
        _state.update { current ->
            newMode = if (current.settings.registrationMode == RaceRegistrationMode.AUTO_JOIN) {
                RaceRegistrationMode.STRICT_FOLLOW_GIFT
            } else {
                RaceRegistrationMode.AUTO_JOIN
            }
            entryGift = current.settings.entryGiftName
            current.copy(
                settings = current.settings.copy(registrationMode = newMode)
            )
        }
        showNotice(
            if (newMode == RaceRegistrationMode.AUTO_JOIN) {
                "Mode Pendaftaran: Auto-Join (Masuk/Komen/Tap langsung ikut!)"
            } else {
                "Mode Pendaftaran: Syarat Ketat (Wajib Follow + $entryGift)"
            }
        )
    }

    fun saveSettings(rawSettings: RaceGameSettings) {
        val sanitized = rawSettings.copy(
            entryGiftName = rawSettings.entryGiftName.trim().ifBlank { "Love Oren" },
            boost1GiftName = rawSettings.boost1GiftName.trim().ifBlank { "Mawar" },
            boost1DurationSeconds = rawSettings.boost1DurationSeconds.coerceIn(1, 60),
            boost1SpeedMultiplier = rawSettings.boost1SpeedMultiplier.coerceIn(1.1f, 8.0f),
            boost2GiftName = rawSettings.boost2GiftName.trim().ifBlank { "Rosa" },
            boost2DurationSeconds = rawSettings.boost2DurationSeconds.coerceIn(1, 60),
            boost2SpeedMultiplier = rawSettings.boost2SpeedMultiplier.coerceIn(1.1f, 10.0f),
            rocketGiftName = rawSettings.rocketGiftName.trim().ifBlank { "Donat" },
            rocketStunDurationSeconds = rawSettings.rocketStunDurationSeconds.coerceIn(1, 15),
            rocketKnockbackPercent = rawSettings.rocketKnockbackPercent.coerceIn(5, 30),
            raceDurationMinutes = rawSettings.raceDurationMinutes.coerceIn(1, 30),
            totalLaps = rawSettings.totalLaps.coerceIn(1, 20),
            maxParticipantsPerRound = if (rawSettings.maxParticipantsPerRound <= 0) {
                0
            } else {
                rawSettings.maxParticipantsPerRound.coerceIn(1, 10_000)
            },
            bgmVolume = rawSettings.bgmVolume.coerceIn(0f, 1f),
            sfxVolume = rawSettings.sfxVolume.coerceIn(0f, 1f),
            ttsVolume = rawSettings.ttsVolume.coerceIn(0f, 1f)
        )
        _state.update { current ->
            val updatedRemaining = if (current.status == RaceStatus.LOBBY) {
                sanitized.raceDurationMinutes * 60
            } else {
                current.remainingSeconds
            }
            val updatedParticipants = when {
                !sanitized.includeHostRunner && current.currentRound == 1 -> current.participants.filter { !it.isHost }
                sanitized.includeHostRunner &&
                    current.currentRound == 1 &&
                    current.participants.none { it.isHost } &&
                    (current.status == RaceStatus.LOBBY || current.status == RaceStatus.COUNTDOWN) -> {
                    listOf(createHostParticipant(0)) + current.participants.mapIndexed { idx, p ->
                        p.copy(laneIndex = idx + 1)
                    }
                }
                else -> current.participants
            }
            val updatedQueue = if (!sanitized.includeHostRunner) {
                current.waitingQueue.filter { !it.isHost }
            } else {
                current.waitingQueue
            }
            val snapshot = computeRenderSnapshot(updatedParticipants, current.status)
            val nextLeaderboard = if (sanitized.showLeaderboardTicker) {
                buildLeaderboardSnapshot(updatedParticipants, current.status, sanitized.totalLaps)
            } else {
                current.leaderboardSnapshot
            }
            current.copy(
                settings = sanitized,
                participants = updatedParticipants,
                top10Participants = snapshot.top10,
                trailingDotSamples = snapshot.trailingDots,
                trailingRunnerCount = snapshot.trailingCount,
                waitingQueue = updatedQueue,
                remainingSeconds = updatedRemaining,
                leaderboardSnapshot = nextLeaderboard,
                isSettingsSheetOpen = false
            )
        }
        showNotice("Pengaturan game disimpan!")
    }

    fun startRace() {
        val current = _state.value
        if (current.status == RaceStatus.RUNNING || current.status == RaceStatus.COUNTDOWN) return

        val quota = current.settings.maxParticipantsPerRound
        val usedQueueDirectly = current.participants.isEmpty() && current.waitingQueue.isNotEmpty()
        val baseRunners: List<RaceParticipant>
        val remainingQueue: List<RaceParticipant>
        when {
            current.participants.isNotEmpty() -> {
                baseRunners = current.participants
                remainingQueue = current.waitingQueue
            }
            current.waitingQueue.isNotEmpty() -> {
                if (quota > 0 && current.waitingQueue.size > quota) {
                    baseRunners = current.waitingQueue.take(quota)
                    remainingQueue = current.waitingQueue.drop(quota)
                } else {
                    baseRunners = current.waitingQueue
                    remainingQueue = emptyList()
                }
            }
            current.settings.includeHostRunner -> {
                baseRunners = emptyList()
                remainingQueue = emptyList()
            }
            else -> {
                val emptyMsg = if (current.settings.registrationMode == RaceRegistrationMode.AUTO_JOIN) {
                    "Belum ada peserta! Penonton masuk, komen, atau tap-tap otomatis ikut"
                } else {
                    "Belum ada peserta! Follow + kirim \"${current.settings.entryGiftName}\" untuk ikut"
                }
                showNotice(emptyMsg)
                return
            }
        }

        val runnersToStart = when {
            current.currentRound == 1 && current.settings.includeHostRunner && baseRunners.none { it.isHost } -> {
                listOf(createHostParticipant(0)) + baseRunners
            }
            current.currentRound == 1 && !current.settings.includeHostRunner -> {
                baseRunners.filter { !it.isHost }
            }
            else -> baseRunners
        }

        stopRoundTransition()
        stopTickLoop()
        stopCountdown()

        val preparedRunners = runnersToStart.mapIndexed { idx, p ->
            p.copy(
                laneIndex = idx,
                progress = 0f,
                boostRemainingSeconds = 0f,
                boostMultiplier = 1f,
                boostKind = 0,
                crowdBoostRemainingSeconds = 0f,
                shieldRemainingSeconds = 0f,
                stunRemainingSeconds = 0f,
                totalLikes = 0,
                currentSpeed = 0f,
                lastTapTimeMs = 0L,
                tapIntensity = 0f,
                jogCooldownSeconds = 0f,
                runPhase = randomPhaseOffset(),
                finishOrder = null,
                finishTimeMs = null,
                effectPopupText = null,
                effectPopupKind = RunnerEffectPopupKind.NONE,
                effectPopupRemainingSeconds = 0f
            )
        }

        val totalSeconds = current.settings.raceDurationMinutes * 60
        nextFinishOrder = 1
        crowdSupportCooldownMs.clear()
        lastObstacleCommentaryMs = 0L
        lastObstacleNoticeMs = 0L
        lastLeaderKey = preparedRunners.firstOrNull()?.userKey
        lastLeaderIsHost = preparedRunners.firstOrNull()?.isHost == true
        hasPlayedFinalStretchCheer = false
        hasAnnouncedFinalStretchCommentary = false
        hasAnnouncedSprintAkhir = false
        lastCommentaryEventMs = 0L
        lastLeaderboardUpdateMs = System.currentTimeMillis()
        val generatedObstacles = generateTrackObstacles(preparedRunners)
        val snapshot = computeRenderSnapshot(preparedRunners, RaceStatus.COUNTDOWN)
        val leaderboard = buildLeaderboardSnapshot(preparedRunners, RaceStatus.COUNTDOWN)

        _state.update { state ->
            state.copy(
                isGameModeVisible = true,
                status = RaceStatus.COUNTDOWN,
                roundPhase = RaceRoundPhase.RACING,
                roundResultBannerTitle = null,
                roundResultBannerSubtitle = null,
                roundResultQualifiers = emptyList(),
                roundResultCountdownSec = 0,
                countdownLabel = "3",
                participants = preparedRunners,
                top10Participants = snapshot.top10,
                trailingDotSamples = snapshot.trailingDots,
                trailingRunnerCount = snapshot.trailingCount,
                leaderboardSnapshot = leaderboard,
                waitingQueue = if (usedQueueDirectly) remainingQueue else state.waitingQueue,
                results = emptyList(),
                activeRockets = emptyList(),
                activeExplosions = emptyList(),
                trackObstacles = generatedObstacles,
                rocketCameraHoldSeconds = 0f,
                rocketBoomBanner = null,
                remainingSeconds = totalSeconds
            )
        }

        countdownJob = scope.launch {
            val steps = listOf("3" to 1000L, "2" to 1000L, "1" to 1000L, "MULAI!" to 850L)
            for ((label, durationMs) in steps) {
                _state.update { it.copy(countdownLabel = label) }
                if (label == "MULAI!") {
                    _soundEvents.tryEmit(RaceSoundEvent.CountdownGo)
                } else {
                    _soundEvents.tryEmit(RaceSoundEvent.CountdownBeep)
                }
                delay(durationMs)
            }
            if (_state.value.status != RaceStatus.COUNTDOWN) return@launch
            raceStartElapsedMs = System.currentTimeMillis()
            _state.update { state ->
                val startedRunners = state.participants.map { runner ->
                    runner.copy(
                        currentSpeed = BASE_RUN_SPEED_PER_SEC,
                        tapIntensity = BASE_STRIDE_INTENSITY,
                        jogCooldownSeconds = 0.5f,
                        runPhase = if (runner.runPhase > 0.001f) runner.runPhase else randomPhaseOffset()
                    )
                }
                val startedSnapshot = computeRenderSnapshot(startedRunners, RaceStatus.RUNNING)
                state.copy(
                    status = RaceStatus.RUNNING,
                    roundPhase = RaceRoundPhase.RACING,
                    countdownLabel = null,
                    participants = startedRunners,
                    top10Participants = startedSnapshot.top10,
                    trailingDotSamples = startedSnapshot.trailingDots,
                    trailingRunnerCount = startedSnapshot.trailingCount,
                    remainingSeconds = state.settings.raceDurationMinutes * 60
                )
            }
            val activeRound = _state.value.currentRound.coerceIn(1, 3)
            val startNotice = when (activeRound) {
                2 -> "🔥 RONDE 2 SEMIFINAL (${RACE_TRACK_METERS}m) DIMULAI! Rebut 5 Besar menuju Final!"
                3 -> "🏆 RONDE 3 FINAL PENENTUAN (${RACE_TRACK_METERS}m) DIMULAI! Rebut Juara 1!"
                else -> "🏁 RONDE 1 PENYISIHAN (${RACE_TRACK_METERS}m) DIMULAI! Top 10 lolos ke Semifinal!"
            }
            showNotice(startNotice)
            emitCommentary(RaceCommentaryEvent.RaceStart(round = activeRound))
            startTickLoop()
            if (_state.value.isAutoTapTestEnabled) {
                startAutoTapLoop()
            }
        }
    }

    fun resetRace() {
        stopRoundTransition()
        stopAutoTapLoop()
        stopCountdown()
        stopTickLoop()
        val nowMs = System.currentTimeMillis()
        _state.update { current ->
            val combinedPool = LinkedHashMap<String, RaceParticipant>()
            if (current.settings.includeHostRunner) {
                val existingHost = current.participants.firstOrNull { it.isHost }
                combinedPool["host"] = existingHost ?: createHostParticipant(0)
            }
            for (p in current.participants) {
                if (!p.isHost) {
                    combinedPool.putIfAbsent(p.userKey, p)
                }
            }
            for (q in current.waitingQueue) {
                if (!q.isHost) {
                    combinedPool.putIfAbsent(q.userKey, q)
                }
            }
            for (spec in current.tribuneSpectators) {
                if (!spec.isHost) {
                    combinedPool.putIfAbsent(spec.userKey, spec)
                }
            }

            val resetParticipants = combinedPool.values.mapIndexed { idx, p ->
                p.copy(
                    laneIndex = idx,
                    progress = 0f,
                    boostRemainingSeconds = 0f,
                    boostMultiplier = 1f,
                    boostKind = 0,
                    crowdBoostRemainingSeconds = 0f,
                    shieldRemainingSeconds = 0f,
                    stunRemainingSeconds = 0f,
                    slowRemainingSeconds = 0f,
                    slowMultiplier = 1f,
                    activeDebuffKind = null,
                    isEliminated = false,
                    totalLikes = 0,
                    currentSpeed = 0f,
                    lastTapTimeMs = 0L,
                    tapIntensity = 0f,
                    jogCooldownSeconds = 0f,
                    runPhase = randomPhaseOffset(),
                    tribuneTapCount = 0,
                    finishOrder = null,
                    finishTimeMs = null,
                    effectPopupText = null,
                    effectPopupKind = RunnerEffectPopupKind.NONE,
                    effectPopupRemainingSeconds = 0f,
                    lastActiveTimeMs = nowMs
                )
            }
            val snapshot = computeRenderSnapshot(resetParticipants, RaceStatus.LOBBY)
            val leaderboard = if (current.settings.showLeaderboardTicker && resetParticipants.isNotEmpty()) {
                buildLeaderboardSnapshot(resetParticipants, RaceStatus.LOBBY, current.settings.totalLaps)
            } else {
                emptyList()
            }
            current.copy(
                status = RaceStatus.LOBBY,
                currentRound = 1,
                roundPhase = RaceRoundPhase.RACING,
                roundResultBannerTitle = null,
                roundResultBannerSubtitle = null,
                roundResultQualifiers = emptyList(),
                roundResultCountdownSec = 0,
                countdownLabel = null,
                isAutoTapTestEnabled = false,
                participants = resetParticipants,
                top10Participants = snapshot.top10,
                trailingDotSamples = snapshot.trailingDots,
                trailingRunnerCount = snapshot.trailingCount,
                leaderboardSnapshot = leaderboard,
                waitingQueue = emptyList(),
                tribuneSpectators = emptyList(),
                results = emptyList(),
                activeRockets = emptyList(),
                activeExplosions = emptyList(),
                activeSabotages = emptyList(),
                trackObstacles = emptyList(),
                rocketCameraHoldSeconds = 0f,
                rocketBoomBanner = null,
                breakingBannerText = null,
                isSprintModeActive = false,
                remainingSeconds = current.settings.raceDurationMinutes * 60
            )
        }
        tribuneProgress.clear()
        crowdSupportCooldownMs.clear()
        lastSabotageByKindMs.clear()
        activeRoundLastStateByKey.clear()
        hasAnnouncedSprintAkhir = false
        lastObstacleCommentaryMs = 0L
        lastObstacleNoticeMs = 0L
        lastLeaderKey = null
        lastLeaderIsHost = false
        boomBannerJob?.cancel()
        breakingBannerJob?.cancel()
        showNotice("Lintasan di-reset ke Ronde 1 (0m)! Semua peserta tetap siap di garis start.")
    }

    fun startNewRound() {
        stopRoundTransition()
        stopAutoTapLoop()
        stopCountdown()
        stopTickLoop()
        val current = _state.value

        // Jika masih berada di layar jeda antar-ronde (R1->R2 atau R2->R3), langsung lanjutkan ke ronde berikutnya
        if (current.roundPhase == RaceRoundPhase.ROUND_RESULT &&
            current.roundResultQualifiers.isNotEmpty() &&
            current.currentRound in 1..2
        ) {
            advanceToNextKnockoutRound(
                nextRound = current.currentRound + 1,
                qualifiers = current.roundResultQualifiers
            )
            return
        }

        // Setelah Ronde 3 (Final Podium) selesai, reset turnamen kembali ke Ronde 1 agar semua penonton di tribun & antrean bisa ikut lagi
        val quota = current.settings.maxParticipantsPerRound
        val nowMs = System.currentTimeMillis()
        val hostRunnerList = if (current.settings.includeHostRunner) {
            listOf(createHostParticipant(0))
        } else {
            emptyList()
        }

        val combinedPool = LinkedHashMap<String, RaceParticipant>()
        for (q in current.waitingQueue) {
            if (!q.isHost) {
                combinedPool.putIfAbsent(q.userKey, q)
            }
        }
        for (spec in current.tribuneSpectators) {
            if (!spec.isHost) {
                combinedPool.putIfAbsent(spec.userKey, spec)
            }
        }
        val poolList = combinedPool.values.toList()
        val toPromote = if (quota > 0 && poolList.size > quota) {
            poolList.take(quota)
        } else {
            poolList
        }
        val remainingQueue = if (quota > 0 && poolList.size > quota) {
            poolList.drop(quota)
        } else {
            emptyList()
        }

        val combinedRunners = hostRunnerList + toPromote
        val promoted = combinedRunners.mapIndexed { idx, p ->
            p.copy(
                laneIndex = idx,
                progress = 0f,
                boostRemainingSeconds = 0f,
                boostMultiplier = 1f,
                boostKind = 0,
                crowdBoostRemainingSeconds = 0f,
                shieldRemainingSeconds = 0f,
                stunRemainingSeconds = 0f,
                slowRemainingSeconds = 0f,
                slowMultiplier = 1f,
                activeDebuffKind = null,
                isEliminated = false,
                totalLikes = 0,
                currentSpeed = 0f,
                lastTapTimeMs = 0L,
                tapIntensity = 0f,
                jogCooldownSeconds = 0f,
                runPhase = randomPhaseOffset(),
                tribuneTapCount = 0,
                finishOrder = null,
                finishTimeMs = null,
                effectPopupText = null,
                effectPopupKind = RunnerEffectPopupKind.NONE,
                effectPopupRemainingSeconds = 0f,
                lastActiveTimeMs = nowMs
            )
        }
        usedFreeTicketIds.clear()
        tribuneProgress.clear()
        crowdSupportCooldownMs.clear()
        lastSabotageByKindMs.clear()
        activeRoundLastStateByKey.clear()
        val snapshot = computeRenderSnapshot(promoted, RaceStatus.LOBBY)
        val leaderboard = buildLeaderboardSnapshot(promoted, RaceStatus.LOBBY)
        val nextTournament = current.roundNumber + 1
        lastLeaderboardUpdateMs = System.currentTimeMillis()
        _state.update { state ->
            state.copy(
                status = RaceStatus.LOBBY,
                countdownLabel = null,
                roundNumber = nextTournament,
                currentRound = 1,
                roundPhase = RaceRoundPhase.RACING,
                roundResultBannerTitle = null,
                roundResultBannerSubtitle = null,
                roundResultQualifiers = emptyList(),
                roundResultCountdownSec = 0,
                participants = promoted,
                top10Participants = snapshot.top10,
                trailingDotSamples = snapshot.trailingDots,
                trailingRunnerCount = snapshot.trailingCount,
                leaderboardSnapshot = leaderboard,
                waitingQueue = remainingQueue,
                tribuneSpectators = emptyList(),
                everJoinedUsers = emptySet(),
                results = emptyList(),
                activeRockets = emptyList(),
                activeExplosions = emptyList(),
                trackObstacles = emptyList(),
                rocketCameraHoldSeconds = 0f,
                rocketBoomBanner = null,
                remainingSeconds = state.settings.raceDurationMinutes * 60
            )
        }
        boomBannerJob?.cancel()
        val msg = when {
            toPromote.isNotEmpty() && remainingQueue.isNotEmpty() ->
                "Turnamen #$nextTournament • Ronde 1 siap! ${promoted.size} di lintasan, ${remainingQueue.size} di antrean"
            toPromote.isNotEmpty() ->
                "Turnamen #$nextTournament • Ronde 1 siap! ${promoted.size} peserta (termasuk dari Tribun) masuk lintasan!"
            else -> {
                if (current.settings.registrationMode == RaceRegistrationMode.AUTO_JOIN) {
                    "Turnamen #$nextTournament • Ronde 1 Penyisihan siap! Masuk/komen/tap langsung ikut!"
                } else {
                    "Turnamen #$nextTournament • Ronde 1 siap! Follow + kirim \"${current.settings.entryGiftName}\""
                }
            }
        }
        showNotice(msg)
    }

    private fun advanceToNextKnockoutRound(
        nextRound: Int,
        qualifiers: List<RaceParticipant>
    ) {
        stopRoundTransition()
        stopAutoTapLoop()
        stopCountdown()
        stopTickLoop()
        val safeNextRound = nextRound.coerceIn(2, 3)
        val resetQualifiers = qualifiers.mapIndexed { idx, runner ->
            runner.copy(
                laneIndex = idx,
                progress = 0f,
                boostRemainingSeconds = 0f,
                boostMultiplier = 1f,
                boostKind = 0,
                crowdBoostRemainingSeconds = 0f,
                shieldRemainingSeconds = 0f,
                stunRemainingSeconds = 0f,
                slowRemainingSeconds = 0f,
                slowMultiplier = 1f,
                activeDebuffKind = null,
                isEliminated = false,
                totalLikes = 0,
                currentSpeed = 0f,
                lastTapTimeMs = 0L,
                tapIntensity = 0f,
                jogCooldownSeconds = 0f,
                runPhase = randomPhaseOffset(),
                tribuneTapCount = 0,
                finishOrder = null,
                finishTimeMs = null,
                effectPopupText = null,
                effectPopupKind = RunnerEffectPopupKind.NONE,
                effectPopupRemainingSeconds = 0f
            )
        }
        crowdSupportCooldownMs.clear()
        lastSabotageByKindMs.clear()
        activeRoundLastStateByKey.clear()
        val snapshot = computeRenderSnapshot(resetQualifiers, RaceStatus.LOBBY)
        val leaderboard = buildLeaderboardSnapshot(resetQualifiers, RaceStatus.LOBBY)
        lastLeaderboardUpdateMs = System.currentTimeMillis()
        _state.update { state ->
            state.copy(
                status = RaceStatus.LOBBY,
                currentRound = safeNextRound,
                roundPhase = RaceRoundPhase.RACING,
                roundResultBannerTitle = null,
                roundResultBannerSubtitle = null,
                roundResultQualifiers = emptyList(),
                roundResultCountdownSec = 0,
                countdownLabel = null,
                participants = resetQualifiers,
                top10Participants = snapshot.top10,
                trailingDotSamples = snapshot.trailingDots,
                trailingRunnerCount = snapshot.trailingCount,
                leaderboardSnapshot = leaderboard,
                results = emptyList(),
                activeRockets = emptyList(),
                activeExplosions = emptyList(),
                trackObstacles = emptyList(),
                rocketCameraHoldSeconds = 0f,
                rocketBoomBanner = null,
                remainingSeconds = state.settings.raceDurationMinutes * 60
            )
        }
        boomBannerJob?.cancel()
        if (resetQualifiers.isNotEmpty()) {
            startRace()
        }
    }

    private fun resolveUserKey(cleanName: String, uniqueId: String): String {
        val raw = uniqueId.trim().ifBlank { cleanName }
        return normalizeRaceUserKey(raw)
    }

    private fun resolveIdentityKeys(cleanName: String, uniqueId: String): Set<String> = buildSet {
        val key = resolveUserKey(cleanName, uniqueId)
        if (key.isNotBlank()) add(key)
        val normUid = normalizeRaceUserKey(uniqueId)
        if (normUid.isNotBlank()) add(normUid)
        val normName = normalizeRaceUserKey(cleanName)
        if (normName.isNotBlank()) add(normName)
    }

    private fun createHostParticipant(laneIndex: Int): RaceParticipant = RaceParticipant(
        userKey = RACE_HOST_USER_KEY,
        username = RACE_HOST_USERNAME,
        uniqueId = RACE_HOST_UNIQUE_ID,
        avatarUrl = hostAvatarUrl,
        laneIndex = laneIndex,
        colorHex = 0xFFFF1744L,
        runPhase = randomPhaseOffset(),
        isHost = true,
        lastActiveTimeMs = System.currentTimeMillis()
    )

    private fun isHostIdentity(key: String, cleanName: String, uniqueId: String): Boolean {
        val hostNorm = normalizeRaceUserKey(RACE_HOST_UNIQUE_ID)
        return key == RACE_HOST_USER_KEY ||
            key == hostNorm ||
            normalizeRaceUserKey(uniqueId) == hostNorm ||
            normalizeRaceUserKey(cleanName) == hostNorm
    }

    private fun hasUsedFreeTicket(key: String, cleanName: String, uniqueId: String): Boolean {
        if (isHostIdentity(key, cleanName, uniqueId)) return false
        val ids = resolveIdentityKeys(cleanName, uniqueId)
        if (ids.any { usedFreeTicketIds.contains(it) }) return true
        val stateEver = _state.value.everJoinedUsers
        return ids.any { stateEver.contains(it) } || stateEver.contains(key)
    }

    private fun markFreeTicketUsed(cleanName: String, uniqueId: String) {
        if (isHostIdentity(resolveUserKey(cleanName, uniqueId), cleanName, uniqueId)) return
        usedFreeTicketIds.addAll(resolveIdentityKeys(cleanName, uniqueId))
    }

    private fun readTribuneProgress(cleanName: String, uniqueId: String, userKey: String): Int {
        val direct = tribuneProgress[userKey]
        if (direct != null) return direct
        for (id in resolveIdentityKeys(cleanName, uniqueId)) {
            val saved = tribuneProgress[id]
            if (saved != null) return saved
        }
        return 0
    }

    private fun writeTribuneProgress(cleanName: String, uniqueId: String, userKey: String, taps: Int) {
        val clamped = taps.coerceIn(0, TRIBUNE_REENTRY_TAP_TARGET)
        tribuneProgress[userKey] = clamped
        for (id in resolveIdentityKeys(cleanName, uniqueId)) {
            tribuneProgress[id] = clamped
        }
    }

    fun isUserInTribune(username: String, uniqueId: String = ""): Boolean {
        val cleanName = username.trim().ifBlank { "Penonton" }
        val key = resolveUserKey(cleanName, uniqueId)
        return _state.value.tribuneSpectators.any {
            matchesRunnerIdentity(it, key, cleanName, uniqueId)
        }
    }

    private fun matchesRunnerIdentity(
        runner: RaceParticipant,
        key: String,
        cleanName: String,
        uniqueId: String
    ): Boolean {
        if (runner.userKey == key) return true
        val normUid = normalizeRaceUserKey(uniqueId)
        if (normUid.isNotBlank() &&
            (runner.userKey == normUid || normalizeRaceUserKey(runner.uniqueId) == normUid)
        ) {
            return true
        }
        val normName = normalizeRaceUserKey(cleanName)
        if (normName.isNotBlank() &&
            (runner.userKey == normName || normalizeRaceUserKey(runner.username) == normName)
        ) {
            return true
        }
        return false
    }

    fun onJoin(username: String, avatarUrl: String = "", uniqueId: String = "") {
        val current = _state.value
        val cleanName = username.trim().ifBlank { "Penonton" }
        val key = resolveUserKey(cleanName, uniqueId)
        val resolvedAvatar = resolveKnownAvatar(key, cleanName, uniqueId, avatarUrl)
        val nowMs = System.currentTimeMillis()
        if (isHostIdentity(key, cleanName, uniqueId) && resolvedAvatar.isNotBlank()) {
            updateHostAvatar(resolvedAvatar)
        }
        val existingInTribune = current.tribuneSpectators.firstOrNull {
            matchesRunnerIdentity(it, key, cleanName, uniqueId)
        }
        if (existingInTribune != null) {
            refreshParticipantIdentityIfBetter(key, cleanName, uniqueId, resolvedAvatar, touchActivityMs = nowMs)
            if (current.currentRound > 1) {
                showNotice("👋 @$cleanName di Tribun (Ronde ${current.currentRound}) • Ketik 1,2,3 atau kirim Gift untuk Boost pelari!")
            } else {
                val savedTaps = maxOf(
                    existingInTribune.tribuneTapCount,
                    readTribuneProgress(cleanName, uniqueId, existingInTribune.userKey)
                )
                showNotice("👋 Selamat datang kembali di Tribun, @$cleanName! ($savedTaps/$TRIBUNE_REENTRY_TAP_TARGET tap • Mawar untuk masuk lagi)")
            }
            return
        }
        val inRaceOrQueue = current.participants.any { matchesRunnerIdentity(it, key, cleanName, uniqueId) } ||
            current.waitingQueue.any { matchesRunnerIdentity(it, key, cleanName, uniqueId) }
        val allowJoin = current.settings.registrationMode == RaceRegistrationMode.AUTO_JOIN ||
            current.everJoinedUsers.any { it == key || it == normalizeRaceUserKey(cleanName) }
        if (!inRaceOrQueue && !allowJoin) {
            refreshParticipantIdentityIfBetter(key, cleanName, uniqueId, resolvedAvatar, touchActivityMs = nowMs)
            return
        }
        registerParticipantIfAbsent(
            key = key,
            cleanName = cleanName,
            uniqueId = uniqueId,
            avatarUrl = resolvedAvatar,
            noticeOnJoin = "@$cleanName masuk & otomatis ikut balap!",
            allowRespawnInActiveRound = true
        )
    }

    fun onChat(
        username: String,
        avatarUrl: String = "",
        uniqueId: String = "",
        comment: String = ""
    ) {
        val current = _state.value
        val cleanName = username.trim().ifBlank { "Penonton" }
        val key = resolveUserKey(cleanName, uniqueId)
        val resolvedAvatar = resolveKnownAvatar(key, cleanName, uniqueId, avatarUrl)
        val nowMs = System.currentTimeMillis()
        if (isHostIdentity(key, cleanName, uniqueId) && resolvedAvatar.isNotBlank()) {
            updateHostAvatar(resolvedAvatar)
        }

        val wasPreviouslyKnown = current.everJoinedUsers.any {
            it == key || it == normalizeRaceUserKey(cleanName)
        }
        if (current.settings.registrationMode == RaceRegistrationMode.AUTO_JOIN || wasPreviouslyKnown) {
            registerParticipantIfAbsent(
                key = key,
                cleanName = cleanName,
                uniqueId = uniqueId,
                avatarUrl = resolvedAvatar,
                noticeOnJoin = "@$cleanName komen & otomatis ikut balap!",
                allowRespawnInActiveRound = true
            )
        } else {
            refreshParticipantIdentityIfBetter(key, cleanName, uniqueId, resolvedAvatar, touchActivityMs = nowMs)
        }

        // 10 Variasi Sabotase Komentar (case-insensitive): bom, petir, pisang, es, angin, lumpur, batu, lem, asap, palu
        val trimmedComment = comment.trim()
        val lowerComment = trimmedComment.lowercase()
        val matchedSabotage = SABOTAGE_KEYWORD_REGEX.find(lowerComment)?.value?.let { kw ->
            when (kw) {
                "bom" -> SabotageEffectKind.BOMB
                "petir" -> SabotageEffectKind.LIGHTNING
                "pisang" -> SabotageEffectKind.BANANA
                "es" -> SabotageEffectKind.ICE
                "angin" -> SabotageEffectKind.WIND
                "lumpur" -> SabotageEffectKind.MUD
                "batu" -> SabotageEffectKind.ROCK
                "lem" -> SabotageEffectKind.GLUE
                "asap" -> SabotageEffectKind.SMOKE
                "palu" -> SabotageEffectKind.HAMMER
                else -> null
            }
        }
        if (matchedSabotage != null && _state.value.status == RaceStatus.RUNNING) {
            handleChatSabotage(
                senderKey = key,
                senderName = cleanName,
                rawComment = trimmedComment,
                kind = matchedSabotage,
                nowMs = nowMs
            )
            return
        }

        // Dukungan Penonton (Crowd Support): angka komentar HANYA mengikuti nomor urut posisi klasemen saat ini (sortedStandings[angka - 1])
        val isExactNumber = trimmedComment.isNotEmpty() && trimmedComment.all { it in '0'..'9' }
        val requestedRank = if (isExactNumber) trimmedComment.toIntOrNull() else null
        if (requestedRank == null || requestedRank < 1) return

        val latest = _state.value
        if (latest.status != RaceStatus.RUNNING || latest.participants.isEmpty()) return

        val lastSupportAt = crowdSupportCooldownMs[key] ?: 0L
        if (nowMs - lastSupportAt < CROWD_SUPPORT_COOLDOWN_MS) return

        var boostedUsername: String? = null
        _state.update { state ->
            if (state.status != RaceStatus.RUNNING || state.participants.isEmpty()) return@update state
            val sortedStandings = state.participants.sortedWith(raceRankingComparator)
            val targetIdx = requestedRank - 1
            if (targetIdx !in sortedStandings.indices) return@update state

            val targetRunner = sortedStandings[targetIdx]
            if (targetRunner.isFinished || targetRunner.isStunned) return@update state

            val participantIdx = state.participants.indexOfFirst { it.userKey == targetRunner.userKey }
            if (participantIdx < 0) return@update state

            val runner = state.participants[participantIdx]
            val sprintMult = if (state.isSprintModeActive) SPRINT_MODE_MULTIPLIER else 1f
            val boostedProgress = if (runner.progress < 0.998f) {
                (runner.progress + CROWD_SUPPORT_INSTANT_STEP * sprintMult).coerceAtMost(0.998f)
            } else {
                runner.progress
            }
            val boostedSpeed = maxOf(
                runner.currentSpeed + CROWD_SUPPORT_SPEED_IMPULSE * sprintMult,
                BOOST_BASE_SPEED_PER_SEC * CROWD_BOOST_MULTIPLIER * sprintMult
            ).coerceAtMost(MAX_TAP_SPEED * 1.45f * sprintMult)

            val updated = state.participants.toMutableList()
            updated[participantIdx] = runner.copy(
                progress = boostedProgress,
                crowdBoostRemainingSeconds = maxOf(
                    runner.crowdBoostRemainingSeconds,
                    CROWD_SUPPORT_DURATION_SEC
                ),
                currentSpeed = boostedSpeed,
                tapIntensity = maxOf(runner.tapIntensity, 1.25f),
                jogCooldownSeconds = maxOf(runner.jogCooldownSeconds, 2.2f)
            )
            boostedUsername = runner.username
            val snapshot = computeRenderSnapshot(updated, state.status)
            state.copy(
                participants = updated,
                top10Participants = snapshot.top10,
                trailingDotSamples = snapshot.trailingDots,
                trailingRunnerCount = snapshot.trailingCount
            )
        }

        val supportedName = boostedUsername
        if (supportedName != null) {
            if (crowdSupportCooldownMs.size > 500) {
                val cutoff = nowMs - CROWD_SUPPORT_COOLDOWN_MS
                crowdSupportCooldownMs.entries.removeAll { it.value < cutoff }
            }
            crowdSupportCooldownMs[key] = nowMs
            if (nowMs - lastCrowdSupportSoundMs >= CROWD_SUPPORT_SOUND_THROTTLE_MS) {
                lastCrowdSupportSoundMs = nowMs
                _soundEvents.tryEmit(RaceSoundEvent.BoostPowerUp)
            }
            showNotice("⚡ @$cleanName dukung #$requestedRank (@${supportedName.removePrefix("@")}) +BOOST!")
        }
    }

    fun onFollow(username: String, avatarUrl: String = "", uniqueId: String = "") {
        val cleanName = username.trim().ifBlank { "Penonton" }
        val key = resolveUserKey(cleanName, uniqueId)
        val nameKey = normalizeRaceUserKey(cleanName)
        var shouldPromptGift = false

        _state.update { current ->
            val updatedFollows = buildSet {
                addAll(current.followedUsers)
                add(key)
                if (nameKey.isNotBlank()) add(nameKey)
            }
            val alreadyJoined = current.participants.any { matchesRunnerIdentity(it, key, cleanName, uniqueId) } ||
                current.waitingQueue.any { matchesRunnerIdentity(it, key, cleanName, uniqueId) }
            shouldPromptGift = !alreadyJoined &&
                current.settings.registrationMode == RaceRegistrationMode.STRICT_FOLLOW_GIFT
            current.copy(followedUsers = updatedFollows)
        }

        if (shouldPromptGift) {
            val entryGift = _state.value.settings.entryGiftName
            showNotice("@$cleanName sudah follow! Kirim \"$entryGift\" untuk ikut lomba")
        }
    }

    fun onLike(
        username: String,
        count: Int,
        avatarUrl: String = "",
        uniqueId: String = ""
    ) {
        val cleanName = username.trim().ifBlank { "Penonton" }
        val key = resolveUserKey(cleanName, uniqueId)
        val resolvedAvatar = resolveKnownAvatar(key, cleanName, uniqueId, avatarUrl)
        val safeCount = count.coerceIn(1, 50)
        val initial = _state.value
        if (isHostIdentity(key, cleanName, uniqueId) && resolvedAvatar.isNotBlank()) {
            updateHostAvatar(resolvedAvatar)
        }

        // Cek apakah akun berada di Tribun: saat Ronde 1 bisa akumulasi 300 tap; saat Ronde 2/3 tetap di Tribun menunggu Ronde 1 baru
        val inTribuneIndex = initial.tribuneSpectators.indexOfFirst {
            matchesRunnerIdentity(it, key, cleanName, uniqueId)
        }
        if (inTribuneIndex >= 0) {
            val existingSpec = initial.tribuneSpectators[inTribuneIndex]
            if (existingSpec.isEliminated || initial.currentRound > 1 || initial.status != RaceStatus.LOBBY) {
                // Peserta yang gugur (isEliminated) atau lomba sedang berjalan: tap tidak bisa masuk ke lintasan!
                refreshParticipantIdentityIfBetter(
                    key,
                    cleanName,
                    uniqueId,
                    resolvedAvatar,
                    touchActivityMs = System.currentTimeMillis()
                )
                return
            }
            var reachedTarget = false
            var milestoneNotice: String? = null
            _state.update { state ->
                val idx = state.tribuneSpectators.indexOfFirst {
                    matchesRunnerIdentity(it, key, cleanName, uniqueId)
                }
                if (idx < 0) return@update state
                val spec = state.tribuneSpectators[idx]
                val oldTaps = maxOf(
                    spec.tribuneTapCount,
                    readTribuneProgress(cleanName, uniqueId, spec.userKey)
                )
                val newTaps = (oldTaps + safeCount).coerceAtMost(TRIBUNE_REENTRY_TAP_TARGET)
                writeTribuneProgress(cleanName, uniqueId, spec.userKey, newTaps)
                if (newTaps >= TRIBUNE_REENTRY_TAP_TARGET) {
                    reachedTarget = true
                    state
                } else {
                    if ((oldTaps / 50) < (newTaps / 50)) {
                        milestoneNotice = "👏 @$cleanName tap di Tribun: $newTaps/$TRIBUNE_REENTRY_TAP_TARGET untuk masuk lagi!"
                    }
                    val updatedSpecs = state.tribuneSpectators.toMutableList()
                    updatedSpecs[idx] = spec.copy(
                        tribuneTapCount = newTaps,
                        avatarUrl = resolvedAvatar.ifBlank { spec.avatarUrl },
                        lastActiveTimeMs = System.currentTimeMillis()
                    )
                    state.copy(tribuneSpectators = updatedSpecs)
                }
            }
            if (reachedTarget) {
                grantTribuneReEntry(key = key, cleanName = cleanName, uniqueId = uniqueId, viaGift = null)
            } else {
                milestoneNotice?.let { showNotice(it) }
            }
            return
        }

        val wasPreviouslyKnown = initial.everJoinedUsers.any {
            it == key || it == normalizeRaceUserKey(cleanName)
        }
        if (initial.settings.registrationMode == RaceRegistrationMode.AUTO_JOIN || wasPreviouslyKnown) {
            registerParticipantIfAbsent(
                key = key,
                cleanName = cleanName,
                uniqueId = uniqueId,
                avatarUrl = resolvedAvatar,
                noticeOnJoin = "🎟️ @$cleanName muncul lagi & ikut balap!",
                allowRespawnInActiveRound = true
            )
        } else {
            refreshParticipantIdentityIfBetter(
                key,
                cleanName,
                uniqueId,
                resolvedAvatar,
                touchActivityMs = System.currentTimeMillis()
            )
        }

        val current = _state.value
        // Selama LOBBY, COUNTDOWN, atau FINISHED, tap-tap tidak menggerakkan karakter
        if (current.status != RaceStatus.RUNNING) return
        val targetIndex = current.participants.indexOfFirst {
            !it.isFinished && matchesRunnerIdentity(it, key, cleanName, uniqueId)
        }
        if (targetIndex < 0) return

        val nowMs = System.currentTimeMillis()
        val nowElapsed = nowMs - raceStartElapsedMs
        val instantStep = safeCount * LIKE_INSTANT_STEP
        val speedImpulse = safeCount * TAP_VELOCITY_IMPULSE

        var shouldFinish = false
        var obstacleSounds = emptyList<RaceSoundEvent>()
        var obstacleCommentaries = emptyList<RaceCommentaryEvent>()
        var obstacleNotice: String? = null
        _state.update { state ->
            val idx = state.participants.indexOfFirst {
                !it.isFinished && matchesRunnerIdentity(it, key, cleanName, uniqueId)
            }
            if (idx < 0) return@update state
            val runner = state.participants[idx]
            val prevMetersMap = mapOf(runner.userKey to runner.progress * RACE_TRACK_METERS)
            val updatedRunner = if (runner.isStunned) {
                runner.copy(totalLikes = runner.totalLikes + safeCount)
            } else {
                val sprintMult = if (state.isSprintModeActive) SPRINT_MODE_MULTIPLIER else 1f
                val effectiveBoost = (if (runner.isBoosted) runner.boostMultiplier else 1f) * sprintMult
                val nextSpeed = (runner.currentSpeed + speedImpulse * effectiveBoost)
                    .coerceAtMost(MAX_TAP_SPEED * effectiveBoost)
                val nextIntensity = (nextSpeed / MAX_TAP_SPEED).coerceIn(0f, 1.8f)
                val nextProgress = (runner.progress + instantStep * effectiveBoost).coerceAtMost(1f)
                if (nextProgress >= 1f && runner.finishOrder == null) {
                    shouldFinish = true
                    runner.copy(
                        progress = 1f,
                        totalLikes = runner.totalLikes + safeCount,
                        currentSpeed = 0f,
                        lastTapTimeMs = nowMs,
                        tapIntensity = 0f,
                        jogCooldownSeconds = 0f,
                        finishOrder = nextFinishOrder++,
                        finishTimeMs = nowElapsed
                    )
                } else {
                    runner.copy(
                        progress = nextProgress,
                        totalLikes = runner.totalLikes + safeCount,
                        currentSpeed = nextSpeed,
                        lastTapTimeMs = nowMs,
                        tapIntensity = nextIntensity,
                        jogCooldownSeconds = JOG_COOLDOWN_SECONDS
                    )
                }
            }
            val updated = state.participants.toMutableList()
            updated[idx] = updatedRunner
            val collision = resolveTrackObstacleCollisions(
                participants = updated,
                prevMetersByKey = prevMetersMap,
                obstacles = state.trackObstacles,
                targetOnlyKey = runner.userKey
            )
            obstacleSounds = collision.sounds
            obstacleCommentaries = collision.commentaries
            obstacleNotice = collision.notice
            val snapshot = computeRenderSnapshot(collision.participants, state.status)
            state.copy(
                participants = collision.participants,
                trackObstacles = collision.obstacles,
                top10Participants = snapshot.top10,
                trailingDotSamples = snapshot.trailingDots,
                trailingRunnerCount = snapshot.trailingCount
            )
        }

        dispatchObstacleFeedback(
            sounds = obstacleSounds,
            commentaries = obstacleCommentaries,
            notice = obstacleNotice,
            nowMs = nowMs
        )

        if (shouldFinish) {
            finishRace()
        }
    }

    fun onTapTrackLeader() {
        val current = _state.value
        if (current.status != RaceStatus.RUNNING) {
            if (current.status == RaceStatus.LOBBY && current.participants.isNotEmpty()) {
                showNotice("Tekan Mulai Lomba dulu untuk mulai berlari!")
            }
            return
        }
        val activeRunners = current.participants.filter { !it.isFinished }
        if (activeRunners.isEmpty()) return
        val leader = current.top10Participants.firstOrNull { !it.isFinished }
            ?: activeRunners.maxByOrNull { it.progress }
            ?: activeRunners.first()
        onLike(
            username = leader.username,
            count = 6,
            avatarUrl = leader.avatarUrl,
            uniqueId = leader.uniqueId
        )
    }

    fun onGift(
        username: String,
        avatarUrl: String,
        giftName: String,
        uniqueId: String = "",
        coinValue: Int = 0
    ) {
        val cleanName = username.trim().ifBlank { "Penonton" }
        val key = resolveUserKey(cleanName, uniqueId)
        val resolvedAvatar = resolveKnownAvatar(key, cleanName, uniqueId, avatarUrl)
        val normalizedGift = giftName.trim().lowercase()
        val settings = _state.value.settings
        val safeCoins = coinValue.coerceAtLeast(0)
        if (isHostIdentity(key, cleanName, uniqueId) && resolvedAvatar.isNotBlank()) {
            updateHostAvatar(resolvedAvatar)
        }

        val isEntryGift = matchesGift(normalizedGift, settings.entryGiftName, listOf("love orange", "love oren"))
        val isBoost1Gift = matchesGift(normalizedGift, settings.boost1GiftName, listOf("rose", "mawar", "aroma cinta"))
        val isBoost2Gift = matchesGift(normalizedGift, settings.boost2GiftName, listOf("rosa", "buket bunga", "boba", "ice cream"))
        val isRocketGift = matchesGift(normalizedGift, settings.rocketGiftName, listOf("donut", "donat", "doughnut", "topi dan kumis"))
        val isKnownSpecialGift = isEntryGift || isBoost1Gift || isBoost2Gift || isRocketGift

        val giftNowMs = System.currentTimeMillis()
        refreshParticipantIdentityIfBetter(
            key,
            cleanName,
            uniqueId,
            resolvedAvatar,
            touchActivityMs = giftNowMs
        )
        if (isEntryGift) {
            handleEntryGift(key, cleanName, uniqueId, resolvedAvatar, settings.entryGiftName)
        } else if (settings.registrationMode == RaceRegistrationMode.AUTO_JOIN ||
            _state.value.everJoinedUsers.any { it == key || it == normalizeRaceUserKey(cleanName) }
        ) {
            registerParticipantIfAbsent(
                key = key,
                cleanName = cleanName,
                uniqueId = uniqueId,
                avatarUrl = resolvedAvatar,
                noticeOnJoin = "🎁 @$cleanName kembali ikut balap!",
                allowRespawnInActiveRound = true
            )
        }

        // Comeback / Revive: peserta yang sudah gugur (isEliminated == true) di Tribun BISA masuk kembali saat lomba berjalan HANYA dengan mengirim GIFT (misal Mawar/Rosa)!
        if (isBoost1Gift || isBoost2Gift || isEntryGift) {
            val currentBeforeRevive = _state.value
            val eliminatedInTribune = currentBeforeRevive.tribuneSpectators.firstOrNull {
                it.isEliminated && matchesRunnerIdentity(it, key, cleanName, uniqueId)
            }
            if (eliminatedInTribune != null && currentBeforeRevive.status == RaceStatus.RUNNING) {
                val reviveLabel = if (isBoost2Gift) settings.boost2GiftName else if (isBoost1Gift) settings.boost1GiftName else settings.entryGiftName
                var revivedName: String? = null
                _state.update { st ->
                    val idx = st.tribuneSpectators.indexOfFirst {
                        it.isEliminated && matchesRunnerIdentity(it, key, cleanName, uniqueId)
                    }
                    if (idx < 0) return@update st
                    val spec = st.tribuneSpectators[idx]
                    val remainingTribune = st.tribuneSpectators.toMutableList().apply { removeAt(idx) }
                    val revivedRunner = spec.copy(
                        avatarUrl = resolvedAvatar.ifBlank { spec.avatarUrl },
                        username = cleanName.ifBlank { spec.username },
                        uniqueId = uniqueId.ifBlank { spec.uniqueId },
                        laneIndex = st.participants.size,
                        progress = 0f,
                        isEliminated = false,
                        stunRemainingSeconds = 0f,
                        slowRemainingSeconds = 0f,
                        slowMultiplier = 1f,
                        activeDebuffKind = null,
                        boostRemainingSeconds = if (isBoost2Gift) settings.boost2DurationSeconds.toFloat() else if (isBoost1Gift) settings.boost1DurationSeconds.toFloat() else 3f,
                        boostMultiplier = if (isBoost2Gift) settings.boost2SpeedMultiplier else settings.boost1SpeedMultiplier,
                        boostKind = if (isBoost2Gift) 2 else 1,
                        finishOrder = null,
                        finishTimeMs = null,
                        lastActiveTimeMs = giftNowMs
                    )
                    activeRoundLastStateByKey[revivedRunner.userKey] = revivedRunner
                    val updatedParticipants = st.participants + revivedRunner
                    val snapshot = computeRenderSnapshot(updatedParticipants, st.status)
                    val nextLeaderboard = if (st.settings.showLeaderboardTicker) {
                        buildLeaderboardSnapshot(updatedParticipants, st.status)
                    } else {
                        st.leaderboardSnapshot
                    }
                    revivedName = revivedRunner.username
                    st.copy(
                        participants = updatedParticipants,
                        top10Participants = snapshot.top10,
                        trailingDotSamples = snapshot.trailingDots,
                        trailingRunnerCount = snapshot.trailingCount,
                        leaderboardSnapshot = nextLeaderboard,
                        tribuneSpectators = remainingTribune
                    )
                }
                revivedName?.let { name ->
                    showNotice("🔥 @$name COMEBACK/REVIVE ke lintasan via $reviveLabel!")
                    emitCommentary(RaceCommentaryEvent.TribuneReEntry(runnerName = name, viaGift = reviveLabel))
                    return
                }
            }
        }

        // Penonton Tribun yang belum gugur hanya bisa masuk lintasan saat LOBBY Ronde 1
        if ((isBoost1Gift || isBoost2Gift) && _state.value.currentRound == 1 && _state.value.status == RaceStatus.LOBBY) {
            val isInTribune = _state.value.tribuneSpectators.any {
                !it.isEliminated && matchesRunnerIdentity(it, key, cleanName, uniqueId)
            }
            if (isInTribune) {
                val label = if (isBoost2Gift) settings.boost2GiftName else settings.boost1GiftName
                grantTribuneReEntry(key = key, cleanName = cleanName, uniqueId = uniqueId, viaGift = label)
                return
            }
        }

        if (_state.value.status != RaceStatus.RUNNING) {
            if (!isEntryGift && settings.registrationMode == RaceRegistrationMode.STRICT_FOLLOW_GIFT) {
                val alreadyInRace = _state.value.participants.any { matchesRunnerIdentity(it, key, cleanName, uniqueId) }
                if (!alreadyInRace) {
                    val coinSuffix = if (safeCoins > 0) " ($safeCoins koin)" else ""
                    showNotice("@$cleanName kirim \"$giftName\"$coinSuffix • Follow + kirim \"${settings.entryGiftName}\" untuk ikut!")
                }
            }
            return
        }

        val currentState = _state.value
        val isRegisteredActive = currentState.participants.any {
            !it.isFinished && matchesRunnerIdentity(it, key, cleanName, uniqueId)
        }
        val isInTribuneOrQueue = currentState.tribuneSpectators.any { matchesRunnerIdentity(it, key, cleanName, uniqueId) } ||
            currentState.waitingQueue.any { matchesRunnerIdentity(it, key, cleanName, uniqueId) }
        val canSupportFromTribune = !isRegisteredActive &&
            (isInTribuneOrQueue || currentState.currentRound > 1 || settings.registrationMode == RaceRegistrationMode.AUTO_JOIN)
        val tribuneBoostTarget = if (canSupportFromTribune) {
            pickTribuneBoostTarget(currentState.participants)
        } else {
            null
        }

        if (isBoost2Gift) {
            if (isRegisteredActive) {
                applyBoost(
                    userKey = key,
                    username = cleanName,
                    uniqueId = uniqueId,
                    giftLabel = settings.boost2GiftName,
                    durationSeconds = settings.boost2DurationSeconds,
                    multiplier = settings.boost2SpeedMultiplier,
                    boostKind = 2
                )
            } else if (tribuneBoostTarget != null) {
                applyBoost(
                    userKey = tribuneBoostTarget.userKey,
                    username = tribuneBoostTarget.username,
                    uniqueId = tribuneBoostTarget.uniqueId,
                    giftLabel = settings.boost2GiftName,
                    durationSeconds = settings.boost2DurationSeconds,
                    multiplier = settings.boost2SpeedMultiplier,
                    boostKind = 2,
                    customNotice = "🎁 @$cleanName (Tribun) beri ${settings.boost2GiftName} BOOST ke @${tribuneBoostTarget.username.removePrefix("@")}!"
                )
            } else {
                notifyUnregisteredGift(cleanName, giftName, safeCoins, settings)
            }
            return
        }

        if (isBoost1Gift) {
            if (isRegisteredActive) {
                applyBoost(
                    userKey = key,
                    username = cleanName,
                    uniqueId = uniqueId,
                    giftLabel = settings.boost1GiftName,
                    durationSeconds = settings.boost1DurationSeconds,
                    multiplier = settings.boost1SpeedMultiplier,
                    boostKind = 1
                )
            } else if (tribuneBoostTarget != null) {
                applyBoost(
                    userKey = tribuneBoostTarget.userKey,
                    username = tribuneBoostTarget.username,
                    uniqueId = tribuneBoostTarget.uniqueId,
                    giftLabel = settings.boost1GiftName,
                    durationSeconds = settings.boost1DurationSeconds,
                    multiplier = settings.boost1SpeedMultiplier,
                    boostKind = 1,
                    customNotice = "🎁 @$cleanName (Tribun) beri ${settings.boost1GiftName} BOOST ke @${tribuneBoostTarget.username.removePrefix("@")}!"
                )
            } else {
                notifyUnregisteredGift(cleanName, giftName, safeCoins, settings)
            }
            return
        }

        if (isRocketGift) {
            if (isRegisteredActive || canSupportFromTribune) {
                launchRocket(senderKey = key, senderName = cleanName)
            } else {
                notifyUnregisteredGift(cleanName, giftName, safeCoins, settings)
            }
            return
        }

        // Fallback otomatis berdasarkan harga koin untuk semua gift lain di luar daftar khusus
        if (!isKnownSpecialGift) {
            val targetRunnerKey = when {
                isRegisteredActive -> key
                tribuneBoostTarget != null -> tribuneBoostTarget.userKey
                else -> null
            }
            val targetRunnerName = when {
                isRegisteredActive -> cleanName
                tribuneBoostTarget != null -> tribuneBoostTarget.username
                else -> cleanName
            }
            val targetUniqueId = when {
                isRegisteredActive -> uniqueId
                tribuneBoostTarget != null -> tribuneBoostTarget.uniqueId
                else -> uniqueId
            }
            val fromTribuneTag = if (!isRegisteredActive && tribuneBoostTarget != null) {
                " (Tribun → @${targetRunnerName.removePrefix("@")})"
            } else {
                ""
            }
            if (targetRunnerKey == null) {
                notifyUnregisteredGift(cleanName, giftName, safeCoins, settings)
                return
            }
            when {
                safeCoins >= 99 -> {
                    // Efek Sultan: Badai Roket (8 pelari acak) + Boost kencang & Perisai
                    applyBoost(
                        userKey = targetRunnerKey,
                        username = targetRunnerName,
                        uniqueId = targetUniqueId,
                        giftLabel = "$giftName ($safeCoins koin)",
                        durationSeconds = 18,
                        multiplier = 4.2f,
                        boostKind = 2,
                        shieldSeconds = 18,
                        customNotice = "👑 SULTAN @$cleanName$fromTribuneTag ($giftName • $safeCoins koin): BADAI ROKET + BOOST!"
                    )
                    launchSultanRocketStorm(senderKey = key, senderName = cleanName, totalTargets = 8)
                }
                safeCoins in 30..98 -> applyBoost(
                    userKey = targetRunnerKey,
                    username = targetRunnerName,
                    uniqueId = targetUniqueId,
                    giftLabel = "$giftName ($safeCoins koin)",
                    durationSeconds = 25,
                    multiplier = 3.8f,
                    boostKind = 2,
                    shieldSeconds = 25,
                    customNotice = "🛡️🔥 @$cleanName$fromTribuneTag MEGA BOOST + PERISAI 25d ($giftName • $safeCoins koin)!"
                )
                safeCoins in 10..29 -> applyBoost(
                    userKey = targetRunnerKey,
                    username = targetRunnerName,
                    uniqueId = targetUniqueId,
                    giftLabel = "$giftName ($safeCoins koin)",
                    durationSeconds = 15,
                    multiplier = 3.2f,
                    boostKind = 2,
                    customNotice = "⚡ @$cleanName$fromTribuneTag SUPER BOOST 15d ($giftName • $safeCoins koin)!"
                )
                safeCoins in 5..9 -> applyBoost(
                    userKey = targetRunnerKey,
                    username = targetRunnerName,
                    uniqueId = targetUniqueId,
                    giftLabel = "$giftName ($safeCoins koin)",
                    durationSeconds = 10,
                    multiplier = 1.35f,
                    boostKind = 1,
                    shieldSeconds = 10,
                    customNotice = "🛡️ @$cleanName$fromTribuneTag PERISAI KEBAL ROKET 10d + Boost ($giftName • $safeCoins koin)!"
                )
                safeCoins in 1..4 -> applyBoost(
                    userKey = targetRunnerKey,
                    username = targetRunnerName,
                    uniqueId = targetUniqueId,
                    giftLabel = "$giftName ($safeCoins koin)",
                    durationSeconds = 8,
                    multiplier = 2.0f,
                    boostKind = 1,
                    customNotice = "🚀 @$cleanName$fromTribuneTag SPEED BOOST 8d ($giftName • $safeCoins koin)!"
                )
                else -> showNotice("@$cleanName mengirim gift \"$giftName\"!")
            }
        }
    }

    private fun pickTribuneBoostTarget(participants: List<RaceParticipant>): RaceParticipant? {
        val active = participants.filter { !it.isFinished && !it.isStunned }
        val pool = active.ifEmpty { participants.filter { !it.isFinished } }
        return pool.randomOrNull()
    }

    private fun notifyUnregisteredGift(
        cleanName: String,
        giftName: String,
        coins: Int,
        settings: RaceGameSettings
    ) {
        val coinSuffix = if (coins > 0) " ($coins koin)" else ""
        if (settings.registrationMode == RaceRegistrationMode.STRICT_FOLLOW_GIFT) {
            showNotice("@$cleanName kirim \"$giftName\"$coinSuffix • Wajib Follow + \"${settings.entryGiftName}\" untuk ikut!")
        } else {
            showNotice("@$cleanName kirim \"$giftName\"$coinSuffix • Ikut ronde berikutnya!")
        }
    }

    private fun handleEntryGift(
        key: String,
        cleanName: String,
        uniqueId: String,
        avatarUrl: String,
        entryGiftLabel: String
    ) {
        val current = _state.value
        if (current.settings.registrationMode == RaceRegistrationMode.STRICT_FOLLOW_GIFT) {
            val nameKey = normalizeRaceUserKey(cleanName)
            val normUid = normalizeRaceUserKey(uniqueId)
            val hasFollowed = current.followedUsers.contains(key) ||
                (nameKey.isNotBlank() && current.followedUsers.contains(nameKey)) ||
                (normUid.isNotBlank() && current.followedUsers.contains(normUid))
            if (!hasFollowed) {
                showNotice("@$cleanName kirim \"$entryGiftLabel\", silakan FOLLOW dulu untuk masuk!")
                return
            }
        }
        registerParticipantIfAbsent(
            key = key,
            cleanName = cleanName,
            uniqueId = uniqueId,
            avatarUrl = avatarUrl,
            noticeOnJoin = "@$cleanName resmi masuk lintasan lomba!"
        )
    }

    private fun grantTribuneReEntry(
        key: String,
        cleanName: String,
        uniqueId: String,
        viaGift: String?
    ) {
        var enteredTrackDirectly = false
        var actuallyMoved = false
        _state.update { state ->
            val idx = state.tribuneSpectators.indexOfFirst {
                matchesRunnerIdentity(it, key, cleanName, uniqueId)
            }
            if (idx < 0) return@update state
            actuallyMoved = true
            val spec = state.tribuneSpectators[idx]
            val remainingTribune = state.tribuneSpectators.toMutableList().apply { removeAt(idx) }
            val resetRunner = spec.copy(
                progress = 0f,
                boostRemainingSeconds = 0f,
                boostMultiplier = 1f,
                boostKind = 0,
                shieldRemainingSeconds = 0f,
                stunRemainingSeconds = 0f,
                totalLikes = 0,
                currentSpeed = 0f,
                lastTapTimeMs = 0L,
                tapIntensity = 0f,
                jogCooldownSeconds = 0f,
                runPhase = randomPhaseOffset(),
                tribuneTapCount = 0,
                finishOrder = null,
                finishTimeMs = null
            )
            val maxPerRound = state.settings.maxParticipantsPerRound
            val canJoinTrackNow = state.status == RaceStatus.LOBBY &&
                state.currentRound == 1 &&
                state.roundPhase == RaceRoundPhase.RACING &&
                (maxPerRound <= 0 || state.participants.size < maxPerRound)
            if (canJoinTrackNow) {
                enteredTrackDirectly = true
                val updated = state.participants + resetRunner.copy(laneIndex = state.participants.size)
                val snapshot = computeRenderSnapshot(updated, state.status)
                val nextLeaderboard = if (state.settings.showLeaderboardTicker) {
                    buildLeaderboardSnapshot(updated, state.status)
                } else {
                    state.leaderboardSnapshot
                }
                state.copy(
                    participants = updated,
                    top10Participants = snapshot.top10,
                    trailingDotSamples = snapshot.trailingDots,
                    trailingRunnerCount = snapshot.trailingCount,
                    leaderboardSnapshot = nextLeaderboard,
                    tribuneSpectators = remainingTribune
                )
            } else {
                // Antrean prioritas di urutan paling depan!
                val priorityQueue = listOf(resetRunner.copy(laneIndex = 0)) + state.waitingQueue
                state.copy(
                    waitingQueue = priorityQueue,
                    tribuneSpectators = remainingTribune
                )
            }
        }
        if (!actuallyMoved) return
        // Reset hitungan tap Tribun ke 0 setelah berhasil re-entry, namun JANGAN hapus dari usedFreeTicketIds!
        writeTribuneProgress(cleanName, uniqueId, key, 0)
        markFreeTicketUsed(cleanName, uniqueId)
        emitCommentary(RaceCommentaryEvent.TribuneReEntry(runnerName = cleanName, viaGift = viaGift))
        val targetDest = if (enteredTrackDirectly) "lintasan" else "antrean prioritas"
        val msg = if (!viaGift.isNullOrBlank()) {
            "🎟️ @$cleanName lolos dari Tribun via $viaGift → masuk $targetDest!"
        } else {
            "🎉 @$cleanName tembus $TRIBUNE_REENTRY_TAP_TARGET Tap di Tribun → masuk $targetDest!"
        }
        showNotice(msg)
    }

    private fun registerParticipantIfAbsent(
        key: String,
        cleanName: String,
        uniqueId: String,
        avatarUrl: String,
        noticeOnJoin: String,
        allowRespawnInActiveRound: Boolean = false
    ) {
        var noticeToShow: String? = null
        val nowMs = System.currentTimeMillis()
        val normUid = normalizeRaceUserKey(uniqueId)
        val identityKeys = resolveIdentityKeys(cleanName, uniqueId)
        val resolvedAvatar = resolveKnownAvatar(key, cleanName, uniqueId, avatarUrl)
        _state.update { state ->
            val alreadyInRace = state.participants.any { matchesRunnerIdentity(it, key, cleanName, uniqueId) }
            val alreadyQueued = state.waitingQueue.any { matchesRunnerIdentity(it, key, cleanName, uniqueId) }
            val alreadyInTribune = state.tribuneSpectators.any { matchesRunnerIdentity(it, key, cleanName, uniqueId) }
            if (alreadyInRace || alreadyQueued || alreadyInTribune) {
                return@update upgradeExistingIdentityInState(
                    state = state,
                    key = key,
                    cleanName = cleanName,
                    normUid = normUid,
                    incomingAvatar = resolvedAvatar,
                    touchActivityMs = nowMs
                )
            }

            // Host / Streamer tidak pernah memakai kuota tiket gratis penonton & tidak masuk usedFreeTicketIds
            if (isHostIdentity(key, cleanName, uniqueId)) {
                return@update state
            }

            // Jika peserta seharusnya aktif pada ronde ini (!isEliminated) namun sempat hilang dari lintasan, kembalikan pada posisi jarak terakhirnya (jangan reset ke 0m!)
            val savedActiveRunner = activeRoundLastStateByKey[key]
                ?: activeRoundLastStateByKey.values.firstOrNull { matchesRunnerIdentity(it, key, cleanName, uniqueId) }
            if (savedActiveRunner != null && !savedActiveRunner.isEliminated) {
                val restored = savedActiveRunner.copy(
                    avatarUrl = resolvedAvatar.ifBlank { savedActiveRunner.avatarUrl },
                    username = cleanName.ifBlank { savedActiveRunner.username },
                    uniqueId = normUid.ifBlank { savedActiveRunner.uniqueId },
                    lastActiveTimeMs = nowMs
                )
                val updated = state.participants + restored
                val snapshot = computeRenderSnapshot(updated, state.status)
                val nextLeaderboard = if (state.settings.showLeaderboardTicker) {
                    buildLeaderboardSnapshot(updated, state.status)
                } else {
                    state.leaderboardSnapshot
                }
                val restoredMeters = (restored.progress.coerceIn(0f, 1f) * RACE_TRACK_METERS).toInt()
                noticeToShow = "🔄 @$cleanName kembali ke lintasan (${restoredMeters}m)!"
                return@update state.copy(
                    participants = updated,
                    top10Participants = snapshot.top10,
                    trailingDotSamples = snapshot.trailingDots,
                    trailingRunnerCount = snapshot.trailingCount,
                    leaderboardSnapshot = nextLeaderboard,
                    everJoinedUsers = state.everJoinedUsers + identityKeys
                )
            }

            // Aturan Turnamen: Penonton BARU saat lomba berlangsung (Ronde 1 RUNNING/COUNTDOWN, Ronde 2, Ronde 3, atau sebelum reset ke Ronde 1 baru)
            // WAJIB masuk ke Tribun Penonton / Antrean terlebih dahulu (TIDAK boleh langsung masuk lintasan aktif).
            val isTournamentInProgress = state.status != RaceStatus.LOBBY ||
                state.currentRound > 1 ||
                state.roundPhase != RaceRoundPhase.RACING
            val maxPerRound = state.settings.maxParticipantsPerRound
            val nonHostCount = state.participants.count { !it.isHost }
            val isQuotaFull = maxPerRound > 0 && nonHostCount >= maxPerRound
            val mustQueue = isTournamentInProgress || isQuotaFull

            val alreadyUsedFree = hasUsedFreeTicket(key, cleanName, uniqueId)
            val isNewViewer = !alreadyUsedFree
            val updatedEverJoined = buildSet {
                addAll(state.everJoinedUsers)
                addAll(identityKeys)
            }
            markFreeTicketUsed(cleanName, uniqueId)

            val colorIndex = (state.participants.size + state.waitingQueue.size + state.tribuneSpectators.size) % runnerPaletteColors.size
            val runner = RaceParticipant(
                userKey = key,
                username = cleanName,
                uniqueId = normUid,
                avatarUrl = resolvedAvatar,
                laneIndex = if (mustQueue) {
                    state.waitingQueue.size
                } else {
                    state.participants.size
                },
                colorHex = runnerPaletteColors[colorIndex],
                runPhase = randomPhaseOffset(),
                tribuneTapCount = if (mustQueue) readTribuneProgress(cleanName, uniqueId, key) else 0,
                lastActiveTimeMs = nowMs
            )

            if (mustQueue) {
                noticeToShow = when {
                    isTournamentInProgress ->
                        "🏟️ @$cleanName masuk Tribun Penonton! Ikut balap saat Ronde 1 baru dimulai."
                    else ->
                        "🎟️ @$cleanName masuk Antrean Tribun (kuota ronde $maxPerRound penuh)!"
                }
                val updatedTribune = (state.tribuneSpectators + runner)
                    .sortedByDescending { it.lastActiveTimeMs }
                    .take(RACE_MAX_ACTIVE_TRIBUNE_DISPLAY)
                state.copy(
                    waitingQueue = state.waitingQueue + runner,
                    tribuneSpectators = updatedTribune,
                    everJoinedUsers = updatedEverJoined
                )
            } else {
                val updated = state.participants + runner
                val snapshot = computeRenderSnapshot(updated, state.status)
                val shouldRefreshTicker = updated.size <= 30 ||
                    (nowMs - lastLeaderboardUpdateMs) >= LEADERBOARD_UPDATE_INTERVAL_MS
                val nextLeaderboard = if (shouldRefreshTicker && state.settings.showLeaderboardTicker) {
                    lastLeaderboardUpdateMs = nowMs
                    buildLeaderboardSnapshot(updated, state.status)
                } else {
                    state.leaderboardSnapshot
                }
                noticeToShow = if (isNewViewer) {
                    "🎟️ @$cleanName dapat 1x Tiket GRATIS & masuk lintasan!"
                } else {
                    noticeOnJoin
                }
                state.copy(
                    participants = updated,
                    top10Participants = snapshot.top10,
                    trailingDotSamples = snapshot.trailingDots,
                    trailingRunnerCount = snapshot.trailingCount,
                    leaderboardSnapshot = nextLeaderboard,
                    everJoinedUsers = updatedEverJoined
                )
            }
        }
        noticeToShow?.let { showNotice(it) }
    }

    private fun applyBoost(
        userKey: String,
        username: String,
        uniqueId: String,
        giftLabel: String,
        durationSeconds: Int,
        multiplier: Float,
        boostKind: Int,
        shieldSeconds: Int = 0,
        customNotice: String? = null
    ) {
        val targetIndex = _state.value.participants.indexOfFirst {
            !it.isFinished && matchesRunnerIdentity(it, userKey, username, uniqueId)
        }
        if (targetIndex < 0) return

        _state.update { state ->
            val idx = state.participants.indexOfFirst {
                !it.isFinished && matchesRunnerIdentity(it, userKey, username, uniqueId)
            }
            if (idx < 0) return@update state
            val runner = state.participants[idx]
            val sprintMult = if (state.isSprintModeActive) SPRINT_MODE_MULTIPLIER else 1f
            val updated = state.participants.toMutableList()
            updated[idx] = runner.copy(
                boostRemainingSeconds = maxOf(
                    runner.boostRemainingSeconds,
                    durationSeconds.toFloat()
                ),
                boostMultiplier = maxOf(runner.boostMultiplier, multiplier * sprintMult),
                boostKind = if (boostKind == 2 || runner.boostKind == 2) 2 else 1,
                shieldRemainingSeconds = if (shieldSeconds > 0) {
                    maxOf(runner.shieldRemainingSeconds, shieldSeconds.toFloat())
                } else {
                    runner.shieldRemainingSeconds
                },
                stunRemainingSeconds = 0f
            )
            val snapshot = computeRenderSnapshot(updated, state.status)
            state.copy(
                participants = updated,
                top10Participants = snapshot.top10,
                trailingDotSamples = snapshot.trailingDots,
                trailingRunnerCount = snapshot.trailingCount
            )
        }
        _soundEvents.tryEmit(RaceSoundEvent.BoostPowerUp)
        emitCommentary(RaceCommentaryEvent.Boost(runnerName = username, giftLabel = giftLabel))
        showNotice(customNotice ?: "@$username AUTO BOOST $giftLabel (${durationSeconds}d • x$multiplier)!")
    }

    private fun launchSultanRocketStorm(senderKey: String, senderName: String, totalTargets: Int = 8) {
        val current = _state.value
        val activeRunners = current.participants.filter { !it.isFinished }
        if (activeRunners.isEmpty()) return

        val nonSenderPool = activeRunners.filter { it.userKey != senderKey }
        val targetPool = if (nonSenderPool.isNotEmpty()) nonSenderPool else activeRunners
        val picked = targetPool.shuffled().take(minOf(totalTargets, targetPool.size))
        if (picked.isEmpty()) return

        val chunks = picked.chunked(4)
        val newProjectiles = chunks.mapIndexed { idx, group ->
            val primary = group.first()
            val avgProgress = group.map { it.progress }.average().toFloat().coerceIn(0f, 1f)
            val laneIdx = primary.laneIndex.mod(6)
            val laneFrac = (laneIdx + 0.5f) / 6f
            ActiveRocketProjectile(
                senderName = senderName,
                targetUserKey = primary.userKey,
                targetUserKeys = group.map { it.userKey },
                targetLaneIndex = primary.laneIndex,
                startProgress = (avgProgress - 0.18f).coerceIn(0f, 0.82f),
                targetProgress = avgProgress.coerceIn(0.05f, 1f),
                startNormalizedX = 0.04f,
                startNormalizedY = if (idx % 2 == 0) 0.12f else 0.90f,
                targetNormalizedX = (0.42f + idx * 0.18f).coerceIn(0.32f, 0.78f),
                targetNormalizedY = (0.24f + laneFrac * 0.56f).coerceIn(0.24f, 0.80f),
                flightProgress = 0f
            )
        }

        _state.update { state ->
            state.copy(activeRockets = state.activeRockets + newProjectiles)
        }
        _soundEvents.tryEmit(RaceSoundEvent.RocketLaunch)
        emitCommentary(RaceCommentaryEvent.Rocket(senderName = senderName))
        showNotice("👑 BADAI ROKET SULTAN! ${picked.size} pelari acak dibidik @$senderName!")
    }

    private fun launchRocket(senderKey: String, senderName: String) {
        val current = _state.value
        val activeRunners = current.participants.filter { !it.isFinished }
        if (activeRunners.isEmpty()) return

        // Pilih 3 sampai 5 pelari acak aktif (prioritaskan kerumunan Top 10 agar selalu terasa dramatis di layar)
        val nonSenderPool = activeRunners.filter { it.userKey != senderKey }
        val targetPool = if (nonSenderPool.size >= 3) nonSenderPool else activeRunners
        val desiredCount = minOf(targetPool.size, (ROCKET_MIN_TARGETS..ROCKET_MAX_TARGETS).random())

        val top10Keys = current.top10Participants.mapTo(HashSet()) { it.userKey }
        val topCandidates = targetPool.filter { top10Keys.contains(it.userKey) }.shuffled()
        val otherCandidates = targetPool.filter { !top10Keys.contains(it.userKey) }.shuffled()
        val selectedTargets = (topCandidates + otherCandidates).take(desiredCount)
        if (selectedTargets.isEmpty()) return

        val primaryTarget = selectedTargets.first()
        val avgProgress = selectedTargets.map { it.progress }.average().toFloat().coerceIn(0f, 1f)

        // Roket meluncur dari sudut layar menuju target pelari di jalur lintasan lurus horizontal
        val fromBottom = !rocketLaunchToggle
        rocketLaunchToggle = !rocketLaunchToggle
        val startNormX = 0.04f
        val startNormY = if (fromBottom) 0.90f else 0.12f
        val laneIdx = primaryTarget.laneIndex.mod(6)
        val laneFrac = (laneIdx + 0.5f) / 6f
        val targetNormX = (0.50f + ((primaryTarget.progress - avgProgress) * 1.4f)).coerceIn(0.32f, 0.78f)
        val targetNormY = (0.24f + laneFrac * 0.56f).coerceIn(0.24f, 0.80f)

        val projectile = ActiveRocketProjectile(
            senderName = senderName,
            targetUserKey = primaryTarget.userKey,
            targetUserKeys = selectedTargets.map { it.userKey },
            targetLaneIndex = primaryTarget.laneIndex,
            startProgress = (avgProgress - 0.18f).coerceIn(0f, 0.82f),
            targetProgress = avgProgress.coerceIn(0.05f, 1f),
            startNormalizedX = startNormX,
            startNormalizedY = startNormY,
            targetNormalizedX = targetNormX,
            targetNormalizedY = targetNormY,
            flightProgress = 0f
        )

        _state.update { state ->
            state.copy(activeRockets = state.activeRockets + projectile)
        }
        _soundEvents.tryEmit(RaceSoundEvent.RocketLaunch)
        emitCommentary(RaceCommentaryEvent.Rocket(senderName = senderName))
        showNotice("🚀 ROKET MELUNCUR! 10 detik menuju ${selectedTargets.size} pelari!")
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
                val baseKnockback = (current.settings.rocketKnockbackPercent.coerceIn(5, 30)) / 100f

                val impactedTargets = mutableSetOf<String>()
                val detonatedRockets = mutableListOf<ActiveRocketProjectile>()
                val nextRockets = current.activeRockets.mapNotNull { rocket ->
                    val nextFlight = rocket.flightProgress + (dtSec / ROCKET_FLIGHT_SECONDS)
                    if (nextFlight >= 1f) {
                        detonatedRockets += rocket
                        impactedTargets += rocket.targetUserKeys
                        null
                    } else {
                        rocket.copy(flightProgress = nextFlight)
                    }
                }

                // Perbarui progres animasi ledakan yang sedang berlangsung
                val continuingExplosions = current.activeExplosions.mapNotNull { explosion ->
                    val nextProg = explosion.progress + (dtSec / EXPLOSION_DURATION_SECONDS)
                    if (nextProg >= 1f) null else explosion.copy(progress = nextProg)
                }

                var someoneFinished = false
                var anyParticipantChanged = false
                var hitRunnerCount = 0
                var blockedByShieldCount = 0
                val nowElapsed = nowMs - raceStartElapsedMs
                val nonHostActiveRunners = current.participants.filter { !it.isHost && !it.isFinished && !it.isStunned }
                val avgActiveViewerSpeed = if (nonHostActiveRunners.isNotEmpty()) {
                    nonHostActiveRunners.map { maxOf(BASE_RUN_SPEED_PER_SEC, it.currentSpeed) }.average().toFloat()
                } else {
                    HOST_MIN_SPEED_PER_SEC
                }
                val hostWave = 0.94f + 0.14f * (0.5f + 0.5f * sin(elapsedSec * 0.65f))
                val hostBossPace = (maxOf(HOST_MIN_SPEED_PER_SEC, avgActiveViewerSpeed * 1.03f) * hostWave)
                    .coerceAtMost(MAX_TAP_SPEED * 0.85f)

                val prevMetersByKey = HashMap<String, Float>(current.participants.size * 2)
                for (r in current.participants) {
                    prevMetersByKey[r.userKey] = r.progress * RACE_TRACK_METERS
                }

                val nextParticipants = current.participants.map { runner ->
                    val hitByRocket = impactedTargets.contains(runner.userKey) && !runner.isFinished
                    val hadBoost = runner.boostRemainingSeconds > 0.05f
                    val hadCrowdBoost = runner.crowdBoostRemainingSeconds > 0.05f
                    val hadShield = runner.shieldRemainingSeconds > 0.05f
                    val hadStun = runner.stunRemainingSeconds > 0.05f
                    val hadJog = runner.jogCooldownSeconds > 0.05f
                    val hadPopup = runner.effectPopupRemainingSeconds > 0.05f

                    if (runner.isFinished) {
                        if (hadBoost || hadCrowdBoost || hadShield || hadStun || hadJog || hadPopup || runner.currentSpeed > 0f || runner.tapIntensity > 0f) {
                            anyParticipantChanged = true
                            runner.copy(
                                boostRemainingSeconds = 0f,
                                boostMultiplier = 1f,
                                crowdBoostRemainingSeconds = 0f,
                                shieldRemainingSeconds = 0f,
                                stunRemainingSeconds = 0f,
                                currentSpeed = 0f,
                                tapIntensity = 0f,
                                jogCooldownSeconds = 0f,
                                effectPopupText = null,
                                effectPopupKind = RunnerEffectPopupKind.NONE,
                                effectPopupRemainingSeconds = 0f
                            )
                        } else {
                            runner
                        }
                    } else {
                        var boostLeft = (runner.boostRemainingSeconds - dtSec).coerceAtLeast(0f)
                        var boostMult = if (boostLeft > 0.05f) runner.boostMultiplier else 1f
                        var activeBoostKind = if (boostLeft > 0.05f) runner.boostKind else 0
                        var crowdBoostLeft = (runner.crowdBoostRemainingSeconds - dtSec).coerceAtLeast(0f)
                        val shieldLeft = (runner.shieldRemainingSeconds - dtSec).coerceAtLeast(0f)
                        var stunLeft = (runner.stunRemainingSeconds - dtSec).coerceAtLeast(0f)
                        val slowLeft = (runner.slowRemainingSeconds - dtSec).coerceAtLeast(0f)
                        val activeSlowMult = if (slowLeft > 0.05f) runner.slowMultiplier.coerceIn(0.20f, 1.0f) else 1f
                        val activeDebuff = if (stunLeft > 0.05f || slowLeft > 0.05f) runner.activeDebuffKind else null
                        var jogLeft = (runner.jogCooldownSeconds - dtSec).coerceAtLeast(0f)
                        val popupLeft = (runner.effectPopupRemainingSeconds - dtSec).coerceAtLeast(0f)
                        val popupText = if (popupLeft > 0.05f) runner.effectPopupText else null
                        val popupKind = if (popupLeft > 0.05f) runner.effectPopupKind else RunnerEffectPopupKind.NONE
                        var knockedProgress = runner.progress

                        if (hitByRocket) {
                            if (shieldLeft > 0.05f) {
                                // Perisai kebal roket memblokir ledakan sepenuhnya!
                                blockedByShieldCount++
                            } else {
                                hitRunnerCount++
                                // Damage besar: mundur ~8%-15% (berdasarkan pengaturan) + stun penuh
                                val variance = 0.85f + (Math.random().toFloat() * 0.30f)
                                val knockbackAmount = (baseKnockback * variance).coerceIn(0.05f, 0.30f)
                                knockedProgress = (runner.progress - knockbackAmount).coerceAtLeast(0f)
                                stunLeft = stunDurationSec
                                boostLeft = 0f
                                boostMult = 1f
                                activeBoostKind = 0
                                crowdBoostLeft = 0f
                                jogLeft = 0f
                            }
                        }

                        anyParticipantChanged = true
                        if (stunLeft > 0.05f) {
                            runner.copy(
                                progress = knockedProgress,
                                boostRemainingSeconds = boostLeft,
                                boostMultiplier = boostMult,
                                boostKind = activeBoostKind,
                                crowdBoostRemainingSeconds = crowdBoostLeft,
                                shieldRemainingSeconds = shieldLeft,
                                stunRemainingSeconds = stunLeft,
                                slowRemainingSeconds = slowLeft,
                                slowMultiplier = activeSlowMult,
                                activeDebuffKind = activeDebuff,
                                currentSpeed = 0f,
                                tapIntensity = 0f,
                                jogCooldownSeconds = 0f,
                                runPhase = runner.runPhase + dtSec * 8f,
                                effectPopupText = popupText,
                                effectPopupKind = popupKind,
                                effectPopupRemainingSeconds = popupLeft
                            )
                        } else {
                            // Momentum tap-tap: melambat halus selama 3–4 detik agar penonton bisa membuka menu Gift tanpa langsung berhenti;
                            // berhenti total (idle) jika > 4 detik tanpa tap-tap dan tidak sedang boost gift.
                            val sinceTapMs = if (runner.lastTapTimeMs > 0L) nowMs - runner.lastTapTimeMs else Long.MAX_VALUE
                            val isBoostingNow = boostLeft > 0.05f
                            val isCrowdBoostingNow = crowdBoostLeft > 0.05f
                            val decayedTapSpeed = when {
                                sinceTapMs >= TAP_STOP_TIMEOUT_MS -> 0f
                                sinceTapMs > TAP_COAST_HOLD_MS -> {
                                    (runner.currentSpeed * (1f - dtSec * TAP_DECAY_RATE)).coerceAtLeast(0f)
                                        .let { if (it < IDLE_SPEED_THRESHOLD) 0f else it }
                                }
                                else -> runner.currentSpeed
                            }
                            val nextIntensity = (decayedTapSpeed / MAX_TAP_SPEED).coerceIn(0f, 1.8f)

                            if (isBoostingNow || isCrowdBoostingNow) {
                                jogLeft = maxOf(jogLeft, JOG_COOLDOWN_SECONDS * 0.6f)
                            } else if (sinceTapMs >= TAP_STOP_TIMEOUT_MS) {
                                jogLeft = 0f
                            }
                            val currentLeaderProgress = current.participants.maxOfOrNull { it.progress } ?: 0f
                            val isSprintActive = remaining <= 60 || currentLeaderProgress >= 0.85f
                            val sprintMult = if (isSprintActive) SPRINT_MODE_MULTIPLIER else 1f
                            val rawEffectiveSpeed = when {
                                isBoostingNow -> maxOf(
                                    if (runner.isHost) hostBossPace else BASE_RUN_SPEED_PER_SEC,
                                    decayedTapSpeed,
                                    BOOST_BASE_SPEED_PER_SEC * boostMult
                                ) * (if (isCrowdBoostingNow) 1.15f else 1f) * sprintMult
                                isCrowdBoostingNow -> maxOf(
                                    if (runner.isHost) hostBossPace else BASE_RUN_SPEED_PER_SEC,
                                    decayedTapSpeed,
                                    BOOST_BASE_SPEED_PER_SEC * CROWD_BOOST_MULTIPLIER
                                ) * sprintMult
                                runner.isHost -> maxOf(hostBossPace, decayedTapSpeed) * sprintMult
                                else -> maxOf(BASE_RUN_SPEED_PER_SEC, decayedTapSpeed) * sprintMult
                            }
                            val effectiveSpeed = rawEffectiveSpeed * activeSlowMult

                            val nextProgress = (runner.progress + effectiveSpeed * dtSec).coerceAtMost(1f)
                            val activeStrideIntensity = (effectiveSpeed / MAX_TAP_SPEED).coerceIn(BASE_STRIDE_INTENSITY * activeSlowMult, 1.85f)
                            val phaseSpeedRad = when {
                                isBoostingNow -> 48f + (boostMult * 5.0f)
                                isCrowdBoostingNow -> 44f
                                effectiveSpeed > BASE_RUN_SPEED_PER_SEC * 1.15f -> 24f + (activeStrideIntensity * 30f)
                                else -> 22f + (activeStrideIntensity * 26f)
                            } * activeSlowMult
                            val nextPhase = runner.runPhase + (phaseSpeedRad * dtSec)

                            if (nextProgress >= 1f) {
                                someoneFinished = true
                                runner.copy(
                                    progress = 1f,
                                    boostRemainingSeconds = boostLeft,
                                    boostMultiplier = boostMult,
                                    boostKind = activeBoostKind,
                                    crowdBoostRemainingSeconds = 0f,
                                    shieldRemainingSeconds = shieldLeft,
                                    stunRemainingSeconds = stunLeft,
                                    slowRemainingSeconds = 0f,
                                    slowMultiplier = 1f,
                                    activeDebuffKind = null,
                                    currentSpeed = 0f,
                                    tapIntensity = 0f,
                                    jogCooldownSeconds = 0f,
                                    runPhase = nextPhase,
                                    finishOrder = nextFinishOrder++,
                                    finishTimeMs = nowElapsed,
                                    effectPopupText = null,
                                    effectPopupKind = RunnerEffectPopupKind.NONE,
                                    effectPopupRemainingSeconds = 0f
                                )
                            } else {
                                runner.copy(
                                    progress = nextProgress,
                                    boostRemainingSeconds = boostLeft,
                                    boostMultiplier = boostMult,
                                    boostKind = activeBoostKind,
                                    crowdBoostRemainingSeconds = crowdBoostLeft,
                                    shieldRemainingSeconds = shieldLeft,
                                    stunRemainingSeconds = stunLeft,
                                    slowRemainingSeconds = slowLeft,
                                    slowMultiplier = activeSlowMult,
                                    activeDebuffKind = activeDebuff,
                                    currentSpeed = if (runner.isHost) effectiveSpeed else maxOf(decayedTapSpeed, BASE_RUN_SPEED_PER_SEC) * activeSlowMult,
                                    tapIntensity = maxOf(nextIntensity, activeStrideIntensity),
                                    jogCooldownSeconds = maxOf(jogLeft, 0.35f),
                                    runPhase = nextPhase,
                                    effectPopupText = popupText,
                                    effectPopupKind = popupKind,
                                    effectPopupRemainingSeconds = popupLeft
                                )
                            }
                        }
                    }
                }

                val newExplosions = if (detonatedRockets.isNotEmpty()) {
                    _soundEvents.tryEmit(RaceSoundEvent.RocketExplosion)
                    detonatedRockets.map { rocket ->
                        val localHits = rocket.targetUserKeys.size.coerceAtLeast(1)
                        val displayHits = if (detonatedRockets.size == 1) {
                            hitRunnerCount
                        } else {
                            localHits
                        }
                        ActiveExplosionEffect(
                            senderName = rocket.senderName,
                            hitCount = displayHits,
                            centerNormalizedX = rocket.targetNormalizedX,
                            centerNormalizedY = rocket.targetNormalizedY,
                            progress = 0f,
                            seed = (nowMs % 997L).toInt()
                        )
                    }
                } else {
                    emptyList()
                }
                val nextExplosions = continuingExplosions + newExplosions
                val explosionsChanged = current.activeExplosions.isNotEmpty() || nextExplosions.isNotEmpty()
                val rocketsChanged = current.activeRockets.isNotEmpty() || nextRockets.isNotEmpty()
                val nextCameraHold = if (newExplosions.isNotEmpty()) {
                    ROCKET_CAMERA_HOLD_AFTER_BLAST_SEC
                } else {
                    (current.rocketCameraHoldSeconds - dtSec).coerceAtLeast(0f)
                }
                val cameraHoldChanged = nextCameraHold != current.rocketCameraHoldSeconds
                val timeChanged = remaining != current.remainingSeconds
                val shouldRefreshLeaderboard = current.settings.showLeaderboardTicker &&
                    (nowMs - lastLeaderboardUpdateMs) >= LEADERBOARD_UPDATE_INTERVAL_MS &&
                    (anyParticipantChanged || current.leaderboardSnapshot.size != nextParticipants.size)

                if (newExplosions.isNotEmpty()) {
                    val lastBlast = newExplosions.last()
                    val shieldNote = if (blockedByShieldCount > 0) {
                        " (🛡️ $blockedByShieldCount kebal roket!)"
                    } else {
                        ""
                    }
                    showBoomBanner(
                        "BOOM! @${lastBlast.senderName.removePrefix("@")} menjatuhkan ${lastBlast.hitCount} pelari!$shieldNote"
                    )
                }

                val collisionOutcome = if (anyParticipantChanged && current.trackObstacles.any { !it.isConsumed }) {
                    resolveTrackObstacleCollisions(
                        participants = nextParticipants,
                        prevMetersByKey = prevMetersByKey,
                        obstacles = current.trackObstacles
                    )
                } else {
                    ObstacleCollisionOutcome(
                        participants = nextParticipants,
                        obstacles = current.trackObstacles,
                        sounds = emptyList(),
                        commentaries = emptyList(),
                        notice = null
                    )
                }
                val finalParticipants = collisionOutcome.participants
                val nextObstacles = collisionOutcome.obstacles

                var sabotageShakeTriggered = false
                val sabotageImpacts = mutableListOf<ActiveSabotageEffect>()
                val nextSabotages = if (current.activeSabotages.isEmpty()) {
                    emptyList()
                } else {
                    current.activeSabotages.mapNotNull { sab ->
                        val duration = when (sab.kind) {
                            SabotageEffectKind.BOMB,
                            SabotageEffectKind.BANANA,
                            SabotageEffectKind.MUD -> 1.25f
                            SabotageEffectKind.HAMMER,
                            SabotageEffectKind.ROCK,
                            SabotageEffectKind.GLUE -> 1.10f
                            SabotageEffectKind.LIGHTNING,
                            SabotageEffectKind.ICE,
                            SabotageEffectKind.WIND,
                            SabotageEffectKind.SMOKE -> 1.00f
                        }
                        val nextP = (sab.progress + dtSec / duration).coerceAtMost(1f)
                        val liveTarget = collisionOutcome.participants.firstOrNull { it.userKey == sab.targetUserKey }
                        val triggerPoint = when (sab.kind) {
                            SabotageEffectKind.BOMB,
                            SabotageEffectKind.BANANA,
                            SabotageEffectKind.MUD,
                            SabotageEffectKind.GLUE -> 0.62f
                            SabotageEffectKind.ROCK,
                            SabotageEffectKind.HAMMER -> 0.45f
                            SabotageEffectKind.LIGHTNING,
                            SabotageEffectKind.ICE,
                            SabotageEffectKind.WIND,
                            SabotageEffectKind.SMOKE -> 0.12f
                        }
                        val shouldImpact = !sab.impactTriggered && nextP >= triggerPoint
                        if (shouldImpact) {
                            sabotageImpacts += sab
                        }
                        if (nextP >= 1f) {
                            null
                        } else {
                            sab.copy(
                                progress = nextP,
                                targetProgress = liveTarget?.progress ?: sab.targetProgress,
                                targetLaneIndex = liveTarget?.laneIndex ?: sab.targetLaneIndex,
                                impactTriggered = sab.impactTriggered || shouldImpact
                            )
                        }
                    }
                }
                val sabotageCommentaries = mutableListOf<RaceCommentaryEvent>()
                val finalParticipantsWithSabotage = if (sabotageImpacts.isEmpty()) {
                    collisionOutcome.participants
                } else {
                    val mutable = collisionOutcome.participants.toMutableList()
                    sabotageImpacts.forEach { sab ->
                        val idx = mutable.indexOfFirst { it.userKey == sab.targetUserKey }
                        if (idx >= 0) {
                            val runner = mutable[idx]
                            if (!runner.isFinished) {
                                if (runner.isShielded) {
                                    // Perisai kebal 1x semua serangan sabotase lalu habis terpakai
                                    mutable[idx] = runner.copy(
                                        shieldRemainingSeconds = 0f,
                                        effectPopupText = "TANGKIS!",
                                        effectPopupKind = RunnerEffectPopupKind.SHIELD,
                                        effectPopupRemainingSeconds = 1.9f
                                    )
                                } else {
                                    val updatedRunner = when (sab.kind) {
                                        SabotageEffectKind.BOMB -> {
                                            sabotageShakeTriggered = true
                                            runner.copy(
                                                progress = (runner.progress - 0.032f).coerceAtLeast(0f),
                                                stunRemainingSeconds = maxOf(runner.stunRemainingSeconds, SABOTAGE_BOMB_STUN_SEC),
                                                activeDebuffKind = SabotageEffectKind.BOMB,
                                                boostRemainingSeconds = 0f,
                                                crowdBoostRemainingSeconds = 0f,
                                                currentSpeed = 0f,
                                                tapIntensity = 0f,
                                                jogCooldownSeconds = 0f,
                                                effectPopupText = "BOOM! -STUN",
                                                effectPopupKind = RunnerEffectPopupKind.BOOM,
                                                effectPopupRemainingSeconds = 2.2f
                                            )
                                        }
                                        SabotageEffectKind.LIGHTNING -> {
                                            sabotageShakeTriggered = true
                                            runner.copy(
                                                stunRemainingSeconds = maxOf(runner.stunRemainingSeconds, SABOTAGE_LIGHTNING_STUN_SEC),
                                                activeDebuffKind = SabotageEffectKind.LIGHTNING,
                                                boostRemainingSeconds = 0f,
                                                crowdBoostRemainingSeconds = 0f,
                                                currentSpeed = 0f,
                                                tapIntensity = 0f,
                                                jogCooldownSeconds = 0f,
                                                effectPopupText = "ZAP! KESETRUM",
                                                effectPopupKind = RunnerEffectPopupKind.ZAP,
                                                effectPopupRemainingSeconds = 2.2f
                                            )
                                        }
                                        SabotageEffectKind.BANANA -> runner.copy(
                                            slowRemainingSeconds = maxOf(runner.slowRemainingSeconds, 2.0f),
                                            slowMultiplier = minOf(runner.slowMultiplier, 0.25f),
                                            activeDebuffKind = SabotageEffectKind.BANANA,
                                            effectPopupText = "TERPELESET!",
                                            effectPopupKind = RunnerEffectPopupKind.BANANA,
                                            effectPopupRemainingSeconds = 2.0f
                                        )
                                        SabotageEffectKind.ICE -> runner.copy(
                                            stunRemainingSeconds = maxOf(runner.stunRemainingSeconds, 2.5f),
                                            activeDebuffKind = SabotageEffectKind.ICE,
                                            boostRemainingSeconds = 0f,
                                            crowdBoostRemainingSeconds = 0f,
                                            currentSpeed = 0f,
                                            tapIntensity = 0f,
                                            jogCooldownSeconds = 0f,
                                            effectPopupText = "BEKU!",
                                            effectPopupKind = RunnerEffectPopupKind.ICE,
                                            effectPopupRemainingSeconds = 2.5f
                                        )
                                        SabotageEffectKind.WIND -> {
                                            sabotageShakeTriggered = true
                                            runner.copy(
                                                progress = (runner.progress - 0.045f).coerceAtLeast(0f),
                                                activeDebuffKind = SabotageEffectKind.WIND,
                                                effectPopupText = "TERTIUP!",
                                                effectPopupKind = RunnerEffectPopupKind.WIND,
                                                effectPopupRemainingSeconds = 1.9f
                                            )
                                        }
                                        SabotageEffectKind.MUD -> runner.copy(
                                            slowRemainingSeconds = maxOf(runner.slowRemainingSeconds, 3.0f),
                                            slowMultiplier = minOf(runner.slowMultiplier, 0.50f),
                                            activeDebuffKind = SabotageEffectKind.MUD,
                                            effectPopupText = "LENGKET!",
                                            effectPopupKind = RunnerEffectPopupKind.MUD,
                                            effectPopupRemainingSeconds = 2.4f
                                        )
                                        SabotageEffectKind.ROCK -> runner.copy(
                                            stunRemainingSeconds = maxOf(runner.stunRemainingSeconds, 1.5f),
                                            activeDebuffKind = SabotageEffectKind.ROCK,
                                            currentSpeed = 0f,
                                            tapIntensity = 0f,
                                            jogCooldownSeconds = 0f,
                                            effectPopupText = "KESANDUNG!",
                                            effectPopupKind = RunnerEffectPopupKind.ROCK,
                                            effectPopupRemainingSeconds = 1.8f
                                        )
                                        SabotageEffectKind.GLUE -> runner.copy(
                                            slowRemainingSeconds = maxOf(runner.slowRemainingSeconds, 3.0f),
                                            slowMultiplier = minOf(runner.slowMultiplier, 0.45f),
                                            activeDebuffKind = SabotageEffectKind.GLUE,
                                            effectPopupText = "NEMPEL!",
                                            effectPopupKind = RunnerEffectPopupKind.GLUE,
                                            effectPopupRemainingSeconds = 2.4f
                                        )
                                        SabotageEffectKind.SMOKE -> runner.copy(
                                            slowRemainingSeconds = maxOf(runner.slowRemainingSeconds, 2.0f),
                                            slowMultiplier = minOf(runner.slowMultiplier, 0.55f),
                                            activeDebuffKind = SabotageEffectKind.SMOKE,
                                            effectPopupText = "KABUR ASAP!",
                                            effectPopupKind = RunnerEffectPopupKind.SMOKE,
                                            effectPopupRemainingSeconds = 2.0f
                                        )
                                        SabotageEffectKind.HAMMER -> {
                                            sabotageShakeTriggered = true
                                            runner.copy(
                                                stunRemainingSeconds = maxOf(runner.stunRemainingSeconds, 2.0f),
                                                activeDebuffKind = SabotageEffectKind.HAMMER,
                                                boostRemainingSeconds = 0f,
                                                crowdBoostRemainingSeconds = 0f,
                                                currentSpeed = 0f,
                                                tapIntensity = 0f,
                                                jogCooldownSeconds = 0f,
                                                effectPopupText = "BONK!",
                                                effectPopupKind = RunnerEffectPopupKind.HAMMER,
                                                effectPopupRemainingSeconds = 2.0f
                                            )
                                        }
                                    }
                                    mutable[idx] = updatedRunner
                                    sabotageCommentaries += RaceCommentaryEvent.SabotageHit(
                                        targetName = runner.username,
                                        senderName = sab.senderName,
                                        kind = sab.kind
                                    )
                                }
                            }
                        }
                    }
                    mutable
                }
                // Simpan posisi jarak terakhir peserta aktif agar tidak pernah hilang/ter-reset ke 0m saat masih satu ronde
                for (p in finalParticipantsWithSabotage) {
                    activeRoundLastStateByKey[p.userKey] = p
                }
                val sabotagesChanged = current.activeSabotages.isNotEmpty() || nextSabotages.isNotEmpty()
                val leaderProgNow = finalParticipantsWithSabotage.maxOfOrNull { it.progress } ?: 0f
                val sprintThresholdProgress = ((RACE_TRACK_METERS - 200f) / RACE_TRACK_METERS).coerceIn(0.75f, 0.96f)
                val sprintModeNow = remaining <= 15 || leaderProgNow >= sprintThresholdProgress
                val sprintChanged = sprintModeNow != current.isSprintModeActive
                val justEnteredSprintAkhir = sprintModeNow && !hasAnnouncedSprintAkhir && !someoneFinished

                if (sabotageImpacts.isNotEmpty()) {
                    val lastImpact = sabotageImpacts.last()
                    _soundEvents.tryEmit(
                        if (lastImpact.kind == SabotageEffectKind.BOMB || lastImpact.kind == SabotageEffectKind.HAMMER) {
                            RaceSoundEvent.RocketExplosion
                        } else {
                            RaceSoundEvent.ObstacleSlip
                        }
                    )
                }
                if (justEnteredSprintAkhir) {
                    hasAnnouncedSprintAkhir = true
                    _soundEvents.tryEmit(RaceSoundEvent.FinalStretch)
                    emitCommentary(RaceCommentaryEvent.SprintAkhir)
                }
                sabotageCommentaries.firstOrNull()?.let { emitCommentary(it) }

                if (anyParticipantChanged || rocketsChanged || explosionsChanged || sabotagesChanged || sprintChanged || cameraHoldChanged || timeChanged || shouldRefreshLeaderboard) {
                    val snapshot = if (anyParticipantChanged || sabotageImpacts.isNotEmpty()) {
                        computeRenderSnapshot(finalParticipantsWithSabotage, current.status)
                    } else {
                        null
                    }
                    val currentLeader = snapshot?.top10?.firstOrNull()
                    var overtakeToSchedule: Pair<RaceCommentaryEvent, String>? = null
                    var breakingLeaderName: String? = null
                    var deferredNonOvertakeCommentary: RaceCommentaryEvent? = null
                    var deferredSound: RaceSoundEvent? = null
                    if (currentLeader != null && !someoneFinished) {
                        val prevLeaderKey = lastLeaderKey
                        val prevLeaderWasHost = lastLeaderIsHost
                        if (prevLeaderKey != null &&
                            currentLeader.userKey != prevLeaderKey &&
                            currentLeader.progress > 0.02f
                        ) {
                            deferredSound = RaceSoundEvent.LeaderOvertake
                            breakingLeaderName = currentLeader.username.removePrefix("@")
                            val evt = when {
                                prevLeaderWasHost && !currentLeader.isHost ->
                                    RaceCommentaryEvent.HostOvertaken(currentLeader.username)
                                currentLeader.isHost ->
                                    RaceCommentaryEvent.HostLeading
                                else ->
                                    RaceCommentaryEvent.LeaderOvertake(currentLeader.username)
                            }
                            overtakeToSchedule = evt to currentLeader.userKey
                        }
                        lastLeaderKey = currentLeader.userKey
                        lastLeaderIsHost = currentLeader.isHost
                        if (!hasPlayedFinalStretchCheer && currentLeader.progress >= 0.85f) {
                            hasPlayedFinalStretchCheer = true
                            _soundEvents.tryEmit(RaceSoundEvent.FinalStretch)
                        }
                        val finalStretchThreshold = ((RACE_TRACK_METERS - FINAL_STRETCH_METERS).toFloat() / RACE_TRACK_METERS)
                            .coerceIn(0.75f, 0.96f)
                        if (!hasAnnouncedFinalStretchCommentary && currentLeader.progress >= finalStretchThreshold) {
                            hasAnnouncedFinalStretchCommentary = true
                            deferredNonOvertakeCommentary = RaceCommentaryEvent.FinalStretch
                        } else if (overtakeToSchedule == null && lastCommentaryEventMs > 0L &&
                            (nowMs - lastCommentaryEventMs) >= PERIODIC_HYPE_INTERVAL_MS
                        ) {
                            deferredNonOvertakeCommentary = if (currentLeader.isHost) {
                                RaceCommentaryEvent.HostLeading
                            } else {
                                RaceCommentaryEvent.PeriodicHype(currentLeader.username)
                            }
                        }
                    }
                    val nextLeaderboard = if (shouldRefreshLeaderboard) {
                        lastLeaderboardUpdateMs = nowMs
                        buildLeaderboardSnapshot(finalParticipantsWithSabotage, current.status)
                    } else {
                        null
                    }
                    // 1) Update state visual terlebih dahulu agar posisi karakter sudah berubah di layar
                    _state.update { state ->
                        val mergedParticipants = if (anyParticipantChanged || sabotageImpacts.isNotEmpty()) {
                            finalParticipantsWithSabotage
                        } else {
                            state.participants
                        }
                        state.copy(
                            participants = mergedParticipants,
                            top10Participants = snapshot?.top10 ?: state.top10Participants,
                            trailingDotSamples = snapshot?.trailingDots ?: state.trailingDotSamples,
                            trailingRunnerCount = snapshot?.trailingCount ?: state.trailingRunnerCount,
                            leaderboardSnapshot = nextLeaderboard ?: state.leaderboardSnapshot,
                            activeRockets = nextRockets,
                            activeExplosions = nextExplosions,
                            activeSabotages = nextSabotages,
                            trackObstacles = nextObstacles,
                            rocketCameraHoldSeconds = nextCameraHold,
                            screenShakeTrigger = if (newExplosions.isNotEmpty() || sabotageShakeTriggered) nowMs else state.screenShakeTrigger,
                            isSprintModeActive = sprintModeNow,
                            remainingSeconds = remaining
                        )
                    }
                    // 2) Baru jadwalkan suara/komentator overtake dengan jeda minimal 1,5 detik & penggabungan burst
                    if (breakingLeaderName != null) {
                        showBreakingBanner("⚡ BREAKING: @$breakingLeaderName MENYALIP KE #1! ⚡")
                    }
                    if (deferredSound != null) {
                        _soundEvents.tryEmit(deferredSound)
                    }
                    if (overtakeToSchedule != null) {
                        scheduleOvertakeCommentary(
                            event = overtakeToSchedule.first,
                            leaderKey = overtakeToSchedule.second,
                            nowMs = nowMs
                        )
                    } else if (deferredNonOvertakeCommentary != null) {
                        emitCommentary(deferredNonOvertakeCommentary)
                    }
                    dispatchObstacleFeedback(
                        sounds = collisionOutcome.sounds,
                        commentaries = collisionOutcome.commentaries,
                        notice = collisionOutcome.notice,
                        nowMs = nowMs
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
        stopRoundTransition()
        stopAutoTapLoop()
        stopCountdown()
        stopTickLoop()
        var eliminatedCount = 0
        var transitionQualifiers: List<RaceParticipant> = emptyList()
        var isTransitionToNextRound = false
        var completedRound = 1

        _state.update { current ->
            val ranked = current.participants.sortedWith(raceRankingComparator)
            val snapshot = computeRenderSnapshot(ranked, RaceStatus.FINISHED)
            val totalLaps = current.settings.totalLaps.coerceAtLeast(1)
            val leaderboard = ranked.mapIndexed { idx, runner ->
                RaceLeaderboardEntry(
                    rank = idx + 1,
                    userKey = runner.userKey,
                    username = runner.username,
                    meters = (runner.progress.coerceIn(0f, 1f) * RACE_TRACK_METERS).roundToInt(),
                    lap = computeCurrentLap(runner.progress, totalLaps),
                    totalLaps = totalLaps,
                    isHost = runner.isHost,
                    avatarUrl = runner.avatarUrl
                )
            }
            completedRound = current.currentRound.coerceIn(1, 3)
            val canAdvanceRound1 = completedRound == 1 && ranked.size >= 2
            val canAdvanceRound2 = completedRound == 2 && ranked.size >= 2
            isTransitionToNextRound = canAdvanceRound1 || canAdvanceRound2

            val advanceLimit = if (completedRound == 1) RACE_ROUND1_ADVANCE_LIMIT else RACE_ROUND2_ADVANCE_LIMIT
            val qualifiers = if (isTransitionToNextRound) ranked.take(advanceLimit) else emptyList()
            transitionQualifiers = qualifiers
            val qualifierKeys = qualifiers.mapTo(HashSet()) { it.userKey }
            val nowMs = System.currentTimeMillis()
            val relegated = if (isTransitionToNextRound && ranked.size > advanceLimit) {
                ranked.drop(advanceLimit).map { runner ->
                    activeRoundLastStateByKey.remove(runner.userKey)
                    runner.copy(
                        progress = 0f,
                        boostRemainingSeconds = 0f,
                        boostMultiplier = 1f,
                        boostKind = 0,
                        crowdBoostRemainingSeconds = 0f,
                        shieldRemainingSeconds = 0f,
                        stunRemainingSeconds = 0f,
                        slowRemainingSeconds = 0f,
                        slowMultiplier = 1f,
                        activeDebuffKind = null,
                        isEliminated = true,
                        currentSpeed = 0f,
                        tapIntensity = 0f,
                        jogCooldownSeconds = 0f,
                        tribuneTapCount = 0,
                        finishOrder = null,
                        finishTimeMs = null,
                        lastActiveTimeMs = nowMs
                    )
                }
            } else {
                emptyList()
            }
            eliminatedCount = relegated.size
            val existingTribuneKeys = current.tribuneSpectators.mapTo(HashSet()) { it.userKey }
            val mergedTribune = (current.tribuneSpectators.filter { it.userKey !in qualifierKeys } +
                relegated.filter { it.userKey !in existingTribuneKeys && it.userKey !in qualifierKeys })
                .sortedByDescending { it.lastActiveTimeMs }
                .take(RACE_MAX_ACTIVE_TRIBUNE_DISPLAY)
            val updatedEverJoined = buildSet {
                addAll(current.everJoinedUsers)
                for (r in ranked) {
                    if (!r.isHost) {
                        val ids = resolveIdentityKeys(r.username, r.uniqueId)
                        addAll(ids)
                        add(r.userKey)
                        usedFreeTicketIds.addAll(ids)
                        usedFreeTicketIds.add(r.userKey)
                    }
                }
            }
            for (r in relegated) {
                if (!r.isHost && r.userKey !in existingTribuneKeys && r.userKey !in qualifierKeys) {
                    writeTribuneProgress(r.username, r.uniqueId, r.userKey, 0)
                }
            }

            val nextPhase = if (isTransitionToNextRound) RaceRoundPhase.ROUND_RESULT else RaceRoundPhase.FINAL_PODIUM
            val bannerTitle = when {
                canAdvanceRound1 -> "10 BESAR LOLOS KE RONDE 2!"
                canAdvanceRound2 -> "5 BESAR MENUJU FINAL!"
                else -> null
            }
            val bannerSubtitle = when {
                canAdvanceRound1 -> if (eliminatedCount > 0) {
                    "${qualifiers.size} pelari lanjut ke Semifinal • $eliminatedCount pindah ke Tribun"
                } else {
                    "${qualifiers.size} pelari lanjut ke Semifinal (Ronde 2)!"
                }
                canAdvanceRound2 -> if (eliminatedCount > 0) {
                    "${qualifiers.size} pelari menuju Final • $eliminatedCount pindah ke Tribun"
                } else {
                    "${qualifiers.size} pelari bertarung di Final Penentuan (Ronde 3)!"
                }
                else -> null
            }

            val finalResults = if (!isTransitionToNextRound && ranked.isNotEmpty()) {
                val winnerKey = ranked.first().userKey
                val nextStreak = (winStreakByKey[winnerKey] ?: 0) + 1
                winStreakByKey.clear()
                winStreakByKey[winnerKey] = nextStreak
                ranked.map { runner ->
                    runner.copy(winStreak = if (runner.userKey == winnerKey) nextStreak else 0)
                }
            } else {
                ranked.map { runner ->
                    runner.copy(winStreak = winStreakByKey[runner.userKey] ?: runner.winStreak)
                }
            }
            val finalLeaderboard = leaderboard.map { entry ->
                entry.copy(winStreak = winStreakByKey[entry.userKey] ?: 0)
            }

            current.copy(
                status = RaceStatus.FINISHED,
                roundPhase = nextPhase,
                roundResultBannerTitle = bannerTitle,
                roundResultBannerSubtitle = bannerSubtitle,
                roundResultQualifiers = qualifiers,
                roundResultCountdownSec = if (isTransitionToNextRound) ROUND_TRANSITION_SECONDS else 0,
                countdownLabel = null,
                isAutoTapTestEnabled = false,
                results = finalResults,
                top10Participants = snapshot.top10,
                trailingDotSamples = snapshot.trailingDots,
                trailingRunnerCount = snapshot.trailingCount,
                leaderboardSnapshot = finalLeaderboard,
                tribuneSpectators = mergedTribune,
                everJoinedUsers = updatedEverJoined,
                activeRockets = emptyList(),
                activeExplosions = emptyList(),
                activeSabotages = emptyList(),
                trackObstacles = emptyList(),
                rocketBoomBanner = null,
                breakingBannerText = null,
                isSprintModeActive = false,
                remainingSeconds = if (ranked.any { it.finishOrder != null }) {
                    current.remainingSeconds
                } else {
                    0
                }
            )
        }
        boomBannerJob?.cancel()
        breakingBannerJob?.cancel()
        val winner = _state.value.results.firstOrNull()?.username
        _soundEvents.tryEmit(RaceSoundEvent.RaceFinished)

        if (isTransitionToNextRound && transitionQualifiers.isNotEmpty()) {
            val nextRound = completedRound + 1
            if (!winner.isNullOrBlank()) {
                emitCommentary(
                    RaceCommentaryEvent.RoundResult(
                        completedRound = completedRound,
                        nextRound = nextRound,
                        qualifierCount = transitionQualifiers.size,
                        leaderName = winner,
                        eliminatedCount = eliminatedCount
                    )
                )
            }
            val noticeText = if (completedRound == 1) {
                "RONDE 1 SELESAI! ${transitionQualifiers.size} besar lolos ke Semifinal!"
            } else {
                "SEMIFINAL SELESAI! ${transitionQualifiers.size} besar melaju ke Final!"
            }
            showNotice(noticeText)

            roundTransitionJob = scope.launch {
                for (sec in ROUND_TRANSITION_SECONDS downTo 1) {
                    if (_state.value.roundPhase != RaceRoundPhase.ROUND_RESULT) return@launch
                    _state.update { it.copy(roundResultCountdownSec = sec) }
                    delay(1000L)
                }
                if (_state.value.roundPhase == RaceRoundPhase.ROUND_RESULT) {
                    advanceToNextKnockoutRound(
                        nextRound = nextRound,
                        qualifiers = transitionQualifiers
                    )
                }
            }
        } else {
            if (!winner.isNullOrBlank()) {
                emitCommentary(RaceCommentaryEvent.RaceFinished(winnerName = winner, eliminatedCount = eliminatedCount))
            }
            val noticeText = if (winner != null) {
                "🏆 FINAL SELESAI! Juara 1: @$winner • Turnamen segera kembali ke Ronde 1!"
            } else {
                "Waktu habis! Lomba selesai"
            }
            showNotice(noticeText)
        }
    }

    private fun buildLeaderboardSnapshot(
        participants: List<RaceParticipant>,
        status: RaceStatus,
        totalLaps: Int = _state.value.settings.totalLaps
    ): List<RaceLeaderboardEntry> {
        if (participants.isEmpty()) return emptyList()
        val safeLaps = totalLaps.coerceAtLeast(1)
        val ordered = if (status == RaceStatus.RUNNING || status == RaceStatus.FINISHED) {
            participants.sortedWith(raceRankingComparator)
        } else {
            participants
        }
        return ordered.mapIndexed { idx, runner ->
            RaceLeaderboardEntry(
                rank = idx + 1,
                userKey = runner.userKey,
                username = runner.username,
                meters = (runner.progress.coerceIn(0f, 1f) * RACE_TRACK_METERS).roundToInt(),
                lap = computeCurrentLap(runner.progress, safeLaps),
                totalLaps = safeLaps,
                isHost = runner.isHost,
                avatarUrl = runner.avatarUrl,
                winStreak = winStreakByKey[runner.userKey] ?: runner.winStreak
            )
        }
    }

    private fun refreshParticipantIdentityIfBetter(
        key: String,
        cleanName: String,
        uniqueId: String,
        avatarUrl: String,
        touchActivityMs: Long? = null
    ) {
        val normUid = normalizeRaceUserKey(uniqueId)
        val hasRealName = cleanName.isNotBlank() && !cleanName.equals("Penonton", ignoreCase = true)
        val hasRealAvatar = avatarUrl.isNotBlank()
        if (!hasRealName && !hasRealAvatar && touchActivityMs == null) return
        _state.update { state ->
            upgradeExistingIdentityInState(state, key, cleanName, normUid, avatarUrl, touchActivityMs)
        }
    }

    private fun upgradeExistingIdentityInState(
        state: RaceGameUiState,
        key: String,
        cleanName: String,
        normUid: String,
        incomingAvatar: String,
        touchActivityMs: Long? = null
    ): RaceGameUiState {
        val incomingNameIsReal = cleanName.isNotBlank() && !cleanName.equals("Penonton", ignoreCase = true)
        val incomingAvatarClean = incomingAvatar.trim()

        fun upgradeRunner(runner: RaceParticipant): RaceParticipant {
            if (!matchesRunnerIdentity(runner, key, cleanName, normUid)) return runner
            val currentNameIsPlaceholder = runner.username.isBlank() ||
                runner.username.equals("Penonton", ignoreCase = true)
            val currentAvatarIsPlaceholder = runner.avatarUrl.isBlank() ||
                runner.avatarUrl.contains("dicebear.com", ignoreCase = true)
            val nextName = if (currentNameIsPlaceholder && incomingNameIsReal) cleanName else runner.username
            val nextAvatar = if (incomingAvatarClean.isNotBlank() &&
                (currentAvatarIsPlaceholder || (!incomingAvatarClean.contains("dicebear.com", ignoreCase = true) && runner.avatarUrl != incomingAvatarClean))
            ) {
                incomingAvatarClean
            } else {
                runner.avatarUrl
            }
            val nextUid = if (runner.uniqueId.isBlank() && normUid.isNotBlank()) normUid else runner.uniqueId
            val nextActive = if (touchActivityMs != null && touchActivityMs > runner.lastActiveTimeMs) {
                touchActivityMs
            } else {
                runner.lastActiveTimeMs
            }
            return if (nextName != runner.username ||
                nextAvatar != runner.avatarUrl ||
                nextUid != runner.uniqueId ||
                nextActive != runner.lastActiveTimeMs
            ) {
                runner.copy(
                    username = nextName,
                    avatarUrl = nextAvatar,
                    uniqueId = nextUid,
                    lastActiveTimeMs = nextActive
                )
            } else {
                runner
            }
        }

        var identityOrDisplayChanged = false
        var activityOnlyChanged = false
        val nextParticipants = state.participants.map { old ->
            val upgraded = upgradeRunner(old)
            if (upgraded !== old) {
                if (upgraded.username != old.username || upgraded.avatarUrl != old.avatarUrl) {
                    identityOrDisplayChanged = true
                } else {
                    activityOnlyChanged = true
                }
            }
            upgraded
        }
        val nextQueue = state.waitingQueue.map { old ->
            val upgraded = upgradeRunner(old)
            if (upgraded !== old) {
                if (upgraded.username != old.username || upgraded.avatarUrl != old.avatarUrl) {
                    identityOrDisplayChanged = true
                } else {
                    activityOnlyChanged = true
                }
            }
            upgraded
        }
        val nextTribune = state.tribuneSpectators.map { old ->
            val upgraded = upgradeRunner(old)
            if (upgraded !== old) {
                if (upgraded.username != old.username || upgraded.avatarUrl != old.avatarUrl) {
                    identityOrDisplayChanged = true
                } else {
                    activityOnlyChanged = true
                }
            }
            upgraded
        }
        if (!identityOrDisplayChanged && !activityOnlyChanged) return state
        if (!identityOrDisplayChanged) {
            return state.copy(
                participants = nextParticipants,
                waitingQueue = nextQueue,
                tribuneSpectators = nextTribune
            )
        }
        val snapshot = computeRenderSnapshot(nextParticipants, state.status)
        val nextLeaderboard = if (state.settings.showLeaderboardTicker) {
            buildLeaderboardSnapshot(nextParticipants, state.status)
        } else {
            state.leaderboardSnapshot
        }
        return state.copy(
            participants = nextParticipants,
            waitingQueue = nextQueue,
            tribuneSpectators = nextTribune,
            top10Participants = snapshot.top10,
            trailingDotSamples = snapshot.trailingDots,
            trailingRunnerCount = snapshot.trailingCount,
            leaderboardSnapshot = nextLeaderboard
        )
    }

    /**
     * Pisahkan logika dan render: ambil HANYA Top 10 secara O(N) tanpa sort penuh,
     * dan sampel maksimal [RACE_MAX_TRAILING_DOTS] titik untuk peserta di luar Top 10.
     */
    private fun computeRenderSnapshot(
        participants: List<RaceParticipant>,
        status: RaceStatus
    ): TrackRenderSnapshot {
        val total = participants.size
        if (total == 0) {
            return TrackRenderSnapshot(emptyList(), emptyList(), 0)
        }

        if (status == RaceStatus.LOBBY || status == RaceStatus.COUNTDOWN) {
            val top = if (total > RACE_TOP_RENDER_LIMIT) {
                participants.take(RACE_TOP_RENDER_LIMIT)
            } else {
                participants
            }
            val trailingCount = (total - top.size).coerceAtLeast(0)
            val dots = if (trailingCount > 0) {
                sampleTrailingDots(participants, startIndex = top.size, maxSamples = RACE_MAX_TRAILING_DOTS)
            } else {
                emptyList()
            }
            return TrackRenderSnapshot(top, dots, trailingCount)
        }

        if (total <= RACE_TOP_RENDER_LIMIT) {
            return TrackRenderSnapshot(
                top10 = participants.sortedWith(raceRankingComparator),
                trailingDots = emptyList(),
                trailingCount = 0
            )
        }

        // Seleksi O(N) untuk Top 10 menggunakan buffer kecil
        val topBuffer = ArrayList<RaceParticipant>(RACE_TOP_RENDER_LIMIT + 1)
        val topKeys = HashSet<String>(RACE_TOP_RENDER_LIMIT * 2)
        for (runner in participants) {
            var insertIdx = -1
            for (i in 0 until topBuffer.size) {
                if (raceRankingComparator.compare(runner, topBuffer[i]) < 0) {
                    insertIdx = i
                    break
                }
            }
            if (insertIdx >= 0) {
                topBuffer.add(insertIdx, runner)
                if (topBuffer.size > RACE_TOP_RENDER_LIMIT) {
                    topBuffer.removeAt(RACE_TOP_RENDER_LIMIT)
                }
            } else if (topBuffer.size < RACE_TOP_RENDER_LIMIT) {
                topBuffer.add(runner)
            }
        }
        for (r in topBuffer) topKeys.add(r.userKey)

        val trailingCount = (total - topBuffer.size).coerceAtLeast(0)
        val dots = ArrayList<TrailingDotSample>(minOf(trailingCount, RACE_MAX_TRAILING_DOTS))
        if (trailingCount > 0) {
            val stride = (trailingCount.toFloat() / RACE_MAX_TRAILING_DOTS).coerceAtLeast(1f)
            var seenTrailing = 0
            var nextSampleThreshold = 0f
            for (runner in participants) {
                if (topKeys.contains(runner.userKey)) continue
                if (seenTrailing.toFloat() >= nextSampleThreshold && dots.size < RACE_MAX_TRAILING_DOTS) {
                    dots.add(TrailingDotSample(progress = runner.progress, colorHex = runner.colorHex))
                    nextSampleThreshold += stride
                }
                seenTrailing++
            }
        }

        return TrackRenderSnapshot(
            top10 = topBuffer,
            trailingDots = dots,
            trailingCount = trailingCount
        )
    }

    private fun sampleTrailingDots(
        participants: List<RaceParticipant>,
        startIndex: Int,
        maxSamples: Int
    ): List<TrailingDotSample> {
        val trailingCount = (participants.size - startIndex).coerceAtLeast(0)
        if (trailingCount == 0) return emptyList()
        val dots = ArrayList<TrailingDotSample>(minOf(trailingCount, maxSamples))
        val stride = (trailingCount.toFloat() / maxSamples).coerceAtLeast(1f)
        var offset = 0f
        while (offset < trailingCount && dots.size < maxSamples) {
            val p = participants[(startIndex + offset.toInt()).coerceAtMost(participants.lastIndex)]
            dots.add(TrailingDotSample(progress = p.progress, colorHex = p.colorHex))
            offset += stride
        }
        return dots
    }

    private data class TrackRenderSnapshot(
        val top10: List<RaceParticipant>,
        val trailingDots: List<TrailingDotSample>,
        val trailingCount: Int
    )

    private val raceRankingComparator = compareBy<RaceParticipant> { it.finishOrder ?: Int.MAX_VALUE }
        .thenBy { it.finishTimeMs ?: Long.MAX_VALUE }
        .thenByDescending { it.progress }
        .thenByDescending { it.totalLikes }
        .thenBy { it.laneIndex }

    private fun stopCountdown() {
        countdownJob?.cancel()
        countdownJob = null
    }

    private fun stopTickLoop() {
        tickJob?.cancel()
        tickJob = null
    }

    private fun stopRoundTransition() {
        roundTransitionJob?.cancel()
        roundTransitionJob = null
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
        val activeRunners = current.participants.filter { !it.isFinished }
        val pool = activeRunners.ifEmpty { current.participants }
        val target = pool[simRunnerIndex % pool.size]
        simRunnerIndex++
        onLike(target.username, 10, target.avatarUrl, target.uniqueId)
        showNotice("@${target.username} tap-tap +10 likes!")
    }

    fun simulateFinishRace() {
        val current = _state.value
        if (current.participants.isEmpty()) {
            showNotice("Tambahkan peserta dulu untuk mengetes Papan Pemenang!")
            return
        }
        if (current.status == RaceStatus.FINISHED) return
        val leaderIdx = current.participants.indices.maxByOrNull { current.participants[it].progress } ?: 0
        val nowElapsed = (System.currentTimeMillis() - raceStartElapsedMs).coerceAtLeast(1000L)
        _state.update { state ->
            val updated = state.participants.toMutableList()
            val leader = updated[leaderIdx]
            if (!leader.isFinished) {
                updated[leaderIdx] = leader.copy(
                    progress = 1f,
                    currentSpeed = 0f,
                    tapIntensity = 0f,
                    jogCooldownSeconds = 0f,
                    finishOrder = nextFinishOrder++,
                    finishTimeMs = nowElapsed
                )
            }
            val snapshot = computeRenderSnapshot(updated, state.status)
            state.copy(
                participants = updated,
                top10Participants = snapshot.top10,
                trailingDotSamples = snapshot.trailingDots,
                trailingRunnerCount = snapshot.trailingCount
            )
        }
        finishRace()
    }

    fun toggleAutoTapTest() {
        val enable = !_state.value.isAutoTapTestEnabled
        _state.update { it.copy(isAutoTapTestEnabled = enable) }
        if (enable) {
            if (_state.value.status == RaceStatus.RUNNING) {
                startAutoTapLoop()
                showNotice("Auto-Tap Tes AKTIF! Semua pelari saling menyalip!")
            } else {
                showNotice("Auto-Tap siap! Tambahkan peserta & klik Mulai Lomba")
            }
        } else {
            stopAutoTapLoop()
            showNotice("Auto-Tap Tes dimatikan")
        }
    }

    private fun startAutoTapLoop() {
        stopAutoTapLoop()
        autoTapJob = scope.launch {
            while (_state.value.isAutoTapTestEnabled && _state.value.status == RaceStatus.RUNNING) {
                val runners = _state.value.participants.filter { !it.isFinished }
                if (runners.isNotEmpty()) {
                    // Pilih beberapa peserta acak per siklus supaya semua pelari berlomba & saling menyalip
                    val tapsPerCycle = minOf(runners.size, (2..5).random())
                    val picked = runners.shuffled().take(tapsPerCycle)
                    picked.forEach { target ->
                        onLike(target.username, (2..8).random())
                    }
                }
                delay(AUTO_TAP_INTERVAL_MS)
            }
        }
    }

    private fun stopAutoTapLoop() {
        autoTapJob?.cancel()
        autoTapJob = null
    }

    private fun showBoomBanner(message: String) {
        boomBannerJob?.cancel()
        _state.update { it.copy(rocketBoomBanner = message) }
        boomBannerJob = scope.launch {
            delay(BOOM_BANNER_DURATION_MS)
            _state.update { current ->
                if (current.rocketBoomBanner == message) current.copy(rocketBoomBanner = null) else current
            }
        }
    }

    private fun startInactivityCleanupLoop() {
        inactivityCleanupJob?.cancel()
        inactivityCleanupJob = scope.launch {
            while (true) {
                delay(INACTIVITY_SWEEP_INTERVAL_MS)
                pruneInactiveViewers(System.currentTimeMillis())
            }
        }
    }

    internal fun pruneInactiveViewers(nowMs: Long = System.currentTimeMillis()) {
        _state.update { state ->
            val isLobbyRound1 = state.status == RaceStatus.LOBBY &&
                state.currentRound == 1 &&
                state.roundPhase == RaceRoundPhase.RACING
            if (!isLobbyRound1) {
                // Jangan hapus peserta lintasan, antrean, atau tribun selama perlombaan / ronde aktif berlangsung
                return@update state
            }
            val timedOutLobbyKeys = mutableSetOf<String>()
            val nextParticipants = state.participants.filter { p ->
                val keep = p.isHost || (nowMs - p.lastActiveTimeMs) < RACE_INACTIVITY_TIMEOUT_MS
                if (!keep) {
                    timedOutLobbyKeys.add(p.userKey)
                    timedOutLobbyKeys.addAll(resolveIdentityKeys(p.username, p.uniqueId))
                }
                keep
            }
            val nextWaitingQueue = state.waitingQueue.filter { p ->
                val keep = p.isHost || (nowMs - p.lastActiveTimeMs) < RACE_INACTIVITY_TIMEOUT_MS
                if (!keep) {
                    timedOutLobbyKeys.add(p.userKey)
                    timedOutLobbyKeys.addAll(resolveIdentityKeys(p.username, p.uniqueId))
                }
                keep
            }
            val activeTribune = state.tribuneSpectators
                .filter { !it.isHost && (nowMs - it.lastActiveTimeMs) < RACE_INACTIVITY_TIMEOUT_MS }
                .sortedByDescending { it.lastActiveTimeMs }
                .take(RACE_MAX_ACTIVE_TRIBUNE_DISPLAY)

            val participantsChanged = nextParticipants.size != state.participants.size
            val queueChanged = nextWaitingQueue.size != state.waitingQueue.size
            val tribuneChanged = activeTribune.size != state.tribuneSpectators.size
            if (!participantsChanged && !queueChanged && !tribuneChanged) return@update state

            // Jangan blacklist penonton yang terkena timeout di LOBBY agar langsung masuk lagi saat aktif kembali
            if (timedOutLobbyKeys.isNotEmpty()) {
                usedFreeTicketIds.removeAll(timedOutLobbyKeys)
            }
            val updatedEverJoined = if (timedOutLobbyKeys.isNotEmpty()) {
                state.everJoinedUsers - timedOutLobbyKeys
            } else {
                state.everJoinedUsers
            }
            val snapshot = if (participantsChanged) {
                computeRenderSnapshot(nextParticipants, state.status)
            } else {
                null
            }
            val nextLeaderboard = if (participantsChanged && state.settings.showLeaderboardTicker) {
                buildLeaderboardSnapshot(nextParticipants, state.status, state.settings.totalLaps)
            } else {
                state.leaderboardSnapshot
            }
            state.copy(
                participants = nextParticipants,
                waitingQueue = nextWaitingQueue,
                tribuneSpectators = activeTribune,
                everJoinedUsers = updatedEverJoined,
                top10Participants = snapshot?.top10 ?: state.top10Participants,
                trailingDotSamples = snapshot?.trailingDots ?: state.trailingDotSamples,
                trailingRunnerCount = snapshot?.trailingCount ?: state.trailingRunnerCount,
                leaderboardSnapshot = nextLeaderboard
            )
        }
    }

    private fun scheduleOvertakeCommentary(
        event: RaceCommentaryEvent,
        leaderKey: String,
        nowMs: Long
    ) {
        // Gabungkan event salip-menyalip beruntun ke pemegang posisi terbaru setelah jeda visual 1,5 detik
        if (pendingOvertakeJob?.isActive == true) {
            pendingOvertakeEvent = event
            pendingOvertakeLeaderKey = leaderKey
            return
        }
        val elapsedSinceLast = nowMs - lastOvertakeCommentaryMs
        if (lastOvertakeCommentaryMs > 0L && elapsedSinceLast < OVERTAKE_COMMENTARY_COOLDOWN_MS) {
            return
        }
        pendingOvertakeEvent = event
        pendingOvertakeLeaderKey = leaderKey
        pendingOvertakeJob = scope.launch {
            delay(OVERTAKE_VISUAL_SYNC_DELAY_MS)
            val latestEvent = pendingOvertakeEvent
            val latestKey = pendingOvertakeLeaderKey
            pendingOvertakeEvent = null
            pendingOvertakeLeaderKey = null
            val currentState = _state.value
            if (currentState.status != RaceStatus.RUNNING || latestEvent == null) return@launch
            val currentLeader = currentState.top10Participants.firstOrNull()
            val finalEvent = if (latestKey != null && currentLeader != null && currentLeader.userKey != latestKey) {
                if (currentLeader.isHost) {
                    RaceCommentaryEvent.HostLeading
                } else {
                    RaceCommentaryEvent.LeaderOvertake(currentLeader.username)
                }
            } else {
                latestEvent
            }
            lastOvertakeCommentaryMs = System.currentTimeMillis()
            emitCommentary(finalEvent)
        }
    }

    fun clear() {
        stopRoundTransition()
        stopAutoTapLoop()
        stopCountdown()
        stopTickLoop()
        inactivityCleanupJob?.cancel()
        inactivityCleanupJob = null
        pendingOvertakeJob?.cancel()
        pendingOvertakeJob = null
        pendingOvertakeEvent = null
        pendingOvertakeLeaderKey = null
        noticeJob?.cancel()
        boomBannerJob?.cancel()
        breakingBannerJob?.cancel()
    }

    private fun handleChatSabotage(
        senderKey: String,
        senderName: String,
        rawComment: String,
        kind: SabotageEffectKind,
        nowMs: Long
    ) {
        val lastAt = lastSabotageByKindMs[kind] ?: 0L
        if (nowMs - lastAt < SABOTAGE_COOLDOWN_MS) return

        val stateSnapshot = _state.value
        if (stateSnapshot.status != RaceStatus.RUNNING || stateSnapshot.participants.isEmpty()) return
        // Batasi maksimal 1 efek aktif per jenis agar tetap ringan 60fps
        if (stateSnapshot.activeSabotages.any { it.kind == kind }) return

        val sortedStandings = stateSnapshot.participants.sortedWith(raceRankingComparator)
        val activeRunners = sortedStandings.filter { !it.isFinished }
        if (activeRunners.isEmpty()) return
        val mentionMatch = Regex("""@([A-Za-z0-9_.]+)""").find(rawComment)?.groupValues?.getOrNull(1)?.lowercase()
        val rankMatch = Regex("""\b([1-9]\d?)\b""").find(rawComment)?.groupValues?.getOrNull(1)?.toIntOrNull()

        val target = when {
            !mentionMatch.isNullOrBlank() -> activeRunners.firstOrNull {
                it.username.removePrefix("@").lowercase().contains(mentionMatch) ||
                    it.uniqueId.lowercase().contains(mentionMatch)
            } ?: activeRunners.random()
            rankMatch != null && rankMatch in 1..sortedStandings.size && !sortedStandings[rankMatch - 1].isFinished ->
                sortedStandings[rankMatch - 1]
            else -> activeRunners.random()
        }

        lastSabotageByKindMs[kind] = nowMs

        val effect = ActiveSabotageEffect(
            kind = kind,
            senderName = senderName,
            targetUserKey = target.userKey,
            targetUsername = target.username.removePrefix("@"),
            targetLaneIndex = target.laneIndex,
            targetProgress = target.progress,
            progress = 0f,
            impactTriggered = false
        )

        _state.update { cur ->
            val capped = (cur.activeSabotages + effect).takeLast(MAX_CONCURRENT_SABOTAGES)
            cur.copy(activeSabotages = capped)
        }

        val (icon, verb) = when (kind) {
            SabotageEffectKind.BOMB -> "💣" to "melempar BOM ke"
            SabotageEffectKind.LIGHTNING -> "⚡" to "menyambar PETIR ke"
            SabotageEffectKind.BANANA -> "🍌" to "melempar KULIT PISANG ke"
            SabotageEffectKind.ICE -> "🧊" to "membekukan dengan ES"
            SabotageEffectKind.WIND -> "💨" to "meniup ANGIN TOPAN ke"
            SabotageEffectKind.MUD -> "💩" to "mencipratkan LUMPUR ke"
            SabotageEffectKind.ROCK -> "🪨" to "menjatuhkan BATU ke"
            SabotageEffectKind.GLUE -> "🧴" to "menumpahkan LEM ke"
            SabotageEffectKind.SMOKE -> "🌫️" to "melempar BOM ASAP ke"
            SabotageEffectKind.HAMMER -> "🔨" to "menggeplak PALU ke"
        }
        showNotice("$icon @$senderName $verb @${target.username.removePrefix("@")}!")
    }

    private fun showBreakingBanner(text: String) {
        breakingBannerJob?.cancel()
        _state.update { it.copy(breakingBannerText = text) }
        breakingBannerJob = scope.launch {
            delay(BREAKING_BANNER_DURATION_MS)
            _state.update { current ->
                if (current.breakingBannerText == text) {
                    current.copy(breakingBannerText = null)
                } else {
                    current
                }
            }
        }
    }

    private data class ObstacleCollisionOutcome(
        val participants: List<RaceParticipant>,
        val obstacles: List<TrackObstacle>,
        val sounds: List<RaceSoundEvent>,
        val commentaries: List<RaceCommentaryEvent>,
        val notice: String?
    )

    private fun generateTrackObstacles(participants: List<RaceParticipant>): List<TrackObstacle> {
        val occupiedLanes = participants
            .map { it.laneIndex.mod(RACE_VISIBLE_LANES) }
            .distinct()
            .ifEmpty { listOf(0) }
        val allLanes = (0 until RACE_VISIBLE_LANES).toList()
        val result = mutableListOf<TrackObstacle>()

        // 1. Mystery Box (?) tiap ~300m-380m sepanjang lintasan 2000m (mulai ~310m hingga ~1840m)
        var boxCursor = (300..360).random().toFloat()
        while (boxCursor <= 1850f) {
            val primaryLane = occupiedLanes.random()
            result += TrackObstacle(
                kind = TrackObstacleKind.MYSTERY_BOX,
                distanceMeters = boxCursor,
                laneIndex = primaryLane
            )
            // Tambahkan 1 kotak lagi di jalur berbeda agar aksi rebutan Mystery Box makin ramai
            val secondaryPool = allLanes.filter { it != primaryLane }
            val secondaryLane = if (secondaryPool.isNotEmpty()) secondaryPool.random() else primaryLane
            val secondaryOffset = (-16..18).random().toFloat()
            result += TrackObstacle(
                kind = TrackObstacleKind.MYSTERY_BOX,
                distanceMeters = (boxCursor + secondaryOffset).coerceIn(220f, 1880f),
                laneIndex = secondaryLane
            )
            boxCursor += (300..380).random().toFloat()
        }

        // 2. Jebakan Kulit Pisang & Genangan Lumpur di jalur lintasan (220m..1880m)
        var trapCursor = (210..270).random().toFloat()
        var trapToggle = false
        while (trapCursor <= 1880f) {
            val preferredPool = if (Random.nextFloat() < 0.70f) occupiedLanes else allLanes
            val chosenLane = preferredPool.random()
            val tooCloseToExisting = result.any { existing ->
                existing.laneIndex == chosenLane &&
                    kotlin.math.abs(existing.distanceMeters - trapCursor) < 55f
            }
            if (!tooCloseToExisting) {
                trapToggle = !trapToggle
                result += TrackObstacle(
                    kind = if (trapToggle) TrackObstacleKind.BANANA_PEEL else TrackObstacleKind.MUD_PUDDLE,
                    distanceMeters = trapCursor,
                    laneIndex = chosenLane
                )
            }
            trapCursor += (175..245).random().toFloat()
        }

        return result.sortedBy { it.distanceMeters }
    }

    private fun resolveTrackObstacleCollisions(
        participants: List<RaceParticipant>,
        prevMetersByKey: Map<String, Float>,
        obstacles: List<TrackObstacle>,
        targetOnlyKey: String? = null
    ): ObstacleCollisionOutcome {
        if (obstacles.isEmpty() || obstacles.none { !it.isConsumed }) {
            return ObstacleCollisionOutcome(participants, obstacles, emptyList(), emptyList(), null)
        }
        val updatedParticipants = participants.toMutableList()
        val updatedObstacles = obstacles.toMutableList()
        val sounds = mutableListOf<RaceSoundEvent>()
        val commentaries = mutableListOf<RaceCommentaryEvent>()
        var latestNotice: String? = null

        for (pIdx in updatedParticipants.indices) {
            var runner = updatedParticipants[pIdx]
            if (targetOnlyKey != null && runner.userKey != targetOnlyKey) continue
            if (runner.isFinished || runner.isStunned) continue

            val runnerLane = runner.laneIndex.mod(RACE_VISIBLE_LANES)
            val prevM = prevMetersByKey[runner.userKey] ?: (runner.progress * RACE_TRACK_METERS)
            val curM = runner.progress * RACE_TRACK_METERS
            val minM = minOf(prevM, curM) - OBSTACLE_HIT_HALF_WIDTH_METERS
            val maxM = maxOf(prevM, curM) + OBSTACLE_HIT_HALF_WIDTH_METERS

            for (oIdx in updatedObstacles.indices) {
                val obs = updatedObstacles[oIdx]
                if (obs.isConsumed || obs.laneIndex != runnerLane) continue
                if (obs.distanceMeters !in minM..maxM) continue

                updatedObstacles[oIdx] = obs.copy(isConsumed = true)
                when (obs.kind) {
                    TrackObstacleKind.MYSTERY_BOX -> {
                        val roll = Random.nextFloat()
                        val effectKind = when {
                            roll < 0.40f -> MysteryBoxEffectKind.TURBO_BOOST
                            roll < 0.72f -> MysteryBoxEffectKind.SHIELD
                            else -> MysteryBoxEffectKind.SLIP
                        }
                        when (effectKind) {
                            MysteryBoxEffectKind.TURBO_BOOST -> {
                                runner = runner.copy(
                                    boostRemainingSeconds = maxOf(runner.boostRemainingSeconds, 3.0f),
                                    boostMultiplier = maxOf(runner.boostMultiplier, 2.0f),
                                    boostKind = maxOf(runner.boostKind, 2),
                                    stunRemainingSeconds = 0f,
                                    effectPopupText = "⚡ TURBO 2x (3d)!",
                                    effectPopupKind = RunnerEffectPopupKind.TURBO,
                                    effectPopupRemainingSeconds = 2.2f
                                )
                                sounds += RaceSoundEvent.MysteryBoxPickup
                                commentaries += RaceCommentaryEvent.MysteryBoxEffect(
                                    runnerName = runner.username,
                                    effectKind = MysteryBoxEffectKind.TURBO_BOOST
                                )
                                latestNotice = "🎁 @${runner.username.removePrefix("@")} buka Mystery Box → ⚡ TURBO 2x selama 3 detik!"
                            }
                            MysteryBoxEffectKind.SHIELD -> {
                                runner = runner.copy(
                                    shieldRemainingSeconds = maxOf(runner.shieldRemainingSeconds, 8.0f),
                                    effectPopupText = "🛡️ PERISAI!",
                                    effectPopupKind = RunnerEffectPopupKind.SHIELD,
                                    effectPopupRemainingSeconds = 2.2f
                                )
                                sounds += RaceSoundEvent.MysteryBoxPickup
                                commentaries += RaceCommentaryEvent.MysteryBoxEffect(
                                    runnerName = runner.username,
                                    effectKind = MysteryBoxEffectKind.SHIELD
                                )
                                latestNotice = "🎁 @${runner.username.removePrefix("@")} buka Mystery Box → 🛡️ PERISAI kebal 1x bom/petir!"
                            }
                            MysteryBoxEffectKind.SLIP -> {
                                if (runner.isShielded) {
                                    runner = runner.copy(
                                        shieldRemainingSeconds = 0f,
                                        effectPopupText = "🛡️ KEBAL!",
                                        effectPopupKind = RunnerEffectPopupKind.SHIELD,
                                        effectPopupRemainingSeconds = 1.6f
                                    )
                                    latestNotice = "🛡️ @${runner.username.removePrefix("@")} kebal keseleo Mystery Box!"
                                } else {
                                    runner = runner.copy(
                                        stunRemainingSeconds = maxOf(runner.stunRemainingSeconds, 2.0f),
                                        boostRemainingSeconds = 0f,
                                        boostMultiplier = 1f,
                                        boostKind = 0,
                                        crowdBoostRemainingSeconds = 0f,
                                        currentSpeed = 0f,
                                        tapIntensity = 0f,
                                        jogCooldownSeconds = 0f,
                                        effectPopupText = "💫 KESELEO!",
                                        effectPopupKind = RunnerEffectPopupKind.SLIP,
                                        effectPopupRemainingSeconds = 2.0f
                                    )
                                    sounds += RaceSoundEvent.ObstacleSlip
                                    commentaries += RaceCommentaryEvent.MysteryBoxEffect(
                                        runnerName = runner.username,
                                        effectKind = MysteryBoxEffectKind.SLIP
                                    )
                                    latestNotice = "🎁 @${runner.username.removePrefix("@")} kena ZONK Mystery Box → 💫 Keseleo 2 detik!"
                                    break
                                }
                            }
                        }
                    }
                    TrackObstacleKind.BANANA_PEEL,
                    TrackObstacleKind.MUD_PUDDLE -> {
                        if (runner.isShielded) {
                            runner = runner.copy(
                                effectPopupText = "🛡️ KEBAL!",
                                effectPopupKind = RunnerEffectPopupKind.SHIELD,
                                effectPopupRemainingSeconds = 1.6f
                            )
                            latestNotice = "🛡️ @${runner.username.removePrefix("@")} kebal jebakan berkat Perisai!"
                        } else {
                            val popupLabel = if (obs.kind == TrackObstacleKind.BANANA_PEEL) {
                                "🍌 TERPELESET!"
                            } else {
                                "🟤 KENA LUMPUR!"
                            }
                            runner = runner.copy(
                                stunRemainingSeconds = maxOf(runner.stunRemainingSeconds, OBSTACLE_SLIP_DURATION_SEC),
                                boostRemainingSeconds = 0f,
                                boostMultiplier = 1f,
                                boostKind = 0,
                                crowdBoostRemainingSeconds = 0f,
                                currentSpeed = 0f,
                                tapIntensity = 0f,
                                jogCooldownSeconds = 0f,
                                effectPopupText = popupLabel,
                                effectPopupKind = RunnerEffectPopupKind.SLIP,
                                effectPopupRemainingSeconds = 1.8f
                            )
                            sounds += RaceSoundEvent.ObstacleSlip
                            commentaries += RaceCommentaryEvent.ObstacleSlip(
                                runnerName = runner.username,
                                obstacleKind = obs.kind
                            )
                            latestNotice = if (obs.kind == TrackObstacleKind.BANANA_PEEL) {
                                "🍌 @${runner.username.removePrefix("@")} menginjak kulit pisang & terpeleset!"
                            } else {
                                "🟤 @${runner.username.removePrefix("@")} kena genangan lumpur & melambat!"
                            }
                            break
                        }
                    }
                }
            }
            updatedParticipants[pIdx] = runner
        }

        return ObstacleCollisionOutcome(
            participants = updatedParticipants,
            obstacles = updatedObstacles,
            sounds = sounds,
            commentaries = commentaries,
            notice = latestNotice
        )
    }

    private fun dispatchObstacleFeedback(
        sounds: List<RaceSoundEvent>,
        commentaries: List<RaceCommentaryEvent>,
        notice: String?,
        nowMs: Long
    ) {
        if (sounds.isNotEmpty()) {
            sounds.distinct().forEach { _soundEvents.tryEmit(it) }
        }
        if (commentaries.isNotEmpty() && nowMs - lastObstacleCommentaryMs >= OBSTACLE_COMMENTARY_COOLDOWN_MS) {
            val priorityEvent = commentaries.firstOrNull {
                it is RaceCommentaryEvent.MysteryBoxEffect &&
                    it.effectKind != MysteryBoxEffectKind.SLIP
            } ?: commentaries.first()
            lastObstacleCommentaryMs = nowMs
            emitCommentary(priorityEvent)
        }
        if (!notice.isNullOrBlank() && nowMs - lastObstacleNoticeMs >= OBSTACLE_NOTICE_COOLDOWN_MS) {
            lastObstacleNoticeMs = nowMs
            showNotice(notice)
        }
    }

    internal fun setTrackObstaclesForTest(obstacles: List<TrackObstacle>) {
        _state.update { it.copy(trackObstacles = obstacles) }
    }

    private fun emitCommentary(event: RaceCommentaryEvent) {
        lastCommentaryEventMs = System.currentTimeMillis()
        _commentaryEvents.tryEmit(event)
    }

    private fun randomPhaseOffset(): Float = Random.nextFloat() * (2f * PI.toFloat())

    companion object {
        private const val TICK_INTERVAL_MS = 33L
        // Kalibrasi marathon panjang 2000m: pelari terlihat ngebut, tapi lomba tetap seru (~3–5 menit)
        private const val BASE_RUN_SPEED_PER_SEC = 0.0018f
        private const val HOST_MIN_SPEED_PER_SEC = BASE_RUN_SPEED_PER_SEC * 1.48f
        private const val BASE_STRIDE_INTENSITY = 0.58f
        private const val LIKE_INSTANT_STEP = 0.00022f
        private const val TAP_VELOCITY_IMPULSE = 0.00145f
        private const val MAX_TAP_SPEED = 0.0088f
        private const val BOOST_BASE_SPEED_PER_SEC = 0.0028f
        private const val IDLE_SPEED_THRESHOLD = 0.0003f
        private const val TAP_COAST_HOLD_MS = 1150L
        private const val TAP_STOP_TIMEOUT_MS = 4600L
        private const val TAP_DECAY_RATE = 0.42f
        private const val JOG_COOLDOWN_SECONDS = 4.2f
        private const val AUTO_TAP_INTERVAL_MS = 175L
        private const val ROCKET_FLIGHT_SECONDS = RACE_ROCKET_FLIGHT_SECONDS
        private const val ROCKET_MIN_TARGETS = 3
        private const val ROCKET_MAX_TARGETS = 5
        private const val EXPLOSION_DURATION_SECONDS = 1.50f
        private const val ROCKET_CAMERA_HOLD_AFTER_BLAST_SEC = 1.50f
        private const val BOOM_BANNER_DURATION_MS = 3000L
        private const val LEADERBOARD_UPDATE_INTERVAL_MS = 750L
        private const val NOTICE_DURATION_MS = 3200L
        private const val PERIODIC_HYPE_INTERVAL_MS = 13_500L
        private const val FINAL_STRETCH_METERS = 250
        private const val CROWD_SUPPORT_COOLDOWN_MS = 2500L
        private const val CROWD_SUPPORT_DURATION_SEC = 1.8f
        private const val CROWD_BOOST_MULTIPLIER = 1.55f
        private const val CROWD_SUPPORT_SPEED_IMPULSE = 0.0022f
        private const val CROWD_SUPPORT_INSTANT_STEP = 0.0014f
        private const val CROWD_SUPPORT_SOUND_THROTTLE_MS = 1200L
        private const val OBSTACLE_HIT_HALF_WIDTH_METERS = 13f
        private const val OBSTACLE_SLIP_DURATION_SEC = 1.5f
        private const val OBSTACLE_COMMENTARY_COOLDOWN_MS = 7_500L
        private const val OBSTACLE_NOTICE_COOLDOWN_MS = 1_200L
        private const val INACTIVITY_SWEEP_INTERVAL_MS = 5_000L
        private const val OVERTAKE_VISUAL_SYNC_DELAY_MS = 1_500L
        private const val OVERTAKE_COMMENTARY_COOLDOWN_MS = 1_500L
        private const val ROUND_TRANSITION_SECONDS = 5
        private val SABOTAGE_KEYWORD_REGEX = Regex("""\b(bom|petir|pisang|es|angin|lumpur|batu|lem|asap|palu)\b""")
        private const val SABOTAGE_COOLDOWN_MS = 4_000L
        private const val SABOTAGE_BOMB_STUN_SEC = 2.5f
        private const val SABOTAGE_LIGHTNING_STUN_SEC = 2.5f
        private const val MAX_CONCURRENT_SABOTAGES = 3
        private const val SPRINT_MODE_MULTIPLIER = 2.0f
        private const val BREAKING_BANNER_DURATION_MS = 4_500L
    }
}
