import { Pencil, Plus } from "lucide-react";
import { useEffect, useId, useState } from "react";
import { z } from "zod";
import { SCALLOP } from "@/components/Coin";
import { FormDialog } from "@/components/FormDialog";
import { Button } from "@/components/ui/button";
import { Field, Input, Select } from "@/components/ui/field";
import { Card, Empty, Load, PageHead } from "@/components/ui/misc";
import { api } from "@/lib/api";
import { useAction, useCategories, useGet } from "@/lib/data";
import { addDays, day, iso, money } from "@/lib/format";
import { ICONS } from "@/lib/icons";
import { useT } from "@/lib/i18n";
import { anyMoney, date, money as amount, moneyOrZero, name } from "@/lib/schemas";
import type { Goal, WhatIf } from "@/lib/types";

/** A coin that fills up as the goal gets closer. */
function FillingCoin({ percent, icon }: { percent: number; icon: string }) {
  const id = useId();
  const Icon = ICONS[icon] ?? ICONS.target;
  const top = 48 - (percent / 100) * 48;
  return (
    <span className="relative grid size-24 shrink-0 place-items-center" aria-hidden>
      <svg viewBox="0 0 48 48" className="absolute inset-0 size-full">
        <clipPath id={id}><path d={SCALLOP} /></clipPath>
        <g clipPath={`url(#${id})`}><rect width="48" height="48" fill="var(--c-marigold-bg)" /><path d={`M0 ${top} q6 -2.4 12 0 t12 0 t12 0 t12 0 V48 H0Z`} fill="var(--marigold)" /></g>
      </svg>
      <Icon size={34} className="relative" color={percent > 45 ? "var(--marigold-ink)" : "var(--c-marigold)"} strokeWidth={1.8} />
    </span>
  );
}

export default function Goals() {
  const t = useT();
  const q = useGet<Goal[]>("/api/goals");
  const [edit, setEdit] = useState<Partial<Goal> | null>(null);
  const [add, setAdd] = useState<Goal | null>(null);
  const save = useAction((v: object) => (edit?.id ? api.put(`/api/goals/${edit.id}`, v) : api.post("/api/goals", v)), { done: "Goal saved", quiet: true });
  const put = useAction((v: { amount: number }) => api.post<Goal>(`/api/goals/${add!.id}/add`, v), { quiet: true, done: (g) => g.percent >= 100 ? t("You reached your goal: {name}", { name: g.name }) : t("Saved. {name} is at {n}%.", { name: g.name, n: g.percent }) });
  const remove = useAction((id: number) => api.del(`/api/goals/${id}`), { done: "Goal deleted", after: () => setEdit(null) });
  return (
    <>
      <PageHead title={t("Goals")} text={t("Money you are putting aside for something.")}><Button onClick={() => setEdit({})}><Plus size={18} /> {t("New goal")}</Button></PageHead>
      <Load q={q}>{(goals) => !goals.length ? <Card><Empty title={t("What are you saving for?")} text={t("A trip, a laptop, or a cushion for bad days. Paisa works out the monthly amount.")}><Button onClick={() => setEdit({})}>{t("New goal")}</Button></Empty></Card> : (
        <>
          <div className="grid gap-4 md:grid-cols-2">
            {goals.map((g) => (
              <Card key={g.id} className="flex gap-4">
                <FillingCoin percent={g.percent} icon={g.icon} />
                <div className="min-w-0 flex-1">
                  <div className="flex items-start justify-between gap-2"><h2 className="text-lg">{g.name}</h2><Button variant="ghost" size="iconSm" className="-mt-1.5" aria-label={t("Edit {name}", { name: g.name })} onClick={() => setEdit(g)}><Pencil size={17} /></Button></div>
                  <p><span className="num text-2xl">{money(g.saved)}</span> <span className="text-muted">{t("of {amount}", { amount: money(g.target) })}</span></p>
                  <p className={g.late ? "text-bad" : "text-muted"}>{g.percent >= 100 ? t("Done. Well saved.") : g.late ? t("The date has passed. Choose a new one.") : t("{amount} a month until {date}", { amount: money(g.monthlyNeeded), date: day(g.targetDate, true) })}</p>
                  <Button variant={g.percent >= 100 ? "outline" : "accent"} size="sm" className="mt-3" onClick={() => setAdd(g)}>{t(g.percent >= 100 ? "Use the money" : "Add money")}</Button>
                </div>
              </Card>
            ))}
          </div>
          <Simulator goals={goals.filter((g) => g.percent < 100)} />
        </>
      )}</Load>
      {edit && <FormDialog open onClose={() => setEdit(null)} title={t(edit.id ? "Edit goal" : "New goal")} schema={z.object({ name: name("Give the goal a name."), target: amount, saved: moneyOrZero, targetDate: date, icon: z.string() })} save="Save goal" onSave={(v) => save.mutateAsync(v)}
        values={{ name: edit.name ?? "", target: edit.target ?? "", saved: edit.saved ?? "0", targetDate: edit.targetDate ?? iso(addDays(new Date(), 180)), icon: edit.icon ?? "target", color: "marigold" }} onDelete={edit.id ? () => remove.mutate(edit.id!) : undefined}
        fields={[{ name: "name", label: "What is it for?", placeholder: "Goa trip" }, { name: "target", label: "Target", type: "money", half: true }, { name: "saved", label: "Saved so far", type: "money", half: true }, { name: "targetDate", label: "By when?", type: "date" }, { name: "icon", label: "Icon", type: "icon" }]} />}
      {add && <FormDialog open onClose={() => setAdd(null)} title={add.name} description={t("Use a minus sign to take money out. This does not change your account balances.")} schema={z.object({ amount: anyMoney.refine((n) => n !== 0, "Enter an amount.") })} save="Save" onSave={(v) => put.mutateAsync(v)} values={{ amount: add.percent >= 100 ? "-" : "" }} fields={[{ name: "amount", label: "Amount", type: "money" }]} />}
    </>
  );
}

function Simulator({ goals }: { goals: Goal[] }) {
  const t = useT();
  const { list } = useCategories();
  const expense = list.filter((c) => c.type === "EXPENSE");
  const [goalId, setGoal] = useState<number | null>(null);
  const [categoryId, setCategory] = useState<number | null>(null);
  const [cut, setCut] = useState(20);
  const [saving, setSaving] = useState("");
  const goal = goals.find((g) => g.id === goalId) ?? goals.at(-1);
  const category = categoryId ?? expense.find((c) => c.name === "Food & Dining")?.id ?? expense[0]?.id;
  const now = saving === "" ? (goal?.monthlyNeeded ?? 0) : Number(saving) || 0;
  const [r, setR] = useState<WhatIf | null>(null);
  useEffect(() => {
    if (!goal || !category) return;
    let live = true;
    const id = setTimeout(() => api.post<WhatIf>("/api/goals/what-if", { goalId: goal.id, categoryId: category, cutPercent: cut, savingNow: now }).then((x) => live && setR(x)).catch(() => {}), 200);
    return () => { live = false; clearTimeout(id); };
  }, [goal, category, cut, now]);
  if (!goal || !category) return null;
  const sooner = r ? (r.monthsNow < 0 ? null : r.monthsNow - r.monthsNew) : 0;
  return (
    <Card className="mt-6 sm:p-7">
      <h2 className="text-2xl">{t("What if you spent a little less?")}</h2>
      <div className="mt-4 grid gap-8 lg:grid-cols-2">
        <div className="grid grid-cols-2 gap-4">
          <Field label={t("Goal")}>{(p) => <Select {...p} value={goal.id} onChange={(e) => { setGoal(Number(e.target.value)); setSaving(""); }}>{goals.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}</Select>}</Field>
          <Field label={t("You save each month")}>{(p) => <Input {...p} inputMode="decimal" value={saving === "" ? String(goal.monthlyNeeded) : saving} onChange={(e) => setSaving(e.target.value.replace(/[^\d.]/g, "") || "0")} />}</Field>
          <Field label={t("Cut spending on")}>{(p) => <Select {...p} value={category} onChange={(e) => setCategory(Number(e.target.value))}>{expense.map((c) => <option key={c.id} value={c.id}>{t(c.name)}</option>)}</Select>}</Field>
          <Field label={t("Cut by {n}%", { n: cut })}>{(p) => <input {...p} type="range" min={5} max={100} step={5} value={cut} onChange={(e) => setCut(Number(e.target.value))} className="h-11 w-full accent-(--brand)" />}</Field>
        </div>
        {r && (
          <div aria-live="polite" className="self-center">
            {r.averageSpend === 0 ? <p className="text-lg">{t("You have not spent on this in the last months, so there is nothing to cut.")}</p> : (
              <>
                <p className="text-lg">{t("That frees {amount} a month.", { amount: money(Math.round(r.extraPerMonth)) })}</p>
                <p className="num mt-1 text-4xl text-brand">{r.dateNew ? day(r.dateNew, true) : t("Never")}</p>
                <p className="mt-1 text-lg">{sooner === null ? t("Without it you would not get there at all.") : sooner > 0 ? t(sooner === 1 ? "One month sooner than now." : "{n} months sooner than now.", { n: sooner }) : t("The same month as now. Try a bigger cut.")}</p>
              </>
            )}
          </div>
        )}
      </div>
    </Card>
  );
}
