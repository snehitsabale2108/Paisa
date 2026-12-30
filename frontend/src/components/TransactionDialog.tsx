import { Camera, ChevronDown, Sparkles } from "lucide-react";
import { useEffect, useRef, useState, useSyncExternalStore } from "react";
import { api } from "@/lib/api";
import { cn } from "@/lib/cn";
import { errorText, useAccounts, useAction, useCategories } from "@/lib/data";
import { iso } from "@/lib/format";
import { useT } from "@/lib/i18n";
import { money as moneySchema } from "@/lib/schemas";
import type { Reading, Suggestion, Transaction, TransactionInput, TxnType } from "@/lib/types";
import { Coin } from "./Coin";
import { Button } from "./ui/button";
import { Dialog } from "./ui/dialog";
import { Field, Input, Segmented, Select } from "./ui/field";
import { Spinner } from "./ui/misc";
import { toast } from "./ui/toast";

type Start = Partial<Transaction>;
let current: Start | null = null;
const listeners = new Set<() => void>();
const emit = (v: Start | null) => { current = v; listeners.forEach((l) => l()); };
/** Opens the add window from anywhere. Pass a transaction to edit it. */
export const openTransaction = (start: Start = {}) => emit(start);

const LAST = "paisa-last-account";
export const lastAccount = () => { try { return Number(localStorage.getItem(LAST)) || null; } catch { return null; } };
export const rememberAccount = (id: number) => { try { localStorage.setItem(LAST, String(id)); } catch { /* not important */ } };

export function TransactionHost() {
  const t = useT();
  const start = useSyncExternalStore((l) => { listeners.add(l); return () => listeners.delete(l); }, () => current);
  return (
    <Dialog open={!!start} onOpenChange={(o) => !o && emit(null)} title={t(start?.id ? "Edit transaction" : "Add transaction")}>
      {start && <Form key={start.id ?? "new"} start={start} close={() => emit(null)} />}
    </Dialog>
  );
}

/** Waits until typing stops, then asks for a category. */
export function useSuggestion(text: string, type: TxnType, enabled: boolean) {
  const [s, setS] = useState<{ for: string; value: Suggestion }>({ for: "", value: {} });
  const key = `${type}:${text.trim()}`;
  useEffect(() => {
    if (!enabled || type === "TRANSFER" || text.trim().length < 3) return;
    let live = true;
    const timer = setTimeout(() => {
      api.post<Suggestion>("/api/transactions/suggest", { text: text.trim(), type }).then((value) => live && setS({ for: key, value })).catch(() => {});
    }, 350);
    return () => { live = false; clearTimeout(timer); };
  }, [key, enabled]); // eslint-disable-line react-hooks/exhaustive-deps
  return enabled && s.for === key ? s.value : {};
}

function Form({ start, close }: { start: Start; close: () => void }) {
  const t = useT();
  const accounts = useAccounts();
  const categories = useCategories();
  const editing = !!start.id;
  const [type, setType] = useState<TxnType>(start.type ?? "EXPENSE");
  const [amount, setAmount] = useState(start.amount ? String(start.amount) : "");
  const [merchant, setMerchant] = useState(start.merchant ?? "");
  const [picked, setPicked] = useState<number | null>(start.categoryId ?? null);
  const [chosen, setChosen] = useState(!!start.categoryId);
  const [accountId, setAccountId] = useState<number | null>(start.accountId ?? lastAccount());
  const [toAccountId, setTo] = useState<number | null>(start.toAccountId ?? null);
  const [date, setDate] = useState(start.txnDate ?? iso());
  const [note, setNote] = useState(start.note ?? "");
  const [tags, setTags] = useState(start.tags ?? "");
  const [receipt, setReceipt] = useState<string | null>(start.receiptFile ?? null);
  const [more, setMore] = useState(!!(start.note || start.tags));
  const [all, setAll] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [reading, setReading] = useState(false);
  const file = useRef<HTMLInputElement>(null);

  // Keeps asking after a manual choice too, so the server can learn when the two differ.
  const suggestion = useSuggestion(merchant, type, !editing || !chosen);
  const categoryId = chosen ? picked : (suggestion.categoryId ?? null);
  const account = accounts.data?.some((a) => a.id === accountId) ? accountId : (accounts.data?.[0]?.id ?? null);
  const options = categories.list.filter((c) => c.type === type);
  const visible = all ? options : [...options.filter((c) => c.id === categoryId), ...options.filter((c) => c.id !== categoryId)].slice(0, 8);

  const save = useAction((body: TransactionInput) => (editing ? api.put<Transaction>(`/api/transactions/${start.id}`, body) : api.post<Transaction>("/api/transactions", body)), {
    quiet: true,
    done: () => t(editing ? "Changes saved" : "Transaction added"),
    after: () => { if (account) rememberAccount(account); close(); },
  });
  const remove = useAction(() => api.del(`/api/transactions/${start.id}`), { done: "Transaction deleted", after: close });

  function submit(e: React.FormEvent) {
    e.preventDefault();
    const a = moneySchema.safeParse(amount);
    if (!a.success) return setError("Enter an amount above zero.");
    if (!account) return setError("Add an account first.");
    if (type === "TRANSFER" && (!toAccountId || toAccountId === account)) return setError("Choose two different accounts.");
    setError(null);
    save.mutate({
      type, amount: a.data, txnDate: date, accountId: account, toAccountId: type === "TRANSFER" ? toAccountId : null, categoryId: type === "TRANSFER" ? null : categoryId,
      suggestedCategoryId: type === "TRANSFER" ? null : (suggestion.categoryId ?? null), merchant, note, tags, receiptFile: receipt,
    }, { onError: (x) => setError(errorText(x)) });
  }

  async function scan(f?: File) {
    if (!f) return;
    setReading(true);
    setError(null);
    try {
      const form = new FormData();
      form.append("file", f);
      const r = await api.post<Reading>("/api/receipts", form);
      setReceipt(r.receiptFile);
      if (r.amount) setAmount(String(r.amount));
      if (r.merchant) setMerchant(r.merchant);
      if (r.date) setDate(r.date);
      if (r.categoryId) { setPicked(r.categoryId); setChosen(true); }
      toast(t(r.amount ? "Receipt read. Check the details before saving." : "The total was not clear. Type the amount."));
    } catch (e) {
      setError(errorText(e));
    } finally {
      setReading(false);
      if (file.current) file.current.value = "";
    }
  }

  const accountOptions = accounts.data?.map((a) => <option key={a.id} value={a.id}>{a.name}</option>);
  return (
    <form onSubmit={submit} noValidate className="space-y-4">
      <Segmented label={t("Type")} value={type} onChange={(v) => { setType(v); setPicked(null); setChosen(false); }}
        options={[{ value: "EXPENSE", label: t("Spent") }, { value: "INCOME", label: t("Received") }, { value: "TRANSFER", label: t("Moved") }]} />

      <div className="flex items-center gap-2 border-b-2 border-line pb-1 focus-within:border-brand">
        <label htmlFor="amount" className="num text-4xl text-muted">₹<span className="sr-only">{t("Amount")}</span></label>
        <input id="amount" autoFocus={!editing} inputMode="decimal" autoComplete="off" placeholder="0" value={amount} onChange={(e) => { setAmount(e.target.value); setError(null); }}
          className="num w-full min-w-0 bg-transparent text-4xl placeholder:text-muted/40 focus-visible:outline-none" />
        {!editing && type === "EXPENSE" && (
          <>
            <input ref={file} type="file" accept="image/jpeg,image/png,image/webp" className="hidden" onChange={(e) => scan(e.target.files?.[0])} />
            <Button variant="outline" size="sm" disabled={reading} onClick={() => file.current?.click()}>{reading ? <Spinner size={18} /> : <Camera size={18} />} {t(reading ? "Reading" : "Scan receipt")}</Button>
          </>
        )}
      </div>

      {type !== "TRANSFER" && (
        <>
          <Field label={t(type === "EXPENSE" ? "Paid to" : "Received from")}>
            {(p) => <Input {...p} value={merchant} maxLength={80} autoComplete="off" placeholder={t(type === "EXPENSE" ? "Swiggy, DMart, landlord" : "Company, client, friend")} onChange={(e) => setMerchant(e.target.value)} />}
          </Field>
          <fieldset>
            <legend className="mb-1 flex w-full items-center justify-between font-medium">
              {t("Category")}
              {!chosen && suggestion.categoryId && <span className="flex items-center gap-1 text-[0.95rem] font-normal text-muted"><Sparkles size={15} /> {t(suggestion.source === "learned" ? "Remembered from last time" : "Suggested")}</span>}
            </legend>
            <div className="grid grid-cols-4 gap-1">
              {visible.map((c) => (
                <button key={c.id} type="button" aria-pressed={categoryId === c.id} onClick={() => { setPicked(c.id); setChosen(true); }}
                  className={cn("flex flex-col items-center gap-1 rounded-xl px-1 py-2 text-center text-sm leading-tight", categoryId === c.id ? "bg-brand-soft font-semibold ring-2 ring-brand" : "hover:bg-sunken")}>
                  <Coin icon={c.icon} color={c.color} seed={c.id} size={38} /> {t(c.name)}
                </button>
              ))}
            </div>
            {options.length > 8 && <button type="button" onClick={() => setAll(!all)} className="mt-1 flex min-h-9 items-center gap-1 font-medium text-brand">{t(all ? "Show fewer" : "All categories")} <ChevronDown size={17} className={cn(all && "rotate-180")} /></button>}
          </fieldset>
        </>
      )}

      <div className="grid grid-cols-2 gap-3">
        <Field label={t(type === "TRANSFER" ? "From" : "Account")}>{(p) => <Select {...p} value={account ?? ""} onChange={(e) => setAccountId(Number(e.target.value))}>{accountOptions}</Select>}</Field>
        {type === "TRANSFER"
          ? <Field label={t("To")}>{(p) => <Select {...p} value={toAccountId ?? ""} onChange={(e) => setTo(Number(e.target.value) || null)}><option value="">{t("Choose")}</option>{accountOptions}</Select>}</Field>
          : <Field label={t("Date")}>{(p) => <Input {...p} type="date" max={iso()} value={date} onChange={(e) => setDate(e.target.value)} />}</Field>}
        {type === "TRANSFER" && <Field label={t("Date")} className="col-span-2">{(p) => <Input {...p} type="date" max={iso()} value={date} onChange={(e) => setDate(e.target.value)} />}</Field>}
      </div>

      {more ? (
        <div className="grid grid-cols-2 gap-3">
          <Field label={t("Note")}>{(p) => <Input {...p} value={note} maxLength={250} onChange={(e) => setNote(e.target.value)} />}</Field>
          <Field label={t("Tags")}>{(p) => <Input {...p} value={tags} maxLength={160} placeholder={t("office, trip")} onChange={(e) => setTags(e.target.value)} />}</Field>
        </div>
      ) : <button type="button" onClick={() => setMore(true)} className="font-medium text-brand">{t("Add a note or tags")}</button>}

      {receipt && <ReceiptLink name={receipt} />}
      {error && <p role="alert" className="rounded-xl bg-bad-soft px-3 py-2 text-bad">{t(error)}</p>}
      <div className="flex gap-2">
        {editing && <Button variant="danger" busy={remove.isPending} onClick={() => remove.mutate(undefined)}>{t("Delete")}</Button>}
        <Button type="submit" busy={save.isPending} className="flex-1">{t(editing ? "Save changes" : "Add transaction")}</Button>
      </div>
    </form>
  );
}

function ReceiptLink({ name }: { name: string }) {
  const t = useT();
  const [url, setUrl] = useState<string | null>(null);
  useEffect(() => {
    let made: string | null = null;
    api.blob(`/api/receipts/${name}`).then((b) => { made = URL.createObjectURL(b); setUrl(made); }).catch(() => {});
    return () => { if (made) URL.revokeObjectURL(made); };
  }, [name]);
  if (!url) return null;
  return <a href={url} target="_blank" rel="noreferrer" className="flex items-center gap-3 rounded-xl border p-2 hover:bg-sunken"><img src={url} alt="" className="h-14 w-11 rounded object-cover" /> {t("Receipt photo")}</a>;
}
