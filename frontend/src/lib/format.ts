import type { Lang } from "./types";

let locale = "en-IN";
export const setLocale = (l: Lang) => { locale = l === "en" ? "en-IN" : `${l}-IN-u-nu-latn`; };

export function money(n: number, opts: { sign?: boolean; compact?: boolean } = {}) {
  const digits = Math.abs(n % 1) > 0.004 && !opts.compact ? 2 : 0;
  const text = new Intl.NumberFormat("en-IN", {
    style: "currency", currency: "INR", minimumFractionDigits: digits, maximumFractionDigits: opts.compact ? 1 : digits,
    ...(opts.compact ? { notation: "compact" as const } : {}),
  }).format(Math.abs(n));
  return (n < 0 ? "-" : opts.sign && n > 0 ? "+" : "") + text;
}

/** Local date as 2026-12-30, without the time zone surprise of toISOString. */
export function iso(d = new Date()) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}
export const parseDay = (s: string) => new Date(`${s.slice(0, 10)}T00:00:00`);
export const addDays = (d: Date, n: number) => new Date(d.getFullYear(), d.getMonth(), d.getDate() + n);
export const daysUntil = (s: string) => Math.round((parseDay(s).getTime() - parseDay(iso()).getTime()) / 86_400_000);

export function day(s: string, year = false) {
  return parseDay(s).toLocaleDateString(locale, { day: "numeric", month: "short", ...(year ? { year: "numeric" } : {}) });
}
export const longDay = (s: string) => parseDay(s).toLocaleDateString(locale, { weekday: "long", day: "numeric", month: "long" });
export const monthName = (m: string, short = false) =>
  parseDay(`${m}-01`).toLocaleDateString(locale, short ? { month: "short" } : { month: "long", year: "numeric" });
export const thisMonth = () => iso().slice(0, 7);
export function shiftMonth(m: string, by: number) {
  const [y, mo] = m.split("-").map(Number);
  return iso(new Date(y, mo - 1 + by, 1)).slice(0, 7);
}
