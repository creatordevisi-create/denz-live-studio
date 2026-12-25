package com.example.game

enum class TugTeam {
    RED,
    BLUE
}

enum class TugStatus {
    LOBBY,
    COUNTDOWN,
    RUNNING,
    FINISHED
}

data class TugPlayer(
    val userKey: String,
    val username: String,
    val uniqueId: String = "",
    val avatarUrl: String = "",
    val team: TugTeam,
    val totalPullPower: Float = 0f,
    val lastPullTimeMs: Long = 0L,
    val lastActiveTimeMs: Long = System.currentTimeMillis(),
    val isHost: Boolean = false,
    val recentGiftFlashMs: Long = 0L,
    val recentDustTriggerMs: Long = 0L
)

data class TugPowerPopup(
    val id: Long,
    val senderName: String,
    val team: TugTeam,
    val amountText: String,
    val isGift: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

sealed interface TugCommentaryEvent {
    data object MatchStart : TugCommentaryEvent
    data class TeamDominating(val team: TugTeam) : TugCommentaryEvent
    data class NearBoundary(val team: TugTeam) : TugCommentaryEvent
    data class GiftBurst(
        val senderName: String,
        val team: TugTeam,
        val giftName: String
    ) : TugCommentaryEvent
    data class TeamVictory(
        val team: TugTeam,
        val mvpName: String
    ) : TugCommentaryEvent
}

sealed interface TugSoundEvent {
    data object CountdownBeep : TugSoundEvent
    data object CountdownGo : TugSoundEvent
    data object TeamPullBoost : TugSoundEvent
    data object NearBoundaryTension : TugSoundEvent
    data object GiftPowerBurst : TugSoundEvent
    data object MatchVictory : TugSoundEvent
}

data class TugOfWarUiState(
    val isGameModeVisible: Boolean = false,
    val status: TugStatus = TugStatus.LOBBY,
    val ropePosition: Float = 0f,
    val ropeVelocity: Float = 0f,
    val redPowerScore: Float = 0f,
    val bluePowerScore: Float = 0f,
    val redTeamCount: Int = 0,
    val blueTeamCount: Int = 0,
    val topRedPullers: List<TugPlayer> = emptyList(),
    val topBluePullers: List<TugPlayer> = emptyList(),
    val tribuneSpectators: List<TugPlayer> = emptyList(),
    val participants: List<TugPlayer> = emptyList(),
    val activePowerPopups: List<TugPowerPopup> = emptyList(),
    val countdownLabel: String? = null,
    val remainingSeconds: Int = TUG_DEFAULT_ROUND_SECONDS,
    val roundNumber: Int = 1,
    val winnerTeam: TugTeam? = null,
    val mvpPlayer: TugPlayer? = null,
    val postWinCountdownSeconds: Int = 0,
    val noticeBanner: String? = null,
    val isSoundMuted: Boolean = false,
    val screenShakeTriggerMs: Long = 0L,
    val giftFlashTriggerMs: Long = 0L,
    val giftFlashTeam: TugTeam? = null,
    val lastPullTeam: TugTeam? = null,
    val lastPullBurstMs: Long = 0L,
    val hostAvatarUrl: String = "",
    val isTestPanelOpen: Boolean = false
)

const val TUG_MAX_MAIN_PULLERS_PER_TEAM = 6
const val TUG_MAX_TRIBUNE_SPECTATORS = 20
const val TUG_DEFAULT_ROUND_SECONDS = 90
const val TUG_INACTIVITY_TIMEOUT_MS = 60_000L
