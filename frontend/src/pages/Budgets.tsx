import { Copy, Pencil, Plus } from "lucide-react";
import { useState } from "react";
import { z } from "zod";
import { Coin } from "@/components/Coin";
import { FormDialog } from "@/components/FormDialog";
import { MonthPicker } from "@/components/MonthPicker";
import { Button } from "@/components/ui/button";
import { Bar, Card, Empty, Load, PageHead } from "@/components/ui/misc";
import { api } from "@/lib/api";
import { useAction, useCategories, useGet } from "@/lib/data";
import { money, shiftMonth, thisMonth } from "@/lib/format";
import { useT } from "@/lib/i18n";
import { money as amount, optionalId } from "@/lib/schemas";
import type { Budget, BudgetSuggestion } from "@/lib/types";

export default function Budgets() {
  const t = useT();
  const [month, setMonth] = useState(thisMonth());
  const { list, byId } = useCategories();
  const q = useGet<Budget[]>(`/api/budgets?month=${month}`);
  const ideas = useGet<BudgetSuggestion[]>(`/api/budgets/suggestions?month=${month}`).data ?? [];
  const [edit, setEdit] = useState<{ id?: number; categoryId?: number; limit?: number } | null>(null);
  const save = useAction((v: object) => api.post("/api/budgets", { ...v, month }), { done: "Budget saved", quiet: true });
  const remove = useAction((id: number) => api.del(`/api/budgets/${id}`), { done: "Budget removed", after: () => setEdit(null) });
  const copy = useAction(() => api.post<{ copied: number }>(`/api/budgets/copy-previous?month=${month}`), { done: (r) => t(r.copied ? "{n} budgets copied" : "Last month had no budgets to copy", { n: r.copied }) });
  const used = new Set(q.data?.map((b) => b.categoryId));
  const free = list.filter((c) => c.type === "EXPENSE" && (!used.has(c.id) || c.id === edit?.categoryId));
  const daysLeft = (() => { const d = new Date(); return new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate() - d.getDate() + 1; })();

  return (
    <>
      <PageHead title={t("Budgets")} text={t("You get an alert at 80% and again when a limit is reached.")}><MonthPicker month={month} onChange={setMonth} max={shiftMonth(thisMonth(), 1)} /><Button onClick={() => setEdit({})}><Plus size={18} /> {t("Set a budget")}</Button></PageHead>
      <Load q={q}>{(budgets) => {
        if (!budgets.length) return <Card><Empty title={t("No budgets this month")} text={t("Start with the category that surprises you most.")}><Button onClick={() => setEdit({})}>{t("Set a budget")}</Button><Button variant="outline" busy={copy.isPending} onClick={() => copy.mutate(undefined)}><Copy size={18} /> {t("Copy last month")}</Button></Empty></Card>;
        const limit = budgets.reduce((a, b) => a + b.limit, 0);
        const spent = budgets.reduce((a, b) => a + b.spent, 0);
        return (
          <>
            <Card className="mb-4"><div className="mb-3 flex flex-wrap items-end justify-between gap-3"><div><p className="text-muted">{t(limit >= spent ? "Left in all budgets" : "Over all budgets by")}</p><p className="num text-4xl">{money(Math.abs(limit - spent))}</p></div><p className="text-muted">{t("{a} of {b} used", { a: money(spent), b: money(limit) })}</p></div><Bar percent={(spent / limit) * 100} tone={spent > limit ? "bad" : spent > limit * 0.8 ? "warn" : "brand"} label={t("Budgets")} /></Card>
            <div className="grid gap-4 md:grid-cols-2">
              {budgets.map((b) => {
                const c = byId.get(b.categoryId);
                const left = b.limit - b.spent;
                return (
                  <Card key={b.id}>
                    <div className="flex items-center gap-3"><Coin icon={c?.icon} color={c?.color} seed={c?.id} /><div className="min-w-0 flex-1"><h2 className="truncate text-lg">{t(b.category)}</h2><p className="text-muted">{t("{a} of {b} used", { a: money(b.spent), b: money(b.limit) })}</p></div><Button variant="ghost" size="iconSm" aria-label={t("Edit {name}", { name: t(b.category) })} onClick={() => setEdit(b)}><Pencil size={17} /></Button></div>
                    <div className="my-3"><Bar percent={b.percent} tone={b.percent > 100 ? "bad" : b.percent >= 80 ? "warn" : "brand"} label={t(b.category)} /></div>
                    <p className={left < 0 ? "font-medium text-bad" : b.percent >= 80 ? "font-medium text-warn" : ""}>{left < 0 ? t("{amount} over the limit", { amount: money(-left) }) : month === thisMonth() ? t("{amount} left, about {perDay} a day", { amount: money(left), perDay: money(Math.floor(left / daysLeft)) }) : t("{amount} left", { amount: money(left) })}</p>
                  </Card>
                );
              })}
            </div>
          </>
        );
      }}</Load>
      {ideas.length > 0 && (
        <section className="mt-8"><h2 className="text-xl">{t("Suggested from your last months")}</h2>
          <div className="mt-3 flex flex-wrap gap-2">{ideas.slice(0, 8).map((s) => { const c = byId.get(s.categoryId); return <button key={s.categoryId} onClick={() => setEdit({ categoryId: s.categoryId, limit: s.amount })} className="flex items-center gap-2 rounded-xl border bg-surface py-1.5 pr-3 pl-2 hover:bg-sunken"><Coin icon={c?.icon} color={c?.color} seed={c?.id} size={32} /> {t(s.category)} <span className="num">{money(s.amount)}</span></button>; })}</div>
        </section>
      )}
      {edit && <FormDialog open onClose={() => setEdit(null)} title={t(edit.id ? "Edit budget" : "Set a budget")} schema={z.object({ categoryId: optionalId, limit: amount })} save="Save budget" onSave={(v) => save.mutateAsync(v)} values={{ categoryId: edit.categoryId ?? free[0]?.id, limit: edit.limit ?? "" }}
        onDelete={edit.id ? () => remove.mutate(edit.id!) : undefined} deleteLabel={t("Remove")}
        fields={[{ name: "limit", label: "Limit for the month", type: "money" }, { name: "categoryId", label: "Category", type: "select", options: (edit.id ? free.filter((c) => c.id === edit.categoryId) : free).map((c) => ({ value: c.id, label: t(c.name) })) }]} />}
    </>
  );
}
