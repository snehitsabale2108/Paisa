import { addDays, iso } from "./format";

export interface QuickEntry { amount: number; type: "EXPENSE" | "INCOME"; merchant: string; date: string }

const MONTHS = ["jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"];
const DAYS = ["sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday"];
const INCOME = /\b(salary|received|got|refund|cashback|income|earned|stipend|interest|sold)\b/i;

/** Reads a short message such as "250 swiggy yesterday" or "salary 50000 on 1 dec". Returns null until there is an amount. */
export function parseQuick(text: string, today = new Date()): QuickEntry | null {
  let t = ` ${text.trim()} `;
  let date = today;
  const take = (re: RegExp, use: (m: RegExpMatchArray) => Date | null) => {
    const m = t.match(re);
    const d = m && use(m);
    if (!m || !d) return false;
    date = d;
    t = t.replace(m[0], " ");
    return true;
  };
  // Without a year, a date that has not happened yet means last year.
  const past = (d: Date, hasYear = false) => (!hasYear && d > today ? new Date(d.getFullYear() - 1, d.getMonth(), d.getDate()) : d);
  const year = (y?: string) => (y ? (y.length === 2 ? 2000 + Number(y) : Number(y)) : today.getFullYear());

  void (
    take(/\s(?:day before yesterday)\s/i, () => addDays(today, -2)) ||
    take(/\s(?:yesterday)\s/i, () => addDays(today, -1)) ||
    take(/\s(?:today)\s/i, () => today) ||
    take(/\s(\d{1,2}) days? ago\s/i, (m) => addDays(today, -Number(m[1]))) ||
    take(/\s(?:on\s+)?(\d{1,2})[/-](\d{1,2})(?:[/-](\d{4}|\d{2}))?\s/i, (m) =>
      +m[2] >= 1 && +m[2] <= 12 && +m[1] >= 1 && +m[1] <= 31 ? past(new Date(year(m[3]), +m[2] - 1, +m[1]), !!m[3]) : null) ||
    take(/\s(?:on\s+)?(\d{1,2})(?:st|nd|rd|th)?\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*(?:\s+(20\d\d))?\s/i, (m) =>
      past(new Date(year(m[3]), MONTHS.indexOf(m[2].toLowerCase()), +m[1]), !!m[3])) ||
    take(/\s(?:on\s+|last\s+)(sunday|monday|tuesday|wednesday|thursday|friday|saturday)\s/i, (m) => {
      const back = (today.getDay() - DAYS.indexOf(m[1].toLowerCase()) + 7) % 7 || 7;
      return addDays(today, -back);
    })
  );

  const a = t.match(/(\+)?\s*(?:₹|rs\.?|inr)?\s*(\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)\s*(k|lakh|rs|rupees|\/-)?(?![\w.])/i);
  if (!a) return null;
  const unit = a[3]?.toLowerCase();
  const amount = Math.round(Number(a[2].replace(/,/g, "")) * (unit === "k" ? 1000 : unit === "lakh" ? 100000 : 1) * 100) / 100;
  if (!(amount > 0)) return null;
  t = t.replace(a[0], " ");
  const type = a[1] || INCOME.test(t) ? "INCOME" : "EXPENSE";
  const merchant = t
    .replace(/\b(spent|paid|pay|received|got|bought|gave)\b/gi, " ")
    .replace(/^\s*(?:(?:for|on|to|at|from|in)\s+)+/i, " ")
    .replace(/(?:\s+(?:for|on|to|at|from|in))+\s*$/i, " ")
    .replace(/\s+/g, " ")
    .trim();
  return { amount, type, merchant: merchant.charAt(0).toUpperCase() + merchant.slice(1), date: iso(date) };
}
