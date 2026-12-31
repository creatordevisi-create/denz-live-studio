package com.example.apkgames

import android.content.Context
import org.json.JSONObject

class ApkGamePreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadFavorites(): Set<String> =
        prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet().orEmpty()

    fun saveFavorites(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_FAVORITES, packages.toSet()).apply()
    }

    fun loadHidden(): Set<String> =
        prefs.getStringSet(KEY_HIDDEN, emptySet())?.toSet().orEmpty()

    fun saveHidden(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_HIDDEN, packages.toSet()).apply()
    }

    /**
     * Map of packageName -> optional display label added manually by user.
     */
    fun loadManualPackages(): Map<String, String> {
        val raw = prefs.getString(KEY_MANUAL_MAP, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val result = LinkedHashMap<String, String>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val label = json.optString(key, "").trim()
                if (key.isNotBlank()) {
                    result[key] = label
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun saveManualPackages(map: Map<String, String>) {
        val json = JSONObject()
        map.forEach { (pkg, label) ->
            val cleanPkg = pkg.trim()
            if (cleanPkg.isNotBlank()) {
                json.put(cleanPkg, label.trim())
            }
        }
        prefs.edit().putString(KEY_MANUAL_MAP, json.toString()).apply()
    }

    fun getShowNonGames(): Boolean = prefs.getBoolean(KEY_SHOW_NON_GAMES, false)

    fun setShowNonGames(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_NON_GAMES, show).apply()
    }

    fun isKeepForegroundTtsEnabled(): Boolean = prefs.getBoolean(KEY_KEEP_FG_TTS, true)

    fun setKeepForegroundTtsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_FG_TTS, enabled).apply()
    }

    fun isShowShareScreenHintEnabled(): Boolean = prefs.getBoolean(KEY_SHOW_SHARE_HINT, true)

    fun setShowShareScreenHintEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_SHARE_HINT, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "denz_apk_games_prefs"
        private const val KEY_FAVORITES = "favorite_packages"
        private const val KEY_HIDDEN = "hidden_packages"
        private const val KEY_MANUAL_MAP = "manual_packages_json"
        private const val KEY_SHOW_NON_GAMES = "show_non_games"
        private const val KEY_KEEP_FG_TTS = "keep_foreground_tts"
        private const val KEY_SHOW_SHARE_HINT = "show_share_screen_hint"
    }
}
