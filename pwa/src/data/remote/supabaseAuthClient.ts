import type { AuthSessionRecord } from '../../domain/models';
import { getSupabaseConfig, type SupabaseRuntimeConfig } from './supabaseConfig';

export type RemoteErrorKind =
  | 'OFFLINE'
  | 'UNAUTHORIZED'
  | 'NOT_FOUND'
  | 'INVALID_CREDENTIALS'
  | 'CONFLICT'
  | 'VALIDATION'
  | 'SERVER'
  | 'PARSE'
  | 'UNKNOWN';

export type RemoteResult<T> =
  | { ok: true; data: T }
  | { ok: false; kind: RemoteErrorKind; message: string; status?: number; rawBody?: string };

export interface FitAuthOutcome {
  session: AuthSessionRecord;
  requiresEmailConfirmation: boolean;
}

export interface RawHttpResponse {
  ok: boolean;
  status: number;
  bodyText: string;
  isNetworkError?: boolean;
}

function nowEpochSec(): number {
  return Math.floor(Date.now() / 1000);
}

function isBrowserOnline(): boolean {
  return typeof navigator === 'undefined' ? true : navigator.onLine !== false;
}

function extractErrorMessage(bodyText: string, fallback: string): string {
  if (!bodyText) return fallback;
  try {
    const parsed = JSON.parse(bodyText) as Record<string, unknown>;
    const msg = parsed.msg ?? parsed.error_description ?? parsed.message ?? parsed.error;
    if (typeof msg === 'string' && msg.trim()) return msg.trim();
  } catch {
    // plain text
  }
  return fallback;
}

function mapHttpError(status: number, bodyText: string): RemoteResult<never> {
  const msg = extractErrorMessage(bodyText, `Erro de comunicação (${status}).`);
  if (status === 401 || status === 403) {
    return { ok: false, kind: 'UNAUTHORIZED', message: msg, status, rawBody: bodyText };
  }
  if (status === 404) {
    return { ok: false, kind: 'NOT_FOUND', message: msg, status, rawBody: bodyText };
  }
  if (status === 409) {
    return { ok: false, kind: 'CONFLICT', message: msg, status, rawBody: bodyText };
  }
  if (status === 400 || status === 422) {
    const lower = msg.toLowerCase();
    const kind: RemoteErrorKind =
      lower.includes('invalid login') || lower.includes('invalid_grant') ? 'INVALID_CREDENTIALS' : 'VALIDATION';
    return { ok: false, kind, message: msg, status, rawBody: bodyText };
  }
  if (status >= 500) {
    return { ok: false, kind: 'SERVER', message: msg, status, rawBody: bodyText };
  }
  return { ok: false, kind: 'UNKNOWN', message: msg, status, rawBody: bodyText };
}

export class SupabaseAuthClient {
  private readonly config: SupabaseRuntimeConfig;
  private readonly getSession: () => AuthSessionRecord | null;
  private readonly onSessionUpdated: (session: AuthSessionRecord) => void | Promise<void>;
  private readonly onSessionCleared: () => void | Promise<void>;
  private readonly fetchImpl: typeof fetch;
  private refreshInFlight: Promise<AuthSessionRecord | null> | null = null;

  constructor(options: {
    config?: SupabaseRuntimeConfig;
    getSession: () => AuthSessionRecord | null;
    onSessionUpdated: (session: AuthSessionRecord) => void | Promise<void>;
    onSessionCleared: () => void | Promise<void>;
    fetchImpl?: typeof fetch;
  }) {
    this.config = options.config ?? getSupabaseConfig();
    this.getSession = options.getSession;
    this.onSessionUpdated = options.onSessionUpdated;
    this.onSessionCleared = options.onSessionCleared;
    this.fetchImpl = options.fetchImpl ?? ((input, init) => globalThis.fetch(input, init));
  }

  getConfig(): SupabaseRuntimeConfig {
    return this.config;
  }

  async signUp(email: string, password: string, displayName: string): Promise<RemoteResult<FitAuthOutcome>> {
    if (!isBrowserOnline()) {
      return { ok: false, kind: 'OFFLINE', message: 'Sem conexão com a internet.' };
    }
    const cleanEmail = email.trim().toLowerCase();
    const cleanName = displayName.trim();

    const raw = await this.rawFetch(`${this.config.url}/auth/v1/signup`, {
      method: 'POST',
      headers: {
        apikey: this.config.publishableKey,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        email: cleanEmail,
        password,
        data: { display_name: cleanName },
      }),
    });
    if (raw.isNetworkError) {
      return { ok: false, kind: 'OFFLINE', message: 'Sem conexão com o servidor.' };
    }
    if (!raw.ok) return mapHttpError(raw.status, raw.bodyText);

    try {
      const root = JSON.parse(raw.bodyText) as Record<string, unknown>;
      const accessToken = typeof root.access_token === 'string' ? root.access_token : '';
      const refreshToken = typeof root.refresh_token === 'string' ? root.refresh_token : '';
      const expiresIn = typeof root.expires_in === 'number' ? root.expires_in : 3600;
      const expiresAt = typeof root.expires_at === 'number' ? root.expires_at : nowEpochSec() + expiresIn;
      const userObj = (root.user as Record<string, unknown> | undefined) ?? root;
      const userId = typeof userObj.id === 'string' ? userObj.id : '';
      const userEmail = (typeof userObj.email === 'string' && userObj.email) || cleanEmail;
      const meta = (userObj.user_metadata as Record<string, unknown> | undefined) ?? {};
      const resolvedName = (typeof meta.display_name === 'string' && meta.display_name) || cleanName;

      if (accessToken && userId) {
        const session: AuthSessionRecord = {
          id: 'active',
          accessToken,
          refreshToken,
          expiresAtEpochSec: expiresAt,
          userId,
          email: userEmail,
          displayName: resolvedName,
        };
        await this.onSessionUpdated(session);
        if (cleanName) {
          void this.rawFetch(`${this.config.url}/rest/v1/rpc/ensure_my_profile`, {
            method: 'POST',
            headers: {
              apikey: this.config.publishableKey,
              Authorization: `Bearer ${accessToken}`,
              'Content-Type': 'application/json',
            },
            body: JSON.stringify({ p_display_name: cleanName }),
          });
        }
        return { ok: true, data: { session, requiresEmailConfirmation: false } };
      }
      if (userId) {
        return {
          ok: true,
          data: {
            session: {
              id: 'active',
              accessToken: '',
              refreshToken: '',
              expiresAtEpochSec: 0,
              userId,
              email: userEmail,
              displayName: resolvedName,
            },
            requiresEmailConfirmation: true,
          },
        };
      }
      return { ok: false, kind: 'PARSE', message: 'Resposta inesperada do cadastro.' };
    } catch {
      return { ok: false, kind: 'PARSE', message: 'Não foi possível ler a resposta do cadastro.' };
    }
  }

  async signIn(email: string, password: string): Promise<RemoteResult<AuthSessionRecord>> {
    if (!isBrowserOnline()) {
      return { ok: false, kind: 'OFFLINE', message: 'Sem conexão com a internet.' };
    }
    const cleanEmail = email.trim().toLowerCase();
    const raw = await this.rawFetch(`${this.config.url}/auth/v1/token?grant_type=password`, {
      method: 'POST',
      headers: {
        apikey: this.config.publishableKey,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ email: cleanEmail, password }),
    });
    if (raw.isNetworkError) {
      return { ok: false, kind: 'OFFLINE', message: 'Sem conexão com o servidor.' };
    }
    if (!raw.ok) return mapHttpError(raw.status, raw.bodyText);

    const parsed = this.parseTokenSession(raw.bodyText, cleanEmail);
    if (!parsed.ok) return parsed;
    await this.onSessionUpdated(parsed.data);
    return parsed;
  }

  async sendPasswordRecovery(email: string): Promise<RemoteResult<void>> {
    if (!isBrowserOnline()) {
      return { ok: false, kind: 'OFFLINE', message: 'Sem conexão com a internet.' };
    }
    const raw = await this.rawFetch(`${this.config.url}/auth/v1/recover`, {
      method: 'POST',
      headers: {
        apikey: this.config.publishableKey,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ email: email.trim().toLowerCase() }),
    });
    if (raw.isNetworkError) {
      return { ok: false, kind: 'OFFLINE', message: 'Sem conexão com o servidor.' };
    }
    if (!raw.ok) return mapHttpError(raw.status, raw.bodyText);
    return { ok: true, data: undefined };
  }

  async resendConfirmation(email: string): Promise<RemoteResult<void>> {
    if (!isBrowserOnline()) {
      return { ok: false, kind: 'OFFLINE', message: 'Sem conexão com a internet.' };
    }
    const raw = await this.rawFetch(`${this.config.url}/auth/v1/resend`, {
      method: 'POST',
      headers: {
        apikey: this.config.publishableKey,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ type: 'signup', email: email.trim().toLowerCase() }),
    });
    if (raw.isNetworkError) {
      return { ok: false, kind: 'OFFLINE', message: 'Sem conexão com o servidor.' };
    }
    if (!raw.ok) return mapHttpError(raw.status, raw.bodyText);
    return { ok: true, data: undefined };
  }

  async signOut(): Promise<void> {
    const sess = this.getSession();
    if (sess?.accessToken && isBrowserOnline()) {
      await this.rawFetch(`${this.config.url}/auth/v1/logout`, {
        method: 'POST',
        headers: {
          apikey: this.config.publishableKey,
          Authorization: `Bearer ${sess.accessToken}`,
        },
      });
    }
    await this.onSessionCleared();
  }

  /** Mutex single-flight para renovar JWT expirado sem deslogar em erros offline. */
  async refreshSession(minRemainingSec = 60): Promise<AuthSessionRecord | null> {
    const current = this.getSession();
    if (!current || !current.refreshToken) return null;
    if (minRemainingSec > 0 && current.expiresAtEpochSec - nowEpochSec() > minRemainingSec) {
      return current;
    }
    if (!isBrowserOnline()) return null;

    if (!this.refreshInFlight) {
      this.refreshInFlight = this.performRefresh(current).finally(() => {
        this.refreshInFlight = null;
      });
    }
    return this.refreshInFlight;
  }

  private async performRefresh(current: AuthSessionRecord): Promise<AuthSessionRecord | null> {
    const raw = await this.rawFetch(`${this.config.url}/auth/v1/token?grant_type=refresh_token`, {
      method: 'POST',
      headers: {
        apikey: this.config.publishableKey,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ refresh_token: current.refreshToken }),
    });
    // Sem rede ou erro 5xx: mantém sessão intacta (nunca desloga offline na academia)
    if (raw.isNetworkError || raw.status >= 500 || !raw.ok) {
      return null;
    }
    const parsed = this.parseTokenSession(raw.bodyText, current.email, current.displayName);
    if (!parsed.ok) return null;
    await this.onSessionUpdated(parsed.data);
    return parsed.data;
  }

  async authenticatedRaw(
    path: string,
    init: {
      method?: string;
      headers?: Record<string, string>;
      body?: BodyInit | null;
    } = {},
  ): Promise<RawHttpResponse> {
    const session = this.getSession();
    if (!session || !session.accessToken) {
      return { ok: false, status: 401, bodyText: '{"message":"Sessão não autenticada"}' };
    }
    if (!isBrowserOnline()) {
      return { ok: false, status: 0, bodyText: '', isNetworkError: true };
    }

    const activeSession =
      session.expiresAtEpochSec - nowEpochSec() <= 60 ? (await this.refreshSession(60)) ?? session : session;

    const url = `${this.config.url}${path.startsWith('/') ? path : `/${path}`}`;
    const doRequest = (token: string) =>
      this.rawFetch(url, {
        method: init.method ?? 'GET',
        headers: {
          apikey: this.config.publishableKey,
          Authorization: `Bearer ${token}`,
          ...(init.headers ?? {}),
        },
        body: init.body,
      });

    let res = await doRequest(activeSession.accessToken);
    if (res.status === 401) {
      const refreshed = await this.refreshSession(0);
      if (refreshed?.accessToken) {
        res = await doRequest(refreshed.accessToken);
      }
    }
    return res;
  }

  async authenticatedJson<T>(
    path: string,
    init: {
      method?: string;
      headers?: Record<string, string>;
      body?: string;
    } = {},
  ): Promise<RemoteResult<T>> {
    const headers: Record<string, string> = { ...(init.headers ?? {}) };
    if (init.body !== undefined && !headers['Content-Type']) {
      headers['Content-Type'] = 'application/json';
    }
    const raw = await this.authenticatedRaw(path, { ...init, headers });
    if (raw.isNetworkError) {
      return { ok: false, kind: 'OFFLINE', message: 'Sem conexão com a internet.' };
    }
    if (!raw.ok) return mapHttpError(raw.status, raw.bodyText);
    if (!raw.bodyText.trim()) {
      return { ok: true, data: undefined as T };
    }
    try {
      return { ok: true, data: JSON.parse(raw.bodyText) as T };
    } catch {
      return { ok: false, kind: 'PARSE', message: 'Resposta inválida do servidor.' };
    }
  }

  async authenticatedGetBytes(path: string): Promise<RemoteResult<Blob>> {
    const session = this.getSession();
    if (!session?.accessToken) {
      return { ok: false, kind: 'UNAUTHORIZED', message: 'Sessão não autenticada.' };
    }
    if (!isBrowserOnline()) {
      return { ok: false, kind: 'OFFLINE', message: 'Sem conexão com a internet.' };
    }
    const url = `${this.config.url}${path.startsWith('/') ? path : `/${path}`}`;
    const execute = async (token: string): Promise<Response | null> => {
      try {
        return await this.fetchImpl(url, {
          method: 'GET',
          headers: {
            apikey: this.config.publishableKey,
            Authorization: `Bearer ${token}`,
          },
        });
      } catch {
        return null;
      }
    };

    let response = await execute(session.accessToken);
    if (response?.status === 401) {
      const refreshed = await this.refreshSession(0);
      if (refreshed?.accessToken) {
        response = await execute(refreshed.accessToken);
      }
    }
    if (!response) {
      return { ok: false, kind: 'OFFLINE', message: 'Falha de rede ao baixar arquivo.' };
    }
    if (!response.ok) {
      const text = await response.text().catch(() => '');
      return mapHttpError(response.status, text);
    }
    return { ok: true, data: await response.blob() };
  }

  async authenticatedBinary(
    path: string,
    body: Blob | ArrayBuffer | string,
    contentType: string,
    extraHeaders: Record<string, string> = {},
  ): Promise<RemoteResult<void>> {
    const raw = await this.authenticatedRaw(path, {
      method: 'POST',
      headers: {
        'Content-Type': contentType,
        ...extraHeaders,
      },
      body,
    });
    if (raw.isNetworkError) {
      return { ok: false, kind: 'OFFLINE', message: 'Sem conexão com a internet.' };
    }
    if (!raw.ok) return mapHttpError(raw.status, raw.bodyText);
    return { ok: true, data: undefined };
  }

  private parseTokenSession(
    bodyText: string,
    fallbackEmail: string,
    fallbackName = '',
  ): RemoteResult<AuthSessionRecord> {
    try {
      const dto = JSON.parse(bodyText) as {
        access_token?: string;
        refresh_token?: string;
        expires_in?: number;
        expires_at?: number;
        user?: {
          id?: string;
          email?: string;
          user_metadata?: { display_name?: string };
        };
      };
      if (!dto.access_token || !dto.refresh_token || !dto.user?.id) {
        return { ok: false, kind: 'PARSE', message: 'Token de sessão incompleto.' };
      }
      return {
        ok: true,
        data: {
          id: 'active',
          accessToken: dto.access_token,
          refreshToken: dto.refresh_token,
          expiresAtEpochSec: dto.expires_at ?? nowEpochSec() + (dto.expires_in ?? 3600),
          userId: dto.user.id,
          email: dto.user.email || fallbackEmail,
          displayName: dto.user.user_metadata?.display_name || fallbackName,
        },
      };
    } catch {
      return { ok: false, kind: 'PARSE', message: 'Falha ao ler token de autenticação.' };
    }
  }

  private async rawFetch(url: string, init: RequestInit): Promise<RawHttpResponse> {
    try {
      const res = await this.fetchImpl(url, init);
      const bodyText = await res.text().catch(() => '');
      return { ok: res.ok, status: res.status, bodyText };
    } catch {
      return { ok: false, status: 0, bodyText: '', isNetworkError: true };
    }
  }
}
