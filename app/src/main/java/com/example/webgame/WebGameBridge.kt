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
 * Validated event bridge helpers between TikTok WebSocket events and an embedded Web Live Game.
 * All outbound payloads are JSON-serialized and escaped to prevent script injection, and only
 * http:// or https:// web URLs are accepted for navigation.
 */
object WebGameBridge {

    const val TESTER_BASE_URL = "https://denzlive.local/"
    const val JS_INTERFACE_NAME = "DenzLiveHost"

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

    fun buildChatPayload(event: TikTokComment): JSONObject = JSONObject().apply {
        put("event", "chat")
        put("username", event.username)
        put("uniqueId", event.uniqueId)
        put("avatarUrl", event.avatarUrl)
        put("comment", event.comment)
        put("timestamp", event.timestamp)
    }

    fun buildGiftPayload(event: TikTokComment): JSONObject = JSONObject().apply {
        put("event", "gift")
        put("username", event.username)
        put("uniqueId", event.uniqueId)
        put("avatarUrl", event.avatarUrl)
        put("giftName", event.giftName ?: "Gift")
        put("timestamp", event.timestamp)
    }

    fun buildJoinPayload(event: TikTokJoinEvent): JSONObject = JSONObject().apply {
        put("event", "join")
        put("username", event.username)
        put("uniqueId", event.uniqueId)
        put("avatarUrl", event.avatarUrl)
        put("timestamp", event.timestamp)
    }

    fun buildLikePayload(event: TikTokLikeEvent): JSONObject = JSONObject().apply {
        put("event", "like")
        put("username", event.username)
        put("uniqueId", event.uniqueId)
        put("avatarUrl", event.avatarUrl)
        put("count", event.count)
        put("timestamp", event.timestamp)
    }

    fun buildFollowPayload(event: TikTokFollowEvent): JSONObject = JSONObject().apply {
        put("event", "follow")
        put("username", event.username)
        put("uniqueId", event.uniqueId)
        put("avatarUrl", event.avatarUrl)
        put("timestamp", event.timestamp)
    }

    fun buildStatusPayload(
        wsStatus: WebSocketStatus,
        streamState: StreamConnectionState,
        viewerCount: Int,
        likeCount: Int,
        tiktokUsername: String
    ): JSONObject = JSONObject().apply {
        put("event", "status")
        put("wsStatus", wsStatus.name)
        put("streamState", streamState.name)
        put("viewerCount", viewerCount)
        put("likeCount", likeCount)
        put("tiktokUsername", tiktokUsername)
    }

    fun buildDispatchScript(payload: JSONObject): String {
        val quoted = JSONObject.quote(payload.toString())
        return """
            (function(){
              try {
                var ev = JSON.parse($quoted);
                window.dispatchEvent(new CustomEvent('denzlive', { detail: ev }));
                if (typeof window.onTikTokEvent === 'function') {
                  window.onTikTokEvent(ev);
                }
              } catch (e) {}
            })();
        """.trimIndent()
    }

    fun extractTitleFromUrl(url: String): String {
        return try {
            val host = Uri.parse(url).host.orEmpty()
            host.removePrefix("www.").ifBlank { "Game Web" }
        } catch (_: Exception) {
            "Game Web"
        }
    }

    const val JS_INTEGRATION_SNIPPET = """// Terima event TikTok Live (join, chat, gift, like, follow, status)
window.addEventListener('denzlive', (e) => {
  const data = e.detail;
  console.log(data.event, data.username, data);
});

// Opsional: panggil Suara AI Natural Indonesia dari game web
if (window.DenzLiveHost) {
  window.DenzLiveHost.speak('Halo semua, ronde baru dimulai!');
  const status = JSON.parse(window.DenzLiveHost.getConnectionStatus());
  console.log(status.wsStatus, status.viewerCount);
}"""

    /**
     * Built-in local diagnostic page so creators can test real-time WebSocket -> WebView
     * event forwarding and JavaScript -> Natural AI Voice TTS before pointing to their own URL.
     * Strictly uses textContent (no innerHTML) when rendering incoming event strings.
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
    .title {
      font-size: 18px;
      font-weight: 800;
      color: #00f2ea;
      margin-bottom: 4px;
    }
    .sub {
      font-size: 12px;
      color: #b6c2d9;
      line-height: 1.4;
    }
    .grid {
      display: grid;
      grid-template-columns: repeat(2, 1fr);
      gap: 8px;
      margin-bottom: 12px;
    }
    .stat {
      background: rgba(11, 14, 23, 0.72);
      border: 1px solid #2e3852;
      border-radius: 12px;
      padding: 10px 12px;
    }
    .stat-label { font-size: 11px; color: #b6c2d9; }
    .stat-val { font-size: 20px; font-weight: 800; color: #ffd54f; margin-top: 2px; }
    .btn {
      width: 100%;
      border: none;
      border-radius: 12px;
      padding: 12px 14px;
      font-size: 13px;
      font-weight: 700;
      color: #0b0e17;
      background: #00f2ea;
      cursor: pointer;
    }
    .log-list {
      display: flex;
      flex-direction: column;
      gap: 6px;
      max-height: 44vh;
      overflow-y: auto;
    }
    .log-item {
      background: rgba(11, 14, 23, 0.8);
      border-left: 3px solid #00f2ea;
      border-radius: 8px;
      padding: 8px 10px;
      font-size: 12px;
    }
    .log-item.gift { border-left-color: #ffd54f; }
    .log-item.like { border-left-color: #fe2c55; }
    .log-item.follow { border-left-color: #34c759; }
    .log-head { font-weight: 700; color: #f8fafc; margin-bottom: 2px; }
    .log-body { color: #b6c2d9; }
    .empty { color: #8c9bb8; font-size: 12px; text-align: center; padding: 18px 8px; }
  </style>
</head>
<body>
  <div class="card">
    <div class="title">DenzLiveStudio • Tes Bridge Web</div>
    <div class="sub">Halaman diagnostik lokal untuk memverifikasi koneksi TikTok WebSocket ke Game Web serta suara AI natural dari JavaScript.</div>
  </div>

  <div class="grid">
    <div class="stat">
      <div class="stat-label">Total Event Masuk</div>
      <div class="stat-val" id="totalCount">0</div>
    </div>
    <div class="stat">
      <div class="stat-label">Status Koneksi WS</div>
      <div class="stat-val" id="wsBadge" style="font-size:14px;color:#00f2ea;">Menunggu</div>
    </div>
    <div class="stat">
      <div class="stat-label">Penonton</div>
      <div class="stat-val" id="viewerCount">0</div>
    </div>
    <div class="stat">
      <div class="stat-label">Total Like</div>
      <div class="stat-val" id="likeCount" style="color:#fe2c55;">0</div>
    </div>
  </div>

  <div class="card">
    <button class="btn" id="speakBtn" type="button">Panggil Suara AI Natural dari Web</button>
  </div>

  <div class="card">
    <div class="sub" style="font-weight:700;color:#f8fafc;margin-bottom:8px;">Log Event Real-Time</div>
    <div class="log-list" id="logList">
      <div class="empty" id="emptyState">Belum ada event masuk. Kirim simulasi atau hubungkan WebSocket TikTok!</div>
    </div>
  </div>

  <script>
    (function() {
      var total = 0;
      var totalEl = document.getElementById('totalCount');
      var wsEl = document.getElementById('wsBadge');
      var viewerEl = document.getElementById('viewerCount');
      var likeEl = document.getElementById('likeCount');
      var logList = document.getElementById('logList');
      var emptyState = document.getElementById('emptyState');
      var speakBtn = document.getElementById('speakBtn');

      function refreshHostStatus() {
        try {
          if (window.DenzLiveHost && typeof window.DenzLiveHost.getConnectionStatus === 'function') {
            var s = JSON.parse(window.DenzLiveHost.getConnectionStatus());
            wsEl.textContent = s.wsStatus || 'DISCONNECTED';
            viewerEl.textContent = String(s.viewerCount || 0);
            likeEl.textContent = String(s.likeCount || 0);
          }
        } catch (e) {}
      }

      speakBtn.addEventListener('click', function() {
        try {
          if (window.DenzLiveHost && typeof window.DenzLiveHost.speak === 'function') {
            window.DenzLiveHost.speak('Koneksi bridge web game dan suara AI natural berhasil terhubung!');
          }
        } catch (e) {}
      });

      window.addEventListener('denzlive', function(e) {
        var ev = e.detail || {};
        if (ev.event === 'status') {
          wsEl.textContent = ev.wsStatus || 'DISCONNECTED';
          viewerEl.textContent = String(ev.viewerCount || 0);
          likeEl.textContent = String(ev.likeCount || 0);
          return;
        }
        total += 1;
        totalEl.textContent = String(total);
        if (emptyState && emptyState.parentNode) {
          emptyState.parentNode.removeChild(emptyState);
        }

        var item = document.createElement('div');
        item.className = 'log-item ' + (ev.event || '');
        var head = document.createElement('div');
        head.className = 'log-head';
        head.textContent = String(ev.event || 'event').toUpperCase() + ' • @' + (ev.username || 'penonton');

        var body = document.createElement('div');
        body.className = 'log-body';
        if (ev.event === 'chat') {
          body.textContent = String(ev.comment || '');
        } else if (ev.event === 'gift') {
          body.textContent = 'Mengirim gift: ' + String(ev.giftName || 'Gift');
        } else if (ev.event === 'like') {
          body.textContent = 'Tap-tap +' + String(ev.count || 1) + ' like';
        } else if (ev.event === 'join') {
          body.textContent = 'Masuk ke siaran live';
        } else if (ev.event === 'follow') {
          body.textContent = 'Mulai mengikuti host';
        } else {
          body.textContent = 'Event diterima';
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
