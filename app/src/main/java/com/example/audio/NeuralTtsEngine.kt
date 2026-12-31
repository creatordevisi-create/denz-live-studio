package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

enum class NeuralTtsModelState {
    NOT_DOWNLOADED,
    DOWNLOADING,
    READY,
    ERROR
}

data class NeuralTtsStatus(
    val modelState: NeuralTtsModelState = NeuralTtsModelState.NOT_DOWNLOADED,
    val downloadProgress: Float = 0f,
    val isNeuralEnabled: Boolean = false,
    val isSherpaLibraryAvailable: Boolean = false,
    val isNeuralActive: Boolean = false,
    val hasEngineError: Boolean = false,
    val modelSizeBytes: Long = 0L,
    val activeEngineLabel: String = "TTS Bawaan HP",
    val statusDetail: String = "Belum diunduh • Menggunakan TTS bawaan perangkat",
    val ttsVolume: Float = 0.80f,
    val testStatusMessage: String? = null,
    val isTestPlaying: Boolean = false,
    val isTestError: Boolean = false
) {
    /**
     * Unified human-readable status line shared between the Hub TTS card,
     * StreamSettingsSheet, and NeuralTtsSettingsCard.
     */
    fun displayStatusLabel(): String = when {
        isNeuralActive -> "Aktif • Neural Offline"
        modelState == NeuralTtsModelState.DOWNLOADING ->
            "Mengunduh model Neural (${(downloadProgress.coerceIn(0f, 1f) * 100).toInt()}%)…"
        modelState == NeuralTtsModelState.READY && isNeuralEnabled && !isSherpaLibraryAvailable ->
            "Fallback TTS HP (Menunggu .aar)"
        hasEngineError -> activeEngineLabel
        modelState == NeuralTtsModelState.READY && isNeuralEnabled && !isNeuralActive ->
            "Menyiapkan Neural Offline…"
        else -> "Aktif • TTS Bawaan HP"
    }
}

/**
 * Mesin suara hybrid offline untuk DenzLiveStudio:
 * 1. Prioritas utama: Sherpa-ONNX (OfflineTts) menggunakan model neural Bahasa Indonesia
 *    (Piper VITS / Supertonic 3) yang disimpan di `filesDir/tts_model/`.
 * 2. Fallback wajib & aman: `android.speech.tts.TextToSpeech` (TTS bawaan Android)
 *    jika `.aar` sherpa-onnx atau file model `.onnx` belum tersedia / gagal dimuat.
 *
 * Menggunakan reflection bridge aman ke package `com.k2fsa.sherpa.onnx` sehingga APK tetap
 * dapat di-build ringan tanpa menyertakan `.onnx` (50-75 MB) atau `.aar` di repository.
 */
class NeuralTtsEngine(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val modelDir = File(appContext.filesDir, MODEL_DIR_NAME)

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.MINUTES)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val lock = Any()
    private val speechQueue = ArrayDeque<PendingSpeech>()

    @Volatile
    private var isMuted = false

    @Volatile
    private var ttsVolume = prefs.getFloat(KEY_TTS_VOLUME, DEFAULT_TTS_VOLUME).coerceIn(0f, 1f)

    @Volatile
    private var isNeuralEnabled = prefs.getBoolean(KEY_NEURAL_ENABLED, false)

    @Volatile
    private var isShutdown = false

    @Volatile
    private var isSpeaking = false

    private var androidTts: TextToSpeech? = null
    private var isAndroidTtsReady = false
    private var activeCompletionCallback: (() -> Unit)? = null
    private var activeAndroidTestUtterance = false
    private var activeAndroidTestFallbackReason: String? = null

    private val sherpaInitLock = Any()
    private var sherpaOfflineTts: Any? = null
    private var sherpaGenerateMethod: java.lang.reflect.Method? = null
    private var sherpaGenerateWithConfigMethod: java.lang.reflect.Method? = null
    private var sherpaGenerateWithCallbackMethod: java.lang.reflect.Method? = null
    private var sherpaGenerationConfigClass: Class<*>? = null
    private var sherpaGenConfigFieldsSummary: String = "N/A"
    private var sherpaReleaseMethod: java.lang.reflect.Method? = null
    private var activeSherpaModelFiles: LocalModelFiles? = null
    @Volatile
    private var sherpaDetectError: String? = null
    @Volatile
    private var sherpaInitError: String? = null
    @Volatile
    private var sherpaLastRuntimeError: String? = null
    private var activeAudioTrack: AudioTrack? = null
    private var activePlaybackJob: Job? = null
    private var testVoiceJob: Job? = null
    private var downloadJob: Job? = null

    private val isSherpaLibraryAvailable: Boolean by lazy { detectSherpaLibrary() }

    private val _status = MutableStateFlow(
        NeuralTtsStatus(
            isNeuralEnabled = isNeuralEnabled,
            isSherpaLibraryAvailable = false,
            ttsVolume = ttsVolume
        )
    )
    val status: StateFlow<NeuralTtsStatus> = _status.asStateFlow()

    init {
        initAndroidTtsFallback()
        val hasModelFiles = findOnnxModelFiles() != null
        if (isSherpaLibraryAvailable && hasModelFiles && !prefs.contains(KEY_NEURAL_ENABLED)) {
            isNeuralEnabled = true
            prefs.edit().putBoolean(KEY_NEURAL_ENABLED, true).apply()
        }
        refreshModelState()
        if (isNeuralEnabled && isSherpaLibraryAvailable && hasModelFiles) {
            engineScope.launch {
                ensureSherpaInitialized()
                refreshModelState()
            }
        }
    }

    /**
     * Antarmuka utama sesuai kebutuhan sapaan & komentator.
     */
    fun speak(text: String, isCommentator: Boolean) {
        speak(text = text, isCommentator = isCommentator, onComplete = null)
    }

    fun speak(
        text: String,
        isCommentator: Boolean,
        onComplete: (() -> Unit)?
    ) {
        enqueueSpeech(
            text = text,
            isCommentator = isCommentator,
            isTestUtterance = false,
            onComplete = onComplete
        )
    }

    fun speakTestVoice(
        text: String = DEFAULT_TEST_PHRASE,
        volumeOverride: Float? = null
    ) {
        if (volumeOverride != null) {
            setVolume(volumeOverride)
        }
        if (isMuted) {
            _status.update {
                it.copy(
                    isTestPlaying = false,
                    isTestError = true,
                    testStatusMessage = "Audio sedang di-Mute. Matikan Mute dulu untuk tes suara."
                )
            }
            return
        }
        if (ttsVolume <= 0.01f) {
            _status.update {
                it.copy(
                    isTestPlaying = false,
                    isTestError = true,
                    testStatusMessage = "Volume Suara AI (TTS) 0%. Geser slider ke atas."
                )
            }
            return
        }
        testVoiceJob?.cancel()
        stop()
        _status.update {
            it.copy(
                isTestPlaying = true,
                isTestError = false,
                testStatusMessage = if (isNeuralEnabled) {
                    "Menyiapkan ulang Sherpa-ONNX (re-init)…"
                } else {
                    "Memutar via: TTS Bawaan HP"
                }
            )
        }
        val cleanTestText = text.trim().ifEmpty { DEFAULT_EMPTY_FALLBACK_TEXT }
        testVoiceJob = engineScope.launch {
            if (isNeuralEnabled) {
                sherpaInitError = null
                sherpaLastRuntimeError = null
                ensureSherpaInitialized(forceReinit = true)
                refreshModelState()
            }
            enqueueSpeech(
                text = cleanTestText,
                isCommentator = false,
                isTestUtterance = true,
                onComplete = null
            )
        }
    }

    private fun enqueueSpeech(
        text: String,
        isCommentator: Boolean,
        isTestUtterance: Boolean,
        onComplete: (() -> Unit)?
    ) {
        val trimmed = text.trim()
        val cleanText = if (trimmed.isEmpty()) {
            if (isTestUtterance) DEFAULT_EMPTY_FALLBACK_TEXT else {
                onComplete?.invoke()
                return
            }
        } else {
            trimmed
        }
        synchronized(lock) {
            if (isShutdown || isMuted) {
                onComplete?.invoke()
                return
            }
            if (speechQueue.size >= MAX_PENDING_ITEMS) {
                val dropped = speechQueue.removeFirst()
                dropped.onComplete?.invoke()
            }
            speechQueue.addLast(
                PendingSpeech(
                    text = cleanText,
                    isCommentator = isCommentator,
                    isTestUtterance = isTestUtterance,
                    onComplete = onComplete
                )
            )
        }
        drainNext()
    }

    fun stop() {
        val callbacksToNotify = mutableListOf<() -> Unit>()
        synchronized(lock) {
            while (speechQueue.isNotEmpty()) {
                speechQueue.removeFirst().onComplete?.let { callbacksToNotify += it }
            }
            activeCompletionCallback?.let {
                callbacksToNotify += it
                activeCompletionCallback = null
            }
            activeAndroidTestUtterance = false
            activeAndroidTestFallbackReason = null
            isSpeaking = false
        }
        stopActivePlaybackEngines()
        callbacksToNotify.forEach { it.invoke() }
    }

    fun setMuted(muted: Boolean) {
        val shouldStop: Boolean
        synchronized(lock) {
            val changed = isMuted != muted
            isMuted = muted
            shouldStop = muted && changed
        }
        if (shouldStop) {
            stop()
            _status.update {
                if (it.isTestPlaying) {
                    it.copy(isTestPlaying = false, testStatusMessage = "Dihentikan (Audio Mute)")
                } else {
                    it
                }
            }
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        ttsVolume = clamped
        prefs.edit().putFloat(KEY_TTS_VOLUME, clamped).apply()
        val track = synchronized(lock) { activeAudioTrack }
        if (track != null) {
            try {
                track.setVolume(if (isMuted) 0f else clamped)
            } catch (_: Exception) {
            }
        }
        _status.update { it.copy(ttsVolume = clamped) }
    }

    fun setNeuralEnabled(enabled: Boolean) {
        isNeuralEnabled = enabled
        prefs.edit().putBoolean(KEY_NEURAL_ENABLED, enabled).apply()
        sherpaLastRuntimeError = null
        if (enabled) {
            sherpaInitError = null
        }
        // Hentikan suara yang sedang diputar dari mesin sebelumnya agar pergantian mode berlaku detik itu juga
        stop()
        if (enabled && isSherpaLibraryAvailable && findOnnxModelFiles() != null) {
            refreshModelState()
            engineScope.launch {
                ensureSherpaInitialized()
                refreshModelState()
            }
        } else {
            refreshModelState()
        }
    }

    fun refreshModelState() {
        val modelFiles = findOnnxModelFiles()
        val totalBytes = if (modelDir.exists()) calculateDirSize(modelDir) else 0L
        val currentState = _status.value.modelState
        val isEspeakComplete = isEspeakDataComplete(modelFiles?.dataDir)

        val nextModelState = when {
            currentState == NeuralTtsModelState.DOWNLOADING -> NeuralTtsModelState.DOWNLOADING
            modelFiles != null -> NeuralTtsModelState.READY
            currentState == NeuralTtsModelState.ERROR -> NeuralTtsModelState.ERROR
            else -> NeuralTtsModelState.NOT_DOWNLOADED
        }

        val usingNeuralNow = isNeuralEnabled &&
            nextModelState == NeuralTtsModelState.READY &&
            isSherpaLibraryAvailable &&
            sherpaOfflineTts != null

        val activeError = if (isNeuralEnabled) {
            sherpaInitError ?: sherpaLastRuntimeError ?: if (!isSherpaLibraryAvailable) sherpaDetectError else null
        } else {
            null
        }

        val engineLabel = when {
            usingNeuralNow -> "Aktif (Neural Offline)"
            nextModelState == NeuralTtsModelState.READY && isNeuralEnabled && !isSherpaLibraryAvailable ->
                "Fallback TTS HP (Menunggu .aar)"
            activeError != null -> "Fallback TTS Bawaan HP"
            else -> "TTS Bawaan HP"
        }

        val detail = when {
            nextModelState == NeuralTtsModelState.DOWNLOADING ->
                "Mengunduh model suara neural…"
            nextModelState == NeuralTtsModelState.NOT_DOWNLOADED ->
                "Belum diunduh • Menggunakan TTS bawaan HP"
            nextModelState == NeuralTtsModelState.ERROR ->
                _status.value.statusDetail
            usingNeuralNow && !isEspeakComplete ->
                "Aktif (Neural) • espeak-ng-data hanya ${countFilesInDir(modelFiles?.dataDir)} file (akan diunduh otomatis)"
            usingNeuralNow ->
                "Aktif (Neural) • ${formatSizeMb(totalBytes)} tersimpan di perangkat"
            !isSherpaLibraryAvailable ->
                sherpaDetectError?.let { err ->
                    "Model terunduh (${formatSizeMb(totalBytes)}) • Gagal muat Sherpa-ONNX: $err"
                } ?: "Model terunduh (${formatSizeMb(totalBytes)}) • Tambahkan sherpa-onnx.aar di app/libs untuk aktivasi neural"
            sherpaInitError != null && isNeuralEnabled ->
                "Fallback TTS HP! Error: $sherpaInitError"
            sherpaLastRuntimeError != null && isNeuralEnabled ->
                "Fallback TTS HP! Error: $sherpaLastRuntimeError"
            modelFiles != null && !isEspeakComplete ->
                "espeak-ng-data belum lengkap (${countFilesInDir(modelFiles.dataDir)} file) • Tekan Tes Suara untuk unduh otomatis"
            isNeuralEnabled ->
                "Model siap (${formatSizeMb(totalBytes)}) • Menyiapkan mesin neural…"
            else ->
                "Model siap (${formatSizeMb(totalBytes)}) • Beralih ke TTS bawaan HP"
        }

        _status.update { prev ->
            prev.copy(
                modelState = nextModelState,
                isNeuralEnabled = isNeuralEnabled,
                isSherpaLibraryAvailable = isSherpaLibraryAvailable,
                isNeuralActive = usingNeuralNow,
                hasEngineError = activeError != null ||
                    (isNeuralEnabled && nextModelState == NeuralTtsModelState.READY && !isSherpaLibraryAvailable) ||
                    (nextModelState == NeuralTtsModelState.READY && !isEspeakComplete),
                modelSizeBytes = totalBytes,
                activeEngineLabel = engineLabel,
                statusDetail = detail,
                ttsVolume = ttsVolume
            )
        }
    }

    /**
     * Unduh & ekstrak arsip model suara Bahasa Indonesia (`.zip`) satu kali saja ke `filesDir/tts_model/`.
     * Mengecek kelengkapan & ukuran file inti terlebih dahulu agar tidak mengunduh ulang bila sudah ada.
     */
    fun startModelDownload(
        url: String = DEFAULT_MODEL_DOWNLOAD_URL,
        forceRedownload: Boolean = false
    ) {
        if (_status.value.modelState == NeuralTtsModelState.DOWNLOADING) return
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) {
            _status.update {
                it.copy(
                    modelState = NeuralTtsModelState.ERROR,
                    statusDetail = "URL model belum dikonfigurasi. Isi DEFAULT_MODEL_DOWNLOAD_URL di NeuralTtsEngine.kt."
                )
            }
            return
        }

        val existingModel = findOnnxModelFiles()
        if (!forceRedownload && existingModel != null && isEspeakDataComplete(existingModel.dataDir)) {
            isNeuralEnabled = true
            prefs.edit().putBoolean(KEY_NEURAL_ENABLED, true).apply()
            _status.update { prev ->
                prev.copy(
                    modelState = NeuralTtsModelState.READY,
                    downloadProgress = 1f
                )
            }
            if (isSherpaLibraryAvailable) {
                engineScope.launch {
                    initializeSherpaEngineIfPossible(forceReinit = false)
                    refreshModelState()
                }
            } else {
                refreshModelState()
            }
            return
        }

        downloadJob?.cancel()
        downloadJob = engineScope.launch {
            _status.update {
                it.copy(
                    modelState = NeuralTtsModelState.DOWNLOADING,
                    downloadProgress = 0f,
                    statusDetail = "Memeriksa & menghubungkan ke GitHub Releases…"
                )
            }
            val tempFile = File(appContext.cacheDir, "sherpa_tts_download.tmp")
            try {
                if (!modelDir.exists()) modelDir.mkdirs()

                val request = Request.Builder()
                    .url(cleanUrl)
                    .header("User-Agent", "DenzLiveStudio-Android")
                    .header("Accept", "application/octet-stream, application/zip, */*")
                    .build()

                executeWithRedirects(request).use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code}: gagal mengunduh model dari server")
                    }
                    val body = response.body ?: throw IllegalStateException("Respons server kosong")
                    val contentLength = body.contentLength()

                    BufferedInputStream(body.byteStream()).use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var totalRead = 0L
                            var lastEmitMs = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                totalRead += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= 150L) {
                                    lastEmitMs = now
                                    val progress = if (contentLength > 0L) {
                                        (totalRead.toFloat() / contentLength.toFloat()).coerceIn(0f, 0.95f)
                                    } else {
                                        0f
                                    }
                                    val mbText = formatSizeMb(totalRead)
                                    val detailText = if (contentLength > 0L) {
                                        "Mengunduh $mbText / ${formatSizeMb(contentLength)} (${(progress * 100).toInt()}%)"
                                    } else {
                                        "Mengunduh $mbText…"
                                    }
                                    _status.update { prev ->
                                        prev.copy(
                                            downloadProgress = progress,
                                            statusDetail = detailText
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }
                }

                if (!tempFile.exists() || tempFile.length() <= 1024L) {
                    throw IllegalStateException("File unduhan kosong atau terpotong")
                }

                _status.update { prev ->
                    prev.copy(
                        downloadProgress = 0.97f,
                        statusDetail = "Mengekstrak model ke penyimpanan internal…"
                    )
                }

                // Ekstrak ZIP bila URL berupa arsip, atau salin sebagai .onnx bila unduhan langsung
                if (cleanUrl.substringBefore('?').endsWith(".zip", ignoreCase = true) || isZipMagic(tempFile)) {
                    clearDirectoryContents(modelDir)
                    unzipSafely(tempFile, modelDir)
                } else {
                    clearDirectoryContents(modelDir)
                    val targetOnnx = File(modelDir, EXPECTED_ONNX_FILE_NAME)
                    tempFile.copyTo(targetOnnx, overwrite = true)
                }
                tempFile.delete()

                val found = findOnnxModelFiles()
                if (found == null) {
                    clearDirectoryContents(modelDir)
                    throw IllegalStateException(
                        "File inti model (.onnx, tokens.txt, atau espeak-ng-data) tidak lengkap atau kosong setelah ekstraksi"
                    )
                }

                val espeakDir = found.dataDir ?: File(found.modelFile.parentFile ?: modelDir, "espeak-ng-data")
                if (!isEspeakDataComplete(espeakDir)) {
                    downloadAndExtractOfficialEspeakData(espeakDir, reportProgressToStatusDetail = true)
                }

                isNeuralEnabled = true
                prefs.edit().putBoolean(KEY_NEURAL_ENABLED, true).apply()
                ensureSherpaInitialized(forceReinit = true)
                _status.update { prev ->
                    prev.copy(
                        modelState = NeuralTtsModelState.READY,
                        downloadProgress = 1f
                    )
                }
                refreshModelState()
            } catch (t: Throwable) {
                Log.w(TAG, "Model download/extract failed", t)
                tempFile.delete()
                val friendlyError = when (t) {
                    is java.net.UnknownHostException -> "Tidak ada koneksi internet atau host tidak ditemukan"
                    is java.net.SocketTimeoutException -> "Koneksi timeout saat mengunduh model (~56 MB)"
                    is java.io.IOException -> "Gangguan jaringan/penyimpanan: ${t.message ?: "gagal I/O"}"
                    else -> t.message ?: "Terjadi kesalahan saat memproses model"
                }
                _status.update { prev ->
                    prev.copy(
                        modelState = NeuralTtsModelState.ERROR,
                        downloadProgress = 0f,
                        statusDetail = "Gagal: $friendlyError (tetap pakai TTS bawaan HP)"
                    )
                }
            }
        }
    }

    fun cancelModelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        val hasExisting = findOnnxModelFiles() != null
        _status.update { prev ->
            prev.copy(
                modelState = if (hasExisting) NeuralTtsModelState.READY else NeuralTtsModelState.NOT_DOWNLOADED,
                downloadProgress = 0f
            )
        }
        refreshModelState()
    }

    fun deleteDownloadedModel() {
        downloadJob?.cancel()
        downloadJob = null
        testVoiceJob?.cancel()
        stop()
        releaseSherpaInstance()
        clearDirectoryContents(modelDir)
        isNeuralEnabled = false
        prefs.edit().putBoolean(KEY_NEURAL_ENABLED, false).apply()
        _status.update { prev ->
            prev.copy(
                modelState = NeuralTtsModelState.NOT_DOWNLOADED,
                downloadProgress = 0f
            )
        }
        refreshModelState()
    }

    fun shutdown() {
        synchronized(lock) {
            isShutdown = true
        }
        testVoiceJob?.cancel()
        downloadJob?.cancel()
        stop()
        releaseSherpaInstance()
        try {
            androidTts?.stop()
            androidTts?.shutdown()
        } catch (_: Exception) {
        }
        androidTts = null
        engineScope.cancel()
    }

    private fun drainNext() {
        val next: PendingSpeech
        val useSherpa: Boolean
        val needsLazySherpaInit: Boolean
        synchronized(lock) {
            if (isShutdown || isMuted || isSpeaking || speechQueue.isEmpty()) return
            val hasSherpaReady = isNeuralEnabled && sherpaOfflineTts != null && sherpaGenerateMethod != null
            needsLazySherpaInit = isNeuralEnabled &&
                !hasSherpaReady &&
                isSherpaLibraryAvailable &&
                sherpaInitError == null &&
                findOnnxModelFiles() != null
            if (!hasSherpaReady && !needsLazySherpaInit && !isAndroidTtsReady) {
                val testItem = speechQueue.firstOrNull { it.isTestUtterance }
                if (testItem != null) {
                    val err = sherpaInitError ?: sherpaDetectError ?: "Mesin suara neural & TTS HP belum siap"
                    _status.update {
                        it.copy(
                            isTestPlaying = false,
                            isTestError = true,
                            testStatusMessage = "Fallback TTS HP! Error: $err"
                        )
                    }
                }
                return
            }
            next = speechQueue.removeFirst()
            isSpeaking = true
            activeCompletionCallback = next.onComplete
            useSherpa = hasSherpaReady || needsLazySherpaInit
        }

        if (useSherpa) {
            activePlaybackJob = engineScope.launch {
                if (needsLazySherpaInit) {
                    ensureSherpaInitialized()
                    refreshModelState()
                }
                val canRunSherpa = synchronized(lock) {
                    isNeuralEnabled && sherpaOfflineTts != null && sherpaGenerateMethod != null
                }
                val result = if (canRunSherpa) {
                    synthesizeAndPlayWithSherpa(
                        text = next.text,
                        speed = if (next.isTestUtterance) {
                            1.0f
                        } else if (next.isCommentator) {
                            COMMENTATOR_SPEECH_RATE
                        } else {
                            GREETING_SPEECH_RATE
                        },
                        isTestUtterance = next.isTestUtterance
                    )
                } else {
                    SherpaPlayResult.Failure(
                        sherpaInitError ?: sherpaDetectError ?: "Inisialisasi OfflineTts gagal"
                    )
                }
                when (result) {
                    is SherpaPlayResult.Success -> {
                        sherpaLastRuntimeError = null
                        refreshModelState()
                        if (next.isTestUtterance) {
                            _status.update {
                                it.copy(
                                    isTestPlaying = false,
                                    isTestError = false,
                                    testStatusMessage = TEST_STATUS_NEURAL_ACTIVE
                                )
                            }
                        }
                        finishCurrentUtterance()
                    }
                    is SherpaPlayResult.Failure -> {
                        sherpaLastRuntimeError = result.reason
                        Log.e(TAG, "Sherpa-ONNX TTS gagal: ${result.reason}. Fallback ke TTS bawaan HP.")
                        refreshModelState()
                        if (!isMuted && !isShutdown) {
                            if (next.isTestUtterance) {
                                _status.update {
                                    it.copy(
                                        isTestPlaying = true,
                                        isTestError = true,
                                        testStatusMessage = "Fallback TTS HP! Error: ${result.reason}"
                                    )
                                }
                            }
                            speakWithAndroidTts(
                                text = next.text,
                                isCommentator = next.isCommentator,
                                isTestUtterance = next.isTestUtterance,
                                fallbackReason = result.reason
                            )
                        } else {
                            if (next.isTestUtterance) {
                                _status.update {
                                    it.copy(
                                        isTestPlaying = false,
                                        isTestError = true,
                                        testStatusMessage = "Fallback TTS HP! Error: ${result.reason}"
                                    )
                                }
                            }
                            finishCurrentUtterance()
                        }
                    }
                }
            }
        } else {
            val reason = when {
                !isNeuralEnabled -> null
                !isSherpaLibraryAvailable -> sherpaDetectError ?: "Library sherpa-onnx.aar belum terpasang"
                findOnnxModelFiles() == null -> describeMissingModelFiles()
                sherpaInitError != null -> sherpaInitError
                else -> sherpaLastRuntimeError ?: "Sherpa-ONNX tidak aktif"
            }
            if (next.isTestUtterance && reason != null) {
                _status.update {
                    it.copy(
                        isTestPlaying = true,
                        isTestError = true,
                        testStatusMessage = "Fallback TTS HP! Error: $reason"
                    )
                }
            }
            speakWithAndroidTts(
                text = next.text,
                isCommentator = next.isCommentator,
                isTestUtterance = next.isTestUtterance,
                fallbackReason = reason
            )
        }
    }

    private fun speakWithAndroidTts(
        text: String,
        isCommentator: Boolean,
        isTestUtterance: Boolean = false,
        fallbackReason: String? = null
    ) {
        val engine = androidTts
        if (engine == null || !isAndroidTtsReady) {
            if (isTestUtterance) {
                _status.update {
                    it.copy(
                        isTestPlaying = false,
                        isTestError = true,
                        testStatusMessage = if (fallbackReason != null) {
                            "Fallback TTS HP! Error: $fallbackReason (TTS bawaan HP belum siap)"
                        } else {
                            "Error: TTS bawaan HP belum siap"
                        }
                    )
                }
            }
            finishCurrentUtterance()
            return
        }
        synchronized(lock) {
            activeAndroidTestUtterance = isTestUtterance
            activeAndroidTestFallbackReason = fallbackReason
        }
        val result = try {
            if (isCommentator) {
                engine.setSpeechRate(COMMENTATOR_SPEECH_RATE)
                engine.setPitch(COMMENTATOR_PITCH)
            } else {
                engine.setSpeechRate(GREETING_SPEECH_RATE)
                engine.setPitch(GREETING_PITCH)
            }
            val params = Bundle().apply {
                putFloat(
                    TextToSpeech.Engine.KEY_PARAM_VOLUME,
                    if (isMuted) 0f else ttsVolume.coerceIn(0f, 1f)
                )
            }
            engine.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                params,
                if (isCommentator) "comm_${UUID.randomUUID()}" else "join_${UUID.randomUUID()}"
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Android TTS speak gagal", t)
            TextToSpeech.ERROR
        }
        if (result == TextToSpeech.ERROR) {
            if (isTestUtterance) {
                synchronized(lock) {
                    activeAndroidTestUtterance = false
                    activeAndroidTestFallbackReason = null
                }
                _status.update {
                    it.copy(
                        isTestPlaying = false,
                        isTestError = true,
                        testStatusMessage = if (fallbackReason != null) {
                            "Fallback TTS HP! Error: $fallbackReason (TTS HP gagal memutar)"
                        } else {
                            "Error: Gagal memutar TTS bawaan HP"
                        }
                    )
                }
            }
            finishCurrentUtterance()
        }
    }

    private fun finishCurrentUtterance() {
        val callback: (() -> Unit)?
        synchronized(lock) {
            isSpeaking = false
            activeAndroidTestUtterance = false
            activeAndroidTestFallbackReason = null
            callback = activeCompletionCallback
            activeCompletionCallback = null
        }
        callback?.invoke()
        drainNext()
    }

    private fun stopActivePlaybackEngines() {
        activePlaybackJob?.cancel()
        activePlaybackJob = null
        try {
            activeAudioTrack?.pause()
            activeAudioTrack?.flush()
            activeAudioTrack?.stop()
            activeAudioTrack?.release()
        } catch (_: Exception) {
        }
        activeAudioTrack = null
        try {
            androidTts?.stop()
        } catch (_: Exception) {
        }
    }

    private fun initAndroidTtsFallback() {
        androidTts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = androidTts ?: return@TextToSpeech
                val idResult = engine.setLanguage(ID_LOCALE)
                if (idResult == TextToSpeech.LANG_MISSING_DATA ||
                    idResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    engine.language = Locale.getDefault()
                }
                engine.setSpeechRate(GREETING_SPEECH_RATE)
                engine.setPitch(GREETING_PITCH)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit

                    override fun onDone(utteranceId: String?) {
                        val wasTest: Boolean
                        val reason: String?
                        synchronized(lock) {
                            wasTest = activeAndroidTestUtterance
                            reason = activeAndroidTestFallbackReason
                        }
                        if (wasTest) {
                            _status.update {
                                it.copy(
                                    isTestPlaying = false,
                                    isTestError = reason != null,
                                    testStatusMessage = if (reason != null) {
                                        "Fallback TTS HP! Error: $reason"
                                    } else {
                                        "Berhasil (TTS Bawaan HP)"
                                    }
                                )
                            }
                        }
                        finishCurrentUtterance()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        handleAndroidTtsError()
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        handleAndroidTtsError("kode $errorCode")
                    }
                })
                synchronized(lock) {
                    isAndroidTtsReady = true
                }
                drainNext()
            } else {
                Log.w(TAG, "Inisialisasi Android TextToSpeech gagal (status=$status)")
            }
        }
    }

    private fun handleAndroidTtsError(detail: String? = null) {
        val wasTest: Boolean
        val reason: String?
        synchronized(lock) {
            wasTest = activeAndroidTestUtterance
            reason = activeAndroidTestFallbackReason
        }
        if (wasTest) {
            val errDetail = detail?.let { "TTS HP error ($it)" } ?: "TTS HP gagal"
            _status.update {
                it.copy(
                    isTestPlaying = false,
                    isTestError = true,
                    testStatusMessage = reason?.let { r -> "Fallback TTS HP! Error: $r ($errDetail)" } ?: "Error: $errDetail"
                )
            }
        }
        finishCurrentUtterance()
    }

    private fun detectSherpaLibrary(): Boolean {
        return try {
            Class.forName(SHERPA_OFFLINE_TTS_CLASS)
            sherpaDetectError = null
            true
        } catch (t: Throwable) {
            val root = unwrapThrowable(t)
            sherpaDetectError = if (root is ClassNotFoundException) {
                "Library sherpa-onnx.aar belum terpasang (${root.message ?: SHERPA_OFFLINE_TTS_CLASS})"
            } else {
                "${root.javaClass.simpleName}: ${root.message ?: "gagal memuat library Sherpa-ONNX"}"
            }
            Log.w(TAG, "Sherpa-ONNX tidak tersedia: $sherpaDetectError", t)
            false
        }
    }

    private fun ensureSherpaInitialized(forceReinit: Boolean = false) {
        synchronized(sherpaInitLock) {
            initializeSherpaEngineIfPossible(forceReinit = forceReinit)
        }
    }

    private fun cleanAbsolutePath(file: File): String {
        val raw = file.absolutePath
        return if (raw.length > 1) raw.trimEnd('/', '\\') else raw
    }

    private fun initializeSherpaEngineIfPossible(forceReinit: Boolean = false) {
        if (!isSherpaLibraryAvailable) return
        val files = findOnnxModelFiles()
        if (files == null) {
            releaseSherpaInstance()
            sherpaInitError = describeMissingModelFiles()
            return
        }
        val shouldReinit = forceReinit || synchronized(lock) {
            sherpaOfflineTts == null ||
                sherpaGenerateMethod == null ||
                activeSherpaModelFiles != files
        }
        if (!shouldReinit) return
        releaseSherpaInstance()
        try {
            sherpaInitError = null
            sherpaLastRuntimeError = null
            val vitsConfigClass = Class.forName(SHERPA_VITS_CONFIG_CLASS)
            val modelConfigClass = Class.forName(SHERPA_MODEL_CONFIG_CLASS)
            val ttsConfigClass = Class.forName(SHERPA_TTS_CONFIG_CLASS)
            val offlineTtsClass = Class.forName(SHERPA_OFFLINE_TTS_CLASS)

            val modelFile = files.modelFile.takeIf { it.isFile && it.length() > 0L }
                ?: throw IllegalStateException("File model .onnx tidak valid atau kosong di ${modelDir.absolutePath}")
            val tokensFile = files.tokensFile?.takeIf { it.isFile && it.length() > 0L }
                ?: throw IllegalStateException("File tokens.txt tidak ditemukan atau kosong di ${modelDir.absolutePath}")
            val dataDirFile = files.dataDir?.takeIf { it.isDirectory }
                ?: File(modelFile.parentFile ?: modelDir, "espeak-ng-data")

            // Jika isi espeak-ng-data masih belum lengkap (<50 file), unduh & ekstrak paket resmi
            // Sherpa-ONNX (espeak-ng-data.tar.bz2) tanpa menghapus .onnx dan tokens.txt.
            if (!isEspeakDataComplete(dataDirFile)) {
                downloadAndExtractOfficialEspeakData(dataDirFile, reportProgressToStatusDetail = true)
            }
            if (!isEspeakDataComplete(dataDirFile)) {
                throw IllegalStateException(
                    "Paket resmi espeak-ng-data belum lengkap (${countFilesInDir(dataDirFile)} file)"
                )
            }

            val dataDirEntries = dataDirFile.list()
            if (!dataDirFile.isDirectory || !dataDirFile.canRead() || dataDirEntries.isNullOrEmpty()) {
                throw IllegalStateException(
                    "Folder espeak-ng-data tidak dapat dibaca atau kosong di ${cleanAbsolutePath(dataDirFile)} " +
                        "(isDir=${dataDirFile.isDirectory}, canRead=${dataDirFile.canRead()}, entries=${dataDirEntries?.size ?: -1})"
                )
            }

            val modelAbsPath = cleanAbsolutePath(modelFile)
            val tokensAbsPath = cleanAbsolutePath(tokensFile)
            val dataDirAbsPath = cleanAbsolutePath(dataDirFile)
            val sherpaVersion = detectSherpaVersion(offlineTtsClass)

            Log.i(
                TAG,
                "Inisialisasi Sherpa-ONNX OfflineTts (version=$sherpaVersion) -> onnx=$modelAbsPath (${formatSizeMb(modelFile.length())}), " +
                    "tokens=$tokensAbsPath, dataDir=$dataDirAbsPath (${countFilesInDir(dataDirFile)} file, canRead=${dataDirFile.canRead()}), lexicon=\"\""
            )

            val vitsConfig = instantiateConfigClass(vitsConfigClass)
            setRequiredField(vitsConfig, "model", modelAbsPath)
            setRequiredField(vitsConfig, "tokens", tokensAbsPath)
            setRequiredField(vitsConfig, "dataDir", dataDirAbsPath)
            // Pastikan lexicon selalu dikosongkan ("") untuk model Piper/VITS espeak-ng
            setFieldIfExists(vitsConfig, "lexicon", "")
            setFieldIfExists(vitsConfig, "dictDir", "")
            setFieldIfExists(vitsConfig, "noiseScale", 0.667f)
            setFieldIfExists(vitsConfig, "noiseScaleW", 0.8f)
            setFieldIfExists(vitsConfig, "lengthScale", 1.0f)

            val modelConfig = instantiateConfigClass(modelConfigClass)
            setRequiredField(modelConfig, "vits", vitsConfig)
            setFieldIfExists(modelConfig, "numThreads", 2)
            setFieldIfExists(modelConfig, "debug", true)
            setFieldIfExists(modelConfig, "provider", "cpu")

            val ttsConfig = instantiateConfigClass(ttsConfigClass)
            setRequiredField(ttsConfig, "model", modelConfig)
            setFieldIfExists(ttsConfig, "maxNumSentences", 1)
            setFieldIfExists(ttsConfig, "silenceScale", 0.2f)

            val constructor = offlineTtsClass.constructors.firstOrNull { ctor ->
                val params = ctor.parameterTypes
                params.size == 2 && params[1] == ttsConfigClass
            } ?: offlineTtsClass.constructors.firstOrNull { ctor ->
                val params = ctor.parameterTypes
                params.size == 1 && params[0] == ttsConfigClass
            } ?: throw NoSuchMethodException("Constructor OfflineTts tidak cocok")

            val instance = if (constructor.parameterCount == 2) {
                constructor.newInstance(null, ttsConfig)
            } else {
                constructor.newInstance(ttsConfig)
            }

            val allGenerateMethods = offlineTtsClass.methods
                .filter { m -> m.name.startsWith("generate") && !m.name.contains("$") }
                .sortedBy { it.name }
            val genMethodSignatures = allGenerateMethods.joinToString("; ") { formatMethodSignature(it) }
            Log.i(TAG, "OfflineTts generate overloads: $genMethodSignatures")

            val genWithConfigMethod = allGenerateMethods.firstOrNull { m ->
                m.name == "generateWithConfig" &&
                    m.parameterCount == 2 &&
                    m.parameterTypes[0] == String::class.java
            }
            val genConfigClass = genWithConfigMethod?.parameterTypes?.getOrNull(1)
            val genConfigFields = genConfigClass?.let { cls ->
                cls.declaredFields
                    .filter { !it.isSynthetic && !java.lang.reflect.Modifier.isStatic(it.modifiers) }
                    .joinToString(",") { "${it.name}:${it.type.simpleName}" }
            } ?: "N/A"
            if (genConfigClass != null) {
                Log.i(TAG, "GenerationConfig fields (${genConfigClass.name}): [$genConfigFields]")
            }

            val genWithCallbackMethod = allGenerateMethods.firstOrNull { m ->
                m.name == "generateWithCallback" &&
                    m.parameterCount == 4 &&
                    m.parameterTypes[0] == String::class.java &&
                    m.parameterTypes[1] == Int::class.javaPrimitiveType &&
                    m.parameterTypes[2] == Float::class.javaPrimitiveType
            } ?: allGenerateMethods.firstOrNull { m ->
                m.name == "generateWithCallback" &&
                    m.parameterCount >= 2 &&
                    m.parameterTypes[0] == String::class.java
            }

            val genMethod = allGenerateMethods.firstOrNull { m ->
                m.name == "generate" &&
                    m.parameterCount == 3 &&
                    m.parameterTypes[0] == String::class.java &&
                    m.parameterTypes[1] == Int::class.javaPrimitiveType &&
                    m.parameterTypes[2] == Float::class.javaPrimitiveType
            } ?: allGenerateMethods.firstOrNull { m ->
                m.name == "generate" &&
                    m.parameterCount == 3 &&
                    m.parameterTypes[0] == String::class.java
            } ?: allGenerateMethods.firstOrNull { m ->
                m.name == "generate" &&
                    m.parameterCount == 2 &&
                    m.parameterTypes[0] == String::class.java &&
                    m.parameterTypes[1] == Int::class.javaPrimitiveType
            } ?: allGenerateMethods.firstOrNull { m ->
                m.name == "generate" &&
                    m.parameterCount == 1 &&
                    m.parameterTypes[0] == String::class.java
            }

            if (genMethod == null && genWithConfigMethod == null && genWithCallbackMethod == null) {
                throw NoSuchMethodException("Method OfflineTts.generate* tidak ditemukan (tersedia: $genMethodSignatures)")
            }

            val relMethod = offlineTtsClass.methods.firstOrNull { m ->
                m.name == "release" && m.parameterCount == 0
            }

            val ttsSr = querySherpaIntMethod(instance, "sampleRate", "getSampleRate")
            val ttsSpeakers = querySherpaIntMethod(instance, "numSpeakers", "getNumSpeakers")

            synchronized(lock) {
                sherpaOfflineTts = instance
                sherpaGenerateMethod = genMethod
                sherpaGenerateWithConfigMethod = genWithConfigMethod
                sherpaGenerateWithCallbackMethod = genWithCallbackMethod
                sherpaGenerationConfigClass = genConfigClass
                sherpaGenConfigFieldsSummary = genConfigFields
                sherpaReleaseMethod = relMethod
                activeSherpaModelFiles = files
            }
            Log.i(
                TAG,
                "Sherpa-ONNX OfflineTts siap: model=$modelAbsPath, " +
                    "withConfig=${genWithConfigMethod?.let { formatMethodSignature(it) } ?: "N/A"}, " +
                    "withCallback=${genWithCallbackMethod?.let { formatMethodSignature(it) } ?: "N/A"}, " +
                    "generate=${genMethod?.let { formatMethodSignature(it) } ?: "N/A"}, " +
                    "ttsSampleRate=$ttsSr, ttsNumSpeakers=$ttsSpeakers"
            )
        } catch (t: Throwable) {
            val root = unwrapThrowable(t)
            val diag = buildEmptySamplesDiagnostic(
                sampleRate = null,
                ttsInstance = null,
                originalError = root
            )
            sherpaInitError = diag
            Log.e(TAG, "Gagal inisialisasi Sherpa-ONNX: $diag", root)
            releaseSherpaInstance()
        }
    }

    private fun instantiateConfigClass(clazz: Class<*>): Any {
        return try {
            clazz.getDeclaredConstructor().newInstance()
        } catch (_: NoSuchMethodException) {
            val defaultCtor = clazz.constructors.firstOrNull { ctor ->
                ctor.parameterTypes.lastOrNull()?.name == "kotlin.jvm.internal.DefaultConstructorMarker"
            } ?: throw NoSuchMethodException("Constructor default ${clazz.simpleName} tidak ditemukan")
            val paramTypes = defaultCtor.parameterTypes
            val markerIdx = paramTypes.lastIndex
            val maskCount = if (markerIdx <= 33) 1 else 2
            val firstMaskIdx = (markerIdx - maskCount).coerceAtLeast(0)
            val args = Array<Any?>(paramTypes.size) { idx ->
                val type = paramTypes[idx]
                when {
                    idx == markerIdx -> null
                    idx in firstMaskIdx until markerIdx && type == Int::class.javaPrimitiveType -> -1
                    type == Boolean::class.javaPrimitiveType -> false
                    type == Int::class.javaPrimitiveType -> 0
                    type == Long::class.javaPrimitiveType -> 0L
                    type == Float::class.javaPrimitiveType -> 0f
                    type == Double::class.javaPrimitiveType -> 0.0
                    type == String::class.java -> ""
                    !type.isPrimitive && type.name.startsWith("com.k2fsa.sherpa.onnx.") ->
                        runCatching { instantiateConfigClass(type) }.getOrNull()
                    else -> null
                }
            }
            defaultCtor.newInstance(*args)
        }
    }

    private suspend fun synthesizeAndPlayWithSherpa(
        text: String,
        speed: Float,
        isTestUtterance: Boolean
    ): SherpaPlayResult {
        val instance: Any
        val genMethod: java.lang.reflect.Method?
        val genWithConfigMethod: java.lang.reflect.Method?
        val genWithCallbackMethod: java.lang.reflect.Method?
        val genConfigClass: Class<*>?
        synchronized(lock) {
            instance = sherpaOfflineTts
                ?: return SherpaPlayResult.Failure(
                    sherpaInitError ?: buildEmptySamplesDiagnostic(
                        sampleRate = null,
                        ttsInstance = null,
                        originalError = IllegalStateException("Instance OfflineTts belum siap")
                    )
                )
            genMethod = sherpaGenerateMethod
            genWithConfigMethod = sherpaGenerateWithConfigMethod
            genWithCallbackMethod = sherpaGenerateWithCallbackMethod
            genConfigClass = sherpaGenerationConfigClass
        }
        val cleanText = text.trim().ifEmpty { DEFAULT_EMPTY_FALLBACK_TEXT }
        val safeSpeed = if (isTestUtterance) {
            1.0f
        } else if (speed.isFinite() && speed > 0f) {
            speed
        } else {
            1.0f
        }
        val attemptSummaries = mutableListOf<String>()
        var lastMethodUsed: java.lang.reflect.Method? = genWithConfigMethod ?: genWithCallbackMethod ?: genMethod
        var lastError: Throwable? = null
        var lastSampleRate: Int? = null
        var samplesToPlay: FloatArray? = null
        var sampleRateToPlay = 0
        var usedHaloFallback = false

        fun recordAttempt(label: String, result: SherpaRawGenResult): Boolean {
            if (result.error != null) {
                lastError = result.error
                val r = unwrapThrowable(result.error)
                attemptSummaries.add("$label=error(${r.javaClass.simpleName}: ${r.message ?: "tanpa pesan"})")
                return false
            }
            if (result.parseError != null) {
                attemptSummaries.add("$label=parseError(${result.parseError})")
                return false
            }
            val s = result.samples
            val sr = result.sampleRate ?: 0
            lastSampleRate = sr
            if (s != null && s.isNotEmpty() && sr > 0) {
                samplesToPlay = s
                sampleRateToPlay = sr
                attemptSummaries.add("$label=OK(${s.size} samples, sr=$sr)")
                return true
            }
            attemptSummaries.add("$label=0 samples(sr=$sr)")
            return false
        }

        return try {
            // 1. Prioritas utama: generateWithConfig(text, GenerationConfig(sid=0, speed, silenceScale=0.2f))
            if (genWithConfigMethod != null && genConfigClass != null) {
                lastMethodUsed = genWithConfigMethod
                val cfgRes = invokeSherpaGenerateWithConfig(
                    instance = instance,
                    method = genWithConfigMethod,
                    configClass = genConfigClass,
                    text = cleanText,
                    sid = 0,
                    speed = safeSpeed,
                    silenceScale = 0.2f
                )
                Log.d(TAG, "Sherpa generateWithConfig text=\"$cleanText\" -> samples=${cfgRes.samples?.size}, sr=${cfgRes.sampleRate}, err=${cfgRes.error}")
                recordAttempt("withConfig", cfgRes)
            }

            // 2. Fallback otomatis: generateWithCallback
            if (samplesToPlay == null && genWithCallbackMethod != null) {
                lastMethodUsed = genWithCallbackMethod
                val cbRes = invokeSherpaGenerateWithCallback(
                    instance = instance,
                    method = genWithCallbackMethod,
                    text = cleanText,
                    sid = 0,
                    speed = safeSpeed
                )
                Log.d(TAG, "Sherpa generateWithCallback text=\"$cleanText\" -> samples=${cbRes.samples?.size}, sr=${cbRes.sampleRate}, err=${cbRes.error}")
                recordAttempt("withCallback", cbRes)
            }

            // 3. Fallback klasik: generate(text, sid, speed)
            if (samplesToPlay == null && genMethod != null) {
                lastMethodUsed = genMethod
                val genRes = invokeSherpaGenerate(instance, genMethod, cleanText, 0, safeSpeed)
                Log.d(TAG, "Sherpa generate text=\"$cleanText\" -> samples=${genRes.samples?.size}, sr=${genRes.sampleRate}, err=${genRes.error}")
                recordAttempt("generate", genRes)
            }

            // 4. Tes pembanding kata singkat "Halo" jika semua masih 0 samples
            var haloResultText: String? = null
            if (samplesToPlay == null && !cleanText.equals("Halo", ignoreCase = true)) {
                val haloRes = when {
                    genWithConfigMethod != null && genConfigClass != null ->
                        invokeSherpaGenerateWithConfig(instance, genWithConfigMethod, genConfigClass, "Halo", 0, 1.0f, 0.2f)
                    genWithCallbackMethod != null ->
                        invokeSherpaGenerateWithCallback(instance, genWithCallbackMethod, "Halo", 0, 1.0f)
                    genMethod != null ->
                        invokeSherpaGenerate(instance, genMethod, "Halo", 0, 1.0f)
                    else -> SherpaRawGenResult(parseError = "Tidak ada method generate*")
                }
                haloResultText = when {
                    haloRes.error != null -> {
                        val r = unwrapThrowable(haloRes.error)
                        "error(${r.javaClass.simpleName}: ${r.message ?: "tanpa pesan"})"
                    }
                    haloRes.samples != null && haloRes.samples.isNotEmpty() && (haloRes.sampleRate ?: 0) > 0 -> {
                        samplesToPlay = haloRes.samples
                        sampleRateToPlay = haloRes.sampleRate!!
                        usedHaloFallback = true
                        "OK (${samplesToPlay!!.size} samples, sr=$sampleRateToPlay)"
                    }
                    else -> "0 samples (sr=${haloRes.sampleRate ?: "null"})"
                }
                Log.d(TAG, "Sherpa comparison test \"Halo\" -> $haloResultText")
            }

            val finalSamples = samplesToPlay
            if (finalSamples == null || finalSamples.isEmpty() || sampleRateToPlay <= 0) {
                return SherpaPlayResult.Failure(
                    buildEmptySamplesDiagnostic(
                        sampleRate = lastSampleRate,
                        ttsInstance = instance,
                        originalError = lastError,
                        attemptedText = cleanText,
                        selectedMethod = lastMethodUsed,
                        haloComparisonResult = haloResultText,
                        attemptSummary = attemptSummaries.joinToString(", ")
                    )
                )
            }

            if (isMuted || isShutdown) {
                return SherpaPlayResult.Failure("Audio sedang dimatikan")
            }

            if (isTestUtterance) {
                _status.update {
                    it.copy(
                        isTestPlaying = true,
                        isTestError = usedHaloFallback,
                        testStatusMessage = if (usedHaloFallback) {
                            "Teks utama 0 samples, tetapi tes \"Halo\" berhasil (${finalSamples.size} samples) • Memutar via Sherpa-ONNX"
                        } else {
                            TEST_STATUS_NEURAL_ACTIVE
                        }
                    )
                }
            }

            playFloatPcm(finalSamples, sampleRateToPlay)
            if (usedHaloFallback) {
                SherpaPlayResult.Failure(
                    "Teks utama \"$cleanText\" menghasilkan 0 samples, tetapi tes pembanding \"Halo\" BERHASIL " +
                        "(${finalSamples.size} samples, sr=$sampleRateToPlay) • " +
                        buildEmptySamplesDiagnostic(
                            sampleRate = lastSampleRate,
                            ttsInstance = instance,
                            originalError = lastError,
                            attemptedText = cleanText,
                            selectedMethod = lastMethodUsed,
                            haloComparisonResult = haloResultText,
                            attemptSummary = attemptSummaries.joinToString(", ")
                        )
                )
            } else {
                SherpaPlayResult.Success(sampleRate = sampleRateToPlay)
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val root = unwrapThrowable(t)
            val diag = buildEmptySamplesDiagnostic(
                sampleRate = null,
                ttsInstance = instance,
                originalError = root,
                attemptedText = cleanText,
                selectedMethod = lastMethodUsed,
                attemptSummary = attemptSummaries.joinToString(", ")
            )
            Log.e(TAG, "Inferensi/pemutaran Sherpa-ONNX gagal: $diag", root)
            SherpaPlayResult.Failure(diag)
        }
    }

    private data class SherpaRawGenResult(
        val samples: FloatArray? = null,
        val sampleRate: Int? = null,
        val error: Throwable? = null,
        val parseError: String? = null
    )

    private fun invokeSherpaGenerateWithConfig(
        instance: Any,
        method: java.lang.reflect.Method,
        configClass: Class<*>,
        text: String,
        sid: Int,
        speed: Float,
        silenceScale: Float
    ): SherpaRawGenResult {
        val genConfig = try {
            val cfg = instantiateConfigClass(configClass)
            setFieldIfExists(cfg, "sid", sid)
            setFieldIfExists(cfg, "speed", speed)
            setFieldIfExists(cfg, "silenceScale", silenceScale)
            cfg
        } catch (t: Throwable) {
            return SherpaRawGenResult(error = unwrapThrowable(t))
        }
        val audioObj = try {
            method.invoke(instance, text, genConfig)
        } catch (t: Throwable) {
            return SherpaRawGenResult(error = unwrapThrowable(t))
        } ?: return SherpaRawGenResult(parseError = "generateWithConfig() mengembalikan null")
        return parseGeneratedAudioObject(audioObj)
    }

    private fun invokeSherpaGenerateWithCallback(
        instance: Any,
        method: java.lang.reflect.Method,
        text: String,
        sid: Int,
        speed: Float
    ): SherpaRawGenResult {
        val collectedChunks = mutableListOf<FloatArray>()
        val cbParamType = method.parameterTypes.lastOrNull()
            ?: return SherpaRawGenResult(parseError = "Parameter callback tidak ditemukan")
        val callbackArg: Any = when {
            cbParamType.name == "kotlin.jvm.functions.Function1" -> {
                val fn: (FloatArray) -> Int = { chunk ->
                    if (chunk.isNotEmpty()) {
                        collectedChunks.add(chunk.copyOf())
                    }
                    1
                }
                fn
            }
            cbParamType.isInterface -> {
                java.lang.reflect.Proxy.newProxyInstance(
                    cbParamType.classLoader,
                    arrayOf(cbParamType)
                ) { _, proxyMethod, args ->
                    val chunk = args?.firstOrNull() as? FloatArray
                    if (chunk != null && chunk.isNotEmpty()) {
                        collectedChunks.add(chunk.copyOf())
                    }
                    when (proxyMethod.returnType) {
                        Int::class.javaPrimitiveType, java.lang.Integer::class.java -> 1
                        Boolean::class.javaPrimitiveType, java.lang.Boolean::class.java -> true
                        else -> null
                    }
                }
            }
            else -> return SherpaRawGenResult(parseError = "Tipe callback tidak didukung: ${cbParamType.simpleName}")
        }

        val audioObj = try {
            when (method.parameterCount) {
                4 -> method.invoke(instance, text, sid, speed, callbackArg)
                3 -> method.invoke(instance, text, sid, callbackArg)
                2 -> method.invoke(instance, text, callbackArg)
                else -> return SherpaRawGenResult(parseError = "Signature callback tidak didukung: ${formatMethodSignature(method)}")
            }
        } catch (t: Throwable) {
            return SherpaRawGenResult(error = unwrapThrowable(t))
        }

        val parsed = if (audioObj != null) parseGeneratedAudioObject(audioObj) else SherpaRawGenResult()
        if (parsed.samples != null && parsed.samples.isNotEmpty() && (parsed.sampleRate ?: 0) > 0) {
            return parsed
        }
        if (collectedChunks.isNotEmpty()) {
            val totalLen = collectedChunks.sumOf { it.size }
            val merged = FloatArray(totalLen)
            var offset = 0
            for (c in collectedChunks) {
                System.arraycopy(c, 0, merged, offset, c.size)
                offset += c.size
            }
            val sr = parsed.sampleRate?.takeIf { it > 0 }
                ?: querySherpaIntMethod(instance, "sampleRate", "getSampleRate")
                ?: 0
            return SherpaRawGenResult(samples = merged, sampleRate = sr)
        }
        return if (audioObj == null) {
            SherpaRawGenResult(parseError = "generateWithCallback() mengembalikan null & 0 chunk callback")
        } else {
            parsed
        }
    }

    private fun invokeSherpaGenerate(
        instance: Any,
        genMethod: java.lang.reflect.Method,
        text: String,
        sid: Int,
        speed: Float
    ): SherpaRawGenResult {
        val audioObj = try {
            when (genMethod.parameterCount) {
                3 -> genMethod.invoke(instance, text, sid, speed)
                2 -> genMethod.invoke(instance, text, sid)
                else -> genMethod.invoke(instance, text)
            }
        } catch (t: Throwable) {
            return SherpaRawGenResult(error = unwrapThrowable(t))
        } ?: return SherpaRawGenResult(parseError = "tts.generate() mengembalikan null")
        return parseGeneratedAudioObject(audioObj)
    }

    private fun parseGeneratedAudioObject(audioObj: Any): SherpaRawGenResult {
        val samplesMethod = audioObj.javaClass.methods.firstOrNull { it.name == "getSamples" && it.parameterCount == 0 }
        val sampleRateMethod = audioObj.javaClass.methods.firstOrNull { it.name == "getSampleRate" && it.parameterCount == 0 }
        val samples = (samplesMethod?.invoke(audioObj)
            ?: getFieldIfExists(audioObj, "samples")) as? FloatArray
            ?: return SherpaRawGenResult(parseError = "Data FloatArray samples tidak ditemukan pada ${audioObj.javaClass.simpleName}")
        val sampleRate = (sampleRateMethod?.invoke(audioObj)
            ?: getFieldIfExists(audioObj, "sampleRate")) as? Int
            ?: return SherpaRawGenResult(parseError = "Nilai sampleRate tidak ditemukan pada ${audioObj.javaClass.simpleName}")
        return SherpaRawGenResult(samples = samples, sampleRate = sampleRate)
    }

    private fun formatMethodSignature(method: java.lang.reflect.Method): String {
        val params = method.parameterTypes.joinToString(",") { it.simpleName }
        return "${method.name}($params):${method.returnType.simpleName}"
    }

    private suspend fun playFloatPcm(samples: FloatArray, sampleRate: Int) {
        val pcm16 = ShortArray(samples.size) { idx ->
            val clamped = samples[idx].coerceIn(-1f, 1f)
            (clamped * 32767f).toInt().toShort()
        }
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufBytes <= 0) {
            throw IllegalStateException("AudioTrack.getMinBufferSize gagal ($minBufBytes) untuk sampleRate=$sampleRate")
        }
        val bufferSizeBytes = maxOf(minBufBytes * 2, 8192)

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferSizeBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        if (audioTrack.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { audioTrack.release() }
            throw IllegalStateException("AudioTrack gagal diinisialisasi (state=${audioTrack.state})")
        }

        synchronized(lock) {
            activeAudioTrack = audioTrack
        }
        try {
            var lastAppliedVol = if (isMuted) 0f else ttsVolume.coerceIn(0f, 1f)
            audioTrack.setVolume(lastAppliedVol)
            audioTrack.play()

            var offset = 0
            val chunkSize = 2048
            while (offset < pcm16.size && !isMuted && !isShutdown) {
                val targetVol = if (isMuted) 0f else ttsVolume.coerceIn(0f, 1f)
                if (targetVol != lastAppliedVol) {
                    lastAppliedVol = targetVol
                    audioTrack.setVolume(targetVol)
                }
                val count = minOf(chunkSize, pcm16.size - offset)
                val written = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    audioTrack.write(pcm16, offset, count, AudioTrack.WRITE_BLOCKING)
                } else {
                    audioTrack.write(pcm16, offset, count)
                }
                if (written < 0) {
                    throw IllegalStateException("AudioTrack.write error ($written)")
                }
                if (written == 0) {
                    delay(10L)
                    continue
                }
                offset += written
            }

            // Tunggu hingga seluruh frame di ring buffer selesai diputar ke speaker sebelum stop() & release()
            if (!isMuted && !isShutdown && offset > 0) {
                val totalFrames = pcm16.size.toLong()
                val expectedDurationMs = ((totalFrames * 1000L) / sampleRate.coerceAtLeast(8000)).coerceAtLeast(120L)
                val drainDeadlineMs = System.currentTimeMillis() + expectedDurationMs + 900L
                while (!isMuted && !isShutdown && audioTrack.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    val playedFrames = audioTrack.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                    if (playedFrames >= totalFrames) break
                    if (System.currentTimeMillis() >= drainDeadlineMs) break
                    delay(20L)
                }
            }
        } finally {
            synchronized(lock) {
                if (activeAudioTrack === audioTrack) {
                    activeAudioTrack = null
                }
            }
            try {
                if (audioTrack.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    audioTrack.stop()
                }
            } catch (_: Exception) {
            }
            try {
                audioTrack.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun releaseSherpaInstance() {
        val instance: Any?
        val relMethod: java.lang.reflect.Method?
        synchronized(lock) {
            instance = sherpaOfflineTts
            relMethod = sherpaReleaseMethod
            sherpaOfflineTts = null
            sherpaGenerateMethod = null
            sherpaGenerateWithConfigMethod = null
            sherpaGenerateWithCallbackMethod = null
            sherpaGenerationConfigClass = null
            sherpaGenConfigFieldsSummary = "N/A"
            sherpaReleaseMethod = null
            activeSherpaModelFiles = null
        }
        if (instance != null && relMethod != null) {
            try {
                relMethod.invoke(instance)
            } catch (_: Exception) {
            }
        }
    }

    private fun setRequiredField(target: Any, name: String, value: Any?) {
        if (!setFieldIfExists(target, name, value)) {
            throw IllegalStateException("Field '$name' tidak ditemukan atau gagal diisi pada ${target.javaClass.simpleName}")
        }
    }

    private fun setFieldIfExists(target: Any, name: String, value: Any?): Boolean {
        var cls: Class<*>? = target.javaClass
        while (cls != null) {
            try {
                val field = cls.getDeclaredField(name)
                field.isAccessible = true
                field.set(target, value)
                return true
            } catch (_: NoSuchFieldException) {
                cls = cls.superclass
            } catch (_: Throwable) {
                break
            }
        }
        return try {
            val setterName = "set" + name.replaceFirstChar { it.uppercaseChar() }
            val setter = target.javaClass.methods.firstOrNull {
                it.name == setterName && it.parameterCount == 1
            } ?: return false
            setter.invoke(target, value)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun unwrapThrowable(t: Throwable): Throwable {
        var cur: Throwable = t
        var depth = 0
        while (depth < 8) {
            val next = when (cur) {
                is java.lang.reflect.InvocationTargetException -> cur.targetException
                is ExceptionInInitializerError -> cur.exception
                else -> cur.cause
            }
            if (next == null || next === cur) break
            cur = next
            depth++
        }
        return cur
    }

    private fun getFieldIfExists(target: Any, name: String): Any? {
        return try {
            val field = target.javaClass.getDeclaredField(name)
            field.isAccessible = true
            field.get(target)
        } catch (_: Throwable) {
            null
        }
    }

    private fun executeWithRedirects(initialRequest: Request): okhttp3.Response {
        var currentRequest = initialRequest
        var redirects = 0
        while (true) {
            val response = httpClient.newCall(currentRequest).execute()
            val code = response.code
            val isRedirect = code == 301 || code == 302 || code == 303 || code == 307 || code == 308
            if (!isRedirect) {
                return response
            }
            val location = response.header("Location")
            response.close()
            if (location.isNullOrBlank()) {
                throw IllegalStateException("HTTP $code tanpa header Location saat redirect")
            }
            redirects++
            if (redirects > MAX_HTTP_REDIRECTS) {
                throw IllegalStateException("Terlalu banyak pengalihan URL (>$MAX_HTTP_REDIRECTS)")
            }
            val nextUrl = currentRequest.url.resolve(location)
                ?: throw IllegalStateException("URL redirect tidak valid: $location")
            currentRequest = Request.Builder()
                .url(nextUrl)
                .header("User-Agent", "DenzLiveStudio-Android")
                .header("Accept", "application/octet-stream, application/zip, */*")
                .build()
        }
    }

    private fun findOnnxModelFiles(): LocalModelFiles? {
        if (!modelDir.exists()) return null
        val allFiles = modelDir.walkTopDown().filter { it.isFile }.toList()
        val onnxFile = allFiles.firstOrNull {
            it.name.equals(EXPECTED_ONNX_FILE_NAME, ignoreCase = true) && it.length() > 1024L
        } ?: allFiles.firstOrNull {
            it.extension.equals("onnx", ignoreCase = true) && it.length() > 1024L
        } ?: return null

        val onnxParent = onnxFile.parentFile
        val tokensFile = allFiles.firstOrNull {
            it.parentFile == onnxParent && it.name.equals("tokens.txt", ignoreCase = true) && it.length() > 0L
        } ?: allFiles.firstOrNull {
            it.name.equals("tokens.txt", ignoreCase = true) && it.length() > 0L
        } ?: return null

        val espeakDirs = modelDir.walkTopDown()
            .filter { it.isDirectory && it.name.equals("espeak-ng-data", ignoreCase = true) }
            .filter { countFilesInDir(it) > 0 && hasPhontabOrPhonindex(it) }
            .toList()
        val dataDir = espeakDirs.firstOrNull { dir ->
            dir.parentFile == onnxParent &&
                REQUIRED_ESPEAK_FILES.all { req -> hasEspeakFile(dir, req) }
        } ?: espeakDirs.firstOrNull { dir ->
            REQUIRED_ESPEAK_FILES.all { req -> hasEspeakFile(dir, req) }
        } ?: espeakDirs.firstOrNull { dir ->
            CORE_ESPEAK_FILES.all { req -> hasEspeakFile(dir, req) }
        } ?: espeakDirs.firstOrNull { dir ->
            dir.parentFile == onnxParent
        } ?: espeakDirs.maxByOrNull { dir ->
            countFilesInDir(dir)
        } ?: return null

        val lexiconFile = allFiles.firstOrNull {
            it.parentFile == onnxParent && it.name.equals("lexicon.txt", ignoreCase = true) && it.length() > 0L
        } ?: allFiles.firstOrNull {
            it.name.equals("lexicon.txt", ignoreCase = true) && it.length() > 0L
        }

        return LocalModelFiles(
            modelFile = onnxFile.absoluteFile,
            tokensFile = tokensFile.absoluteFile,
            lexiconFile = lexiconFile?.absoluteFile,
            dataDir = dataDir.absoluteFile
        )
    }

    private fun countFilesInDir(dir: File?): Int {
        if (dir == null || !dir.exists() || !dir.isDirectory) return 0
        return dir.walkTopDown().filter { it.isFile }.count()
    }

    private fun hasEspeakFile(dir: File, fileName: String): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        val direct = File(dir, fileName)
        if (direct.isFile && direct.length() > 0L) return true
        return dir.walkTopDown().any {
            it.isFile && it.length() > 0L && it.name.equals(fileName, ignoreCase = true)
        }
    }

    private fun hasEspeakLangDir(dir: File?): Boolean {
        if (dir == null || !dir.exists() || !dir.isDirectory) return false
        return dir.walkTopDown().any { it.isDirectory && it.name.equals("lang", ignoreCase = true) }
    }

    private fun isEspeakDataComplete(dir: File?): Boolean {
        if (dir == null || !dir.exists() || !dir.isDirectory) return false
        return countFilesInDir(dir) > MIN_OFFICIAL_ESPEAK_FILES &&
            hasEspeakLangDir(dir) &&
            CORE_ESPEAK_FILES.all { req -> hasEspeakFile(dir, req) }
    }

    private fun downloadAndExtractOfficialEspeakData(
        targetEspeakDir: File,
        reportProgressToStatusDetail: Boolean
    ) {
        val tempArchive = File(appContext.cacheDir, "espeak_ng_data_official.tar.bz2.tmp")
        val stagingDir = File(appContext.cacheDir, "espeak_ng_data_extract_tmp")
        try {
            if (reportProgressToStatusDetail) {
                _status.update { prev ->
                    prev.copy(
                        statusDetail = "Mengunduh paket resmi espeak-ng-data (Sherpa-ONNX)…",
                        testStatusMessage = if (prev.isTestPlaying) {
                            "Mengunduh paket resmi espeak-ng-data…"
                        } else {
                            prev.testStatusMessage
                        }
                    )
                }
            }

            Log.i(TAG, "Mengunduh espeak-ng-data resmi dari $OFFICIAL_ESPEAK_DATA_URL")
            val request = Request.Builder()
                .url(OFFICIAL_ESPEAK_DATA_URL)
                .header("User-Agent", "DenzLiveStudio-Android")
                .header("Accept", "application/octet-stream, application/x-bzip2, */*")
                .build()

            executeWithRedirects(request).use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        "HTTP ${response.code}: gagal mengunduh espeak-ng-data resmi dari Sherpa-ONNX"
                    )
                }
                val body = response.body
                    ?: throw IllegalStateException("Respons server espeak-ng-data kosong")
                val contentLength = body.contentLength()
                BufferedInputStream(body.byteStream()).use { input ->
                    FileOutputStream(tempArchive).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var totalRead = 0L
                        var lastEmitMs = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            totalRead += read
                            val now = System.currentTimeMillis()
                            if (reportProgressToStatusDetail && now - lastEmitMs >= 180L) {
                                lastEmitMs = now
                                val progressText = if (contentLength > 0L) {
                                    "Mengunduh espeak-ng-data ${formatSizeMb(totalRead)} / ${formatSizeMb(contentLength)}…"
                                } else {
                                    "Mengunduh espeak-ng-data ${formatSizeMb(totalRead)}…"
                                }
                                _status.update { prev ->
                                    prev.copy(
                                        statusDetail = progressText,
                                        testStatusMessage = if (prev.isTestPlaying) progressText else prev.testStatusMessage
                                    )
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (!tempArchive.exists() || tempArchive.length() <= 1024L) {
                throw IllegalStateException("Arsip espeak-ng-data.tar.bz2 kosong atau terpotong")
            }

            if (reportProgressToStatusDetail) {
                _status.update { prev ->
                    prev.copy(
                        statusDetail = "Mengekstrak espeak-ng-data resmi (lang/, voices/, dll.)…",
                        testStatusMessage = if (prev.isTestPlaying) {
                            "Mengekstrak espeak-ng-data resmi…"
                        } else {
                            prev.testStatusMessage
                        }
                    )
                }
            }

            if (stagingDir.exists()) stagingDir.deleteRecursively()
            stagingDir.mkdirs()

            if (isZipMagic(tempArchive)) {
                unzipSafely(tempArchive, stagingDir)
            } else {
                extractTarBz2Safely(tempArchive, stagingDir)
            }

            val extractedEspeakRoot = stagingDir.walkTopDown()
                .filter { it.isDirectory && it.name.equals("espeak-ng-data", ignoreCase = true) }
                .firstOrNull { countFilesInDir(it) > MIN_OFFICIAL_ESPEAK_FILES }
                ?: stagingDir

            val extractedCount = countFilesInDir(extractedEspeakRoot)
            if (extractedCount <= MIN_OFFICIAL_ESPEAK_FILES || !hasEspeakLangDir(extractedEspeakRoot)) {
                throw IllegalStateException(
                    "Isi arsip espeak-ng-data resmi tidak lengkap ($extractedCount file)"
                )
            }

            // Perbarui HANYA isi folder espeak-ng-data; jangan hapus .onnx dan tokens.txt
            if (targetEspeakDir.exists()) {
                clearDirectoryContents(targetEspeakDir)
            } else {
                targetEspeakDir.mkdirs()
            }
            extractedEspeakRoot.walkTopDown().forEach { src ->
                if (src == extractedEspeakRoot) return@forEach
                val relPath = src.relativeTo(extractedEspeakRoot).path
                val dst = File(targetEspeakDir, relPath)
                if (src.isDirectory) {
                    dst.mkdirs()
                } else {
                    ensureParentDirectory(dst)
                    src.inputStream().use { input ->
                        FileOutputStream(dst).use { output ->
                            input.copyTo(output, bufferSize = 16 * 1024)
                            output.flush()
                        }
                    }
                }
            }

            val finalCount = countFilesInDir(targetEspeakDir)
            Log.i(
                TAG,
                "espeak-ng-data resmi terpasang di ${targetEspeakDir.absolutePath} ($finalCount file)"
            )
            if (reportProgressToStatusDetail) {
                _status.update { prev ->
                    prev.copy(
                        statusDetail = "espeak-ng-data resmi terpasang ($finalCount file) • Menyiapkan Sherpa-ONNX…",
                        testStatusMessage = if (prev.isTestPlaying) {
                            "espeak-ng-data terpasang ($finalCount file) • Menyiapkan Sherpa-ONNX…"
                        } else {
                            prev.testStatusMessage
                        }
                    )
                }
            }
        } finally {
            runCatching { tempArchive.delete() }
            runCatching { stagingDir.deleteRecursively() }
        }
    }

    private fun extractTarBz2Safely(tarBz2File: File, targetDir: File) {
        if (!targetDir.exists()) targetDir.mkdirs()
        val canonicalTarget = targetDir.canonicalFile
        val canonicalTargetPrefix = if (canonicalTarget.path.endsWith(File.separator)) {
            canonicalTarget.path
        } else {
            canonicalTarget.path + File.separator
        }
        val buffer = ByteArray(16 * 1024)
        BufferedInputStream(tarBz2File.inputStream()).use { bufferedIn ->
            BZip2CompressorInputStream(bufferedIn, true).use { bzIn ->
                TarArchiveInputStream(bzIn).use { tarIn ->
                    while (true) {
                        val entry = tarIn.nextEntry ?: break
                        val normalized = normalizeZipEntryName(entry.name)
                        if (normalized.isBlank() ||
                            normalized == "." ||
                            normalized == "__MACOSX" ||
                            normalized.startsWith("__MACOSX/")
                        ) {
                            continue
                        }
                        if (entry.isSymbolicLink || entry.isLink) {
                            continue
                        }
                        val isDir = entry.isDirectory || normalized.endsWith("/")
                        val cleanRelative = normalized.trimEnd('/')
                        if (cleanRelative.isBlank()) continue

                        val outFile = resolveSafeZipTarget(
                            canonicalTarget = canonicalTarget,
                            canonicalTargetPrefix = canonicalTargetPrefix,
                            relativePath = cleanRelative,
                            rawEntryName = entry.name
                        )
                        if (isDir) {
                            if (outFile.exists() && outFile.isFile) {
                                outFile.delete()
                            }
                            outFile.mkdirs()
                        } else {
                            ensureParentDirectory(outFile)
                            if (outFile.exists() && outFile.isDirectory) {
                                outFile.deleteRecursively()
                            }
                            FileOutputStream(outFile).use { fos ->
                                while (true) {
                                    val count = tarIn.read(buffer)
                                    if (count < 0) break
                                    fos.write(buffer, 0, count)
                                }
                                fos.flush()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun hasPhontabOrPhonindex(dir: File): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        return dir.walkTopDown().any {
            it.isFile &&
                it.length() > 0L &&
                (it.name.equals("phontab", ignoreCase = true) ||
                    it.name.equals("phonindex", ignoreCase = true))
        }
    }

    private fun querySherpaIntMethod(instance: Any?, vararg methodNames: String): Int? {
        if (instance == null) return null
        for (name in methodNames) {
            try {
                val method = instance.javaClass.methods.firstOrNull {
                    it.name == name && it.parameterCount == 0
                }
                if (method != null) {
                    val result = method.invoke(instance)
                    if (result is Int) return result
                    if (result is Number) return result.toInt()
                }
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun countLinesInFile(file: File?): Int {
        if (file == null || !file.isFile) return 0
        return try {
            file.bufferedReader().useLines { lines -> lines.count() }
        } catch (_: Throwable) {
            0
        }
    }

    private fun readFirstLinesPreview(file: File?, maxLines: Int = 5): String {
        if (file == null || !file.isFile) return "tidak ada"
        return try {
            val lines = file.bufferedReader(Charsets.UTF_8).useLines { seq ->
                seq.take(maxLines).map { line ->
                    line.replace('\t', ' ').replace('\r', ' ').take(48)
                }.toList()
            }
            if (lines.isEmpty()) "kosong" else lines.joinToString(" | ")
        } catch (t: Throwable) {
            "gagal baca (${t.javaClass.simpleName})"
        }
    }

    private fun listModelDirSummary(): String {
        if (!modelDir.exists() || !modelDir.isDirectory) return "tidak ada"
        val children = modelDir.listFiles()?.sortedBy { it.name.lowercase(Locale.ROOT) } ?: return "gagal list"
        if (children.isEmpty()) return "kosong"
        return children.joinToString(", ") { f ->
            if (f.isDirectory) {
                "${f.name}/ (${countFilesInDir(f)} file)"
            } else {
                "${f.name} (${formatSizeMb(f.length())})"
            }
        }
    }

    private fun inspectOnnxMetadataPreview(onnxFile: File?): String {
        if (onnxFile == null || !onnxFile.isFile || onnxFile.length() <= 0L) return "tidak ada"
        return try {
            val fileLen = onnxFile.length()
            val tailSize = minOf(fileLen, 256L * 1024L).toInt()
            val bytes = ByteArray(tailSize)
            java.io.RandomAccessFile(onnxFile, "r").use { raf ->
                raf.seek(fileLen - tailSize)
                raf.readFully(bytes)
            }
            val raw = String(bytes, Charsets.ISO_8859_1)
            val keys = listOf(
                "model_type",
                "comment",
                "voice",
                "espeak_voice",
                "has_espeak",
                "sample_rate",
                "n_speakers",
                "language",
                "lang"
            )
            val found = mutableListOf<String>()
            for (k in keys) {
                val idx = raw.lastIndexOf(k)
                if (idx >= 0) {
                    val snippet = raw.substring(idx, minOf(raw.length, idx + 48))
                        .map { ch -> if (ch in ' '..'~') ch else ' ' }
                        .joinToString("")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    found.add(snippet.take(40))
                }
            }
            if (found.isEmpty()) {
                "tidak ditemukan metadata espeak_voice/model_type di tail 256KB (mungkin Piper mentah tanpa metadata Sherpa-ONNX)"
            } else {
                found.joinToString(" | ")
            }
        } catch (t: Throwable) {
            "gagal cek (${t.javaClass.simpleName})"
        }
    }

    private fun captureRelevantNativeLogcat(): String {
        return try {
            val proc = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-v", "brief", "-t", "150"))
            val matched = mutableListOf<String>()
            proc.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    val lower = line.lowercase(Locale.ROOT)
                    if (lower.contains("sherpa") ||
                        lower.contains("espeak") ||
                        lower.contains("onnx") ||
                        lower.contains("vits") ||
                        lower.contains("piper") ||
                        lower.contains("lexicon") ||
                        lower.contains("phonem") ||
                        lower.contains("offlinetts")
                    ) {
                        val cleaned = line.replace('\r', ' ').replace('\n', ' ').trim().take(120)
                        if (cleaned.isNotEmpty() && !lower.contains("buildemptysamplesdiagnostic")) {
                            matched.add(cleaned)
                        }
                    }
                }
            }
            runCatching { proc.destroy() }
            if (matched.isEmpty()) {
                "kosong (tidak ada baris logcat sherpa/espeak)"
            } else {
                matched.takeLast(6).joinToString(" || ")
            }
        } catch (t: Throwable) {
            "gagal baca logcat (${t.javaClass.simpleName})"
        }
    }

    private fun detectSherpaVersion(offlineTtsClass: Class<*>?): String {
        val candidateClasses = listOfNotNull(
            runCatching { Class.forName("com.k2fsa.sherpa.onnx.VersionKt") }.getOrNull(),
            runCatching { Class.forName("com.k2fsa.sherpa.onnx.SherpaOnnx") }.getOrNull(),
            offlineTtsClass
        )
        for (cls in candidateClasses) {
            val methodValue = listOf("getVersion", "version").firstNotNullOfOrNull { name ->
                runCatching {
                    val m = cls.getMethod(name)
                    if (java.lang.reflect.Modifier.isStatic(m.modifiers) && m.parameterCount == 0) {
                        m.invoke(null)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    } else null
                }.getOrNull()
            }
            if (!methodValue.isNullOrBlank()) return methodValue

            val fieldValue = listOf("version", "VERSION", "VERSION_NAME").firstNotNullOfOrNull { name ->
                runCatching {
                    val f = cls.getField(name)
                    if (java.lang.reflect.Modifier.isStatic(f.modifiers)) {
                        f.get(null)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    } else null
                }.getOrNull()
            }
            if (!fieldValue.isNullOrBlank()) return fieldValue

            val pkgVer = runCatching {
                cls.getPackage()?.implementationVersion?.trim()?.takeIf { it.isNotEmpty() }
            }.getOrNull()
            if (!pkgVer.isNullOrBlank()) return pkgVer
        }
        return "tidak diketahui (AAR tanpa metadata versi)"
    }

    private fun buildEmptySamplesDiagnostic(
        sampleRate: Int?,
        ttsInstance: Any? = synchronized(lock) { sherpaOfflineTts },
        originalError: Throwable? = null,
        attemptedText: String? = null,
        selectedMethod: java.lang.reflect.Method? = synchronized(lock) { sherpaGenerateWithConfigMethod ?: sherpaGenerateMethod },
        haloComparisonResult: String? = null,
        attemptSummary: String? = null
    ): String {
        val resolved = synchronized(lock) { activeSherpaModelFiles } ?: findOnnxModelFiles()
        val modelFile = resolved?.modelFile
        val tokensFile = resolved?.tokensFile
        val dataDirFile = resolved?.dataDir

        val sherpaVersion = detectSherpaVersion(ttsInstance?.javaClass)

        val modelDesc = if (modelFile != null && modelFile.isFile && modelFile.length() > 0L) {
            "ditemukan (${cleanAbsolutePath(modelFile)}, ${formatSizeMb(modelFile.length())})"
        } else {
            "TIDAK ditemukan (${modelFile?.absolutePath ?: "null"})"
        }
        val tokensPreview = readFirstLinesPreview(tokensFile, maxLines = 5)
        val tokensDesc = if (tokensFile != null && tokensFile.isFile && tokensFile.length() > 0L) {
            "ditemukan (${cleanAbsolutePath(tokensFile)}, ${countLinesInFile(tokensFile)} baris, head=[$tokensPreview])"
        } else {
            "TIDAK ditemukan (${tokensFile?.absolutePath ?: "null"})"
        }
        val dataDirDesc = if (dataDirFile != null && dataDirFile.isDirectory) {
            val fileCount = countFilesInDir(dataDirFile)
            val isReadable = dataDirFile.canRead() && !dataDirFile.list().isNullOrEmpty()
            val langDir = dataDirFile.walkTopDown().firstOrNull {
                it.isDirectory && it.name.equals("lang", ignoreCase = true)
            }
            val langFiles = countFilesInDir(langDir)
            val hasIdDictExact = File(dataDirFile, "id_dict").let { it.isFile && it.length() > 0L }
            val hasLangPozIdExact = File(File(File(dataDirFile, "lang"), "poz"), "id").let { it.isFile && it.length() > 0L }
            val checks = "readable=${if (isReadable) "ya" else "TIDAK"}, " +
                "phontab=${if (hasEspeakFile(dataDirFile, "phontab")) "ada" else "tidak"}, " +
                "phonindex=${if (hasEspeakFile(dataDirFile, "phonindex")) "ada" else "tidak"}, " +
                "phondata=${if (hasEspeakFile(dataDirFile, "phondata")) "ada" else "tidak"}, " +
                "intonations=${if (hasEspeakFile(dataDirFile, "intonations")) "ada" else "tidak"}, " +
                "id_dict=${if (hasIdDictExact) "ada" else "tidak"}, " +
                "lang/poz/id=${if (hasLangPozIdExact) "ada" else "tidak"}, " +
                "lang=${if (langDir != null) "ada ($langFiles file)" else "tidak"}"
            "ditemukan (${cleanAbsolutePath(dataDirFile)}, $fileCount file, $checks)"
        } else {
            "TIDAK ditemukan (${dataDirFile?.absolutePath ?: "null"}, 0 file)"
        }

        val nativeLog = captureRelevantNativeLogcat()
        val ttsSr = querySherpaIntMethod(ttsInstance, "sampleRate", "getSampleRate")
        val ttsSpeakers = querySherpaIntMethod(ttsInstance, "numSpeakers", "getNumSpeakers")
        val availableGenOverloads = ttsInstance?.javaClass?.methods
            ?.filter { it.name.startsWith("generate") && !it.name.contains("$") }
            ?.sortedBy { it.name }
            ?.joinToString("; ") { formatMethodSignature(it) }
            ?: "N/A"
        val errText = originalError?.let { err ->
            val root = unwrapThrowable(err)
            "${root.javaClass.simpleName}: ${root.message ?: "tanpa pesan"}"
        } ?: "tidak ada"

        val parts = mutableListOf(
            "Sampel audio kosong (0 samples)",
            "sherpaVersion=$sherpaVersion",
            if (attemptedText != null) "text=\"$attemptedText\"" else "text=N/A",
            "method=${selectedMethod?.let { formatMethodSignature(it) } ?: "N/A"}",
            if (!attemptSummary.isNullOrBlank()) "attempts=[$attemptSummary]" else "attempts=N/A",
            "genConfigFields=[$sherpaGenConfigFieldsSummary]",
            "overloads=[$availableGenOverloads]",
            "lexicon=\"\""
        )
        if (nativeLog.contains("no frontend available", ignoreCase = true)) {
            parts.add(
                "hint=AAR sherpa-onnx terpasang TIDAK memiliki frontend espeak-ng (kemungkinan versi v2.x+). " +
                    "Build ulang APK lewat GitHub Actions terbaru (terkunci ke v1.x dengan espeak-ng)."
            )
        }
        if (haloComparisonResult != null) {
            parts.add("haloTest=$haloComparisonResult")
        }
        parts.add("modelDir=[${listModelDirSummary()}]")
        parts.add("onnxMeta=[${inspectOnnxMetadataPreview(modelFile)}]")
        parts.add("nativeLog=[$nativeLog]")
        parts.add("modelPath=$modelDesc")
        parts.add("tokensPath=$tokensDesc")
        parts.add("dataDir=$dataDirDesc")
        parts.add("audioSampleRate=${sampleRate ?: "null"}")
        parts.add("tts.sampleRate=${ttsSr ?: "N/A"}")
        parts.add("tts.numSpeakers=${ttsSpeakers ?: "N/A"}")
        parts.add("exception=$errText")
        return parts.joinToString(" • ")
    }

    private fun describeMissingModelFiles(): String {
        if (!modelDir.exists()) {
            return "Folder model belum ada (${modelDir.absolutePath})"
        }
        val allFiles = modelDir.walkTopDown().filter { it.isFile }.toList()
        val hasOnnx = allFiles.any { it.extension.equals("onnx", ignoreCase = true) && it.length() > 1024L }
        if (!hasOnnx) return "File .onnx tidak ditemukan di ${modelDir.absolutePath}"
        val hasTokens = allFiles.any { it.name.equals("tokens.txt", ignoreCase = true) && it.length() > 0L }
        if (!hasTokens) return "File tokens.txt tidak ditemukan di ${modelDir.absolutePath}"
        val espeakDirs = modelDir.walkTopDown()
            .filter { it.isDirectory && it.name.equals("espeak-ng-data", ignoreCase = true) }
            .toList()
        if (espeakDirs.isEmpty()) {
            return "Folder espeak-ng-data tidak ditemukan di ${modelDir.absolutePath}"
        }
        val hasValidEspeak = espeakDirs.any { dir ->
            countFilesInDir(dir) > 0 && hasPhontabOrPhonindex(dir)
        }
        if (!hasValidEspeak) {
            return "Isi folder espeak-ng-data tidak lengkap (phontab/phonindex tidak ditemukan)"
        }
        return "File model TTS tidak lengkap di ${modelDir.absolutePath}"
    }

    private fun isZipMagic(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return try {
            file.inputStream().use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                read == 4 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun normalizeZipEntryName(rawEntryName: String): String {
        var normalized = rawEntryName.replace('\\', '/')
        while (normalized.startsWith("./") || normalized.startsWith("/")) {
            normalized = if (normalized.startsWith("./")) {
                normalized.removePrefix("./")
            } else {
                normalized.removePrefix("/")
            }
        }
        return normalized
    }

    private fun detectCommonRootPrefixFromNames(entries: List<Pair<String, Boolean>>): String? {
        val topSegments = mutableSetOf<String>()
        var hasRootLevelFile = false
        for ((rawName, isDir) in entries) {
            val normalized = normalizeZipEntryName(rawName)
            if (normalized.isBlank() ||
                normalized == "." ||
                normalized == "__MACOSX" ||
                normalized.startsWith("__MACOSX/")
            ) {
                continue
            }
            val slashIdx = normalized.indexOf('/')
            if (slashIdx > 0) {
                topSegments.add(normalized.substring(0, slashIdx))
            } else if (!isDir) {
                hasRootLevelFile = true
            }
        }
        if (hasRootLevelFile || topSegments.size != 1) return null
        val singleRoot = topSegments.first()
        // Jangan kupas jika folder tunggal di root zip adalah espeak-ng-data itu sendiri
        return if (singleRoot.equals("espeak-ng-data", ignoreCase = true)) {
            null
        } else {
            "$singleRoot/"
        }
    }

    private fun resolveSafeZipTarget(
        canonicalTarget: File,
        canonicalTargetPrefix: String,
        relativePath: String,
        rawEntryName: String
    ): File {
        val segments = relativePath.split('/').filter { it.isNotEmpty() }
        if (segments.any { it == ".." }) {
            throw SecurityException("Entri zip tidak valid (path traversal): $rawEntryName")
        }
        val outFile = File(canonicalTarget, relativePath).canonicalFile
        if (outFile.path != canonicalTarget.path && !outFile.path.startsWith(canonicalTargetPrefix)) {
            throw SecurityException("Entri zip tidak valid: $rawEntryName")
        }
        return outFile
    }

    private fun ensureParentDirectory(outFile: File) {
        val parent = outFile.parentFile ?: return
        if (parent.isFile) {
            parent.delete()
        }
        if (!parent.exists()) {
            parent.mkdirs()
        }
        if (!parent.isDirectory) {
            throw java.io.IOException("Gagal membuat direktori induk: ${parent.absolutePath}")
        }
    }

    private fun unzipSafely(zipFile: File, targetDir: File) {
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }
        val canonicalTarget = targetDir.canonicalFile
        val canonicalTargetPrefix = if (canonicalTarget.path.endsWith(File.separator)) {
            canonicalTarget.path
        } else {
            canonicalTarget.path + File.separator
        }

        val usedZipFile = try {
            ZipFile(zipFile).use { zip ->
                val allEntries = zip.entries().toList()
                val prefixToStrip = detectCommonRootPrefixFromNames(
                    allEntries.map { it.name to it.isDirectory }
                )
                val buffer = ByteArray(16 * 1024)
                for (entry in allEntries) {
                    extractZipEntry(
                        rawEntryName = entry.name,
                        isDirectoryEntry = entry.isDirectory,
                        prefixToStrip = prefixToStrip,
                        canonicalTarget = canonicalTarget,
                        canonicalTargetPrefix = canonicalTargetPrefix,
                        buffer = buffer,
                        copyStream = { fos ->
                            zip.getInputStream(entry).use { entryIn ->
                                while (true) {
                                    val count = entryIn.read(buffer)
                                    if (count < 0) break
                                    fos.write(buffer, 0, count)
                                }
                            }
                        }
                    )
                }
            }
            true
        } catch (t: Throwable) {
            if (t is SecurityException) throw t
            Log.w(TAG, "ZipFile gagal membuka arsip, mencoba fallback ZipInputStream", t)
            false
        }

        if (!usedZipFile) {
            val scanEntries = mutableListOf<Pair<String, Boolean>>()
            ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    scanEntries.add(entry.name to entry.isDirectory)
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            val prefixToStrip = detectCommonRootPrefixFromNames(scanEntries)
            ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
                var entry = zis.nextEntry
                val buffer = ByteArray(16 * 1024)
                while (entry != null) {
                    extractZipEntry(
                        rawEntryName = entry.name,
                        isDirectoryEntry = entry.isDirectory,
                        prefixToStrip = prefixToStrip,
                        canonicalTarget = canonicalTarget,
                        canonicalTargetPrefix = canonicalTargetPrefix,
                        buffer = buffer,
                        copyStream = { fos ->
                            while (true) {
                                val count = zis.read(buffer)
                                if (count < 0) break
                                fos.write(buffer, 0, count)
                            }
                        }
                    )
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
    }

    private inline fun extractZipEntry(
        rawEntryName: String,
        isDirectoryEntry: Boolean,
        prefixToStrip: String?,
        canonicalTarget: File,
        canonicalTargetPrefix: String,
        buffer: ByteArray,
        copyStream: (FileOutputStream) -> Unit
    ) {
        val normalized = normalizeZipEntryName(rawEntryName)
        val stripped = if (prefixToStrip != null && normalized.startsWith(prefixToStrip)) {
            normalized.removePrefix(prefixToStrip)
        } else {
            normalized
        }.trimStart('/')

        if (stripped.isBlank() ||
            stripped == "." ||
            stripped == "__MACOSX" ||
            stripped.startsWith("__MACOSX/")
        ) {
            return
        }

        val isDir = isDirectoryEntry || stripped.endsWith("/")
        val cleanRelative = stripped.trimEnd('/')
        if (cleanRelative.isBlank()) return

        val outFile = resolveSafeZipTarget(
            canonicalTarget = canonicalTarget,
            canonicalTargetPrefix = canonicalTargetPrefix,
            relativePath = cleanRelative,
            rawEntryName = rawEntryName
        )

        if (isDir) {
            if (outFile.exists() && outFile.isFile) {
                outFile.delete()
            }
            outFile.mkdirs()
        } else {
            ensureParentDirectory(outFile)
            if (outFile.exists() && outFile.isDirectory) {
                outFile.deleteRecursively()
            }
            FileOutputStream(outFile).use { fos ->
                copyStream(fos)
                fos.flush()
            }
        }
    }

    private fun clearDirectoryContents(dir: File) {
        if (!dir.exists()) return
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                child.deleteRecursively()
            } else {
                child.delete()
            }
        }
    }

    private fun calculateDirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun formatSizeMb(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }

    private sealed class SherpaPlayResult {
        data class Success(val sampleRate: Int) : SherpaPlayResult()
        data class Failure(val reason: String) : SherpaPlayResult()
    }

    private data class PendingSpeech(
        val text: String,
        val isCommentator: Boolean,
        val isTestUtterance: Boolean = false,
        val onComplete: (() -> Unit)?
    )

    private data class LocalModelFiles(
        val modelFile: File,
        val tokensFile: File?,
        val lexiconFile: File?,
        val dataDir: File?
    )

    companion object {
        private const val TAG = "NeuralTtsEngine"
        private const val PREFS_NAME = "denz_neural_tts_prefs"
        private const val KEY_NEURAL_ENABLED = "neural_tts_enabled"
        private const val KEY_TTS_VOLUME = "neural_tts_volume"
        const val DEFAULT_TTS_VOLUME = 0.80f
        const val DEFAULT_TEST_PHRASE = "Halo, ini adalah tes suara AI neural offline di Denz Live Studio."
        const val DEFAULT_EMPTY_FALLBACK_TEXT = "Halo penonton, selamat datang di balap lari live."
        const val TEST_STATUS_NEURAL_ACTIVE = "Memutar via: NEURAL OFFLINE (Sherpa-ONNX)"
        const val MODEL_DIR_NAME = "tts_model"
        const val EXPECTED_ONNX_FILE_NAME = "id_ID-news_tts-medium.onnx"
        const val EXPECTED_ONNX_JSON_NAME = "id_ID-news_tts-medium.onnx.json"
        private const val MIN_OFFICIAL_ESPEAK_FILES = 50
        private val CORE_ESPEAK_FILES = listOf(
            "intonations",
            "phondata",
            "phonindex",
            "phontab"
        )
        private val REQUIRED_ESPEAK_FILES = listOf(
            "id_dict",
            "intonations",
            "phondata",
            "phonindex",
            "phontab"
        )
        private const val MAX_HTTP_REDIRECTS = 8

        const val DEFAULT_MODEL_DOWNLOAD_URL =
            "https://github.com/creatordevisi-create/denz-live-studio/releases/download/tts-model-v1/id_ID-news_tts-medium.zip"
        const val OFFICIAL_ESPEAK_DATA_URL =
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/espeak-ng-data.tar.bz2"

        private const val SHERPA_OFFLINE_TTS_CLASS = "com.k2fsa.sherpa.onnx.OfflineTts"
        private const val SHERPA_TTS_CONFIG_CLASS = "com.k2fsa.sherpa.onnx.OfflineTtsConfig"
        private const val SHERPA_MODEL_CONFIG_CLASS = "com.k2fsa.sherpa.onnx.OfflineTtsModelConfig"
        private const val SHERPA_VITS_CONFIG_CLASS = "com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig"

        private val ID_LOCALE: Locale = Locale.forLanguageTag("id-ID")
        private const val COMMENTATOR_SPEECH_RATE = 1.08f
        private const val COMMENTATOR_PITCH = 1.06f
        private const val GREETING_SPEECH_RATE = 1.02f
        private const val GREETING_PITCH = 1.0f
        private const val MAX_PENDING_ITEMS = 24
    }
}
