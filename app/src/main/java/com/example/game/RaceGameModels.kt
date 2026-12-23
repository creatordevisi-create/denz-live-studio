package com.example.game

import java.util.UUID

enum class RaceStatus {
    LOBBY,
    RUNNING,
    FINISHED
}

data class RaceGameSettings(
    val entryGiftName: String = "Love Oren",
    val boost1GiftName: String = "Rose",
    val boost1DurationSeconds: Int = 3,
    val boost1SpeedMultiplier: Float = 2.0f,
    val boost2GiftName: String = "Doughnut",
    val boost2DurationSeconds: Int = 6,
    val boost2SpeedMultiplier: Float = 3.2f,
    val rocketGiftName: String = "Rocket",
    val rocketStunDurationSeconds: Int = 3,
    val raceDurationMinutes: Int = 5
)

data class RaceParticipant(
    val userKey: String,
    val username: String,
    val avatarUrl: String = "",
    val laneIndex: Int,
    val progress: Float = 0f,
    val colorHex: Long,
    val boostRemainingSeconds: Float = 0f,
    val boostMultiplier: Float = 1f,
    val stunRemainingSeconds: Float = 0f,
    val totalLikes: Int = 0,
    val finishOrder: Int? = null,
    val finishTimeMs: Long? = null
) {
    val isBoosted: Boolean get() = boostRemainingSeconds > 0.05f
    val isStunned: Boolean get() = stunRemainingSeconds > 0.05f
    val isFinished: Boolean get() = finishOrder != null || progress >= 1f
}

data class ActiveRocketProjectile(
    val id: String = UUID.randomUUID().toString(),
    val senderName: String,
    val targetUserKey: String,
    val targetLaneIndex: Int,
    val startProgress: Float,
    val targetProgress: Float,
    val flightProgress: Float = 0f
)

data class RaceGameUiState(
    val isGameModeVisible: Boolean = false,
    val isSettingsSheetOpen: Boolean = false,
    val isTestPanelOpen: Boolean = false,
    val status: RaceStatus = RaceStatus.LOBBY,
    val settings: RaceGameSettings = RaceGameSettings(),
    val remainingSeconds: Int = 300,
    val roundNumber: Int = 1,
    val followedUsers: Set<String> = emptySet(),
    val participants: List<RaceParticipant> = emptyList(),
    val waitingQueue: List<RaceParticipant> = emptyList(),
    val results: List<RaceParticipant> = emptyList(),
    val activeRockets: List<ActiveRocketProjectile> = emptyList(),
    val noticeMessage: String? = null
)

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
