const { WebcastPushConnection } = require('tiktok-live-connector');
const { WebSocketServer, WebSocket } = require('ws');

const PORT = Number(process.env.PORT || 8080);
const TIKTOK_USERNAME = process.env.TIKTOK_USERNAME || process.argv[2] || '';

const wss = new WebSocketServer({ port: PORT });

function broadcast(payload) {
  const json = JSON.stringify(payload);
  wss.clients.forEach((client) => {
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

wss.on('connection', (ws) => {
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

console.log(`[WS] TikTok Bridge listening on ws://0.0.0.0:${PORT}`);

if (TIKTOK_USERNAME) {
  connectTikTok(TIKTOK_USERNAME);
} else {
  console.log('[TikTok] Waiting for client connect command or TIKTOK_USERNAME env var');
}
