import { Check, Pencil, Plus, ScanSearch } from "lucide-react";
import { useState } from "react";
import { z } from "zod";
import { Coin } from "@/components/Coin";
import { FormDialog } from "@/components/FormDialog";
import { Button } from "@/components/ui/button";
import { Card, Empty, Load, PageHead } from "@/components/ui/misc";
import { api } from "@/lib/api";
import { useAccounts, useAction, useCategories, useGet } from "@/lib/data";
import { day, daysUntil, iso, money } from "@/lib/format";
import { useT } from "@/lib/i18n";
import { date, money as amount, name, optionalId } from "@/lib/schemas";
import type { Bill, BillList } from "@/lib/types";

const EVERY = { WEEKLY: "Every week", MONTHLY: "Every month", QUARTERLY: "Every 3 months", YEARLY: "Every year" };

export default function Bills() {
  const t = useT();
  const q = useGet<BillList>("/api/bills");
  const { byId, list } = useCategories();
  const accounts = useAccounts().data ?? [];
  const [edit, setEdit] = useState<Partial<Bill> | null>(null);
  const save = useAction((v: object) => (edit?.id ? api.put(`/api/bills/${edit.id}`, v) : api.post("/api/bills", v)), { done: "Bill saved", quiet: true });
  const pay = useAction((b: Bill) => api.post(`/api/bills/${b.id}/pay`), { done: (_, b) => t("{name} marked as paid", { name: b.merchant }) });
  const find = useAction(() => api.post<{ added: number }>("/api/bills/detect"), { done: (r) => t(r.added ? "{n} repeating payments found" : "No new repeating payments found", { n: r.added }) });
  const remove = useAction((id: number) => api.del(`/api/bills/${id}`), { done: "Bill removed", after: () => setEdit(null) });
  const row = (b: Bill) => {
    const c = b.categoryId ? byId.get(b.categoryId) : undefined;
    const n = daysUntil(b.nextDue);
    return (
      <li key={b.id} className="flex flex-wrap items-center gap-3 border-b py-3 last:border-0">
        <Coin icon={c?.icon ?? "repeat"} color={c?.color} seed={c?.id} />
        <div className="min-w-32 flex-1"><p className="font-semibold">{b.merchant}</p><p className={b.active && n < 0 ? "text-bad" : "text-muted"}>{t(EVERY[b.frequency])}{b.active && <>, {n < 0 ? t("was due {date}", { date: day(b.nextDue) }) : n === 0 ? t("due today") : t("next on {date}", { date: day(b.nextDue) })}</>}</p></div>
        <span className="num tnum text-lg">{money(b.amount)}</span>
        <span className="ml-auto flex gap-1">
          {b.active && n <= 7 && <Button size="sm" busy={pay.isPending && pay.variables?.id === b.id} onClick={() => pay.mutate(b)}><Check size={17} /> {t("Mark as paid")}</Button>}
          <Button variant="ghost" size="iconSm" aria-label={t("Edit {name}", { name: b.merchant })} onClick={() => setEdit(b)}><Pencil size={17} /></Button>
        </span>
      </li>
    );
  };
  return (
    <>
      <PageHead title={t("Bills and subscriptions")} text={t("Paisa finds payments that repeat and reminds you three days before.")}><Button variant="outline" busy={find.isPending} onClick={() => find.mutate(undefined)}><ScanSearch size={18} /> {t("Find repeating payments")}</Button><Button onClick={() => setEdit({ active: true })}><Plus size={18} /> {t("Add bill")}</Button></PageHead>
      <Load q={q}>{(d) => !d.items.length ? <Card><Empty title={t("No bills yet")} text={t("Add rent, phone or Netflix here, or let Paisa look through your payments.")}><Button onClick={() => setEdit({ active: true })}>{t("Add bill")}</Button></Empty></Card> : (
        <>
          <p className="mb-5"><span className="text-muted">{t("All together, each month")}</span><br /><span className="num text-4xl">{money(d.perMonth)}</span></p>
          <Card className="py-2"><ul>{d.items.filter((b) => b.active).map(row)}</ul></Card>
          {d.items.some((b) => !b.active) && <><h2 className="mt-8 mb-2 text-xl">{t("Paused")}</h2><Card className="py-2"><ul className="opacity-70">{d.items.filter((b) => !b.active).map(row)}</ul></Card></>}
        </>
      )}</Load>
      {edit && <FormDialog open onClose={() => setEdit(null)} title={t(edit.id ? "Edit bill" : "Add bill")} save="Save bill" onSave={(v) => save.mutateAsync(v)} onDelete={edit.id ? () => remove.mutate(edit.id!) : undefined} deleteLabel={t("Remove")}
        schema={z.object({ merchant: name("Who is it paid to?", 80), amount, frequency: z.string(), nextDue: date, categoryId: optionalId, accountId: optionalId, active: z.boolean() })}
        values={{ merchant: edit.merchant ?? "", amount: edit.amount ?? "", frequency: edit.frequency ?? "MONTHLY", nextDue: edit.nextDue ?? iso(), categoryId: edit.categoryId ?? "", accountId: edit.accountId ?? "", active: edit.active ?? true }}
        fields={[{ name: "merchant", label: "Paid to", placeholder: "Airtel" }, { name: "amount", label: "Amount", type: "money", half: true }, { name: "frequency", label: "How often", type: "select", half: true, options: Object.entries(EVERY).map(([value, l]) => ({ value, label: t(l) })) },
          { name: "nextDue", label: "Next payment", type: "date" }, { name: "categoryId", label: "Category", type: "select", half: true, options: [{ value: "", label: t("Choose for me") }, ...list.filter((c) => c.type === "EXPENSE").map((c) => ({ value: c.id, label: t(c.name) }))] },
          { name: "accountId", label: "Paid from", type: "select", half: true, options: [{ value: "", label: t("Any account") }, ...accounts.map((a) => ({ value: a.id, label: a.name }))] },
          { name: "active", label: "Remind me about this", type: "switch", hint: "Turn it off to pause the bill." }]} />}
    </>
  );
}
