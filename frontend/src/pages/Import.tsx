import { FileUp } from "lucide-react";
import { useRef, useState } from "react";
import { Link } from "react-router";
import { lastAccount, rememberAccount } from "@/components/TransactionDialog";
import { Button } from "@/components/ui/button";
import { Field, Input, Select } from "@/components/ui/field";
import { Card, PageHead, Spinner } from "@/components/ui/misc";
import { api } from "@/lib/api";
import { cn } from "@/lib/cn";
import { errorText, useAccounts, useAction, useCategories } from "@/lib/data";
import { day, money } from "@/lib/format";
import { useT } from "@/lib/i18n";
import type { PreviewRow } from "@/lib/types";

type Row = PreviewRow & { keep: boolean; guess: number | null };

export default function ImportPage() {
  const t = useT();
  const accounts = useAccounts().data ?? [];
  const { list } = useCategories();
  const [picked, setPicked] = useState<number | null>(lastAccount());
  const accountId = accounts.some((a) => a.id === picked) ? picked! : (accounts.find((a) => a.type === "BANK") ?? accounts[0])?.id;
  const [file, setFile] = useState<File | null>(null);
  const [password, setPassword] = useState("");
  const [rows, setRows] = useState<Row[] | null>(null);
  const [busy, setBusy] = useState(false);
  const [over, setOver] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState<number | null>(null);
  const input = useRef<HTMLInputElement>(null);

  async function read(f: File | null) {
    if (!f || !accountId) return;
    setFile(f); setBusy(true); setError(null); setSaved(null);
    try {
      const form = new FormData();
      form.append("file", f); form.append("accountId", String(accountId)); form.append("password", password);
      const r = await api.post<PreviewRow[]>("/api/imports/statement", form);
      setRows(r.map((x) => ({ ...x, keep: !x.alreadyAdded, guess: x.categoryId })));
    } catch (e) { setError(errorText(e)); } finally { setBusy(false); if (input.current) input.current.value = ""; }
  }
  const save = useAction((keep: Row[]) => api.post<{ saved: number }>("/api/imports/save", {
    accountId, rows: keep.map(({ date, type, amount, merchant, note, categoryId, guess }) => ({ date, type, amount, merchant: merchant.slice(0, 80), note, categoryId, suggestedCategoryId: guess })),
  }), { after: (r) => { setSaved(r.saved); setRows(null); rememberAccount(accountId!); } });
  const change = (i: number, p: Partial<Row>) => setRows((x) => x!.map((r, n) => (n === i ? { ...r, ...p } : r)));
  const keep = rows?.filter((r) => r.keep) ?? [];
  const locked = error?.includes("password");

  if (rows) {
    const known = rows.filter((r) => r.alreadyAdded).length;
    return (
      <>
        <PageHead title={t("Check before saving")} text={t("{n} payments found in {file}.", { n: rows.length, file: file?.name ?? "" }) + (known ? " " + t("{n} are already in Paisa, so they are switched off.", { n: known }) : "")} />
        <Card className="p-0">
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead className="border-b text-left text-muted"><tr><th className="py-3 pl-4"><input type="checkbox" className="size-5 accent-(--brand)" aria-label={t("Choose all")} checked={keep.length === rows.length} onChange={(e) => setRows(rows.map((r) => ({ ...r, keep: e.target.checked })))} /></th>{["Date", "Name", "Category"].map((h) => <th key={h} className="px-3 py-3 font-medium">{t(h)}</th>)}<th className="py-3 pr-4 text-right font-medium">{t("Amount")}</th></tr></thead>
              <tbody>
                {rows.map((r, i) => (
                  <tr key={i} className={cn("border-b last:border-0", !r.keep && "opacity-50")}>
                    <td className="pl-4"><input type="checkbox" className="size-5 accent-(--brand)" aria-label={r.merchant} checked={r.keep} onChange={(e) => change(i, { keep: e.target.checked })} /></td>
                    <td className="px-3 py-2 whitespace-nowrap">{day(r.date)}</td>
                    <td className="min-w-44 px-3 py-2"><span className="font-medium">{r.merchant}</span><span className="block max-w-xs truncate text-sm text-muted" title={r.note}>{r.note}</span></td>
                    <td className="px-3 py-1.5"><Select aria-label={t("Category")} className="min-h-9 min-w-40 py-1" value={r.categoryId ?? ""} onChange={(e) => change(i, { categoryId: Number(e.target.value) || null })}><option value="">{t("Uncategorized")}</option>{list.filter((c) => c.type === r.type).map((c) => <option key={c.id} value={c.id}>{t(c.name)}</option>)}</Select></td>
                    <td className={cn("num tnum py-2 pr-4 text-right whitespace-nowrap", r.type === "INCOME" && "text-good")}>{r.type === "INCOME" ? "+" : ""}{money(r.amount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
        <div className="sticky bottom-20 mt-4 flex items-center justify-between gap-3 rounded-2xl border bg-surface p-3 shadow-lg lg:bottom-6">
          <Button variant="ghost" onClick={() => setRows(null)}>{t("Cancel")}</Button>
          <Button disabled={!keep.length} busy={save.isPending} onClick={() => save.mutate(keep)}>{t("Save {n} payments", { n: keep.length })}</Button>
        </div>
      </>
    );
  }

  return (
    <>
      <PageHead title={t("Import a statement")} text={t("Download a statement from your bank as CSV, Excel or PDF and drop it here. You check every row before it is saved.")} />
      {saved !== null && <div className="mb-4 flex flex-wrap items-center justify-between gap-3 rounded-2xl bg-good-soft px-4 py-3 text-good"><p className="font-medium">{t("{n} payments saved. Paisa is looking for bills and unusual payments now.", { n: saved })}</p><Button asChild variant="outline" size="sm"><Link to="/transactions">{t("See them")}</Link></Button></div>}
      <Card className="mx-auto max-w-2xl sm:p-7">
        <Field label={t("Which account is it from?")}>{(p) => <Select {...p} value={accountId ?? ""} onChange={(e) => setPicked(Number(e.target.value))}>{accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}</Select>}</Field>
        <button type="button" disabled={busy} onClick={() => input.current?.click()} onDragOver={(e) => { e.preventDefault(); setOver(true); }} onDragLeave={() => setOver(false)} onDrop={(e) => { e.preventDefault(); setOver(false); void read(e.dataTransfer.files[0] ?? null); }}
          className={cn("mt-4 flex min-h-48 w-full flex-col items-center justify-center gap-2 rounded-2xl border-2 border-dashed p-6 text-center", over ? "border-brand bg-brand-soft" : "hover:bg-sunken")}>
          {busy ? <><Spinner size={44} /><span className="text-lg">{t("Reading your statement")}</span></> : <><FileUp size={34} className="text-brand" /><span className="text-lg font-semibold">{t("Choose a file or drop it here")}</span><span className="text-muted">{t("CSV, Excel or PDF, up to 10 MB")}</span></>}
        </button>
        <input ref={input} type="file" accept=".csv,.txt,.xls,.xlsx,.pdf" className="hidden" onChange={(e) => read(e.target.files?.[0] ?? null)} />
        {error && <p role="alert" className="mt-4 rounded-xl bg-bad-soft px-3 py-2 text-bad">{t(error)}</p>}
        <div className="mt-4 flex items-end gap-2">
          <Field className="flex-1" label={t("PDF password, if it has one")} hint={t("Used once to open the file and never stored.")}>{(p) => <Input {...p} type="password" autoComplete="off" value={password} onChange={(e) => setPassword(e.target.value)} />}</Field>
          {locked && file && <Button className="mb-7" onClick={() => read(file)}>{t("Open file")}</Button>}
        </div>
      </Card>
    </>
  );
}
