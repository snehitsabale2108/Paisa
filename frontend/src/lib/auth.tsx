import { useQueryClient } from "@tanstack/react-query";
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { api, refreshSession, setLogoutHandler, setToken } from "./api";
import { LanguageProvider } from "./i18n";
import type { Lang, Session, User } from "./types";

interface Auth {
  user: User | null; ready: boolean; offline: boolean; retry: () => void; lang: Lang; setLang: (l: Lang) => void;
  start: (s: Session) => void; setUser: (u: User) => void; logout: () => Promise<void>;
}
const Ctx = createContext<Auth>(null!);
export const useAuth = () => useContext(Ctx);

/** Everyone shares the sample account, so its language is kept on each device and not in the profile. */
const DEMO = "demo@paisa.app";
const savedLang = (): Lang => {
  try { const l = localStorage.getItem("paisa-lang"); return l === "hi" || l === "mr" ? l : "en"; } catch { return "en"; }
};

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [user, setUserState] = useState<User | null>(null);
  const [ready, setReady] = useState(false);
  const [offline, setOffline] = useState(false);
  const [lang, setLangState] = useState<Lang>(savedLang);

  const picked = useRef<Lang | null>(null); // chosen on the login page, so it wins over the saved profile

  const applyLang = useCallback((l: Lang) => {
    try { localStorage.setItem("paisa-lang", l); } catch { /* the choice lasts until reload */ }
    setLangState(l);
  }, []);
  const setLang = useCallback((l: Lang) => { picked.current = l; applyLang(l); }, [applyLang]);
  const setUser = useCallback((u: User) => { setUserState(u); applyLang(u.language); }, [applyLang]);
  const start = useCallback((s: Session) => {
    queryClient.clear();
    setToken(s.accessToken);
    const language = picked.current ?? s.user.language;
    picked.current = null;
    setUser({ ...s.user, language });
    if (language !== s.user.language && s.user.email !== DEMO) void api.put("/api/me", { name: s.user.name, language, emailReminders: s.user.emailReminders }).catch(() => {});
  }, [queryClient, setUser]);
  const retry = useCallback(() => {
    setOffline(false);
    refreshSession().then((s) => {
      if (s) setUser(s.user.email === DEMO ? { ...s.user, language: savedLang() } : s.user);
      setReady(true);
    }).catch(() => setOffline(true));
  }, [setUser]);

  useEffect(() => {
    setLogoutHandler(() => { setUserState(null); queryClient.clear(); });
    retry();
  }, [retry, queryClient]);

  const logout = useCallback(async () => {
    await api.post("/api/auth/logout").catch(() => {});
    setToken(null);
    setUserState(null);
    queryClient.clear();
  }, [queryClient]);

  const value = useMemo(() => ({ user, ready, offline, retry, lang, setLang, start, setUser, logout }), [user, ready, offline, retry, lang, setLang, start, setUser, logout]);
  return <Ctx value={value}><LanguageProvider lang={lang}>{children}</LanguageProvider></Ctx>;
}
