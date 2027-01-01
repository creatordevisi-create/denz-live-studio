package com.example.overlay

import java.util.Locale
import java.util.UUID

enum class GiftTier(
    val label: String,
    val minEffectiveCoins: Int,
    val durationMs: Long
) {
    LITE(label = "Lite", minEffectiveCoins = 0, durationMs = 2_800L),
    GLOW(label = "Glow", minEffectiveCoins = 20, durationMs = 3_600L),
    HYPE(label = "Hype", minEffectiveCoins = 100, durationMs = 4_500L),
    SULTAN_MYTHIC(label = "Sultan/Mythic", minEffectiveCoins = 500, durationMs = 5_600L)
}

data class ActiveGiftDisplay(
    val id: String = UUID.randomUUID().toString(),
    val username: String,
    val uniqueId: String = "",
    val avatarUrl: String = "",
    val giftName: String,
    val isGif: Boolean = false,
    val coinPerGift: Int = 1,
    val comboCount: Int = 1,
    val effectiveCoins: Int = 1,
    val tier: GiftTier = GiftTier.LITE,
    val updatedAtMs: Long = System.currentTimeMillis()
)

object GiftTierEngine {

    fun fallbackCoinsForGift(giftName: String): Int {
        val norm = giftName.trim().lowercase(Locale.ROOT)
        return when {
            norm.contains("universe") -> 44_999
            norm.contains("lion") || norm.contains("singa") -> 29_999
            norm.contains("galaxy") || norm.contains("galaksi") -> 1_000
            norm.contains("whale") || norm.contains("paus") -> 2_150
            norm.contains("sports car") || norm.contains("car") -> 7_000
            norm.contains("crown") || norm.contains("mahkota") -> 500
            norm.contains("money gun") -> 500
            norm.contains("confetti") -> 100
            norm.contains("hat") || norm.contains("topi") -> 99
            norm.contains("donut") || norm.contains("doughnut") -> 30
            norm.contains("perfume") || norm.contains("parfum") -> 20
            norm.contains("finger heart") || norm.contains("heart") -> 5
            norm.contains("rose") || norm.contains("mawar") -> 1
            else -> 1
        }
    }

    fun resolveEffectiveCoins(
        giftName: String,
        rawCoinPerGift: Int,
        comboCount: Int
    ): Pair<Int, Int> {
        val coinPerGift = if (rawCoinPerGift > 0) rawCoinPerGift else fallbackCoinsForGift(giftName)
        val safeCombo = comboCount.coerceAtLeast(1)
        return coinPerGift to (coinPerGift * safeCombo)
    }

    fun tierForCoins(effectiveCoins: Int): GiftTier = when {
        effectiveCoins >= GiftTier.SULTAN_MYTHIC.minEffectiveCoins -> GiftTier.SULTAN_MYTHIC
        effectiveCoins >= GiftTier.HYPE.minEffectiveCoins -> GiftTier.HYPE
        effectiveCoins >= GiftTier.GLOW.minEffectiveCoins -> GiftTier.GLOW
        else -> GiftTier.LITE
    }
}

/**
 * Combines rapid gifts/GIFs from the same sender + item inside [comboWindowMs] so the
 * active overlay card updates its `xN` combo counter and tier in-place without strobing.
 */
class GiftComboTracker(
    private val comboWindowMs: Long = DEFAULT_COMBO_WINDOW_MS
) {
    private var active: ActiveGiftDisplay? = null
    private var activeKey: String? = null

    @Synchronized
    fun onGift(
        username: String,
        uniqueId: String = "",
        avatarUrl: String = "",
        giftName: String,
        isGif: Boolean = false,
        rawCoinPerGift: Int = 0,
        repeatCount: Int = 1,
        nowMs: Long = System.currentTimeMillis()
    ): ActiveGiftDisplay {
        val cleanUser = username.trim().ifBlank { "Penonton" }
        val cleanGift = giftName.trim().ifBlank { if (isGif) "GIF" else "Rose" }
        val safeRepeat = repeatCount.coerceAtLeast(1)
        val userIdentity = uniqueId.trim().ifBlank { cleanUser }.lowercase(Locale.ROOT)
        val key = "$userIdentity|${cleanGift.lowercase(Locale.ROOT)}"

        val current = active
        val isComboMatch = current != null &&
            activeKey == key &&
            (nowMs - current.updatedAtMs) in 0..comboWindowMs

        val nextCombo = if (isComboMatch) {
            current!!.comboCount + safeRepeat
        } else {
            safeRepeat
        }
        val effectiveAvatar = avatarUrl.trim().ifBlank {
            if (isComboMatch) current?.avatarUrl.orEmpty() else ""
        }
        val (coinPerGift, effectiveCoins) = GiftTierEngine.resolveEffectiveCoins(
            giftName = cleanGift,
            rawCoinPerGift = rawCoinPerGift,
            comboCount = nextCombo
        )
        val tier = GiftTierEngine.tierForCoins(effectiveCoins)
        val nextDisplay = ActiveGiftDisplay(
            id = if (isComboMatch) current!!.id else UUID.randomUUID().toString(),
            username = cleanUser,
            uniqueId = uniqueId.trim(),
            avatarUrl = effectiveAvatar,
            giftName = cleanGift,
            isGif = isGif,
            coinPerGift = coinPerGift,
            comboCount = nextCombo,
            effectiveCoins = effectiveCoins,
            tier = tier,
            updatedAtMs = nowMs
        )
        active = nextDisplay
        activeKey = key
        return nextDisplay
    }

    @Synchronized
    fun clear() {
        active = null
        activeKey = null
    }

    @Synchronized
    fun current(): ActiveGiftDisplay? = active

    companion object {
        const val DEFAULT_COMBO_WINDOW_MS = 6_000L
    }
}

/**
 * Lightweight cooldown & bounded drop queue guard for Join greeting pills so bursts
 * of new viewers never cover game controls or starve memory.
 */
class JoinPillQueueGuard(
    private val perUserCooldownMs: Long = DEFAULT_USER_COOLDOWN_MS,
    private val maxPending: Int = DEFAULT_MAX_PENDING
) {
    private val recentByUser = LinkedHashMap<String, Long>()

    @Synchronized
    fun shouldDisplay(
        username: String,
        pendingCount: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val key = username.trim().removePrefix("@").lowercase(Locale.ROOT)
        if (key.isBlank()) return false
        if (pendingCount >= maxPending) return false

        val iterator = recentByUser.entries.iterator()
        while (iterator.hasNext()) {
            if (nowMs - iterator.next().value > perUserCooldownMs) {
                iterator.remove()
            }
        }
        if (recentByUser.size >= MAX_TRACKED_USERS) {
            val oldest = recentByUser.entries.firstOrNull()
            if (oldest != null) recentByUser.remove(oldest.key)
        }
        val lastSeen = recentByUser[key]
        if (lastSeen != null && nowMs - lastSeen < perUserCooldownMs) {
            return false
        }
        recentByUser[key] = nowMs
        return true
    }

    companion object {
        const val DEFAULT_USER_COOLDOWN_MS = 12_000L
        const val DEFAULT_MAX_PENDING = 2
        private const val MAX_TRACKED_USERS = 80
    }
}
