import { createContext, useContext, useMemo, type ReactNode } from "react";
import { setLocale } from "./format";
import { hi } from "@/i18n/hi";
import { mr } from "@/i18n/mr";
import type { Lang } from "./types";
import { hiInvest, mrInvest } from "@/i18n/investments";

const DICTS: Record<Lang, Record<string, string>> = { en: {}, hi: { ...hi, ...hiInvest }, mr: { ...mr, ...mrInvest } };
export type T = (text: string, vars?: Record<string, string | number>) => string;

/** The English sentence is the key, so a missing translation still shows readable text. */
export function translate(lang: Lang, text: string, vars?: Record<string, string | number>) {
  let s = DICTS[lang][text] ?? text;
  if (vars) for (const [k, v] of Object.entries(vars)) s = s.replaceAll(`{${k}}`, String(v));
  return s;
}

const Ctx = createContext<{ t: T; lang: Lang }>({ t: (s, v) => translate("en", s, v), lang: "en" });

export function LanguageProvider({ lang, children }: { lang: Lang; children: ReactNode }) {
  const value = useMemo(() => {
    setLocale(lang);
    document.documentElement.lang = lang;
    return { lang, t: ((s, v) => translate(lang, s, v)) as T };
  }, [lang]);
  return <Ctx value={value}>{children}</Ctx>;
}
export const useT = () => useContext(Ctx).t;
