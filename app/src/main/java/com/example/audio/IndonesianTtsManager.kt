package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.game.RaceCommentaryEvent
import java.util.Locale
import java.util.UUID

class IndonesianTtsManager(context: Context) {

    private val lock = Any()
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var isSpeaking = false
    private var currentSpeakingPriority = 0
    private var currentSpeakingIsCommentary = false
    private var isCommentaryMuted = false
    private var lastCommentaryAtMs = 0L

    private val pendingQueue = mutableListOf<QueuedUtterance>()
    private val recentlyGreetedMs = LinkedHashMap<String, Long>()

    private val joinDeck = NoRepeatDeck(
        listOf(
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
            "Oke %s udah di dalam! Langsung tancap gas ke dua ribu meter!",
            "Yo %s, welcome! Ajak pelarimu nyalip sampai posisi nomor satu!",
            "Seru nih, %s ikut meramaikan! Tap-tap layar biar makin kencang larinya!",
            "Halo %s, lintasan masih terbuka lebar! Ayo masuk dan rebut pialanya!",
            "Sip %s baru masuk! Gas lari bareng penonton lain sekarang juga!"
        )
    )

    private val tribuneWelcomeBackDeck = NoRepeatDeck(
        listOf(
            "Selamat datang kembali di tribun, %s! Kumpulkan tiga ratus tap atau kirim mawar biar balik ke lintasan!",
            "Hai %s, welcome back di tribun penonton! Progres tap kamu tetap aman, ayo lanjutkan!",
            "Asyik %s balik lagi ke tribun! Kirim mawar atau gas tap sampai tiga ratus untuk masuk ronde berikutnya!",
            "Selamat datang kembali %s! Tetap dukung dari tribun dan rebut tiket comeback ke lintasan!"
        )
    )

    private val startDeck = NoRepeatDeck(
        listOf(
            "Bersedia, siap, mulailah balapan seru kita kali ini! Ayo tap-tap layar!",
            "Peluit berbunyi! Balap Lari Live resmi dimulai, gaspol semuanya!",
            "Saatnya tancap gas! Lomba sudah dimulai, siapa yang paling cepat hari ini?",
            "Ayo melesat! Balapan dimulai sekarang, terus tap-tap layar biar makin kencang!"
        )
    )

    private val overtakeDeck = NoRepeatDeck(
        listOf(
            "Luar biasa! %s berhasil menyalip dan memimpin di posisi pertama!",
            "Posisi satu berganti! Sekarang giliran %s yang mengambil alih pimpinan!",
            "Wih gila! %s melesat kencang dan resmi merebut peringkat pertama!",
            "Salip menyalip memanas! %s kini berada di urutan paling depan!",
            "Aksi hebat dari %s! Berhasil menyalip lawan dan jadi pemimpin balapan!"
        )
    )

    private val boostDeck = NoRepeatDeck(
        listOf(
            "Wih! %1\$s dapat dorongan boost dari %2\$s, melesat kencang!",
            "Gaspol! %1\$s makin ngebut setelah dapat kiriman %2\$s!",
            "Mantap banget! Energi %2\$s bikin %1\$s lari secepat kilat!",
            "Hati-hati semua! %1\$s sedang mode turbo berkat %2\$s!",
            "Kencang sekali! %1\$s dapat tambahan kecepatan dari %2\$s!"
        )
    )

    private val rocketDeck = NoRepeatDeck(
        listOf(
            "Gila banget! Peluncur roket dari %s aktif, semua lawan tertinggal jauh!",
            "Awas! %s menembakkan roket ke lintasan, balapan makin panas!",
            "Boom! Peluncur roket kiriman %s siap mengacak-acak posisi terdepan!",
            "Waduh gawat! %s baru saja meluncurkan serangan roket dahsyat!"
        )
    )

    private val hypeDeck = NoRepeatDeck(
        listOf(
            "Ayo kejar! Posisi pertama masih dikuasai %s, jangan mau kalah, terus tap-tap layar!",
            "Persaingan makin seru! Bisakah kalian menyalip %s dari puncak klasemen?",
            "Jangan kasih kendor! %s masih memimpin, ayo tap-tap lebih kencang lagi!",
            "Arena makin memanas! Kirim mawar untuk boost atau donat buat luncurkan roket!",
            "Yuk semangat! %s melaju di depan, siapa yang siap bikin kejutan di lintasan?"
        )
    )

    private val finalStretchDeck = NoRepeatDeck(
        listOf(
            "Garis finish sudah di depan mata! Siapa yang bakal jadi juara hari ini?",
            "Detik-detik terakhir menuju garis finis! Ayo tap-tap sekuat tenaga!",
            "Tinggal ratusan meter lagi! Persaingan penentuan juara makin menegangkan!",
            "Hampir sampai! Jangan berhenti sekarang, sprint habis menuju garis finis!"
        )
    )

    private val finishDeck = NoRepeatDeck(
        listOf(
            "Dan pemenangnya adalah %s! Sepuluh teratas otomatis lolos ke babak berikutnya, sedangkan sisanya harus ke tribun. Kirim mawar atau tiga ratus tap untuk kembali ke lintasan!",
            "Luar biasa! %s resmi finis pertama! Top sepuluh langsung lanjut ronde berikutnya, dan yang lainnya masuk tribun penonton. Ayo kirim mawar atau tap tiga ratus kali biar bisa main lagi!",
            "Selamat untuk %s sebagai juara! Sepuluh pelari teratas otomatis bertahan, sisanya ke tribun dulu ya. Kirim mawar atau kumpulkan tiga ratus tap untuk kembali beraksi!",
            "Balapan selesai! Tepuk tangan meriah untuk sang juara, %s! Top sepuluh lanjut ke babak berikutnya, dan peserta lain pindah ke tribun. Kirim mawar atau tiga ratus tap untuk balik ke lintasan!",
            "Kemenangan gemilang diraih oleh %s! Sepuluh besar otomatis lolos, yang lain siap-siap di tribun dan kirim mawar atau tiga ratus tap untuk masuk lagi!"
        )
    )

    private val reEntryDeck = NoRepeatDeck(
        listOf(
            "Mantap! %1\$s berhasil keluar dari tribun lewat %2\$s dan kembali masuk lintasan!",
            "Wih gokil! %1\$s menebus tiket comeback dari tribun dengan %2\$s!",
            "Penonton setia beraksi! %1\$s lolos dari tribun berkat %2\$s, siap bertarung lagi!",
            "Comeback keren! %1\$s resmi kembali ke arena balap setelah %2\$s!"
        )
    )

    private val hostLeadingDeck = NoRepeatDeck(
        listOf(
            "Wih, Host kita deni ginanjar lagi di posisi pertama! Ada yang berani nyalip? Ayo tap-tap layar!",
            "Ayo kejar! Host masih memimpin di depan, jangan mau kalah!",
            "Host kita lagi tancap gas di urutan satu! Yuk kirim mawar atau tap-tap lebih kencang buat nyalip!",
            "Gawat nih, bos lintasan deni ginanjar masih belum terkalahkan di posisi pertama! Siapa yang berani nantang?"
        )
    )

    private val hostOvertakenDeck = NoRepeatDeck(
        listOf(
            "Mantap! %s berhasil menyalip Host dan mengambil alih posisi!",
            "Luar biasa! %s sukses menumbangkan Host dari urutan terdepan!",
            "Wih gokil! Host kita tersalip oleh %s, balapan makin memanas!"
        )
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
                engine.setSpeechRate(GREETING_SPEECH_RATE)
                engine.setPitch(GREETING_PITCH)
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

    fun setCommentaryMuted(muted: Boolean) {
        var shouldStopActive = false
        synchronized(lock) {
            isCommentaryMuted = muted
            if (muted) {
                pendingQueue.removeAll { it.isCommentary }
                if (isSpeaking && currentSpeakingIsCommentary) {
                    shouldStopActive = true
                    isSpeaking = false
                    currentSpeakingPriority = 0
                    currentSpeakingIsCommentary = false
                }
            }
        }
        if (shouldStopActive) {
            try {
                tts?.stop()
            } catch (_: Exception) {
            }
            drainNextIfIdle()
        }
    }

    fun speakGreetingIfAllowed(username: String): Boolean {
        val cleanName = sanitizeDisplayName(username)
        val userKey = cleanName.lowercase(Locale.ROOT)
        val now = System.currentTimeMillis()
        val sentence: String

        synchronized(lock) {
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
            enqueueLocked(
                QueuedUtterance(
                    text = sentence,
                    priority = PRIORITY_LOW,
                    isCommentary = false
                )
            )
        }

        drainNextIfIdle()
        return true
    }

    fun speakTribuneWelcomeBackIfAllowed(username: String): Boolean {
        val cleanName = sanitizeDisplayName(username)
        val userKey = "tribune_${cleanName.lowercase(Locale.ROOT)}"
        val now = System.currentTimeMillis()
        val sentence: String

        synchronized(lock) {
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

            sentence = String.format(ID_LOCALE, tribuneWelcomeBackDeck.next(), cleanName)
            enqueueLocked(
                QueuedUtterance(
                    text = sentence,
                    priority = PRIORITY_LOW,
                    isCommentary = false
                )
            )
        }

        drainNextIfIdle()
        return true
    }

    fun speakRaceCommentary(event: RaceCommentaryEvent, isMuted: Boolean = false): Boolean {
        val now = System.currentTimeMillis()
        val isCritical: Boolean
        val priority: Int
        val sentence: String

        synchronized(lock) {
            isCommentaryMuted = isMuted
            if (isCommentaryMuted) return false

            when (event) {
                RaceCommentaryEvent.RaceStart -> {
                    isCritical = true
                    priority = PRIORITY_HIGH
                    sentence = startDeck.next()
                }
                is RaceCommentaryEvent.LeaderOvertake -> {
                    isCritical = false
                    priority = PRIORITY_HIGH
                    sentence = String.format(ID_LOCALE, overtakeDeck.next(), sanitizeDisplayName(event.runnerName))
                }
                is RaceCommentaryEvent.Boost -> {
                    isCritical = false
                    priority = PRIORITY_MEDIUM
                    val giftSpoken = sanitizeGiftLabel(event.giftLabel)
                    sentence = String.format(ID_LOCALE, boostDeck.next(), sanitizeDisplayName(event.runnerName), giftSpoken)
                }
                is RaceCommentaryEvent.Rocket -> {
                    isCritical = false
                    priority = PRIORITY_HIGH
                    sentence = String.format(ID_LOCALE, rocketDeck.next(), sanitizeDisplayName(event.senderName))
                }
                is RaceCommentaryEvent.PeriodicHype -> {
                    isCritical = false
                    priority = PRIORITY_MEDIUM
                    sentence = String.format(ID_LOCALE, hypeDeck.next(), sanitizeDisplayName(event.leaderName))
                }
                RaceCommentaryEvent.FinalStretch -> {
                    isCritical = true
                    priority = PRIORITY_HIGH
                    sentence = finalStretchDeck.next()
                }
                is RaceCommentaryEvent.RaceFinished -> {
                    isCritical = true
                    priority = PRIORITY_HIGH
                    sentence = String.format(ID_LOCALE, finishDeck.next(), sanitizeDisplayName(event.winnerName))
                }
                is RaceCommentaryEvent.TribuneReEntry -> {
                    isCritical = false
                    priority = PRIORITY_HIGH
                    val reason = if (!event.viaGift.isNullOrBlank()) {
                        "kiriman ${sanitizeGiftLabel(event.viaGift)}"
                    } else {
                        "tiga ratus tap layar"
                    }
                    sentence = String.format(ID_LOCALE, reEntryDeck.next(), sanitizeDisplayName(event.runnerName), reason)
                }
                RaceCommentaryEvent.HostLeading -> {
                    isCritical = false
                    priority = PRIORITY_HIGH
                    sentence = hostLeadingDeck.next()
                }
                is RaceCommentaryEvent.HostOvertaken -> {
                    isCritical = false
                    priority = PRIORITY_HIGH
                    sentence = String.format(ID_LOCALE, hostOvertakenDeck.next(), sanitizeDisplayName(event.runnerName))
                }
            }

            if (!isCritical && now - lastCommentaryAtMs < COMMENTARY_COOLDOWN_MS) {
                return false
            }
            lastCommentaryAtMs = now

            // Bersihkan komentar medium/hype lama jika sudah masuk momen penting baru
            if (event is RaceCommentaryEvent.RaceFinished) {
                pendingQueue.removeAll { it.isCommentary }
            } else if (event is RaceCommentaryEvent.RaceStart || event is RaceCommentaryEvent.FinalStretch) {
                pendingQueue.removeAll { it.isCommentary && it.priority <= PRIORITY_MEDIUM }
            }

            val item = QueuedUtterance(
                text = sentence,
                priority = priority,
                isCommentary = true
            )
            enqueueLocked(item)

            // Jika sedang menyapa penonton (prioritas rendah) lalu ada komentar penting, dahulukan komentator
            val shouldPreemptLow = isSpeaking && !currentSpeakingIsCommentary && priority >= PRIORITY_HIGH
            if (shouldPreemptLow) {
                isSpeaking = false
                currentSpeakingPriority = 0
                currentSpeakingIsCommentary = false
                try {
                    tts?.stop()
                } catch (_: Exception) {
                }
            }
        }

        drainNextIfIdle()
        return true
    }

    private fun enqueueLocked(item: QueuedUtterance) {
        if (pendingQueue.size >= MAX_QUEUE_SIZE) {
            val lowestIdx = pendingQueue.indexOfFirst { it.priority == PRIORITY_LOW }
            if (lowestIdx >= 0) {
                pendingQueue.removeAt(lowestIdx)
            } else {
                pendingQueue.removeAt(0)
            }
        }
        // Sisipkan sesuai urutan prioritas (tinggi di depan, FIFO untuk prioritas sama)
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
            currentSpeakingIsCommentary = false
        }
        drainNextIfIdle()
    }

    private fun drainNextIfIdle() {
        val nextItem: QueuedUtterance
        val engine: TextToSpeech
        synchronized(lock) {
            if (!isReady || isSpeaking || pendingQueue.isEmpty()) return
            engine = tts ?: return
            nextItem = pendingQueue.removeAt(0)
            if (nextItem.isCommentary && isCommentaryMuted) {
                return
            }
            isSpeaking = true
            currentSpeakingPriority = nextItem.priority
            currentSpeakingIsCommentary = nextItem.isCommentary
        }
        val speakResult = try {
            if (nextItem.isCommentary) {
                engine.setSpeechRate(COMMENTARY_SPEECH_RATE)
                engine.setPitch(COMMENTARY_PITCH)
            } else {
                engine.setSpeechRate(GREETING_SPEECH_RATE)
                engine.setPitch(GREETING_PITCH)
            }
            engine.speak(
                nextItem.text,
                TextToSpeech.QUEUE_ADD,
                null,
                if (nextItem.isCommentary) "comm_${UUID.randomUUID()}" else "join_${UUID.randomUUID()}"
            )
        } catch (_: Exception) {
            TextToSpeech.ERROR
        }
        if (speakResult == TextToSpeech.ERROR) {
            synchronized(lock) {
                isSpeaking = false
                currentSpeakingPriority = 0
                currentSpeakingIsCommentary = false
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

    private fun sanitizeGiftLabel(raw: String): String {
        val clean = raw
            .substringBefore("(")
            .replace(Regex("\\s+"), " ")
            .trim()
        return when {
            clean.equals("Rose", ignoreCase = true) -> "mawar"
            clean.isBlank() -> "gift"
            else -> clean
        }
    }

    fun clearQueue() {
        synchronized(lock) {
            pendingQueue.clear()
            isSpeaking = false
            currentSpeakingPriority = 0
            currentSpeakingIsCommentary = false
        }
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        synchronized(lock) {
            pendingQueue.clear()
            recentlyGreetedMs.clear()
            isReady = false
            isSpeaking = false
            currentSpeakingPriority = 0
            currentSpeakingIsCommentary = false
        }
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }

    private data class QueuedUtterance(
        val text: String,
        val priority: Int,
        val isCommentary: Boolean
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
        private const val COMMENTARY_SPEECH_RATE = 1.08f
        private const val COMMENTARY_PITCH = 1.06f
        private const val GREETING_SPEECH_RATE = 1.02f
        private const val GREETING_PITCH = 1.0f
        const val COMMENTARY_COOLDOWN_MS = 4_500L
        const val USER_DEDUPE_WINDOW_MS = 15_000L
        const val MAX_QUEUE_SIZE = 32
    }
}


