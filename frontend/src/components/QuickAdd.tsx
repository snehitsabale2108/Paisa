import { CornerDownLeft } from "lucide-react";
import { useMemo, useState } from "react";
import { api } from "@/lib/api";
import { useAccounts, useAction, useCategories } from "@/lib/data";
import { day, iso, money } from "@/lib/format";
import { useT } from "@/lib/i18n";
import { parseQuick } from "@/lib/quickAdd";
import type { Transaction, TransactionInput } from "@/lib/types";
import { Coin } from "./Coin";
import { lastAccount, openTransaction, useSuggestion } from "./TransactionDialog";
import { toast } from "./ui/toast";

/** Type a payment the way you would message it. The line below shows how it was understood before anything is saved. */
export function QuickAdd({ recent }: { recent: Transaction[] }) {
  const t = useT();
  const [text, setText] = useState("");
  const entry = useMemo(() => parseQuick(text), [text]);
  const { byId } = useCategories();
  const accounts = useAccounts().data;
  const suggestion = useSuggestion(entry?.merchant ?? "", entry?.type ?? "EXPENSE", !!entry?.merchant);
  const category = suggestion.categoryId ? byId.get(suggestion.categoryId) : undefined;
  const add = useAction((b: TransactionInput) => api.post<Transaction>("/api/transactions", b), {
    after: (r) => { setText(""); toast(t("{amount} added", { amount: money(r.amount) }), "good", { label: t("Edit"), run: () => openTransaction(r) }); },
  });
  const accountId = accounts?.find((a) => a.id === lastAccount())?.id ?? accounts?.[0]?.id;

  const again = [...new Map(recent.filter((x) => x.type === "EXPENSE" && x.merchant && x.source !== "BILL").map((x) => [x.merchant!, x])).values()].slice(0, 4);

  return (
    <form className="flex h-full flex-col" onSubmit={(e) => {
      e.preventDefault();
      if (!entry || !accountId || add.isPending) return;
      add.mutate({ type: entry.type, amount: entry.amount, txnDate: entry.date, accountId, merchant: entry.merchant, categoryId: category?.id ?? null, suggestedCategoryId: category?.id ?? null });
    }}>
      <label htmlFor="quick" className="font-display text-lg font-bold">{t("Add by typing")}</label>
      <p className="mb-3 text-muted">{t("Write it like a message.")}</p>
      <div className="relative">
        <input id="quick" value={text} onChange={(e) => setText(e.target.value)} autoComplete="off" enterKeyHint="send" placeholder={t("250 swiggy yesterday")}
          className="min-h-12 w-full rounded-xl border-2 border-line bg-ground px-3 pr-14 text-lg placeholder:text-muted/60 focus:border-brand focus-visible:outline-none" />
        <button type="submit" disabled={!entry || add.isPending} aria-label={t("Add")} className="absolute top-1.5 right-1.5 grid size-9 place-items-center rounded-lg bg-marigold text-marigold-ink disabled:opacity-35"><CornerDownLeft size={18} /></button>
      </div>
      {!text && again.length > 0 && (
        <div className="mt-4">
          <p className="mb-2 text-muted">{t("Or pay again")}</p>
          <div className="flex flex-wrap gap-2">{again.map((x) => <button key={x.id} type="button" onClick={() => { setText(`${x.amount} ${x.merchant}`); document.getElementById("quick")?.focus(); }} className="min-h-9 rounded-full border px-3 hover:bg-sunken">{x.merchant} <span className="num">{money(x.amount)}</span></button>)}</div>
        </div>
      )}
      <div className="mt-3 flex min-h-16 items-center gap-3" aria-live="polite">
        {entry ? (
          <>
            <Coin icon={category?.icon ?? "tag"} color={category?.color} seed={category?.id} />
            <p><span className="num text-lg">{entry.type === "INCOME" ? "+" : ""}{money(entry.amount)}</span> {entry.merchant}<br />
              <span className="text-muted">{category ? t(category.name) : t("No category yet")}, {entry.date === iso() ? t("today") : day(entry.date)}</span></p>
          </>
        ) : <p className="text-muted">{t(text ? "Add an amount, such as 250." : "Try “salary 50000 on 1 dec” or “80 chai”.")}</p>}
      </div>
    </form>
  );
}
