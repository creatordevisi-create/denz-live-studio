package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pengelola audio ringan untuk mini-game "Balap Lari Live":
 * - Backsound ceria berulang (MediaPlayer looping) saat lomba berlangsung
 * - SFX rendah latensi (SoundPool): countdown 3-2-1, GO!, sorak penonton, boost power-up, & ledakan roket
 * - Otomatis memakai file MP3/OGG custom di `res/raw/` jika ada:
 *   (`race_bgm`, `sfx_countdown`, `sfx_go`, `sfx_cheer`, `sfx_boost`, `sfx_explosion`).
 *   Jika belum tersedia, sistem menyintesis file WAV arcade bawaan ke cache agar langsung berbunyi.
 */
class RaceSoundManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val appContext = context.applicationContext

    private var soundPool: SoundPool? = null
    private var bgmPlayer: MediaPlayer? = null
    private var bgmFile: File? = null
    private var bgmResId: Int = 0
    private var rocketRumblePlayer: MediaPlayer? = null
    private var rocketRumbleFile: File? = null
    private var rocketRumbleResId: Int = 0

    private var countdownSoundId: Int = 0
    private var goSoundId: Int = 0
    private var cheerSoundId: Int = 0
    private var boostSoundId: Int = 0
    private var rocketLaunchSoundId: Int = 0
    private var explosionSoundId: Int = 0
    private var mysteryBoxSoundId: Int = 0
    private var slipSoundId: Int = 0
    private var victoryFanfareSoundId: Int = 0

    @Volatile
    private var isInitialized: Boolean = false

    @Volatile
    private var isMuted: Boolean = false

    @Volatile
    private var bgmVolume: Float = 0.35f

    @Volatile
    private var sfxVolume: Float = 0.65f

    @Volatile
    private var shouldPlayBgm: Boolean = false

    @Volatile
    private var isHostPaused: Boolean = false

    @Volatile
    private var isRocketRumbleActive: Boolean = false

    private var lastOvertakeCheerMs: Long = 0L
    private var lastSlipSfxMs: Long = 0L

    init {
        initAudioAsync()
    }

    private fun initAudioAsync() {
        scope.launch {
            runCatching {
                val sfxAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()

                val pool = SoundPool.Builder()
                    .setMaxStreams(6)
                    .setAudioAttributes(sfxAttrs)
                    .build()
                soundPool = pool

                val audioDir = File(appContext.cacheDir, "race_audio").apply { mkdirs() }

                // Cek res/raw/ terlebih dahulu; bila tidak ada, buat WAV bawaan ringan di cache
                countdownSoundId = loadSfx(pool, "sfx_countdown", File(audioDir, "sfx_countdown_v1.wav")) {
                    buildToneWav(
                        sampleRate = SAMPLE_RATE,
                        durationSec = 0.16f,
                        startFreqHz = 880f,
                        endFreqHz = 880f,
                        gain = 0.62f,
                        waveform = Waveform.TRIANGLE
                    )
                }
                goSoundId = loadSfx(pool, "sfx_go", File(audioDir, "sfx_go_v1.wav")) {
                    buildGoFanfareWav(SAMPLE_RATE)
                }
                cheerSoundId = loadSfx(pool, "sfx_cheer", File(audioDir, "sfx_cheer_v2.wav")) {
                    buildCrowdCheerWav(SAMPLE_RATE)
                }
                boostSoundId = loadSfx(pool, "sfx_boost", File(audioDir, "sfx_boost_v1.wav")) {
                    buildBoostWhooshWav(SAMPLE_RATE)
                }
                rocketLaunchSoundId = loadSfx(pool, "sfx_rocket_launch", File(audioDir, "sfx_rocket_launch_v1.wav")) {
                    buildRocketLaunchWav(SAMPLE_RATE)
                }
                explosionSoundId = loadSfx(pool, "sfx_explosion", File(audioDir, "sfx_explosion_v3.wav")) {
                    buildExplosionWav(SAMPLE_RATE)
                }
                mysteryBoxSoundId = loadSfx(pool, "sfx_mystery", File(audioDir, "sfx_mystery_v1.wav")) {
                    buildMysteryBoxChimeWav(SAMPLE_RATE)
                }
                slipSoundId = loadSfx(pool, "sfx_slip", File(audioDir, "sfx_slip_v1.wav")) {
                    buildObstacleSlipWav(SAMPLE_RATE)
                }
                victoryFanfareSoundId = loadSfx(pool, "sfx_victory", File(audioDir, "sfx_victory_v1.wav")) {
                    buildVictoryFanfareWav(SAMPLE_RATE)
                }

                rocketRumbleResId = findRawResId("sfx_rocket_rumble")
                if (rocketRumbleResId == 0) {
                    val file = File(audioDir, "sfx_rocket_rumble_v1.wav")
                    if (!file.exists() || file.length() < 1024L) {
                        writeBytesAtomic(file, buildRocketRumbleLoopWav(SAMPLE_RATE))
                    }
                    rocketRumbleFile = file
                }

                bgmResId = findRawResId("race_bgm")
                if (bgmResId == 0) {
                    val file = File(audioDir, "race_bgm_v1.wav")
                    if (!file.exists() || file.length() < 1024L) {
                        writeBytesAtomic(file, buildCheerfulRaceBgmWav(SAMPLE_RATE))
                    }
                    bgmFile = file
                }

                isInitialized = true
                syncBgmPlayback()
                syncRocketRumblePlayback()
            }
        }
    }

    fun updateAudioState(
        bgmVolume: Float,
        sfxVolume: Float,
        isMuted: Boolean,
        shouldPlayBgm: Boolean
    ) {
        this.bgmVolume = bgmVolume.coerceIn(0f, 1f)
        this.sfxVolume = sfxVolume.coerceIn(0f, 1f)
        this.isMuted = isMuted
        this.shouldPlayBgm = shouldPlayBgm
        if (!shouldPlayBgm) {
            isRocketRumbleActive = false
        }
        syncBgmPlayback()
        syncRocketRumblePlayback()
    }

    fun onHostPause() {
        isHostPaused = true
        pauseBgmInternal()
        pauseRocketRumbleInternal()
    }

    fun onHostResume() {
        isHostPaused = false
        syncBgmPlayback()
        syncRocketRumblePlayback()
    }

    fun handleEvent(event: RaceSoundEvent, duckForTts: Boolean = false) {
        when (event) {
            RaceSoundEvent.CountdownBeep -> playSfx(countdownSoundId, 0.95f)
            RaceSoundEvent.CountdownGo -> {
                playSfx(goSoundId, 1.0f)
                playSfx(cheerSoundId, 0.95f)
            }
            RaceSoundEvent.LeaderOvertake -> {
                val now = System.currentTimeMillis()
                if (now - lastOvertakeCheerMs >= OVERTAKE_CHEER_COOLDOWN_MS) {
                    lastOvertakeCheerMs = now
                    playSfx(cheerSoundId, 0.85f)
                }
            }
            RaceSoundEvent.FinalStretch -> playSfx(cheerSoundId, 1.0f)
            RaceSoundEvent.BoostPowerUp -> playSfx(boostSoundId, 0.92f)
            RaceSoundEvent.RocketLaunch -> {
                playSfx(rocketLaunchSoundId, 0.95f)
                isRocketRumbleActive = true
                syncRocketRumblePlayback()
            }
            RaceSoundEvent.RocketExplosion -> {
                isRocketRumbleActive = false
                pauseRocketRumbleInternal()
                playSfx(explosionSoundId, 1.0f)
            }
            RaceSoundEvent.MysteryBoxPickup -> playSfx(mysteryBoxSoundId, 0.90f)
            RaceSoundEvent.ObstacleSlip -> {
                val now = System.currentTimeMillis()
                if (now - lastSlipSfxMs >= SLIP_SFX_COOLDOWN_MS) {
                    lastSlipSfxMs = now
                    playSfx(slipSoundId, 0.92f)
                }
            }
            RaceSoundEvent.RaceFinished -> {
                isRocketRumbleActive = false
                pauseRocketRumbleInternal()
                val ttsScale = if (duckForTts) 0.40f else 0.92f
                playSfx(victoryFanfareSoundId, 0.95f * ttsScale)
                playSfx(cheerSoundId, 0.78f * ttsScale)
            }
        }
    }

    private fun playSfx(soundId: Int, volumeScale: Float) {
        if (!isInitialized || isMuted || isHostPaused || soundId == 0) return
        val vol = (sfxVolume * volumeScale).coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        runCatching {
            soundPool?.play(soundId, vol, vol, 1, 0, 1.0f)
        }
    }

    @Synchronized
    private fun syncBgmPlayback() {
        if (!isInitialized) return
        val effectiveVol = if (isMuted || isHostPaused) 0f else bgmVolume
        if (!shouldPlayBgm || effectiveVol <= 0.01f) {
            pauseBgmInternal()
            return
        }
        runCatching {
            val player = bgmPlayer ?: createBgmPlayer()?.also { bgmPlayer = it } ?: return
            player.setVolume(effectiveVol, effectiveVol)
            if (!player.isPlaying) {
                player.start()
            }
        }
    }

    @Synchronized
    private fun pauseBgmInternal() {
        runCatching {
            val player = bgmPlayer
            if (player != null && player.isPlaying) {
                player.pause()
            }
        }
    }

    @Synchronized
    private fun syncRocketRumblePlayback() {
        if (!isInitialized) return
        val effectiveVol = if (isMuted || isHostPaused) 0f else (sfxVolume * 0.68f).coerceIn(0f, 1f)
        if (!isRocketRumbleActive || effectiveVol <= 0.01f) {
            pauseRocketRumbleInternal()
            return
        }
        runCatching {
            val player = rocketRumblePlayer ?: createLoopPlayer(
                resId = rocketRumbleResId,
                file = rocketRumbleFile,
                contentType = AudioAttributes.CONTENT_TYPE_SONIFICATION
            )?.also { rocketRumblePlayer = it } ?: return
            player.setVolume(effectiveVol, effectiveVol)
            if (!player.isPlaying) {
                player.seekTo(0)
                player.start()
            }
        }
    }

    @Synchronized
    private fun pauseRocketRumbleInternal() {
        runCatching {
            val player = rocketRumblePlayer
            if (player != null && player.isPlaying) {
                player.pause()
            }
        }
    }

    private fun createBgmPlayer(): MediaPlayer? = createLoopPlayer(
        resId = bgmResId,
        file = bgmFile,
        contentType = AudioAttributes.CONTENT_TYPE_MUSIC
    )

    private fun createLoopPlayer(
        resId: Int,
        file: File?,
        contentType: Int
    ): MediaPlayer? {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(contentType)
            .build()
        return runCatching {
            MediaPlayer().apply {
                setAudioAttributes(attrs)
                isLooping = true
                if (resId != 0) {
                    val uri = Uri.parse("android.resource://${appContext.packageName}/$resId")
                    setDataSource(appContext, uri)
                } else {
                    val target = file ?: return null
                    setDataSource(target.absolutePath)
                }
                prepare()
            }
        }.getOrNull()
    }

    fun release() {
        scope.cancel()
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
        }
        bgmPlayer = null
        runCatching {
            rocketRumblePlayer?.stop()
            rocketRumblePlayer?.release()
        }
        rocketRumblePlayer = null
        runCatching {
            soundPool?.release()
        }
        soundPool = null
        isInitialized = false
    }

    private fun findRawResId(name: String): Int =
        appContext.resources.getIdentifier(name, "raw", appContext.packageName)

    private fun loadSfx(
        pool: SoundPool,
        rawName: String,
        fallbackFile: File,
        synthProvider: () -> ByteArray
    ): Int {
        val resId = findRawResId(rawName)
        if (resId != 0) {
            return pool.load(appContext, resId, 1)
        }
        if (!fallbackFile.exists() || fallbackFile.length() < 256L) {
            writeBytesAtomic(fallbackFile, synthProvider())
        }
        return pool.load(fallbackFile.absolutePath, 1)
    }

    private fun writeBytesAtomic(target: File, bytes: ByteArray) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        FileOutputStream(tmp).use { it.write(bytes) }
        if (target.exists()) target.delete()
        tmp.renameTo(target)
    }

    // --- Generator WAV PCM 16-bit mono ringan untuk efek & backsound bawaan ---

    private enum class Waveform { SINE, TRIANGLE, SQUARE_SOFT }

    private fun buildToneWav(
        sampleRate: Int,
        durationSec: Float,
        startFreqHz: Float,
        endFreqHz: Float,
        gain: Float,
        waveform: Waveform
    ): ByteArray {
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        var phase = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / totalSamples
            val freq = startFreqHz + (endFreqHz - startFreqHz) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = when {
                t < 0.06f -> t / 0.06f
                t > 0.72f -> (1f - t) / 0.28f
                else -> 1f
            }.coerceIn(0f, 1f)
            val raw = when (waveform) {
                Waveform.SINE -> sin(phase).toFloat()
                Waveform.TRIANGLE -> ((2.0 / PI) * kotlin.math.asin(sin(phase))).toFloat()
                Waveform.SQUARE_SOFT -> (if (sin(phase) >= 0.0) 0.7f else -0.7f)
            }
            samples[i] = (raw * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return wrapWavPcm16(samples, sampleRate)
    }

    private fun buildGoFanfareWav(sampleRate: Int): ByteArray {
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f)
        val durationSec = 0.44f
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val phases = DoubleArray(notes.size)
        for (i in 0 until totalSamples) {
            val tSec = i.toFloat() / sampleRate
            var mix = 0f
            for (n in notes.indices) {
                val onset = n * 0.055f
                if (tSec >= onset) {
                    val local = tSec - onset
                    val env = (exp(-local * 5.2f) * (local / 0.015f).coerceAtMost(1f))
                    phases[n] += 2.0 * PI * notes[n] / sampleRate
                    mix += sin(phases[n]).toFloat() * env * 0.28f
                }
            }
            samples[i] = (mix.coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
        return wrapWavPcm16(samples, sampleRate)
    }

    /**
     * Fanfare kemenangan singkat (~0,95 detik) bernada mayor cerah untuk selebrasi podium.
     */
    private fun buildVictoryFanfareWav(sampleRate: Int): ByteArray {
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f, 783.99f, 1046.50f)
        val onsets = floatArrayOf(0.00f, 0.11f, 0.22f, 0.34f, 0.50f, 0.62f)
        val decays = floatArrayOf(7.5f, 7.5f, 7.5f, 5.2f, 7.0f, 3.4f)
        val durationSec = 1.05f
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val phases = DoubleArray(notes.size)
        for (i in 0 until totalSamples) {
            val tSec = i.toFloat() / sampleRate
            var mix = 0f
            for (n in notes.indices) {
                val onset = onsets[n]
                if (tSec >= onset) {
                    val local = tSec - onset
                    val env = exp(-local * decays[n]) * (local / 0.015f).coerceAtMost(1f)
                    phases[n] += 2.0 * PI * notes[n] / sampleRate
                    val tone = sin(phases[n]).toFloat() * 0.72f + sin(phases[n] * 2.0).toFloat() * 0.22f
                    mix += tone * env * 0.26f
                }
            }
            samples[i] = (mix.coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
        return wrapWavPcm16(samples, sampleRate)
    }

    private fun buildCrowdCheerWav(sampleRate: Int): ByteArray {
        val durationSec = 2.15f
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val rng = Random(42)
        var lpWarm1 = 0f
        var lpWarm2 = 0f
        var lpBright1 = 0f
        var lpBright2 = 0f
        var clapLp = 0f
        var whistlePhase = 0.0
        var hornPhase = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / totalSamples
            val tSec = i.toFloat() / sampleRate
            val whiteA = rng.nextFloat() * 2f - 1f
            val whiteB = rng.nextFloat() * 2f - 1f

            // Formant vokal kerumunan hangat ("WOOO / HORE") + gemuruh terang stadion
            lpWarm1 += 0.11f * (whiteA - lpWarm1)
            lpWarm2 += 0.025f * (lpWarm1 - lpWarm2)
            val crowdRoar = (lpWarm1 - lpWarm2) * 2.8f

            lpBright1 += 0.34f * (whiteB - lpBright1)
            lpBright2 += 0.09f * (lpBright1 - lpBright2)
            val brightExcited = (lpBright1 - lpBright2) * 1.9f

            // Gelombang tepuk tangan ramai (banyak tempo berbaur agar terasa alami)
            val clapBeat = 0.55f +
                0.24f * sin(2.0 * PI * 7.8 * tSec).toFloat() +
                0.15f * sin(2.0 * PI * 11.4 * tSec + 0.9).toFloat() +
                0.12f * sin(2.0 * PI * 14.2 * tSec + 2.1).toFloat()
            clapLp += 0.25f * (rng.nextFloat() * 2f - 1f - clapLp)
            val claps = clapLp * clapBeat * 0.42f

            // Modulasi sorak "HORE!" naik turun
            val cheerSwell = (
                when {
                    t < 0.12f -> t / 0.12f
                    t > 0.72f -> (1f - t) / 0.28f
                    else -> 1f
                } * (0.78f + 0.22f * sin(2.0 * PI * 2.1 * tSec).toFloat())
                ).coerceIn(0f, 1f)

            // Peluit wasit & terompet sorak tipis di awal agar terasa atmosfer lomba
            val whistleFreq = 1720f + sin(2.0 * PI * 18.0 * tSec).toFloat() * 140f
            whistlePhase += 2.0 * PI * whistleFreq / sampleRate
            val whistleEnv = if (t in 0.05f..0.28f) sin((t - 0.05f) / 0.23f * PI).toFloat() else 0f

            val hornFreq = 392f + if (t > 0.25f) 131f else 0f // G4 -> C5 tipis
            hornPhase += 2.0 * PI * hornFreq / sampleRate
            val hornEnv = if (t in 0.08f..0.46f) sin((t - 0.08f) / 0.38f * PI).toFloat() * 0.11f else 0f

            val mix = (crowdRoar * 0.56f + brightExcited * 0.30f + claps) * cheerSwell +
                sin(whistlePhase).toFloat() * whistleEnv * 0.10f +
                (sin(hornPhase).toFloat() + sin(hornPhase * 2.0).toFloat() * 0.35f) * hornEnv
            samples[i] = (mix.coerceIn(-0.96f, 0.96f) * Short.MAX_VALUE).toInt().toShort()
        }
        return wrapWavPcm16(samples, sampleRate)
    }

    private fun buildRocketRumbleLoopWav(sampleRate: Int): ByteArray {
        val durationSec = 1.6f
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val rng = Random(77)
        var lpLow = 0f
        var lpJet = 0f
        var humPhase = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / totalSamples
            val white = rng.nextFloat() * 2f - 1f
            // Gemuruh mesin jet + semburan whoosh kontinu mulus untuk loop 10 detik
            lpLow += 0.08f * (white - lpLow)
            lpJet += 0.24f * (white - lpJet)
            val flutter = 0.78f + 0.22f * sin(2.0 * PI * 9.0 * t * durationSec).toFloat()
            val humFreq = 92f + sin(2.0 * PI * 3.0 * t * durationSec).toFloat() * 14f
            humPhase += 2.0 * PI * humFreq / sampleRate
            val loopFade = when {
                t < 0.05f -> t / 0.05f
                t > 0.95f -> (1f - t) / 0.05f
                else -> 1f
            }.coerceIn(0f, 1f)
            val mix = ((lpLow * 0.92f + (lpJet - lpLow) * 0.48f) * flutter + sin(humPhase).toFloat() * 0.20f) * loopFade
            samples[i] = (mix.coerceIn(-0.90f, 0.90f) * Short.MAX_VALUE).toInt().toShort()
        }
        return wrapWavPcm16(samples, sampleRate)
    }

    private fun buildBoostWhooshWav(sampleRate: Int): ByteArray {
        val durationSec = 0.48f
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val rng = Random(7)
        var phase = 0.0
        var lp = 0f
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / totalSamples
            val freq = 320f + t * t * 1200f
            phase += 2.0 * PI * freq / sampleRate
            val white = rng.nextFloat() * 2f - 1f
            lp += (0.08f + t * 0.35f) * (white - lp)
            val env = sin(t * PI).toFloat()
            val mix = (sin(phase).toFloat() * 0.38f + lp * 0.42f) * env
            samples[i] = (mix.coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
        return wrapWavPcm16(samples, sampleRate)
    }

    private fun buildRocketLaunchWav(sampleRate: Int): ByteArray {
        val durationSec = 0.78f
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val rng = Random(31)
        var whistlePhase = 0.0
        var lp = 0f
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / totalSamples
            // Peluncuran roket: whistle meluncur naik lalu melengkung turun + suara semburan api whoosh
            val whistleFreq = if (t < 0.35f) {
                420f + (t / 0.35f) * 1450f
            } else {
                1870f - ((t - 0.35f) / 0.65f) * 1020f
            }
            whistlePhase += 2.0 * PI * whistleFreq / sampleRate
            val white = rng.nextFloat() * 2f - 1f
            lp += (0.12f + t * 0.25f) * (white - lp)
            val env = when {
                t < 0.08f -> t / 0.08f
                t > 0.80f -> (1f - t) / 0.20f
                else -> 1f
            }.coerceIn(0f, 1f)
            val mix = (sin(whistlePhase).toFloat() * 0.34f + lp * 0.56f) * env
            samples[i] = (mix.coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
        return wrapWavPcm16(samples, sampleRate)
    }

    private fun buildExplosionWav(sampleRate: Int): ByteArray {
        val durationSec = 0.88f
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val rng = Random(99)
        var lpLow = 0f
        var lpMid = 0f
        var boomPhase = 0.0
        var subPhase = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / totalSamples
            val white = rng.nextFloat() * 2f - 1f
            // Lapisan dentuman sub-bass + ledakan mid + gemuruh puing panjang
            lpLow += (0.34f * (1f - t * 0.65f)) * (white - lpLow)
            lpMid += 0.60f * (white - lpMid)
            val boomFreq = 165f * exp(-t * 3.8f) + 34f
            boomPhase += 2.0 * PI * boomFreq / sampleRate
            val subFreq = 62f * (1f - t * 0.45f)
            subPhase += 2.0 * PI * subFreq / sampleRate
            val attack = (t / 0.012f).coerceAtMost(1f)
            val envBoom = exp(-t * 3.3f) * attack
            val envCrack = exp(-t * 14f) * attack
            val mix = (lpLow * 0.72f + sin(boomPhase).toFloat() * 0.52f + sin(subPhase).toFloat() * 0.36f) * envBoom +
                lpMid * 0.42f * envCrack
            samples[i] = (mix.coerceIn(-0.96f, 0.96f) * Short.MAX_VALUE).toInt().toShort()
        }
        return wrapWavPcm16(samples, sampleRate)
    }

    private fun buildMysteryBoxChimeWav(sampleRate: Int): ByteArray {
        val notes = floatArrayOf(587.33f, 783.99f, 1046.50f, 1318.51f)
        val durationSec = 0.38f
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val phases = DoubleArray(notes.size)
        for (i in 0 until totalSamples) {
            val tSec = i.toFloat() / sampleRate
            var mix = 0f
            for (n in notes.indices) {
                val onset = n * 0.055f
                if (tSec >= onset) {
                    val local = tSec - onset
                    val env = exp(-local * 8.5f) * (local / 0.01f).coerceAtMost(1f)
                    phases[n] += 2.0 * PI * notes[n] / sampleRate
                    mix += sin(phases[n]).toFloat() * env * 0.30f
                }
            }
            samples[i] = (mix.coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
        return wrapWavPcm16(samples, sampleRate)
    }

    private fun buildObstacleSlipWav(sampleRate: Int): ByteArray {
        val durationSec = 0.42f
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        var phase = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / totalSamples
            val freq = 960f * exp(-t * 2.8f) + 160f + sin(t * PI * 6.0).toFloat() * 45f
            phase += 2.0 * PI * freq / sampleRate
            val env = when {
                t < 0.05f -> t / 0.05f
                t > 0.70f -> (1f - t) / 0.30f
                else -> 1f
            }.coerceIn(0f, 1f)
            val mix = sin(phase).toFloat() * env * 0.56f
            samples[i] = (mix.coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
        return wrapWavPcm16(samples, sampleRate)
    }

    /**
     * Beat balap arcade 128 BPM (4 bar = 7,5 detik) berulang mulus:
     * kick ringan + hi-hat halus + bass & melodi arpeggio ceria mayor.
     */
    private fun buildCheerfulRaceBgmWav(sampleRate: Int): ByteArray {
        val bpm = 128f
        val beatSec = 60f / bpm
        val beatsPerLoop = 16 // 4 bar
        val durationSec = beatSec * beatsPerLoop
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val rng = Random(123)

        // Progresi ceria C - G - Am - F (nada arpeggio 8th-note)
        val bassRoots = floatArrayOf(130.81f, 196.00f, 110.00f, 174.61f)
        val arpChords = arrayOf(
            floatArrayOf(261.63f, 329.63f, 392.00f, 523.25f), // C
            floatArrayOf(246.94f, 293.66f, 392.00f, 493.88f), // G
            floatArrayOf(220.00f, 261.63f, 329.63f, 440.00f), // Am
            floatArrayOf(174.61f, 261.63f, 349.23f, 440.00f)  // F
        )

        var bassPhase = 0.0
        var arpPhase = 0.0
        var kickPhase = 0.0

        for (i in 0 until totalSamples) {
            val tSec = i.toFloat() / sampleRate
            val beatPos = tSec / beatSec
            val barIdx = (beatPos / 4f).toInt().coerceIn(0, 3)
            val beatInLoop = beatPos % beatsPerLoop
            val inBeat = beatPos % 1f
            val eighthIdx = (beatPos * 2f).toInt()
            val inEighth = (beatPos * 2f) % 1f

            // Kick pada setiap ketukan
            val kickEnv = exp(-inBeat * 14f)
            val kickFreq = 52f + kickEnv * 110f
            kickPhase += 2.0 * PI * kickFreq / sampleRate
            val kick = sin(kickPhase).toFloat() * kickEnv * 0.30f

            // Hi-hat halus di off-beat
            val hatEnv = if (inBeat > 0.5f) exp(-(inBeat - 0.5f) * 32f) else 0f
            val hat = (rng.nextFloat() * 2f - 1f) * hatEnv * 0.08f

            // Bass bouncy per ketukan 8th
            val bassFreq = bassRoots[barIdx] * if (eighthIdx % 2 == 1) 1.5f else 1f
            bassPhase += 2.0 * PI * bassFreq / sampleRate
            val bassEnv = exp(-inEighth * 6.5f)
            val bass = ((2.0 / PI) * kotlin.math.asin(sin(bassPhase))).toFloat() * bassEnv * 0.16f

            // Melodi arpeggio ceria
            val chord = arpChords[barIdx]
            val noteFreq = chord[eighthIdx % chord.size]
            arpPhase += 2.0 * PI * noteFreq / sampleRate
            val arpEnv = exp(-inEighth * 7.0f) * (inEighth / 0.06f).coerceAtMost(1f)
            val arp = (sin(arpPhase).toFloat() * 0.7f + sin(arpPhase * 2.0).toFloat() * 0.18f) * arpEnv * 0.14f

            // Fade sangat tipis di sambungan loop
            val loopFade = when {
                beatInLoop < 0.04f -> beatInLoop / 0.04f
                beatInLoop > beatsPerLoop - 0.04f -> (beatsPerLoop - beatInLoop) / 0.04f
                else -> 1f
            }.coerceIn(0f, 1f)

            val mix = (kick + hat + bass + arp) * loopFade
            samples[i] = (mix.coerceIn(-0.92f, 0.92f) * Short.MAX_VALUE).toInt().toShort()
        }
        return wrapWavPcm16(samples, sampleRate)
    }

    private fun wrapWavPcm16(samples: ShortArray, sampleRate: Int): ByteArray {
        val dataSize = samples.size * 2
        val byteRate = sampleRate * 2
        val out = ByteArrayOutputStream(44 + dataSize)

        fun writeAscii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        writeAscii("RIFF")
        writeIntLE(36 + dataSize)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16)
        writeShortLE(1) // PCM
        writeShortLE(1) // Mono
        writeIntLE(sampleRate)
        writeIntLE(byteRate)
        writeShortLE(2) // Block align
        writeShortLE(16) // Bits per sample
        writeAscii("data")
        writeIntLE(dataSize)
        for (s in samples) {
            writeShortLE(s.toInt())
        }
        return out.toByteArray()
    }

    companion object {
        private const val SAMPLE_RATE = 22_050
        private const val OVERTAKE_CHEER_COOLDOWN_MS = 3_500L
        private const val SLIP_SFX_COOLDOWN_MS = 500L
    }
}
