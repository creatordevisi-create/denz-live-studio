package com.example.webgame

import android.content.Context
import com.example.model.SavedWebGame
import com.example.model.WebGameOrientation
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight local SharedPreferences store for bookmarked Web Live Game URLs
 * and creator audio/orientation preferences. Does not store stream keys or secrets.
 */
class WebGamePreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSavedGames(): List<SavedWebGame> {
        val raw = prefs.getString(KEY_SAVED_GAMES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val url = obj.optString("url", "")
                    if (!WebGameBridge.isSafeNavigationUrl(url)) continue
                    add(
                        SavedWebGame(
                            id = obj.optString("id").ifBlank { "web_$i" },
                            title = obj.optString("title").ifBlank { WebGameBridge.extractTitleFromUrl(url) },
                            url = url,
                            isLandscape = obj.optBoolean("isLandscape", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveGames(games: List<SavedWebGame>) {
        val array = JSONArray()
        games.take(MAX_SAVED_GAMES).forEach { game ->
            array.put(
                JSONObject().apply {
                    put("id", game.id)
                    put("title", game.title)
                    put("url", game.url)
                    put("isLandscape", game.isLandscape)
                }
            )
        }
        prefs.edit().putString(KEY_SAVED_GAMES, array.toString()).apply()
    }

    fun getLastUrl(): String? {
        val url = prefs.getString(KEY_LAST_URL, null)
        return if (WebGameBridge.isSafeNavigationUrl(url)) url else null
    }

    fun setLastUrl(url: String?) {
        prefs.edit().putString(KEY_LAST_URL, url).apply()
    }

    fun getOrientation(): WebGameOrientation {
        val raw = prefs.getString(KEY_ORIENTATION, WebGameOrientation.PORTRAIT.name)
        return runCatching { WebGameOrientation.valueOf(raw ?: WebGameOrientation.PORTRAIT.name) }
            .getOrDefault(WebGameOrientation.PORTRAIT)
    }

    fun setOrientation(orientation: WebGameOrientation) {
        prefs.edit().putString(KEY_ORIENTATION, orientation.name).apply()
    }

    fun getUseDesktopUserAgent(): Boolean = prefs.getBoolean(KEY_DESKTOP_UA, false)

    fun setUseDesktopUserAgent(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DESKTOP_UA, enabled).apply()
    }

    fun isTtsGreetingEnabled(): Boolean = prefs.getBoolean(KEY_TTS_GREETING, true)

    fun setTtsGreetingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TTS_GREETING, enabled).apply()
    }

    fun isTtsGiftEnabled(): Boolean = prefs.getBoolean(KEY_TTS_GIFT, true)

    fun setTtsGiftEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TTS_GIFT, enabled).apply()
    }

    fun isTtsChatReplyEnabled(): Boolean = prefs.getBoolean(KEY_TTS_CHAT_REPLY, true)

    fun setTtsChatReplyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TTS_CHAT_REPLY, enabled).apply()
    }

    fun isTtsReadCommentEnabled(): Boolean = prefs.getBoolean(KEY_TTS_READ_COMMENT, true)

    fun setTtsReadCommentEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TTS_READ_COMMENT, enabled).apply()
    }

    fun isTtsCtaEnabled(): Boolean = prefs.getBoolean(KEY_TTS_CTA, true)

    fun setTtsCtaEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TTS_CTA, enabled).apply()
    }

    fun loadModuleUrlOverrides(): Map<String, String> {
        val raw = prefs.getString(KEY_MODULE_URLS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { key ->
                    val url = obj.optString(key, "").trim()
                    if (WebGameBridge.isSafeNavigationUrl(url)) {
                        put(key, url)
                    }
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun setModuleUrl(moduleId: String, url: String?) {
        val next = loadModuleUrlOverrides().toMutableMap()
        val cleanUrl = url?.trim().orEmpty()
        if (cleanUrl.isBlank()) {
            next.remove(moduleId)
        } else if (WebGameBridge.isSafeNavigationUrl(cleanUrl)) {
            next[moduleId] = cleanUrl
        } else {
            return
        }
        val obj = JSONObject()
        next.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_MODULE_URLS, obj.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "denz_web_game_prefs"
        private const val KEY_SAVED_GAMES = "saved_games_json"
        private const val KEY_MODULE_URLS = "module_urls_json"
        private const val KEY_LAST_URL = "last_url"
        private const val KEY_ORIENTATION = "orientation"
        private const val KEY_DESKTOP_UA = "desktop_ua"
        private const val KEY_TTS_GREETING = "tts_greeting"
        private const val KEY_TTS_GIFT = "tts_gift"
        private const val KEY_TTS_CHAT_REPLY = "tts_chat_reply"
        private const val KEY_TTS_READ_COMMENT = "tts_read_comment"
        private const val KEY_TTS_CTA = "tts_cta"
        private const val MAX_SAVED_GAMES = 15
    }
}
