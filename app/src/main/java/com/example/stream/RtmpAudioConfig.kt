package com.example.stream

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Process
import android.util.Log
import androidx.annotation.RequiresApi
import com.pedro.encoder.input.audio.CustomAudioEffect
import com.pedro.encoder.input.audio.MicrophoneManager
import com.pedro.library.base.Camera2Base
import com.pedro.library.base.DisplayBase
import java.lang.reflect.Field
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Standar perekaman & pemrosesan audio RTMP untuk mengurangi dengung, noise berat,
 * kresek (buffer underrun), clipping, serta mencampur Internal Audio (TTS/Game)
 * dengan mikrofon pada Mode Game (Share Screen).
 */
object RtmpAudioConfig {
    private const val TAG = "RtmpAudioConfig"

    const val SAMPLE_RATE_HZ = 44100
    const val BITRATE_BPS = 128_000
    const val IS_STEREO = false // Mono (1 channel) lebih fokus untuk suara mic & minim noise
    const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
    const val AUDIO_ENCODING = AudioFormat.ENCODING_PCM_16BIT

    private const val MIN_SAFE_BUFFER_BYTES = 4096

    /**
     * Mengecek apakah perangkat sedang memakai headset, soundcard USB, atau perangkat audio eksternal.
     * Jika `false` (memakai speaker HP langsung), AcousticEchoCanceler harus dimatikan agar
     * suara komentator TTS yang keluar dari speaker HP tidak terpotong oleh sistem.
     */
    fun isHeadsetOrExternalAudioConnected(context: Context): Boolean {
        val audioManager = context.getSystemService(AudioManager::class.java) ?: return false
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return outputs.any { device ->
            when (device.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_ACCESSORY,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_LINE_ANALOG,
                AudioDeviceInfo.TYPE_LINE_DIGITAL -> true
                else -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                    } else {
                        false
                    }
                }
            }
        }
    }

    /**
     * Menghitung ukuran buffer aman minimal (`getMinBufferSize * 2`) dan sejajar 16-bit mono
     * untuk mencegah buffer underrun (penyebab suara kresek/putus-putus).
     */
    fun computeSafeBufferSize(): Int {
        val minBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            CHANNEL_CONFIG,
            AUDIO_ENCODING
        )
        val doubled = if (minBytes > 0) minBytes * 2 else MIN_SAFE_BUFFER_BYTES
        val atLeastMin = maxOf(doubled, MIN_SAFE_BUFFER_BYTES)
        // Pastikan kelipatan 2 byte (1 sampel PCM 16-bit mono)
        return if (atLeastMin % 2 != 0) atLeastMin + 1 else atLeastMin
    }

    /**
     * Menyuntikkan instance [MediaProjection] yang sudah dibuat ke dalam [DisplayBase]
     * agar `DisplayBase.startEncoders(...)` menggunakan token yang sama (wajib di Android 14+)
     * saat `AudioPlaybackCaptureConfiguration` aktif.
     */
    fun attachMediaProjection(display: DisplayBase, projection: MediaProjection): Boolean {
        val field = findField(display.javaClass, "mediaProjection") ?: return false
        return runCatching {
            field.set(display, projection)
            true
        }.getOrElse { err ->
            Log.w(TAG, "Gagal menyuntikkan MediaProjection ke DisplayBase: ${err.message}")
            false
        }
    }

    /**
     * Menyiapkan audio mikrofon & encoder AAC RTMP untuk [Camera2Base] (RtmpCamera2).
     * Saat tidak memakai headset/soundcard, AEC dinonaktifkan & memakai MIC agar suara TTS
     * dari speaker HP tidak dipotong.
     */
    fun prepareCameraAudio(
        context: Context,
        camera: Camera2Base,
        voiceEffect: VoiceCleanupAudioEffect
    ): Boolean {
        val useHeadsetMode = isHeadsetOrExternalAudioConnected(context)
        val primarySource = if (useHeadsetMode) {
            MediaRecorder.AudioSource.VOICE_COMMUNICATION
        } else {
            MediaRecorder.AudioSource.MIC
        }
        val fallbackSource = if (useHeadsetMode) {
            MediaRecorder.AudioSource.MIC
        } else {
            MediaRecorder.AudioSource.VOICE_COMMUNICATION
        }

        voiceEffect.reset()
        voiceEffect.setInternalAudioMixer(null)
        camera.setCustomAudioEffect(voiceEffect)
        val safeBufferSize = computeSafeBufferSize()
        val prepared = attemptPrepare(
            owner = camera,
            safeBufferSize = safeBufferSize,
            primarySource = primarySource,
            fallbackSource = fallbackSource,
            enableAec = useHeadsetMode,
            setMaxInputSize = { size -> camera.setAudioMaxInputSize(size) },
            prepareCall = { source ->
                camera.prepareAudio(
                    source,
                    BITRATE_BPS,
                    SAMPLE_RATE_HZ,
                    IS_STEREO,
                    /* echoCanceler = */ useHeadsetMode,
                    /* noiseSuppressor = */ true
                )
            }
        )
        if (prepared) {
            enableAllHardwareEffects(camera, enableAec = useHeadsetMode)
        }
        return prepared
    }

    /**
     * Menyiapkan audio mikrofon + pencampuran Internal Audio (TTS/Game via AudioPlaybackCapture)
     * untuk [DisplayBase] (RtmpDisplay) pada Mode Game (Share Screen).
     */
    fun prepareDisplayAudio(
        context: Context,
        display: DisplayBase,
        voiceEffect: VoiceCleanupAudioEffect,
        internalAudioMixer: InternalAudioMixer? = null
    ): Boolean {
        val useHeadsetMode = isHeadsetOrExternalAudioConnected(context)
        val primarySource = if (useHeadsetMode) {
            MediaRecorder.AudioSource.VOICE_COMMUNICATION
        } else {
            MediaRecorder.AudioSource.MIC
        }
        val fallbackSource = if (useHeadsetMode) {
            MediaRecorder.AudioSource.MIC
        } else {
            MediaRecorder.AudioSource.VOICE_COMMUNICATION
        }

        voiceEffect.reset()
        voiceEffect.setInternalAudioMixer(internalAudioMixer)
        display.setCustomAudioEffect(voiceEffect)
        val safeBufferSize = computeSafeBufferSize()
        val prepared = attemptPrepare(
            owner = display,
            safeBufferSize = safeBufferSize,
            primarySource = primarySource,
            fallbackSource = fallbackSource,
            enableAec = useHeadsetMode,
            setMaxInputSize = { size -> display.setAudioMaxInputSize(size) },
            prepareCall = { source ->
                display.prepareAudio(
                    source,
                    BITRATE_BPS,
                    SAMPLE_RATE_HZ,
                    IS_STEREO,
                    /* echoCanceler = */ useHeadsetMode,
                    /* noiseSuppressor = */ true
                )
            }
        )
        if (prepared) {
            enableAllHardwareEffects(display, enableAec = useHeadsetMode)
            Log.i(
                TAG,
                "Display audio ready | headset=$useHeadsetMode | aec=$useHeadsetMode | " +
                    "internalMix=${internalAudioMixer != null}"
            )
        }
        return prepared
    }

    private fun attemptPrepare(
        owner: Any,
        safeBufferSize: Int,
        primarySource: Int,
        fallbackSource: Int,
        enableAec: Boolean,
        setMaxInputSize: (Int) -> Unit,
        prepareCall: (audioSource: Int) -> Boolean
    ): Boolean {
        setMaxInputSize(safeBufferSize)
        if (prepareCall(primarySource)) {
            Log.i(
                TAG,
                "Audio prepared (${owner.javaClass.simpleName}): source=$primarySource, " +
                    "aec=$enableAec, sr=$SAMPLE_RATE_HZ, ch=MONO, br=$BITRATE_BPS, buf=$safeBufferSize"
            )
            return true
        }

        Log.w(TAG, "AudioSource=$primarySource gagal, mencoba fallback ke source=$fallbackSource")
        if (prepareCall(fallbackSource)) {
            Log.i(
                TAG,
                "Audio prepared fallback (${owner.javaClass.simpleName}): source=$fallbackSource, " +
                    "aec=$enableAec, sr=$SAMPLE_RATE_HZ, ch=MONO, br=$BITRATE_BPS, buf=$safeBufferSize"
            )
            return true
        }

        Log.w(TAG, "Custom buffer ($safeBufferSize) gagal, mencoba buffer default")
        setMaxInputSize(0)
        return prepareCall(primarySource) || prepareCall(fallbackSource)
    }

    /**
     * Mengatur efek hardware/OS pada `audioSessionId` dari `AudioRecord`:
     * - `NoiseSuppressor`: selalu aktif jika tersedia.
     * - `AutomaticGainControl`: selalu aktif jika tersedia.
     * - `AcousticEchoCanceler`: aktif HANYA jika [enableAec] true (memakai headset/soundcard).
     *   Saat memakai speaker HP langsung, AEC dinonaktifkan agar suara TTS tidak terpotong.
     */
    private fun enableAllHardwareEffects(owner: Any, enableAec: Boolean) {
        val micManager = findField(owner.javaClass, "microphoneManager")
            ?.let { field -> runCatching { field.get(owner) as? MicrophoneManager }.getOrNull() }
            ?: run {
                Log.w(TAG, "microphoneManager tidak ditemukan untuk mengatur efek audio")
                return
            }

        val postProcessObj = findField(micManager.javaClass, "audioPostProcessEffect")
            ?.let { field -> runCatching { field.get(micManager) }.getOrNull() }

        if (postProcessObj != null) {
            runCatching {
                val method = postProcessObj.javaClass.getMethod("enableAutoGainControl")
                method.invoke(postProcessObj)
            }.onFailure { err ->
                Log.w(TAG, "Gagal memanggil enableAutoGainControl(): ${err.message}")
            }
        }

        val audioRecord = findField(micManager.javaClass, "audioRecord")
            ?.let { field -> runCatching { field.get(micManager) as? AudioRecord }.getOrNull() }
            ?: return

        val sessionId = audioRecord.audioSessionId
        if (sessionId == AudioRecord.ERROR || sessionId <= 0) {
            Log.w(TAG, "audioSessionId tidak valid ($sessionId)")
            return
        }

        runCatching {
            val nsField = postProcessObj?.let { findField(it.javaClass, "noiseSuppressor") }
            val aecField = postProcessObj?.let { findField(it.javaClass, "acousticEchoCanceler") }
            val agcField = postProcessObj?.let { findField(it.javaClass, "automaticGainControl") }

            val nsInstance = nsField?.get(postProcessObj) as? NoiseSuppressor
            val aecInstance = aecField?.get(postProcessObj) as? AcousticEchoCanceler
            val agcInstance = agcField?.get(postProcessObj) as? AutomaticGainControl

            if (nsInstance == null && NoiseSuppressor.isAvailable() && postProcessObj != null) {
                val created = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
                if (created != null) nsField?.set(postProcessObj, created)
            } else {
                nsInstance?.enabled = true
            }

            if (enableAec) {
                if (aecInstance == null && AcousticEchoCanceler.isAvailable() && postProcessObj != null) {
                    val created = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                    if (created != null) aecField?.set(postProcessObj, created)
                } else {
                    aecInstance?.enabled = true
                }
            } else {
                // Pastikan AEC benar-benar mati saat tidak memakai headset/soundcard
                aecInstance?.enabled = false
            }

            if (agcInstance == null && AutomaticGainControl.isAvailable() && postProcessObj != null) {
                val created = AutomaticGainControl.create(sessionId)?.apply { enabled = true }
                if (created != null) agcField?.set(postProcessObj, created)
            } else {
                agcInstance?.enabled = true
            }

            Log.i(
                TAG,
                "AudioFX session=$sessionId | NS=${(nsField?.get(postProcessObj) as? NoiseSuppressor)?.enabled == true} " +
                    "| AEC=${(aecField?.get(postProcessObj) as? AcousticEchoCanceler)?.enabled == true} " +
                    "| AGC=${(agcField?.get(postProcessObj) as? AutomaticGainControl)?.enabled == true}"
            )
        }.onFailure { err ->
            Log.w(TAG, "Gagal mengatur efek audio hardware: ${err.message}")
        }
    }

    private fun findField(startClass: Class<*>, fieldName: String): Field? {
        var current: Class<*>? = startClass
        while (current != null && current != Any::class.java) {
            try {
                return current.getDeclaredField(fieldName).apply { isAccessible = true }
            } catch (_: NoSuchFieldException) {
                current = current.superclass
            }
        }
        return null
    }
}

/**
 * Perekam Internal Audio (Android 10+ via `AudioPlaybackCaptureConfiguration`) dengan
 * thread pembaca khusus & ring buffer lock-minimal agar pencampuran suara TTS/Game
 * dengan mikrofon tidak pernah membuat stream macet atau tersendat.
 */
@RequiresApi(Build.VERSION_CODES.Q)
class InternalAudioMixer(
    private val mediaProjection: MediaProjection,
    private val sampleRate: Int = RtmpAudioConfig.SAMPLE_RATE_HZ,
    private val chunkSizeBytes: Int = RtmpAudioConfig.computeSafeBufferSize()
) {
    private val ringCapacity = sampleRate // 1 detik audio mono 16-bit (~88 KB)
    private val ringBuffer = ShortArray(ringCapacity)
    private val ringLock = Any()
    private var readPos = 0
    private var writePos = 0
    private var availableSamples = 0

    @Volatile
    private var running = false
    private var internalRecord: AudioRecord? = null
    private var captureThread: Thread? = null

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running) return true
        return try {
            val playbackConfig = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .build()

            val audioFormat = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                .build()

            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufferSize = maxOf(
                if (minBuf > 0) minBuf * 4 else chunkSizeBytes * 2,
                chunkSizeBytes * 2
            ).let { if (it % 2 != 0) it + 1 else it }

            val record = AudioRecord.Builder()
                .setAudioFormat(audioFormat)
                .setBufferSizeInBytes(bufferSize)
                .setAudioPlaybackCaptureConfig(playbackConfig)
                .build()

            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                Log.w(TAG, "InternalAudioMixer AudioRecord gagal diinisialisasi")
                return false
            }

            synchronized(ringLock) {
                readPos = 0
                writePos = 0
                availableSamples = 0
            }

            internalRecord = record
            running = true
            record.startRecording()

            val readShorts = ShortArray((chunkSizeBytes / 2).coerceAtLeast(512))
            captureThread = Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
                while (running) {
                    val readCount = try {
                        record.read(readShorts, 0, readShorts.size, AudioRecord.READ_BLOCKING)
                    } catch (_: Throwable) {
                        break
                    }
                    if (readCount > 0) {
                        pushSamples(readShorts, readCount)
                    } else if (readCount < 0) {
                        Log.w(TAG, "InternalAudioMixer read error=$readCount")
                        break
                    }
                }
            }, "InternalAudioMixerThread").apply {
                isDaemon = true
                start()
            }

            Log.i(TAG, "InternalAudioMixer aktif (sr=$sampleRate, ch=MONO, buf=$bufferSize)")
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Gagal mengaktifkan InternalAudioMixer: ${t.message}")
            stopAndRelease()
            false
        }
    }

    private fun pushSamples(src: ShortArray, count: Int) {
        synchronized(ringLock) {
            for (i in 0 until count) {
                ringBuffer[writePos] = src[i]
                writePos = (writePos + 1) % ringCapacity
                if (availableSamples < ringCapacity) {
                    availableSamples++
                } else {
                    // Buang sampel tertua agar latensi tetap rendah
                    readPos = (readPos + 1) % ringCapacity
                }
            }
        }
    }

    /**
     * Membaca maksimal [count] sampel internal audio ke [dst] tanpa memblokir.
     * Sisa elemen diisi 0 jika internal audio sedang hening.
     */
    fun readInto(dst: ShortArray, count: Int) {
        val safeCount = count.coerceAtMost(dst.size)
        synchronized(ringLock) {
            val toRead = minOf(safeCount, availableSamples)
            for (i in 0 until toRead) {
                dst[i] = ringBuffer[readPos]
                readPos = (readPos + 1) % ringCapacity
            }
            availableSamples -= toRead
            for (i in toRead until safeCount) {
                dst[i] = 0
            }
        }
    }

    fun stopAndRelease() {
        running = false
        val rec = internalRecord
        internalRecord = null
        try {
            rec?.stop()
        } catch (_: Throwable) {
        }
        try {
            captureThread?.join(250L)
        } catch (_: InterruptedException) {
        }
        captureThread = null
        try {
            rec?.release()
        } catch (_: Throwable) {
        }
        synchronized(ringLock) {
            readPos = 0
            writePos = 0
            availableSamples = 0
        }
    }

    companion object {
        private const val TAG = "InternalAudioMixer"
    }
}

/**
 * Pemroses PCM 16-bit mono ringan (tanpa alokasi memori per frame) untuk:
 * 1) Menghilangkan dengung rendah & DC offset (high-pass ~85 Hz)
 * 2) Menekan noise ruangan saat diam (smooth software noise gate dengan hold time)
 * 3) Menggabungkan (mix) Internal Audio (TTS komentator & audio game) bila tersedia
 * 4) Mengurangi gain berlebih & soft-limiter agar suara tidak pecah (anti-clipping)
 */
class VoiceCleanupAudioEffect : CustomAudioEffect() {
    // Filter high-pass orde-1: fc ≈ (1 - 0.988) * 44100 / (2π) ≈ 84 Hz
    private val hpAlpha = 0.988f
    private var prevInput = 0f
    private var prevOutput = 0f

    // Pengaturan gain & limiter
    private val micInputGain = 0.78f
    private val internalAudioGain = 1.0f
    private val softKneeThreshold = 0.85f * 32767f

    // Pengaturan software noise gate dengan histeresis & smoothing
    private val gateOpenThreshold = 0.018f // ~ -35 dBFS
    private val gateCloseThreshold = 0.010f // ~ -40 dBFS
    private val gateFloorGain = 0.08f // ~ -22 dB saat diam (lebih halus daripada mute total)
    private val holdSamples = (RtmpAudioConfig.SAMPLE_RATE_HZ * 0.18f).toInt() // 180 ms
    private val attackCoeff = 0.008f // transisi buka cepat (~3–5 ms)
    private val releaseCoeff = 0.0005f // transisi tutup lembut (~120 ms)

    @Volatile
    private var gateOpen = false
    private var holdCounter = 0
    private var currentGateGain = gateFloorGain

    @Volatile
    private var internalAudioMixer: InternalAudioMixer? = null
    private var internalScratch = ShortArray(4096)

    fun setInternalAudioMixer(mixer: InternalAudioMixer?) {
        internalAudioMixer = mixer
    }

    fun reset() {
        prevInput = 0f
        prevOutput = 0f
        gateOpen = false
        holdCounter = 0
        currentGateGain = gateFloorGain
    }

    override fun process(pcmBuffer: ByteArray): ByteArray {
        val sampleCount = pcmBuffer.size / 2
        if (sampleCount <= 0) return pcmBuffer

        // 1. Hitung RMS frame mikrofon setelah high-pass sederhana agar dengung rendah tidak membuka gate
        var sumSquares = 0.0
        var tmpPrevIn = prevInput
        var tmpPrevOut = prevOutput
        for (i in 0 until sampleCount) {
            val idx = i * 2
            val raw = ((pcmBuffer[idx].toInt() and 0xFF) or (pcmBuffer[idx + 1].toInt() shl 8))
                .toShort()
                .toFloat()
            val hp = hpAlpha * (tmpPrevOut + raw - tmpPrevIn)
            tmpPrevIn = raw
            tmpPrevOut = hp
            val scaled = (hp * micInputGain) / 32768f
            sumSquares += (scaled * scaled)
        }
        val rms = sqrt(sumSquares / sampleCount).toFloat()

        // 2. Perbarui status histeresis noise gate (hanya untuk mikrofon)
        if (rms >= gateOpenThreshold) {
            gateOpen = true
            holdCounter = holdSamples
        } else if (rms < gateCloseThreshold && gateOpen) {
            if (holdCounter > sampleCount) {
                holdCounter -= sampleCount
            } else {
                holdCounter = 0
                gateOpen = false
            }
        } else if (gateOpen && holdCounter > 0) {
            holdCounter = (holdCounter - sampleCount).coerceAtLeast(0)
        }

        val targetGain = if (gateOpen) 1.0f else gateFloorGain

        // 3. Ambil sampel internal audio (TTS + game) tanpa memblokir bila tersedia
        val activeMixer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) internalAudioMixer else null
        if (activeMixer != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (internalScratch.size < sampleCount) {
                internalScratch = ShortArray(sampleCount)
            }
            activeMixer.readInto(internalScratch, sampleCount)
        }

        // 4. Terapkan high-pass, noise gate mikrofon, mixing internal audio, dan soft-limiter
        var pIn = prevInput
        var pOut = prevOutput
        var g = currentGateGain
        val hasInternal = activeMixer != null
        for (i in 0 until sampleCount) {
            val idx = i * 2
            val raw = ((pcmBuffer[idx].toInt() and 0xFF) or (pcmBuffer[idx + 1].toInt() shl 8))
                .toShort()
                .toFloat()

            val hp = hpAlpha * (pOut + raw - pIn)
            pIn = raw
            pOut = hp

            val coeff = if (targetGain > g) attackCoeff else releaseCoeff
            g += (targetGain - g) * coeff

            val cleanedMic = hp * micInputGain * g
            val mixed = if (hasInternal) {
                cleanedMic + (internalScratch[i].toFloat() * internalAudioGain)
            } else {
                cleanedMic
            }

            val processed = applySoftLimiter(mixed)
            val outSample = processed.toInt().coerceIn(-32767, 32767)
            pcmBuffer[idx] = (outSample and 0xFF).toByte()
            pcmBuffer[idx + 1] = ((outSample ushr 8) and 0xFF).toByte()
        }

        prevInput = pIn
        prevOutput = pOut
        currentGateGain = g
        return pcmBuffer
    }

    private fun applySoftLimiter(sample: Float): Float {
        val absVal = abs(sample)
        if (absVal <= softKneeThreshold) return sample
        val sign = if (sample < 0f) -1f else 1f
        val excess = absVal - softKneeThreshold
        val headroom = 32767f - softKneeThreshold
        val compressed = softKneeThreshold + headroom * (excess / (excess + headroom))
        return sign * compressed.coerceAtMost(32767f)
    }
}
