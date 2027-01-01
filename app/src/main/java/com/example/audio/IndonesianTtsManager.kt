package com.example.audio

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * Structured outcome of attempting to enqueue an event into the unified priority TTS queue.
 */
sealed class TtsDispatchResult {
    data class Enqueued(
        val kind: String,
        val text: String,
        val usedFallback: Boolean = false,
        val fallbackReason: String? = null
    ) : TtsDispatchResult()

    data class Dropped(
        val kind: String,
        val reason: String
    ) : TtsDispatchResult()
}

/**
 * Deterministic result of resolving a chat reply via optional AI/LLM provider
 * with automatic fallback to reading the viewer's comment aloud.
 */
data class ResolvedChatReply(
    val text: String,
    val usedFallback: Boolean,
    val fallbackReason: String?
)

/**
 * Unified priority queue for natural Indonesian AI Voice powered by [NeuralTtsEngine]
 * (with automatic fallback to Android's built-in Indonesian TTS only when the neural model
 * or library isn't ready).
 *
 * Priority order (strictly non-overlapping):
 * 1) Gift / GIF thank-you ([PRIORITY_GIFT_GIF]) — mentions sender, gift/GIF name & activeGame
 * 2) New viewer auto-greeting ([PRIORITY_GREETING]) — per-user cooldown to prevent spam
 * 3) Chat / comment reply ([PRIORITY_CHAT_REPLY]) — sanitized, length-capped, global & per-user debounce
 */
class IndonesianTtsManager(
    context: Context,
    private val neuralTtsEngine: NeuralTtsEngine = NeuralTtsEngine(context.applicationContext)
) {

    private val lock = Any()
    private var isSpeaking = false
    private var currentSpeakingPriority = 0
    private var isMuted = false
    private var lastCustomSpeakAtMs = 0L
    private var lastChatReplyAtMs = 0L
    private var lastCtaAtMs = 0L
    private var lastGiftActivityAtMs = 0L

    private val pendingQueue = mutableListOf<QueuedUtterance>()
    private val recentlyGreetedMs = LinkedHashMap<String, Long>()
    private val recentlyRepliedChatMs = LinkedHashMap<String, Long>()

    private val joinDeck = NoRepeatDeck(
        listOf(
            "Halo %s, selamat datang di live kita!",
            "Hai %s, senang banget kamu sudah bergabung!",
            "Selamat datang %s! Yuk ikut seru-seruan bareng di %s!",
            "Wih %s baru masuk nih! Jangan lupa tap-tap layar dan komen ya!",
            "Welcome %s! Semoga terhibur di siaran %s hari ini!",
            "Halo %s, mantap sudah mampir! Ramaikan kolom komentar ya!"
        )
    )

    private val giftThankYouDeck = NoRepeatDeck(
        listOf(
            "Terima kasih banyak %1\$s untuk kiriman %2\$s%3\$s!",
            "Wah mantap! Makasih banget %1\$s sudah kasih %2\$s%3\$s!",
            "Keren sekali %1\$s! Terima kasih atas dukungan %2\$s%3\$s!",
            "Makasih ya %1\$s untuk %2\$s%3\$s! Sukses selalu!"
        )
    )

    private val gifThankYouDeck = NoRepeatDeck(
        listOf(
            "Terima kasih banyak %1\$s untuk GIF %2\$s%3\$s!",
            "Wah keren banget! Makasih %1\$s sudah kirim GIF %2\$s%3\$s!",
            "Mantap %1\$s! Terima kasih animasi GIF %2\$s%3\$s!"
        )
    )

    private val ctaDeck = NoRepeatDeck(
        listOf(
            "Yang lagi asyik nonton %s, boleh banget bantu tap-tap layar pelan-pelan ya, biar makin rame!",
            "Kalau seru lihat %s, jangan lupa follow akunnya dulu ya biar nggak ketinggalan live berikutnya.",
            "Yuk ramaikan %s bareng-bareng! Cukup tap layar dan sapa di komentar, aku baca satu-satu nih.",
            "Baru mampir di %s? Salam kenal ya! Boleh bantu follow dan tap-tap biar room kita makin hangat.",
            "Makasih ya buat yang sudah nemenin dari tadi di %s! Bantu tap-tap layar yuk kalau lagi santai.",
            "Biar nggak ketinggalan momen seru di %s, pencet follow dulu yuk, terus tulis di komen dari kota mana!"
        )
    )

    fun setMuted(muted: Boolean) {
        var shouldStopActive = false
        synchronized(lock) {
            isMuted = muted
            if (muted) {
                pendingQueue.clear()
                if (isSpeaking) {
                    shouldStopActive = true
                    isSpeaking = false
                    currentSpeakingPriority = 0
                }
            }
        }
        neuralTtsEngine.setMuted(muted)
        if (shouldStopActive) {
            neuralTtsEngine.stop()
        }
    }

    fun setCommentaryMuted(muted: Boolean) = setMuted(muted)

    fun setNeuralTtsEnabled(enabled: Boolean) {
        val hadActiveSpeech: Boolean
        synchronized(lock) {
            hadActiveSpeech = isSpeaking
            if (hadActiveSpeech) {
                isSpeaking = false
                currentSpeakingPriority = 0
            }
        }
        neuralTtsEngine.setNeuralEnabled(enabled)
        if (hadActiveSpeech) {
            drainNextIfIdle()
        }
    }

    fun setTtsVolume(volume: Float) {
        neuralTtsEngine.setVolume(volume.coerceIn(0f, 1f))
    }

    fun hasQueuedOrSpeaking(): Boolean = synchronized(lock) {
        isSpeaking || pendingQueue.isNotEmpty()
    }

    /**
     * Priority 2: Viewer auto-greeting with per-user cooldown and optional active game context.
     */
    fun speakGreetingIfAllowed(
        username: String,
        activeGameName: String? = null
    ): Boolean = speakGreetingWithResult(username, activeGameName) is TtsDispatchResult.Enqueued

    fun speakGreetingWithResult(
        username: String,
        activeGameName: String? = null
    ): TtsDispatchResult {
        val cleanName = sanitizeDisplayName(username)
        val userKey = cleanName.lowercase(Locale.ROOT)
        val gameLabel = sanitizeGameContext(activeGameName)
        val now = System.currentTimeMillis()
        val sentence: String

        synchronized(lock) {
            if (isMuted) return TtsDispatchResult.Dropped(KIND_JOIN, DROP_MUTE)
            pruneExpired(recentlyGreetedMs, now, USER_DEDUPE_WINDOW_MS)
            val lastUserTime = recentlyGreetedMs[userKey]
            if (lastUserTime != null && now - lastUserTime < USER_DEDUPE_WINDOW_MS) {
                return TtsDispatchResult.Dropped(KIND_JOIN, DROP_COOLDOWN_USER)
            }

            val template = joinDeck.next()
            sentence = if (template.count { it == '%' } >= 2) {
                String.format(ID_LOCALE, template, cleanName, gameLabel)
            } else {
                String.format(ID_LOCALE, template, cleanName)
            }
            val added = enqueueLocked(
                QueuedUtterance(text = sentence, priority = PRIORITY_GREETING, kind = SpeechKind.GREETING)
            )
            if (!added) {
                return TtsDispatchResult.Dropped(KIND_JOIN, DROP_QUEUE_FULL)
            }
            recentlyGreetedMs[userKey] = now
        }

        drainNextIfIdle()
        return TtsDispatchResult.Enqueued(kind = KIND_JOIN, text = sentence)
    }

    /**
     * Priority 1 (Highest): Thank-you for gifts or animated GIFs with sender, item name,
     * and active game context. Preempts lower-priority speech cleanly without overlapping.
     */
    fun speakGiftThankYou(
        username: String,
        giftName: String,
        isGif: Boolean = false,
        activeGameName: String? = null
    ): Boolean = speakGiftThankYouWithResult(username, giftName, isGif, activeGameName) is TtsDispatchResult.Enqueued

    fun speakGiftThankYouWithResult(
        username: String,
        giftName: String,
        isGif: Boolean = false,
        activeGameName: String? = null
    ): TtsDispatchResult {
        val eventKind = if (isGif) KIND_GIF else KIND_GIFT
        val cleanName = sanitizeDisplayName(username)
        val cleanItem = sanitizeGiftLabel(giftName, isGif)
        val gameSuffix = activeGameName?.trim()?.takeIf { it.isNotBlank() }?.let {
            " di ${sanitizeGameContext(it)}"
        }.orEmpty()
        val template = if (isGif) gifThankYouDeck.next() else giftThankYouDeck.next()
        val sentence = String.format(ID_LOCALE, template, cleanName, cleanItem, gameSuffix)

        synchronized(lock) {
            if (isMuted) return TtsDispatchResult.Dropped(eventKind, DROP_MUTE)
            val added = enqueueLocked(
                QueuedUtterance(text = sentence, priority = PRIORITY_GIFT_GIF, kind = SpeechKind.GIFT_GIF)
            )
            if (!added) {
                return TtsDispatchResult.Dropped(eventKind, DROP_QUEUE_FULL)
            }
            lastGiftActivityAtMs = System.currentTimeMillis()
            // Drop any pending low-priority CTA when a gift/GIF arrives
            pendingQueue.removeAll { it.priority <= PRIORITY_CTA }
            if (isSpeaking && currentSpeakingPriority < PRIORITY_GIFT_GIF) {
                isSpeaking = false
                currentSpeakingPriority = 0
                neuralTtsEngine.stop()
            }
        }

        drainNextIfIdle()
        return TtsDispatchResult.Enqueued(kind = eventKind, text = sentence)
    }

    /**
     * Priority 3 (Lowest): Replies to viewer chat comments with length caps, spam filtering,
     * per-user cooldown, and global debounce when chat gets busy.
     */
    fun speakChatReplyIfAllowed(
        username: String,
        comment: String,
        activeGameName: String? = null
    ): Boolean {
        val cleanComment = sanitizeChatComment(comment) ?: return false
        val cleanName = sanitizeDisplayName(username)
        val resolved = resolveChatReplyText(
            username = cleanName,
            comment = cleanComment,
            activeGameName = activeGameName,
            aiReply = null,
            aiFailureReason = null
        )
        return enqueueChatReplyInternal(cleanName, resolved) is TtsDispatchResult.Enqueued
    }

    /**
     * Attempts an optional AI/LLM chat reply under [timeoutMs]; if the provider is absent,
     * throws, returns blank, or times out, automatically falls back to reading the viewer's
     * comment aloud ("bacakan komen").
     */
    suspend fun speakChatReplyWithFallback(
        username: String,
        comment: String,
        activeGameName: String? = null,
        smartReplyEnabled: Boolean = true,
        readCommentEnabled: Boolean = true,
        aiReplyProvider: (suspend (username: String, comment: String, activeGameName: String) -> String?)? = null,
        timeoutMs: Long = LLM_REPLY_TIMEOUT_MS
    ): TtsDispatchResult {
        if (!smartReplyEnabled && !readCommentEnabled) {
            return TtsDispatchResult.Dropped(KIND_CHAT, DROP_TOGGLE_OFF)
        }
        val cleanComment = sanitizeChatComment(comment)
            ?: return TtsDispatchResult.Dropped(KIND_CHAT, DROP_FILTER_TEXT)
        val cleanName = sanitizeDisplayName(username)
        val gameLabel = sanitizeGameContext(activeGameName)

        // Check mute / debounce / cooldown BEFORE spending time calling an AI/LLM provider
        val precheckDrop = checkChatEligibility(cleanName)
        if (precheckDrop != null) {
            return TtsDispatchResult.Dropped(KIND_CHAT, precheckDrop)
        }

        // If only "Baca Komen" is enabled, skip AI and read the comment directly
        if (!smartReplyEnabled && readCommentEnabled) {
            val readOnly = resolveChatReplyText(
                username = cleanName,
                comment = cleanComment,
                activeGameName = gameLabel,
                aiReply = null,
                aiFailureReason = FALLBACK_READ_COMMENT,
                preferSmartTemplate = false
            )
            return enqueueChatReplyInternal(cleanName, readOnly)
        }

        var aiReply: String? = null
        var failureReason: String? = null
        if (aiReplyProvider != null) {
            try {
                val response = withTimeoutOrNull(timeoutMs) {
                    aiReplyProvider(cleanName, cleanComment, gameLabel)
                }
                if (response == null) {
                    failureReason = FALLBACK_LLM_TIMEOUT
                } else if (response.isBlank()) {
                    failureReason = FALLBACK_READ_COMMENT
                } else {
                    aiReply = response
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                failureReason = FALLBACK_LLM_ERROR
            }
        } else {
            failureReason = FALLBACK_SMART_TEMPLATE
        }

        val resolved = resolveChatReplyText(
            username = cleanName,
            comment = cleanComment,
            activeGameName = gameLabel,
            aiReply = aiReply,
            aiFailureReason = failureReason,
            preferSmartTemplate = true,
            allowReadCommentFallback = readCommentEnabled
        )
        return enqueueChatReplyInternal(cleanName, resolved)
    }

    /**
     * Priority 4 (Lowest): Natural Indonesian Tap-Screen & Follow CTA.
     * Automatically paused during active/recent Gift/GIF moments and respects global cooldown
     * or event-burst cadence without repeating the same sentence back-to-back.
     */
    fun speakCtaWithResult(
        activeGameName: String? = null,
        eventsSinceLastCta: Int = 0,
        forceManual: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): TtsDispatchResult {
        val gameLabel = sanitizeGameContext(activeGameName)
        val sentence: String
        synchronized(lock) {
            if (isMuted) return TtsDispatchResult.Dropped(KIND_CTA, DROP_MUTE)

            val hasActiveOrQueuedGift = (isSpeaking && currentSpeakingPriority >= PRIORITY_GIFT_GIF) ||
                pendingQueue.any { it.priority >= PRIORITY_GIFT_GIF } ||
                (lastGiftActivityAtMs > 0L && nowMs - lastGiftActivityAtMs < GIFT_CTA_PAUSE_WINDOW_MS)
            if (!forceManual && hasActiveOrQueuedGift) {
                return TtsDispatchResult.Dropped(KIND_CTA, DROP_CTA_PAUSED_GIFT)
            }

            if (!forceManual) {
                val elapsed = if (lastCtaAtMs == 0L) Long.MAX_VALUE else nowMs - lastCtaAtMs
                val burstReady = eventsSinceLastCta >= CTA_EVENT_BURST_THRESHOLD && elapsed >= CTA_MIN_GAP_MS
                val timerReady = elapsed >= CTA_COOLDOWN_MS
                if (!burstReady && !timerReady) {
                    return TtsDispatchResult.Dropped(KIND_CTA, DROP_CTA_COOLDOWN)
                }
                // Don't interrupt active speech or pile up CTA behind waiting events
                if (isSpeaking || pendingQueue.isNotEmpty()) {
                    return TtsDispatchResult.Dropped(KIND_CTA, DROP_QUEUE_FULL)
                }
            }

            sentence = String.format(ID_LOCALE, ctaDeck.next(), gameLabel)
            val added = enqueueLocked(
                QueuedUtterance(text = sentence, priority = PRIORITY_CTA, kind = SpeechKind.CTA)
            )
            if (!added) {
                return TtsDispatchResult.Dropped(KIND_CTA, DROP_QUEUE_FULL)
            }
            lastCtaAtMs = nowMs
        }

        drainNextIfIdle()
        return TtsDispatchResult.Enqueued(kind = KIND_CTA, text = sentence)
    }

    private fun checkChatEligibility(cleanName: String): String? {
        val userKey = cleanName.lowercase(Locale.ROOT)
        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (isMuted) return DROP_MUTE
            if (now - lastChatReplyAtMs < CHAT_REPLY_GLOBAL_DEBOUNCE_MS) return DROP_DEBOUNCE_BUSY
            pruneExpired(recentlyRepliedChatMs, now, CHAT_REPLY_USER_COOLDOWN_MS)
            val lastUserTime = recentlyRepliedChatMs[userKey]
            if (lastUserTime != null && now - lastUserTime < CHAT_REPLY_USER_COOLDOWN_MS) {
                return DROP_COOLDOWN_USER
            }
            if (pendingQueue.count { it.priority == PRIORITY_CHAT_REPLY } >= 1) {
                return DROP_QUEUE_FULL
            }
        }
        return null
    }

    private fun enqueueChatReplyInternal(
        cleanName: String,
        resolved: ResolvedChatReply
    ): TtsDispatchResult {
        val userKey = cleanName.lowercase(Locale.ROOT)
        val now = System.currentTimeMillis()

        synchronized(lock) {
            if (isMuted) return TtsDispatchResult.Dropped(KIND_CHAT, DROP_MUTE)
            if (now - lastChatReplyAtMs < CHAT_REPLY_GLOBAL_DEBOUNCE_MS) {
                return TtsDispatchResult.Dropped(KIND_CHAT, DROP_DEBOUNCE_BUSY)
            }
            pruneExpired(recentlyRepliedChatMs, now, CHAT_REPLY_USER_COOLDOWN_MS)
            val lastUserTime = recentlyRepliedChatMs[userKey]
            if (lastUserTime != null && now - lastUserTime < CHAT_REPLY_USER_COOLDOWN_MS) {
                return TtsDispatchResult.Dropped(KIND_CHAT, DROP_COOLDOWN_USER)
            }
            if (pendingQueue.count { it.priority == PRIORITY_CHAT_REPLY } >= 1) {
                return TtsDispatchResult.Dropped(KIND_CHAT, DROP_QUEUE_FULL)
            }
            val added = enqueueLocked(
                QueuedUtterance(text = resolved.text, priority = PRIORITY_CHAT_REPLY, kind = SpeechKind.CHAT_REPLY)
            )
            if (!added) {
                return TtsDispatchResult.Dropped(KIND_CHAT, DROP_QUEUE_FULL)
            }
            lastChatReplyAtMs = now
            recentlyRepliedChatMs[userKey] = now
        }

        drainNextIfIdle()
        return TtsDispatchResult.Enqueued(
            kind = KIND_CHAT,
            text = resolved.text,
            usedFallback = resolved.usedFallback,
            fallbackReason = resolved.fallbackReason
        )
    }

    fun speakCustomText(rawText: String, activeGameName: String? = null): Boolean {
        val cleaned = rawText
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_CUSTOM_TEXT_LENGTH)
        if (cleaned.isBlank()) return false

        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (isMuted) return false
            if (now - lastCustomSpeakAtMs < CUSTOM_SPEAK_COOLDOWN_MS) return false
            lastCustomSpeakAtMs = now
            val contextual = if (!activeGameName.isNullOrBlank() && cleaned.length < 140) {
                cleaned
            } else {
                cleaned
            }
            enqueueLocked(QueuedUtterance(text = contextual, priority = PRIORITY_GREETING, kind = SpeechKind.CUSTOM))
        }

        drainNextIfIdle()
        return true
    }

    fun speakTestVoice(volumeOverride: Float? = null) {
        neuralTtsEngine.speakTestVoice(volumeOverride = volumeOverride)
    }

    private fun formatChatReply(username: String, comment: String, activeGameName: String?): String {
        val lower = comment.lowercase(Locale.ROOT)
        val gameLabel = sanitizeGameContext(activeGameName)
        return when {
            lower.contains("game apa") || lower.contains("main apa") ->
                "Halo $username, sekarang kita lagi main $gameLabel!"
            lower.contains("cara main") || lower.contains("gimana main") ->
                "Halo $username, di $gameLabel kamu bisa ikut lewat tap layar, komen, dan gift ya!"
            else ->
                "Kata $username di $gameLabel: $comment"
        }
    }

    private fun enqueueLocked(item: QueuedUtterance): Boolean {
        if (pendingQueue.size >= MAX_QUEUE_SIZE) {
            if (item.priority <= PRIORITY_CHAT_REPLY) {
                return false
            }
            val lowestIdx = pendingQueue.indexOfLast { it.priority < item.priority }
            if (lowestIdx >= 0) {
                pendingQueue.removeAt(lowestIdx)
            } else if (item.priority == PRIORITY_GIFT_GIF) {
                pendingQueue.removeAt(pendingQueue.lastIndex)
            } else {
                return false
            }
        }
        val insertIdx = pendingQueue.indexOfFirst { it.priority < item.priority }
        if (insertIdx >= 0) {
            pendingQueue.add(insertIdx, item)
        } else {
            pendingQueue.add(item)
        }
        return true
    }

    private fun pruneExpired(map: LinkedHashMap<String, Long>, now: Long, windowMs: Long) {
        val iterator = map.entries.iterator()
        while (iterator.hasNext()) {
            if (now - iterator.next().value > windowMs) {
                iterator.remove()
            }
        }
    }

    private fun onUtteranceFinished() {
        synchronized(lock) {
            isSpeaking = false
            currentSpeakingPriority = 0
        }
        drainNextIfIdle()
    }

    private fun drainNextIfIdle() {
        val nextItem: QueuedUtterance
        synchronized(lock) {
            if (isSpeaking || isMuted || pendingQueue.isEmpty()) return
            nextItem = pendingQueue.removeAt(0)
            isSpeaking = true
            currentSpeakingPriority = nextItem.priority
        }
        neuralTtsEngine.speak(
            text = nextItem.text,
            isCommentator = nextItem.priority >= PRIORITY_GIFT_GIF,
            onComplete = { onUtteranceFinished() }
        )
    }

    private fun sanitizeDisplayName(raw: String): String {
        val cleaned = raw
            .removePrefix("@")
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("[_\\-.]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.ifBlank { "Teman" }.take(28)
    }

    private fun sanitizeGiftLabel(raw: String, isGif: Boolean): String {
        val clean = raw
            .substringBefore("(")
            .replace(Regex("\\s+"), " ")
            .trim()
        return when {
            clean.equals("Rose", ignoreCase = true) -> "mawar"
            clean.isBlank() -> if (isGif) "animasi" else "gift"
            else -> clean.take(40)
        }
    }

    private fun sanitizeChatComment(raw: String): String? {
        val cleaned = raw
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_CHAT_REPLY_LENGTH)
        if (cleaned.length < 3) return null
        // Skip pure punctuation / emoji noise that sounds unnatural when spoken aloud
        if (cleaned.none { it.isLetterOrDigit() }) return null
        return cleaned
    }

    private fun sanitizeGameContext(raw: String?): String {
        val cleaned = raw?.trim().orEmpty()
        return if (cleaned.isBlank()) "Live Game Web" else cleaned.take(32)
    }

    fun clearQueue() {
        synchronized(lock) {
            pendingQueue.clear()
            isSpeaking = false
            currentSpeakingPriority = 0
        }
        neuralTtsEngine.stop()
    }

    fun shutdown() {
        synchronized(lock) {
            pendingQueue.clear()
            recentlyGreetedMs.clear()
            recentlyRepliedChatMs.clear()
            isSpeaking = false
            currentSpeakingPriority = 0
        }
        neuralTtsEngine.shutdown()
    }

    private enum class SpeechKind {
        GIFT_GIF,
        GREETING,
        CHAT_REPLY,
        CTA,
        CUSTOM
    }

    private data class QueuedUtterance(
        val text: String,
        val priority: Int,
        val kind: SpeechKind
    )

    private class NoRepeatDeck(private val templates: List<String>) {
        private val deck = ArrayDeque<String>()
        private var lastUsed: String? = null

        fun next(): String {
            if (deck.isEmpty()) {
                val fresh = templates.shuffled().toMutableList()
                if (fresh.size > 1 && fresh.first() == lastUsed) {
                    val swapIdx = (1 until fresh.size).random()
                    val tmp = fresh[0]
                    fresh[0] = fresh[swapIdx]
                    fresh[swapIdx] = tmp
                }
                fresh.forEach { deck.addLast(it) }
            }
            val picked = deck.removeFirst()
            lastUsed = picked
            return picked
        }
    }

    companion object {
        private val ID_LOCALE: Locale = Locale.forLanguageTag("id-ID")
        const val PRIORITY_GIFT_GIF = 4
        const val PRIORITY_GREETING = 3
        const val PRIORITY_CHAT_REPLY = 2
        const val PRIORITY_CTA = 1
        const val CUSTOM_SPEAK_COOLDOWN_MS = 1_200L
        const val USER_DEDUPE_WINDOW_MS = 15_000L
        const val CHAT_REPLY_GLOBAL_DEBOUNCE_MS = 6_000L
        const val CHAT_REPLY_USER_COOLDOWN_MS = 18_000L
        const val CTA_COOLDOWN_MS = 210_000L // 3.5 minutes default (within 3-5 min range)
        const val CTA_MIN_GAP_MS = 90_000L
        const val CTA_EVENT_BURST_THRESHOLD = 6
        const val GIFT_CTA_PAUSE_WINDOW_MS = 12_000L
        const val MAX_QUEUE_SIZE = 5
        const val MAX_CUSTOM_TEXT_LENGTH = 180
        const val MAX_CHAT_REPLY_LENGTH = 90
        const val LLM_REPLY_TIMEOUT_MS = 2_500L

        const val KIND_JOIN = "join"
        const val KIND_CHAT = "chat"
        const val KIND_GIFT = "gift"
        const val KIND_GIF = "gif"
        const val KIND_CTA = "cta"

        const val DROP_ROOM_NOT_CONNECTED = "room_belum_tersambung"
        const val DROP_TOGGLE_OFF = "toggle_off"
        const val DROP_MUTE = "mute"
        const val DROP_COOLDOWN_USER = "cooldown_user"
        const val DROP_DEBOUNCE_BUSY = "debounce_ramai"
        const val DROP_FILTER_TEXT = "filter_teks"
        const val DROP_QUEUE_FULL = "antrean_penuh"
        const val DROP_CTA_PAUSED_GIFT = "cta_paused_gift"
        const val DROP_CTA_COOLDOWN = "cta_cooldown"

        const val FALLBACK_READ_COMMENT = "fallback_baca_komen"
        const val FALLBACK_SMART_TEMPLATE = "fallback_template_aman"
        const val FALLBACK_LLM_TIMEOUT = "llm_timeout_fallback"
        const val FALLBACK_LLM_ERROR = "llm_error_fallback"

        /**
         * Pure helper for deterministic priority sorting verification in unit tests.
         */
        fun sortByPriority(priorities: List<Int>): List<Int> = priorities.sortedDescending()

        /**
         * Builds a short, relaxed, contextual Indonesian reply for recognizable viewer
         * questions or greetings. Returns null when no safe template matches.
         */
        fun buildContextualSmartTemplate(
            cleanName: String,
            comment: String,
            gameLabel: String
        ): String? {
            val lower = comment.lowercase(Locale.ROOT)
            return when {
                lower.contains("game apa") || lower.contains("main apa") ->
                    "Halo $cleanName, ini kita lagi seru main $gameLabel nih!"
                lower.contains("cara main") || lower.contains("gimana main") || lower.contains("tutor") ->
                    "Gampang banget $cleanName, di $gameLabel kamu tinggal tap layar, komen, atau kirim gift buat ikut!"
                lower.contains("mabar") || lower.contains("ikut main") ->
                    "Boleh banget $cleanName! Tetap stay di live $gameLabel ya, nanti kita gantian bareng."
                lower.contains("assalamualaikum") || lower.contains("salam") ->
                    "Waalaikumsalam $cleanName! Makasih sudah mampir ke $gameLabel."
                lower.startsWith("halo") || lower.startsWith("hai") || lower.startsWith("hi ") || lower == "hi" ->
                    "Hai $cleanName, salam kenal ya! Yuk ikut ramein $gameLabel."
                lower.contains("lag") || lower.contains("patah") ->
                    "Makasih infonya $cleanName, coba ku-stabilin dulu koneksi $gameLabel ya."
                lower.contains("seru") || lower.contains("keren") || lower.contains("mantap") ->
                    "Makasih banyak $cleanName! Seneng banget kalau $gameLabel bikin terhibur."
                else -> null
            }
        }

        /**
         * Resolves a chat reply text using an optional AI/LLM reply, automatically falling back
         * to a safe contextual template or "bacakan komen" whenever AI output is missing, blank,
         * failed, or timed out.
         */
        fun resolveChatReplyText(
            username: String,
            comment: String,
            activeGameName: String?,
            aiReply: String?,
            aiFailureReason: String? = null,
            preferSmartTemplate: Boolean = false,
            allowReadCommentFallback: Boolean = true
        ): ResolvedChatReply {
            val cleanAi = aiReply
                ?.replace(Regex("[\\r\\n\\t]+"), " ")
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?.take(MAX_CUSTOM_TEXT_LENGTH)
            if (!cleanAi.isNullOrBlank()) {
                return ResolvedChatReply(
                    text = cleanAi,
                    usedFallback = false,
                    fallbackReason = null
                )
            }
            val cleanName = username.removePrefix("@").trim().ifBlank { "Teman" }.take(28)
            val gameLabel = activeGameName?.trim()?.takeIf { it.isNotBlank() }?.take(32) ?: "Live Game Web"
            if (preferSmartTemplate) {
                val smart = buildContextualSmartTemplate(cleanName, comment, gameLabel)
                if (!smart.isNullOrBlank()) {
                    return ResolvedChatReply(
                        text = smart,
                        usedFallback = true,
                        fallbackReason = aiFailureReason?.takeIf { it.isNotBlank() } ?: FALLBACK_SMART_TEMPLATE
                    )
                }
            }
            val fallbackText = if (allowReadCommentFallback) {
                "Kata $cleanName di $gameLabel: ${comment.trim().take(MAX_CHAT_REPLY_LENGTH)}"
            } else {
                "Makasih komennya ya $cleanName!"
            }
            return ResolvedChatReply(
                text = fallbackText,
                usedFallback = true,
                fallbackReason = aiFailureReason?.takeIf { it.isNotBlank() } ?: FALLBACK_READ_COMMENT
            )
        }
    }
}
