const http = require('http');
const path = require('path');
const crypto = require('crypto');
const express = require('express');
const { WebcastPushConnection } = require('tiktok-live-connector');
const { WebSocketServer, WebSocket } = require('ws');

const PORT = Number(process.env.PORT || 8080);
const TIKTOK_USERNAME = process.env.TIKTOK_USERNAME || process.argv[2] || '';
const MAX_VOICE_SPEAKERS = 5;

const app = express();
const publicDir = path.join(__dirname, 'public');
app.use(express.static(publicDir));

const server = http.createServer(app);

// Dedicated noServer WebSocket instances so TikTok Live (/) and Voice Room (/voice-ws) never conflict
const tiktokWss = new WebSocketServer({ noServer: true });
const voiceWss = new WebSocketServer({ noServer: true });

// --- Voice Room state ---
let voiceHostWs = null;
let isVoiceRoomOpen = true;
const voiceSpeakers = new Map(); // peerId -> { peerId, username, ws, mutedByHost, selfMuted, joinedAt }

function sanitizeUsername(raw) {
  return String(raw || '')
    .trim()
    .replace(/^@+/, '')
    .replace(/[\r\n\t]+/g, ' ')
    .slice(0, 32);
}

function sendJson(ws, payload) {
  if (ws && ws.readyState === WebSocket.OPEN) {
    try {
      ws.send(JSON.stringify(payload));
    } catch (_) {}
  }
}

function getVoiceRosterPayload() {
  const speakers = Array.from(voiceSpeakers.values()).map((sp) => ({
    peerId: sp.peerId,
    username: sp.username,
    mutedByHost: sp.mutedByHost,
    selfMuted: sp.selfMuted,
    joinedAt: sp.joinedAt,
  }));
  return {
    type: 'roster',
    roomOpen: isVoiceRoomOpen,
    maxSpeakers: MAX_VOICE_SPEAKERS,
    hostOnline: Boolean(voiceHostWs && voiceHostWs.readyState === WebSocket.OPEN),
    speakers,
  };
}

function broadcastVoiceRoster() {
  const json = JSON.stringify(getVoiceRosterPayload());
  if (voiceHostWs && voiceHostWs.readyState === WebSocket.OPEN) {
    try {
      voiceHostWs.send(json);
    } catch (_) {}
  }
  voiceSpeakers.forEach((sp) => {
    if (sp.ws && sp.ws.readyState === WebSocket.OPEN) {
      try {
        sp.ws.send(json);
      } catch (_) {}
    }
  });
}

function removeVoiceSpeaker(peerId, notifyHost = true) {
  const removed = voiceSpeakers.get(peerId);
  if (!removed) return;
  voiceSpeakers.delete(peerId);
  if (notifyHost && voiceHostWs && voiceHostWs.readyState === WebSocket.OPEN) {
    sendJson(voiceHostWs, {
      type: 'peer-left',
      peerId: removed.peerId,
      username: removed.username,
    });
  }
  broadcastVoiceRoster();
}

function createPeerId() {
  if (typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return crypto.randomBytes(12).toString('hex');
}

// --- Express routes ---
app.get('/voice', (_req, res) => {
  res.sendFile(path.join(publicDir, 'voice.html'));
});

app.get('/health', (_req, res) => {
  res.json({
    status: 'ok',
    tikTokClients: tiktokWss.clients.size,
    voiceSpeakers: voiceSpeakers.size,
    maxVoiceSpeakers: MAX_VOICE_SPEAKERS,
    roomOpen: isVoiceRoomOpen,
    hostOnline: Boolean(voiceHostWs && voiceHostWs.readyState === WebSocket.OPEN),
  });
});

app.get('/', (_req, res) => {
  res.json({
    service: 'DenzLiveStudio TikTok WS & Voice Room Bridge',
    status: 'running',
    voicePage: '/voice',
    voiceWs: '/voice-ws',
  });
});

// Route WebSocket upgrades strictly by path
server.on('upgrade', (request, socket, head) => {
  let pathname = '/';
  try {
    pathname = new URL(request.url || '/', 'http://localhost').pathname;
  } catch (_) {
    pathname = '/';
  }

  if (pathname === '/voice-ws') {
    voiceWss.handleUpgrade(request, socket, head, (ws) => {
      voiceWss.emit('connection', ws, request);
    });
  } else {
    // Backwards-compatible default path for existing Android DenzLiveStudio TikTok Live client
    tiktokWss.handleUpgrade(request, socket, head, (ws) => {
      tiktokWss.emit('connection', ws, request);
    });
  }
});

// --- Existing TikTok Live Bridge (preserved unchanged) ---
function broadcast(payload) {
  const json = JSON.stringify(payload);
  tiktokWss.clients.forEach((client) => {
    if (client.readyState === WebSocket.OPEN) {
      client.send(json);
    }
  });
}

let activeConnection = null;

function connectTikTok(rawUsername) {
  const cleanUsername = String(rawUsername || '').trim().replace(/^@+/, '');
  if (!cleanUsername) return;

  if (activeConnection) {
    try {
      activeConnection.disconnect();
    } catch (_) {}
    activeConnection = null;
  }

  const tiktokLive = new WebcastPushConnection(cleanUsername);
  activeConnection = tiktokLive;

  tiktokLive
    .connect()
    .then((state) => {
      console.log(`[TikTok] Connected to @${cleanUsername} (roomId: ${state.roomId})`);
    })
    .catch((err) => {
      console.error('[TikTok] Failed to connect:', err.message || err);
    });

  tiktokLive.on('chat', (data) => {
    broadcast({
      event: 'chat',
      user: data.nickname || data.uniqueId || 'Penonton',
      avatar: data.profilePictureUrl || '',
      comment: data.comment || '',
    });
  });

  tiktokLive.on('gift', (data) => {
    if (data.giftType === 1 && !data.repeatEnd) {
      return;
    }
    broadcast({
      event: 'gift',
      user: data.nickname || data.uniqueId || 'Penonton',
      avatar: data.profilePictureUrl || '',
      giftName: data.giftName || 'Rose',
      diamondCount: typeof data.diamondCount === 'number' ? data.diamondCount : (typeof data.diamond_count === 'number' ? data.diamond_count : 1),
      repeatCount: typeof data.repeatCount === 'number' ? data.repeatCount : 1,
    });
  });

  tiktokLive.on('follow', (data) => {
    broadcast({
      event: 'follow',
      user: data.nickname || data.uniqueId || 'Penonton',
      avatar: data.profilePictureUrl || '',
    });
  });

  tiktokLive.on('member', (data) => {
    broadcast({
      event: 'join',
      user: data.nickname || data.uniqueId || 'Penonton',
    });
  });

  tiktokLive.on('like', (data) => {
    broadcast({
      event: 'like',
      user: data.nickname || data.uniqueId || 'Penonton',
      avatar: data.profilePictureUrl || '',
      count: data.likeCount || 1,
      totalLikeCount: typeof data.totalLikeCount === 'number' ? data.totalLikeCount : undefined,
    });
  });

  tiktokLive.on('roomUser', (data) => {
    if (typeof data.viewerCount === 'number') {
      broadcast({
        event: 'roomUser',
        viewerCount: data.viewerCount,
        count: data.viewerCount,
      });
    }
  });
}

tiktokWss.on('connection', (ws) => {
  console.log('[WS] DenzLiveStudio client connected');
  ws.on('message', (raw) => {
    try {
      const msg = JSON.parse(raw.toString());
      if ((msg.action === 'connect' || msg.event === 'connect') && msg.username) {
        connectTikTok(msg.username);
      }
    } catch (_) {}
  });
  ws.on('close', () => console.log('[WS] Client disconnected'));
});

// --- Isolated Voice Room WebRTC Signaling (/voice-ws) ---
voiceWss.on('connection', (ws) => {
  ws.isAlive = true;
  ws.role = null;
  ws.peerId = null;

  ws.on('pong', () => {
    ws.isAlive = true;
  });

  // Immediately send current roster snapshot so newly opened clients stay accurate
  sendJson(ws, getVoiceRosterPayload());

  ws.on('message', (raw) => {
    let msg;
    try {
      msg = JSON.parse(raw.toString());
    } catch (_) {
      sendJson(ws, { type: 'error', message: 'Format pesan tidak valid.' });
      return;
    }

    if (!msg || typeof msg.type !== 'string') return;

    switch (msg.type) {
      case 'host-join': {
        if (voiceHostWs && voiceHostWs !== ws && voiceHostWs.readyState === WebSocket.OPEN) {
          try {
            voiceHostWs.close(1000, 'Replaced by new host session');
          } catch (_) {}
        }
        ws.role = 'host';
        voiceHostWs = ws;
        console.log('[Voice] Host DenzLiveStudio connected');

        const roster = getVoiceRosterPayload();
        sendJson(ws, {
          type: 'host-joined',
          maxSpeakers: MAX_VOICE_SPEAKERS,
          speakers: roster.speakers,
        });

        // Notify already-waiting viewers so they can start WebRTC offers
        voiceSpeakers.forEach((sp) => {
          sendJson(sp.ws, { type: 'host-status', online: true });
        });
        broadcastVoiceRoster();
        break;
      }

      case 'set-room-open': {
        if (ws.role !== 'host' || ws !== voiceHostWs) return;
        isVoiceRoomOpen = Boolean(msg.open);
        console.log(`[Voice] Host set roomOpen=${isVoiceRoomOpen}`);
        if (!isVoiceRoomOpen) {
          const closingSpeakers = Array.from(voiceSpeakers.values());
          closingSpeakers.forEach((sp) => {
            sendJson(sp.ws, {
              type: 'room-closed',
              message: 'Ruang Suara sedang ditutup oleh Host.',
            });
            try {
              sp.ws.close(1000, 'Room closed by host');
            } catch (_) {}
          });
          voiceSpeakers.clear();
        }
        broadcastVoiceRoster();
        break;
      }

      case 'join': {
        if (ws.role === 'host') return;
        if (!isVoiceRoomOpen) {
          sendJson(ws, {
            type: 'room-closed',
            message: 'Ruang Suara sedang ditutup oleh Host. Tunggu sampai dibuka kembali.',
          });
          try {
            ws.close(1008, 'Room closed');
          } catch (_) {}
          return;
        }
        const username = sanitizeUsername(msg.username);
        if (!username) {
          sendJson(ws, { type: 'error', message: 'Username TikTok wajib diisi.' });
          return;
        }

        // Prevent duplicate registration on the same socket
        if (ws.peerId && voiceSpeakers.has(ws.peerId)) {
          sendJson(ws, {
            type: 'joined',
            peerId: ws.peerId,
            username,
            maxSpeakers: MAX_VOICE_SPEAKERS,
            hostOnline: Boolean(voiceHostWs && voiceHostWs.readyState === WebSocket.OPEN),
          });
          return;
        }

        if (voiceSpeakers.size >= MAX_VOICE_SPEAKERS) {
          sendJson(ws, {
            type: 'room-full',
            maxSpeakers: MAX_VOICE_SPEAKERS,
            message: `Ruangan Penuh! Maksimal ${MAX_VOICE_SPEAKERS} pembicara bersamaan.`,
          });
          try {
            ws.close(1008, 'Room full');
          } catch (_) {}
          return;
        }

        const peerId = createPeerId();
        ws.role = 'viewer';
        ws.peerId = peerId;

        const speaker = {
          peerId,
          username,
          ws,
          mutedByHost: false,
          selfMuted: false,
          joinedAt: Date.now(),
        };
        voiceSpeakers.set(peerId, speaker);

        const hostOnline = Boolean(voiceHostWs && voiceHostWs.readyState === WebSocket.OPEN);
        console.log(`[Voice] Speaker joined: @${username} (${voiceSpeakers.size}/${MAX_VOICE_SPEAKERS})`);

        sendJson(ws, {
          type: 'joined',
          peerId,
          username,
          maxSpeakers: MAX_VOICE_SPEAKERS,
          hostOnline,
        });

        if (hostOnline) {
          sendJson(voiceHostWs, {
            type: 'peer-joined',
            peerId,
            username,
            mutedByHost: false,
            selfMuted: false,
          });
        }
        broadcastVoiceRoster();
        break;
      }

      case 'offer': {
        if (ws.role !== 'viewer' || !ws.peerId || !msg.sdp) return;
        const speaker = voiceSpeakers.get(ws.peerId);
        if (!speaker) return;
        if (voiceHostWs && voiceHostWs.readyState === WebSocket.OPEN) {
          sendJson(voiceHostWs, {
            type: 'offer',
            peerId: speaker.peerId,
            username: speaker.username,
            sdp: msg.sdp,
          });
        }
        break;
      }

      case 'answer': {
        if (ws.role !== 'host' || ws !== voiceHostWs || !msg.targetPeerId || !msg.sdp) return;
        const target = voiceSpeakers.get(msg.targetPeerId);
        if (target) {
          sendJson(target.ws, {
            type: 'answer',
            sdp: msg.sdp,
          });
        }
        break;
      }

      case 'ice-candidate': {
        if (!msg.candidate) return;
        if (ws.role === 'viewer' && ws.peerId) {
          if (voiceHostWs && voiceHostWs.readyState === WebSocket.OPEN) {
            sendJson(voiceHostWs, {
              type: 'ice-candidate',
              peerId: ws.peerId,
              candidate: msg.candidate,
            });
          }
        } else if (ws.role === 'host' && ws === voiceHostWs && msg.targetPeerId) {
          const target = voiceSpeakers.get(msg.targetPeerId);
          if (target) {
            sendJson(target.ws, {
              type: 'ice-candidate',
              candidate: msg.candidate,
            });
          }
        }
        break;
      }

      case 'self-mute': {
        if (ws.role !== 'viewer' || !ws.peerId) return;
        const speaker = voiceSpeakers.get(ws.peerId);
        if (!speaker) return;
        speaker.selfMuted = Boolean(msg.muted);
        if (voiceHostWs && voiceHostWs.readyState === WebSocket.OPEN) {
          sendJson(voiceHostWs, {
            type: 'peer-mute-state',
            peerId: speaker.peerId,
            selfMuted: speaker.selfMuted,
            mutedByHost: speaker.mutedByHost,
          });
        }
        broadcastVoiceRoster();
        break;
      }

      case 'mute':
      case 'unmute': {
        if (ws.role !== 'host' || ws !== voiceHostWs || !msg.targetPeerId) return;
        const target = voiceSpeakers.get(msg.targetPeerId);
        if (!target) return;
        const muted = msg.type === 'unmute' ? false : Boolean(msg.muted !== undefined ? msg.muted : true);
        target.mutedByHost = muted;
        sendJson(target.ws, { type: 'host-mute', muted });
        broadcastVoiceRoster();
        break;
      }

      case 'kick': {
        if (ws.role !== 'host' || ws !== voiceHostWs || !msg.targetPeerId) return;
        const target = voiceSpeakers.get(msg.targetPeerId);
        if (!target) return;
        console.log(`[Voice] Host kicked @${target.username}`);
        sendJson(target.ws, {
          type: 'kicked',
          reason: 'Kamu telah dikeluarkan dari Ruang Suara oleh Host.',
        });
        const targetWs = target.ws;
        removeVoiceSpeaker(target.peerId, true);
        try {
          targetWs.close(1000, 'Kicked by host');
        } catch (_) {}
        break;
      }

      case 'leave': {
        if (ws.role === 'viewer' && ws.peerId) {
          removeVoiceSpeaker(ws.peerId, true);
          ws.peerId = null;
        }
        break;
      }

      default:
        break;
    }
  });

  ws.on('close', () => {
    if (ws.role === 'host' && voiceHostWs === ws) {
      voiceHostWs = null;
      console.log('[Voice] Host DenzLiveStudio disconnected');
      voiceSpeakers.forEach((sp) => {
        sendJson(sp.ws, { type: 'host-status', online: false });
      });
      broadcastVoiceRoster();
    } else if (ws.role === 'viewer' && ws.peerId) {
      removeVoiceSpeaker(ws.peerId, true);
    }
  });

  ws.on('error', () => {
    if (ws.role === 'viewer' && ws.peerId) {
      removeVoiceSpeaker(ws.peerId, true);
    }
  });
});

// Heartbeat keep-alive every 25s so Railway idle timeout doesn't drop voice room sockets
const voiceHeartbeat = setInterval(() => {
  voiceWss.clients.forEach((ws) => {
    if (ws.isAlive === false) {
      try {
        ws.terminate();
      } catch (_) {}
      return;
    }
    ws.isAlive = false;
    try {
      ws.ping();
    } catch (_) {}
  });
}, 25000);

voiceWss.on('close', () => {
  clearInterval(voiceHeartbeat);
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`[HTTP/WS] TikTok Bridge listening on ws://0.0.0.0:${PORT}`);
  console.log(`[Voice] Viewer page ready at http://0.0.0.0:${PORT}/voice (WS: /voice-ws, max ${MAX_VOICE_SPEAKERS} speakers)`);
});

if (TIKTOK_USERNAME) {
  connectTikTok(TIKTOK_USERNAME);
} else {
  console.log('[TikTok] Waiting for client connect command or TIKTOK_USERNAME env var');
}
