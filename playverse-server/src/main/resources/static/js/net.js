// WebSocket client with automatic reconnect.
// Every message is a JSON object with a "type" field (see MessageType.java on the server).

export class ArenaSocket {
  constructor(url) {
    this.url = url;
    this.ws = null;
    this.handlers = new Map();
    this.outbox = [];
    this.retryMs = 500;
    this.state = 'connecting';
  }

  connect() {
    this.setState('connecting');
    const ws = new WebSocket(this.url);
    this.ws = ws;

    ws.addEventListener('open', () => {
      this.retryMs = 500;
      this.setState('online');
      this.emit('open', {});
      const pending = this.outbox.splice(0);
      pending.forEach((text) => ws.send(text));
    });

    ws.addEventListener('message', (event) => {
      let msg;
      try {
        msg = JSON.parse(event.data);
      } catch {
        return;
      }
      if (msg.type === 'PING') {
        this.send('PONG');
        return;
      }
      this.emit(msg.type, msg);
    });

    ws.addEventListener('close', () => {
      if (this.ws !== ws) return;
      this.setState('offline');
      this.emit('close', {});
      setTimeout(() => this.connect(), this.retryMs);
      this.retryMs = Math.min(this.retryMs * 2, 8000);
    });
  }

  send(type, payload = {}) {
    const text = JSON.stringify({ type, ...payload });
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      this.ws.send(text);
    } else if (type !== 'PONG') {
      this.outbox.push(text);
    }
  }

  on(type, handler) {
    if (!this.handlers.has(type)) this.handlers.set(type, []);
    this.handlers.get(type).push(handler);
    return this;
  }

  emit(type, msg) {
    (this.handlers.get(type) || []).forEach((handler) => {
      try {
        handler(msg);
      } catch (err) {
        console.error(`Handler for ${type} failed`, err);
      }
    });
  }

  setState(state) {
    this.state = state;
    this.emit('state', { state });
  }
}

export function socketUrl() {
  const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
  return `${scheme}://${location.host}/ws`;
}
