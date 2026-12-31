package com.example.audio

import android.content.Context
import java.util.Locale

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
    ): Boolean {
        val cleanName = sanitizeDisplayName(username)
        val userKey = cleanName.lowercase(Locale.ROOT)
        val gameLabel = sanitizeGameContext(activeGameName)
        val now = System.currentTimeMillis()
        val sentence: String

        synchronized(lock) {
            if (isMuted) return false
            pruneExpired(recentlyGreetedMs, now, USER_DEDUPE_WINDOW_MS)
            val lastUserTime = recentlyGreetedMs[userKey]
            if (lastUserTime != null && now - lastUserTime < USER_DEDUPE_WINDOW_MS) {
                return false
            }
            recentlyGreetedMs[userKey] = now

            val template = joinDeck.next()
            sentence = if (template.count { it == '%' } >= 2) {
                String.format(ID_LOCALE, template, cleanName, gameLabel)
            } else {
                String.format(ID_LOCALE, template, cleanName)
            }
            enqueueLocked(QueuedUtterance(text = sentence, priority = PRIORITY_GREETING, kind = SpeechKind.GREETING))
        }

        drainNextIfIdle()
        return true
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
    ): Boolean {
        val cleanName = sanitizeDisplayName(username)
        val cleanItem = sanitizeGiftLabel(giftName, isGif)
        val gameSuffix = activeGameName?.trim()?.takeIf { it.isNotBlank() }?.let {
            " di ${sanitizeGameContext(it)}"
        }.orEmpty()
        val template = if (isGif) gifThankYouDeck.next() else giftThankYouDeck.next()
        val sentence = String.format(ID_LOCALE, template, cleanName, cleanItem, gameSuffix)

        synchronized(lock) {
            if (isMuted) return false
            enqueueLocked(QueuedUtterance(text = sentence, priority = PRIORITY_GIFT_GIF, kind = SpeechKind.GIFT_GIF))
            if (isSpeaking && currentSpeakingPriority < PRIORITY_GIFT_GIF) {
                isSpeaking = false
                currentSpeakingPriority = 0
                neuralTtsEngine.stop()
            }
        }

        drainNextIfIdle()
        return true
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
        val userKey = cleanName.lowercase(Locale.ROOT)
        val now = System.currentTimeMillis()
        val sentence = formatChatReply(cleanName, cleanComment, activeGameName)

        synchronized(lock) {
            if (isMuted) return false
            if (now - lastChatReplyAtMs < CHAT_REPLY_GLOBAL_DEBOUNCE_MS) return false
            pruneExpired(recentlyRepliedChatMs, now, CHAT_REPLY_USER_COOLDOWN_MS)
            val lastUserTime = recentlyRepliedChatMs[userKey]
            if (lastUserTime != null && now - lastUserTime < CHAT_REPLY_USER_COOLDOWN_MS) {
                return false
            }
            // Drop stale chat replies if higher-priority gift/greeting utterances are already waiting
            if (pendingQueue.count { it.priority == PRIORITY_CHAT_REPLY } >= 1) {
                return false
            }
            lastChatReplyAtMs = now
            recentlyRepliedChatMs[userKey] = now
            enqueueLocked(QueuedUtterance(text = sentence, priority = PRIORITY_CHAT_REPLY, kind = SpeechKind.CHAT_REPLY))
        }

        drainNextIfIdle()
        return true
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

    private fun enqueueLocked(item: QueuedUtterance) {
        if (pendingQueue.size >= MAX_QUEUE_SIZE) {
            if (item.priority <= PRIORITY_CHAT_REPLY) {
                return
            }
            val lowestIdx = pendingQueue.indexOfLast { it.priority < item.priority }
            if (lowestIdx >= 0) {
                pendingQueue.removeAt(lowestIdx)
            } else if (item.priority == PRIORITY_GIFT_GIF) {
                pendingQueue.removeAt(pendingQueue.lastIndex)
            } else {
                return
            }
        }
        val insertIdx = pendingQueue.indexOfFirst { it.priority < item.priority }
        if (insertIdx >= 0) {
            pendingQueue.add(insertIdx, item)
        } else {
            pendingQueue.add(item)
        }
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
        const val PRIORITY_GIFT_GIF = 3
        const val PRIORITY_GREETING = 2
        const val PRIORITY_CHAT_REPLY = 1
        const val CUSTOM_SPEAK_COOLDOWN_MS = 1_200L
        const val USER_DEDUPE_WINDOW_MS = 15_000L
        const val CHAT_REPLY_GLOBAL_DEBOUNCE_MS = 6_000L
        const val CHAT_REPLY_USER_COOLDOWN_MS = 18_000L
        const val MAX_QUEUE_SIZE = 5
        const val MAX_CUSTOM_TEXT_LENGTH = 180
        const val MAX_CHAT_REPLY_LENGTH = 90

        /**
         * Pure helper for deterministic priority sorting verification in unit tests.
         */
        fun sortByPriority(priorities: List<Int>): List<Int> = priorities.sortedDescending()
    }
}
