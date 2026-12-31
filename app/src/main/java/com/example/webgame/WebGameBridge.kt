package com.example.webgame

import android.net.Uri
import com.example.model.StreamConnectionState
import com.example.model.TikTokComment
import com.example.model.TikTokFollowEvent
import com.example.model.TikTokJoinEvent
import com.example.model.TikTokLikeEvent
import com.example.model.WebSocketStatus
import org.json.JSONObject

/**
 * Standardized event bridge between TikTok WebSocket events and the isolated Web Live Game container.
 * Every outbound event includes:
 * - `type`: `"live:event"`, `"game:switch"`, or `"bridge:status"`
 * - `event`: backward-compatible event name (`"chat"`, `"gift"`, `"gif"`, `"join"`, `"like"`, `"follow"`, `"game:switch"`, `"status"`)
 * - `activeGame`: snapshot of the active game module (or `JSONObject.NULL` when at Hub)
 * All payloads are JSON-serialized and escaped to prevent script injection, and only http/https URLs are permitted.
 */
object WebGameBridge {

    const val TESTER_BASE_URL = "https://denzlive.local/"
    const val JS_INTERFACE_NAME = "DenzLiveHost"
    const val TYPE_LIVE_EVENT = "live:event"
    const val TYPE_GAME_SWITCH = "game:switch"
    const val TYPE_BRIDGE_STATUS = "bridge:status"

    sealed class UrlValidationResult {
        data class Valid(val normalizedUrl: String) : UrlValidationResult()
        data class Invalid(val reason: String) : UrlValidationResult()
    }

    fun normalizeAndValidateUrl(rawInput: String): UrlValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            return UrlValidationResult.Invalid("Masukkan URL game web terlebih dahulu.")
        }

        val lower = trimmed.lowercase()
        val blockedSchemes = listOf("javascript:", "file:", "content:", "data:", "vbscript:", "intent:", "blob:")
        if (blockedSchemes.any { lower.startsWith(it) }) {
            return UrlValidationResult.Invalid("Skema URL tidak diizinkan. Gunakan http:// atau https://")
        }

        val candidate = if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            if (trimmed.contains("://")) {
                return UrlValidationResult.Invalid("Hanya protokol http:// dan https:// yang didukung.")
            }
            "https://$trimmed"
        } else {
            trimmed
        }

        val uri = try {
            Uri.parse(candidate)
        } catch (_: Exception) {
            return UrlValidationResult.Invalid("Format URL tidak valid.")
        }

        val scheme = uri.scheme?.lowercase()
        val host = uri.host
        if ((scheme != "http" && scheme != "https") || host.isNullOrBlank()) {
            return UrlValidationResult.Invalid("URL harus memiliki alamat domain atau IP yang valid.")
        }
        return UrlValidationResult.Valid(candidate)
    }

    fun isSafeNavigationUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = try {
            Uri.parse(url)
        } catch (_: Exception) {
            return false
        }
        val scheme = uri.scheme?.lowercase()
        return scheme == "http" || scheme == "https"
    }

    fun isGifMediaName(giftName: String?): Boolean {
        val lower = giftName?.trim()?.lowercase().orEmpty()
        if (lower.isEmpty()) return false
        return lower.contains("gif") ||
            lower.contains("sticker") ||
            lower.contains("stiker") ||
            lower.contains("animasi")
    }

    private fun JSONObject.attachActiveGame(activeGame: ActiveGameSnapshot?): JSONObject {
        put("activeGame", activeGame?.toJson() ?: JSONObject.NULL)
        return this
    }

    fun buildChatPayload(
        event: TikTokComment,
        activeGame: ActiveGameSnapshot? = null
    ): JSONObject = JSONObject().apply {
        put("type", TYPE_LIVE_EVENT)
        put("action", "chat")
        put("event", "chat")
        put("username", event.username)
        put("uniqueId", event.uniqueId)
        put("avatarUrl", event.avatarUrl)
        put("comment", event.comment)
        put("timestamp", event.timestamp)
        attachActiveGame(activeGame)
    }

    fun buildGiftPayload(
        event: TikTokComment,
        activeGame: ActiveGameSnapshot? = null
    ): JSONObject = JSONObject().apply {
        val label = event.giftName ?: "Gift"
        val isGif = isGifMediaName(label)
        put("type", TYPE_LIVE_EVENT)
        put("action", if (isGif) "gif" else "gift")
        put("event", if (isGif) "gif" else "gift")
        put("mediaKind", if (isGif) "gif" else "gift")
        put("username", event.username)
        put("uniqueId", event.uniqueId)
        put("avatarUrl", event.avatarUrl)
        put("giftName", label)
        put("coinValue", event.coinValue)
        put("timestamp", event.timestamp)
        attachActiveGame(activeGame)
    }

    fun buildJoinPayload(
        event: TikTokJoinEvent,
        activeGame: ActiveGameSnapshot? = null
    ): JSONObject = JSONObject().apply {
        put("type", TYPE_LIVE_EVENT)
        put("action", "join")
        put("event", "join")
        put("username", event.username)
        put("uniqueId", event.uniqueId)
        put("avatarUrl", event.avatarUrl)
        put("timestamp", event.timestamp)
        attachActiveGame(activeGame)
    }

    fun buildLikePayload(
        event: TikTokLikeEvent,
        activeGame: ActiveGameSnapshot? = null
    ): JSONObject = JSONObject().apply {
        put("type", TYPE_LIVE_EVENT)
        put("action", "like")
        put("event", "like")
        put("username", event.username)
        put("uniqueId", event.uniqueId)
        put("avatarUrl", event.avatarUrl)
        put("count", event.count)
        put("timestamp", event.timestamp)
        attachActiveGame(activeGame)
    }

    fun buildFollowPayload(
        event: TikTokFollowEvent,
        activeGame: ActiveGameSnapshot? = null
    ): JSONObject = JSONObject().apply {
        put("type", TYPE_LIVE_EVENT)
        put("action", "follow")
        put("event", "follow")
        put("username", event.username)
        put("uniqueId", event.uniqueId)
        put("avatarUrl", event.avatarUrl)
        put("timestamp", event.timestamp)
        attachActiveGame(activeGame)
    }

    fun buildGameSwitchPayload(
        previousGame: ActiveGameSnapshot?,
        activeGame: ActiveGameSnapshot?,
        reason: String
    ): JSONObject = JSONObject().apply {
        put("type", TYPE_GAME_SWITCH)
        put("event", TYPE_GAME_SWITCH)
        put("reason", reason)
        put("previousGame", previousGame?.toJson() ?: JSONObject.NULL)
        put("timestamp", System.currentTimeMillis())
        attachActiveGame(activeGame)
    }

    fun buildStatusPayload(
        wsStatus: WebSocketStatus,
        streamState: StreamConnectionState,
        viewerCount: Int,
        likeCount: Int,
        tiktokUsername: String,
        activeGame: ActiveGameSnapshot? = null
    ): JSONObject = JSONObject().apply {
        put("type", TYPE_BRIDGE_STATUS)
        put("event", "status")
        put("wsStatus", wsStatus.name)
        put("streamState", streamState.name)
        put("viewerCount", viewerCount)
        put("likeCount", likeCount)
        put("tiktokUsername", tiktokUsername)
        attachActiveGame(activeGame)
    }

    fun buildDispatchScript(payload: JSONObject): String {
        val quoted = JSONObject.quote(payload.toString())
        return """
            (function(){
              try {
                var ev = JSON.parse($quoted);
                window.__denzActiveGame = ev.activeGame || null;
                window.dispatchEvent(new CustomEvent('denzlive', { detail: ev }));
                if (ev.type) {
                  window.dispatchEvent(new CustomEvent(ev.type, { detail: ev }));
                }
                if (typeof window.onTikTokEvent === 'function') {
                  window.onTikTokEvent(ev);
                }
              } catch (e) {}
            })();
        """.trimIndent()
    }

    /**
     * Graceful teardown script executed right before disposing an active WebView so
     * games can stop animation loops, audio elements, timers, and WebGL contexts cleanly.
     */
    fun buildCleanupScript(): String = """
        (function(){
          try {
            window.dispatchEvent(new CustomEvent('denzlive:cleanup', { detail: { reason: 'game_switch' } }));
            if (typeof window.onDenzGameDispose === 'function') {
              window.onDenzGameDispose();
            }
            window.cancelAnimationFrame = function(){ return 0; };
            var maxId = window.setTimeout(function(){}, 0);
            for (var i = 0; i <= maxId; i++) {
              window.clearTimeout(i);
              window.clearInterval(i);
            }
            var media = document.querySelectorAll('audio, video');
            for (var m = 0; m < media.length; m++) {
              try { media[m].pause(); media[m].muted = true; media[m].src = ''; media[m].load(); } catch (_) {}
            }
            var canvases = document.querySelectorAll('canvas');
            for (var c = 0; c < canvases.length; c++) {
              try {
                var gl = canvases[c].getContext('webgl2') || canvases[c].getContext('webgl') || canvases[c].getContext('experimental-webgl');
                if (gl) {
                  var ext = gl.getExtension('WEBGL_lose_context');
                  if (ext) ext.loseContext();
                }
                canvases[c].width = 0;
                canvases[c].height = 0;
              } catch (_) {}
            }
          } catch (e) {}
        })();
    """.trimIndent()

    fun extractTitleFromUrl(url: String): String {
        return try {
            val host = Uri.parse(url).host.orEmpty()
            host.removePrefix("www.").ifBlank { "Game Web" }
        } catch (_: Exception) {
            "Game Web"
        }
    }

    const val JS_INTEGRATION_SNIPPET = """// Terima event standar (type: 'live:event' | 'game:switch' | 'bridge:status')
window.addEventListener('denzlive', (e) => {
  const data = e.detail;
  const gameName = data.activeGame ? data.activeGame.name : 'Hub';
  if (data.type === 'game:switch') {
    console.log('Switch ->', gameName, data.reason);
    return;
  }
  console.log(data.type, data.action || data.event, gameName, data);
});

// Opsional: hook cleanup sebelum WebView dilepas saat pindah game
window.onDenzGameDispose = () => {
  // hentikan loop game, audio, dan WebGL di sini
};

// Opsional: panggil Suara AI Natural Indonesia dari game web
if (window.DenzLiveHost) {
  window.DenzLiveHost.speak('Halo semua, ronde baru dimulai!');
  const status = JSON.parse(window.DenzLiveHost.getConnectionStatus());
  console.log(status.wsStatus, status.activeGame);
}"""

    /**
     * Built-in local diagnostic page so creators can test standardized `live:event`
     * (join/chat/gift/gif/like/follow), `game:switch`, `activeGame`, and Neural TTS.
     * Strictly uses textContent (no innerHTML).
     */
    fun buildBridgeTesterHtml(): String = """
<!DOCTYPE html>
<html lang="id">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <title>DenzLiveStudio Bridge Tester</title>
  <style>
    * { box-sizing: border-box; margin: 0; padding: 0; }
    body {
      font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
      background: radial-gradient(circle at top right, #1b2845 0%, #0b0e17 55%, #07090f 100%);
      color: #f8fafc;
      min-height: 100vh;
      padding: 72px 16px 24px;
    }
    .card {
      background: rgba(20, 25, 38, 0.88);
      border: 1px solid #2e3852;
      border-radius: 16px;
      padding: 14px;
      margin-bottom: 12px;
    }
    .title { font-size: 18px; font-weight: 800; color: #00f2ea; margin-bottom: 4px; }
    .sub { font-size: 12px; color: #b6c2d9; line-height: 1.4; }
    .grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; margin-bottom: 12px; }
    .stat {
      background: rgba(11, 14, 23, 0.72);
      border: 1px solid #2e3852;
      border-radius: 12px;
      padding: 10px 12px;
    }
    .stat-label { font-size: 11px; color: #b6c2d9; }
    .stat-val { font-size: 18px; font-weight: 800; color: #ffd54f; margin-top: 2px; }
    .btn {
      width: 100%; border: none; border-radius: 12px; padding: 12px 14px;
      font-size: 13px; font-weight: 700; color: #0b0e17; background: #00f2ea; cursor: pointer;
    }
    .log-list { display: flex; flex-direction: column; gap: 6px; max-height: 44vh; overflow-y: auto; }
    .log-item {
      background: rgba(11, 14, 23, 0.8); border-left: 3px solid #00f2ea;
      border-radius: 8px; padding: 8px 10px; font-size: 12px;
    }
    .log-item.gift, .log-item.gif { border-left-color: #ffd54f; }
    .log-item.like { border-left-color: #fe2c55; }
    .log-item.follow { border-left-color: #34c759; }
    .log-item.switch { border-left-color: #a855f7; }
    .log-head { font-weight: 700; color: #f8fafc; margin-bottom: 2px; }
    .log-body { color: #b6c2d9; }
    .empty { color: #8c9bb8; font-size: 12px; text-align: center; padding: 18px 8px; }
  </style>
</head>
<body>
  <div class="card">
    <div class="title">DenzLiveStudio • Bridge Tester</div>
    <div class="sub">Verifikasi payload standar <b>live:event</b>, <b>game:switch</b>, konteks <b>activeGame</b>, dan Neural TTS terpadu.</div>
  </div>

  <div class="grid">
    <div class="stat">
      <div class="stat-label">Active Game</div>
      <div class="stat-val" id="activeGameEl" style="font-size:14px;color:#00f2ea;">Bridge Tester</div>
    </div>
    <div class="stat">
      <div class="stat-label">Total Event</div>
      <div class="stat-val" id="totalCount">0</div>
    </div>
    <div class="stat">
      <div class="stat-label">Status WS</div>
      <div class="stat-val" id="wsBadge" style="font-size:13px;color:#34c759;">Menunggu</div>
    </div>
    <div class="stat">
      <div class="stat-label">Penonton / Like</div>
      <div class="stat-val" id="statsPair" style="font-size:14px;color:#fe2c55;">0 / 0</div>
    </div>
  </div>

  <div class="card">
    <button class="btn" id="speakBtn" type="button">Uji Suara AI Natural dari Web</button>
  </div>

  <div class="card">
    <div class="sub" style="font-weight:700;color:#f8fafc;margin-bottom:8px;">Log Event Standar Real-Time</div>
    <div class="log-list" id="logList">
      <div class="empty" id="emptyState">Belum ada event masuk. Kirim simulasi atau hubungkan WebSocket TikTok!</div>
    </div>
  </div>

  <script>
    (function() {
      var total = 0;
      var activeGameEl = document.getElementById('activeGameEl');
      var totalEl = document.getElementById('totalCount');
      var wsEl = document.getElementById('wsBadge');
      var statsPairEl = document.getElementById('statsPair');
      var logList = document.getElementById('logList');
      var emptyState = document.getElementById('emptyState');
      var speakBtn = document.getElementById('speakBtn');

      function refreshHostStatus() {
        try {
          if (window.DenzLiveHost && typeof window.DenzLiveHost.getConnectionStatus === 'function') {
            var s = JSON.parse(window.DenzLiveHost.getConnectionStatus());
            wsEl.textContent = s.wsStatus || 'DISCONNECTED';
            statsPairEl.textContent = String(s.viewerCount || 0) + ' / ' + String(s.likeCount || 0);
            if (s.activeGame && s.activeGame.name) {
              activeGameEl.textContent = s.activeGame.name;
            }
          }
        } catch (e) {}
      }

      speakBtn.addEventListener('click', function() {
        try {
          if (window.DenzLiveHost && typeof window.DenzLiveHost.speak === 'function') {
            window.DenzLiveHost.speak('Halo! Koneksi Multi-Game Web Hub dan Neural TTS terpadu sudah siap.');
          }
        } catch (e) {}
      });

      window.addEventListener('denzlive', function(e) {
        var ev = e.detail || {};
        if (ev.activeGame && ev.activeGame.name) {
          activeGameEl.textContent = ev.activeGame.name;
        }
        if (ev.type === 'bridge:status' || ev.event === 'status') {
          wsEl.textContent = ev.wsStatus || 'DISCONNECTED';
          statsPairEl.textContent = String(ev.viewerCount || 0) + ' / ' + String(ev.likeCount || 0);
          return;
        }
        total += 1;
        totalEl.textContent = String(total);
        if (emptyState && emptyState.parentNode) {
          emptyState.parentNode.removeChild(emptyState);
        }

        var action = ev.action || ev.event || 'event';
        var item = document.createElement('div');
        item.className = 'log-item ' + (ev.type === 'game:switch' ? 'switch' : action);
        var head = document.createElement('div');
        head.className = 'log-head';
        if (ev.type === 'game:switch') {
          head.textContent = 'GAME:SWITCH • ' + ((ev.activeGame && ev.activeGame.name) || 'Hub');
        } else {
          head.textContent = String(ev.type || 'live:event').toUpperCase() + ' [' + String(action).toUpperCase() + '] • @' + (ev.username || 'penonton');
        }

        var body = document.createElement('div');
        body.className = 'log-body';
        var gameSuffix = (ev.activeGame && ev.activeGame.name) ? (' [' + ev.activeGame.name + ']') : '';
        if (ev.type === 'game:switch') {
          body.textContent = 'Alasan: ' + String(ev.reason || 'switch');
        } else if (action === 'chat') {
          body.textContent = String(ev.comment || '') + gameSuffix;
        } else if (action === 'gift' || action === 'gif') {
          body.textContent = (action === 'gif' ? 'Mengirim GIF: ' : 'Mengirim gift: ') + String(ev.giftName || 'Gift') + gameSuffix;
        } else if (action === 'like') {
          body.textContent = 'Tap-tap +' + String(ev.count || 1) + ' like' + gameSuffix;
        } else if (action === 'join') {
          body.textContent = 'Masuk ke siaran live' + gameSuffix;
        } else if (action === 'follow') {
          body.textContent = 'Mulai mengikuti host' + gameSuffix;
        } else {
          body.textContent = 'Event diterima' + gameSuffix;
        }

        item.appendChild(head);
        item.appendChild(body);
        logList.insertBefore(item, logList.firstChild);
        while (logList.children.length > 25) {
          logList.removeChild(logList.lastChild);
        }
        refreshHostStatus();
      });

      refreshHostStatus();
    })();
  </script>
</body>
</html>
    """.trimIndent()
}
