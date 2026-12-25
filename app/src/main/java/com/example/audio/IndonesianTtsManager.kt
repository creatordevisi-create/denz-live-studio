package com.example.audio

import android.content.Context
import com.example.game.MysteryBoxEffectKind
import com.example.game.RaceCommentaryEvent
import com.example.game.SabotageEffectKind
import com.example.game.TrackObstacleKind
import com.example.game.TugCommentaryEvent
import com.example.game.TugTeam
import java.util.Locale

class IndonesianTtsManager(
    context: Context,
    private val neuralTtsEngine: NeuralTtsEngine = NeuralTtsEngine(context.applicationContext)
) {

    private val lock = Any()
    private var isSpeaking = false
    private var currentSpeakingPriority = 0
    private var currentSpeakingIsCommentary = false
    private var isCommentaryMuted = false
    private var lastCommentaryAtMs = 0L
    private var lastTugCommentaryAtMs = 0L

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
            "Ronde satu penyisihan dimulai! Semua peserta berlomba merebut sepuluh besar menuju semifinal, ayo tap-tap layar!",
            "Peluit berbunyi! Ronde satu penyisihan Balap Lari Live resmi dimulai! Sepuluh teratas akan lolos ke ronde dua!",
            "Saatnya tancap gas! Ronde penyisihan dimulai sekarang, kejar sepuluh besar untuk lanjut ke semifinal!"
        )
    )

    private val round2StartDeck = NoRepeatDeck(
        listOf(
            "Ronde dua semifinal dimulai! Sepuluh pelari terbaik bertarung memperebutkan lima tiket ke final penentuan!",
            "Semifinal resmi dimulai! Hanya lima besar yang lolos ke babak final, ayo tap-tap lebih kencang!",
            "Peluit semifinal berbunyi! Sepuluh besar kembali dari nol meter, kejar lima besar menuju final!"
        )
    )

    private val round3StartDeck = NoRepeatDeck(
        listOf(
            "Ronde tiga final penentuan dimulai! Lima pelari terkuat beradu cepat memperebutkan gelar juara satu!",
            "Babak final resmi dimulai! Siapa di antara lima besar yang akan naik podium juara satu hari ini?",
            "Saatnya penentuan juara! Final lima besar Balap Lari Live dimulai sekarang, gaspol sampai garis finis!"
        )
    )

    private val round1ResultDeck = NoRepeatDeck(
        listOf(
            "Ronde satu selesai! %1\$s finis terdepan, dan %2\$d pelari terbaik resmi lolos ke ronde dua semifinal! Yang belum lolos ke tribun dulu ya, tetap dukung dengan angka atau gift!",
            "Penyisihan berakhir! Selamat kepada %2\$d besar yang dipimpin %1\$s lolos ke ronde dua semifinal! Penonton di tribun tetap bisa memberi boost ke lintasan!"
        )
    )

    private val round2ResultDeck = NoRepeatDeck(
        listOf(
            "Semifinal selesai! %1\$s tampil gemilang dan %2\$d besar resmi melaju ke ronde tiga final penentuan! Bersiap untuk perebutan piala juara!",
            "Luar biasa! %2\$d pelari terbaik dipimpin %1\$s lolos ke babak final! Yang lain ke tribun dulu dan dukung jagoanmu di final!"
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
            "Final selesai! Dan juara satu turnamen kali ini adalah %s! Turnamen akan segera kembali ke ronde satu untuk semua penonton!",
            "Luar biasa! %s resmi menjadi juara satu di babak final! Sebentar lagi kita mulai ulang dari ronde satu penyisihan!",
            "Selamat untuk %s sebagai juara utama! Tepuk tangan meriah untuk seluruh finalis, sebentar lagi semua penonton bisa ikut lagi di ronde satu!",
            "Balapan final berakhir! Kemenangan gemilang diraih oleh %s! Siapkan jarimu untuk turnamen ronde satu berikutnya!"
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

    private val mysteryTurboDeck = NoRepeatDeck(
        listOf(
            "Kejutan Mystery Box! %s dapat Turbo Boost dan langsung melesat kencang!",
            "Hoki banget! %s buka kotak misteri dan dapat kecepatan turbo!",
            "Wih gokil! %s nemu Turbo Boost dari Mystery Box, siap menyalip lawan!"
        )
    )

    private val mysteryShieldDeck = NoRepeatDeck(
        listOf(
            "Mantap! %s dapat Perisai Kebal dari Mystery Box, aman dari roket dan jebakan!",
            "Beruntung sekali! %s dilindungi Perisai Kebal selama lima detik!",
            "Keren! Kotak misteri memberi %s perisai pelindung anti rintangan!"
        )
    )

    private val mysterySlipDeck = NoRepeatDeck(
        listOf(
            "Zonk! %s dapat jebakan dari Mystery Box dan langsung terpeleset!",
            "Aduh apes! Kotak misteri malah bikin %s terpeleset di lintasan!"
        )
    )

    private val bananaSlipDeck = NoRepeatDeck(
        listOf(
            "Aduh! %s menginjak kulit pisang di lintasan dan langsung terpeleset!",
            "Waduh kasihan! %s kepeleset kulit pisang, kesempatan buat lawan menyalip!",
            "Ups! %s terjatuh gara-gara jebakan kulit pisang di lintasan!"
        )
    )

    private val mudSlipDeck = NoRepeatDeck(
        listOf(
            "Awas lumpur! %s terperosok ke genangan lumpur dan melambat!",
            "Waduh! %s menginjak genangan lumpur di lintasan, larinya jadi tertahan!",
            "Hati-hati! %s kena jebakan lumpur dan langsung pusing!"
        )
    )

    private val tugStartDeck = NoRepeatDeck(
        listOf(
            "Peluit berbunyi! Tarik Tambang Live resmi dimulai! Ketik satu untuk Tim Merah, ketik dua untuk Tim Biru!",
            "Ayo tarik sekuat tenaga! Pertandingan Tarik Tambang dimulai sekarang!",
            "Siapa yang paling kuat hari ini? Tim Merah dan Tim Biru mulai beradu tenaga!"
        )
    )

    private val tugDominateDeck = NoRepeatDeck(
        listOf(
            "%s mulai mendominasi tarikan di tengah lapangan!",
            "Luar biasa! %s menarik tambang dengan tenaga penuh dan memimpin!",
            "Wih gila! %s mulai unggul dan menggeser pita penanda!"
        )
    )

    private val tugNearBoundaryDeck = NoRepeatDeck(
        listOf(
            "Awas! Pita tambang hampir menyentuh garis batas kemenangan %s!",
            "Detik-detik krusial! %s tinggal sedikit lagi menuju kemenangan mutlak!",
            "Tahan semuanya! Pita sudah sangat dekat dengan garis akhir %s!"
        )
    )

    private val tugGiftBurstDeck = NoRepeatDeck(
        listOf(
            "Dahsyat! Kiriman %1\$s dari %2\$s memberi tenaga super untuk %3\$s!",
            "Boom! %2\$s mengirim %1\$s, tarikan %3\$s langsung melesat kuat!",
            "Gila banget! Dukungan %1\$s dari %2\$s mengguncang arena untuk %3\$s!"
        )
    )

    private val tugVictoryDeck = NoRepeatDeck(
        listOf(
            "Kemenangan mutlak! %1\$s resmi memenangkan Tarik Tambang ronde ini! M V P terbaik adalah %2\$s!",
            "Luar biasa! %1\$s berhasil menarik lawan melewati garis batas! Selamat untuk sang M V P, %2\$s!",
            "Pertandingan berakhir! Juara ronde ini adalah %1\$s dengan pemain terbaik %2\$s!"
        )
    )

    fun setCommentaryMuted(muted: Boolean) {
        var shouldStopActive = false
        synchronized(lock) {
            isCommentaryMuted = muted
            if (muted) {
                pendingQueue.clear()
                if (isSpeaking) {
                    shouldStopActive = true
                    isSpeaking = false
                    currentSpeakingPriority = 0
                    currentSpeakingIsCommentary = false
                }
            }
        }
        neuralTtsEngine.setMuted(muted)
        if (shouldStopActive) {
            neuralTtsEngine.stop()
        }
    }

    fun setNeuralTtsEnabled(enabled: Boolean) {
        val hadActiveSpeech: Boolean
        synchronized(lock) {
            hadActiveSpeech = isSpeaking
            if (hadActiveSpeech) {
                isSpeaking = false
                currentSpeakingPriority = 0
                currentSpeakingIsCommentary = false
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
                is RaceCommentaryEvent.RaceStart -> {
                    isCritical = true
                    priority = PRIORITY_HIGH
                    sentence = when (event.round) {
                        2 -> round2StartDeck.next()
                        3 -> round3StartDeck.next()
                        else -> startDeck.next()
                    }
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
                is RaceCommentaryEvent.RoundResult -> {
                    isCritical = true
                    priority = PRIORITY_HIGH
                    val leaderClean = sanitizeDisplayName(event.leaderName)
                    val deck = if (event.completedRound == 1) round1ResultDeck else round2ResultDeck
                    sentence = String.format(ID_LOCALE, deck.next(), leaderClean, event.qualifierCount)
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
                is RaceCommentaryEvent.MysteryBoxEffect -> {
                    isCritical = false
                    priority = PRIORITY_MEDIUM
                    val deck = when (event.effectKind) {
                        MysteryBoxEffectKind.TURBO_BOOST -> mysteryTurboDeck
                        MysteryBoxEffectKind.SHIELD -> mysteryShieldDeck
                        MysteryBoxEffectKind.SLIP -> mysterySlipDeck
                    }
                    sentence = String.format(ID_LOCALE, deck.next(), sanitizeDisplayName(event.runnerName))
                }
                is RaceCommentaryEvent.ObstacleSlip -> {
                    isCritical = false
                    priority = PRIORITY_MEDIUM
                    val deck = when (event.obstacleKind) {
                        TrackObstacleKind.BANANA_PEEL -> bananaSlipDeck
                        TrackObstacleKind.MUD_PUDDLE -> mudSlipDeck
                        TrackObstacleKind.MYSTERY_BOX -> mysterySlipDeck
                    }
                    sentence = String.format(ID_LOCALE, deck.next(), sanitizeDisplayName(event.runnerName))
                }
                is RaceCommentaryEvent.SabotageHit -> {
                    isCritical = true
                    priority = PRIORITY_HIGH
                    val targetClean = sanitizeDisplayName(event.targetName)
                    val senderClean = sanitizeDisplayName(event.senderName)
                    sentence = when (event.kind) {
                        SabotageEffectKind.BOMB -> "Awas! $targetClean kena bom dari $senderClean!"
                        SabotageEffectKind.LIGHTNING -> "Wah! Petir menyambar $targetClean!"
                        SabotageEffectKind.BANANA -> "Ups! $targetClean terpeleset kulit pisang!"
                        SabotageEffectKind.ICE -> "Brrr! $targetClean membeku kena es!"
                        SabotageEffectKind.WIND -> "Wuuush! $targetClean tertiup angin topan!"
                        SabotageEffectKind.MUD -> "Aduh! $targetClean kena cipratan lumpur!"
                        SabotageEffectKind.ROCK -> "Awas! $targetClean kesandung batu!"
                        SabotageEffectKind.GLUE -> "Waduh! Kaki $targetClean nempel kena lem!"
                        SabotageEffectKind.SMOKE -> "Kabut! $targetClean kena bom asap!"
                        SabotageEffectKind.HAMMER -> "Bonk! $targetClean digeplak palu kartun!"
                    }
                }
                RaceCommentaryEvent.SprintAkhir -> {
                    isCritical = true
                    priority = PRIORITY_HIGH
                    sentence = "Waktunya Sprint Akhir! Ayo bantu tap-tap, semua poin jadi dua kali lipat!"
                }
            }

            if (!isCritical && now - lastCommentaryAtMs < COMMENTARY_COOLDOWN_MS) {
                return false
            }
            lastCommentaryAtMs = now

            // Bersihkan komentar medium/hype lama jika sudah masuk momen penting baru
            if (event is RaceCommentaryEvent.RaceFinished || event is RaceCommentaryEvent.RoundResult) {
                pendingQueue.removeAll { it.isCommentary }
            } else if (event is RaceCommentaryEvent.RaceStart ||
                event is RaceCommentaryEvent.FinalStretch ||
                event is RaceCommentaryEvent.SprintAkhir
            ) {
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
                neuralTtsEngine.stop()
            }
        }

        drainNextIfIdle()
        return true
    }

    fun speakTugOfWarCommentary(event: TugCommentaryEvent, isMuted: Boolean = false): Boolean {
        val now = System.currentTimeMillis()
        val isCritical: Boolean
        val priority: Int
        val sentence: String

        fun teamName(team: TugTeam): String =
            if (team == TugTeam.RED) "Tim Merah" else "Tim Biru"

        synchronized(lock) {
            isCommentaryMuted = isMuted
            if (isCommentaryMuted) return false

            when (event) {
                TugCommentaryEvent.MatchStart -> {
                    isCritical = true
                    priority = PRIORITY_HIGH
                    sentence = tugStartDeck.next()
                }
                is TugCommentaryEvent.TeamDominating -> {
                    isCritical = false
                    priority = PRIORITY_MEDIUM
                    sentence = String.format(ID_LOCALE, tugDominateDeck.next(), teamName(event.team))
                }
                is TugCommentaryEvent.NearBoundary -> {
                    isCritical = false
                    priority = PRIORITY_HIGH
                    sentence = String.format(ID_LOCALE, tugNearBoundaryDeck.next(), teamName(event.team))
                }
                is TugCommentaryEvent.GiftBurst -> {
                    isCritical = false
                    priority = PRIORITY_HIGH
                    val giftSpoken = sanitizeGiftLabel(event.giftName)
                    val sender = sanitizeDisplayName(event.senderName)
                    sentence = String.format(ID_LOCALE, tugGiftBurstDeck.next(), giftSpoken, sender, teamName(event.team))
                }
                is TugCommentaryEvent.TeamVictory -> {
                    isCritical = true
                    priority = PRIORITY_HIGH
                    val mvp = sanitizeDisplayName(event.mvpName)
                    sentence = String.format(ID_LOCALE, tugVictoryDeck.next(), teamName(event.team), mvp)
                }
            }

            if (!isCritical && now - lastTugCommentaryAtMs < TUG_COMMENTARY_COOLDOWN_MS) {
                return false
            }
            lastTugCommentaryAtMs = now

            if (event is TugCommentaryEvent.TeamVictory) {
                pendingQueue.removeAll { it.isCommentary }
            } else if (event is TugCommentaryEvent.MatchStart) {
                pendingQueue.removeAll { it.isCommentary && it.priority <= PRIORITY_MEDIUM }
            }

            enqueueLocked(
                QueuedUtterance(
                    text = sentence,
                    priority = priority,
                    isCommentary = true
                )
            )

            val shouldPreemptLow = isSpeaking && !currentSpeakingIsCommentary && priority >= PRIORITY_HIGH
            if (shouldPreemptLow) {
                isSpeaking = false
                currentSpeakingPriority = 0
                currentSpeakingIsCommentary = false
                neuralTtsEngine.stop()
            }
        }

        drainNextIfIdle()
        return true
    }

    private fun enqueueLocked(item: QueuedUtterance) {
        if (pendingQueue.size >= MAX_QUEUE_SIZE) {
            if (item.priority == PRIORITY_LOW) {
                // Antrean penuh: abaikan sapaan member masuk agar tidak memblokir memori dan CPU
                return
            }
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
        synchronized(lock) {
            if (isSpeaking || isCommentaryMuted || pendingQueue.isEmpty()) return
            nextItem = pendingQueue.removeAt(0)
            isSpeaking = true
            currentSpeakingPriority = nextItem.priority
            currentSpeakingIsCommentary = nextItem.isCommentary
        }
        neuralTtsEngine.speak(
            text = nextItem.text,
            isCommentator = nextItem.isCommentary,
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
        neuralTtsEngine.stop()
    }

    fun shutdown() {
        synchronized(lock) {
            pendingQueue.clear()
            recentlyGreetedMs.clear()
            isSpeaking = false
            currentSpeakingPriority = 0
            currentSpeakingIsCommentary = false
        }
        neuralTtsEngine.shutdown()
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
        const val TUG_COMMENTARY_COOLDOWN_MS = 1_600L
        const val USER_DEDUPE_WINDOW_MS = 15_000L
        const val MAX_QUEUE_SIZE = 3
    }
}


