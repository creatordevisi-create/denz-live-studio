package com.example.stream

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import com.pedro.encoder.input.audio.CustomAudioEffect
import com.pedro.encoder.input.audio.MicrophoneManager
import com.pedro.library.base.Camera2Base
import com.pedro.library.base.DisplayBase
import java.lang.reflect.Field
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Standar perekaman & pemrosesan audio RTMP untuk mengurangi dengung, noise berat,
 * kresek (buffer underrun), dan clipping pada mode Kamera maupun Share Screen.
 */
object RtmpAudioConfig {
    private const val TAG = "RtmpAudioConfig"

    const val SAMPLE_RATE_HZ = 44100
    const val BITRATE_BPS = 128_000
    const val IS_STEREO = false // Mono (1 channel) lebih fokus untuk suara mic & minim noise
    const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
    const val AUDIO_ENCODING = AudioFormat.ENCODING_PCM_16BIT
    const val PREFERRED_AUDIO_SOURCE = MediaRecorder.AudioSource.VOICE_COMMUNICATION

    private const val MIN_SAFE_BUFFER_BYTES = 4096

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
     * Menyiapkan audio mikrofon & encoder AAC RTMP untuk [Camera2Base] (RtmpCamera2).
     * Mengaktifkan VOICE_COMMUNICATION, buffer aman 2x, MONO 44100 Hz / 128 kbps,
     * serta efek hardware (NoiseSuppressor, AcousticEchoCanceler, AutomaticGainControl)
     * dan software DSP (DC blocker + noise gate + limiter).
     */
    fun prepareCameraAudio(
        camera: Camera2Base,
        voiceEffect: VoiceCleanupAudioEffect
    ): Boolean {
        voiceEffect.reset()
        camera.setCustomAudioEffect(voiceEffect)
        val safeBufferSize = computeSafeBufferSize()
        val prepared = attemptPrepare(
            owner = camera,
            safeBufferSize = safeBufferSize,
            setMaxInputSize = { size -> camera.setAudioMaxInputSize(size) },
            prepareCall = { source ->
                camera.prepareAudio(
                    source,
                    BITRATE_BPS,
                    SAMPLE_RATE_HZ,
                    IS_STEREO,
                    /* echoCanceler = */ true,
                    /* noiseSuppressor = */ true
                )
            }
        )
        if (prepared) {
            enableAllHardwareEffects(camera)
        }
        return prepared
    }

    /**
     * Menyiapkan audio mikrofon & encoder AAC RTMP untuk [DisplayBase] (RtmpDisplay).
     */
    fun prepareDisplayAudio(
        display: DisplayBase,
        voiceEffect: VoiceCleanupAudioEffect
    ): Boolean {
        voiceEffect.reset()
        display.setCustomAudioEffect(voiceEffect)
        val safeBufferSize = computeSafeBufferSize()
        val prepared = attemptPrepare(
            owner = display,
            safeBufferSize = safeBufferSize,
            setMaxInputSize = { size -> display.setAudioMaxInputSize(size) },
            prepareCall = { source ->
                display.prepareAudio(
                    source,
                    BITRATE_BPS,
                    SAMPLE_RATE_HZ,
                    IS_STEREO,
                    /* echoCanceler = */ true,
                    /* noiseSuppressor = */ true
                )
            }
        )
        if (prepared) {
            enableAllHardwareEffects(display)
        }
        return prepared
    }

    private fun attemptPrepare(
        owner: Any,
        safeBufferSize: Int,
        setMaxInputSize: (Int) -> Unit,
        prepareCall: (audioSource: Int) -> Boolean
    ): Boolean {
        setMaxInputSize(safeBufferSize)
        if (prepareCall(PREFERRED_AUDIO_SOURCE)) {
            Log.i(
                TAG,
                "Audio prepared (${owner.javaClass.simpleName}): source=VOICE_COMMUNICATION, " +
                    "sr=$SAMPLE_RATE_HZ, ch=MONO, br=$BITRATE_BPS, buf=$safeBufferSize"
            )
            return true
        }

        // Fallback jika ROM/perangkat tertentu menolak VOICE_COMMUNICATION
        Log.w(TAG, "VOICE_COMMUNICATION gagal, mencoba fallback ke MIC dengan buffer aman")
        if (prepareCall(MediaRecorder.AudioSource.MIC)) {
            Log.i(
                TAG,
                "Audio prepared fallback (${owner.javaClass.simpleName}): source=MIC, " +
                    "sr=$SAMPLE_RATE_HZ, ch=MONO, br=$BITRATE_BPS, buf=$safeBufferSize"
            )
            return true
        }

        // Fallback terakhir: biarkan ukuran buffer default encoder jika custom buffer ditolak
        Log.w(TAG, "Custom buffer ($safeBufferSize) gagal, mencoba buffer default")
        setMaxInputSize(0)
        return prepareCall(PREFERRED_AUDIO_SOURCE) || prepareCall(MediaRecorder.AudioSource.MIC)
    }

    /**
     * Memastikan ketiga efek audio hardware/OS aktif pada `audioSessionId` dari `AudioRecord`:
     * NoiseSuppressor, AcousticEchoCanceler, dan AutomaticGainControl.
     *
     * RootEncoder 2.4.5 sudah mengaktifkan NS & AEC lewat flag `prepareAudio(...)`, tetapi
     * tidak memanggil `AudioPostProcessEffect.enableAutoGainControl()`. Di sini kita
     * mengaktifkannya melalui siklus hidup bawaan RootEncoder agar otomatis di-release saat stop().
     */
    private fun enableAllHardwareEffects(owner: Any) {
        val micManager = findField(owner.javaClass, "microphoneManager")
            ?.let { field -> runCatching { field.get(owner) as? MicrophoneManager }.getOrNull() }
            ?: run {
                Log.w(TAG, "microphoneManager tidak ditemukan untuk mengaktifkan AGC")
                return
            }

        val postProcessObj = findField(micManager.javaClass, "audioPostProcessEffect")
            ?.let { field -> runCatching { field.get(micManager) }.getOrNull() }

        if (postProcessObj != null) {
            runCatching {
                val method = postProcessObj.javaClass.getMethod("enableAutoGainControl")
                method.invoke(postProcessObj)
                Log.i(TAG, "Hardware AGC diaktifkan melalui AudioPostProcessEffect")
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

        // Log ketersediaan efek hardware & pastikan fallback hanya jika efek belum dibuat RootEncoder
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

            if (aecInstance == null && AcousticEchoCanceler.isAvailable() && postProcessObj != null) {
                val created = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                if (created != null) aecField?.set(postProcessObj, created)
            } else {
                aecInstance?.enabled = true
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
            Log.w(TAG, "Gagal memverifikasi efek audio hardware: ${err.message}")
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
 * Pemroses PCM 16-bit mono ringan (tanpa alokasi memori per frame) untuk:
 * 1) Menghilangkan dengung rendah & DC offset (high-pass ~85 Hz)
 * 2) Menekan noise ruangan saat diam (smooth software noise gate dengan hold time)
 * 3) Mengurangi gain berlebih & soft-limiter agar suara tidak pecah (anti-clipping)
 */
class VoiceCleanupAudioEffect : CustomAudioEffect() {
    // Filter high-pass orde-1: fc ≈ (1 - 0.988) * 44100 / (2π) ≈ 84 Hz
    private val hpAlpha = 0.988f
    private var prevInput = 0f
    private var prevOutput = 0f

    // Pengaturan gain & limiter
    private val inputGain = 0.78f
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

        // 1. Hitung RMS frame setelah high-pass sederhana agar dengung rendah tidak membuka gate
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
            val scaled = (hp * inputGain) / 32768f
            sumSquares += (scaled * scaled)
        }
        val rms = sqrt(sumSquares / sampleCount).toFloat()

        // 2. Perbarui status histeresis noise gate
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

        // 3. Terapkan high-pass DC blocker, gain ramp halus, dan soft-limiter langsung di buffer
        var pIn = prevInput
        var pOut = prevOutput
        var g = currentGateGain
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

            val processed = applySoftLimiter(hp * inputGain * g)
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
        // Kurva kompresi halus mendekati batas penuh tanpa clipping keras
        val compressed = softKneeThreshold + headroom * (excess / (excess + headroom))
        return sign * compressed.coerceAtMost(32767f)
    }
}
