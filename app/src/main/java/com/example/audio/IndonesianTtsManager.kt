package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.UUID

class IndonesianTtsManager(context: Context) {

    private var tts: TextToSpeech? = null
    private var isReady = false
    private var lastSpokenAtMs = 0L

    private val greetingTemplates = listOf(
        "Selamat datang, %s! Senang kamu mampir di live!",
        "Halo %s, selamat datang! Jangan lupa tap-tap layar ya!",
        "Hai %s, welcome! Selamat menikmati siaran hari ini!",
        "Selamat bergabung, %s! Apa kabar nih?",
        "Mantap, %s baru saja masuk! Selamat datang di live!"
    )

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val idLocale = Locale.forLanguageTag("id-ID")
                val result = tts?.setLanguage(idLocale)
                isReady = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
                if (!isReady) {
                    tts?.language = Locale.getDefault()
                    isReady = true
                }
                tts?.setSpeechRate(1.02f)
            }
        }
    }

    fun speakGreetingIfAllowed(username: String): Boolean {
        if (!isReady) return false
        val now = System.currentTimeMillis()
        if (now - lastSpokenAtMs < COOLDOWN_MS) {
            return false
        }
        lastSpokenAtMs = now
        val cleanName = username.trim().ifBlank { "Teman" }
        val sentence = String.format(greetingTemplates.random(), cleanName)
        tts?.speak(sentence, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        return true
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        isReady = false
    }

    companion object {
        const val COOLDOWN_MS = 4000L
    }
}
