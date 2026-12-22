import type { SupabaseRuntimeConfig } from './supabaseConfig';

export type RealtimeConnectionState = 'disconnected' | 'connecting' | 'connected' | 'reconnecting';

/** Cliente WebSocket Phoenix/Supabase Realtime compatível com SupabaseRealtimeClient.kt */
export class SupabaseRealtimeClient {
  private ws: WebSocket | null = null;
  private heartbeatTimer: ReturnType<typeof setInterval> | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private config: SupabaseRuntimeConfig | null = null;
  private accessToken: string | null = null;
  private refCounter = 1;
  private intentionallyClosed = false;
  private retryDelayMs = 2000;
  private readonly onSocialEvent: () => void;
  private readonly onStateChange?: (state: RealtimeConnectionState) => void;

  constructor(options: {
    onSocialEvent: () => void;
    onStateChange?: (state: RealtimeConnectionState) => void;
  }) {
    this.onSocialEvent = options.onSocialEvent;
    this.onStateChange = options.onStateChange;
  }

  connect(config: SupabaseRuntimeConfig, accessToken: string): void {
    this.config = config;
    this.accessToken = accessToken;
    this.intentionallyClosed = false;
    this.openSocket();
  }

  updateAccessToken(accessToken: string): void {
    this.accessToken = accessToken;
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      this.sendJson({
        topic: 'realtime:abacatudo-social',
        event: 'access_token',
        payload: { access_token: accessToken },
        ref: String(this.refCounter++),
      });
    }
  }

  disconnect(): void {
    this.intentionallyClosed = true;
    this.clearTimers();
    if (this.ws) {
      try {
        this.ws.close(1000, 'client_disconnect');
      } catch {
        // ignore
      }
      this.ws = null;
    }
    this.onStateChange?.('disconnected');
  }

  private openSocket(): void {
    if (!this.config || !this.accessToken || this.intentionallyClosed) return;
    if (typeof WebSocket === 'undefined') return;

    this.clearTimers();
    if (this.ws) {
      try {
        this.ws.close();
      } catch {
        // ignore
      }
      this.ws = null;
    }

    const parsed = new URL(this.config.url);
    const scheme = parsed.protocol === 'https:' ? 'wss:' : 'ws:';
    const wsUrl = `${scheme}//${parsed.host}/realtime/v1/websocket?apikey=${encodeURIComponent(this.config.publishableKey)}&vsn=1.0.0`;

    this.onStateChange?.(this.retryDelayMs > 2000 ? 'reconnecting' : 'connecting');

    const socket = new WebSocket(wsUrl);
    this.ws = socket;

    socket.onopen = () => {
      this.retryDelayMs = 2000;
      this.onStateChange?.('connected');
      this.sendJson({
        topic: 'realtime:abacatudo-social',
        event: 'phx_join',
        payload: {
          config: {
            broadcast: { self: false },
            presence: { key: '' },
            postgres_changes: [
              { event: '*', schema: 'public', table: 'workout_checkins' },
              { event: '*', schema: 'public', table: 'shared_results' },
              { event: '*', schema: 'public', table: 'notifications' },
              { event: '*', schema: 'public', table: 'group_challenges' },
              { event: '*', schema: 'public', table: 'workout_meetups' },
            ],
          },
          access_token: this.accessToken,
        },
        ref: String(this.refCounter++),
      });

      this.heartbeatTimer = setInterval(() => {
        if (this.ws?.readyState === WebSocket.OPEN) {
          this.sendJson({
            topic: 'phoenix',
            event: 'heartbeat',
            payload: {},
            ref: String(this.refCounter++),
          });
        }
      }, 25_000);
    };

    socket.onmessage = (event) => {
      try {
        const msg = JSON.parse(String(event.data)) as { event?: string };
        if (msg.event === 'postgres_changes' || msg.event === 'broadcast') {
          this.onSocialEvent();
        }
      } catch {
        // ignore malformed frames
      }
    };

    socket.onclose = () => {
      this.clearHeartbeat();
      this.scheduleReconnect();
    };

    socket.onerror = () => {
      this.clearHeartbeat();
    };
  }

  private sendJson(payload: unknown): void {
    try {
      if (this.ws?.readyState === WebSocket.OPEN) {
        this.ws.send(JSON.stringify(payload));
      }
    } catch {
      // ignore
    }
  }

  private scheduleReconnect(): void {
    if (this.intentionallyClosed) {
      this.onStateChange?.('disconnected');
      return;
    }
    this.onStateChange?.('reconnecting');
    const delay = this.retryDelayMs;
    this.retryDelayMs = Math.min(30_000, this.retryDelayMs * 2);
    this.reconnectTimer = setTimeout(() => {
      this.openSocket();
    }, delay);
  }

  private clearHeartbeat(): void {
    if (this.heartbeatTimer) {
      clearInterval(this.heartbeatTimer);
      this.heartbeatTimer = null;
    }
  }

  private clearTimers(): void {
    this.clearHeartbeat();
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
  }
}
