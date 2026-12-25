package com.example.game

import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class RaceStatus {
    LOBBY,
    COUNTDOWN,
    RUNNING,
    FINISHED
}

enum class RaceRoundPhase {
    RACING,
    ROUND_RESULT,
    FINAL_PODIUM
}

enum class RaceRegistrationMode {
    AUTO_JOIN,
    STRICT_FOLLOW_GIFT
}

enum class TrackObstacleKind {
    MYSTERY_BOX,
    BANANA_PEEL,
    MUD_PUDDLE
}

enum class MysteryBoxEffectKind {
    TURBO_BOOST,
    SHIELD,
    SLIP
}

enum class RunnerEffectPopupKind {
    NONE,
    TURBO,
    SHIELD,
    SLIP,
    BOOM,
    ZAP,
    BANANA,
    ICE,
    WIND,
    MUD,
    ROCK,
    GLUE,
    SMOKE,
    HAMMER
}

enum class SabotageEffectKind {
    BOMB,
    LIGHTNING,
    BANANA,
    ICE,
    WIND,
    MUD,
    ROCK,
    GLUE,
    SMOKE,
    HAMMER
}

data class ActiveSabotageEffect(
    val id: String = UUID.randomUUID().toString(),
    val kind: SabotageEffectKind,
    val senderName: String,
    val targetUserKey: String,
    val targetUsername: String,
    val targetLaneIndex: Int,
    val targetProgress: Float,
    val progress: Float = 0f,
    val impactTriggered: Boolean = false
)

data class TrackObstacle(
    val id: String = UUID.randomUUID().toString(),
    val kind: TrackObstacleKind,
    val distanceMeters: Float,
    val laneIndex: Int,
    val isConsumed: Boolean = false
)

data class RaceGameSettings(
    val registrationMode: RaceRegistrationMode = RaceRegistrationMode.AUTO_JOIN,
    val entryGiftName: String = "Love Oren",
    val boost1GiftName: String = "Mawar",
    val boost1DurationSeconds: Int = 8,
    val boost1SpeedMultiplier: Float = 2.0f,
    val boost2GiftName: String = "Rosa",
    val boost2DurationSeconds: Int = 15,
    val boost2SpeedMultiplier: Float = 3.2f,
    val rocketGiftName: String = "Donat",
    val rocketStunDurationSeconds: Int = 4,
    val rocketKnockbackPercent: Int = 12, // 8%-15% default = 12%
    val raceDurationMinutes: Int = 5,
    val totalLaps: Int = RACE_TOTAL_LAPS,
    val maxParticipantsPerRound: Int = 0, // 0 = Tak Terbatas
    val includeHostRunner: Boolean = true,
    val showLeaderboardTicker: Boolean = true,
    val showCommentsPanel: Boolean = true,
    val bgmVolume: Float = 0.35f,
    val sfxVolume: Float = 0.65f,
    val ttsVolume: Float = 0.80f,
    val isSoundMuted: Boolean = false
)

sealed class RaceSoundEvent {
    data object CountdownBeep : RaceSoundEvent()
    data object CountdownGo : RaceSoundEvent()
    data object LeaderOvertake : RaceSoundEvent()
    data object FinalStretch : RaceSoundEvent()
    data object BoostPowerUp : RaceSoundEvent()
    data object RocketLaunch : RaceSoundEvent()
    data object RocketExplosion : RaceSoundEvent()
    data object MysteryBoxPickup : RaceSoundEvent()
    data object ObstacleSlip : RaceSoundEvent()
    data object RaceFinished : RaceSoundEvent()
}

sealed class RaceCommentaryEvent {
    data class RaceStart(val round: Int = 1) : RaceCommentaryEvent()
    data class LeaderOvertake(val runnerName: String) : RaceCommentaryEvent()
    data class Boost(val runnerName: String, val giftLabel: String) : RaceCommentaryEvent()
    data class Rocket(val senderName: String) : RaceCommentaryEvent()
    data class PeriodicHype(val leaderName: String) : RaceCommentaryEvent()
    data object FinalStretch : RaceCommentaryEvent()
    data class RoundResult(
        val completedRound: Int,
        val nextRound: Int,
        val qualifierCount: Int,
        val leaderName: String,
        val eliminatedCount: Int = 0
    ) : RaceCommentaryEvent()
    data class RaceFinished(val winnerName: String, val eliminatedCount: Int = 0) : RaceCommentaryEvent()
    data class TribuneReEntry(val runnerName: String, val viaGift: String? = null) : RaceCommentaryEvent()
    data object HostLeading : RaceCommentaryEvent()
    data class HostOvertaken(val runnerName: String) : RaceCommentaryEvent()
    data class MysteryBoxEffect(val runnerName: String, val effectKind: MysteryBoxEffectKind) : RaceCommentaryEvent()
    data class ObstacleSlip(val runnerName: String, val obstacleKind: TrackObstacleKind) : RaceCommentaryEvent()
    data class SabotageHit(
        val targetName: String,
        val senderName: String,
        val kind: SabotageEffectKind
    ) : RaceCommentaryEvent()
    data object SprintAkhir : RaceCommentaryEvent()
}

data class TrailingDotSample(
    val progress: Float,
    val colorHex: Long
)

data class RaceLeaderboardEntry(
    val rank: Int,
    val userKey: String,
    val username: String,
    val meters: Int,
    val lap: Int = 1,
    val totalLaps: Int = RACE_TOTAL_LAPS,
    val isHost: Boolean = false,
    val avatarUrl: String = "",
    val winStreak: Int = 0
)

data class RaceParticipant(
    val userKey: String,
    val username: String,
    val uniqueId: String = "",
    val avatarUrl: String = "",
    val laneIndex: Int,
    val progress: Float = 0f,
    val colorHex: Long,
    val boostRemainingSeconds: Float = 0f,
    val boostMultiplier: Float = 1f,
    val boostKind: Int = 0, // 0 = none, 1 = Mawar, 2 = Rosa
    val crowdBoostRemainingSeconds: Float = 0f,
    val shieldRemainingSeconds: Float = 0f,
    val stunRemainingSeconds: Float = 0f,
    val slowRemainingSeconds: Float = 0f,
    val slowMultiplier: Float = 1f,
    val activeDebuffKind: SabotageEffectKind? = null,
    val totalLikes: Int = 0,
    val currentSpeed: Float = 0f,
    val lastTapTimeMs: Long = 0L,
    val tapIntensity: Float = 0f,
    val jogCooldownSeconds: Float = 0f,
    val runPhase: Float = 0f,
    val tribuneTapCount: Int = 0,
    val isHost: Boolean = false,
    val isEliminated: Boolean = false,
    val finishOrder: Int? = null,
    val finishTimeMs: Long? = null,
    val effectPopupText: String? = null,
    val effectPopupKind: RunnerEffectPopupKind = RunnerEffectPopupKind.NONE,
    val effectPopupRemainingSeconds: Float = 0f,
    val winStreak: Int = 0,
    val lastActiveTimeMs: Long = System.currentTimeMillis()
) {
    val isBoosted: Boolean get() = boostRemainingSeconds > 0.05f
    val isCrowdBoosted: Boolean get() = crowdBoostRemainingSeconds > 0.05f
    val isShielded: Boolean get() = shieldRemainingSeconds > 0.05f
    val isStunned: Boolean get() = stunRemainingSeconds > 0.05f
    val isSlowed: Boolean get() = slowRemainingSeconds > 0.05f
    val isFrozen: Boolean get() = isStunned && activeDebuffKind == SabotageEffectKind.ICE
    val hasEffectPopup: Boolean get() = !effectPopupText.isNullOrBlank() && effectPopupRemainingSeconds > 0.05f
    val isFinished: Boolean get() = finishOrder != null || progress >= 1f
    val isJogging: Boolean get() = !isStunned && !isFinished && jogCooldownSeconds > 0.05f
    val isMoving: Boolean get() = !isStunned && !isFinished && (currentSpeed > 0.0003f || isBoosted || isCrowdBoosted || isJogging)
    val strideIntensity: Float
        get() = when {
            isStunned || isFinished -> 0f
            isBoosted -> maxOf(1.35f, tapIntensity)
            isCrowdBoosted -> maxOf(1.18f, tapIntensity)
            currentSpeed > 0.0003f -> tapIntensity.coerceIn(0.55f, 1.8f)
            isJogging -> (jogCooldownSeconds / 4.0f).coerceIn(0.32f, 0.58f)
            else -> 0f
        }
}

data class ActiveRocketProjectile(
    val id: String = UUID.randomUUID().toString(),
    val senderName: String,
    val targetUserKey: String,
    val targetUserKeys: List<String> = listOf(targetUserKey),
    val targetLaneIndex: Int,
    val startProgress: Float,
    val targetProgress: Float,
    val startNormalizedX: Float = 0.04f,
    val startNormalizedY: Float = 0.88f,
    val targetNormalizedX: Float = 0.58f,
    val targetNormalizedY: Float = 0.48f,
    val flightProgress: Float = 0f
)

data class ActiveExplosionEffect(
    val id: String = UUID.randomUUID().toString(),
    val senderName: String,
    val hitCount: Int,
    val centerNormalizedX: Float,
    val centerNormalizedY: Float,
    val progress: Float = 0f,
    val seed: Int = 17
)

data class RaceGameUiState(
    val isGameModeVisible: Boolean = false,
    val isSettingsSheetOpen: Boolean = false,
    val isTestPanelOpen: Boolean = false,
    val isAutoTapTestEnabled: Boolean = false,
    val status: RaceStatus = RaceStatus.LOBBY,
    val countdownLabel: String? = null,
    val settings: RaceGameSettings = RaceGameSettings(),
    val remainingSeconds: Int = 300,
    val roundNumber: Int = 1,
    val currentRound: Int = 1,
    val roundPhase: RaceRoundPhase = RaceRoundPhase.RACING,
    val roundResultBannerTitle: String? = null,
    val roundResultBannerSubtitle: String? = null,
    val roundResultQualifiers: List<RaceParticipant> = emptyList(),
    val roundResultCountdownSec: Int = 0,
    val followedUsers: Set<String> = emptySet(),
    val participants: List<RaceParticipant> = emptyList(),
    val top10Participants: List<RaceParticipant> = emptyList(),
    val trailingDotSamples: List<TrailingDotSample> = emptyList(),
    val trailingRunnerCount: Int = 0,
    val leaderboardSnapshot: List<RaceLeaderboardEntry> = emptyList(),
    val waitingQueue: List<RaceParticipant> = emptyList(),
    val tribuneSpectators: List<RaceParticipant> = emptyList(),
    val everJoinedUsers: Set<String> = emptySet(),
    val results: List<RaceParticipant> = emptyList(),
    val activeRockets: List<ActiveRocketProjectile> = emptyList(),
    val activeExplosions: List<ActiveExplosionEffect> = emptyList(),
    val activeSabotages: List<ActiveSabotageEffect> = emptyList(),
    val trackObstacles: List<TrackObstacle> = emptyList(),
    val rocketCameraHoldSeconds: Float = 0f,
    val screenShakeTrigger: Long = 0L,
    val rocketBoomBanner: String? = null,
    val breakingBannerText: String? = null,
    val isSprintModeActive: Boolean = false,
    val noticeMessage: String? = null
)

const val RACE_VISIBLE_LANES: Int = 6
const val RACE_TOP_RENDER_LIMIT: Int = 10
const val RACE_TOP_ADVANCE_LIMIT: Int = 10
const val RACE_ROUND1_ADVANCE_LIMIT: Int = 10
const val RACE_ROUND2_ADVANCE_LIMIT: Int = 5
const val TRIBUNE_REENTRY_TAP_TARGET: Int = 300
const val RACE_HOST_USERNAME: String = "@deni.ginanjar"
const val RACE_HOST_UNIQUE_ID: String = "deni.ginanjar"
const val RACE_HOST_USER_KEY: String = "host_deni.ginanjar"
const val RACE_INACTIVITY_TIMEOUT_MS: Long = 60_000L
const val RACE_MAX_ACTIVE_TRIBUNE_DISPLAY: Int = 20
const val RACE_MAX_TRAILING_DOTS: Int = 50
const val RACE_TOTAL_LAPS: Int = 5
const val RACE_TRACK_METERS: Int = 2000 // Lintasan lurus panjang 2000m (penanda tiap 50m)
const val RACE_ROCKET_FLIGHT_SECONDS: Float = 10.0f
val raceMaxParticipantOptions: List<Int> = listOf(10, 20, 50, 100, 0)

/**
 * Menghitung nomor putaran (lap) aktif berdasarkan progres total 0f..1f.
 * Contoh untuk 5 lap: 0.00..0.199 -> LAP 1, 0.20..0.399 -> LAP 2, ..., 0.80..1.00 -> LAP 5.
 */
fun computeCurrentLap(progress: Float, totalLaps: Int = RACE_TOTAL_LAPS): Int {
    val safeLaps = totalLaps.coerceAtLeast(1)
    val clamped = progress.coerceIn(0f, 1f)
    if (clamped >= 1f) return safeLaps
    return ((clamped * safeLaps).toInt() + 1).coerceIn(1, safeLaps)
}

/**
 * Menghitung progres sudut dalam 1 putaran (0f..1f).
 * Saat finish (progress >= 1f), tetap di posisi garis Start/Finish (0f).
 */
fun computeLapFraction(progress: Float, totalLaps: Int = RACE_TOTAL_LAPS): Float {
    val safeLaps = totalLaps.coerceAtLeast(1)
    val clamped = progress.coerceIn(0f, 1f)
    if (clamped >= 1f) return 0f
    return (clamped * safeLaps) % 1f
}

/**
 * Titik koordinat di lintasan oval melingkar (berlawanan arah jarum jam):
 * - Start/Finish di bagian bawah tengah (lapFraction = 0, sudut +90° / PI/2).
 * - Di bagian bawah/depan (sin(angle) >= 0) pelari bergerak ke KANAN (facingLeft = false).
 * - Di bagian atas/belakang (sin(angle) < 0) pelari bergerak ke KIRI (facingLeft = true).
 */
data class OvalTrackPoint(
    val x: Float,
    val y: Float,
    val angleRad: Float,
    val facingLeft: Boolean
)

fun computeOvalTrackPoint(
    lapFraction: Float,
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float
): OvalTrackPoint {
    val u = ((lapFraction % 1f) + 1f) % 1f
    val angleRad = (PI / 2.0) - u * (2.0 * PI)
    val cosA = cos(angleRad).toFloat()
    val sinA = sin(angleRad).toFloat()
    return OvalTrackPoint(
        x = cx + rx * cosA,
        y = cy + ry * sinA,
        angleRad = angleRad.toFloat(),
        facingLeft = sinA < 0f
    )
}

fun normalizeRaceUserKey(username: String): String =
    username.trim().removePrefix("@").lowercase()

val runnerPaletteColors: List<Long> = listOf(
    0xFF00F2EA, // TikTok Cyan
    0xFFFE2C55, // TikTok Rose
    0xFFFFD54F, // Gold
    0xFF4ADE80, // Neon Green
    0xFFA78BFA, // Violet
    0xFFFF8A65, // Coral Orange
    0xFF38BDF8, // Sky Blue
    0xFFF472B6  // Pink
)
