package com.example.audio

import android.content.Context
import java.util.Locale

/**
 * Natural Indonesian AI Voice manager powered by [NeuralTtsEngine] (with automatic fallback to
 * the device's built-in Indonesian TTS voice). Supports viewer join greetings, gift thank-yous,
 * and sanitized speech requests coming from the embedded Live Game Web JS bridge.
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

    private val pendingQueue = mutableListOf<QueuedUtterance>()
    private val recentlyGreetedMs = LinkedHashMap<String, Long>()

    private val joinDeck = NoRepeatDeck(
        listOf(
            "Halo %s, selamat datang di live kita!",
            "Hai %s, senang banget kamu sudah bergabung!",
            "Selamat datang %s! Yuk ikut seru-seruan bareng kita di Live Game Web!",
            "Wih %s baru masuk nih! Jangan lupa tap-tap layar dan komen ya!",
            "Welcome %s! Semoga terhibur di siaran hari ini!",
            "Halo %s, mantap sudah mampir! Ramaikan kolom komentar ya!",
            "Hai %s, selamat bergabung! Nikmati keseruan game web bareng semua penonton!"
        )
    )

    private val giftThankYouDeck = NoRepeatDeck(
        listOf(
            "Terima kasih banyak %1\$s untuk kiriman %2\$s!",
            "Wah mantap! Makasih banget %1\$s sudah kasih %2\$s!",
            "Keren sekali %1\$s! Terima kasih atas dukungan %2\$s-nya!",
            "Makasih ya %1\$s untuk gift %2\$s! Sukses selalu!"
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

    fun speakGreetingIfAllowed(username: String): Boolean {
        val cleanName = sanitizeDisplayName(username)
        val userKey = cleanName.lowercase(Locale.ROOT)
        val now = System.currentTimeMillis()
        val sentence: String

        synchronized(lock) {
            if (isMuted) return false
            val iterator = recentlyGreetedMs.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (now - entry.value > USER_DEDUPE_WINDOW_MS) {
                    iterator.remove()
                }
            }

            val lastUserTime = recentlyGreetedMs[userKey]
            if (lastUserTime != null && now - lastUserTime < USER_DEDUPE_WINDOW_MS) {
                return false
            }
            recentlyGreetedMs[userKey] = now

            sentence = String.format(ID_LOCALE, joinDeck.next(), cleanName)
            enqueueLocked(QueuedUtterance(text = sentence, priority = PRIORITY_LOW))
        }

        drainNextIfIdle()
        return true
    }

    fun speakGiftThankYou(username: String, giftName: String): Boolean {
        val cleanName = sanitizeDisplayName(username)
        val cleanGift = sanitizeGiftLabel(giftName)
        val sentence = String.format(ID_LOCALE, giftThankYouDeck.next(), cleanName, cleanGift)

        synchronized(lock) {
            if (isMuted) return false
            enqueueLocked(QueuedUtterance(text = sentence, priority = PRIORITY_HIGH))
            val shouldPreemptLow = isSpeaking && currentSpeakingPriority < PRIORITY_HIGH
            if (shouldPreemptLow) {
                isSpeaking = false
                currentSpeakingPriority = 0
                neuralTtsEngine.stop()
            }
        }

        drainNextIfIdle()
        return true
    }

    fun speakCustomText(rawText: String): Boolean {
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
            enqueueLocked(QueuedUtterance(text = cleaned, priority = PRIORITY_MEDIUM))
        }

        drainNextIfIdle()
        return true
    }

    fun speakTestVoice(volumeOverride: Float? = null) {
        neuralTtsEngine.speakTestVoice(volumeOverride = volumeOverride)
    }

    private fun enqueueLocked(item: QueuedUtterance) {
        if (pendingQueue.size >= MAX_QUEUE_SIZE) {
            if (item.priority == PRIORITY_LOW) {
                return
            }
            val lowestIdx = pendingQueue.indexOfFirst { it.priority == PRIORITY_LOW }
            if (lowestIdx >= 0) {
                pendingQueue.removeAt(lowestIdx)
            } else {
                pendingQueue.removeAt(0)
            }
        }
        val insertIdx = pendingQueue.indexOfFirst { it.priority < item.priority }
        if (insertIdx >= 0) {
            pendingQueue.add(insertIdx, item)
        } else {
            pendingQueue.add(item)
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
            isCommentator = nextItem.priority >= PRIORITY_MEDIUM,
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

    private fun sanitizeGiftLabel(raw: String): String {
        val clean = raw
            .substringBefore("(")
            .replace(Regex("\\s+"), " ")
            .trim()
        return when {
            clean.equals("Rose", ignoreCase = true) -> "mawar"
            clean.isBlank() -> "gift"
            else -> clean.take(40)
        }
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
            isSpeaking = false
            currentSpeakingPriority = 0
        }
        neuralTtsEngine.shutdown()
    }

    private data class QueuedUtterance(
        val text: String,
        val priority: Int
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
        private const val PRIORITY_HIGH = 3
        private const val PRIORITY_MEDIUM = 2
        private const val PRIORITY_LOW = 1
        const val CUSTOM_SPEAK_COOLDOWN_MS = 1_200L
        const val USER_DEDUPE_WINDOW_MS = 15_000L
        const val MAX_QUEUE_SIZE = 4
        const val MAX_CUSTOM_TEXT_LENGTH = 180
    }
}
