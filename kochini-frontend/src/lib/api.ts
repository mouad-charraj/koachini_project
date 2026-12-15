// Fetch wrapper for the KOCHINI API (FIT-009 / FIT-011).
// Sends the access token, refreshes it when it expires (one refresh at a time), and turns the
// backend's problem-details errors into ApiError with per-field messages.
import { config } from "./config";
import type { Role, Plan } from "./types";

export interface ApiUser {
  id: string; name: string; email: string; role: Role; plan: Plan; status: string;
  onboarded: boolean; goal?: string | null; level?: string | null; timezone?: string | null;
}
export interface TokenResponse { accessToken: string; refreshToken: string; expiresIn: number; user: ApiUser }

export class ApiError extends Error {
  constructor(public status: number, message: string, public fieldErrors: Record<string, string> = {}) {
    super(message);
  }
}

interface Stored { accessToken: string; refreshToken: string; expiresAt: number; user: ApiUser }
const KEY = "kochini.auth";
const listeners = new Set<(s: Stored | null) => void>();

function load(): Stored | null {
  try { const raw = localStorage.getItem(KEY); return raw ? (JSON.parse(raw) as Stored) : null; } catch { return null; }
}
let current: Stored | null = load();

function save(s: Stored | null) {
  current = s;
  try { if (s) localStorage.setItem(KEY, JSON.stringify(s)); else localStorage.removeItem(KEY); } catch { /* memory only */ }
  listeners.forEach((l) => l(s));
}

export const authStore = {
  get: () => current,
  fromTokens(t: TokenResponse) { save({ accessToken: t.accessToken, refreshToken: t.refreshToken, expiresAt: Date.now() + t.expiresIn * 1000, user: t.user }); },
  setUser(user: ApiUser) { if (current) save({ ...current, user }); },
  clear() { save(null); },
  subscribe(l: (s: Stored | null) => void) { listeners.add(l); return () => { listeners.delete(l); }; },
};

const url = (path: string) => `${config.apiUrl.replace(/\/$/, "")}${path}`;

async function toError(res: Response): Promise<ApiError> {
  let body: { detail?: string; title?: string; errors?: Record<string, string> } = {};
  try { body = await res.json(); } catch { /* not JSON */ }
  const fallback = res.status === 403 ? "You don't have access to this." : res.status === 404 ? "Not found." : `Request failed (${res.status}).`;
  return new ApiError(res.status, body.detail || body.title || fallback, body.errors ?? {});
}

let refreshing: Promise<boolean> | null = null;
function refresh(): Promise<boolean> {
  const s = current;
  if (!s) return Promise.resolve(false);
  refreshing ??= (async () => {
    try {
      const res = await fetch(url("/auth/refresh"), { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ refreshToken: s.refreshToken }) });
      if (!res.ok) { if (res.status === 401) save(null); return false; }
      authStore.fromTokens(await res.json());
      return true;
    } catch {
      return false; // offline: keep the session, the next call will try again
    } finally {
      refreshing = null;
    }
  })();
  return refreshing;
}

type Options = { method?: string; body?: unknown; auth?: boolean };

export async function api<T>(path: string, { method = "GET", body, auth = true }: Options = {}): Promise<T> {
  if (auth && current && current.expiresAt - Date.now() < 30_000) await refresh();
  const send = () => fetch(url(path), {
    method,
    headers: {
      ...(body !== undefined ? { "Content-Type": "application/json" } : {}),
      ...(auth && current ? { Authorization: `Bearer ${current.accessToken}` } : {}),
    },
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  let res: Response;
  try { res = await send(); } catch { throw new ApiError(0, "Can't reach the server. Check your connection and try again."); }
  if (res.status === 401 && auth && current) {
    if (await refresh()) res = await send();
    if (res.status === 401) save(null); // session is over: guards send the user to /login
  }
  if (!res.ok) throw await toError(res);
  return (res.status === 204 ? undefined : await res.json()) as T;
}

export const get = <T>(path: string) => api<T>(path);
export const post = <T>(path: string, body?: unknown, auth = true) => api<T>(path, { method: "POST", body: body ?? {}, auth });
export const put = <T>(path: string, body: unknown) => api<T>(path, { method: "PUT", body });
export const patch = <T>(path: string, body: unknown) => api<T>(path, { method: "PATCH", body });
export const del = (path: string) => api<void>(path, { method: "DELETE" });
