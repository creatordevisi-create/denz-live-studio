package com.example.webgame

import com.example.model.WebGameOrientation
import org.json.JSONObject

/**
 * Metadata for a modular Web Live Game hosted inside the isolated WebView container.
 * Each game is identified by a stable [id] so WebSocket events, TTS context, and
 * cleanup/switching stay decoupled from any specific game implementation.
 */
data class WebGameModule(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val defaultOrientation: WebGameOrientation = WebGameOrientation.PORTRAIT,
    val isBuiltInLocal: Boolean = false,
    val isCustom: Boolean = false,
    val configuredUrl: String? = null
) {
    val isReadyToLaunch: Boolean
        get() = isBuiltInLocal || !configuredUrl.isNullOrBlank()
}

/**
 * Serializable snapshot of the currently active web game sent inside every
 * `game:switch`, `live:event`, and `status` bridge payload.
 */
data class ActiveGameSnapshot(
    val id: String,
    val name: String,
    val category: String,
    val url: String,
    val isCustom: Boolean,
    val orientation: WebGameOrientation
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("category", category)
        put("url", url)
        put("isCustom", isCustom)
        put("orientation", orientation.name.lowercase())
    }
}

/**
 * Central catalog of web game modules available in the Multi-Game Web Hub.
 * Built-in catalog entries do not embed hardcoded external URLs; creators bind their
 * own live game URL (or Railway/hosted endpoint) once and it persists in preferences.
 */
object WebGameRegistry {

    const val ID_PJL_SIMULATOR = "pjl_simulator"
    const val ID_RUNNING_RACE = "running_race"
    const val ID_TUG_OF_WAR = "tug_of_war"
    const val ID_BRIDGE_TESTER = "bridge_tester"

    private val baseTemplates = listOf(
        WebGameModule(
            id = ID_PJL_SIMULATOR,
            name = "PJL Simulator",
            category = "Simulasi Interaktif",
            description = "Simulator palang pintu perlintasan kereta web yang terhubung ke event TikTok Live.",
            defaultOrientation = WebGameOrientation.LANDSCAPE
        ),
        WebGameModule(
            id = ID_RUNNING_RACE,
            name = "Running Race",
            category = "Balapan Web",
            description = "Modul balapan lari berbasis web dengan dorongan like, chat, dan gift/GIF penonton.",
            defaultOrientation = WebGameOrientation.LANDSCAPE
        ),
        WebGameModule(
            id = ID_TUG_OF_WAR,
            name = "Tug-of-War",
            category = "Tim vs Tim",
            description = "Adu tarik tambang interaktif antar penonton berbasis WebView terisolasi.",
            defaultOrientation = WebGameOrientation.PORTRAIT
        ),
        WebGameModule(
            id = ID_BRIDGE_TESTER,
            name = "Bridge Tester",
            category = "Diagnostik Lokal",
            description = "Halaman uji lokal untuk memverifikasi event live:event, game:switch, dan Neural TTS.",
            defaultOrientation = WebGameOrientation.PORTRAIT,
            isBuiltInLocal = true,
            configuredUrl = WebGameBridge.TESTER_BASE_URL
        )
    )

    fun catalog(urlOverrides: Map<String, String>): List<WebGameModule> {
        return baseTemplates.map { module ->
            if (module.isBuiltInLocal) {
                module
            } else {
                val overrideUrl = urlOverrides[module.id]
                    ?.takeIf { WebGameBridge.isSafeNavigationUrl(it) }
                module.copy(configuredUrl = overrideUrl)
            }
        }
    }

    fun findById(id: String, urlOverrides: Map<String, String>): WebGameModule? {
        return catalog(urlOverrides).firstOrNull { it.id == id }
    }

    fun findByUrl(url: String?, urlOverrides: Map<String, String>): WebGameModule? {
        if (url.isNullOrBlank()) return null
        return catalog(urlOverrides).firstOrNull { module ->
            !module.configuredUrl.isNullOrBlank() && module.configuredUrl.equals(url, ignoreCase = true)
        }
    }

    fun buildActiveSnapshot(
        gameId: String,
        title: String,
        category: String,
        url: String?,
        isCustom: Boolean,
        isBridgeTesterActive: Boolean,
        orientation: WebGameOrientation
    ): ActiveGameSnapshot? {
        if (isBridgeTesterActive) {
            return ActiveGameSnapshot(
                id = ID_BRIDGE_TESTER,
                name = "Bridge Tester",
                category = "Diagnostik Lokal",
                url = WebGameBridge.TESTER_BASE_URL,
                isCustom = false,
                orientation = orientation
            )
        }
        if (url.isNullOrBlank()) return null
        val resolvedId = gameId.ifBlank { "custom_web" }
        val resolvedName = title.ifBlank { WebGameBridge.extractTitleFromUrl(url) }
        val resolvedCategory = category.ifBlank { if (isCustom) "URL Kustom" else "Game Web" }
        return ActiveGameSnapshot(
            id = resolvedId,
            name = resolvedName,
            category = resolvedCategory,
            url = url,
            isCustom = isCustom,
            orientation = orientation
        )
    }
}
