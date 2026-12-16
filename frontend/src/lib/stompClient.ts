/**
 * Minimal browser WebSocket STOMP v1.2 subscriber for Spring's /ws broker.
 * Delivers instant invalidation pings without external library overhead.
 */
export function subscribeStompTopic(
  topic: string,
  onSignal: (payload: Record<string, unknown>) => void
): () => void {
  if (typeof window === 'undefined' || typeof WebSocket === 'undefined') {
    return () => {};
  }

  let closed = false;
  let ws: WebSocket | null = null;
  let buffer = '';

  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  const apiBase = import.meta.env.VITE_API_BASE_URL as string | undefined;
  let wsUrl = `${protocol}//${window.location.host}/ws`;
  if (apiBase && apiBase.startsWith('http')) {
    try {
      const parsed = new URL(apiBase);
      const wsProto = parsed.protocol === 'https:' ? 'wss:' : 'ws:';
      wsUrl = `${wsProto}//${parsed.host}/ws`;
    } catch {
      // fall back to current origin
    }
  }

  try {
    ws = new WebSocket(wsUrl);
  } catch {
    return () => {};
  }

  ws.onopen = () => {
    if (closed || !ws) return;
    ws.send('CONNECT\naccept-version:1.2,1.1,1.0\nhost:localhost\nheart-beat:0,0\n\n\0');
  };

  ws.onmessage = (event) => {
    if (closed || !ws) return;
    const chunk = typeof event.data === 'string' ? event.data : '';
    buffer += chunk;

    let nullIndex = buffer.indexOf('\0');
    while (nullIndex !== -1) {
      const frame = buffer.slice(0, nullIndex);
      buffer = buffer.slice(nullIndex + 1);

      const trimmed = frame.replace(/^[\r\n]+/, '');
      if (trimmed.startsWith('CONNECTED')) {
        ws.send(`SUBSCRIBE\nid:sub-0\ndestination:${topic}\n\n\0`);
      } else if (trimmed.startsWith('MESSAGE')) {
        const bodyIdx = trimmed.indexOf('\n\n');
        if (bodyIdx !== -1) {
          const body = trimmed.slice(bodyIdx + 2).trim();
          try {
            const parsed = JSON.parse(body) as Record<string, unknown>;
            onSignal(parsed);
          } catch {
            onSignal({});
          }
        }
      }
      nullIndex = buffer.indexOf('\0');
    }
  };

  ws.onerror = () => {
    // Polling fallback handles updates smoothly when WS isn't reachable
  };

  return () => {
    closed = true;
    try {
      if (ws && ws.readyState === WebSocket.OPEN) {
        ws.send('DISCONNECT\n\n\0');
      }
      ws?.close();
    } catch {
      // ignore close errors
    }
  };
}
