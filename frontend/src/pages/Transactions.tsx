import { Download, Search, Sparkles, Upload, X } from "lucide-react";
import { useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import { openTransaction } from "@/components/TransactionDialog";
import { TransactionRow } from "@/components/TransactionRow";
import { Button } from "@/components/ui/button";
import { Input, Select } from "@/components/ui/field";
import { Card, Empty, Load, PageHead } from "@/components/ui/misc";
import { toast } from "@/components/ui/toast";
import { api, download, query } from "@/lib/api";
import { errorText, useAccounts, useAction, useCategories, useGet } from "@/lib/data";
import { iso, longDay, money, shiftMonth, thisMonth } from "@/lib/format";
import { useT } from "@/lib/i18n";
import type { Transaction, TransactionPage } from "@/lib/types";

const SIZE = 30;
function range(period: string): { from?: string; to?: string } {
  const m = thisMonth();
  const end = (x: string) => { const [y, mo] = x.split("-").map(Number); return iso(new Date(y, mo, 0)); };
  if (period === "this") return { from: `${m}-01`, to: end(m) };
  if (period === "last") return { from: `${shiftMonth(m, -1)}-01`, to: end(shiftMonth(m, -1)) };
  if (period === "3") return { from: `${shiftMonth(m, -2)}-01` };
  if (period === "year") return { from: `${m.slice(0, 4)}-01-01` };
  return {};
}

export default function Transactions() {
  const t = useT();
  const [params, setParams] = useSearchParams();
  const get = (k: string) => params.get(k) ?? "";
  const set = (k: string, v: string) => { const p = new URLSearchParams(params); if (v) p.set(k, v); else p.delete(k); p.delete("page"); setParams(p, { replace: true }); };
  const [search, setSearch] = useState(get("q"));
  useEffect(() => { const id = setTimeout(() => { if (search !== get("q")) set("q", search); }, 300); return () => clearTimeout(id); }, [search]); // eslint-disable-line react-hooks/exhaustive-deps

  const accounts = useAccounts().data ?? [];
  const categories = useCategories();
  const page = Number(get("page")) || 0;
  const filter = { q: get("q"), type: get("type"), accountId: get("accountId"), categoryId: get("categoryId"), ...range(get("period")) };
  const q = useGet<TransactionPage>(`/api/transactions${query({ ...filter, page, size: SIZE })}`);
  const waiting = useGet<TransactionPage>("/api/transactions?categoryId=-1&size=1").data?.total ?? 0;
  const sort = useAction(() => api.post<{ changed: number }>("/api/transactions/categorize-pending"), { done: (r) => t("{n} payments sorted", { n: r.changed }) });
  const filtered = ["q", "type", "accountId", "categoryId", "period"].some((k) => get(k));

  const days = useMemo(() => {
    const m = new Map<string, Transaction[]>();
    q.data?.items.forEach((x) => m.set(x.txnDate, [...(m.get(x.txnDate) ?? []), x]));
    return [...m];
  }, [q.data]);

  return (
    <>
      <PageHead title={t("Transactions")}>
        <Button variant="outline" asChild><Link to="/import"><Upload size={18} /> {t("Import")}</Link></Button>
        <Button variant="outline" onClick={() => download(`/api/transactions/export${query(filter)}`, "paisa-transactions.csv").catch((e) => toast(t(errorText(e)), "bad"))}><Download size={18} /> {t("Export")}</Button>
      </PageHead>

      <div className="mb-4 grid grid-cols-2 gap-2 lg:grid-cols-[1.6fr_1fr_1fr_1fr_1fr]">
        <div className="relative col-span-2 lg:col-span-1"><Search size={18} className="pointer-events-none absolute top-3.5 left-3 text-muted" /><Input type="search" aria-label={t("Search")} placeholder={t("Search name, note or tag")} value={search} onChange={(e) => setSearch(e.target.value)} className="pl-10" /></div>
        <Select aria-label={t("Period")} value={get("period")} onChange={(e) => set("period", e.target.value)}><option value="">{t("Any time")}</option><option value="this">{t("This month")}</option><option value="last">{t("Last month")}</option><option value="3">{t("Last 3 months")}</option><option value="year">{t("This year")}</option></Select>
        <Select aria-label={t("Type")} value={get("type")} onChange={(e) => set("type", e.target.value)}><option value="">{t("All types")}</option><option value="EXPENSE">{t("Spent")}</option><option value="INCOME">{t("Received")}</option><option value="TRANSFER">{t("Moved")}</option></Select>
        <Select aria-label={t("Category")} value={get("categoryId")} onChange={(e) => set("categoryId", e.target.value)}><option value="">{t("All categories")}</option><option value="-1">{t("Uncategorized")}</option>{categories.list.map((c) => <option key={c.id} value={c.id}>{t(c.name)}</option>)}</Select>
        <Select aria-label={t("Account")} value={get("accountId")} onChange={(e) => set("accountId", e.target.value)}><option value="">{t("All accounts")}</option>{accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}</Select>
      </div>

      {waiting > 0 && (
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3 rounded-2xl bg-brand-soft px-4 py-3">
          <p>{t("{n} payments have no category yet.", { n: waiting })}</p>
          <Button size="sm" busy={sort.isPending} onClick={() => sort.mutate(undefined)}><Sparkles size={17} /> {t("Sort them for me")}</Button>
        </div>
      )}

      <Load q={q} height="h-96">{(d) => d.total === 0 ? (
        <Card>{filtered
          ? <Empty title={t("Nothing matches")} text={t("Try another word or remove a filter.")}><Button variant="outline" onClick={() => { setSearch(""); setParams({}); }}><X size={18} /> {t("Clear filters")}</Button></Empty>
          : <Empty title={t("No transactions yet")} text={t("Add your first payment or bring in a bank statement.")}><Button onClick={() => openTransaction()}>{t("Add transaction")}</Button><Button variant="outline" asChild><Link to="/import">{t("Import a statement")}</Link></Button></Empty>}</Card>
      ) : (
        <>
          <p className="mb-3 text-muted">{t("{n} transactions", { n: d.total })}{d.moneyOut > 0 && <>, {t("spent {amount}", { amount: money(d.moneyOut) })}</>}{d.moneyIn > 0 && <>, {t("received {amount}", { amount: money(d.moneyIn) })}</>}</p>
          <Card className="p-3 sm:p-4">
            {days.map(([date, list]) => (
              <section key={date} className="mb-3 last:mb-0">
                <h2 className="border-b px-2 pb-1 font-sans text-base font-medium text-muted">{longDay(date)}</h2>
                {list.map((x) => <TransactionRow key={x.id} x={x} />)}
              </section>
            ))}
          </Card>
          {d.total > SIZE && (
            <div className="mt-4 flex items-center justify-center gap-3">
              <Button variant="outline" disabled={page === 0} onClick={() => { params.set("page", String(page - 1)); setParams(params); window.scrollTo(0, 0); }}>{t("Newer")}</Button>
              <span className="text-muted">{t("Page {a} of {b}", { a: page + 1, b: Math.ceil(d.total / SIZE) })}</span>
              <Button variant="outline" disabled={(page + 1) * SIZE >= d.total} onClick={() => { params.set("page", String(page + 1)); setParams(params); window.scrollTo(0, 0); }}>{t("Older")}</Button>
            </div>
          )}
        </>
      )}</Load>
    </>
  );
}
