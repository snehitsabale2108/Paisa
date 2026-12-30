import type { Session } from "./types";

/** The access token lives only in memory. A page reload gets a new one through the httpOnly refresh cookie. */
let token: string | null = null;
let refreshing: Promise<Session | null> | null = null;
let onLogout = () => {};

export const setToken = (t: string | null) => { token = t; };
export const setLogoutHandler = (fn: () => void) => { onLogout = fn; };

export class ApiError extends Error {
  constructor(public status: number, message: string, public fields: Record<string, string> = {}) { super(message); }
}

export function refreshSession(): Promise<Session | null> {
  refreshing ??= fetch("/api/auth/refresh", { method: "POST" })
    .then(async (r) => {
      if (!r.ok) {
        if (r.status >= 500) throw new ApiError(r.status, "Paisa's server is not answering. Check that the backend is running.");
        return null;
      }
      const s = (await r.json()) as Session;
      token = s.accessToken;
      return s;
    })
    .finally(() => { refreshing = null; });
  return refreshing;
}

async function send(path: string, init: RequestInit, retry = true): Promise<Response> {
  let res: Response;
  try {
    res = await fetch(path, { ...init, headers: { ...init.headers, ...(token ? { Authorization: `Bearer ${token}` } : {}) } });
  } catch {
    throw new ApiError(0, "Paisa's server is not answering. Check that the backend is running.");
  }
  if (res.status === 401 && retry && !path.startsWith("/api/auth/")) {
    if (await refreshSession().catch(() => null)) return send(path, init, false);
    token = null;
    onLogout();
  }
  if (!res.ok) {
    const body = await res.json().catch(() => null);
    throw new ApiError(res.status, body?.message ?? "Paisa's server is not answering. Check that the backend is running.", body?.fields);
  }
  return res;
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const init: RequestInit = { method };
  if (body instanceof FormData) init.body = body;
  else if (body !== undefined) {
    init.body = JSON.stringify(body);
    init.headers = { "Content-Type": "application/json" };
  }
  return (await send(path, init)).json();
}

export const api = {
  get: <T>(path: string) => request<T>("GET", path),
  post: <T>(path: string, body?: unknown) => request<T>("POST", path, body),
  put: <T>(path: string, body: unknown) => request<T>("PUT", path, body),
  del: <T>(path: string, body?: unknown) => request<T>("DELETE", path, body),
  blob: async (path: string) => (await send(path, { method: "GET" })).blob(),
};

export async function download(path: string, filename: string) {
  const url = URL.createObjectURL(await api.blob(path));
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 5000);
}

export function query(params: Record<string, string | number | null | undefined>) {
  const q = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) if (v !== undefined && v !== null && v !== "") q.set(k, String(v));
  const s = q.toString();
  return s ? `?${s}` : "";
}
