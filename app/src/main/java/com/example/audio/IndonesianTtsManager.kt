package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

class IndonesianTtsManager(context: Context) {

    private val lock = Any()
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var isSpeaking = false

    private val shuffledDeck = ArrayDeque<String>()
    private val pendingQueue = ArrayDeque<String>()
    private val recentlyGreetedMs = LinkedHashMap<String, Long>()
    private var lastUsedTemplate: String? = null

    private val greetingTemplates = listOf(
        "Halo %s, yuk langsung tap-tap layar biar ikut balap!",
        "Selamat datang %s! Ayo masuk lintasan, kejar juara satu!",
        "Hai %s, gas langsung ikutan Balap Lari Live bareng kita!",
        "Wih %s baru gabung nih! Yuk lari sekencang mungkin ke garis finis!",
        "Welcome %s! Buruan tap-tap layar biar pelarimu makin ngebut!",
        "Asyik, %s udah masuk! Siap rebut posisi puncak nggak nih?",
        "Halo %s, arena Balap Lari lagi panas banget, ayo ikut seru-seruan!",
        "Mantap %s mampir! Langsung join lintasan dan salip lawanmu ya!",
        "Hai %s, jangan cuma nonton nih, yuk tap-tap biar ikut sprint!",
        "Selamat bergabung %s! Saatnya buktiin siapa pelari tercepat hari ini!",
        "Eits, ada %s masuk stadion! Gaspol terus sampai garis finis ya!",
        "Halo %s! Mawar bikin ngebut, donat bikin roket meluncur, yuk ikutan!",
        "Wah %s hadir! Ayo panaskan lintasan Balap Lari Live sekarang!",
        "Selamat datang di arena %s! Tap-tap terus jangan kasih kendor!",
        "Hai %s, semangat ya! Siapa tahu ronde ini kamu yang jadi juara!",
        "Oke %s udah di dalam! Langsung tancap gas ke lima ratus meter!",
        "Yo %s, welcome! Ajak pelarimu nyalip sampai posisi nomor satu!",
        "Seru nih, %s ikut meramaikan! Tap-tap layar biar makin kencang larinya!",
        "Halo %s, lintasan masih terbuka lebar! Ayo masuk dan rebut pialanya!",
        "Sip %s baru masuk! Gas lari bareng penonton lain sekarang juga!"
    )

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val idLocale = Locale.forLanguageTag("id-ID")
                val result = engine.setLanguage(idLocale)
                val ready = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
                if (!ready) {
                    engine.language = Locale.getDefault()
                }
                engine.setSpeechRate(1.04f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        synchronized(lock) {
                            isSpeaking = true
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        onUtteranceFinished()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        onUtteranceFinished()
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        onUtteranceFinished()
                    }
                })
                synchronized(lock) {
                    isReady = true
                }
                drainNextIfIdle()
            }
        }
    }

    fun speakGreetingIfAllowed(username: String): Boolean {
        val cleanName = sanitizeDisplayName(username)
        val userKey = cleanName.lowercase(Locale.ROOT)
        val now = System.currentTimeMillis()
        val sentence: String

        synchronized(lock) {
            // Bersihkan entri deduplikasi lama agar memori tetap ringan
            val iterator = recentlyGreetedMs.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (now - entry.value > USER_DEDUPE_WINDOW_MS) {
                    iterator.remove()
                }
            }

            // Cegah user yang sama disapa berulang kali dalam jeda singkat
            val lastUserTime = recentlyGreetedMs[userKey]
            if (lastUserTime != null && now - lastUserTime < USER_DEDUPE_WINDOW_MS) {
                return false
            }
            recentlyGreetedMs[userKey] = now

            val template = nextNoRepeatTemplate()
            sentence = String.format(Locale.forLanguageTag("id-ID"), template, cleanName)

            if (pendingQueue.size >= MAX_QUEUE_SIZE) {
                // Jika antrean penuh saat ramai, buang sapaan paling lama agar tetap fresh
                pendingQueue.removeFirst()
            }
            pendingQueue.addLast(sentence)
        }

        drainNextIfIdle()
        return true
    }

    private fun nextNoRepeatTemplate(): String {
        if (shuffledDeck.isEmpty()) {
            val freshDeck = greetingTemplates.shuffled()
            // Pastikan kalimat pertama putaran baru tidak langsung sama dengan kalimat terakhir
            val mutableDeck = freshDeck.toMutableList()
            if (mutableDeck.size > 1 && mutableDeck.first() == lastUsedTemplate) {
                val swapIdx = (1 until mutableDeck.size).random()
                val tmp = mutableDeck[0]
                mutableDeck[0] = mutableDeck[swapIdx]
                mutableDeck[swapIdx] = tmp
            }
            mutableDeck.forEach { shuffledDeck.addLast(it) }
        }
        val picked = shuffledDeck.removeFirst()
        lastUsedTemplate = picked
        return picked
    }

    private fun onUtteranceFinished() {
        synchronized(lock) {
            isSpeaking = false
        }
        drainNextIfIdle()
    }

    private fun drainNextIfIdle() {
        val nextSentence: String?
        val engine: TextToSpeech?
        synchronized(lock) {
            if (!isReady || isSpeaking || pendingQueue.isEmpty()) return
            engine = tts ?: return
            nextSentence = pendingQueue.removeFirst()
            isSpeaking = true
        }
        val speakResult = try {
            engine?.speak(
                nextSentence,
                TextToSpeech.QUEUE_ADD,
                null,
                "join_${UUID.randomUUID()}"
            ) ?: TextToSpeech.ERROR
        } catch (_: Exception) {
            TextToSpeech.ERROR
        }
        if (speakResult == TextToSpeech.ERROR) {
            synchronized(lock) {
                isSpeaking = false
            }
        }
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

    fun clearQueue() {
        synchronized(lock) {
            pendingQueue.clear()
        }
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        synchronized(lock) {
            isSpeaking = false
        }
    }

    fun shutdown() {
        synchronized(lock) {
            pendingQueue.clear()
            shuffledDeck.clear()
            recentlyGreetedMs.clear()
            isReady = false
            isSpeaking = false
        }
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }

    companion object {
        const val USER_DEDUPE_WINDOW_MS = 15_000L
        const val MAX_QUEUE_SIZE = 30
    }
}

